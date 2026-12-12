package vn.edu.hcmunre.inventory.auth;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Set;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.MockMvcPrint;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest
@AutoConfigureMockMvc(print=MockMvcPrint.NONE)
class AuthSqlServerIT {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    @Autowired UserRepository users;
    @Autowired PasswordEncoder passwords;
    @Autowired JwtEncoder encoder;
    @Autowired JwtProperties jwtProperties;
    @Autowired PlatformTransactionManager transactions;
    private long warehouse1;
    private long warehouse2;
    private AppUser admin;
    private AppUser staff;
    private static final String PASSWORD = "Test-only-password-2026!";

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        String url = System.getenv("INVENTORY_TEST_JDBC_URL");
        if (url == null || !url.matches(".*databaseName=NongSanInventory_Test_[a-f0-9]{32};.*")) {
            throw new IllegalStateException("Use scripts/test-backend.ps1 to supply an isolated SQL Server test database.");
        }
        registry.add("spring.datasource.url", () -> url);
        registry.add("app.jwt.secret-base64", () -> java.util.Base64.getEncoder().encodeToString(new byte[32]));
        registry.add("app.jwt.issuer", () -> "inventory-it");
        registry.add("app.jwt.audience", () -> "inventory-web-it");
        registry.add("app.bootstrap.enabled", () -> false);
        registry.add("app.login.max-attempts", () -> 1000);
    }

    @BeforeEach
    void setUp() {
        jdbc.update("DELETE FROM nguoi_dung_vai_tro");
        jdbc.update("DELETE FROM nguoi_dung_kho");
        jdbc.update("DELETE FROM nguoi_dung");
        jdbc.update("DELETE FROM kho");
        warehouse1 = warehouse("W1", "Kho thử nghiệm 1");
        warehouse2 = warehouse("W2", "Kho thử nghiệm 2");
        admin = users.saveAndFlush(new AppUser("admin.test", "Quản trị thử nghiệm", passwords.encode(PASSWORD), Set.of(RoleCode.ROLE_ADMIN), Set.of()));
        staff = users.saveAndFlush(new AppUser("staff.test", "Nhân viên thử nghiệm", passwords.encode(PASSWORD), Set.of(RoleCode.ROLE_STAFF), Set.of(warehouse1)));
    }

    @Test
    void migratesRealSchemaAndAuthenticatesWithoutLeakingHash() throws Exception {
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM sys.tables WHERE name <> 'lich_su_cap_nhat_csdl'", Integer.class)).isEqualTo(19); // 15 bảng V16 + 4 bảng V17
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM lich_su_cap_nhat_csdl WHERE version='12' AND success=1",Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM lich_su_cap_nhat_csdl WHERE version IN ('6','7') AND success=1",Integer.class)).isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM lich_su_cap_nhat_csdl WHERE version='3' AND success=1",Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM lich_su_cap_nhat_csdl WHERE version='4' AND success=1",Integer.class)).isEqualTo(1);
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(java.util.Map.of("username", "ADMIN.TEST", "password", PASSWORD))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.accessToken").isString())
                .andExpect(jsonPath("$.profile.id").value(admin.getId().toString()))
                .andExpect(jsonPath("$.profile.passwordHash").doesNotExist());
    }

    @Test
    void rejectsUnknownUserWrongPasswordAndDisabledAccountUniformly() throws Exception {
        for (String username : new String[]{"missing.user", "staff.test"}) {
            mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                    .content(json.writeValueAsString(java.util.Map.of("username", username, "password", "not-the-password"))))
                    .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        }
        jdbc.update("UPDATE nguoi_dung SET dang_hoat_dong=0 WHERE nguoi_dung_id=?", staff.getId());
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(java.util.Map.of("username", "staff.test", "password", PASSWORD))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void distinguishesMissingAuthenticationAndRoleAuthorization() throws Exception {
        mvc.perform(get("/api/v1/auth/me")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/users").header("Authorization", bearer("staff.test")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/users").header("Authorization", bearer("admin.test")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content[0].passwordHash").doesNotExist());
    }

    @Test
    void limitsWarehouseAccessAtResourceBoundary() throws Exception {
        String token = bearer("staff.test");
        mvc.perform(get("/api/v1/warehouses").header("Authorization", token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content.length()").value(1));
        mvc.perform(get("/api/v1/warehouses/" + warehouse1).header("Authorization", token)).andExpect(status().isOk());
        mvc.perform(get("/api/v1/warehouses/" + warehouse2).header("Authorization", token)).andExpect(status().isForbidden());
    }

    @Test
    void revokesEveryPreviouslyIssuedTokenOnLogout() throws Exception {
        String first = bearer("staff.test");
        String second = bearer("staff.test");
        mvc.perform(post("/api/v1/auth/logout").header("Authorization", first)).andExpect(status().isOk());
        mvc.perform(get("/api/v1/auth/me").header("Authorization", first)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/auth/me").header("Authorization", second)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/auth/me").header("Authorization", bearer("staff.test"))).andExpect(status().isOk());
    }

    @Test
    void passwordChangeChecksCurrentPasswordAndRevokesToken() throws Exception {
        String token = bearer("staff.test");
        String replacement = "Replacement-test-password!";
        mvc.perform(put("/api/v1/auth/password").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(java.util.Map.of("currentPassword", "wrong-password", "newPassword", replacement))))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/v1/auth/password").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(java.util.Map.of("currentPassword", PASSWORD, "newPassword", replacement))))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/auth/me").header("Authorization", token)).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(java.util.Map.of("username", "staff.test", "password", replacement))))
                .andExpect(status().isOk());
    }

    @Test
    void adminCreatesAccountRejectsDuplicateAndRevokesAccessChanges() throws Exception {
        String authorization = bearer("admin.test");
        String body = json.writeValueAsString(java.util.Map.of("username", "new.staff", "displayName", "Nhân viên mới",
                "password", PASSWORD, "roleCodes", Set.of("ROLE_STAFF"), "warehouseIds", Set.of(Long.toString(warehouse1))));
        var created = mvc.perform(post("/api/v1/users").header("Authorization", authorization).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.passwordHash").doesNotExist()).andReturn();
        mvc.perform(get(created.getResponse().getHeader("Location")).header("Authorization", authorization))
                .andExpect(status().isOk()).andExpect(jsonPath("$.username").value("new.staff"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
        mvc.perform(post("/api/v1/users").header("Authorization", authorization).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict());
        String oldToken = bearer("staff.test");
        mvc.perform(patch("/api/v1/users/" + staff.getId()).header("Authorization", authorization).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(java.util.Map.of("expectedVersion", "0", "isActive", false))))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/auth/me").header("Authorization", oldToken)).andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsInvalidInputAndUntrustedCorsOrigin() throws Exception {
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        mvc.perform(options("/api/v1/auth/login").header("Origin", "https://untrusted.invalid")
                .header("Access-Control-Request-Method", "POST")).andExpect(status().isForbidden());
    }

    @Test
    void ignoresElevatedRoleClaimAndRejectsRevokedVersion() throws Exception {
        var claims = JwtClaimsSet.builder().issuer(jwtProperties.issuer()).audience(List.of(jwtProperties.audience()))
                .subject(staff.getId().toString()).issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(600))
                .claim("ver", staff.getTokenVersion()).claim("roles", List.of("ROLE_ADMIN")).build();
        String token = "Bearer " + encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
        mvc.perform(get("/api/v1/users").header("Authorization", token)).andExpect(status().isForbidden());
        jdbc.update("UPDATE nguoi_dung SET phien_ban_dang_nhap=phien_ban_dang_nhap+1 WHERE nguoi_dung_id=?", staff.getId());
        mvc.perform(get("/api/v1/auth/me").header("Authorization", token)).andExpect(status().isUnauthorized());
    }

    @Test
    void preservesLastAdministratorAndRejectsStaleAccountEdits() throws Exception {
        String authorization = bearer("admin.test");
        mvc.perform(patch("/api/v1/users/" + admin.getId()).header("Authorization", authorization).contentType(MediaType.APPLICATION_JSON)
                .content("{\"expectedVersion\":\"0\",\"isActive\":false}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("LAST_ADMIN_REQUIRED"));
        jdbc.update("UPDATE nguoi_dung SET phien_ban=phien_ban+1 WHERE nguoi_dung_id=?", staff.getId());
        mvc.perform(patch("/api/v1/users/" + staff.getId()).header("Authorization", authorization).contentType(MediaType.APPLICATION_JSON)
                .content("{\"expectedVersion\":\"0\",\"isActive\":false}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("VERSION_CONFLICT"));
    }

    @Test
    void rejectsOverlongUnicodeCurrentPasswordWithoutServerError() throws Exception {
        mvc.perform(put("/api/v1/auth/password").header("Authorization", bearer("staff.test")).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(java.util.Map.of("currentPassword", "ắ".repeat(40), "newPassword", "Another-test-password!"))))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/not-implemented").header("Authorization", bearer("staff.test")))
                .andExpect(status().isNotFound());
    }

    @Test
    void preservesHttpMethodAndMediaTypeErrors() throws Exception {
        mvc.perform(get("/api/v1/auth/login").header("Authorization", bearer("staff.test")))
                .andExpect(status().isMethodNotAllowed());
        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.TEXT_PLAIN).content("not-json"))
                .andExpect(status().isUnsupportedMediaType());
    }

    @Test
    void enforcesSchemaForeignKeysPrecisionRulesAndTransactionRollback() {
        assertThatThrownBy(() -> jdbc.update("INSERT INTO nguoi_dung_kho(nguoi_dung_id,kho_id) VALUES (?,?)", staff.getId(), Long.MAX_VALUE))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update("INSERT INTO don_vi_tinh(ma_don_vi,ten_don_vi,so_chu_so_thap_phan) VALUES ('BAD','Bad',4)"))
                .isInstanceOf(DataIntegrityViolationException.class);
        long category = jdbc.queryForObject("INSERT INTO nhom_hang(ma_nhom_hang,ten_nhom_hang) OUTPUT INSERTED.nhom_hang_id VALUES ('TEST','Test')", Long.class);
        long unit = jdbc.queryForObject("INSERT INTO don_vi_tinh(ma_don_vi,ten_don_vi,so_chu_so_thap_phan) OUTPUT INSERTED.don_vi_id VALUES ('KG','kg',3)", Long.class);
        long product = jdbc.queryForObject("INSERT INTO san_pham(ma_san_pham,ten_san_pham,nhom_hang_id,don_vi_id) OUTPUT INSERTED.san_pham_id VALUES ('P1','Test',?,?)", Long.class, category, unit);
        long lot = jdbc.queryForObject("INSERT INTO lo_hang(ma_lo,san_pham_id,ngay_san_xuat,han_su_dung) OUTPUT INSERTED.lo_hang_id VALUES ('TEST-LOT',?,'20261101','20261110')", Long.class, product);
        long location = jdbc.queryForObject("INSERT INTO vi_tri_kho(kho_id,ma_vi_tri,ten_khu,ten_ke,ten_tang) OUTPUT INSERTED.vi_tri_id VALUES (?,'A','A','1','1')", Long.class, warehouse1);
        try {
            jdbc.update("INSERT INTO ton_kho(lo_hang_id,vi_tri_id,so_luong_ton) VALUES (?,?,5)", lot, location);
            var transaction = new TransactionTemplate(transactions);
            assertThatThrownBy(() -> transaction.executeWithoutResult(status -> {
                jdbc.update("UPDATE ton_kho SET so_luong_ton=10 WHERE lo_hang_id=? AND vi_tri_id=?", lot, location);
                jdbc.update("UPDATE ton_kho SET so_luong_ton=-1 WHERE lo_hang_id=? AND vi_tri_id=?", lot, location);
            })).isInstanceOf(DataIntegrityViolationException.class);
            assertThat(jdbc.queryForObject("SELECT so_luong_ton FROM ton_kho WHERE lo_hang_id=? AND vi_tri_id=?", java.math.BigDecimal.class, lot, location))
                    .isEqualByComparingTo("5");
        } finally {
            jdbc.update("DELETE FROM ton_kho WHERE lo_hang_id=?", lot);
            jdbc.update("DELETE FROM lo_hang WHERE lo_hang_id=?", lot);
            jdbc.update("DELETE FROM vi_tri_kho WHERE vi_tri_id=?", location);
            jdbc.update("DELETE FROM san_pham WHERE san_pham_id=?", product);
            jdbc.update("DELETE FROM nhom_hang WHERE nhom_hang_id=?", category);
            jdbc.update("DELETE FROM don_vi_tinh WHERE don_vi_id=?", unit);
        }
    }

    private String bearer(String username) throws Exception {
        var response = mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(java.util.Map.of("username", username, "password", PASSWORD))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return "Bearer " + json.readTree(response).path("accessToken").asText();
    }

    private long warehouse(String code, String name) {
        return jdbc.queryForObject("INSERT INTO kho(ma_kho,ten_kho) OUTPUT INSERTED.kho_id VALUES (?,?)", Long.class, code, name);
    }
}
