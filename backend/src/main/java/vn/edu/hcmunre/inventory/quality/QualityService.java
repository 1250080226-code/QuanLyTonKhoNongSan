package vn.edu.hcmunre.inventory.quality;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hcmunre.inventory.auth.SessionUser;
import vn.edu.hcmunre.inventory.common.*;
import vn.edu.hcmunre.inventory.inventory.*;
import static vn.edu.hcmunre.inventory.inventory.StockViews.*;
import static vn.edu.hcmunre.inventory.inventory.StockSupport.*;

/**
 * Kiểm tra chất lượng 3 điểm: lúc nhập (phân hạng), định kỳ khi lưu kho, và trước khi xuất theo yêu cầu khách.
 * Quản lý kho/admin kiêm nhiệm kiểm tra (không có vai trò QC riêng).
 */
@Service @Transactional(readOnly=true)
public class QualityService {
    private static final ZoneId BUSINESS_ZONE=ZoneId.of("Asia/Ho_Chi_Minh");
    private final QualityRepository checks;
    private final LotRepository lots;
    private final StockRepository stock;
    private final StockSupport support;
    private final InventoryLock locks;
    public QualityService(QualityRepository checks,LotRepository lots,StockRepository stock,StockSupport support,InventoryLock locks) {
        this.checks=checks;this.lots=lots;this.stock=stock;this.support=support;this.locks=locks;
    }

