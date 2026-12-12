package vn.edu.hcmunre.inventory.inventory;

import jakarta.validation.constraints.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hcmunre.inventory.auth.SessionUser;
import vn.edu.hcmunre.inventory.common.*;
import static vn.edu.hcmunre.inventory.inventory.StockViews.*;
import static vn.edu.hcmunre.inventory.inventory.StockSupport.*;

@Service @Transactional(readOnly=true)
public class LotService {
    public record Change(@NotBlank String expectedVersion,@NotBlank @Pattern(regexp="AVAILABLE|QUARANTINED|DAMAGED") String qualityStatus,@NotBlank @Size(max=500) String reason) {}
    private final LotRepository lots;private final StockSupport support;private final InventoryLock locks;
    public LotService(LotRepository lots,StockSupport support,InventoryLock locks){this.lots=lots;this.support=support;this.locks=locks;}
    public PageResponse<Map<String,Object>> list(SessionUser user,String warehouseId,String productId,String search,String quality,int page,int size) {
        long warehouse=identifier(warehouseId);support.access(user,warehouse);pagination(page,size);
        if(search!=null&&search.length()>200)throw ApiException.invalid("Từ khóa tối đa 200 ký tự.");
        if(quality!=null&&!quality.isBlank()&&!Set.of("AVAILABLE","QUARANTINED","DAMAGED").contains(quality))throw ApiException.invalid("Trạng thái chất lượng không hợp lệ.");
        var rows=lots.list(warehouse,productId==null||productId.isBlank()?null:identifier(productId),search,quality,page,size);
        return new PageResponse<>(rows.content().stream().map(this::view).toList(),page,size,rows.totalElements(),rows.totalPages());
    }
    public Map<String,Object> get(SessionUser user,long id){var row=lots.get(id,false);support.access(user,number(row,"kho_id"));return view(row);}
    @Transactional public Map<String,Object> change(SessionUser user,long id,Change input) {
        locks.stockGate();var initial=lots.get(id,false);long warehouse=number(initial,"kho_id");var current=support.access(user,warehouse);requireManager(current);
        locks.warehouse(warehouse,false);locks.products(warehouse,List.of(number(initial,"san_pham_id")));var row=lots.get(id,true);expected(row,input.expectedVersion());
        if(!input.qualityStatus().equals(row.get("trang_thai_chat_luong")))lots.change(row,input.qualityStatus(),input.reason().strip(),current.id());
        return view(lots.get(id,false));
    }
    public List<Map<String,Object>> history(SessionUser user,long id){get(user,id);return lots.history(id).stream().map(row->map("id",id(row,"thay_doi_id"),"previousStatus",row.get("trang_thai_truoc"),"qualityStatus",row.get("trang_thai_chat_luong"),"reason",row.get("ly_do"),"changedByName",row.get("ten_hien_thi"),"changedAt",time(row.get("thoi_diem_thay_doi")))).toList();}
    private Map<String,Object> view(Map<String,Object> row){
        var today=support.today();
        return map("id",id(row,"lo_hang_id"),"product",product(row),"warehouseId",id(row,"kho_id"),"warehouseName",row.get("ten_kho"),"batchCode",row.get("ma_lo"),"supplierLotCode",row.get("ma_lo_nha_cung_cap"),"manufacturedDate",date(row,"ngay_san_xuat").toString(),"expiryDate",date(row,"han_su_dung").toString(),"qualityStatus",row.get("trang_thai_chat_luong"),"quantityOnHand",quantity(amount(row,"physical_quantity")),"version",id(row,"phien_ban"),
            "receivedQuantity",quantity(amount(row,"received_quantity")),"locationCode",row.get("ma_vi_tri"),"areaName",row.get("ten_khu"),"rackName",row.get("ten_ke"),"tierName",row.get("ten_tang"),"businessDate",today.toString(),
            "grade",row.get("hang_chat_luong"),"lastCheckedAt",time(row.get("thoi_diem_kiem_tra_gan_nhat")));
    }
}
