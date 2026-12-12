package vn.edu.hcmunre.inventory.common;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.HttpMediaTypeNotSupportedException;

@RestControllerAdvice
public class ApiErrorAdvice {
    private static final Logger log = LoggerFactory.getLogger(ApiErrorAdvice.class);
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    ResponseEntity<ApiError> methodNotAllowed(HttpRequestMethodNotSupportedException ex, HttpServletRequest request) {
        var response = ResponseEntity.status(405);
        if (ex.getSupportedHttpMethods() != null) {
            response.allow(ex.getSupportedHttpMethods().toArray(HttpMethod[]::new));
        }
        return response.body(ApiError.of(request, "METHOD_NOT_ALLOWED", "Phương thức HTTP không được hỗ trợ."));
    }
    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    ResponseEntity<ApiError> unsupportedMediaType(HttpServletRequest request) {
        return ResponseEntity.status(415).body(ApiError.of(request, "UNSUPPORTED_MEDIA_TYPE", "Định dạng nội dung không được hỗ trợ."));
    }
    @ExceptionHandler(NoResourceFoundException.class)
    ResponseEntity<ApiError> notFound(HttpServletRequest request) {
        return ResponseEntity.status(404).body(ApiError.of(request, "RESOURCE_NOT_FOUND", "Không tìm thấy dữ liệu."));
    }
    @ExceptionHandler(ApiException.class)
    ResponseEntity<ApiError> business(ApiException ex, HttpServletRequest request) {
        return ResponseEntity.status(ex.status()).body(ApiError.of(request, ex.code(), ex.getMessage()));
    }
    @ExceptionHandler({MethodArgumentNotValidException.class, HttpMessageNotReadableException.class,
            MethodArgumentTypeMismatchException.class})
    ResponseEntity<ApiError> validation(Exception ex, HttpServletRequest request) {
        return ResponseEntity.badRequest().body(ApiError.of(request, "VALIDATION_ERROR", "Dữ liệu không hợp lệ. Vui lòng kiểm tra các trường đã nhập."));
    }
    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ApiError> conflict(HttpServletRequest request) {
        return ResponseEntity.status(409).body(ApiError.of(request, "DUPLICATE_CODE", "Dữ liệu bị trùng hoặc xung đột với dữ liệu hiện có."));
    }
    @ExceptionHandler(org.springframework.orm.ObjectOptimisticLockingFailureException.class)
    ResponseEntity<ApiError> stale(HttpServletRequest request) {
        return ResponseEntity.status(409).body(ApiError.of(request, "VERSION_CONFLICT", "Dữ liệu đã thay đổi. Vui lòng tải lại trước khi sửa."));
    }
    @ExceptionHandler(org.springframework.dao.PessimisticLockingFailureException.class)
    ResponseEntity<ApiError> busy(HttpServletRequest request) {
        return ResponseEntity.status(503).body(ApiError.of(request, "RESOURCE_BUSY", "Dữ liệu đang được xử lý. Vui lòng thử lại."));
    }
    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<ApiError> forbidden(HttpServletRequest request) {
        return ResponseEntity.status(403).body(ApiError.of(request, "ACCESS_DENIED", "Bạn không có quyền thực hiện thao tác này."));
    }
    @ExceptionHandler(Exception.class)
    ResponseEntity<ApiError> unexpected(Exception ex, HttpServletRequest request) {
        log.error("Request failed [{}]", request.getAttribute("traceId"), ex);
        return ResponseEntity.internalServerError().body(ApiError.of(request, "INTERNAL_ERROR", "Không thể xử lý yêu cầu lúc này."));
    }
}