    @Transactional public Map<String,Object> create(SessionUser user,QualityDtos.Write input) {
        locks.stockGate();long lotId=identifier(input.lotId());var initial=lots.get(lotId,false);long warehouse=number(initial,"kho_id");
        var current=support.access(user,warehouse);requireManager(current);
        locks.warehouse(warehouse,false);locks.products(warehouse,List.of(number(initial,"san_pham_id")));
        var lot=lots.get(lotId,true);
        if(number(lot,"phien_ban")!=StockSupport.version(input.expectedLotVersion())) throw conflict("VERSION_CONFLICT","Lô đã thay đổi. Hãy tải lại trước khi lưu phiếu kiểm tra.");
        String status=(String)lot.get("trang_thai_chat_luong"),grade=(String)lot.get("hang_chat_luong");
        if("DAMAGED".equals(status)) throw conflict("LOT_DAMAGED","Lô đã ghi nhận hư hỏng; không kiểm tra lại.");

        Long request=null;
        if("XUAT".equals(input.checkType())) {
            if(input.requestId()==null||input.requestId().isBlank()) throw ApiException.invalid("Kiểm tra lúc xuất phải gắn với một yêu cầu xuất.");
            request=identifier(input.requestId());var row=checks.request(request);
            if(number(row,"kho_id")!=warehouse) throw ApiException.invalid("Yêu cầu xuất không thuộc kho của lô.");
            if(!Set.of("DA_DUYET","DANG_SOAN").contains(row.get("trang_thai"))) throw conflict("REQUEST_STATE","Chỉ kiểm tra lúc xuất cho yêu cầu đã duyệt hoặc đang soạn hàng.");
            if(!checks.requestHasProduct(request,number(lot,"san_pham_id"))) throw ApiException.invalid("Nông sản của lô không có trong yêu cầu xuất.");
            if(!"AVAILABLE".equals(status)) throw conflict("LOT_NOT_AVAILABLE","Lô đang cách ly; kiểm tra định kỳ để giải phóng lô trước khi kiểm tra xuất.");
        } else if(input.requestId()!=null&&!input.requestId().isBlank()) throw ApiException.invalid("Chỉ kiểm tra lúc xuất mới gắn yêu cầu xuất.");

        var seen=new HashSet<String>();boolean passed=true;
        for(var criterion:input.criteria()) {
            if(!seen.add(criterion.code())) throw ApiException.invalid("Tiêu chí kiểm tra bị trùng.");
            passed&=criterion.passed();
        }
        String result=passed?"DAT":"KHONG_DAT",action=input.failureAction();
        if(passed&&action!=null) throw ApiException.invalid("Lô đạt thì không chọn cách xử lý không đạt.");
        if(!passed&&action==null) throw ApiException.invalid("Lô không đạt cần chọn cách xử lý: hạ cấp, cách ly hoặc hủy.");

        String newGrade=grade,newStatus=status;
        if(passed) {
            if(input.grade()!=null) newGrade=input.grade();
            else if("NHAP".equals(input.checkType())) throw ApiException.invalid("Kiểm tra lúc nhập cần kết luận hạng (loại 1 / loại 2).");
            if("QUARANTINED".equals(status)) newStatus="AVAILABLE";
        } else switch(action) {
            case "HA_CAP" -> {
                if("LOAI_2".equals(grade)) throw ApiException.invalid("Lô đã ở loại 2, không hạ cấp thêm. Chọn cách ly hoặc hủy.");
                newGrade="LOAI_2";
            }
            case "CACH_LY" -> newStatus="QUARANTINED";
            default -> newStatus="DAMAGED";
        }

        var places=((Number)lot.get("so_chu_so_thap_phan")).intValue();
        BigDecimal sample=optional(input.sampleRate(),"[0-9]{1,3}(\\.[0-9]{1,2})?","Tỷ lệ lấy mẫu"),weighed=input.weighedQuantity()==null||input.weighedQuantity().isBlank()?null:decimal(input.weighedQuantity(),places,true);
        BigDecimal temperature=optional(input.temperature(),"-?[0-9]{1,2}(\\.[0-9])?","Nhiệt độ"),humidity=optional(input.humidity(),"[0-9]{1,3}(\\.[0-9])?","Độ ẩm");
        if(sample!=null&&(sample.signum()<=0||sample.compareTo(BigDecimal.valueOf(100))>0)) throw ApiException.invalid("Tỷ lệ lấy mẫu phải trong khoảng (0, 100] %.");
        if(humidity!=null&&humidity.compareTo(BigDecimal.valueOf(100))>0) throw ApiException.invalid("Độ ẩm phải trong khoảng 0–100 %.");

        var now=support.now();String code=code("KT-");String note=input.note()==null||input.note().isBlank()?null:input.note().strip();
        long id=checks.create(code,lotId,warehouse,input.checkType(),request,result,newGrade,action,sample,weighed,temperature,humidity,note,current.id(),now);
        for(var criterion:input.criteria()) checks.criterion(id,criterion.code(),criterion.value()==null||criterion.value().isBlank()?null:criterion.value().strip(),criterion.passed());
        if(!Objects.equals(newStatus,status)) lots.change(lot,newStatus,"Phiếu kiểm tra "+code+": "+(passed?"đạt, giải phóng lô":switch(action){case "CACH_LY"->"không đạt, cách ly chờ kiểm tra lại";default->"không đạt, hủy (lập phiếu kiểm kê để trừ tồn)";}),current.id());
        checks.markLot(lotId,newGrade,now);
        return view(checks.get(id),true);
    }
    private static BigDecimal optional(String value,String pattern,String label) {
        if(value==null||value.isBlank()) return null;
        if(!value.strip().matches(pattern)) throw ApiException.invalid(label+" không hợp lệ.");
        return new BigDecimal(value.strip());
    }

    public PageResponse<Map<String,Object>> list(SessionUser user,String warehouseId,String lotId,String type,String result,int page,int size) {
        long warehouse=identifier(warehouseId);support.access(user,warehouse);pagination(page,size);
        if(type!=null&&!type.isBlank()&&!Set.of("NHAP","DINH_KY","XUAT").contains(type)) throw ApiException.invalid("Loại kiểm tra không hợp lệ.");
        if(result!=null&&!result.isBlank()&&!Set.of("DAT","KHONG_DAT").contains(result)) throw ApiException.invalid("Kết quả kiểm tra không hợp lệ.");
        var rows=checks.list(warehouse,lotId==null||lotId.isBlank()?null:identifier(lotId),type,result,page,size);
        return new PageResponse<>(rows.content().stream().map(row->view(row,false)).toList(),page,size,rows.totalElements(),rows.totalPages());
    }
    public Map<String,Object> get(SessionUser user,long id) {
        var row=checks.get(id);support.access(user,number(row,"kho_id"));return view(row,true);
    }

