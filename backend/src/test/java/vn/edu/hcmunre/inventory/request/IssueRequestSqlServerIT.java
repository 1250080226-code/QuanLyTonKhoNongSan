package vn.edu.hcmunre.inventory.request;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import com.fasterxml.jackson.databind.*;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.*;
import org.springframework.boot.test.context.*;
import org.springframework.context.annotation.*;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.*;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hcmunre.inventory.auth.*;

/** Tình huống kiểm thử mục 9 của kế hoạch xuất kho theo yêu cầu & kiểm tra chất lượng. */
@SpringBootTest
@AutoConfigureMockMvc(print=MockMvcPrint.NONE)
@Transactional
class IssueRequestSqlServerIT {
    @TestConfiguration static class Time { @Bean @Primary Clock businessClock() { return Clock.fixed(Instant.parse("2026-11-06T03:00:00Z"), ZoneOffset.UTC); } }
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    @Autowired UserRepository users;
    @Autowired JwtTokenService tokens;
    long warehouse, product, location, supplier, customer, category;
    String admin, staff, manager, suffix;

    @DynamicPropertySource static void database(DynamicPropertyRegistry registry) {
        String url = System.getenv("INVENTORY_TEST_JDBC_URL");
        if (url == null || !url.matches(".*databaseName=NongSanInventory_Test_[a-f0-9]{32};.*")) throw new IllegalStateException("Use the isolated test database script.");
        registry.add("spring.datasource.url", () -> url);
        registry.add("app.bootstrap.enabled", () -> false);
    }
    @BeforeEach void fixtures() {
        suffix = UUID.randomUUID().toString().substring(0, 8);
        warehouse = insert("INSERT INTO kho(ma_kho,ten_kho) OUTPUT INSERTED.kho_id VALUES (?,N'Kho yêu cầu')", "RW-" + suffix);
        category = insert("INSERT INTO nhom_hang(ma_nhom_hang,ten_nhom_hang) OUTPUT INSERTED.nhom_hang_id VALUES (?,N'Rau quả')", "RC-" + suffix);
        long unit = insert("INSERT INTO don_vi_tinh(ma_don_vi,ten_don_vi,so_chu_so_thap_phan) OUTPUT INSERTED.don_vi_id VALUES (?,N'Kilôgam',3)", "RU-" + suffix);
        product = insert("INSERT INTO san_pham(ma_san_pham,ten_san_pham,nhom_hang_id,don_vi_id) OUTPUT INSERTED.san_pham_id VALUES (?,N'Xoài thử',?,?)", "RP-" + suffix, category, unit);
        location = insert("INSERT INTO vi_tri_kho(kho_id,ma_vi_tri,ten_khu,ten_ke,ten_tang) OUTPUT INSERTED.vi_tri_id VALUES (?,'A1','A','1','1')", warehouse);
        supplier = insert("INSERT INTO doi_tac(loai_doi_tac,ma_doi_tac,ten_doi_tac) OUTPUT INSERTED.doi_tac_id VALUES ('NCC',?,N'Nhà vườn thử')", "RS-" + suffix);
        customer = insert("INSERT INTO doi_tac(loai_doi_tac,ma_doi_tac,ten_doi_tac) OUTPUT INSERTED.doi_tac_id VALUES ('KH',?,N'Khách sỉ thử')", "RK-" + suffix);
        admin = bearer("a", RoleCode.ROLE_ADMIN);
        staff = bearer("s", RoleCode.ROLE_STAFF);
        manager = bearer("m", RoleCode.ROLE_WAREHOUSE_MANAGER);
    }

