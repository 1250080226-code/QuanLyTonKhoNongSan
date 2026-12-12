package vn.edu.hcmunre.inventory.count;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;

public final class CountDtos {
    private CountDtos() {}
    public record Snapshot(@NotBlank String warehouseId,@Size(max=1000) String note,String productId,String locationId) {}
    public record Write(@NotBlank String expectedVersion,@Size(max=1000) String note,@NotEmpty @Size(max=1000) List<@NotNull @Valid Line> lines) {}
    public record Line(@NotBlank String id,@Size(max=20) String countedQuantity,
        @Pattern(regexp="NATURAL_LOSS|DAMAGED|EXPIRED|COUNT_ERROR|OTHER") String reasonCode,@Size(max=500) String reason) {}
}
