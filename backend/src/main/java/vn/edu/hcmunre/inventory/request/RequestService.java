package vn.edu.hcmunre.inventory.request;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hcmunre.inventory.auth.SessionUser;
import vn.edu.hcmunre.inventory.common.*;
import vn.edu.hcmunre.inventory.inventory.*;
import vn.edu.hcmunre.inventory.issue.*;
import static vn.edu.hcmunre.inventory.inventory.StockViews.*;
import static vn.edu.hcmunre.inventory.inventory.StockSupport.*;

/**
 * Xuất kho theo yêu cầu khách hàng: Chờ duyệt → Đã duyệt (giữ hàng) → Đang soạn (có phiếu xuất nháp)
 * → Đã xuất (ghi sổ, trừ tồn) → Hoàn tất; hoặc Từ chối / Hủy (trả phần giữ).
 * Nhân viên, quản lý, admin đều nhập yêu cầu; chỉ quản lý/admin duyệt, từ chối, ghi sổ và hoàn tất.
 */
@Service @Transactional(readOnly=true)
public class RequestService {
    static final Set<String> STATES=Set.of("CHO_DUYET","DA_DUYET","DANG_SOAN","DA_XUAT","HOAN_TAT","TU_CHOI","DA_HUY");
    private final RequestRepository requests;
    private final StockRepository stock;
    private final StockSupport support;
    private final InventoryLock locks;
    private final IssueService issues;
    public RequestService(RequestRepository requests,StockRepository stock,StockSupport support,InventoryLock locks,IssueService issues) {
        this.requests=requests;this.stock=stock;this.support=support;this.locks=locks;this.issues=issues;
    }

    public PageResponse<Map<String,Object>> list(SessionUser user,String warehouseId,String status,String search,int page,int size) {
        long warehouse=identifier(warehouseId);support.access(user,warehouse);pagination(page,size);
        if(status!=null&&!status.isBlank()&&!STATES.contains(status)) throw ApiException.invalid("Trạng thái yêu cầu không hợp lệ.");
        if(search!=null&&search.length()>200) throw ApiException.invalid("Từ khóa tối đa 200 ký tự.");
        var rows=requests.list(warehouse,status,search,page,size);
        return new PageResponse<>(rows.content().stream().map(this::header).toList(),page,size,rows.totalElements(),rows.totalPages());
    }

    public Map<String,Object> get(SessionUser user,long id) {
        var row=requests.header(id,false);var current=support.access(user,number(row,"kho_id"));return view(row,current);
    }

    @Transactional public Map<String,Object> create(SessionUser user,RequestDtos.Write input) {
        locks.stockGate();long warehouse=identifier(input.warehouseId());var current=support.access(user,warehouse);
        support.activeWarehouse(warehouse);long customer=identifier(input.customerId());stock.partner(false,customer);
        if(input.desiredDate().isBefore(support.today())) throw ApiException.invalid("Ngày muốn nhận không được trước hôm nay.");
        var seen=new HashSet<Long>();var quantities=new ArrayList<BigDecimal>();
        for(var line:input.lines()) {
            long product=identifier(line.productId());var data=support.activeProduct(product);
            if(!seen.add(product)) throw ApiException.invalid("Mỗi nông sản chỉ xuất hiện một lần trong yêu cầu.");
            var quantity=decimal(line.quantity(),((Number)data.get("so_chu_so_thap_phan")).intValue(),false);
            if(quantity.compareTo(vn.edu.hcmunre.inventory.receipt.ReceiptService.MAX_LINE_QUANTITY)>0) throw ApiException.invalid("Số lượng mỗi mặt hàng tối đa 1000000. Kiểm tra lại số đã nhập.");
            quantities.add(quantity);
        }
        long id=requests.create(code("YC-"),warehouse,customer,input.desiredDate(),RequestRepository.blank(input.deliveryAddress()),RequestRepository.blank(input.note()),current.id());
        for(int i=0;i<input.lines().size();i++) requests.addLine(id,identifier(input.lines().get(i).productId()),quantities.get(i),input.lines().get(i));
        return view(requests.header(id,false),current);
    }