    // 1 + 6: đủ tồn → duyệt → soạn → chặn ghi sổ khi chưa kiểm tra → kiểm tra đạt → xuất, tồn giảm đúng → hoàn tất, truy xuất nguồn gốc.
    @Test void fullFlowRequiresPassedExportCheckAndReducesStockOnlyWhenPosted() throws Exception {
        long lot = receive("10", "2026-12-01");
        var request = send("POST", "/issue-requests", staff, requestBody("4", null, null), status().isCreated());
        assertThat(request.path("status").asText()).isEqualTo("CHO_DUYET");
        String id = request.path("id").asText();
        assertThat(request.path("lines").get(0).path("availability").path("freeQuantity").asText()).isEqualTo("10.000");
        send("POST", "/issue-requests/" + id + "/approve", staff, approve(request, "4", null), status().isForbidden());
        var approved = send("POST", "/issue-requests/" + id + "/approve", manager, approve(request, "4", null), status().isOk());
        assertThat(approved.path("status").asText()).isEqualTo("DA_DUYET");
        assertThat(stock()).isEqualByComparingTo("10");
        var created = send("POST", "/issue-requests/" + id + "/issue", staff, Map.of("expectedVersion", approved.path("version").asText(), "allocationMode", "AUTO"), status().isOk());
        assertThat(created.path("request").path("status").asText()).isEqualTo("DANG_SOAN");
        String issue = created.path("issue").path("id").asText();
        assertThat(created.path("issue").path("requestId").asText()).isEqualTo(id);
        assertThat(created.path("issue").path("canEdit").asBoolean()).isFalse();
        var detail = send("GET", "/issue-requests/" + id, staff, null, status().isOk());
        assertThat(detail.path("pickList").path("lots").get(0).path("lotId").asText()).isEqualTo("" + lot);
        assertThat(detail.path("pickList").path("lots").get(0).path("exportCheckPassed").asBoolean()).isFalse();
        // 6: chưa có phiếu kiểm tra đạt → hệ thống chặn ghi sổ.
        send("POST", "/issues/" + issue + "/post", manager, Map.of("expectedVersion", "0"), status().isConflict(), jsonPath("$.code").value("QUALITY_CHECK_REQUIRED"));
        assertThat(stock()).isEqualByComparingTo("10");
        send("POST", "/quality-checks", staff, check(lot, "XUAT", id, null, null, true), status().isForbidden());
        var qc = send("POST", "/quality-checks", manager, check(lot, "XUAT", id, null, null, true), status().isCreated());
        assertThat(qc.path("result").asText()).isEqualTo("DAT");
        assertThat(qc.path("criteria")).hasSize(2);
        var posted = send("POST", "/issues/" + issue + "/post", manager, Map.of("expectedVersion", "0"), status().isOk());
        assertThat(posted.path("status").asText()).isEqualTo("POSTED");
        assertThat(stock()).isEqualByComparingTo("6");
        var exported = send("GET", "/issue-requests/" + id, staff, null, status().isOk());
        assertThat(exported.path("status").asText()).isEqualTo("DA_XUAT");
        assertThat(exported.path("lines").get(0).path("issuedQuantity").asText()).isEqualTo("4.000");
        var trace = exported.path("trace").get(0);
        assertThat(trace.path("receiptCode").asText()).startsWith("PN-");
        assertThat(trace.path("supplierName").asText()).isEqualTo("Nhà vườn thử");
        assertThat(trace.path("checks").get(0).path("code").asText()).isEqualTo(qc.path("code").asText());
        var done = send("POST", "/issue-requests/" + id + "/complete", manager, Map.of("expectedVersion", exported.path("version").asText()), status().isOk());
        assertThat(done.path("status").asText()).isEqualTo("HOAN_TAT");
        var report = send("GET", "/quality-checks/summary?warehouseId=" + warehouse, manager, null, status().isOk());
        assertThat(report.path("issuedByCustomer").get(0).path("issuedQuantity").asText()).isEqualTo("4.000");
    }

