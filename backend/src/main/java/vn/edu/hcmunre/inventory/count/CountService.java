package vn.edu.hcmunre.inventory.count;

import java.math.BigDecimal;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hcmunre.inventory.auth.SessionUser;
import vn.edu.hcmunre.inventory.common.*;
import vn.edu.hcmunre.inventory.inventory.*;
import static vn.edu.hcmunre.inventory.inventory.StockViews.*;
import static vn.edu.hcmunre.inventory.inventory.StockSupport.*;
import static vn.edu.hcmunre.inventory.inventory.DocumentRepository.Kind.COUNT;

@Service @Transactional(readOnly=true)
public class CountService {
    private final CountRepository counts;
    private final DocumentRepository documents;
    private final StockRepository stock;
    private final StockSupport support;
    private final InventoryLock locks;
    public CountService(CountRepository counts,DocumentRepository documents,StockRepository stock,StockSupport support,InventoryLock locks) {this.counts=counts;this.documents=documents;this.stock=stock;this.support=support;this.locks=locks;}
    public PageResponse<Map<String,Object>> list(SessionUser user,String warehouse,int page,int size,DocumentFilter filter) {long id=identifier(warehouse);support.access(user,id);pagination(page,size);return documents.list(COUNT,id,page,size,filter);}
    public Map<String,Object> get(SessionUser user,long id) {var row=documents.header(COUNT,id,false);return view(row,support.access(user,number(row,"kho_id")));}
    @Transactional public Map<String,Object> snapshot(SessionUser user,CountDtos.Snapshot input) {
        locks.stockGate();long warehouse=identifier(input.warehouseId());var current=support.access(user,warehouse);support.activeWarehouse(warehouse);
        // Prevent a concurrent receipt from introducing a product after the product list is read.
        Long product=input.productId()==null||input.productId().isBlank()?null:identifier(input.productId());
        Long location=input.locationId()==null||input.locationId().isBlank()?null:identifier(input.locationId());
        if(location!=null&&number(stock.location(location),"kho_id")!=warehouse)throw ApiException.invalid("Vị trí không thuộc kho kiểm kê.");
        if(product!=null)stock.product(product);
        locks.warehouse(warehouse,true);var rows=stock.snapshot(warehouse,product,location);
        if(rows.isEmpty()) throw ApiException.invalid("Kho chưa có số dư để kiểm kê. Hãy ghi sổ nhập kho trước.");
        if(rows.size()>1000) throw ApiException.invalid("Kho có hơn 1.000 số dư; cần chia phạm vi kiểm kê trước khi tạo phiếu.");
        long id=counts.create(code("KK-"),warehouse,input.note(),current.id());for(var row:rows) counts.snapshot(id,row);
        return view(documents.header(COUNT,id,false),current);
    }
    @Transactional public Map<String,Object> save(SessionUser user,long id,CountDtos.Write input) {
        locks.stockGate();var initial=documents.header(COUNT,id,false);long warehouse=number(initial,"kho_id");var current=support.access(user,warehouse);locks.warehouse(warehouse,false);
        var row=documents.header(COUNT,id,true);draft(row,current,input.expectedVersion());
        var lines=counts.lines(id);var byId=new HashMap<Long,Map<String,Object>>();for(var line:lines) byId.put(number(line,"chi_tiet_kiem_ke_id"),line);
        var seen=new HashSet<Long>();
        for(var item:input.lines()) {
            long lineId=identifier(item.id());var line=byId.get(lineId);
            if(line==null||!seen.add(lineId)) throw ApiException.invalid("Dòng kiểm kê không thuộc phiếu hoặc bị trùng.");
            boolean empty=item.countedQuantity()==null||item.countedQuantity().isBlank();
            BigDecimal actual=empty?null:decimal(item.countedQuantity(),((Number)line.get("so_chu_so_thap_phan")).intValue(),true);
            if(actual!=null)reason(actual,amount(line,"so_luong_so_sach"),item.reasonCode(),item.reason());
            counts.line(lineId,actual,empty?null:item.reasonCode(),empty?null:item.reason());
        }counts.edit(id,input.note());return view(documents.header(COUNT,id,false),current);
    }
    private void reason(BigDecimal actual,BigDecimal book,String code,String text) {
        int delta=actual.compareTo(book);
        if(delta!=0&&code==null) throw ApiException.invalid("Chênh lệch cần chọn lý do.");
        if("OTHER".equals(code)&&(text==null||text.isBlank())) throw ApiException.invalid("Lý do khác cần giải thích.");
        if(delta>0&&!Set.of("COUNT_ERROR","OTHER").contains(code==null?"":code)) throw ApiException.invalid("Chênh lệch tăng chỉ dùng sai số kiểm đếm hoặc lý do khác.");
    }
    @Transactional public Map<String,Object> action(SessionUser user,long id,String expected,boolean posted) {
        locks.stockGate();var first=documents.header(COUNT,id,false);long warehouse=number(first,"kho_id");var current=support.access(user,warehouse);locks.warehouse(warehouse,false);var row=documents.header(COUNT,id,true);
        var eventTime=support.now();
        if(posted) {
            requireManager(current);if("POSTED".equals(row.get("trang_thai"))) return view(row,current);draft(row,current,expected);
            var initial=counts.lines(id);locks.products(warehouse,initial.stream().map(line->number(line,"san_pham_id")).toList());support.activeWarehouse(warehouse);
            var lines=counts.lines(id);
            for(var line:lines) {
                if(line.get("so_luong_thuc_te")==null) throw ApiException.invalid("Chưa kiểm đếm đầy đủ tất cả các dòng.");
                if(number(line,"current_balance_version")!=number(line,"phien_ban_ton_khi_chup")||amount(line,"so_luong_ton").compareTo(amount(line,"so_luong_so_sach"))!=0) throw conflict("SNAPSHOT_STALE","Tồn kho đã thay đổi sau khi chụp. Số kiểm đếm được giữ lại; hãy đối chiếu rồi tạo phiếu kiểm kê mới.");
                // Existing physical stock may need disposal after a product is discontinued.
                if(amount(line,"so_luong_thuc_te").compareTo(amount(line,"so_luong_so_sach"))>0) {
                    support.activeProduct(number(line,"san_pham_id"));support.location(number(line,"vi_tri_id"),warehouse);
                }
                decimal(amount(line,"so_luong_thuc_te").toPlainString(),((Number)line.get("so_chu_so_thap_phan")).intValue(),true);
                reason(amount(line,"so_luong_thuc_te"),amount(line,"so_luong_so_sach"),(String)line.get("ma_ly_do"),(String)line.get("ly_do"));
            }
            eventTime=support.now();
            for(var line:lines) {
                BigDecimal delta=amount(line,"so_luong_thuc_te").subtract(amount(line,"so_luong_so_sach"));
                if(delta.signum()!=0) stock.change(number(line,"lo_hang_id"),number(line,"vi_tri_id"),delta,number(line,"phien_ban_ton_khi_chup"),"chi_tiet_kiem_ke_id",number(line,"chi_tiet_kiem_ke_id"),current.id(),eventTime);
            }
        }else draft(row,current,expected);
        documents.finish(COUNT,id,posted,current.id(),eventTime);return view(documents.header(COUNT,id,false),current);
    }
    private Map<String,Object> view(Map<String,Object> row,SessionUser user) {
        var result=documents.viewHeader(COUNT,row,user);
        var lines=counts.lines(number(row,"phieu_kiem_ke_id"));
        long counted=lines.stream().filter(line->line.get("so_luong_thuc_te")!=null).count();result.put("countedLines",counted);result.put("totalLines",lines.size());
        result.put("canPost",Boolean.TRUE.equals(result.get("canPost"))&&counted==lines.size());
        result.put("lines",lines.stream().map(line->{
            BigDecimal actual=(BigDecimal)line.get("so_luong_thuc_te"),book=amount(line,"so_luong_so_sach");
            var view=map("id",id(line,"chi_tiet_kiem_ke_id"),"product",product(line),"lotId",id(line,"lo_hang_id"),"locationId",id(line,"vi_tri_id"),"batchCode",line.get("ma_lo"),"locationCode",line.get("ma_vi_tri"),"expiryDate",date(line,"han_su_dung").toString(),"bookQuantity",quantity(book),"countedQuantity",actual==null?null:quantity(actual),"variance",actual==null?null:quantity(actual.subtract(book)),"balanceVersion",id(line,"phien_ban_ton_khi_chup"),"reasonCode",line.get("ma_ly_do"),"reason",line.get("ly_do"));
            if(manager(user)) {view.put("unitCost",money(amount(line,"don_gia_nhap")));view.put("varianceValue",actual==null?null:money(actual.subtract(book).multiply(amount(line,"don_gia_nhap"))));}return view;
        }).toList());return result;
    }
}
