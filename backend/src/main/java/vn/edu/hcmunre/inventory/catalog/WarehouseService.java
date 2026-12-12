package vn.edu.hcmunre.inventory.catalog;

import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hcmunre.inventory.auth.SessionUser;
import vn.edu.hcmunre.inventory.common.*;
import org.springframework.http.HttpStatus;
import java.util.Locale;

@Service
@Transactional(readOnly=true)
public class WarehouseService {
    private final WarehouseRepository warehouses;
    private final vn.edu.hcmunre.inventory.inventory.InventoryLock inventoryLock;
    public WarehouseService(WarehouseRepository warehouses, vn.edu.hcmunre.inventory.inventory.InventoryLock inventoryLock) { this.warehouses = warehouses; this.inventoryLock=inventoryLock; }
    public PageResponse<View> list(SessionUser principal, int page, int size, boolean includeInactive) {
        PageResponse.validate(page, size);
        if (includeInactive && !principal.isAdmin()) throw ApiException.forbidden();
        var request = PageRequest.of(page, size, Sort.by("code"));
        var found = principal.isAdmin() ? includeInactive ? warehouses.findAll(request) : warehouses.findByActiveTrue(request)
                : principal.warehouseIds().isEmpty() ? Page.<Warehouse>empty(request)
                : warehouses.findByIdInAndActiveTrue(principal.warehouseIds(), request);
        return PageResponse.from(found.map(View::from));
    }
    public View get(SessionUser principal, long id) {
        if (!principal.canAccess(id)) throw ApiException.forbidden();
        return View.from((principal.isAdmin() ? warehouses.findById(id) : warehouses.findByIdAndActiveTrue(id)).orElseThrow(ApiException::notFound));
    }
    @Transactional
    public View save(SessionUser principal, Long id, CatalogDtos.BasicWrite input) {
        if (!principal.isAdmin()) throw ApiException.forbidden();
        inventoryLock.catalogWrite();
        Warehouse warehouse = id == null ? new Warehouse() : warehouses.lockById(id).orElseThrow(ApiException::notFound);
        if (id != null) {
            String expected = input.expectedVersion();
            if (expected == null || !expected.matches("[0-9]{1,19}")) throw ApiException.invalid("Phiên bản không hợp lệ.");
            long version;
            try { version = Long.parseLong(expected); }
            catch (NumberFormatException ex) { throw ApiException.invalid("Phiên bản không hợp lệ."); }
            if (warehouse.getVersion() != version) throw new ApiException(HttpStatus.CONFLICT, "VERSION_CONFLICT", "Kho đã thay đổi. Hãy tải lại trước khi sửa.");
            if (!input.isActive() && warehouses.stockRows(id) > 0) throw new ApiException(HttpStatus.CONFLICT, "CATALOG_IN_USE", "Kho còn tồn hàng nên chưa thể ngừng hoạt động.");
        }
        warehouse.update(input.code().strip().toUpperCase(Locale.ROOT), input.name().strip(), input.isActive());
        return View.from(warehouses.saveAndFlush(warehouse));
    }
    public record View(String id, String code, String name, boolean isActive, String version) {
        static View from(Warehouse warehouse) {
            return new View(warehouse.getId().toString(), warehouse.getCode(), warehouse.getName(), warehouse.isActive(), warehouse.getVersion().toString());
        }
    }
}