    // 2: không đủ tồn → không cho duyệt toàn bộ; xuất một phần phải có ghi chú khách đồng ý.
    @Test void insufficientStockBlocksFullApprovalAndPartialNeedsCustomerAgreement() throws Exception {
        receive("5", "2026-12-01");
        var request = send("POST", "/issue-requests", staff, requestBody("8", null, null), status().isCreated());
        String id = request.path("id").asText();
        send("POST", "/issue-requests/" + id + "/approve", manager, approve(request, "8", null), status().isConflict(), jsonPath("$.code").value("INSUFFICIENT_AVAILABLE"));
        send("POST", "/issue-requests/" + id + "/approve", manager, approve(request, "5", null), status().isBadRequest());
        var partial = send("POST", "/issue-requests/" + id + "/approve", manager, approve(request, "5", "Khách đồng ý nhận 5 kg trước"), status().isOk());
        assertThat(partial.path("lines").get(0).path("approvedQuantity").asText()).isEqualTo("5.000");
        assertThat(partial.path("shortage").asBoolean()).isTrue();
    }

    // 3: hai đơn tranh một lô → đơn duyệt sau không lấy được phần đã giữ cho đơn trước.
    @Test void laterRequestCannotTakeQuantityHeldForEarlierRequest() throws Exception {
        receive("10", "2026-12-01");
        var first = send("POST", "/issue-requests", staff, requestBody("6", null, null), status().isCreated());
        var second = send("POST", "/issue-requests", staff, requestBody("6", null, null), status().isCreated());
        send("POST", "/issue-requests/" + first.path("id").asText() + "/approve", manager, approve(first, "6", null), status().isOk());
        var refreshed = send("GET", "/issue-requests/" + second.path("id").asText(), manager, null, status().isOk());
        assertThat(refreshed.path("lines").get(0).path("availability").path("heldByOthers").asText()).isEqualTo("6.000");
        assertThat(refreshed.path("lines").get(0).path("availability").path("freeQuantity").asText()).isEqualTo("4.000");
        send("POST", "/issue-requests/" + second.path("id").asText() + "/approve", manager, approve(second, "6", null), status().isConflict());
        send("POST", "/issue-requests/" + second.path("id").asText() + "/approve", manager, approve(second, "4", "Khách đồng ý xuất một phần"), status().isOk());
    }

    // 4: kiểm tra lúc xuất không đạt → lô bị hạ cấp, hệ thống chọn lô loại 1 khác; cách ly thì lô không còn được xuất.
    @Test void failedExportCheckDowngradesLotAndSuggestsReplacement() throws Exception {
        long early = receive("5", "2026-11-20"), late = receive("5", "2026-12-20");
        for (long lot : List.of(early, late)) send("POST", "/quality-checks", manager, check(lot, "NHAP", null, "LOAI_1", null, true), status().isCreated());
        var request = send("POST", "/issue-requests", staff, requestBody("5", "LOAI_1", null), status().isCreated());
        String id = request.path("id").asText();
        var approved = send("POST", "/issue-requests/" + id + "/approve", manager, approve(request, "5", null), status().isOk());
        var created = send("POST", "/issue-requests/" + id + "/issue", staff, Map.of("expectedVersion", approved.path("version").asText(), "allocationMode", "AUTO"), status().isOk());
        String issue = created.path("issue").path("id").asText();
        var plan = send("GET", "/issue-requests/" + id, staff, null, status().isOk()).path("pickList").path("lots");
        assertThat(plan.get(0).path("lotId").asText()).isEqualTo("" + early);
        var failed = send("POST", "/quality-checks", manager, check(early, "XUAT", id, null, "HA_CAP", false), status().isCreated());
        assertThat(failed.path("result").asText()).isEqualTo("KHONG_DAT");
        assertThat(jdbc.queryForObject("SELECT hang_chat_luong FROM lo_hang WHERE lo_hang_id=?", String.class, early)).isEqualTo("LOAI_2");
        var replanned = send("GET", "/issue-requests/" + id, staff, null, status().isOk()).path("pickList").path("lots");
        assertThat(replanned.get(0).path("lotId").asText()).isEqualTo("" + late);
        send("POST", "/issues/" + issue + "/post", manager, Map.of("expectedVersion", "0"), status().isConflict(), jsonPath("$.code").value("QUALITY_CHECK_REQUIRED"));
        send("POST", "/quality-checks", manager, check(late, "XUAT", id, null, null, true), status().isCreated());
        send("POST", "/issues/" + issue + "/post", manager, Map.of("expectedVersion", "0"), status().isOk());
        assertThat(lotStock(early)).isEqualByComparingTo("5");
        assertThat(lotStock(late)).isEqualByComparingTo("0");
        // Hạ cấp tiếp lô loại 2 là không hợp lệ; cách ly thì lô bị khóa xuất và có lịch sử chất lượng.
        send("POST", "/quality-checks", manager, check(early, "DINH_KY", null, null, "HA_CAP", false), status().isBadRequest());
        send("POST", "/quality-checks", manager, check(early, "DINH_KY", null, null, "CACH_LY", false), status().isCreated());
        assertThat(jdbc.queryForObject("SELECT trang_thai_chat_luong FROM lo_hang WHERE lo_hang_id=?", String.class, early)).isEqualTo("QUARANTINED");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM nhat_ky_kho WHERE lo_hang_id=? AND loai_ban_ghi='CHAT_LUONG'", Integer.class, early)).isEqualTo(1);
        var summary = send("GET", "/quality-checks/summary?warehouseId=" + warehouse, manager, null, status().isOk());
        assertThat(summary.path("byProduct").get(0).path("exportFailed").asLong()).isEqualTo(1);
    }

