package vn.edu.hcmunre.inventory.auth;

import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.data.domain.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hcmunre.inventory.catalog.WarehouseRepository;
import vn.edu.hcmunre.inventory.common.*;
import static vn.edu.hcmunre.inventory.auth.AuthDtos.*;

@Service
public class UserAdminService {
    private final UserRepository users;
    private final WarehouseRepository warehouses;
    private final PasswordEncoder passwords;
    private final UserAdministrationLock lock;
    public UserAdminService(UserRepository users, WarehouseRepository warehouses, PasswordEncoder passwords, UserAdministrationLock lock) {
        this.users = users; this.warehouses = warehouses; this.passwords = passwords; this.lock = lock;
    }
    @Transactional(readOnly=true)
    public PageResponse<Profile> list(SessionUser principal, int page, int size) {
        requireAdmin(principal);
        PageResponse.validate(page, size);
        return PageResponse.from(users.findAll(PageRequest.of(page, size, Sort.by("username"))).map(Profile::from));
    }
    @Transactional(readOnly=true)
    public Profile get(SessionUser principal, long id) {
        requireAdmin(principal);
        return Profile.from(users.findWithAccessById(id).orElseThrow(ApiException::notFound));
    }
    @Transactional
    public Profile create(SessionUser principal, CreateUserRequest input) {
        lock.acquire();
        requireAdmin(principal);
        AuthService.validatePassword(input.password());
        var username = AppUser.normalizeUsername(input.username());
        if (users.existsByUsername(username)) {
            throw new ApiException(HttpStatus.CONFLICT, "DUPLICATE_CODE", "Tên đăng nhập đã được sử dụng.");
        }
        var ids = parseWarehouseIds(input.warehouseIds());
        validateWarehouses(ids);
        var user = new AppUser(username, input.displayName(), passwords.encode(input.password()), input.roleCodes(), ids);
        return Profile.from(users.saveAndFlush(user));
    }
    @Transactional
    public Profile update(SessionUser principal, long id, UpdateUserRequest input) {
        lock.acquire();
        requireAdmin(principal);
        var user = users.lockById(id).orElseThrow(ApiException::notFound);
        long expected;
        try { expected = Long.parseLong(input.expectedVersion()); }
        catch (NumberFormatException ex) { throw ApiException.invalid("Phiên bản dữ liệu không hợp lệ."); }
        if (user.getVersion() != expected) {
            throw new ApiException(HttpStatus.CONFLICT, "VERSION_CONFLICT", "Tài khoản đã được cập nhật. Vui lòng tải lại.");
        }
        if (input.displayName() != null && input.displayName().isBlank()) throw ApiException.invalid("Tên hiển thị không được để trống.");
        if (input.roleCodes() != null && input.roleCodes().isEmpty()) throw ApiException.invalid("Tài khoản cần ít nhất một vai trò.");
        boolean removesAdmin = Boolean.FALSE.equals(input.isActive())
                || (input.roleCodes() != null && !input.roleCodes().contains(RoleCode.ROLE_ADMIN));
        if (user.isActive() && user.getRoles().contains(RoleCode.ROLE_ADMIN) && removesAdmin
                && users.countActiveWithRole(RoleCode.ROLE_ADMIN) <= 1) {
            throw new ApiException(HttpStatus.CONFLICT, "LAST_ADMIN_REQUIRED", "Cần giữ ít nhất một quản trị viên đang hoạt động.");
        }
        Set<Long> ids = input.warehouseIds() == null ? null : parseWarehouseIds(input.warehouseIds());
        if (ids != null) validateWarehouses(ids);
        user.updateAccess(input.displayName(), input.isActive(), input.roleCodes(), ids);
        return Profile.from(users.saveAndFlush(user));
    }
    @Transactional
    public void bootstrap(String username, String password) {
        lock.acquire();
        if (users.count() != 0) return;
        if (username == null || !username.matches("[a-zA-Z0-9._-]{3,100}")) throw new IllegalArgumentException("Configure a valid bootstrap username.");
        if (password == null) throw new IllegalArgumentException("Configure a bootstrap password.");
        AuthService.validatePassword(password);
        users.saveAndFlush(new AppUser(username, "Quản trị viên", passwords.encode(password), Set.of(RoleCode.ROLE_ADMIN), Set.of()));
    }
    private void requireAdmin(SessionUser principal) {
        var current = users.findWithAccessById(principal.id()).orElseThrow(ApiException::unauthorized);
        if (!current.isActive() || current.getTokenVersion() != principal.tokenVersion()) throw ApiException.unauthorized();
        if (!current.getRoles().contains(RoleCode.ROLE_ADMIN)) throw ApiException.forbidden();
    }
    private Set<Long> parseWarehouseIds(Set<String> input) {
        try {
            var ids = input.stream().map(Long::parseLong).collect(Collectors.toSet());
            if (ids.stream().anyMatch(id -> id < 1)) throw ApiException.invalid("Mã kho không hợp lệ.");
            return ids;
        } catch (NumberFormatException ex) { throw ApiException.invalid("Mã kho không hợp lệ."); }
    }
    private void validateWarehouses(Set<Long> ids) {
        var existing = warehouses.findAllById(ids);
        if (existing.size() != ids.size() || existing.stream().anyMatch(w -> !w.isActive())) {
            throw ApiException.invalid("Danh sách kho không hợp lệ hoặc có kho ngừng hoạt động.");
        }
    }
}
