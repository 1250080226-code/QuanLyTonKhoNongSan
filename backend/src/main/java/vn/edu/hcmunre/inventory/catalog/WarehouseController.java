package vn.edu.hcmunre.inventory.catalog;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import vn.edu.hcmunre.inventory.auth.SessionUser;
import vn.edu.hcmunre.inventory.common.PageResponse;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.ResponseEntity;

@RestController
@RequestMapping("/api/v1/warehouses")
public class WarehouseController {
    private final WarehouseService warehouses;
    public WarehouseController(WarehouseService warehouses) { this.warehouses = warehouses; }
    @GetMapping
    PageResponse<WarehouseService.View> list(@AuthenticationPrincipal SessionUser principal,
            @RequestParam(defaultValue="0") int page, @RequestParam(defaultValue="20") int size,
            @RequestParam(defaultValue="false") boolean includeInactive) {
        return warehouses.list(principal, page, size, includeInactive);
    }
    @GetMapping("/{id}")
    WarehouseService.View get(@AuthenticationPrincipal SessionUser principal, @PathVariable long id) {
        return warehouses.get(principal, id);
    }
    @PostMapping
    ResponseEntity<WarehouseService.View> create(@AuthenticationPrincipal SessionUser principal, @Valid @RequestBody CatalogDtos.BasicWrite body) {
        var result = warehouses.save(principal, null, body);
        return ResponseEntity.created(URI.create("/api/v1/warehouses/" + result.id())).body(result);
    }
    @PatchMapping("/{id}")
    WarehouseService.View update(@AuthenticationPrincipal SessionUser principal, @PathVariable long id, @Valid @RequestBody CatalogDtos.BasicWrite body) {
        return warehouses.save(principal, id, body);
    }
}