    // 5: khách yêu cầu hạn dùng còn tối thiểu → lô sắp hết hạn không được gợi ý/tính vào tồn khả dụng.
    @Test void minimumShelfLifeExcludesNearExpiryLots() throws Exception {
        long soon = receive("8", "2026-11-09"), fresh = receive("3", "2026-12-30");
        var request = send("POST", "/issue-requests", staff, requestBody("5", null, 7), status().isCreated());
        var availability = request.path("lines").get(0).path("availability");
        assertThat(availability.path("matchingQuantity").asText()).isEqualTo("3.000");
        assertThat(availability.path("excludedByRequirements").asText()).isEqualTo("8.000");
        assertThat(availability.path("suggestions")).hasSize(1);
        assertThat(availability.path("suggestions").get(0).path("lotId").asText()).isEqualTo("" + fresh);
        assertThat(soon).isNotEqualTo(fresh);
        send("POST", "/issue-requests/" + request.path("id").asText() + "/approve", manager, approve(request, "5", null), status().isConflict());
    }

    // 7: khách hủy đơn đã duyệt → phần giữ được trả lại tồn khả dụng; hủy phiếu nháp đưa đơn về Đã duyệt.
    @Test void cancellingReleasesHeldQuantityAndDraftCancellationReturnsToApproved() throws Exception {
        receive("10", "2026-12-01");
        var first = send("POST", "/issue-requests", staff, requestBody("10", null, null), status().isCreated());
        var approved = send("POST", "/issue-requests/" + first.path("id").asText() + "/approve", manager, approve(first, "10", null), status().isOk());
        var created = send("POST", "/issue-requests/" + first.path("id").asText() + "/issue", staff, Map.of("expectedVersion", approved.path("version").asText(), "allocationMode", "AUTO"), status().isOk());
        String issue = created.path("issue").path("id").asText();
        send("PATCH", "/issues/" + issue, staff, Map.of("warehouseId", "" + warehouse, "customerId", "" + customer, "allocationMode", "AUTO", "expectedVersion", "0", "lines", List.of(Map.of("productId", "" + product, "quantity", "1"))), status().isConflict(), jsonPath("$.code").value("REQUEST_ISSUE_LOCKED"));
        send("POST", "/issue-requests/" + first.path("id").asText() + "/cancel", staff, Map.of("expectedVersion", created.path("request").path("version").asText(), "reason", "Khách đổi ý"), status().isConflict());
        send("POST", "/issues/" + issue + "/cancel", staff, Map.of("expectedVersion", "0"), status().isOk());
        var back = send("GET", "/issue-requests/" + first.path("id").asText(), staff, null, status().isOk());
        assertThat(back.path("status").asText()).isEqualTo("DA_DUYET");
        var second = send("POST", "/issue-requests", staff, requestBody("10", null, null), status().isCreated());
        assertThat(second.path("lines").get(0).path("availability").path("freeQuantity").asText()).isEqualTo("0.000");
        send("POST", "/issue-requests/" + first.path("id").asText() + "/cancel", staff, Map.of("expectedVersion", back.path("version").asText(), "reason", "Khách đổi ý"), status().isOk());
        var after = send("GET", "/issue-requests/" + second.path("id").asText(), manager, null, status().isOk());
        assertThat(after.path("lines").get(0).path("availability").path("freeQuantity").asText()).isEqualTo("10.000");
        send("POST", "/issue-requests/" + second.path("id").asText() + "/approve", manager, approve(second, "10", null), status().isOk());
        var rejectable = send("POST", "/issue-requests", staff, requestBody("1", null, null), status().isCreated());
        var rejected = send("POST", "/issue-requests/" + rejectable.path("id").asText() + "/reject", admin, Map.of("expectedVersion", "0", "reason", "Hết hàng"), status().isOk());
        assertThat(rejected.path("status").asText()).isEqualTo("TU_CHOI");
        assertThat(rejected.path("rejectReason").asText()).isEqualTo("Hết hàng");
    }

