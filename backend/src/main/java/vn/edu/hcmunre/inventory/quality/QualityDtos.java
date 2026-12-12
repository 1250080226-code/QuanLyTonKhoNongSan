package vn.edu.hcmunre.inventory.quality;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;

public final class QualityDtos {
    private QualityDtos() {}
    public static final String CRITERIA="MAU_SAC|DO_TUOI|MUI|DAP_NAT|NAM_MOC|SAU_MOT|HAN_SU_DUNG|HANG_QUY_CACH|KHOI_LUONG|BAO_BI_NHAN";
    /**
     * Phiếu kiểm tra một lô. Kết quả Đạt/Không đạt do hệ thống tính: chỉ Đạt khi mọi tiêu chí đạt.
     * failureAction bắt buộc khi Không đạt: HA_CAP (loại 1 → loại 2), CACH_LY, HUY (hư hỏng, trừ tồn bằng phiếu kiểm kê).
     */
    public record Write(@NotBlank String lotId,@NotBlank @Pattern(regexp="NHAP|DINH_KY|XUAT") String checkType,String requestId,
        @NotBlank String expectedLotVersion,@Pattern(regexp="LOAI_1|LOAI_2") String grade,@Pattern(regexp="HA_CAP|CACH_LY|HUY") String failureAction,
        @Size(max=10) String sampleRate,@Size(max=20) String weighedQuantity,@Size(max=10) String temperature,@Size(max=10) String humidity,
        @Size(max=1000) String note,@NotEmpty @Size(max=10) List<@NotNull @Valid Criterion> criteria) {}
    public record Criterion(@NotBlank @Pattern(regexp=CRITERIA) String code,@Size(max=200) String value,@NotNull Boolean passed) {}
    public record Interval(@NotNull @Min(1) @Max(365) Integer days) {}
}
