package vn.edu.hcmunre.inventory.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.stereotype.Component;
import vn.edu.hcmunre.inventory.common.ApiError;

@Component
public class SecurityResponseWriter {
    private final ObjectMapper mapper;
    public SecurityResponseWriter(ObjectMapper mapper) { this.mapper = mapper; }
    public void write(HttpServletRequest request, HttpServletResponse response, int status, String code, String message) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        if (status == 401) response.setHeader("WWW-Authenticate", "Bearer");
        mapper.writeValue(response.getWriter(), ApiError.of(request, code, message));
    }
}
