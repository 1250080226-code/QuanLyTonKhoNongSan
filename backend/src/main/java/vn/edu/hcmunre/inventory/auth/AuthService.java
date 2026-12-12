package vn.edu.hcmunre.inventory.auth;

import java.nio.charset.StandardCharsets;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hcmunre.inventory.common.ApiException;
import static vn.edu.hcmunre.inventory.auth.AuthDtos.*;

@Service
public class AuthService {
    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final JwtTokenService tokens;
    private final String dummyHash;
    public AuthService(UserRepository users, PasswordEncoder passwords, JwtTokenService tokens) {
        this.users = users; this.passwords = passwords; this.tokens = tokens;
        this.dummyHash = passwords.encode("non-account-placeholder");
    }
    @Transactional(readOnly=true)
    public LoginResponse login(LoginRequest input) {
        var user = users.findByUsername(AppUser.normalizeUsername(input.username())).orElse(null);
        // Always verify a hash, including missing users, to avoid an obvious
        // user-enumeration timing shortcut. Never return a distinct lock error.
        boolean matches = input.password().getBytes(StandardCharsets.UTF_8).length <= 72
                && passwords.matches(input.password(), user == null ? dummyHash : user.getPasswordHash());
        if (user == null || !matches || !user.isActive()) throw ApiException.unauthorized();
        var token = tokens.issueFor(user);
        return new LoginResponse(token.value(), token.expiresAt(), Profile.from(user));
    }
    @Transactional(readOnly=true)
    public Profile current(SessionUser principal) {
        return Profile.from(requireCurrent(principal, false));
    }
    @Transactional
    public void logout(SessionUser principal) {
        requireCurrent(principal, true).revokeTokens();
    }
    @Transactional
    public void changePassword(SessionUser principal, ChangePasswordRequest input) {
        var user = requireCurrent(principal, true);
        if (input.currentPassword().getBytes(StandardCharsets.UTF_8).length > 72
                || !passwords.matches(input.currentPassword(), user.getPasswordHash())) {
            throw ApiException.invalid("Mật khẩu hiện tại không đúng.");
        }
        validatePassword(input.newPassword());
        user.changePassword(passwords.encode(input.newPassword()));
    }
    private AppUser requireCurrent(SessionUser principal, boolean lock) {
        var user = (lock ? users.lockById(principal.id()) : users.findWithAccessById(principal.id()))
                .orElseThrow(ApiException::unauthorized);
        // Recheck under the mutation lock: another request may have revoked
        // this token after the security filter accepted it.
        if (!user.isActive() || user.getTokenVersion() != principal.tokenVersion()) throw ApiException.unauthorized();
        return user;
    }
    public static void validatePassword(String value) {
        if (value.length() < 12 || value.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw ApiException.invalid("Mật khẩu cần ít nhất 12 ký tự và không được quá dài.");
        }
    }
}
