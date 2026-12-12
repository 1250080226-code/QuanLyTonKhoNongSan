package vn.edu.hcmunre.inventory.auth;

import java.time.*;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.*;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.savedrequest.NullRequestCache;
import org.springframework.web.cors.*;

@Configuration
@EnableMethodSecurity
public class SecurityConfiguration {
    @Bean
    PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(12); }

    @Bean
    CorsConfigurationSource corsConfigurationSource(@Value("${app.cors.allowed-origins}") List<String> origins) {
        if (origins.isEmpty() || origins.stream().anyMatch(origin -> origin.contains("*"))) {
            throw new IllegalArgumentException("Configure explicit CORS origins.");
        }
        var cors = new CorsConfiguration();
        cors.setAllowedOrigins(origins.stream().map(String::trim).toList());
        cors.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "OPTIONS"));
        cors.setAllowedHeaders(List.of("Authorization", "Content-Type", "Idempotency-Key"));
        cors.setExposedHeaders(List.of("X-Trace-Id", "Location", "Idempotent-Replayed"));
        cors.setAllowCredentials(false);
        var source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", cors);
        return source;
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, JwtDecoder decoder, CurrentUserAccess access,
            SecurityResponseWriter errors, Clock clock, @Qualifier("corsConfigurationSource") CorsConfigurationSource cors,
            @Value("${app.login.max-attempts}") int attempts) throws Exception {
        if (attempts < 1 || attempts > 1000) throw new IllegalArgumentException("Invalid login attempt limit.");
        var converter = new CurrentUserAuthenticationConverter(access);
        http.cors(c -> c.configurationSource(cors))
                // No cookie credentials or HTTP session: the browser sends only
                // an explicit Bearer header. Revisit CSRF if cookies are added.
                .csrf(c -> c.disable())
                .sessionManagement(c -> c.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .requestCache(c -> c.requestCache(new NullRequestCache()))
                .formLogin(c -> c.disable()).httpBasic(c -> c.disable()).logout(c -> c.disable())
                .authorizeHttpRequests(c -> c
                        .requestMatchers(HttpMethod.POST, "/api/v1/auth/login").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/health").permitAll()
                        // Only the explicit read-only public projection is anonymous.
                        .requestMatchers(HttpMethod.GET, "/api/v1/public/products", "/api/v1/public/products/{id}",
                                "/api/v1/public/products/{id}/image", "/api/v1/public/categories", "/api/v1/public/contact").permitAll()
                        .requestMatchers("/api/v1/public/**").denyAll()
                        .requestMatchers("/error").permitAll()
                        .requestMatchers("/api/v1/users", "/api/v1/users/**").hasRole("ADMIN")
                        .anyRequest().authenticated())
                .exceptionHandling(c -> c
                        .authenticationEntryPoint((req, res, ex) -> errors.write(req, res, 401, "UNAUTHENTICATED", "Phiên đăng nhập không hợp lệ hoặc đã hết hạn."))
                        .accessDeniedHandler((req, res, ex) -> errors.write(req, res, 403, "ACCESS_DENIED", "Bạn không có quyền thực hiện thao tác này.")))
                .oauth2ResourceServer(c -> c.jwt(jwt -> jwt.decoder(decoder).jwtAuthenticationConverter(converter))
                        .authenticationEntryPoint((req, res, ex) -> errors.write(req, res, 401, "UNAUTHENTICATED", "Phiên đăng nhập không hợp lệ hoặc đã hết hạn."))
                        .accessDeniedHandler((req, res, ex) -> errors.write(req, res, 403, "ACCESS_DENIED", "Bạn không có quyền thực hiện thao tác này.")))
                .headers(c -> c.contentSecurityPolicy(p -> p.policyDirectives("default-src 'none'; frame-ancestors 'none'")))
                .addFilterBefore(new LoginRateLimitFilter(new LoginAttemptLimiter(attempts, Duration.ofMinutes(15), 10000), clock, errors),
                        BearerTokenAuthenticationFilter.class);
        return http.build();
    }
}
