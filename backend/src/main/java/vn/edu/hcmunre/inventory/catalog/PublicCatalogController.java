package vn.edu.hcmunre.inventory.catalog;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import vn.edu.hcmunre.inventory.common.PageResponse;

@RestController
@RequestMapping("/api/v1/public")
public class PublicCatalogController {
    private final PublicCatalogService catalog;
    private final PublicCatalogDtos.Contact contact;
    public PublicCatalogController(PublicCatalogService catalog,
            @Value("${app.public-contact.organization}") String organization,
            @Value("${app.public-contact.phone}") String phone,
            @Value("${app.public-contact.email}") String email,
            @Value("${app.public-contact.address}") String address) {
        this.catalog=catalog;
        this.contact=new PublicCatalogDtos.Contact(organization,phone,email,address);
    }
    @GetMapping("/products")
    PageResponse<PublicCatalogDtos.Product> products(@RequestParam(defaultValue="") String search,
            @RequestParam(required=false) String categoryId,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="12") int size) {
        return catalog.products(search,categoryId,page,size);
    }
    @GetMapping("/products/{id}")
    PublicCatalogDtos.Product product(@PathVariable String id) { return catalog.product(id); }
    @GetMapping(value="/products/{id}/image",produces="image/png")
    ResponseEntity<byte[]> image(@PathVariable String id) {
        return ResponseEntity.ok().contentType(MediaType.IMAGE_PNG).cacheControl(CacheControl.noStore()).body(catalog.image(id));
    }
    @GetMapping("/categories")
    PageResponse<PublicCatalogDtos.Category> categories(@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="100") int size) {
        return catalog.categories(page,size);
    }
    @GetMapping("/contact")
    PublicCatalogDtos.Contact contact() { return contact; }
}
