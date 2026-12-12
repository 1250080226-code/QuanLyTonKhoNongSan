package vn.edu.hcmunre.inventory.catalog;

/** An allowlist independent of internal catalog/stock response fields. */
public final class PublicCatalogDtos {
    private PublicCatalogDtos() {}
    public record Product(String id, String code, String name, String categoryId, String categoryName,
            String unitCode, String publicDescription, String packagingSpecification, String qualityStandard,
            boolean hasImage, String imageVersion,String storageTemperatureMin,String storageTemperatureMax,
            String seasonMode, java.util.List<Integer> seasonMonths, String seasonNote) {}
    public record Category(String id, String name) {}
    public record Contact(String organization, String phone, String email, String address) {}
}
