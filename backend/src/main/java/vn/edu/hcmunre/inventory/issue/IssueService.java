package vn.edu.hcmunre.inventory.issue;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hcmunre.inventory.auth.SessionUser;
import vn.edu.hcmunre.inventory.common.*;
import vn.edu.hcmunre.inventory.inventory.*;
import vn.edu.hcmunre.inventory.request.RequestIssueLink;
import static vn.edu.hcmunre.inventory.inventory.StockViews.*;
import static vn.edu.hcmunre.inventory.inventory.StockSupport.*;
import static vn.edu.hcmunre.inventory.inventory.DocumentRepository.Kind.ISSUE;

@Service @Transactional(readOnly=true)
public class IssueService {
    private final IssueRepository issues;
    private final DocumentRepository documents;
    private final StockRepository stock;
    private final StockSupport support;
    private final InventoryLock locks;
    private final RequestIssueLink requests;
    public IssueService(IssueRepository issues,DocumentRepository documents,StockRepository stock,StockSupport support,InventoryLock locks,RequestIssueLink requests) {
        this.issues=issues;this.documents=documents;this.stock=stock;this.support=support;this.locks=locks;this.requests=requests;
    }
    /** Lô tồn của sản phẩm; với phiếu lập từ yêu cầu, lô không đúng hạng/hạn dùng khách cần bị coi là không đủ điều kiện. */
    private List<Map<String,Object>> candidates(long warehouse,long product,LocalDate today,Map<Long,RequestIssueLink.Criteria> criteria) {
        var rows=stock.candidates(warehouse,product,today);
        var rule=criteria==null?null:criteria.get(product);
        if(rule==null) return rows;
        return rows.stream().map(row->{
            if(number(row,"eligible")!=1||rule.accepts(row,today)) return row;
            Map<String,Object> copy=new LinkedHashMap<>(row);copy.put("eligible",0);return copy;
        }).toList();
    }
    public PageResponse<Map<String,Object>> list(SessionUser user,String warehouse,int page,int size,DocumentFilter filter) {
        long id=identifier(warehouse);support.access(user,id);pagination(page,size);return documents.list(ISSUE,id,page,size,filter);
    }
    public Map<String,Object> get(SessionUser user,long id) {
        var row=documents.header(ISSUE,id,false);return view(row,support.access(user,number(row,"kho_id")));
    }
    private void mode(SessionUser user,IssueDtos.Write input) {
        if("MANUAL".equals(input.allocationMode())) {
            requireManager(user);
            if(input.manualReason()==null||input.manualReason().isBlank()) throw ApiException.invalid("Chọn lô thủ công cần lý do.");
        }
    }
    private Map<Long,BigDecimal> validate(IssueDtos.Write input) {
        var result=new LinkedHashMap<Long,BigDecimal>();
        for(var line:input.lines()) {
            long product=identifier(line.productId());var data=support.activeProduct(product);
            if(result.put(product,decimal(line.quantity(),((Number)data.get("so_chu_so_thap_phan")).intValue(),false))!=null) throw ApiException.invalid("Mỗi sản phẩm chỉ xuất hiện một lần trong phiếu xuất.");
        }return result;
    }
    @Transactional public Map<String,Object> save(SessionUser user,Long id,IssueDtos.Write input) {return persist(user,id,input,null);}
    /** Lập phiếu xuất nháp từ yêu cầu đã duyệt; được gọi bởi RequestService trong cùng transaction. */
    @Transactional public Map<String,Object> saveForRequest(SessionUser user,long request,IssueDtos.Write input) {return persist(user,null,input,request);}
    private Map<String,Object> persist(SessionUser user,Long id,IssueDtos.Write input,Long request) {
        locks.stockGate();long warehouse=identifier(input.warehouseId());var current=support.access(user,warehouse);mode(current,input);locks.warehouse(warehouse,false);
        if(id!=null) {
            var old=documents.header(ISSUE,id,true);
            if(RequestIssueLink.requestOf(old)!=null) throw RequestIssueLink.notEditable();
            if(number(old,"kho_id")!=warehouse) throw ApiException.invalid("Không đổi kho của phiếu đã tạo.");draft(old,current,input.expectedVersion());
        }
        support.activeWarehouse(warehouse);long customer=identifier(input.customerId());stock.partner(false,customer);var quantities=validate(input);
        var criteria=request==null?null:requests.criteria(request);
        Map<Long,List<FefoAllocator.Allocation>> planned=new LinkedHashMap<>();
        if("MANUAL".equals(input.allocationMode())) {
            locks.products(warehouse,quantities.keySet());
            var today=support.today();
            for(var line:input.lines()) planned.put(identifier(line.productId()),manual(warehouse,line,today,criteria));
        }
        long issue;
        if(id==null) {
            issue=issues.create(code("PX-"),warehouse,customer,input.allocationMode(),input.manualReason(),input.note(),current.id());
            if(request!=null) requests.attach(issue,request);
        }
        else {issue=id;issues.edit(id,customer,input.allocationMode(),input.manualReason(),input.note());}
        for(var entry:quantities.entrySet()) {
            long line=issues.line(issue,entry.getKey(),entry.getValue());
            for(var allocation:planned.getOrDefault(entry.getKey(),List.of())) issues.allocation(line,allocation.lotId(),allocation.locationId(),allocation.quantity(),allocation.balanceVersion());
        }
        return view(documents.header(ISSUE,issue,false),current);
    }
    /** Tồn hợp lệ còn lại sau khi trừ phần giữ cho các đơn khách khác phải đủ cho số lượng xuất. */
    private void ensureNotHeld(long warehouse,long product,BigDecimal quantity,LocalDate today,Long request) {
        var held=requests.held(warehouse,product,request);
        if(held==null||held.signum()==0) return;
        var eligible=stock.candidates(warehouse,product,today).stream().filter(row->number(row,"eligible")==1).map(row->amount(row,"so_luong_ton")).reduce(BigDecimal.ZERO,BigDecimal::add);
        var free=eligible.subtract(held).max(BigDecimal.ZERO);
        if(quantity.compareTo(free)>0) throw conflict("HELD_FOR_REQUESTS","Không đủ tồn: "+quantity(held)+" đang giữ cho đơn khách đã duyệt. Có thể xuất: "+quantity(free)+".");
    }
    private List<FefoAllocator.Allocation> auto(long warehouse,long product,BigDecimal quantity,List<Map<String,Object>> rows,LocalDate today) {
        var candidates=rows.stream().map(row->new FefoAllocator.Candidate(number(row,"lo_hang_id"),number(row,"vi_tri_id"),date(row,"han_su_dung"),((Timestamp)row.get("thoi_diem_ghi_so")).toLocalDateTime().toInstant(java.time.ZoneOffset.UTC),amount(row,"so_luong_ton"),number(row,"phien_ban"),number(row,"eligible")==1)).toList();
        try {return FefoAllocator.allocate((String)support.activeProduct(product).get("nguyen_tac_xuat"),quantity,today,candidates);}
        catch(FefoAllocator.InsufficientStock ex) {throw conflict("INSUFFICIENT_STOCK","Không đủ tồn hợp lệ. Có thể xuất: "+quantity(ex.available)+".");}
    }
    private List<FefoAllocator.Allocation> manual(long warehouse,IssueDtos.Line input,LocalDate today,Map<Long,RequestIssueLink.Criteria> criteria) {
        long product=identifier(input.productId());var data=support.activeProduct(product);int places=((Number)data.get("so_chu_so_thap_phan")).intValue();
        var candidates=candidates(warehouse,product,today,criteria);var result=new ArrayList<FefoAllocator.Allocation>();var seen=new HashSet<String>();BigDecimal sum=BigDecimal.ZERO;
        if(input.allocations()==null||input.allocations().isEmpty()) throw ApiException.invalid("Chưa chọn phân bổ lô.");
        for(var item:input.allocations()) {
            long lot=identifier(item.lotId()),location=identifier(item.locationId()),version=version(item.balanceVersion());
            if(!seen.add(lot+":"+location)) throw ApiException.invalid("Lô/vị trí bị trùng.");
            var row=candidates.stream().filter(candidate->number(candidate,"lo_hang_id")==lot&&number(candidate,"vi_tri_id")==location).findFirst().orElseThrow(()->ApiException.invalid("Lô không thuộc sản phẩm/kho."));
            BigDecimal take=decimal(item.quantity(),places,false);
            if(number(row,"eligible")!=1||number(row,"phien_ban")!=version||amount(row,"so_luong_ton").compareTo(take)<0) throw conflict("BALANCE_CHANGED","Phân bổ thủ công đã cũ hoặc lô không đủ điều kiện.");
            result.add(new FefoAllocator.Allocation(lot,location,take,version));sum=sum.add(take);
        }
        if(sum.compareTo(decimal(input.quantity(),places,false))!=0) throw ApiException.invalid("Tổng phân bổ phải bằng số lượng yêu cầu.");return result;
    }
    public Map<String,Object> preview(SessionUser user,IssueDtos.Write input) {
        long warehouse=identifier(input.warehouseId());var current=support.access(user,warehouse);support.activeWarehouse(warehouse);var quantities=validate(input);var today=support.today();
        var lines=new ArrayList<Map<String,Object>>();
        for(var entry:quantities.entrySet()) {
            var rows=stock.candidates(warehouse,entry.getKey(),today);var eligible=rows.stream().filter(row->number(row,"eligible")==1).map(row->amount(row,"so_luong_ton")).reduce(BigDecimal.ZERO,BigDecimal::add);
            // Phiếu xuất trực tiếp không được lấy phần đang giữ cho đơn khách đã duyệt.
            var held=requests.held(warehouse,entry.getKey(),null);var available=eligible.subtract(held).max(BigDecimal.ZERO);
            var candidates=rows.stream().filter(row->number(row,"eligible")==1).map(row->allocationView(row,amount(row,"so_luong_ton"),number(row,"phien_ban"),manager(current))).toList();
            var allocations=available.compareTo(entry.getValue())<0?List.<Map<String,Object>>of():auto(warehouse,entry.getKey(),entry.getValue(),rows,today).stream().map(item->allocationView(find(rows,item),item.quantity(),item.balanceVersion(),manager(current))).toList();
            lines.add(map("productId",entry.getKey().toString(),"availableQuantity",quantity(available),"heldQuantity",quantity(held),"eligibleQuantity",quantity(eligible),"sufficient",available.compareTo(entry.getValue())>=0,"candidates",candidates,"allocations",allocations));
        }return map("businessDate",today.toString(),"reserved",false,"lines",lines);
    }
    private Map<String,Object> find(List<Map<String,Object>> rows,FefoAllocator.Allocation item) {return rows.stream().filter(row->number(row,"lo_hang_id")==item.lotId()&&number(row,"vi_tri_id")==item.locationId()).findFirst().orElseThrow();}
    private Map<String,Object> allocationView(Map<String,Object> row,BigDecimal take,long version,boolean prices) {
        var result=map("lotId",id(row,"lo_hang_id"),"locationId",id(row,"vi_tri_id"),"batchCode",row.get("ma_lo"),"locationCode",row.get("ma_vi_tri"),"expiryDate",date(row,"han_su_dung").toString(),"quantity",quantity(take),"balanceVersion",""+version);
        if(prices) {result.put("unitCost",money(amount(row,"don_gia_nhap")));result.put("lineTotal",money(take.multiply(amount(row,"don_gia_nhap"))));}return result;
    }
    @Transactional public Map<String,Object> action(SessionUser user,long id,String expected,boolean posted) {
        locks.stockGate();var initial=documents.header(ISSUE,id,false);long warehouse=number(initial,"kho_id");var current=support.access(user,warehouse);locks.warehouse(warehouse,false);var row=documents.header(ISSUE,id,true);
        Instant eventTime;
        if(posted) {
            requireManager(current);if("POSTED".equals(row.get("trang_thai"))) return view(row,current);draft(row,current,expected);
            var lines=issues.lines(id);locks.products(warehouse,lines.stream().map(line->number(line,"san_pham_id")).toList());support.activeWarehouse(warehouse);stock.partner(false,number(row,"khach_hang_id"));
            eventTime=support.now();var today=businessDate(eventTime);
            var request=RequestIssueLink.requestOf(row);var criteria=request==null?null:requests.criteria(request);
            var plans=new LinkedHashMap<Long,List<FefoAllocator.Allocation>>();
            for(var line:lines) {
                long product=number(line,"san_pham_id"),lineId=number(line,"chi_tiet_xuat_id");var data=support.activeProduct(product);decimal(amount(line,"so_luong_yeu_cau").toPlainString(),((Number)data.get("so_chu_so_thap_phan")).intValue(),false);
                if("AUTO".equals(row.get("che_do_phan_bo"))) plans.put(lineId,auto(warehouse,product,amount(line,"so_luong_yeu_cau"),candidates(warehouse,product,today,criteria),today));
                else plans.put(lineId,manual(warehouse,new IssueDtos.Line(""+product,amount(line,"so_luong_yeu_cau").toPlainString(),issues.allocations(lineId).stream().map(a->new IssueDtos.Allocation(id(a,"lo_hang_id"),id(a,"vi_tri_id"),amount(a,"so_luong").toPlainString(),id(a,"phien_ban_ton_da_xem"))).toList()),today,criteria));
            }
            // Không xuất vào phần đang giữ cho đơn khách khác (phiếu trực tiếp: mọi đơn; phiếu từ yêu cầu: trừ đơn của chính nó).
            for(var line:lines) ensureNotHeld(warehouse,number(line,"san_pham_id"),amount(line,"so_luong_yeu_cau"),today,request);
            // Phiếu lập từ yêu cầu: bắt buộc mọi lô sẽ xuất có phiếu kiểm tra chất lượng lúc xuất đạt.
            if(request!=null) requests.beforePost(request,plans.values().stream().flatMap(List::stream).map(FefoAllocator.Allocation::lotId).toList());
            for(var plan:plans.entrySet()) {
                var saved=issues.allocations(plan.getKey());
                for(var allocation:plan.getValue()) {
                    long allocationId="AUTO".equals(row.get("che_do_phan_bo"))?issues.allocation(plan.getKey(),allocation.lotId(),allocation.locationId(),allocation.quantity(),allocation.balanceVersion()):number(saved.stream().filter(a->number(a,"lo_hang_id")==allocation.lotId()&&number(a,"vi_tri_id")==allocation.locationId()).findFirst().orElseThrow(),"phan_bo_xuat_id");
                    stock.change(allocation.lotId(),allocation.locationId(),allocation.quantity().negate(),allocation.balanceVersion(),"phan_bo_xuat_id",allocationId,current.id(),eventTime);
                }
            }
        }else {draft(row,current,expected);eventTime=support.now();}
        documents.finish(ISSUE,id,posted,current.id(),eventTime);
        var request=RequestIssueLink.requestOf(row);
        if(request!=null) {if(posted) requests.afterPost(request,id);else requests.afterCancel(request);}
        return view(documents.header(ISSUE,id,false),current);
    }
    /** Danh sách lô dự kiến xuất của phiếu nháp lập từ yêu cầu (để kiểm tra chất lượng trước khi ghi sổ). */
    public Map<String,Object> requestPlan(long issueId) {
        var row=documents.header(ISSUE,issueId,false);var request=RequestIssueLink.requestOf(row);
        if(request==null) throw ApiException.invalid("Phiếu xuất không lập từ yêu cầu.");
        long warehouse=number(row,"kho_id");var today=support.today();var criteria=requests.criteria(request);
        var result=new ArrayList<Map<String,Object>>();var shortages=new ArrayList<Map<String,Object>>();
        for(var line:issues.lines(issueId)) {
            long product=number(line,"san_pham_id");BigDecimal quantity=amount(line,"so_luong_yeu_cau");
            List<Map<String,Object>> rows=candidates(warehouse,product,today,criteria);List<FefoAllocator.Allocation> plan;
            if("AUTO".equals(row.get("che_do_phan_bo"))) {
                try {plan=FefoAllocator.allocate((String)support.activeProduct(product).get("nguyen_tac_xuat"),quantity,today,rows.stream().map(c->new FefoAllocator.Candidate(number(c,"lo_hang_id"),number(c,"vi_tri_id"),date(c,"han_su_dung"),((Timestamp)c.get("thoi_diem_ghi_so")).toLocalDateTime().toInstant(java.time.ZoneOffset.UTC),amount(c,"so_luong_ton"),number(c,"phien_ban"),number(c,"eligible")==1)).toList());}
                catch(FefoAllocator.InsufficientStock ex) {shortages.add(map("productId",""+product,"product",product(line),"requested",quantity(quantity),"available",quantity(ex.available)));continue;}
            } else plan=issues.allocations(number(line,"chi_tiet_xuat_id")).stream().map(a->new FefoAllocator.Allocation(number(a,"lo_hang_id"),number(a,"vi_tri_id"),amount(a,"so_luong"),number(a,"phien_ban_ton_da_xem"))).toList();
            for(var item:plan) {
                var lot=rows.stream().filter(c->number(c,"lo_hang_id")==item.lotId()&&number(c,"vi_tri_id")==item.locationId()).findFirst();
                result.add(map("productId",""+product,"product",product(line),"lotId",""+item.lotId(),"locationId",""+item.locationId(),"batchCode",lot.map(c->c.get("ma_lo")).orElse(null),"locationCode",lot.map(c->c.get("ma_vi_tri")).orElse(null),
                    "expiryDate",lot.map(c->date(c,"han_su_dung").toString()).orElse(null),"grade",lot.map(c->c.get("hang_chat_luong")).orElse(null),"quantity",quantity(item.quantity()),
                    "stillEligible",lot.map(c->number(c,"eligible")==1).orElse(false),"exportCheckPassed",requests.passedExportCheck(item.lotId(),request)));
            }
        }
        return map("issueId",""+issueId,"issueCode",row.get("ma_phieu_xuat"),"allocationMode",row.get("che_do_phan_bo"),"lots",result,"shortages",shortages);
    }
    private Map<String,Object> view(Map<String,Object> row,SessionUser user) {
        var result=documents.viewHeader(ISSUE,row,user);result.putAll(map("customerId",id(row,"khach_hang_id"),"customerName",issues.customerName(number(row,"khach_hang_id")),"allocationMode",row.get("che_do_phan_bo"),"manualReason",row.get("ly_do_chon_thu_cong")));
        var request=RequestIssueLink.requestOf(row);
        result.put("requestId",request==null?null:request.toString());
        if(request!=null) {
            // Không sửa trực tiếp phiếu lập từ yêu cầu, nhưng vẫn được hủy nháp (người lập hoặc quản lý) để lập lại.
            result.put("canCancel",Boolean.TRUE.equals(result.get("canEdit")));
            result.put("canEdit",false);
        }
        result.put("lines",issues.lines(number(row,"phieu_xuat_id")).stream().map(line->map("id",id(line,"chi_tiet_xuat_id"),"productId",id(line,"san_pham_id"),"product",product(line),"quantity",quantity(amount(line,"so_luong_yeu_cau")),"allocations",issues.allocations(number(line,"chi_tiet_xuat_id")).stream().map(a->allocationView(a,amount(a,"so_luong"),number(a,"phien_ban_ton_da_xem"),manager(user))).toList())).toList());return result;
    }
}
