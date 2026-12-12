package vn.edu.hcmunre.inventory.receipt;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.util.List;

public final class ReceiptDtos {
    private ReceiptDtos() {}
    public record Write(@NotBlank String warehouseId, @NotBlank String supplierId, @Size(max=1000) String note,
        @NotEmpty @Size(max=100) List<@NotNull @Valid Line> lines, String expectedVersion) {}
    public record Line(@NotBlank String productId, @NotBlank String locationId, @Size(max=100) String supplierLotCode,
        @NotNull LocalDate manufacturedDate, @NotNull LocalDate expiryDate, @NotBlank @Size(max=20) String quantity,
        @NotBlank @Size(max=20) String unitCost) {}
    public record Action(@NotBlank String expectedVersion) {}
}
