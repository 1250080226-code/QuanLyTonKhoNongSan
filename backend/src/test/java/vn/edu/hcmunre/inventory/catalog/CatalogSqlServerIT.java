package vn.edu.hcmunre.inventory.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.*;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.*;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hcmunre.inventory.auth.*;

@SpringBootTest
@AutoConfigureMockMvc(print=MockMvcPrint.NONE)
@Transactional
class CatalogSqlServerIT {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    @Autowired UserRepository users;
    @Autowired JwtTokenService tokens;
    String admin;
    String staff;
    String warehouse;
    String otherWarehouse;

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        String url = System.getenv("INVENTORY_TEST_JDBC_URL");
        if (url == null || !url.matches(".*databaseName=NongSanInventory_Test_[a-f0-9]{32};.*")) {
            throw new IllegalStateException("Use scripts/test-backend.ps1 with its isolated database.");
        }
        registry.add("spring.datasource.url", () -> url);
        registry.add("app.bootstrap.enabled", () -> false);
    }

    @BeforeEach
    void fixtures() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        warehouse = jdbc.queryForObject("INSERT INTO kho(ma_kho,ten_kho) OUTPUT INSERTED.kho_id VALUES (?,N'Kho kiểm thử')", Long.class, "CW-" + suffix).toString();
        otherWarehouse = jdbc.queryForObject("INSERT INTO kho(ma_kho,ten_kho) OUTPUT INSERTED.kho_id VALUES (?,N'Kho khác')", Long.class, "CO-" + suffix).toString();
        admin = bearer(new AppUser("ca." + suffix, "Admin", "unused-test-hash", Set.of(RoleCode.ROLE_ADMIN), Set.of()));
        staff = bearer(new AppUser("cs." + suffix, "Staff", "unused-test-hash", Set.of(RoleCode.ROLE_STAFF), Set.of(Long.valueOf(warehouse))));
    }

    @Test
    void anonymousVisitorsCanReadPublicCatalogWithoutOpeningInternalCatalog() throws Exception {
        mvc.perform(get("/api/v1/public/products")).andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray());
        mvc.perform(get("/api/v1/products")).andExpect(status().isUnauthorized());
    }

    @Test
    void createsListsSearchesAndEditsVietnameseCatalog() throws Exception {
        var category = create("categories", Map.of("code", "RAU", "name", "Rau ăn lá", "isActive", true));
        mvc.perform(get("/api/v1/categories").param("search", "Rau ăn lá").header("Authorization", staff))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content[0].name").value("Rau ăn lá"));
        mvc.perform(patch("/api/v1/categories/" + category.get("id").asText()).header("Authorization", admin)
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("code", "RAU", "name", "Rau củ", "isActive", false, "expectedVersion", category.get("version").asText()))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.isActive").value(false)).andExpect(jsonPath("$.version").value("1"));
    }

    @Test
    void staffCanReadButCannotChangeSharedCatalog() throws Exception {
        mvc.perform(get("/api/v1/suppliers").header("Authorization", staff)).andExpect(status().isOk());
        mvc.perform(post("/api/v1/suppliers").header("Authorization", staff).contentType(MediaType.APPLICATION_JSON)
                .content("{\"code\":\"NCC\",\"name\":\"Đối tác\",\"isActive\":true}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void sharedPartnerTableKeepsSupplierAndCustomerResourcesSeparated() throws Exception {
        var supplier=create("suppliers",Map.of("code","PARTNER","name","Nhà cung cấp thử","isActive",true));
        var customer=create("customers",Map.of("code","PARTNER","name","Khách hàng thử","isActive",true));
        assertThat(supplier.get("id").asText()).isNotEqualTo(customer.get("id").asText());
        mvc.perform(get("/api/v1/customers/"+supplier.get("id").asText()).header("Authorization",admin)).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/suppliers/"+customer.get("id").asText()).header("Authorization",admin)).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/suppliers").param("search","PARTNER").header("Authorization",admin)).andExpect(status().isOk()).andExpect(jsonPath("$.content.length()").value(1))
            .andExpect(jsonPath("$.content[0].name").value("Nhà cung cấp thử"));
    }
    @Test
    void rejectsDuplicateCode() throws Exception {
        var body = Map.of("code", "DUP", "name", "Nhóm thử", "isActive", true);
        create("categories", body);
        mvc.perform(post("/api/v1/categories").header("Authorization", admin).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)))
                .andExpect(status().isConflict());
    }

    @Test
    void rejectsOldVersionWithoutOverwriting() throws Exception {
        var row = create("categories", Map.of("code", "DUP", "name", "Nhóm thử", "isActive", true));
        mvc.perform(patch("/api/v1/categories/" + row.get("id").asText()).header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                .content("{\"code\":\"DUP\",\"name\":\"Không được ghi\",\"isActive\":true,\"expectedVersion\":\"99\"}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("VERSION_CONFLICT"));
        assertThat(jdbc.queryForObject("SELECT ten_nhom_hang FROM nhom_hang WHERE nhom_hang_id=?", String.class, row.get("id").asText())).isEqualTo("Nhóm thử");
    }

    @Test
    void validatesPrecisionAndProtectsUnitReferencedByProducts() throws Exception {
        var category = create("categories", Map.of("code", "C1", "name", "Trái cây", "isActive", true));
        var unit = create("units", Map.of("code", "KG", "name", "Kilôgam", "decimalPlaces", 3, "isActive", true));
        var product = create("products", Map.of("code", "NS01", "name", "Xoài cát", "categoryId", category.get("id").asText(), "unitId", unit.get("id").asText(), "issueStrategy", "FEFO", "safetyStock", "10.125", "isActive", true));
        assertThat(product.get("safetyStock").asText()).isEqualTo("10.125");
        mvc.perform(patch("/api/v1/units/" + unit.get("id").asText()).header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                .content("{\"code\":\"KG\",\"name\":\"Kilôgam\",\"decimalPlaces\":0,\"isActive\":true,\"expectedVersion\":\"0\"}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CATALOG_IN_USE"));
        mvc.perform(post("/api/v1/units").header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                .content("{\"code\":\"BAD\",\"name\":\"Sai\",\"decimalPlaces\":4,\"isActive\":true}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void filtersLocationsByWarehouseAndRejectsCrossWarehouseAccess() throws Exception {
        create("locations", Map.of("code", "A-01", "warehouseId", warehouse, "areaName", "Khu A", "rackName", "Kệ 1", "tierName", "Tầng 1", "isActive", true));
        mvc.perform(get("/api/v1/locations").param("warehouseId", warehouse).header("Authorization", staff))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content.length()").value(1));
        mvc.perform(get("/api/v1/locations").param("warehouseId", otherWarehouse).header("Authorization", staff)).andExpect(status().isForbidden());
    }

    @Test
    void rejectsBlankCodesUnknownFieldsAndOversizedPages() throws Exception {
        mvc.perform(post("/api/v1/categories").header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                .content("{\"code\":\"  \",\"name\":\"Tên\",\"isActive\":true}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/v1/categories").header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                .content("{\"code\":\"X\",\"name\":\"Tên\",\"isActive\":true,\"injected\":true}"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/products").param("size", "101").header("Authorization", staff)).andExpect(status().isBadRequest());
    }

    @Test
    void onlyAdminCanCreateWarehousesAndSeeInactiveOnes() throws Exception {
        var row = create("warehouses", Map.of("code", "KHO-MOI", "name", "Kho mới", "isActive", true));
        mvc.perform(patch("/api/v1/warehouses/" + row.get("id").asText()).header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                .content("{\"code\":\"KHO-MOI\",\"name\":\"Kho ngừng dùng\",\"isActive\":false,\"expectedVersion\":\"0\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.version").value("1"));
        mvc.perform(get("/api/v1/warehouses").param("includeInactive", "true").header("Authorization", staff)).andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/warehouses").header("Authorization", staff).contentType(MediaType.APPLICATION_JSON)
                .content("{\"code\":\"NO\",\"name\":\"Không được tạo\",\"isActive\":true}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void treatsSearchWildcardsAsLiteralText() throws Exception {
        create("categories", Map.of("code", "SAFE", "name", "Tên an toàn", "isActive", true));
        for (String search : List.of("%", "_", "[", "' OR 1=1 --")) {
            mvc.perform(get("/api/v1/categories").param("search", search).header("Authorization", admin))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.content.length()").value(0));
        }
    }

    @Test
    void preventsChangingProductUnitAfterALotExists() throws Exception {
        var category = create("categories", Map.of("code", "C", "name", "Nhóm", "isActive", true));
        var unit = create("units", Map.of("code", "KG", "name", "Kilôgam", "decimalPlaces", 3, "isActive", true));
        var second = create("units", Map.of("code", "TAN", "name", "Tấn", "decimalPlaces", 3, "isActive", true));
        var product = create("products", Map.of("code", "P", "name", "Nông sản", "categoryId", category.get("id").asText(), "unitId", unit.get("id").asText(), "issueStrategy", "FEFO", "safetyStock", "0", "isActive", true));
        jdbc.update("INSERT INTO lo_hang(ma_lo,san_pham_id,ngay_san_xuat,han_su_dung) VALUES ('TEST-LOT',?,'2026-01-01','2026-12-31')", product.get("id").asText());
        mvc.perform(patch("/api/v1/products/" + product.get("id").asText()).header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("code", "P", "name", "Nông sản", "categoryId", category.get("id").asText(), "unitId", second.get("id").asText(), "issueStrategy", "FEFO", "safetyStock", "0", "isActive", true, "expectedVersion", "0"))))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CATALOG_IN_USE"));
    }

    @Test
    void rejectsFractionalUnitPrecisionInsteadOfTruncatingIt() throws Exception {
        mvc.perform(post("/api/v1/units").header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                .content("{\"code\":\"BAD-FRACTION\",\"name\":\"Đơn vị không hợp lệ\",\"decimalPlaces\":2.5,\"isActive\":true}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void managerCanEditAssignedLocationsButCannotCreateInAnotherWarehouse() throws Exception {
        String manager = bearer(new AppUser("cm." + UUID.randomUUID().toString().substring(0, 8), "Manager", "unused-test-hash", Set.of(RoleCode.ROLE_WAREHOUSE_MANAGER), Set.of(Long.valueOf(warehouse))));
        var body = new HashMap<String,Object>(Map.of("code", "A1", "warehouseId", warehouse, "areaName", "Khu A", "rackName", "Kệ 1", "tierName", "Tầng 1", "isActive", true));
        mvc.perform(post("/api/v1/locations").header("Authorization", manager).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body))).andExpect(status().isCreated());
        body.put("warehouseId", otherWarehouse);
        mvc.perform(post("/api/v1/locations").header("Authorization", manager).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body))).andExpect(status().isForbidden());
    }

    @Test
    void preventsDisablingWarehouseOrLocationContainingStock() throws Exception {
        var category = create("categories", Map.of("code", "C", "name", "Nhóm", "isActive", true));
        var unit = create("units", Map.of("code", "KG", "name", "Kilôgam", "decimalPlaces", 3, "isActive", true));
        var product = create("products", Map.of("code", "P", "name", "Nông sản", "categoryId", category.get("id").asText(), "unitId", unit.get("id").asText(), "issueStrategy", "FEFO", "safetyStock", "0", "isActive", true));
        var location = create("locations", Map.of("code", "A1", "warehouseId", warehouse, "areaName", "Khu A", "rackName", "Kệ 1", "tierName", "Tầng 1", "isActive", true));
        long lot = jdbc.queryForObject("INSERT INTO lo_hang(ma_lo,san_pham_id,ngay_san_xuat,han_su_dung) OUTPUT INSERTED.lo_hang_id VALUES ('TEST-LOT',?,'2026-01-01','2026-12-31')", Long.class, product.get("id").asText());
        jdbc.update("INSERT INTO ton_kho(lo_hang_id,vi_tri_id,so_luong_ton) VALUES (?,?,1)", lot, location.get("id").asText());
        mvc.perform(patch("/api/v1/locations/" + location.get("id").asText()).header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("code", "A1", "warehouseId", warehouse, "areaName", "Khu A", "rackName", "Kệ 1", "tierName", "Tầng 1", "isActive", false, "expectedVersion", "0"))))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CATALOG_IN_USE"));
        mvc.perform(patch("/api/v1/warehouses/" + warehouse).header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                .content("{\"code\":\"CW\",\"name\":\"Kho kiểm thử\",\"isActive\":false,\"expectedVersion\":\"0\"}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CATALOG_IN_USE"));
    }

    @Test
    void savesOptionalProductImageAndServesItOnlyToAuthenticatedReaders() throws Exception {
        var body = imageProductBody();
        body.put("imageDataUrl", testImage());
        var product = create("products", body);
        String id = product.get("id").asText();
        assertThat(product.get("hasImage").asBoolean()).isTrue();
        assertThat(product.has("imageDataUrl")).isFalse();
        assertThat(product.get("imageVersion").asText()).isEqualTo("1");
        mvc.perform(get("/api/v1/products/" + id + "/image")).andExpect(status().isUnauthorized());
        byte[] image = mvc.perform(get("/api/v1/products/" + id + "/image").header("Authorization", staff))
                .andExpect(status().isOk()).andExpect(content().contentType(MediaType.IMAGE_PNG))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andReturn().getResponse().getContentAsByteArray();
        assertThat(javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(image)).getWidth()).isEqualTo(2);
        body.remove("imageDataUrl");
        body.put("expectedVersion", product.get("version").asText());
        mvc.perform(patch("/api/v1/products/" + id).header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body))).andExpect(status().isOk()).andExpect(jsonPath("$.hasImage").value(true));
        body.put("imageDataUrl", "");
        mvc.perform(patch("/api/v1/products/" + id).header("Authorization", staff).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body))).andExpect(status().isForbidden());
    }

    @Test
    void removesImageAndRejectsStaleEditsWithoutLosingCurrentImage() throws Exception {
        var body = imageProductBody();
        body.put("imageDataUrl", testImage());
        var product = create("products", body);
        String id = product.get("id").asText();
        body.put("imageDataUrl", "");
        body.put("expectedVersion", "999");
        mvc.perform(patch("/api/v1/products/" + id).header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body))).andExpect(status().isConflict());
        mvc.perform(get("/api/v1/products/" + id + "/image").header("Authorization", staff)).andExpect(status().isOk());
        body.put("expectedVersion", product.get("version").asText());
        mvc.perform(patch("/api/v1/products/" + id).header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body))).andExpect(status().isOk()).andExpect(jsonPath("$.hasImage").value(false));
        mvc.perform(get("/api/v1/products/" + id + "/image").header("Authorization", staff)).andExpect(status().isNotFound());
    }

    @Test
    void rejectsInvalidImagesBeforeCreatingAnyProduct() throws Exception {
        var body = imageProductBody();
        for (String image : List.of("https://example.test/a.png", "data:image/svg+xml;base64,PHN2Zy8+", "data:image/png;base64,bm90LWFuLWltYWdl")) {
            body.put("imageDataUrl", image);
            mvc.perform(post("/api/v1/products").header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                    .content(json.writeValueAsString(body))).andExpect(status().isBadRequest());
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM san_pham WHERE ma_san_pham='IMAGE-P'", Integer.class)).isZero();
        }
        body.remove("imageDataUrl");
        var product = create("products", body);
        assertThat(product.get("hasImage").asBoolean()).isFalse();
    }

    @Test
    void storesSupplierLogoAndPreservesItUntilExplicitRemovalWithTheCurrentVersion() throws Exception {
        var body = new LinkedHashMap<String,Object>(Map.of("code", "LOGO", "name", "Nhà cung cấp có logo", "isActive", true, "imageDataUrl", testImage()));
        var supplier = create("suppliers", body);
        String path = "/api/v1/suppliers/" + supplier.get("id").asText();
        assertThat(supplier.get("hasImage").asBoolean()).isTrue();
        assertThat(supplier.get("imageVersion").asText()).isEqualTo("1");
        assertThat(supplier.has("imageDataUrl")).isFalse();
        mvc.perform(get(path + "/image")).andExpect(status().isUnauthorized());
        byte[] logo = mvc.perform(get(path + "/image").header("Authorization", staff)).andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG)).andExpect(header().string("Cache-Control", "no-store"))
                .andReturn().getResponse().getContentAsByteArray();
        assertThat(javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(logo)).getWidth()).isEqualTo(2);
        body.remove("imageDataUrl"); body.put("expectedVersion", supplier.get("version").asText()); body.put("name", "Nhà cung cấp đã cập nhật");
        var updated = json.readTree(mvc.perform(patch(path).header("Authorization", admin).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.imageVersion").value("1")).andExpect(jsonPath("$.version").value("1")).andReturn().getResponse().getContentAsString());
        body.put("imageDataUrl", "");
        mvc.perform(patch(path).header("Authorization", admin).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body))).andExpect(status().isConflict());
        mvc.perform(get(path + "/image").header("Authorization", staff)).andExpect(status().isOk()).andExpect(content().bytes(logo));
        body.put("expectedVersion", updated.get("version").asText());
        mvc.perform(patch(path).header("Authorization", admin).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.hasImage").value(false)).andExpect(jsonPath("$.imageVersion").value("2"));
        mvc.perform(get(path + "/image").header("Authorization", staff)).andExpect(status().isNotFound());
    }

    @Test
    void rejectsInvalidSupplierLogosWithoutCreatingSupplierRows() throws Exception {
        for (String logo : List.of("https://example.test/logo.png", "data:image/svg+xml;base64,PHN2Zy8+", "data:image/png;base64,bm90LWFuLWltYWdl")) {
            mvc.perform(post("/api/v1/suppliers").header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                    .content(json.writeValueAsString(Map.of("code", "BADLOGO", "name", "Logo không hợp lệ", "isActive", true, "imageDataUrl", logo))))
                    .andExpect(status().isBadRequest());
        }
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM doi_tac WHERE loai_doi_tac='NCC' AND ma_doi_tac='BADLOGO'", Integer.class)).isZero();
    }

    @Test
    void staffCanReadSupplierLogoButCannotUploadOrRemoveIt() throws Exception {
        var body = new LinkedHashMap<String,Object>(Map.of("code", "LOGO", "name", "Nhà cung cấp", "isActive", true, "imageDataUrl", testImage()));
        var supplier = create("suppliers", body);
        mvc.perform(post("/api/v1/suppliers").header("Authorization", staff).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body))).andExpect(status().isForbidden());
        body.put("imageDataUrl", ""); body.put("expectedVersion", supplier.get("version").asText());
        mvc.perform(patch("/api/v1/suppliers/" + supplier.get("id").asText()).header("Authorization", staff).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body))).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/suppliers/" + supplier.get("id").asText() + "/image").header("Authorization", staff)).andExpect(status().isOk());
    }

    @Test
    void supplierLogoIsOptionalAndCustomerContractDoesNotAcceptImages() throws Exception {
        var body = new LinkedHashMap<String,Object>(Map.of("code", "NOLOGO", "name", "Nhà cung cấp chưa có logo", "isActive", true));
        var supplier = create("suppliers", body);
        assertThat(supplier.get("hasImage").asBoolean()).isFalse();
        assertThat(supplier.get("imageVersion").asText()).isEqualTo("0");
        String path = "/api/v1/suppliers/" + supplier.get("id").asText();
        mvc.perform(get(path + "/image").header("Authorization", staff)).andExpect(status().isNotFound());
        body.put("imageDataUrl", testImage()); body.put("expectedVersion", supplier.get("version").asText());
        mvc.perform(patch(path).header("Authorization", admin).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.hasImage").value(true)).andExpect(jsonPath("$.imageVersion").value("1"));
        body.remove("expectedVersion");
        mvc.perform(post("/api/v1/customers").header("Authorization", admin).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body))).andExpect(status().isBadRequest());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM san_pham WHERE du_lieu_anh IS NOT NULL", Integer.class)).isZero();
    }

    @Test
    void publicProjectionContainsPresentationOnlyAndContactDoesNotExposeAccounts() throws Exception {
        var body = imageProductBody();
        body.put("isPublished",true); body.put("publicDescription","Nông sản tươi");
        body.put("packagingSpecification","Thùng 5 kg"); body.put("qualityStandard","Theo thỏa thuận giao nhận");
        body.put("storageNote","Ghi chú nội bộ tuyệt đối không công khai");
        var product = create("products",body);
        var response = mvc.perform(get("/api/v1/public/products")).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1)).andExpect(jsonPath("$.content[0].packagingSpecification").value("Thùng 5 kg"))
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        var row = json.readTree(response).get("content").get(0);
        var names = new HashSet<String>(); row.fieldNames().forEachRemaining(names::add);
        assertThat(names).containsExactlyInAnyOrder("id","code","name","categoryId","categoryName","unitCode","publicDescription","packagingSpecification","qualityStandard","hasImage","imageVersion","storageTemperatureMin","storageTemperatureMax","seasonMode","seasonMonths","seasonNote");
        assertThat(row.get("id").isTextual()).isTrue();
        mvc.perform(get("/api/v1/public/products/"+product.get("id").asText())).andExpect(status().isOk())
                .andExpect(jsonPath("$.storageNote").doesNotExist()).andExpect(jsonPath("$.safetyStock").doesNotExist());
        mvc.perform(get("/api/v1/public/categories")).andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1));
        mvc.perform(get("/api/v1/public/contact")).andExpect(status().isOk()).andExpect(jsonPath("$.organization").value("Nông Sản"))
                .andExpect(jsonPath("$.email").value("")).andExpect(jsonPath("$.username").doesNotExist());
    }

    @Test
    void publicImagesAndDetailsFollowOptInAndVersionCheckedWithdrawal() throws Exception {
        var body = imageProductBody(); body.put("imageDataUrl",testImage());
        var product = create("products",body);
        String path = "/api/v1/public/products/"+product.get("id").asText();
        assertThat(product.get("isPublished").asBoolean()).isFalse();
        mvc.perform(get(path)).andExpect(status().isNotFound());
        mvc.perform(get(path+"/image")).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/public/categories")).andExpect(jsonPath("$.totalElements").value(0));
        body.put("expectedVersion",product.get("version").asText()); body.put("isPublished",true); body.remove("imageDataUrl");
        mvc.perform(patch("/api/v1/products/"+product.get("id").asText()).header("Authorization",admin).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.version").value("1"));
        mvc.perform(get(path+"/image")).andExpect(status().isOk()).andExpect(content().contentType("image/png"))
                .andExpect(header().string("Cache-Control","no-store"));
        body.put("isPublished",false);
        mvc.perform(patch("/api/v1/products/"+product.get("id").asText()).header("Authorization",admin).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body))).andExpect(status().isConflict());
        mvc.perform(get(path)).andExpect(status().isOk());
        body.put("expectedVersion","1");
        mvc.perform(patch("/api/v1/products/"+product.get("id").asText()).header("Authorization",admin).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body))).andExpect(status().isOk());
        mvc.perform(get(path)).andExpect(status().isNotFound());
        mvc.perform(get(path+"/image")).andExpect(status().isNotFound());
    }

    @Test
    void deactivatedProductsCategoriesAndUnitsAreNotPublic() throws Exception {
        var body = imageProductBody(); body.put("isPublished",true); body.put("imageDataUrl",testImage());
        var product = create("products",body);
        String id = product.get("id").asText();
        for (String table : List.of("products","categories","units")) {
            String key = table.equals("products") ? "product" : table.equals("categories") ? "category" : "unit";
            String value = table.equals("products") ? id : body.get(key+"Id").toString();
            // Names are fixed by this test, not supplied by a request.
            jdbc.update("UPDATE "+(table.equals("products")?"san_pham":table.equals("categories")?"nhom_hang":"don_vi_tinh")+" SET dang_hoat_dong=0 WHERE "+(key.equals("product")?"san_pham":key.equals("category")?"nhom_hang":"don_vi")+"_id=?",value);
            mvc.perform(get("/api/v1/public/products/"+id)).andExpect(status().isNotFound());
            mvc.perform(get("/api/v1/public/products/"+id+"/image")).andExpect(status().isNotFound());
            mvc.perform(get("/api/v1/public/products")).andExpect(jsonPath("$.totalElements").value(0));
            jdbc.update("UPDATE "+(table.equals("products")?"san_pham":table.equals("categories")?"nhom_hang":"don_vi_tinh")+" SET dang_hoat_dong=1 WHERE "+(key.equals("product")?"san_pham":key.equals("category")?"nhom_hang":"don_vi")+"_id=?",value);
        }
    }

    @Test
    void publicSearchEscapesWildcardsAndPaginatesWithCategoryScope() throws Exception {
        var body = imageProductBody(); body.put("isPublished",true); body.put("name","Rau_100%");
        create("products",body); body.put("code","IMAGE-Z"); body.put("name","Xoài cát"); create("products",body);
        for (String literal : List.of("%","_","Rau_100%")) {
            mvc.perform(get("/api/v1/public/products").param("search",literal)).andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1));
        }
        mvc.perform(get("/api/v1/public/products").param("search","' OR 1=1--")).andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get("/api/v1/public/products").param("categoryId",body.get("categoryId").toString()).param("size","1").param("page","1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalPages").value(2)).andExpect(jsonPath("$.content[0].code").value("IMAGE-Z"));
        mvc.perform(get("/api/v1/public/products").param("categoryId","9223372036854775807")).andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void publicEndpointsValidateInputAndNeverAcceptWrites() throws Exception {
        for (var pair : List.of(Map.entry("size","101"),Map.entry("page","-1"),Map.entry("page","2147483647"),Map.entry("categoryId","0"),Map.entry("search","x".repeat(201)))) {
            mvc.perform(get("/api/v1/public/products").param(pair.getKey(),pair.getValue())).andExpect(status().isBadRequest());
        }
        mvc.perform(get("/api/v1/public/products/abc")).andExpect(status().isBadRequest());
        mvc.perform(post("/api/v1/public/products").contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/public/products").header("Authorization",admin).contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isForbidden());
        var body=imageProductBody(); body.put("isPublished",true);
        mvc.perform(post("/api/v1/products").header("Authorization",staff).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body))).andExpect(status().isForbidden());
        body.put("publicDescription","x".repeat(1001));
        mvc.perform(post("/api/v1/products").header("Authorization",admin).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body))).andExpect(status().isBadRequest());
    }

    @Test
    void olderCatalogClientsPreservePublicationFieldsWhenOmitted() throws Exception {
        var body=imageProductBody(); body.put("isPublished",true); body.put("qualityStandard","Kiểm tra khi giao nhận");
        var product=create("products",body);
        body.remove("isPublished"); body.remove("qualityStandard"); body.put("expectedVersion",product.get("version").asText());
        mvc.perform(patch("/api/v1/products/"+product.get("id").asText()).header("Authorization",admin).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.isPublished").value(true)).andExpect(jsonPath("$.qualityStandard").value("Kiểm tra khi giao nhận"));
    }

    private Map<String,Object> imageProductBody() throws Exception {
        var category = create("categories", Map.of("code", "IMAGE-C", "name", "Nhóm ảnh", "isActive", true));
        var unit = create("units", Map.of("code", "IMAGE-U", "name", "Kilôgam", "decimalPlaces", 3, "isActive", true));
        return new HashMap<>(Map.of("code", "IMAGE-P", "name", "Nông sản có ảnh", "categoryId", category.get("id").asText(),
                "unitId", unit.get("id").asText(), "issueStrategy", "FEFO", "safetyStock", "0", "isActive", true));
    }
    @Test void storageTemperatureRangeIsValidatedPreservedAndPublishedExplicitly() throws Exception {
        var body=imageProductBody();body.put("storageTemperatureMin","2.5");body.put("storageTemperatureMax","8");body.put("isPublished",true);
        var product=create("products",body);String id=product.path("id").asText();assertThat(product.path("storageTemperatureMin").asText()).isEqualTo("2.5");
        mvc.perform(get("/api/v1/public/products/"+id)).andExpect(status().isOk()).andExpect(jsonPath("$.storageTemperatureMax").value("8.0"));
        body.put("expectedVersion","0");body.put("name","Nông sản đổi tên");body.remove("storageTemperatureMin");body.remove("storageTemperatureMax");
        mvc.perform(patch("/api/v1/products/"+id).header("Authorization",admin).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body))).andExpect(status().isOk()).andExpect(jsonPath("$.storageTemperatureMin").value("2.5"));
        body.put("expectedVersion","1");
        for(var range:List.of(List.of("9","8"),List.of("-81","0"),List.of("1.01","2"),List.of("","2"))) {
            body.put("storageTemperatureMin",range.get(0));body.put("storageTemperatureMax",range.get(1));
            mvc.perform(patch("/api/v1/products/"+id).header("Authorization",admin).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body))).andExpect(status().isBadRequest());
        }
        body.put("storageTemperatureMin","");body.put("storageTemperatureMax","");
        mvc.perform(patch("/api/v1/products/"+id).header("Authorization",admin).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body))).andExpect(status().isOk()).andExpect(jsonPath("$.storageTemperatureMin").doesNotExist());
    }
    @Test
    void seasonCalendarIsPersistedAndIncludedInBothPublicProjections() throws Exception {
        var body=imageProductBody(); body.put("isPublished",true); body.put("seasonMode","MONTHLY");
        body.put("seasonMonths",List.of(11,12,1,2)); body.put("seasonNote","Vụ chính theo vùng trồng của đơn vị.");
        var product=create("products",body); String id=product.get("id").asText();
        assertThat(product.get("seasonMonths").toString()).isEqualTo("[1,2,11,12]");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM thang_mua_vu_san_pham WHERE san_pham_id=?",Integer.class,id)).isEqualTo(4);
        for(String path:List.of("/api/v1/public/products/"+id,"/api/v1/products/"+id)) {
            mvc.perform(get(path).header("Authorization",staff)).andExpect(status().isOk())
                    .andExpect(jsonPath("$.seasonMode").value("MONTHLY"))
                    .andExpect(jsonPath("$.seasonMonths").value(org.hamcrest.Matchers.contains(1,2,11,12)))
                    .andExpect(jsonPath("$.seasonNote").value("Vụ chính theo vùng trồng của đơn vị."));
        }
        mvc.perform(get("/api/v1/public/products")).andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].seasonMonths").value(org.hamcrest.Matchers.contains(1,2,11,12)))
                .andExpect(jsonPath("$.content[0].safetyStock").doesNotExist());
    }

    @Test
    void changesToMonthsAdvanceVersionAndOldClientsPreserveTheCalendar() throws Exception {
        var body=imageProductBody(); body.put("isPublished",true); body.put("seasonMode","MONTHLY"); body.put("seasonMonths",List.of(1));
        var product=create("products",body); String id=product.get("id").asText();
        body.put("expectedVersion",product.get("version").asText()); body.put("seasonMonths",List.of(11,12));
        mvc.perform(patch("/api/v1/products/"+id).header("Authorization",admin).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.version").value("1"));
        body.put("seasonMonths",List.of(3));
        mvc.perform(patch("/api/v1/products/"+id).header("Authorization",admin).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body))).andExpect(status().isConflict());
        mvc.perform(get("/api/v1/public/products/"+id)).andExpect(jsonPath("$.seasonMonths").value(org.hamcrest.Matchers.contains(11,12)));
        body.remove("seasonMode"); body.remove("seasonMonths"); body.put("expectedVersion","1"); body.put("name","Tên mới giữ lịch mùa vụ");
        mvc.perform(patch("/api/v1/products/"+id).header("Authorization",admin).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.seasonMode").value("MONTHLY"))
                .andExpect(jsonPath("$.seasonMonths").value(org.hamcrest.Matchers.contains(11,12)));
    }

    @Test
    void yearRoundAndUnspecifiedClearMonthsWithoutChangingPublicationOrStock() throws Exception {
        var body=imageProductBody(); body.put("seasonMode","MONTHLY"); body.put("seasonMonths",List.of(1,12));
        var product=create("products",body); String id=product.get("id").asText();
        int version=0;
        for(String mode:List.of("YEAR_ROUND","UNSPECIFIED")) {
            body.put("expectedVersion",String.valueOf(version++)); body.put("seasonMode",mode); body.put("seasonMonths",List.of());
            mvc.perform(patch("/api/v1/products/"+id).header("Authorization",admin).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.seasonMode").value(mode))
                    .andExpect(jsonPath("$.seasonMonths").isEmpty()).andExpect(jsonPath("$.isPublished").value(false));
        }
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM thang_mua_vu_san_pham WHERE san_pham_id=?",Integer.class,id)).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM ton_kho",Integer.class)).isZero();
        mvc.perform(get("/api/v1/public/products/"+id)).andExpect(status().isNotFound());
    }

    @Test
    void rejectsInvalidCalendarsAndOversizedNotes() throws Exception {
        var body=imageProductBody(); body.put("seasonMode","MONTHLY");
        for(var months:List.of(List.of(),List.of(0),List.of(13),List.of(1,1),List.of(1.5),Arrays.asList(1,null))) {
            body.put("seasonMonths",months);
            mvc.perform(post("/api/v1/products").header("Authorization",admin).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body))).andExpect(status().isBadRequest());
        }
        body.put("seasonMonths",List.of(1)); body.put("seasonMode","YEAR_ROUND");
        mvc.perform(post("/api/v1/products").header("Authorization",admin).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body))).andExpect(status().isBadRequest());
        body.remove("seasonMode");
        mvc.perform(post("/api/v1/products").header("Authorization",admin).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body))).andExpect(status().isBadRequest());
        body.put("seasonMode","MONTHLY"); body.put("seasonNote","x".repeat(501));
        mvc.perform(post("/api/v1/products").header("Authorization",admin).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body))).andExpect(status().isBadRequest());
    }

    @Test
    void staffAndAnonymousCannotChangeSeasonCalendar() throws Exception {
        var body=imageProductBody(); var product=create("products",body); String id=product.get("id").asText();
        assertThat(product.get("seasonMode").asText()).isEqualTo("UNSPECIFIED");
        body.put("expectedVersion",product.get("version").asText()); body.put("seasonMode","YEAR_ROUND"); body.put("seasonMonths",List.of());
        mvc.perform(patch("/api/v1/products/"+id).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body))).andExpect(status().isUnauthorized());
        mvc.perform(patch("/api/v1/products/"+id).header("Authorization",staff).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body))).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/products/"+id).header("Authorization",staff)).andExpect(status().isOk()).andExpect(jsonPath("$.seasonMode").value("UNSPECIFIED"));
    }

    private String testImage() throws Exception {
        var image = new java.awt.image.BufferedImage(2, 2, java.awt.image.BufferedImage.TYPE_INT_RGB);
        var output = new java.io.ByteArrayOutputStream();
        javax.imageio.ImageIO.write(image, "png", output);
        return "data:image/png;base64," + Base64.getEncoder().encodeToString(output.toByteArray());
    }
    private String bearer(AppUser user) { return "Bearer " + tokens.issueFor(users.saveAndFlush(user)).value(); }
    private JsonNode create(String resource, Object body) throws Exception {
        var result = mvc.perform(post("/api/v1/" + resource).header("Authorization", admin).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)))
                .andExpect(status().isCreated()).andExpect(header().exists("Location")).andReturn();
        return json.readTree(result.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8));
    }
}
