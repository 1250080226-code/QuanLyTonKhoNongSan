package vn.edu.hcmunre.inventory.auth;

import java.security.Principal;
import java.util.Set;

public record SessionUser(long id, String username, String displayName, Set<RoleCode> roles,
                          Set<Long> warehouseIds, long tokenVersion) implements Principal {
    public SessionUser {
        roles = Set.copyOf(roles);
        warehouseIds = Set.copyOf(warehouseIds);
    }
    public static SessionUser from(AppUser user) {
        return new SessionUser(user.getId(), user.getUsername(), user.getDisplayName(),
                user.getRoles(), user.getWarehouseIds(), user.getTokenVersion());
    }
    public boolean isAdmin() { return roles.contains(RoleCode.ROLE_ADMIN); }
    public boolean canAccess(long warehouseId) { return isAdmin() || warehouseIds.contains(warehouseId); }
    @Override public String getName() { return Long.toString(id); }
}