    /** Duyệt: số lượng duyệt không vượt tồn khả dụng = tồn đạt yêu cầu khách − phần đang giữ cho đơn khác. */
    @Transactional public Map<String,Object> approve(SessionUser user,long id,RequestDtos.Approve input) {
        locks.stockGate();var initial=requests.header(id,false);long warehouse=number(initial,"kho_id");var current=support.access(user,warehouse);requireManager(current);
        var lines=requests.lines(id);locks.warehouse(warehouse,false);locks.products(warehouse,lines.stream().map(line->number(line,"san_pham_id")).toList());
        var row=requests.header(id,true);expect(row,input.expectedVersion());state(row,"CHO_DUYET");support.activeWarehouse(warehouse);stock.partner(false,number(row,"doi_tac_id"));
        var given=new HashMap<Long,String>();
        for(var item:input.lines()) if(given.put(identifier(item.lineId()),item.approvedQuantity())!=null) throw ApiException.invalid("Dòng yêu cầu bị trùng.");
        if(given.size()!=lines.size()) throw ApiException.invalid("Phải nhập số lượng duyệt cho mọi dòng yêu cầu.");
        var today=support.today();boolean partial=false;BigDecimal total=BigDecimal.ZERO;var approved=new LinkedHashMap<Long,BigDecimal>();
        for(var line:lines) {
            long lineId=number(line,"chi_tiet_yeu_cau_id");
            String value=given.get(lineId);if(value==null) throw ApiException.invalid("Thiếu số lượng duyệt cho một dòng yêu cầu.");
            BigDecimal quantity=decimal(value,((Number)line.get("so_chu_so_thap_phan")).intValue(),true);
            if(quantity.compareTo(amount(line,"so_luong_yeu_cau"))>0) throw ApiException.invalid("Số lượng duyệt không được lớn hơn số lượng khách yêu cầu.");
            var free=availability(warehouse,line,id,today).get("freeQuantity");
            if(quantity.compareTo(new BigDecimal((String)free))>0) throw conflict("INSUFFICIENT_AVAILABLE","Không đủ tồn khả dụng cho "+line.get("ten_san_pham")+". Có thể duyệt tối đa: "+free+".");
            partial|=quantity.compareTo(amount(line,"so_luong_yeu_cau"))<0;total=total.add(quantity);approved.put(lineId,quantity);
        }
        if(total.signum()==0) throw ApiException.invalid("Không có số lượng nào được duyệt. Hãy từ chối yêu cầu hoặc chờ nhập thêm hàng.");
        if(partial&&RequestRepository.blank(input.note())==null) throw ApiException.invalid("Duyệt xuất một phần cần ghi chú xác nhận khách đồng ý.");
        for(var entry:approved.entrySet()) requests.approveLine(entry.getKey(),id,entry.getValue());
        requests.approve(id,current.id(),support.now(),input.note());
        return view(requests.header(id,false),current);
    }

    @Transactional public Map<String,Object> reject(SessionUser user,long id,RequestDtos.Reason input) {
        var row=locked(user,id,input.expectedVersion());var current=support.access(user,number(row,"kho_id"));requireManager(current);state(row,"CHO_DUYET");
        requests.reject(id,current.id(),support.now(),input.reason().strip());return view(requests.header(id,false),current);
    }

    /** Hủy trước khi soạn hàng; phần đã giữ tự được trả vì đơn hủy không còn tính vào lượng giữ. */
    @Transactional public Map<String,Object> cancel(SessionUser user,long id,RequestDtos.Reason input) {
        var row=locked(user,id,input.expectedVersion());var current=support.access(user,number(row,"kho_id"));
        if(!manager(current)&&number(row,"nguoi_tao")!=current.id()) throw ApiException.forbidden();
        if("DANG_SOAN".equals(row.get("trang_thai"))) throw conflict("REQUEST_STATE","Đơn đang soạn hàng. Hủy phiếu xuất nháp trước rồi mới hủy đơn.");
        if(!Set.of("CHO_DUYET","DA_DUYET").contains(row.get("trang_thai"))) throw conflict("REQUEST_STATE","Chỉ hủy được đơn chưa xuất kho.");
        if("DA_TT".equals(row.get("trang_thai_thanh_toan"))) throw conflict("PAYMENT_STATE","Đơn đã được xác nhận thanh toán, không hủy được. Liên hệ quản lý để xử lý hoàn tiền ngoài hệ thống.");
        requests.cancel(id,current.id(),support.now(),input.reason().strip());return view(requests.header(id,false),current);
    }

