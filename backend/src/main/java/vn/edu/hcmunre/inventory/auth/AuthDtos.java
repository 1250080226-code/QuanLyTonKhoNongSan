package vn.edu.hcmunre.inventory.auth;

import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.List;
import java.util.Set;

public final class AuthDtos {
    private AuthDtos() {}
    public record LoginRequest(@NotBlank @Size(max=100) String username, @NotBlank @Size(max=200) String password) {}
    public record ChangePasswordRequest(@NotBlank @Size(max=200) String currentPassword,
                                        @NotBlank @Size(min=12, max=72) String newPassword) {}
    public record Profile(String id, String username, String displayName, List<String> roleCodes,
                          List<String> warehouseIds, boolean isActive, String version) {
        public static Profile from(AppUser user) {
            return new Profile(user.getId().toString(), user.getUsername(), user.getDisplayName(),
                    user.getRoles().stream().map(Enum::name).sorted().toList(),
                    user.getWarehouseIds().stream().sorted().map(String::valueOf).toList(),
                    user.isActive(), user.getVersion().toString());
        }
    }
    public record LoginResponse(String accessToken, Instant expiresAt, Profile profile) {}
    public record Message(String message) {}
    public record CreateUserRequest(@NotBlank @Pattern(regexp="[a-zA-Z0-9._-]{3,100}") String username,
                                     @NotBlank @Size(max=150) String displayName,
                                     @NotBlank @Size(min=12, max=72) String password,
                                     @NotEmpty Set<@NotNull RoleCode> roleCodes,
                                     @NotNull Set<@Pattern(regexp="[1-9][0-9]{0,18}") String> warehouseIds) {}
    public record UpdateUserRequest(@NotNull @Pattern(regexp="[0-9]{1,19}") String expectedVersion,
                                     @Size(min=1, max=150) String displayName, Boolean isActive,
                                     Set<@NotNull RoleCode> roleCodes,
                                     Set<@Pattern(regexp="[1-9][0-9]{0,18}") String> warehouseIds) {}
}
