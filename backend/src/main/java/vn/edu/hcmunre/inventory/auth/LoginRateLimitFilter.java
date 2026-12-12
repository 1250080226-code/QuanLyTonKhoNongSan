package vn.edu.hcmunre.inventory.auth;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.time.Clock;
import org.springframework.web.filter.OncePerRequestFilter;

public final class LoginRateLimitFilter extends OncePerRequestFilter {
    private final LoginAttemptLimiter limiter;
    private final Clock clock;
    private final SecurityResponseWriter errors;
    public LoginRateLimitFilter(LoginAttemptLimiter limiter, Clock clock, SecurityResponseWriter errors) {
        this.limiter = limiter; this.clock = clock; this.errors = errors;
    }
    @Override protected boolean shouldNotFilter(HttpServletRequest request) {
        return !"POST".equals(request.getMethod()) || !"/api/v1/auth/login".equals(request.getServletPath());
    }
    @Override protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        // Do not trust a caller-provided X-Forwarded-For header in this direct,
        // single-instance deployment. A reverse proxy requires explicit setup.
        if (!limiter.tryAcquire(request.getRemoteAddr(), clock.instant())) {
            response.setHeader("Retry-After", "900");
            errors.write(request, response, 429, "TOO_MANY_REQUESTS", "Có quá nhiều lần đăng nhập. Vui lòng thử lại sau.");
            return;
        }
        chain.doFilter(request, response);
    }
}
