package vn.edu.hcmunre.inventory.receipt;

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

@Service @Transactional(readOnly=true)
public class ReceiptService {
    private final ReceiptRepository receipts;
    private final StockRepository stock;
    private final StockSupport support;
    private final InventoryLock locks;
    public ReceiptService(ReceiptRepository receipts,StockRepository stock,StockSupport support,InventoryLock locks) { this.receipts=receipts;this.stock=stock;this.support=support;this.locks=locks; }
    public PageResponse<Map<String,Object>> list(SessionUser user,String warehouse,int page,int size,DocumentFilter filter) {
        long id=identifier(warehouse);support.access(user,id);pagination(page,size);return receipts.list(id,page,size,filter);
    }
    public Map<String,Object> get(SessionUser user,long id) {
        var row=receipts.header(id,false);return view(row,support.access(user,number(row,"kho_id")));
    }
    @Transactional public Map<String,Object> save(SessionUser user,Long id,ReceiptDtos.Write input) {
        locks.stockGate();long warehouse=identifier(input.warehouseId());var current=support.access(user,warehouse);locks.warehouse(warehouse,false);
        if (id != null) {
            var previous=receipts.header(id,true);
            if (number(previous,"kho_id") != warehouse) throw ApiException.invalid("Không đổi kho của phiếu đã tạo.");
            draft(previous,current,input.expectedVersion());
        }
        support.activeWarehouse(warehouse);long supplier=identifier(input.supplierId());stock.partner(true,supplier);
        var validated=new ArrayList<Validated>();var today=support.today();
        for (var line : input.lines()) validated.add(validate(line,warehouse,today));
        long receipt;
        if (id == null) receipt=receipts.create(code("PN-"),warehouse,supplier,input.note(),current.id());
        else { receipt=id;receipts.clearLines(id);receipts.edit(id,supplier,input.note()); }
        for (var line:validated) receipts.add(receipt,code("LO-"),line.product,line.location,line.input,line.quantity,line.cost);
        return view(receipts.header(receipt,false),current);
    }
    private Validated validate(ReceiptDtos.Line line,long warehouse,LocalDate today) {
        long product=identifier(line.productId()), location=identifier(line.locationId());
        var data=support.activeProduct(product);support.location(location,warehouse);
        if (line.manufacturedDate().isAfter(line.expiryDate()) || line.manufacturedDate().isAfter(today) || line.expiryDate().isBefore(today)) throw ApiException.invalid("Ngày sản xuất/hạn dùng không hợp lệ hoặc lô đã hết hạn.");
        var quantity=decimal(line.quantity(),((Number)data.get("so_chu_so_thap_phan")).intValue(),false);var cost=decimal(line.unitCost(),2,true);
        // Chặn nhập nhầm số quá lớn (ví dụ 10.000.000.000 kg) làm sai tồn và giá trị tồn.
        if(quantity.compareTo(MAX_LINE_QUANTITY)>0) throw ApiException.invalid("Số lượng mỗi dòng nhập tối đa "+MAX_LINE_QUANTITY.toPlainString()+". Kiểm tra lại số đã nhập.");
        if(cost.compareTo(MAX_UNIT_COST)>0) throw ApiException.invalid("Đơn giá nhập tối đa "+MAX_UNIT_COST.toPlainString()+" ₫. Kiểm tra lại số đã nhập.");
        return new Validated(product,location,line,quantity,cost);
    }
    public static final BigDecimal MAX_LINE_QUANTITY=new BigDecimal("1000000"),MAX_UNIT_COST=new BigDecimal("100000000");
    @Transactional public Map<String,Object> action(SessionUser user,long id,String expected,boolean posted) {
        locks.stockGate();var initial=receipts.header(id,false);long warehouse=number(initial,"kho_id");var current=support.access(user,warehouse);locks.warehouse(warehouse,false);var row=receipts.header(id,true);
        Instant eventTime;
        if (posted) {
            requireManager(current);
            if ("POSTED".equals(row.get("trang_thai"))) return view(row,current);
            draft(row,current,expected);
            var lines=receipts.lines(id);locks.products(warehouse,lines.stream().map(line -> number(line,"san_pham_id")).toList());
            current=support.access(user,warehouse);requireManager(current);support.activeWarehouse(warehouse);stock.partner(true,number(row,"nha_cung_cap_id"));
            eventTime=support.now();var today=businessDate(eventTime);
            for (var line:lines) {
                validate(new ReceiptDtos.Line(id(line,"san_pham_id"),id(line,"vi_tri_id"),(String)line.get("ma_lo_nha_cung_cap"),date(line,"ngay_san_xuat"),date(line,"han_su_dung"),amount(line,"so_luong").toPlainString(),amount(line,"don_gia_nhap").toPlainString()),warehouse,today);
                stock.receive(number(line,"lo_hang_id"),number(line,"vi_tri_id"),amount(line,"so_luong"),number(line,"chi_tiet_nhap_id"),current.id(),eventTime);
            }
        } else {draft(row,current,expected);eventTime=support.now();}
        receipts.finish(id,posted,current.id(),eventTime);return view(receipts.header(id,false),current);
    }
    private Map<String,Object> view(Map<String,Object> row,SessionUser user) {
        var result=header(row,"phieu_nhap");result.put("supplierId",id(row,"nha_cung_cap_id"));result.put("supplierName",row.get("ten_nha_cung_cap"));
        boolean prices=manager(user) || number(row,"nguoi_tao")==user.id();
        boolean editable="DRAFT".equals(row.get("trang_thai"))&&!Boolean.TRUE.equals(row.get("da_huy"));
        result.put("canEdit", editable && (manager(user)||number(row,"nguoi_tao")==user.id()));
        result.put("canPost", editable && manager(user));
        result.put("lines",receipts.lines(number(row,"phieu_nhap_id")).stream().map(line -> {
            var view=map("id",id(line,"chi_tiet_nhap_id"),"product",product(line),"productId",id(line,"san_pham_id"),"lotId",id(line,"lo_hang_id"),"batchCode",line.get("ma_lo"),"locationId",id(line,"vi_tri_id"),"locationCode",line.get("ma_vi_tri"),"manufacturedDate",date(line,"ngay_san_xuat").toString(),"expiryDate",date(line,"han_su_dung").toString(),"supplierLotCode",line.get("ma_lo_nha_cung_cap"),"quantity",quantity(amount(line,"so_luong")));
            if (prices) {view.put("unitCost",money(amount(line,"don_gia_nhap")));view.put("lineTotal",money(amount(line,"so_luong").multiply(amount(line,"don_gia_nhap"))));}
            return view;
        }).toList());return result;
    }
    private record Validated(long product,long location,ReceiptDtos.Line input,BigDecimal quantity,BigDecimal cost) {}
}
