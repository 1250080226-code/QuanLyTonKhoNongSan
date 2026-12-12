package vn.edu.hcmunre.inventory.auth;

import jakarta.validation.constraints.*;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("app.jwt")
public record JwtProperties(@NotBlank String secretBase64, @NotBlank String issuer,
                            @NotBlank String audience, @Min(60) @Max(3600) long ttlSeconds) {}