    // Kiểm tra lúc nhập (không bắt buộc) phân hạng; lịch kiểm tra định kỳ theo chu kỳ nhóm hàng; phiếu xuất trực tiếp kiểu cũ không đổi.
    @Test void receivingCheckGradesLotScheduleUsesCategoryIntervalAndDirectIssueUnchanged() throws Exception {
        long lot = receive("6", "2026-12-01");
        var schedule = send("GET", "/quality-checks/schedule?warehouseId=" + warehouse, staff, null, status().isOk());
        assertThat(schedule.get(0).path("state").asText()).isEqualTo("NEVER");
        send("POST", "/quality-checks", manager, check(lot, "NHAP", null, null, null, true), status().isBadRequest());
        send("POST", "/quality-checks", manager, check(lot, "NHAP", null, "LOAI_1", null, true), status().isCreated());
        var lotView = send("GET", "/lots/" + lot, staff, null, status().isOk());
        assertThat(lotView.path("grade").asText()).isEqualTo("LOAI_1");
        assertThat(lotView.path("lastCheckedAt").asText()).isEqualTo("2026-11-06T03:00:00Z");
        send("PATCH", "/quality-checks/intervals/" + category, staff, Map.of("days", 1), status().isForbidden());
        send("PATCH", "/quality-checks/intervals/" + category, manager, Map.of("days", 1), status().isOk());
        var due = send("GET", "/quality-checks/schedule?warehouseId=" + warehouse, staff, null, status().isOk());
        assertThat(due.get(0).path("intervalDays").asInt()).isEqualTo(1);
        assertThat(due.get(0).path("dueDate").asText()).isEqualTo("2026-11-07");
        var direct = send("POST", "/issues", staff, Map.of("warehouseId", "" + warehouse, "customerId", "" + customer, "allocationMode", "AUTO", "lines", List.of(Map.of("productId", "" + product, "quantity", "2"))), status().isCreated());
        assertThat(direct.path("requestId").isNull()).isTrue();
        send("POST", "/issues/" + direct.path("id").asText() + "/post", manager, Map.of("expectedVersion", "0"), status().isOk());
        assertThat(stock()).isEqualByComparingTo("4");
    }

