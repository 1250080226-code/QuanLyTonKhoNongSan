package vn.edu.hcmunre.inventory.catalog;

import jakarta.validation.Valid;
import java.net.URI;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import vn.edu.hcmunre.inventory.auth.SessionUser;
import vn.edu.hcmunre.inventory.common.PageResponse;
import static vn.edu.hcmunre.inventory.catalog.CatalogRepository.Kind;

@RestController
@RequestMapping("/api/v1")
public class CatalogController {
    private final CatalogService catalogs;
    public CatalogController(CatalogService catalogs) { this.catalogs = catalogs; }
    @GetMapping("/categories")
    PageResponse<Map<String,Object>> listCATEGORIES(@AuthenticationPrincipal SessionUser user,
            @RequestParam(required=false) String warehouseId, @RequestParam(defaultValue="") String search,
            @RequestParam(required=false) Boolean active, @RequestParam(defaultValue="0") int page, @RequestParam(defaultValue="20") int size) {
        return catalogs.list(Kind.CATEGORIES, user, warehouseId, search, active, page, size);
    }
    @GetMapping("/categories/{id}")
    Map<String,Object> getCATEGORIES(@AuthenticationPrincipal SessionUser user, @PathVariable long id) {
        return catalogs.get(Kind.CATEGORIES, id, user);
    }
    @PostMapping("/categories")
    ResponseEntity<Map<String,Object>> createCATEGORIES(@AuthenticationPrincipal SessionUser user, @Valid @RequestBody CatalogDtos.BasicWrite body) {
        var result = catalogs.save(Kind.CATEGORIES, null, body, user);
        return ResponseEntity.created(URI.create("/api/v1/categories/" + result.get("id"))).body(result);
    }
    @PatchMapping("/categories/{id}")
    Map<String,Object> updateCATEGORIES(@AuthenticationPrincipal SessionUser user, @PathVariable long id, @Valid @RequestBody CatalogDtos.BasicWrite body) {
        return catalogs.save(Kind.CATEGORIES, id, body, user);
    }
    @GetMapping("/units")
    PageResponse<Map<String,Object>> listUNITS(@AuthenticationPrincipal SessionUser user,
            @RequestParam(required=false) String warehouseId, @RequestParam(defaultValue="") String search,
            @RequestParam(required=false) Boolean active, @RequestParam(defaultValue="0") int page, @RequestParam(defaultValue="20") int size) {
        return catalogs.list(Kind.UNITS, user, warehouseId, search, active, page, size);
    }
    @GetMapping("/units/{id}")
    Map<String,Object> getUNITS(@AuthenticationPrincipal SessionUser user, @PathVariable long id) {
        return catalogs.get(Kind.UNITS, id, user);
    }
    @PostMapping("/units")
    ResponseEntity<Map<String,Object>> createUNITS(@AuthenticationPrincipal SessionUser user, @Valid @RequestBody CatalogDtos.UnitWrite body) {
        var result = catalogs.save(Kind.UNITS, null, body, user);
        return ResponseEntity.created(URI.create("/api/v1/units/" + result.get("id"))).body(result);
    }
    @PatchMapping("/units/{id}")
    Map<String,Object> updateUNITS(@AuthenticationPrincipal SessionUser user, @PathVariable long id, @Valid @RequestBody CatalogDtos.UnitWrite body) {
        return catalogs.save(Kind.UNITS, id, body, user);
    }
    @GetMapping("/products")
    PageResponse<Map<String,Object>> listPRODUCTS(@AuthenticationPrincipal SessionUser user,
            @RequestParam(required=false) String warehouseId, @RequestParam(defaultValue="") String search,
            @RequestParam(required=false) Boolean active, @RequestParam(defaultValue="0") int page, @RequestParam(defaultValue="20") int size) {
        return catalogs.list(Kind.PRODUCTS, user, warehouseId, search, active, page, size);
    }
    @GetMapping("/products/{id}")
    Map<String,Object> getPRODUCTS(@AuthenticationPrincipal SessionUser user, @PathVariable long id) {
        return catalogs.get(Kind.PRODUCTS, id, user);
    }
    @GetMapping(value="/products/{id}/image", produces="image/png")
    ResponseEntity<byte[]> productImage(@AuthenticationPrincipal SessionUser user, @PathVariable long id) {
        return ResponseEntity.ok().contentType(org.springframework.http.MediaType.IMAGE_PNG)
                .cacheControl(org.springframework.http.CacheControl.noStore()).body(catalogs.image(id, user));
    }
    @PostMapping("/products")
    ResponseEntity<Map<String,Object>> createPRODUCTS(@AuthenticationPrincipal SessionUser user, @Valid @RequestBody CatalogDtos.ProductWrite body) {
        var result = catalogs.save(Kind.PRODUCTS, null, body, user);
        return ResponseEntity.created(URI.create("/api/v1/products/" + result.get("id"))).body(result);
    }
    @PatchMapping("/products/{id}")
    Map<String,Object> updatePRODUCTS(@AuthenticationPrincipal SessionUser user, @PathVariable long id, @Valid @RequestBody CatalogDtos.ProductWrite body) {
        return catalogs.save(Kind.PRODUCTS, id, body, user);
    }
    @GetMapping("/suppliers")
    PageResponse<Map<String,Object>> listSUPPLIERS(@AuthenticationPrincipal SessionUser user,
            @RequestParam(required=false) String warehouseId, @RequestParam(defaultValue="") String search,
            @RequestParam(required=false) Boolean active, @RequestParam(defaultValue="0") int page, @RequestParam(defaultValue="20") int size) {
        return catalogs.list(Kind.SUPPLIERS, user, warehouseId, search, active, page, size);
    }
    @GetMapping("/suppliers/{id}")
    Map<String,Object> getSUPPLIERS(@AuthenticationPrincipal SessionUser user, @PathVariable long id) {
        return catalogs.get(Kind.SUPPLIERS, id, user);
    }
    @GetMapping(value="/suppliers/{id}/image", produces="image/png")
    ResponseEntity<byte[]> supplierImage(@AuthenticationPrincipal SessionUser user, @PathVariable long id) {
        return ResponseEntity.ok().contentType(org.springframework.http.MediaType.IMAGE_PNG)
                .cacheControl(org.springframework.http.CacheControl.noStore()).body(catalogs.supplierImage(id, user));
    }
    @PostMapping("/suppliers")
    ResponseEntity<Map<String,Object>> createSUPPLIERS(@AuthenticationPrincipal SessionUser user, @Valid @RequestBody CatalogDtos.SupplierWrite body) {
        var result = catalogs.save(Kind.SUPPLIERS, null, body, user);
        return ResponseEntity.created(URI.create("/api/v1/suppliers/" + result.get("id"))).body(result);
    }
    @PatchMapping("/suppliers/{id}")
    Map<String,Object> updateSUPPLIERS(@AuthenticationPrincipal SessionUser user, @PathVariable long id, @Valid @RequestBody CatalogDtos.SupplierWrite body) {
        return catalogs.save(Kind.SUPPLIERS, id, body, user);
    }
    @GetMapping("/customers")
    PageResponse<Map<String,Object>> listCUSTOMERS(@AuthenticationPrincipal SessionUser user,
            @RequestParam(required=false) String warehouseId, @RequestParam(defaultValue="") String search,
            @RequestParam(required=false) Boolean active, @RequestParam(defaultValue="0") int page, @RequestParam(defaultValue="20") int size) {
        return catalogs.list(Kind.CUSTOMERS, user, warehouseId, search, active, page, size);
    }
    @GetMapping("/customers/{id}")
    Map<String,Object> getCUSTOMERS(@AuthenticationPrincipal SessionUser user, @PathVariable long id) {
        return catalogs.get(Kind.CUSTOMERS, id, user);
    }
    @PostMapping("/customers")
    ResponseEntity<Map<String,Object>> createCUSTOMERS(@AuthenticationPrincipal SessionUser user, @Valid @RequestBody CatalogDtos.PartnerWrite body) {
        var result = catalogs.save(Kind.CUSTOMERS, null, body, user);
        return ResponseEntity.created(URI.create("/api/v1/customers/" + result.get("id"))).body(result);
    }
    @PatchMapping("/customers/{id}")
    Map<String,Object> updateCUSTOMERS(@AuthenticationPrincipal SessionUser user, @PathVariable long id, @Valid @RequestBody CatalogDtos.PartnerWrite body) {
        return catalogs.save(Kind.CUSTOMERS, id, body, user);
    }
    @GetMapping("/locations")
    PageResponse<Map<String,Object>> listLOCATIONS(@AuthenticationPrincipal SessionUser user,
            @RequestParam(required=false) String warehouseId, @RequestParam(defaultValue="") String search,
            @RequestParam(required=false) Boolean active, @RequestParam(defaultValue="0") int page, @RequestParam(defaultValue="20") int size) {
        return catalogs.list(Kind.LOCATIONS, user, warehouseId, search, active, page, size);
    }
    @GetMapping("/locations/{id}")
    Map<String,Object> getLOCATIONS(@AuthenticationPrincipal SessionUser user, @PathVariable long id) {
        return catalogs.get(Kind.LOCATIONS, id, user);
    }
    @PostMapping("/locations")
    ResponseEntity<Map<String,Object>> createLOCATIONS(@AuthenticationPrincipal SessionUser user, @Valid @RequestBody CatalogDtos.LocationWrite body) {
        var result = catalogs.save(Kind.LOCATIONS, null, body, user);
        return ResponseEntity.created(URI.create("/api/v1/locations/" + result.get("id"))).body(result);
    }
    @PatchMapping("/locations/{id}")
    Map<String,Object> updateLOCATIONS(@AuthenticationPrincipal SessionUser user, @PathVariable long id, @Valid @RequestBody CatalogDtos.LocationWrite body) {
        return catalogs.save(Kind.LOCATIONS, id, body, user);
    }
}