    /** Lịch kiểm tra định kỳ: hạn kế tiếp = lần kiểm tra gần nhất (hoặc lúc ghi sổ nhập) + chu kỳ của nhóm hàng. */
    public List<Map<String,Object>> schedule(SessionUser user,String warehouseId) {
        long warehouse=identifier(warehouseId);support.access(user,warehouse);var now=support.now();var today=support.today();
        return checks.schedule(warehouse).stream().map(row->{
            Object last=row.get("thoi_diem_kiem_tra_gan_nhat");
            var base=((java.sql.Timestamp)(last==null?row.get("received_at"):last)).toLocalDateTime().toInstant(ZoneOffset.UTC);
            int interval=((Number)row.get("chu_ky_kiem_tra_ngay")).intValue();
            var due=base.plus(Duration.ofDays(interval));var dueDate=businessDate(due);
            // Lô hết hạn không cần kiểm tra định kỳ nữa mà cần lập phiếu kiểm kê (lý do Hết hạn) để loại khỏi tồn.
            String state=date(row,"han_su_dung").isBefore(today)?"EXPIRED":last==null&&due.isBefore(now)?"NEVER_OVERDUE":last==null?"NEVER":due.isBefore(now)?"OVERDUE":dueDate.equals(today)?"DUE_TODAY":"OK";
            return map("lotId",id(row,"lo_hang_id"),"batchCode",row.get("ma_lo"),"product",product(row),"categoryName",row.get("ten_nhom_hang"),"intervalDays",interval,
                "qualityStatus",row.get("trang_thai_chat_luong"),"grade",row.get("hang_chat_luong"),"expiryDate",date(row,"han_su_dung").toString(),"quantityOnHand",quantity(amount(row,"on_hand")),
                "lastCheckedAt",time(last),"receivedAt",time(row.get("received_at")),"dueAt",due.toString(),"dueDate",dueDate.toString(),"state",state,"lotVersion",id(row,"phien_ban"));
        }).sorted(Comparator.comparing((Map<String,Object> row)->!"EXPIRED".equals(row.get("state"))).thenComparing(row->(String)row.get("dueAt"))).toList();
    }

    public List<Map<String,Object>> intervals(SessionUser user) {
        stock.current(user);
        return checks.intervals().stream().map(row->map("categoryId",id(row,"nhom_hang_id"),"code",row.get("ma_nhom_hang"),"name",row.get("ten_nhom_hang"),"intervalDays",row.get("chu_ky_kiem_tra_ngay"),"isActive",row.get("dang_hoat_dong"))).toList();
    }
    @Transactional public List<Map<String,Object>> interval(SessionUser user,long category,QualityDtos.Interval input) {
        requireManager(stock.current(user));checks.interval(category,input.days());return intervals(user);
    }

