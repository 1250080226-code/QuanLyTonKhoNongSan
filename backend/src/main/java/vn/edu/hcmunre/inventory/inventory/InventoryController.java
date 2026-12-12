package vn.edu.hcmunre.inventory.inventory;

import java.util.Map;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import vn.edu.hcmunre.inventory.auth.SessionUser;
import vn.edu.hcmunre.inventory.common.PageResponse;

@RestController @RequestMapping("/api/v1/inventory") @Transactional(readOnly=true)
public class InventoryController {
    private final StockRepository stock;
    private final StockSupport support;
    public InventoryController(StockRepository stock, StockSupport support) { this.stock=stock; this.support=support; }
    @GetMapping("/balances")
    PageResponse<Map<String,Object>> balances(@AuthenticationPrincipal SessionUser user, @RequestParam String warehouseId,
            @RequestParam(required=false) String productId, @RequestParam(defaultValue="0") int page, @RequestParam(defaultValue="20") int size) {
        long warehouse = StockSupport.identifier(warehouseId);
        var current = support.access(user,warehouse);
        StockSupport.pagination(page,size);
        return stock.balances(warehouse,productId == null ? null : StockSupport.identifier(productId),page,size,support.today(),StockSupport.manager(current));
    }
    @GetMapping("/movements")
    PageResponse<Map<String,Object>> movements(@AuthenticationPrincipal SessionUser user, @RequestParam String warehouseId,
            @RequestParam(defaultValue="0") int page, @RequestParam(defaultValue="20") int size) {
        long warehouse=StockSupport.identifier(warehouseId); support.access(user,warehouse); StockSupport.pagination(page,size);
        return stock.movements(warehouse,page,size);
    }
}
