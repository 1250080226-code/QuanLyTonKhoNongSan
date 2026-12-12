package vn.edu.hcmunre.inventory.common;

import java.util.List;
import org.springframework.data.domain.Page;

public record PageResponse<T>(List<T> content, int page, int size, long totalElements, int totalPages) {
    public static <T> PageResponse<T> from(Page<T> page) {
        return new PageResponse<>(page.getContent(), page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages());
    }
    public static void validate(int page, int size) {
        if (page < 0 || size < 1 || size > 100) throw ApiException.invalid("Phân trang không hợp lệ.");
    }
}