    // Xác nhận thanh toán (cách gọn): chỉ quản lý/admin, đơn từ Đã duyệt trở đi, một lần; đơn đã thanh toán không hủy được.
    @Test void paymentConfirmationIsManagerOnlyOncePerApprovedRequestAndBlocksCancellation() throws Exception {
        receive("10", "2026-12-01");
        var request = send("POST", "/issue-requests", staff, requestBody("4", null, null), status().isCreated());
        String id = request.path("id").asText();
        assertThat(request.path("paymentStatus").asText()).isEqualTo("CHUA_TT");
        assertThat(request.path("canConfirmPayment").asBoolean()).isFalse();
        send("POST", "/issue-requests/" + id + "/payment", manager, payment("0", "200000", "TIEN_MAT"), status().isConflict(), jsonPath("$.code").value("PAYMENT_STATE"));
        var approved = send("POST", "/issue-requests/" + id + "/approve", manager, approve(request, "4", null), status().isOk());
        String version = approved.path("version").asText();
        assertThat(approved.path("canConfirmPayment").asBoolean()).isTrue();
        send("POST", "/issue-requests/" + id + "/payment", staff, payment(version, "200000", "TIEN_MAT"), status().isForbidden());
        send("POST", "/issue-requests/" + id + "/payment", manager, payment(version, "0", "TIEN_MAT"), status().isBadRequest());
        send("POST", "/issue-requests/" + id + "/payment", manager, payment(version, "200000", "VI_DIEN_TU"), status().isBadRequest());
        var paid = send("POST", "/issue-requests/" + id + "/payment", manager, payment(version, "200000.50", "CHUYEN_KHOAN"), status().isOk());
        assertThat(paid.path("paymentStatus").asText()).isEqualTo("DA_TT");
        assertThat(paid.path("paymentAmount").asText()).isEqualTo("200000.50");
        assertThat(paid.path("paymentMethod").asText()).isEqualTo("CHUYEN_KHOAN");
        assertThat(paid.path("paymentNote").asText()).isEqualTo("UNC 123");
        assertThat(paid.path("paidAt").asText()).isEqualTo("2026-11-06T03:00:00Z");
        assertThat(paid.path("canConfirmPayment").asBoolean()).isFalse();
        assertThat(paid.path("canCancel").asBoolean()).isFalse();
        send("POST", "/issue-requests/" + id + "/payment", manager, payment(paid.path("version").asText(), "1", "TIEN_MAT"), status().isConflict(), jsonPath("$.code").value("PAYMENT_STATE"));
        send("POST", "/issue-requests/" + id + "/cancel", staff, Map.of("expectedVersion", paid.path("version").asText(), "reason", "Khách đổi ý"), status().isConflict(), jsonPath("$.code").value("PAYMENT_STATE"));
        // Thanh toán không ảnh hưởng tồn kho và không chặn luồng xuất.
        assertThat(stock()).isEqualByComparingTo("10");
        var list = send("GET", "/issue-requests?warehouseId=" + warehouse, staff, null, status().isOk());
        assertThat(list.path("content").get(0).path("paymentStatus").asText()).isEqualTo("DA_TT");
    }
    // A1: phiếu xuất trực tiếp không lấy được phần đang giữ cho đơn khách đã duyệt; đơn được giữ vẫn xuất được.
    @Test void directIssueCannotConsumeQuantityHeldForApprovedRequests() throws Exception {
        receive("10", "2026-12-01");
        var request = send("POST", "/issue-requests", staff, requestBody("7", null, null), status().isCreated());
        String id = request.path("id").asText();
        var approved = send("POST", "/issue-requests/" + id + "/approve", manager, approve(request, "7", null), status().isOk());
        var preview = send("POST", "/issues/fefo-preview", staff, Map.of("warehouseId", "" + warehouse, "customerId", "" + customer, "allocationMode", "AUTO", "lines", List.of(Map.of("productId", "" + product, "quantity", "5"))), status().isOk());
        assertThat(preview.path("lines").get(0).path("availableQuantity").asText()).isEqualTo("3.000");
        assertThat(preview.path("lines").get(0).path("heldQuantity").asText()).isEqualTo("7.000");
        assertThat(preview.path("lines").get(0).path("sufficient").asBoolean()).isFalse();
        var tooMuch = send("POST", "/issues", staff, Map.of("warehouseId", "" + warehouse, "customerId", "" + customer, "allocationMode", "AUTO", "lines", List.of(Map.of("productId", "" + product, "quantity", "5"))), status().isCreated());
        send("POST", "/issues/" + tooMuch.path("id").asText() + "/post", manager, Map.of("expectedVersion", "0"), status().isConflict(), jsonPath("$.code").value("HELD_FOR_REQUESTS"));
        var fits = send("POST", "/issues", staff, Map.of("warehouseId", "" + warehouse, "customerId", "" + customer, "allocationMode", "AUTO", "lines", List.of(Map.of("productId", "" + product, "quantity", "3"))), status().isCreated());
        send("POST", "/issues/" + fits.path("id").asText() + "/post", manager, Map.of("expectedVersion", "0"), status().isOk());
        assertThat(stock()).isEqualByComparingTo("7");
        // Đơn đang giữ 7 vẫn xuất đủ (không bị chặn bởi phần giữ của chính nó).
        var created = send("POST", "/issue-requests/" + id + "/issue", staff, Map.of("expectedVersion", approved.path("version").asText(), "allocationMode", "AUTO"), status().isOk());
        long lot = jdbc.queryForObject("SELECT TOP 1 lo_hang_id FROM lo_hang WHERE san_pham_id=?", Long.class, product);
        send("POST", "/quality-checks", manager, check(lot, "XUAT", id, null, null, true), status().isCreated());
        send("POST", "/issues/" + created.path("issue").path("id").asText() + "/post", manager, Map.of("expectedVersion", "0"), status().isOk());
        assertThat(stock()).isEqualByComparingTo("0");
    }