    /** Báo cáo: tỷ lệ không đạt theo mặt hàng và thời gian lưu kho, đơn thiếu hàng, xuất theo khách hàng. */
    public Map<String,Object> summary(SessionUser user,String warehouseId,LocalDate from,LocalDate to) {
        long warehouse=identifier(warehouseId);support.access(user,warehouse);
        var end=to==null?support.today():to;var start=from==null?end.minusDays(89):from;
        if(start.isAfter(end)||start.isBefore(end.minusYears(2))) throw ApiException.invalid("Khoảng thời gian không hợp lệ (tối đa 2 năm).");
        var lower=QualityRepository.utc(start.atStartOfDay(BUSINESS_ZONE).toInstant());var upper=QualityRepository.utc(end.plusDays(1).atStartOfDay(BUSINESS_ZONE).toInstant());
        return map("from",start.toString(),"to",end.toString(),
            "byProduct",checks.failureByProduct(warehouse,lower,upper).stream().map(row->map("product",product(row),"total",number(row,"total"),"failed",number(row,"failed"),"failureRate",rate(row,"failed","total"),
                "exportTotal",number(row,"export_total"),"exportFailed",number(row,"export_failed"),"exportFailureRate",rate(row,"export_failed","export_total"))).toList(),
            "byStorageAge",checks.failureByStorageAge(warehouse,lower,upper).stream().map(row->map("bucket",row.get("bucket"),"total",number(row,"total"),"failed",number(row,"failed"),"failureRate",rate(row,"failed","total"))).toList(),
            "shortages",checks.shortages(warehouse,lower,upper).stream().map(row->map("requestId",id(row,"yeu_cau_id"),"requestCode",row.get("ma_yeu_cau"),"status",row.get("trang_thai"),"customerName",row.get("ten_doi_tac"),"product",product(row),
                "requestedQuantity",quantity(amount(row,"so_luong_yeu_cau")),"approvedQuantity",row.get("so_luong_duyet")==null?null:quantity(amount(row,"so_luong_duyet")),"issuedQuantity",row.get("so_luong_thuc_xuat")==null?null:quantity(amount(row,"so_luong_thuc_xuat")))).toList(),
            "issuedByCustomer",checks.issuedByCustomer(warehouse,lower,upper).stream().map(row->map("customerId",id(row,"doi_tac_id"),"customerCode",row.get("ma_doi_tac"),"customerName",row.get("ten_doi_tac"),"product",product(row),
                "requestCount",number(row,"request_count"),"issuedQuantity",quantity(amount(row,"issued")))).toList());
    }
    private static String rate(Map<String,Object> row,String part,String whole) {
        long total=number(row,whole);
        return total==0?null:BigDecimal.valueOf(number(row,part)*100).divide(BigDecimal.valueOf(total),1,java.math.RoundingMode.HALF_UP).toPlainString();
    }

    private Map<String,Object> view(Map<String,Object> row,boolean details) {
        var result=map("id",id(row,"phieu_kiem_tra_id"),"code",row.get("ma_phieu_kiem_tra"),"warehouseId",id(row,"kho_id"),"lotId",id(row,"lo_hang_id"),"batchCode",row.get("ma_lo"),
            "expiryDate",date(row,"han_su_dung").toString(),"product",product(row),"checkType",row.get("loai_kiem_tra"),
            "requestId",row.get("yeu_cau_id")==null?null:id(row,"yeu_cau_id"),"requestCode",row.get("ma_yeu_cau"),"result",row.get("ket_qua"),"grade",row.get("hang_ket_luan"),
            "failureAction",row.get("xu_ly_khong_dat"),"sampleRate",plain(row.get("ty_le_mau")),"weighedQuantity",row.get("so_luong_can_lai")==null?null:quantity(amount(row,"so_luong_can_lai")),
            "temperature",plain(row.get("nhiet_do")),"humidity",plain(row.get("do_am")),"note",row.get("ghi_chu"),
            "checkedBy",id(row,"nguoi_kiem_tra"),"checkedByName",row.get("inspector_name"),"checkedAt",time(row.get("thoi_diem_kiem_tra")));
        if(details) result.put("criteria",checks.criteria(number(row,"phieu_kiem_tra_id")).stream().map(item->map("code",item.get("tieu_chi"),"value",item.get("gia_tri_do"),"passed",item.get("dat"))).toList());
        return result;
    }
    private static String plain(Object value) {return value==null?null:((BigDecimal)value).toPlainString();}
}
