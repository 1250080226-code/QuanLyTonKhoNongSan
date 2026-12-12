package vn.edu.hcmunre.inventory.catalog;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hcmunre.inventory.common.*;

@Service
@Transactional(readOnly=true)
public class PublicCatalogService {
    private final PublicCatalogRepository catalog;
    public PublicCatalogService(PublicCatalogRepository catalog) { this.catalog=catalog; }
    public PageResponse<PublicCatalogDtos.Product> products(String search, String categoryId, int page, int size) {
        pagination(page,size);
        if (search.length()>200) throw ApiException.invalid("Từ khóa tối đa 200 ký tự.");
        Long category = categoryId==null || categoryId.isBlank() ? null : CatalogService.identifier(categoryId);
        return catalog.products(search.strip(),category,page,size);
    }
    public PublicCatalogDtos.Product product(String id) { return catalog.product(CatalogService.identifier(id)); }
    public byte[] image(String id) { return catalog.image(CatalogService.identifier(id)); }
    public PageResponse<PublicCatalogDtos.Category> categories(int page,int size) {
        pagination(page,size); return catalog.categories(page,size);
    }
    private static void pagination(int page,int size) {
        PageResponse.validate(page,size);
        if (page>Integer.MAX_VALUE/size) throw ApiException.invalid("Phân trang không hợp lệ.");
    }
}