    /** Lập phiếu xuất nháp từ đơn đã duyệt; dữ liệu khách/số lượng tự điền từ đơn. */
    @Transactional public Map<String,Object> createIssue(SessionUser user,long id,RequestDtos.CreateIssue input) {
        locks.stockGate();var initial=requests.header(id,false);long warehouse=number(initial,"kho_id");var current=support.access(user,warehouse);
        var lines=requests.lines(id);locks.warehouse(warehouse,false);locks.products(warehouse,lines.stream().map(line->number(line,"san_pham_id")).toList());
        var row=requests.header(id,true);expect(row,input.expectedVersion());state(row,"DA_DUYET");
        var approved=new LinkedHashMap<String,BigDecimal>();
        for(var line:lines) if(line.get("so_luong_duyet")!=null&&amount(line,"so_luong_duyet").signum()>0) approved.put(id(line,"san_pham_id"),amount(line,"so_luong_duyet"));
        List<IssueDtos.Line> issueLines;
        if("MANUAL".equals(input.allocationMode())) {
            if(input.lines()==null||input.lines().size()!=approved.size()) throw ApiException.invalid("Chọn lô thủ công phải có đủ các nông sản đã duyệt.");
            for(var line:input.lines()) {
                var quantity=approved.get(line.productId());
                if(quantity==null||decimal(line.quantity(),3,false).compareTo(quantity)!=0) throw ApiException.invalid("Số lượng phiếu xuất phải bằng số lượng đã duyệt.");
            }
            issueLines=input.lines();
        } else issueLines=approved.entrySet().stream().map(entry->new IssueDtos.Line(entry.getKey(),entry.getValue().toPlainString(),null)).toList();
        String note=RequestRepository.blank(input.note());
        if(note==null) note="Xuất theo yêu cầu "+row.get("ma_yeu_cau");
        var issue=issues.saveForRequest(current,id,new IssueDtos.Write(""+warehouse,id(row,"doi_tac_id"),input.allocationMode(),input.manualReason(),note,issueLines,null));
        return map("request",view(requests.header(id,false),current),"issue",issue);
    }

    @Transactional public Map<String,Object> complete(SessionUser user,long id,RequestDtos.Action input) {
        var row=locked(user,id,input.expectedVersion());var current=support.access(user,number(row,"kho_id"));requireManager(current);state(row,"DA_XUAT");
        requests.complete(id,current.id(),support.now());return view(requests.header(id,false),current);
    }

    /** Xác nhận khách đã thanh toán (một lần/đơn). Chỉ quản lý/admin; đơn từ Đã duyệt trở đi. */
    @Transactional public Map<String,Object> confirmPayment(SessionUser user,long id,RequestDtos.Payment input) {
        var row=locked(user,id,input.expectedVersion());var current=support.access(user,number(row,"kho_id"));requireManager(current);
        if("DA_TT".equals(row.get("trang_thai_thanh_toan"))) throw conflict("PAYMENT_STATE","Đơn đã được xác nhận thanh toán trước đó.");
        if(!PAYABLE.contains(row.get("trang_thai"))) throw conflict("PAYMENT_STATE","Chỉ xác nhận thanh toán cho đơn đã duyệt, đang soạn, đã xuất hoặc hoàn tất.");
        BigDecimal amount=decimal(input.amount(),2,false);
        requests.confirmPayment(id,amount,input.method(),RequestRepository.blank(input.note()),current.id(),support.now());
        return view(requests.header(id,false),current);
    }
    static final Set<String> PAYABLE=Set.of("DA_DUYET","DANG_SOAN","DA_XUAT","HOAN_TAT");

    private Map<String,Object> locked(SessionUser user,long id,String version) {
        var initial=requests.header(id,false);support.access(user,number(initial,"kho_id"));
        var row=requests.header(id,true);expect(row,version);return row;
    }
    private static void expect(Map<String,Object> row,String version) {
        if(number(row,"phien_ban")!=StockSupport.version(version)) throw conflict("VERSION_CONFLICT","Yêu cầu đã thay đổi. Hãy tải lại trước khi thao tác.");
    }
    private static void state(Map<String,Object> row,String expected) {
        if(!expected.equals(row.get("trang_thai"))) throw conflict("REQUEST_STATE","Thao tác không phù hợp với trạng thái hiện tại của yêu cầu.");
    }

