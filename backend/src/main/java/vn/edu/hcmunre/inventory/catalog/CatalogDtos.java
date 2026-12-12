package vn.edu.hcmunre.inventory.catalog;

import jakarta.validation.constraints.*;

public final class CatalogDtos {
    private CatalogDtos() {}
    public interface Write {
        String code();
        Boolean isActive();
        String expectedVersion();
    }
    public record BasicWrite(@NotBlank @Size(max=40) String code, @NotBlank @Size(max=150) String name,
            @NotNull Boolean isActive, String expectedVersion) implements Write {}
    public record UnitWrite(@NotBlank @Size(max=20) String code, @NotBlank @Size(max=100) String name,
            @NotNull @Min(0) @Max(3) Short decimalPlaces, @NotNull Boolean isActive, String expectedVersion) implements Write {}
    public record ProductWrite(@NotBlank @Size(max=40) String code, @NotBlank @Size(max=200) String name,
            @NotBlank String categoryId, @NotBlank String unitId, @NotBlank String issueStrategy,
            @NotBlank String safetyStock, @Size(max=500) String storageNote,
            @NotNull Boolean isActive, String expectedVersion,
            @Size(max=2800000) String imageDataUrl, Boolean isPublished,
            @Size(max=1000) String publicDescription, @Size(max=500) String packagingSpecification,
            @Size(max=1000) String qualityStandard,
            @Size(max=8) String storageTemperatureMin,@Size(max=8) String storageTemperatureMax,
            @Size(max=12) String seasonMode,
            @Size(max=12) java.util.List<@NotNull @Min(1) @Max(12) Integer> seasonMonths,
            @Size(max=500) String seasonNote) implements Write {}
    public record PartnerWrite(@NotBlank @Size(max=40) String code, @NotBlank @Size(max=200) String name,
            @Size(max=30) String phone, @Size(max=300) String address,
            @NotNull Boolean isActive, String expectedVersion) implements Write {}
    public record SupplierWrite(@NotBlank @Size(max=40) String code, @NotBlank @Size(max=200) String name,
            @Size(max=30) String phone, @Size(max=300) String address,
            @NotNull Boolean isActive, String expectedVersion,
            @Size(max=2800000) String imageDataUrl) implements Write {}
    public record LocationWrite(@NotBlank @Size(max=40) String code, @NotBlank String warehouseId,
            @NotBlank @Size(max=100) String areaName, @NotBlank @Size(max=100) String rackName,
            @NotBlank @Size(max=100) String tierName, @NotNull Boolean isActive, String expectedVersion) implements Write {}
}
