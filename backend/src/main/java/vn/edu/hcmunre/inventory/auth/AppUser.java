package vn.edu.hcmunre.inventory.auth;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import org.hibernate.annotations.Nationalized;
import org.hibernate.annotations.BatchSize;

@Entity
@Table(name = "nguoi_dung")
public class AppUser {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "nguoi_dung_id")
    private Long id;
    @Nationalized @Column(name = "ten_dang_nhap", nullable = false, length = 100)
    private String username;
    @Nationalized @Column(name = "ten_hien_thi", nullable = false, length = 150)
    private String displayName;
    @Column(name = "mat_khau_bam", nullable = false, length = 255)
    private String passwordHash;
    @Column(name = "dang_hoat_dong", nullable = false)
    private boolean active = true;
    @Column(name = "phien_ban_dang_nhap", nullable = false)
    private long tokenVersion;
    @Version @Column(name = "phien_ban", nullable = false)
    private Long version;
    @Column(name = "thoi_diem_tao", insertable = false, updatable = false)
    private LocalDateTime createdAt;
    @ElementCollection
    @BatchSize(size=100)
    @CollectionTable(name = "nguoi_dung_vai_tro", joinColumns = @JoinColumn(name = "nguoi_dung_id"))
    @Column(name = "ma_vai_tro", nullable = false, length = 32)
    @Enumerated(EnumType.STRING)
    private Set<RoleCode> roles = new HashSet<>();
    @ElementCollection
    @BatchSize(size=100)
    @CollectionTable(name = "nguoi_dung_kho", joinColumns = @JoinColumn(name = "nguoi_dung_id"))
    @Column(name = "kho_id", nullable = false)
    private Set<Long> warehouseIds = new HashSet<>();

    protected AppUser() {}

    public AppUser(String username, String displayName, String passwordHash, Set<RoleCode> roles, Set<Long> warehouseIds) {
        this.username = normalizeUsername(username);
        this.displayName = displayName.trim();
        this.passwordHash = passwordHash;
        this.roles.addAll(roles);
        this.warehouseIds.addAll(warehouseIds);
    }

    public static String normalizeUsername(String username) {
        return username.trim().toLowerCase(Locale.ROOT);
    }

    public Long getId() { return id; }
    public String getUsername() { return username; }
    public String getDisplayName() { return displayName; }
    public String getPasswordHash() { return passwordHash; }
    public boolean isActive() { return active; }
    public long getTokenVersion() { return tokenVersion; }
    public Long getVersion() { return version; }
    public Set<RoleCode> getRoles() { return Set.copyOf(roles); }
    public Set<Long> getWarehouseIds() { return Set.copyOf(warehouseIds); }

    public void revokeTokens() { tokenVersion = Math.incrementExact(tokenVersion); }

    public void changePassword(String encodedPassword) {
        passwordHash = encodedPassword;
        revokeTokens();
    }

    public void updateAccess(String displayName, Boolean active, Set<RoleCode> roles, Set<Long> warehouseIds) {
        if (displayName != null) this.displayName = displayName.trim();
        if (active != null) this.active = active;
        if (roles != null) { this.roles.clear(); this.roles.addAll(roles); }
        if (warehouseIds != null) { this.warehouseIds.clear(); this.warehouseIds.addAll(warehouseIds); }
        // A JWT remains signed after a permission change, so revoke its version
        // in the same transaction as the new access rules.
        revokeTokens();
    }
}
