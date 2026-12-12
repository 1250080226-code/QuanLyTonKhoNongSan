package vn.edu.hcmunre.inventory.auth;

import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import vn.edu.hcmunre.inventory.common.PageResponse;
import static vn.edu.hcmunre.inventory.auth.AuthDtos.*;

@RestController
@RequestMapping("/api/v1/users")
@PreAuthorize("hasRole('ADMIN')")
public class UserAdminController {
    private final UserAdminService service;
    public UserAdminController(UserAdminService service) { this.service = service; }
    @GetMapping
    PageResponse<Profile> list(@AuthenticationPrincipal SessionUser principal,
            @RequestParam(defaultValue="0") int page, @RequestParam(defaultValue="20") int size) {
        return service.list(principal, page, size);
    }
    @PostMapping
    ResponseEntity<Profile> create(@AuthenticationPrincipal SessionUser principal, @Valid @RequestBody CreateUserRequest input) {
        var user = service.create(principal, input);
        return ResponseEntity.created(URI.create("/api/v1/users/" + user.id())).body(user);
    }
    @GetMapping("/{id}")
    Profile get(@AuthenticationPrincipal SessionUser principal, @PathVariable long id) {
        return service.get(principal, id);
    }
    @PatchMapping("/{id}")
    Profile update(@AuthenticationPrincipal SessionUser principal, @PathVariable long id, @Valid @RequestBody UpdateUserRequest input) {
        return service.update(principal, id, input);
    }
}