    /** Tồn đạt chất lượng và đúng yêu cầu khách, phần đang giữ cho đơn khác, và các lô gợi ý theo FEFO/FIFO. */
    private Map<String,Object> availability(long warehouse,Map<String,Object> line,long request,LocalDate today) {
        long product=number(line,"san_pham_id");
        var rule=new RequestIssueLink.Criteria((String)line.get("hang_yeu_cau"),line.get("han_dung_con_lai_toi_thieu")==null?null:((Number)line.get("han_dung_con_lai_toi_thieu")).intValue());
        var rows=stock.candidates(warehouse,product,today);
        var matching=rows.stream().filter(row->number(row,"eligible")==1&&rule.accepts(row,today)).toList();
        if("FIFO".equals(line.get("nguyen_tac_xuat"))) matching=matching.stream().sorted(Comparator.comparing((Map<String,Object> row)->(Timestamp)row.get("thoi_diem_ghi_so")).thenComparingLong(row->number(row,"lo_hang_id"))).toList();
        BigDecimal available=matching.stream().map(row->amount(row,"so_luong_ton")).reduce(BigDecimal.ZERO,BigDecimal::add);
        BigDecimal held=requests.held(warehouse,product,request);BigDecimal free=available.subtract(held).max(BigDecimal.ZERO);
        var excluded=rows.stream().filter(row->number(row,"eligible")==1&&!rule.accepts(row,today)).map(row->amount(row,"so_luong_ton")).reduce(BigDecimal.ZERO,BigDecimal::add);
        // Phần bị loại chỉ vì lô chưa phân hạng (chưa kiểm tra nhập) – kiểm tra nhập để đưa vào tồn khả dụng.
        var ungraded=rule.grade()==null?BigDecimal.ZERO:rows.stream().filter(row->number(row,"eligible")==1&&row.get("hang_chat_luong")==null
            &&new RequestIssueLink.Criteria(null,rule.minShelfDays()).accepts(row,today)).map(row->amount(row,"so_luong_ton")).reduce(BigDecimal.ZERO,BigDecimal::add);
        var suggestions=matching.stream().map(row->{
            var last=requests.lastCheck(number(row,"lo_hang_id"));
            return map("lotId",id(row,"lo_hang_id"),"locationId",id(row,"vi_tri_id"),"batchCode",row.get("ma_lo"),"locationCode",row.get("ma_vi_tri"),"expiryDate",date(row,"han_su_dung").toString(),
                "grade",row.get("hang_chat_luong"),"quantity",quantity(amount(row,"so_luong_ton")),"balanceVersion",id(row,"phien_ban"),
                "lastCheck",last==null?null:map("code",last.get("ma_phieu_kiem_tra"),"type",last.get("loai_kiem_tra"),"result",last.get("ket_qua"),"checkedAt",time(last.get("thoi_diem_kiem_tra"))));
        }).toList();
        return map("matchingQuantity",quantity(available),"heldByOthers",quantity(held),"freeQuantity",quantity(free),"excludedByRequirements",quantity(excluded),"ungradedQuantity",quantity(ungraded),"suggestions",suggestions);
    }

