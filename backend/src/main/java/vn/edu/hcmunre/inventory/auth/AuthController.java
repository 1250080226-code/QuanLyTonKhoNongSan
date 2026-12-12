package vn.edu.hcmunre.inventory.auth;

import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import static vn.edu.hcmunre.inventory.auth.AuthDtos.*;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
    private final AuthService auth;
    public AuthController(AuthService auth) { this.auth = auth; }
    @PostMapping("/login")
    LoginResponse login(@Valid @RequestBody LoginRequest input) { return auth.login(input); }
    @GetMapping("/me")
    Profile me(@AuthenticationPrincipal SessionUser principal) { return auth.current(principal); }
    @PostMapping("/logout")
    Message logout(@AuthenticationPrincipal SessionUser principal) {
        auth.logout(principal); return new Message("Đã đăng xuất.");
    }
    @PutMapping("/password")
    Message changePassword(@AuthenticationPrincipal SessionUser principal, @Valid @RequestBody ChangePasswordRequest input) {
        auth.changePassword(principal, input); return new Message("Đã đổi mật khẩu. Vui lòng đăng nhập lại.");
    }
}
