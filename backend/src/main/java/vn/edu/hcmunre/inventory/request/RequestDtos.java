package vn.edu.hcmunre.inventory.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.util.List;
import vn.edu.hcmunre.inventory.issue.IssueDtos;

public final class RequestDtos {
    private RequestDtos() {}
    /** Đơn yêu cầu xuất do nhân viên/quản lý/admin nhập thay khách hàng. */
    public record Write(@NotBlank String warehouseId,@NotBlank String customerId,@NotNull LocalDate desiredDate,
        @Size(max=300) String deliveryAddress,@Size(max=1000) String note,@NotEmpty @Size(max=100) List<@NotNull @Valid Line> lines) {}
    /** Một nông sản khách cần, kèm yêu cầu chất lượng riêng. */
    public record Line(@NotBlank String productId,@NotBlank @Size(max=20) String quantity,
        @Pattern(regexp="LOAI_1|LOAI_2") String grade,@Min(0) @Max(3650) Integer minShelfLifeDays,
        @Size(max=100) String ripeness,@Size(max=200) String packaging,@Size(max=500) String otherRequirements) {}
    public record Approve(@NotBlank String expectedVersion,@NotEmpty @Size(max=100) List<@NotNull @Valid ApprovedLine> lines,@Size(max=500) String note) {}
    public record ApprovedLine(@NotBlank String lineId,@NotBlank @Size(max=20) String approvedQuantity) {}
    public record Reason(@NotBlank String expectedVersion,@NotBlank @Size(max=500) String reason) {}
    public record Action(@NotBlank String expectedVersion) {}
    /** Xác nhận khách đã thanh toán: số tiền nhập tay (web không quản lý giá bán), hình thức và mã giao dịch/ghi chú. */
    public record Payment(@NotBlank String expectedVersion,@NotBlank @Size(max=20) String amount,
        @NotBlank @Pattern(regexp="TIEN_MAT|CHUYEN_KHOAN|KHAC") String method,@Size(max=300) String note) {}
    /** Lập phiếu xuất nháp từ yêu cầu. AUTO: FEFO theo yêu cầu khách; MANUAL: chọn lô (cần lý do, quyền quản lý). */
    public record CreateIssue(@NotBlank String expectedVersion,@NotBlank @Pattern(regexp="AUTO|MANUAL") String allocationMode,
        @Size(max=500) String manualReason,@Size(max=1000) String note,@Size(max=100) List<IssueDtos.@NotNull @Valid Line> lines) {}
}