    private Map<String,Object> header(Map<String,Object> row) {
        return map("id",id(row,"yeu_cau_id"),"code",row.get("ma_yeu_cau"),"warehouseId",id(row,"kho_id"),"warehouseName",row.get("ten_kho"),
            "customerId",id(row,"doi_tac_id"),"customerCode",row.get("customer_code"),"customerName",row.get("customer_name"),
            "desiredDate",date(row,"ngay_muon_nhan").toString(),"deliveryAddress",row.get("dia_chi_giao"),"note",row.get("ghi_chu"),
            "status",row.get("trang_thai"),"version",id(row,"phien_ban"),"createdBy",id(row,"nguoi_tao"),"createdByName",row.get("creator_name"),"createdAt",time(row.get("thoi_diem_tao")),
            "approvedByName",row.get("approver_name"),"approvedAt",time(row.get("thoi_diem_duyet")),"approvalNote",row.get("ghi_chu_duyet"),
            "rejectReason",row.get("ly_do_tu_choi"),"cancelReason",row.get("ly_do_huy"),"closedByName",row.get("closer_name"),"closedAt",time(row.get("thoi_diem_dong")),
            "shortage",number(row,"shortage")==1,"lineCount",number(row,"line_count"),
            "paymentStatus",row.get("trang_thai_thanh_toan"),"paymentAmount",row.get("so_tien_thanh_toan")==null?null:money(amount(row,"so_tien_thanh_toan")),
            "paymentMethod",row.get("hinh_thuc_thanh_toan"),"paymentNote",row.get("ghi_chu_thanh_toan"),
            "paymentConfirmedByName",row.get("payer_confirm_name"),"paidAt",time(row.get("thoi_diem_thanh_toan")));
    }
    private Map<String,Object> view(Map<String,Object> row,SessionUser user) {
        long id=number(row,"yeu_cau_id"),warehouse=number(row,"kho_id");String status=(String)row.get("trang_thai");var today=support.today();
        var result=header(row);boolean manager=manager(user),owner=number(row,"nguoi_tao")==user.id();
        result.put("lines",requests.lines(id).stream().map(line->{
            var view=map("id",id(line,"chi_tiet_yeu_cau_id"),"productId",id(line,"san_pham_id"),"product",product(line),
                "requestedQuantity",quantity(amount(line,"so_luong_yeu_cau")),
                "approvedQuantity",line.get("so_luong_duyet")==null?null:quantity(amount(line,"so_luong_duyet")),
                "issuedQuantity",line.get("so_luong_thuc_xuat")==null?null:quantity(amount(line,"so_luong_thuc_xuat")),
                "grade",line.get("hang_yeu_cau"),"minShelfLifeDays",line.get("han_dung_con_lai_toi_thieu"),
                "ripeness",line.get("do_chin"),"packaging",line.get("quy_cach_dong_goi"),"otherRequirements",line.get("yeu_cau_khac"));
            if(Set.of("CHO_DUYET","DA_DUYET").contains(status)) view.put("availability",availability(warehouse,line,id,today));
            return view;
        }).toList());
        var linked=requests.issues(id);
        result.put("issues",linked.stream().map(issue->map("id",id(issue,"phieu_id"),"code",issue.get("ma_phieu"),"status",issue.get("trang_thai"),"isCancelled",Boolean.TRUE.equals(issue.get("da_huy")),
            "allocationMode",issue.get("che_do_phan_bo"),"createdAt",time(issue.get("thoi_diem_tao")),"postedAt",time(issue.get("thoi_diem_ghi_so")),"postedByName",issue.get("poster_name"))).toList());
        if("DANG_SOAN".equals(status)) linked.stream().filter(issue->"DRAFT".equals(issue.get("trang_thai"))&&!Boolean.TRUE.equals(issue.get("da_huy"))).findFirst()
            .ifPresent(issue->result.put("pickList",issues.requestPlan(number(issue,"phieu_id"))));
        if(Set.of("DA_XUAT","HOAN_TAT").contains(status)) result.put("trace",requests.trace(id).stream().map(item->map("product",product(item),"issueCode",item.get("issue_code"),
            "lotId",id(item,"lo_hang_id"),"batchCode",item.get("ma_lo"),"supplierLotCode",item.get("ma_lo_nha_cung_cap"),"expiryDate",date(item,"han_su_dung").toString(),"grade",item.get("hang_chat_luong"),
            "quantity",quantity(amount(item,"so_luong")),"receiptCode",item.get("receipt_code"),"receivedAt",time(item.get("received_at")),"supplierCode",item.get("supplier_code"),"supplierName",item.get("supplier_name"),
            "checks",requests.checksOf(number(item,"lo_hang_id")).stream().map(check->map("id",id(check,"phieu_kiem_tra_id"),"code",check.get("ma_phieu_kiem_tra"),"type",check.get("loai_kiem_tra"),"result",check.get("ket_qua"),
                "grade",check.get("hang_ket_luan"),"failureAction",check.get("xu_ly_khong_dat"),"checkedAt",time(check.get("thoi_diem_kiem_tra")),"checkedByName",check.get("ten_hien_thi"))).toList())).toList());
        result.put("canApprove",manager&&"CHO_DUYET".equals(status));
        boolean paid="DA_TT".equals(row.get("trang_thai_thanh_toan"));
        result.put("canCancel",(manager||owner)&&!paid&&Set.of("CHO_DUYET","DA_DUYET").contains(status));
        result.put("canConfirmPayment",manager&&!paid&&PAYABLE.contains(status));
        result.put("canCreateIssue","DA_DUYET".equals(status));
        result.put("canCheckQuality",manager&&Set.of("DA_DUYET","DANG_SOAN").contains(status));
        result.put("canComplete",manager&&"DA_XUAT".equals(status));
        return result;
    }
}
