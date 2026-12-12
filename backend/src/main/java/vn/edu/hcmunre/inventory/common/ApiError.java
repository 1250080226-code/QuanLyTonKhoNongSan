package vn.edu.hcmunre.inventory.common;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;

public record ApiError(String code, String message, String traceId, List<String> details) {
    public static ApiError of(HttpServletRequest request, String code, String message) {
        return new ApiError(code, message, String.valueOf(request.getAttribute("traceId")), List.of());
    }
}