    // A2, A4, A6: chặn số nhập vô lý; lô hết hạn tách khỏi lịch kiểm tra; báo lượng bị loại vì chưa phân hạng.
    @Test void receiptLimitsExpiredScheduleStateAndUngradedAvailability() throws Exception {
        var huge = Map.of("warehouseId", "" + warehouse, "supplierId", "" + supplier, "lines", List.of(Map.of("productId", "" + product, "locationId", "" + location,
            "manufacturedDate", "2026-11-01", "expiryDate", "2026-12-01", "quantity", "10000000000", "unitCost", "15000000.00")));
        send("POST", "/receipts", staff, huge, status().isBadRequest());
        long lot = receive("6", "2026-12-01");
        var request = send("POST", "/issue-requests", staff, requestBody("2", "LOAI_1", null), status().isCreated());
        var availability = request.path("lines").get(0).path("availability");
        assertThat(availability.path("freeQuantity").asText()).isEqualTo("0.000");
        assertThat(availability.path("ungradedQuantity").asText()).isEqualTo("6.000");
        send("POST", "/issue-requests", staff, requestBody("1000001", null, null), status().isBadRequest());
        jdbc.update("UPDATE lo_hang SET han_su_dung='2026-11-05' WHERE lo_hang_id=?", lot);
        var schedule = send("GET", "/quality-checks/schedule?warehouseId=" + warehouse, staff, null, status().isOk());
        assertThat(schedule.get(0).path("state").asText()).isEqualTo("EXPIRED");
    }

    Map<String, Object> payment(String version, String amount, String method) {
        return Map.of("expectedVersion", version, "amount", amount, "method", method, "note", "UNC 123");
    }

