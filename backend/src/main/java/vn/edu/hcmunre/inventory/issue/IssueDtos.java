package vn.edu.hcmunre.inventory.issue;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;

public final class IssueDtos {
    private IssueDtos() {}
    public record Write(@NotBlank String warehouseId,@NotBlank String customerId,
        @NotBlank @Pattern(regexp="AUTO|MANUAL") String allocationMode,@Size(max=500) String manualReason,
        @Size(max=1000) String note,@NotEmpty @Size(max=100) List<@NotNull @Valid Line> lines,String expectedVersion) {}
    public record Line(@NotBlank String productId,@NotBlank @Size(max=20) String quantity,
        @Size(max=1000) List<@NotNull @Valid Allocation> allocations) {}
    public record Allocation(@NotBlank String lotId,@NotBlank String locationId,
        @NotBlank @Size(max=20) String quantity,@NotBlank String balanceVersion) {}
}