    long receive(String quantity, String expiry) throws Exception {
        var body = Map.of("warehouseId", "" + warehouse, "supplierId", "" + supplier, "lines", List.of(Map.of("productId", "" + product, "locationId", "" + location,
            "manufacturedDate", "2026-11-01", "expiryDate", expiry, "quantity", quantity, "unitCost", "20000.00")));
        var receipt = send("POST", "/receipts", staff, body, status().isCreated());
        send("POST", "/receipts/" + receipt.path("id").asText() + "/post", manager, Map.of("expectedVersion", "0"), status().isOk());
        return receipt.path("lines").get(0).path("lotId").asLong();
    }
    Map<String, Object> requestBody(String quantity, String grade, Integer minDays) {
        var line = new HashMap<String, Object>(Map.of("productId", "" + product, "quantity", quantity, "ripeness", "Chín vừa", "packaging", "Thùng 10 kg"));
        if (grade != null) line.put("grade", grade);
        if (minDays != null) line.put("minShelfLifeDays", minDays);
        return Map.of("warehouseId", "" + warehouse, "customerId", "" + customer, "desiredDate", "2026-11-10", "deliveryAddress", "Chợ đầu mối", "lines", List.of(line));
    }
    Map<String, Object> approve(JsonNode request, String quantity, String note) {
        var body = new HashMap<String, Object>(Map.of("expectedVersion", request.path("version").asText(), "lines", List.of(Map.of("lineId", request.path("lines").get(0).path("id").asText(), "approvedQuantity", quantity))));
        if (note != null) body.put("note", note);
        return body;
    }
    Map<String, Object> check(long lot, String type, String request, String grade, String action, boolean passed) {
        var body = new HashMap<String, Object>(Map.of("lotId", "" + lot, "checkType", type, "sampleRate", "10",
            "expectedLotVersion", "" + jdbc.queryForObject("SELECT phien_ban FROM lo_hang WHERE lo_hang_id=?", Long.class, lot),
            "criteria", List.of(Map.of("code", "MAU_SAC", "value", "Vàng đều", "passed", true), Map.of("code", "DAP_NAT", "value", passed ? "Không" : "12% dập", "passed", passed))));
        if (request != null) body.put("requestId", request);
        if (grade != null) body.put("grade", grade);
        if (action != null) body.put("failureAction", action);
        return body;
    }
    JsonNode send(String method, String path, String token, Object body, ResultMatcher... expected) throws Exception {
        var builder = request(org.springframework.http.HttpMethod.valueOf(method), "/api/v1" + path).header("Authorization", token);
        if (method.equals("POST") && List.of("/receipts", "/issues").contains(path)) builder = builder.header("Idempotency-Key", UUID.randomUUID().toString());
        if (body != null) builder = builder.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body));
        var result = mvc.perform(builder);
        for (var matcher : expected) result.andExpect(matcher);
        var content = result.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return content.isBlank() ? json.nullNode() : json.readTree(content);
    }
    long insert(String sql, Object... args) { return jdbc.queryForObject(sql, Long.class, args); }
    BigDecimal stock() { return jdbc.queryForObject("SELECT COALESCE(SUM(b.so_luong_ton),0) FROM ton_kho b JOIN vi_tri_kho s ON s.vi_tri_id=b.vi_tri_id WHERE s.kho_id=?", BigDecimal.class, warehouse); }
    BigDecimal lotStock(long lot) { return jdbc.queryForObject("SELECT COALESCE(SUM(so_luong_ton),0) FROM ton_kho WHERE lo_hang_id=?", BigDecimal.class, lot); }
    String bearer(String role, RoleCode code) {
        var user = users.saveAndFlush(new AppUser("req." + role + suffix, "Người thử", "unused-test-hash", Set.of(code), Set.of(warehouse)));
        return "Bearer " + tokens.issueFor(user).value();
    }
}
