package vn.edu.hcmunre.inventory.inventory;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import com.fasterxml.jackson.databind.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.*;
import org.springframework.boot.test.context.*;
import org.springframework.context.annotation.*;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.*;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.test.context.transaction.TestTransaction;
import vn.edu.hcmunre.inventory.auth.*;

@SpringBootTest
@AutoConfigureMockMvc(print=MockMvcPrint.NONE)
@Transactional
class InventorySqlServerIT {
    @TestConfiguration static class Time { @Bean @Primary Clock businessClock() { return Clock.fixed(Instant.parse("2026-11-06T03:00:00Z"), ZoneOffset.UTC); } }
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    @Autowired UserRepository users;
    @Autowired JwtTokenService tokens;
    long warehouse, otherWarehouse, product, location, secondLocation, supplier, customer;
    String admin, staff, manager;
    String suffix;
    @DynamicPropertySource static void database(DynamicPropertyRegistry registry) {
        String url = System.getenv("INVENTORY_TEST_JDBC_URL");
        if (url == null || !url.matches(".*databaseName=NongSanInventory_Test_[a-f0-9]{32};.*")) throw new IllegalStateException("Use the isolated test database script.");
        registry.add("spring.datasource.url", () -> url);
        registry.add("app.bootstrap.enabled", () -> false);
    }
    @BeforeEach void fixtures() {
        suffix = UUID.randomUUID().toString().substring(0, 8);
        warehouse = insert("INSERT INTO kho(ma_kho,ten_kho) OUTPUT INSERTED.kho_id VALUES (?,N'Kho nghiệp vụ')", "IW-" + suffix);
        otherWarehouse = insert("INSERT INTO kho(ma_kho,ten_kho) OUTPUT INSERTED.kho_id VALUES (?,N'Kho khác')", "IO-" + suffix);
        long category = insert("INSERT INTO nhom_hang(ma_nhom_hang,ten_nhom_hang) OUTPUT INSERTED.nhom_hang_id VALUES (?,N'Nhóm thử')", "IC-" + suffix);
        long unit = insert("INSERT INTO don_vi_tinh(ma_don_vi,ten_don_vi,so_chu_so_thap_phan) OUTPUT INSERTED.don_vi_id VALUES (?,N'Kilôgam',3)", "IU-" + suffix);
        product = insert("INSERT INTO san_pham(ma_san_pham,ten_san_pham,nhom_hang_id,don_vi_id) OUTPUT INSERTED.san_pham_id VALUES (?,N'Gạo thử',?,?)", "IP-" + suffix, category, unit);
        location = insert("INSERT INTO vi_tri_kho(kho_id,ma_vi_tri,ten_khu,ten_ke,ten_tang) OUTPUT INSERTED.vi_tri_id VALUES (?,'A1','A','1','1')", warehouse);
        secondLocation = insert("INSERT INTO vi_tri_kho(kho_id,ma_vi_tri,ten_khu,ten_ke,ten_tang) OUTPUT INSERTED.vi_tri_id VALUES (?,'A2','A','2','1')", warehouse);
        supplier = insert("INSERT INTO doi_tac(loai_doi_tac,ma_doi_tac,ten_doi_tac) OUTPUT INSERTED.doi_tac_id VALUES ('NCC',?,N'Nhà cung cấp thử')", "IS-" + suffix);
        customer = insert("INSERT INTO doi_tac(loai_doi_tac,ma_doi_tac,ten_doi_tac) OUTPUT INSERTED.doi_tac_id VALUES ('KH',?,N'Khách thử')", "IK-" + suffix);
        admin = bearer("a", RoleCode.ROLE_ADMIN);
        staff = bearer("s", RoleCode.ROLE_STAFF);
        manager = bearer("m", RoleCode.ROLE_WAREHOUSE_MANAGER);
    }
    @Test void sameCreateKeyReturnsOneReceiptInsteadOfDuplicatingLots() throws Exception {
        String key=UUID.randomUUID().toString();
        String body=json.writeValueAsString(receipt("2","2026-12-01"));
        var first=mvc.perform(post("/api/v1/receipts").header("Authorization",staff).header("Idempotency-Key",key).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        var second=mvc.perform(post("/api/v1/receipts").header("Authorization",staff).header("Idempotency-Key",key).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        assertThat(json.readTree(second).path("id")).isEqualTo(json.readTree(first).path("id"));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM phieu_kho WHERE loai_phieu='NHAP' AND kho_id=?",Integer.class,warehouse)).isEqualTo(1);
        assertThat(stock()).isEqualByComparingTo("0");
    }
    @Test void creationKeysValidatePayloadAndAreNotConsumedByFailedValidation() throws Exception {
        String body=json.writeValueAsString(receipt("2","2026-12-01"));
        mvc.perform(post("/api/v1/receipts").header("Authorization",staff).contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isBadRequest());
        for(String key:List.of("short","x".repeat(129),"invalid key with spaces"))
            mvc.perform(post("/api/v1/receipts").header("Authorization",staff).header("Idempotency-Key",key).contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isBadRequest());
        String key=UUID.randomUUID().toString();
        createWithKey("receipts",receipt("2","2026-12-01"),staff,key,false);
        mvc.perform(post("/api/v1/receipts").header("Authorization",staff).header("Idempotency-Key",key).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(receipt("3","2026-12-01"))))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("IDEMPOTENCY_CONFLICT"));
        String retry=UUID.randomUUID().toString();
        mvc.perform(post("/api/v1/receipts").header("Authorization",staff).header("Idempotency-Key",retry).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(receipt("2","2026-11-01")))).andExpect(status().isBadRequest());
        createWithKey("receipts",receipt("2","2026-12-01"),staff,retry,false);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM phieu_kho WHERE loai_phieu='NHAP' AND kho_id=?",Integer.class,warehouse)).isEqualTo(2);
    }
    @Test void creationKeysAreScopedByUserAndOperationAndReplayDoesNotRepostStock() throws Exception {
        String key=UUID.randomUUID().toString();
        var first=createWithKey("receipts",receipt("2","2026-12-01"),staff,key,false);
        var other=createWithKey("receipts",receipt("2","2026-12-01"),manager,key,false);
        assertThat(first.path("id")).isNotEqualTo(other.path("id"));
        action("receipts",first.path("id").asText(),"post","0",manager);
        var replay=createWithKey("receipts",receipt("2","2026-12-01"),staff,key,true);
        assertThat(replay.path("id")).isEqualTo(first.path("id"));
        assertThat(replay.path("status").asText()).isEqualTo("POSTED");
        createWithKey("issues",issue("1"),staff,key,false);
        createWithKey("stock-counts",Map.of("warehouseId",""+warehouse),staff,key,false);
        assertThat(stock()).isEqualByComparingTo("2");
    }
    @Test void countReplayKeepsFrozenRowsAndRechecksCurrentWarehouseAndPricePermissions() throws Exception {
        var receipt=create("receipts",receipt("10","2026-12-01"),staff);
        action("receipts",receipt.path("id").asText(),"post","0",manager);
        String key=UUID.randomUUID().toString();
        var body=Map.of("warehouseId",""+warehouse);
        var snapshot=createWithKey("stock-counts",body,manager,key,false);
        assertThat(snapshot.path("lines").get(0).has("unitCost")).isTrue();
        var later=create("receipts",receipt("3","2026-12-02"),staff);
        action("receipts",later.path("id").asText(),"post","0",manager);
        long user=jdbc.queryForObject("SELECT nguoi_dung_id FROM nguoi_dung WHERE ten_dang_nhap=?",Long.class,"inv.m"+suffix);
        jdbc.update("DELETE FROM nguoi_dung_vai_tro WHERE nguoi_dung_id=?",user);
        jdbc.update("INSERT INTO nguoi_dung_vai_tro(nguoi_dung_id,ma_vai_tro) VALUES (?,'ROLE_STAFF')",user);
        var replay=createWithKey("stock-counts",body,manager,key,true);
        assertThat(replay.path("id")).isEqualTo(snapshot.path("id"));
        assertThat(replay.path("lines")).hasSize(1);
        assertThat(replay.path("lines").get(0).has("unitCost")).isFalse();
        assertThat(replay.path("canPost").asBoolean()).isFalse();
        jdbc.update("DELETE FROM nguoi_dung_kho WHERE nguoi_dung_id=?",user);
        mvc.perform(post("/api/v1/stock-counts").header("Authorization",manager).header("Idempotency-Key",key).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body))).andExpect(status().isForbidden());
    }
    @Test void withdrawnDraftsKeepTwoCoreStatesHistoryAndCannotBeEditedOrPosted() throws Exception {
        var seed=create("receipts",receipt("10","2026-12-01"),staff);
        action("receipts",seed.path("id").asText(),"post","0",manager);
        for(String resource:List.of("receipts","issues","stock-counts")) {
            Object body=resource.equals("receipts")?receipt("1","2026-12-02"):resource.equals("issues")?issue("1"):Map.of("warehouseId",""+warehouse);
            var document=create(resource,body,staff);String id=document.path("id").asText();
            var cancelled=action(resource,id,"cancel","0",staff);
            assertThat(cancelled.path("status").asText()).isEqualTo("DRAFT");
            assertThat(cancelled.path("isCancelled").asBoolean()).isTrue();
            assertThat(cancelled.path("canEdit").asBoolean()).isFalse();
            assertThat(cancelled.path("canPost").asBoolean()).isFalse();
            assertThat(cancelled.path("cancelledAt").isTextual()).isTrue();
            assertThat(cancelled.path("lines")).hasSize(document.path("lines").size());
            mvc.perform(post("/api/v1/"+resource+"/"+id+"/post").header("Authorization",manager).contentType(MediaType.APPLICATION_JSON).content("{\"expectedVersion\":\"1\"}"))
                    .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("DOCUMENT_FINALIZED"));
            var edit=new HashMap<String,Object>();
            if(resource.equals("stock-counts")) edit.put("lines",List.of(Map.of("id",document.path("lines").get(0).path("id").asText(),"countedQuantity","10")));
            else edit.putAll(resource.equals("receipts")?receipt("1","2026-12-02"):issue("1"));
            edit.put("expectedVersion","1");
            mvc.perform(patch("/api/v1/"+resource+"/"+id).header("Authorization",staff).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(edit))).andExpect(status().isConflict());
            mvc.perform(get("/api/v1/"+resource).header("Authorization",manager).param("warehouseId",""+warehouse).param("cancelled","true"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1)).andExpect(jsonPath("$.content[0].isCancelled").value(true));
        }
        assertThat(stock()).isEqualByComparingTo("10");
        mvc.perform(get("/api/v1/receipts").header("Authorization",manager).param("warehouseId",""+warehouse).param("status","CANCELLED")).andExpect(status().isBadRequest());
    }
    @Test @Transactional(propagation=Propagation.NOT_SUPPORTED)
    void concurrentCreateRetriesCommitOneDocumentPerOperation() throws Exception {
        var seed=create("receipts",receipt("10","2026-12-01"),staff);
        action("receipts",seed.path("id").asText(),"post","0",manager);
        for(String resource:List.of("receipts","issues","stock-counts")) {
            Object input=resource.equals("receipts")?receipt("1","2026-12-02"):resource.equals("issues")?issue("1"):Map.of("warehouseId",""+warehouse);
            String body=json.writeValueAsString(input),key=UUID.randomUUID().toString();
            var pool=Executors.newFixedThreadPool(8);var ready=new CountDownLatch(8);var start=new CountDownLatch(1);
            try {
                var futures=new ArrayList<Future<String>>();
                for(int i=0;i<8;i++) futures.add(pool.submit(()->{
                    ready.countDown();if(!start.await(10,TimeUnit.SECONDS))throw new IllegalStateException("barrier timeout");
                    var response=mvc.perform(post("/api/v1/"+resource).header("Authorization",staff).header("Idempotency-Key",key).contentType(MediaType.APPLICATION_JSON).content(body)).andReturn().getResponse();
                    assertThat(response.getStatus()).isEqualTo(201);
                    return json.readTree(response.getContentAsString()).path("id").asText();
                }));
                assertThat(ready.await(10,TimeUnit.SECONDS)).isTrue();start.countDown();
                var ids=new HashSet<String>();for(var future:futures)ids.add(future.get(15,TimeUnit.SECONDS));
                assertThat(ids).hasSize(1);
            } finally { start.countDown();pool.shutdownNow(); }
        }
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM phieu_kho WHERE loai_phieu='NHAP' AND kho_id=?",Integer.class,warehouse)).isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM phieu_kho WHERE loai_phieu='XUAT' AND kho_id=?",Integer.class,warehouse)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM phieu_kho WHERE loai_phieu='KIEM_KE' AND kho_id=?",Integer.class,warehouse)).isEqualTo(1);
        assertThat(stock()).isEqualByComparingTo("10");
    }
    @Test @Transactional(propagation=Propagation.NOT_SUPPORTED)
    void failureSavingCreationKeyRollsBackDocumentAndLotsBeforeRetry() throws Exception {
        String key=UUID.randomUUID().toString(),trigger="creation_fail_"+suffix;
        jdbc.execute("CREATE TRIGGER "+trigger+" ON dbo.phieu_kho AFTER UPDATE AS BEGIN IF UPDATE(ma_bam_khoa) AND EXISTS(SELECT 1 FROM inserted WHERE ma_bam_khoa IS NOT NULL) THROW 51005,'Injected key persistence failure',1; END");
        try {
            mvc.perform(post("/api/v1/receipts").header("Authorization",staff).header("Idempotency-Key",key).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(receipt("2","2026-12-01"))))
                    .andExpect(status().is5xxServerError());
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM phieu_kho WHERE loai_phieu='NHAP' AND kho_id=?",Integer.class,warehouse)).isZero();
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM lo_hang WHERE san_pham_id=?",Integer.class,product)).isZero();
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM phieu_kho k JOIN nguoi_dung u ON u.nguoi_dung_id=k.nguoi_tao WHERE k.ma_bam_khoa IS NOT NULL AND u.ten_dang_nhap=?",Integer.class,"inv.s"+suffix)).isZero();
        } finally { jdbc.execute("DROP TRIGGER "+trigger); }
        createWithKey("receipts",receipt("2","2026-12-01"),staff,key,false);
    }
    @Test @Transactional(propagation=Propagation.NOT_SUPPORTED)
    void createLockTimeoutReturns503AndSameKeyCanRetryAfterRelease() throws Exception {
        String key=UUID.randomUUID().toString();
        long user=jdbc.queryForObject("SELECT nguoi_dung_id FROM nguoi_dung WHERE ten_dang_nhap=?",Long.class,"inv.s"+suffix);
        String hash=HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(key.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        try(var connection=jdbc.getDataSource().getConnection()) {
            connection.setAutoCommit(false);
            try(var start=connection.createStatement();var row=start.executeQuery("SELECT COUNT(*) FROM dbo.kho")) { assertThat(row.next()).isTrue(); }
            try(var statement=connection.prepareStatement("DECLARE @r int;EXEC @r=sys.sp_getapplock @Resource=?,@LockMode='Exclusive',@LockOwner='Transaction',@LockTimeout=1000;SELECT @r;")) {
                statement.setString(1,"inventory:create:"+user+":RECEIPT:"+hash);
                try(var result=statement.executeQuery()) { assertThat(result.next()).isTrue();assertThat(result.getInt(1)).isGreaterThanOrEqualTo(0); }
            }
            mvc.perform(post("/api/v1/receipts").header("Authorization",staff).header("Idempotency-Key",key).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(receipt("2","2026-12-01"))))
                    .andExpect(status().isServiceUnavailable()).andExpect(jsonPath("$.code").value("INVENTORY_BUSY"));
            connection.rollback();
        }
        createWithKey("receipts",receipt("2","2026-12-01"),staff,key,false);
    }
    @Test void creationHeadersAreAcceptedByCorsForConfiguredOrigins() throws Exception {
        mvc.perform(options("/api/v1/receipts").header("Origin","http://127.0.0.1:5173").header("Access-Control-Request-Method","POST")
                .header("Access-Control-Request-Headers","Content-Type,Authorization,Idempotency-Key"))
                .andExpect(status().isOk()).andExpect(header().string("Access-Control-Allow-Headers",org.hamcrest.Matchers.containsString("Idempotency-Key")));
    }
    @Test void removedFinanceAndApprovalRoutesAreUnavailable() throws Exception {
        for (String path : List.of("/api/v1/approvals", "/api/v1/finance/revenue", "/api/v1/finance/payables"))
            mvc.perform(get(path).header("Authorization",admin).param("warehouseId",""+warehouse)).andExpect(status().isNotFound());
    }
    @Test void warehouseManagerPostsLargeReceiptWithoutAnApprovalWorkflow() throws Exception {
        var saved=create("receipts",receipt("1000","2026-12-01"),staff);
        action("receipts",saved.path("id").asText(),"post","0",manager);
        assertThat(stock()).isEqualByComparingTo("1000");
    }
    @Test void unifiedDocumentIdsCannotBeReadOrPostedAsAnotherKind() throws Exception {
        var receipt=create("receipts",receipt("1","2026-12-01"),staff);
        String id=receipt.path("id").asText();
        for(String resource:List.of("issues","stock-counts")) {
            mvc.perform(get("/api/v1/"+resource+"/"+id).header("Authorization",manager)).andExpect(status().isNotFound());
            mvc.perform(post("/api/v1/"+resource+"/"+id+"/post").header("Authorization",manager).contentType(MediaType.APPLICATION_JSON).content("{\"expectedVersion\":\"0\"}")).andExpect(status().isNotFound());
        }
        assertThat(stock()).isEqualByComparingTo("0");
    }
    @Test void pendingAllocationsAndQualityEventsDoNotEnterPostedPeriodTotals() throws Exception {
        var received=create("receipts",receipt("10","2026-12-01"),staff);
        received=action("receipts",received.path("id").asText(),"post","0",manager);
        String lot=received.path("lines").get(0).path("lotId").asText();
        var manual=Map.of("warehouseId",""+warehouse,"customerId",""+customer,"allocationMode","MANUAL","manualReason","Đối chiếu phân bổ nháp",
            "lines",List.of(Map.of("productId",""+product,"quantity","3","allocations",List.of(Map.of("lotId",lot,"locationId",""+location,"quantity","3","balanceVersion","0")))));
        create("issues",manual,manager);
        mvc.perform(patch("/api/v1/lots/"+lot+"/quality").header("Authorization",manager).contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(Map.of("expectedVersion","0","qualityStatus","QUARANTINED","reason","Chờ kiểm tra chất lượng")))).andExpect(status().isOk());
        mvc.perform(get("/api/v1/reports/period").header("Authorization",manager).param("warehouseId",""+warehouse).param("fromDate","2026-11-01").param("toDate","2026-11-30"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.content[0].receivedQuantity").value("10.000"))
            .andExpect(jsonPath("$.content[0].issuedQuantity").value("0.000")).andExpect(jsonPath("$.content[0].closingQuantity").value("10.000"));
        assertThat(stock()).isEqualByComparingTo("10");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM nhat_ky_kho WHERE kho_id=? AND da_ghi_so=1 AND loai_ban_ghi<>'CHAT_LUONG'",Integer.class,warehouse)).isEqualTo(1);
    }
    @Test @Transactional(propagation=Propagation.NOT_SUPPORTED)
    void databaseRejectsMissingValuesMixedLineTypesAndWrongPartnerKind() throws Exception {
        var received=create("receipts",receipt("1","2026-12-01"),staff);
        long id=Long.parseLong(received.path("id").asText()),line=Long.parseLong(received.path("lines").get(0).path("id").asText());
        var tx=new org.springframework.transaction.support.TransactionTemplate(new org.springframework.jdbc.datasource.DataSourceTransactionManager(jdbc.getDataSource()));
        org.assertj.core.api.Assertions.assertThatThrownBy(()->tx.executeWithoutResult(status->jdbc.update("UPDATE chi_tiet_phieu_kho SET so_luong=NULL WHERE chi_tiet_id=?",line)))
            .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
        org.assertj.core.api.Assertions.assertThatThrownBy(()->tx.executeWithoutResult(status->jdbc.update("UPDATE chi_tiet_phieu_kho SET loai_phieu='XUAT',san_pham_id=?,lo_hang_id=NULL,vi_tri_id=NULL,don_gia_nhap=NULL WHERE chi_tiet_id=?",product,line)))
            .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
        org.assertj.core.api.Assertions.assertThatThrownBy(()->tx.executeWithoutResult(status->jdbc.update("UPDATE phieu_kho SET doi_tac_id=? WHERE phieu_id=?",customer,id)))
            .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
        assertThat(jdbc.queryForObject("SELECT so_luong FROM chi_tiet_phieu_kho WHERE chi_tiet_id=?",java.math.BigDecimal.class,line)).isEqualByComparingTo("1");
    }
    @Test void receiptDraftDoesNotChangeStockAndPostingIsAtomicAndIdempotent() throws Exception {
        var draft = create("receipts", receipt("10.125", "2026-12-01"), staff);
        assertThat(stock()).isEqualByComparingTo("0");
        String id = draft.path("id").asText();
        mvc.perform(post("/api/v1/receipts/" + id + "/post").header("Authorization", staff).contentType(MediaType.APPLICATION_JSON).content("{\"expectedVersion\":\"0\"}"))
                .andExpect(status().isForbidden());
        var posted = action("receipts", id, "post", draft.path("version").asText(), manager);
        assertThat(posted.path("status").asText()).isEqualTo("POSTED");
        assertThat(posted.path("postedAt").asText()).isEqualTo("2026-11-06T03:00:00Z");
        assertThat(jdbc.queryForObject("SELECT thoi_diem_ghi_so FROM phieu_kho WHERE loai_phieu='NHAP' AND phieu_id=?",java.time.LocalDateTime.class,Long.parseLong(id))).isEqualTo(LocalDateTime.parse("2026-11-06T03:00:00"));
        assertThat(stock()).isEqualByComparingTo("10.125");
        action("receipts", id, "post", "0", manager);
        assertThat(stock()).isEqualByComparingTo("10.125");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM nhat_ky_kho m JOIN vi_tri_kho s ON s.vi_tri_id=m.vi_tri_id WHERE m.da_ghi_so=1 AND m.loai_ban_ghi<>'CHAT_LUONG' AND s.kho_id=?", Integer.class, warehouse)).isEqualTo(1);
        mvc.perform(get("/api/v1/inventory/balances").param("warehouseId", "" + warehouse).header("Authorization", staff))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content[0].quantityOnHand").value("10.125"))
                .andExpect(jsonPath("$.content[0].unitCost").doesNotExist());
        mvc.perform(get("/api/v1/receipts/" + id).header("Authorization", staff)).andExpect(status().isOk())
                .andExpect(jsonPath("$.lines[0].unitCost").value("18000.00"));
        mvc.perform(get("/api/v1/inventory/balances").param("warehouseId", "" + otherWarehouse).header("Authorization", staff)).andExpect(status().isForbidden());
    }
    @Test void rejectsInvalidReceiptDatesPrecisionAndLocationWithoutLeavingDrafts() throws Exception {
        for (var body : List.of(receipt("0", "2026-12-01"), receipt("1.1234", "2026-12-01"), receipt("1", "2026-11-05"))) {
            mvc.perform(post("/api/v1/receipts").header("Idempotency-Key",UUID.randomUUID().toString()).header("Authorization", staff).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)))
                    .andExpect(status().isBadRequest());
        }
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM phieu_kho WHERE loai_phieu='NHAP' AND kho_id=?", Integer.class, warehouse)).isZero();
        assertThat(stock()).isEqualByComparingTo("0");
    }
    @Test void issueUsesFefoWithoutReservingDraftAndNeverOversells() throws Exception {
        var late=create("receipts",receipt("5","2026-12-20"),staff);
        action("receipts",late.path("id").asText(),"post","0",manager);
        var early=create("receipts",receipt("3","2026-12-01"),staff);
        action("receipts",early.path("id").asText(),"post","0",manager);
        var issue=create("issues",issue("6"),staff);
        assertThat(stock()).isEqualByComparingTo("8");
        var posted=action("issues",issue.path("id").asText(),"post","0",manager);
        assertThat(posted.path("lines").get(0).path("allocations").get(0).path("expiryDate").asText()).isEqualTo("2026-12-01");
        assertThat(posted.path("lines").get(0).path("allocations").get(0).path("quantity").asText()).isEqualTo("3.000");
        assertThat(stock()).isEqualByComparingTo("2");
        action("issues",issue.path("id").asText(),"post","0",manager);
        assertThat(stock()).isEqualByComparingTo("2");
        var shortIssue=create("issues",issue("3"),staff);
        mvc.perform(post("/api/v1/issues/"+shortIssue.path("id").asText()+"/post").header("Authorization",manager).contentType(MediaType.APPLICATION_JSON).content("{\"expectedVersion\":\"0\"}")).andExpect(status().isConflict());
        assertThat(stock()).isEqualByComparingTo("2");
        mvc.perform(get("/api/v1/issues/"+issue.path("id").asText()).header("Authorization",staff)).andExpect(status().isOk()).andExpect(jsonPath("$.lines[0].allocations[0].unitCost").doesNotExist());
    }
    @Test void stockCountRequiresReasonAndRejectsChangedSnapshot() throws Exception {
        var receipt=create("receipts",receipt("10","2026-12-20"),staff);
        action("receipts",receipt.path("id").asText(),"post","0",manager);
        var count=create("stock-counts",Map.of("warehouseId",""+warehouse),staff);
        String countId=count.path("id").asText(),lineId=count.path("lines").get(0).path("id").asText();
        var body=Map.of("expectedVersion","0","lines",List.of(Map.of("id",lineId,"countedQuantity","9","reasonCode","NATURAL_LOSS","reason","")));
        mvc.perform(patch("/api/v1/stock-counts/"+countId).header("Authorization",staff).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body))).andExpect(status().isOk());
        var outbound=create("issues",issue("1"),staff);
        action("issues",outbound.path("id").asText(),"post","0",manager);
        mvc.perform(post("/api/v1/stock-counts/"+countId+"/post").header("Authorization",manager).contentType(MediaType.APPLICATION_JSON).content("{\"expectedVersion\":\"1\"}")).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("SNAPSHOT_STALE"));
        assertThat(stock()).isEqualByComparingTo("9");
        var fresh=create("stock-counts",Map.of("warehouseId",""+warehouse),staff);
        String freshId=fresh.path("id").asText(),freshLine=fresh.path("lines").get(0).path("id").asText();
        var invalid=Map.of("expectedVersion","0","lines",List.of(Map.of("id",freshLine,"countedQuantity","8")));
        mvc.perform(patch("/api/v1/stock-counts/"+freshId).header("Authorization",staff).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(invalid))).andExpect(status().isBadRequest());
        var valid=Map.of("expectedVersion","0","lines",List.of(Map.of("id",freshLine,"countedQuantity","8","reasonCode","COUNT_ERROR")));
        mvc.perform(patch("/api/v1/stock-counts/"+freshId).header("Authorization",staff).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(valid))).andExpect(status().isOk());
        action("stock-counts",freshId,"post","1",manager);
        action("stock-counts",freshId,"post","0",manager);
        assertThat(stock()).isEqualByComparingTo("8");
        assertThat(jdbc.queryForObject("SELECT SUM(m.chenh_lech_so_luong) FROM nhat_ky_kho m JOIN vi_tri_kho s ON s.vi_tri_id=m.vi_tri_id WHERE m.da_ghi_so=1 AND m.loai_ban_ghi<>'CHAT_LUONG' AND s.kho_id=?",java.math.BigDecimal.class,warehouse)).isEqualByComparingTo(stock());
    }
    @Test void manualAllocationChecksRoleReasonScopeAndObservedBalanceVersion() throws Exception {
        var receipt=create("receipts",receipt("10","2026-12-20"),staff);
        action("receipts",receipt.path("id").asText(),"post","0",manager);
        var manual=new HashMap<String,Object>(issue("2"));manual.put("allocationMode","MANUAL");manual.put("manualReason","Chọn lô theo yêu cầu");
        var allocation=Map.of("lotId",receipt.path("lines").get(0).path("lotId").asText(),"locationId",""+location,"quantity","2","balanceVersion","0");
        manual.put("lines",List.of(Map.of("productId",""+product,"quantity","2","allocations",List.of(allocation))));
        mvc.perform(post("/api/v1/issues").header("Idempotency-Key",UUID.randomUUID().toString()).header("Authorization",staff).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(manual))).andExpect(status().isForbidden());
        var draft=create("issues",manual,manager);
        var auto=create("issues",issue("1"),staff);action("issues",auto.path("id").asText(),"post","0",manager);
        mvc.perform(post("/api/v1/issues/"+draft.path("id").asText()+"/post").header("Authorization",manager).contentType(MediaType.APPLICATION_JSON).content("{\"expectedVersion\":\"0\"}")).andExpect(status().isConflict());
        assertThat(stock()).isEqualByComparingTo("9");
        manual.put("manualReason"," ");
        mvc.perform(post("/api/v1/issues").header("Idempotency-Key",UUID.randomUUID().toString()).header("Authorization",manager).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(manual))).andExpect(status().isBadRequest());
    }
    @Test void draftLifecycleEnforcesOwnerVersionFinalStateAndReceiptPriceVisibility() throws Exception {
        var receipt=create("receipts",receipt("1","2026-12-20"),manager);String id=receipt.path("id").asText();
        mvc.perform(get("/api/v1/receipts/"+id).header("Authorization",staff)).andExpect(status().isOk()).andExpect(jsonPath("$.canEdit").value(false)).andExpect(jsonPath("$.lines[0].unitCost").doesNotExist());
        mvc.perform(post("/api/v1/receipts/"+id+"/cancel").header("Authorization",staff).contentType(MediaType.APPLICATION_JSON).content("{\"expectedVersion\":\"0\"}")).andExpect(status().isForbidden());
        var body=receipt("2","2026-12-20");body.put("expectedVersion","0");
        mvc.perform(patch("/api/v1/receipts/"+id).header("Authorization",manager).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body))).andExpect(status().isOk()).andExpect(jsonPath("$.version").value("1"));
        mvc.perform(patch("/api/v1/receipts/"+id).header("Authorization",manager).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body))).andExpect(status().isConflict());
        action("receipts",id,"cancel","1",manager);
        mvc.perform(post("/api/v1/receipts/"+id+"/post").header("Authorization",manager).contentType(MediaType.APPLICATION_JSON).content("{\"expectedVersion\":\"2\"}")).andExpect(status().isConflict());
        assertThat(stock()).isEqualByComparingTo("0");
        mvc.perform(post("/api/v1/receipts").header("Idempotency-Key",UUID.randomUUID().toString()).header("Authorization",staff).contentType(MediaType.APPLICATION_JSON).content("{\"warehouseId\":\""+warehouse+"\",\"supplierId\":\""+supplier+"\",\"lines\":[null]}")).andExpect(status().isBadRequest());
    }
    @Test void zeroVarianceDoesNotCreateMovementAndPositiveLossIsRejected() throws Exception {
        var r=create("receipts",receipt("10","2026-12-20"),staff);action("receipts",r.path("id").asText(),"post","0",manager);
        var c=create("stock-counts",Map.of("warehouseId",""+warehouse),staff);String id=c.path("id").asText(),line=c.path("lines").get(0).path("id").asText();
        var invalid=Map.of("expectedVersion","0","lines",List.of(Map.of("id",line,"countedQuantity","11","reasonCode","NATURAL_LOSS")));
        mvc.perform(patch("/api/v1/stock-counts/"+id).header("Authorization",staff).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(invalid))).andExpect(status().isBadRequest());
        var same=Map.of("expectedVersion","0","lines",List.of(Map.of("id",line,"countedQuantity","10")));
        mvc.perform(patch("/api/v1/stock-counts/"+id).header("Authorization",staff).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(same))).andExpect(status().isOk());
        mvc.perform(post("/api/v1/stock-counts/"+id+"/post").header("Authorization",staff).contentType(MediaType.APPLICATION_JSON).content("{\"expectedVersion\":\"1\"}")).andExpect(status().isForbidden());
        action("stock-counts",id,"post","1",manager);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM nhat_ky_kho WHERE da_ghi_so=1 AND loai_ban_ghi='KIEM_KE' AND chi_tiet_id=?",Integer.class,Long.parseLong(line))).isZero();
        assertThat(stock()).isEqualByComparingTo("10");
    }
    @Test @Transactional(propagation=Propagation.NOT_SUPPORTED)
    void independentConcurrentIssuesCannotOversellAndSameDocumentCannotPostTwice() throws Exception {
        var r=create("receipts",receipt("10","2026-12-20"),staff);action("receipts",r.path("id").asText(),"post","0",manager);
        var first=create("issues",issue("8"),staff);var second=create("issues",issue("8"),staff);
        var statuses=concurrentPost("issues",first.path("id").asText(),second.path("id").asText());
        assertThat(statuses).containsExactlyInAnyOrder(200,409);assertThat(stock()).isEqualByComparingTo("2");
        String winner=jdbc.queryForObject("SELECT phieu_id FROM phieu_kho WHERE loai_phieu='XUAT' AND kho_id=? AND trang_thai='POSTED'",String.class,warehouse);
        assertThat(concurrentPost("issues",winner,winner)).containsExactly(200,200);
        assertThat(stock()).isEqualByComparingTo("2");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM nhat_ky_kho m JOIN vi_tri_kho s ON s.vi_tri_id=m.vi_tri_id WHERE m.da_ghi_so=1 AND m.loai_ban_ghi<>'CHAT_LUONG' AND s.kho_id=?",Integer.class,warehouse)).isEqualTo(2);
    }
    @Test @Transactional(propagation=Propagation.NOT_SUPPORTED)
    void movementFailureRollsBackEveryReceiptLineAndAllowsSafeRetry() throws Exception {
        var body=receipt("2","2026-12-20");
        @SuppressWarnings("unchecked") var line=new HashMap<>(((List<Map<String,Object>>)body.get("lines")).getFirst());
        var second=new HashMap<>(line);second.put("locationId",""+secondLocation);body.put("lines",List.of(line,second));
        var draft=create("receipts",body,staff);String id=draft.path("id").asText();
        String trigger="test_receipt_"+suffix;
        jdbc.execute("CREATE TRIGGER "+trigger+" ON nhat_ky_kho AFTER INSERT,UPDATE AS BEGIN IF EXISTS(SELECT 1 FROM inserted WHERE da_ghi_so=1 AND loai_ban_ghi<>'CHAT_LUONG' AND vi_tri_id="+secondLocation+") THROW 51030,'Injected movement failure',1; END");
        try {
            mvc.perform(post("/api/v1/receipts/"+id+"/post").header("Authorization",manager).contentType(MediaType.APPLICATION_JSON).content("{\"expectedVersion\":\"0\"}")).andExpect(status().is5xxServerError());
            assertThat(stock()).isEqualByComparingTo("0");
            assertThat(jdbc.queryForObject("SELECT trang_thai FROM phieu_kho WHERE loai_phieu='NHAP' AND phieu_id=?",String.class,Long.parseLong(id))).isEqualTo("DRAFT");
        }finally {jdbc.execute("DROP TRIGGER "+trigger);}
        action("receipts",id,"post","0",manager);assertThat(stock()).isEqualByComparingTo("4");
    }
    @Test void previewDoesNotReserveAndAutoRecomputesUsingLatestEligibleLots() throws Exception {
        var late=create("receipts",receipt("5","2026-12-20"),staff);action("receipts",late.path("id").asText(),"post","0",manager);
        mvc.perform(post("/api/v1/issues/fefo-preview").header("Authorization",staff).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(issue("5")))).andExpect(status().isOk()).andExpect(jsonPath("$.reserved").value(false)).andExpect(jsonPath("$.lines[0].availableQuantity").value("5.000"));
        assertThat(stock()).isEqualByComparingTo("5");var draft=create("issues",issue("5"),staff);
        var early=create("receipts",receipt("3","2026-12-01"),staff);action("receipts",early.path("id").asText(),"post","0",manager);
        var posted=action("issues",draft.path("id").asText(),"post","0",manager);
        assertThat(posted.path("lines").get(0).path("allocations").get(0).path("lotId").asText()).isEqualTo(early.path("lines").get(0).path("lotId").asText());
        assertThat(stock()).isEqualByComparingTo("3");
    }
    @Test void expiredQuarantinedAndInactiveProductsCannotBeIssued() throws Exception {
        var expired=create("receipts",receipt("3","2026-12-01"),staff);action("receipts",expired.path("id").asText(),"post","0",manager);
        var blocked=create("receipts",receipt("4","2026-12-02"),staff);action("receipts",blocked.path("id").asText(),"post","0",manager);
        jdbc.update("UPDATE lo_hang SET han_su_dung='2026-11-05' WHERE lo_hang_id=?",Long.parseLong(expired.path("lines").get(0).path("lotId").asText()));
        jdbc.update("UPDATE lo_hang SET trang_thai_chat_luong='QUARANTINED' WHERE lo_hang_id=?",Long.parseLong(blocked.path("lines").get(0).path("lotId").asText()));
        var draft=create("issues",issue("1"),staff);
        mvc.perform(post("/api/v1/issues/"+draft.path("id").asText()+"/post").header("Authorization",manager).contentType(MediaType.APPLICATION_JSON).content("{\"expectedVersion\":\"0\"}")).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("INSUFFICIENT_STOCK"));
        assertThat(stock()).isEqualByComparingTo("7");jdbc.update("UPDATE san_pham SET dang_hoat_dong=0 WHERE san_pham_id=?",product);
        mvc.perform(post("/api/v1/issues").header("Idempotency-Key",UUID.randomUUID().toString()).header("Authorization",staff).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(issue("1")))).andExpect(status().isBadRequest());
    }
    @Test void positiveCountCreatesOneAdjustmentWithCorrectReason() throws Exception {
        var r=create("receipts",receipt("2","2026-12-20"),staff);action("receipts",r.path("id").asText(),"post","0",manager);
        var c=create("stock-counts",Map.of("warehouseId",""+warehouse),staff);String id=c.path("id").asText(),line=c.path("lines").get(0).path("id").asText();
        var body=Map.of("expectedVersion","0","lines",List.of(Map.of("id",line,"countedQuantity","3","reasonCode","OTHER","reason","Đếm bổ sung")));
        mvc.perform(patch("/api/v1/stock-counts/"+id).header("Authorization",staff).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body))).andExpect(status().isOk());
        action("stock-counts",id,"post","1",manager);assertThat(stock()).isEqualByComparingTo("3");
        assertThat(jdbc.queryForObject("SELECT chenh_lech_so_luong FROM nhat_ky_kho WHERE da_ghi_so=1 AND loai_ban_ghi='KIEM_KE' AND chi_tiet_id=?",java.math.BigDecimal.class,Long.parseLong(line))).isEqualByComparingTo("1");
    }
    @Test @Transactional(propagation=Propagation.NOT_SUPPORTED)
    void outboundAndCountFailuresRollbackAllBalanceAndLedgerChanges() throws Exception {
        var first=create("receipts",receipt("2","2026-12-01"),staff);action("receipts",first.path("id").asText(),"post","0",manager);
        var secondBody=receipt("2","2026-12-02");
        @SuppressWarnings("unchecked") var secondLine=new HashMap<>(((List<Map<String,Object>>)secondBody.get("lines")).getFirst());secondLine.put("locationId",""+secondLocation);secondBody.put("lines",List.of(secondLine));
        var second=create("receipts",secondBody,staff);action("receipts",second.path("id").asText(),"post","0",manager);
        var outbound=create("issues",issue("3"),staff);var count=create("stock-counts",Map.of("warehouseId",""+warehouse),staff);
        var countBody=Map.of("expectedVersion","0","lines",List.of(Map.of("id",count.path("lines").get(0).path("id").asText(),"countedQuantity","1","reasonCode","COUNT_ERROR"),Map.of("id",count.path("lines").get(1).path("id").asText(),"countedQuantity","1","reasonCode","COUNT_ERROR")));
        mvc.perform(patch("/api/v1/stock-counts/"+count.path("id").asText()).header("Authorization",staff).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(countBody))).andExpect(status().isOk());
        String trigger="test_outbound_"+suffix;
        jdbc.execute("CREATE TRIGGER "+trigger+" ON nhat_ky_kho AFTER INSERT,UPDATE AS BEGIN IF EXISTS(SELECT 1 FROM inserted WHERE da_ghi_so=1 AND loai_ban_ghi<>'CHAT_LUONG' AND vi_tri_id="+secondLocation+") THROW 51031,'Injected movement failure',1; END");
        try {
            for(var target:List.of(List.of("issues",outbound.path("id").asText(),"0"),List.of("stock-counts",count.path("id").asText(),"1"))) {
                mvc.perform(post("/api/v1/"+target.get(0)+"/"+target.get(1)+"/post").header("Authorization",manager).contentType(MediaType.APPLICATION_JSON).content("{\"expectedVersion\":\""+target.get(2)+"\"}")).andExpect(status().is5xxServerError());
                assertThat(stock()).isEqualByComparingTo("4");
            }
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM nhat_ky_kho a JOIN chi_tiet_phieu_kho l ON l.chi_tiet_id=a.chi_tiet_id WHERE a.loai_ban_ghi='XUAT' AND l.phieu_id=?",Integer.class,Long.parseLong(outbound.path("id").asText()))).isZero();
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM nhat_ky_kho m JOIN vi_tri_kho s ON s.vi_tri_id=m.vi_tri_id WHERE m.da_ghi_so=1 AND m.loai_ban_ghi<>'CHAT_LUONG' AND s.kho_id=?",Integer.class,warehouse)).isEqualTo(2);
        }finally {jdbc.execute("DROP TRIGGER "+trigger);}
        action("stock-counts",count.path("id").asText(),"post","1",manager);assertThat(stock()).isEqualByComparingTo("2");
    }
    @Test void evenZeroVarianceMustRejectStaleSnapshot() throws Exception {
        var r=create("receipts",receipt("2","2026-12-20"),staff);action("receipts",r.path("id").asText(),"post","0",manager);
        var c=create("stock-counts",Map.of("warehouseId",""+warehouse),staff);String id=c.path("id").asText();
        var body=Map.of("expectedVersion","0","lines",List.of(Map.of("id",c.path("lines").get(0).path("id").asText(),"countedQuantity","2")));
        mvc.perform(patch("/api/v1/stock-counts/"+id).header("Authorization",staff).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body))).andExpect(status().isOk());
        var outbound=create("issues",issue("1"),staff);action("issues",outbound.path("id").asText(),"post","0",manager);
        mvc.perform(post("/api/v1/stock-counts/"+id+"/post").header("Authorization",manager).contentType(MediaType.APPLICATION_JSON).content("{\"expectedVersion\":\"1\"}")).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("SNAPSHOT_STALE"));
        assertThat(stock()).isEqualByComparingTo("1");
    }
    @Test void discontinuedPhysicalStockCanStillBeCountedDownForDisposal() throws Exception {
        var r=create("receipts",receipt("2","2026-12-20"),staff);action("receipts",r.path("id").asText(),"post","0",manager);jdbc.update("UPDATE san_pham SET dang_hoat_dong=0 WHERE san_pham_id=?",product);
        var c=create("stock-counts",Map.of("warehouseId",""+warehouse),staff);String id=c.path("id").asText();
        var body=Map.of("expectedVersion","0","lines",List.of(Map.of("id",c.path("lines").get(0).path("id").asText(),"countedQuantity","0","reasonCode","DAMAGED")));
        mvc.perform(patch("/api/v1/stock-counts/"+id).header("Authorization",staff).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body))).andExpect(status().isOk());
        action("stock-counts",id,"post","1",manager);assertThat(stock()).isEqualByComparingTo("0");
    }
    @Test void everyDocumentResourceChecksWarehouseFromStoredHeader() throws Exception {
        var r=create("receipts",receipt("2","2026-12-20"),staff);action("receipts",r.path("id").asText(),"post","0",manager);
        var outbound=create("issues",issue("1"),staff);var c=create("stock-counts",Map.of("warehouseId",""+warehouse),staff);
        var outsider=users.saveAndFlush(new AppUser("outside."+suffix,"Quản lý kho khác","unused",Set.of(RoleCode.ROLE_WAREHOUSE_MANAGER),Set.of(otherWarehouse)));
        String token="Bearer "+tokens.issueFor(outsider).value();
        for(var target:List.of(List.of("receipts",r.path("id").asText()),List.of("issues",outbound.path("id").asText()),List.of("stock-counts",c.path("id").asText()))) {
            mvc.perform(get("/api/v1/"+target.get(0)+"/"+target.get(1)).header("Authorization",token)).andExpect(status().isForbidden());
            mvc.perform(post("/api/v1/"+target.get(0)+"/"+target.get(1)+"/post").header("Authorization",token).contentType(MediaType.APPLICATION_JSON).content("{\"expectedVersion\":\"0\"}")).andExpect(status().isForbidden());
        }
    }
    @Test void qualityChangesAreScopedVersionedAuditedAndBlockIssueWithoutChangingPhysicalStock() throws Exception {
        var r=create("receipts",receipt("5","2026-12-20"),staff);action("receipts",r.path("id").asText(),"post","0",manager);
        String lot=r.path("lines").get(0).path("lotId").asText();
        mvc.perform(get("/api/v1/lots/"+lot).header("Authorization",manager)).andExpect(status().isOk())
            .andExpect(jsonPath("$.receivedQuantity").value("5.000")).andExpect(jsonPath("$.locationCode").isNotEmpty())
            .andExpect(jsonPath("$.businessDate").value("2026-11-06")).andExpect(jsonPath("$.product.unitCode").value("IU-"+suffix));
        var body=Map.of("expectedVersion","0","qualityStatus","QUARANTINED","reason","Phát hiện dấu hiệu ẩm mốc");
        mvc.perform(patch("/api/v1/lots/"+lot+"/quality").header("Authorization",staff).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body))).andExpect(status().isForbidden());
        mvc.perform(patch("/api/v1/lots/"+lot+"/quality").header("Authorization",manager).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body))).andExpect(status().isOk()).andExpect(jsonPath("$.qualityStatus").value("QUARANTINED")).andExpect(jsonPath("$.version").value("1"));
        assertThat(stock()).isEqualByComparingTo("5");
        mvc.perform(get("/api/v1/lots/"+lot+"/quality-history").header("Authorization",staff)).andExpect(status().isOk()).andExpect(jsonPath("$[0].reason").value("Phát hiện dấu hiệu ẩm mốc"));
        mvc.perform(patch("/api/v1/lots/"+lot+"/quality").header("Authorization",manager).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body))).andExpect(status().isConflict());
        var i=create("issues",issue("1"),staff);
        mvc.perform(post("/api/v1/issues/"+i.path("id").asText()+"/post").header("Authorization",manager).contentType(MediaType.APPLICATION_JSON).content("{\"expectedVersion\":\"0\"}")).andExpect(status().isConflict());
        body=Map.of("expectedVersion","1","qualityStatus","AVAILABLE","reason","Đã kiểm tra lại chất lượng");
        mvc.perform(patch("/api/v1/lots/"+lot+"/quality").header("Authorization",manager).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body))).andExpect(status().isOk());
        action("issues",i.path("id").asText(),"post","0",manager);assertThat(stock()).isEqualByComparingTo("4");
    }
    @Test void countCanSavePartialProgressAndSnapshotSelectedLocation() throws Exception {
        var body=receipt("5","2026-12-20");
        @SuppressWarnings("unchecked") var first=new HashMap<>(((List<Map<String,Object>>)body.get("lines")).getFirst());var second=new HashMap<>(first);second.put("locationId",""+secondLocation);body.put("lines",List.of(first,second));
        var r=create("receipts",body,staff);action("receipts",r.path("id").asText(),"post","0",manager);
        var c=create("stock-counts",Map.of("warehouseId",""+warehouse),staff);String id=c.path("id").asText();
        var partial=Map.of("expectedVersion","0","lines",List.of(Map.of("id",c.path("lines").get(0).path("id").asText(),"countedQuantity","5")));
        mvc.perform(patch("/api/v1/stock-counts/"+id).header("Authorization",staff).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(partial))).andExpect(status().isOk()).andExpect(jsonPath("$.countedLines").value(1)).andExpect(jsonPath("$.lines[1].countedQuantity").isEmpty());
        mvc.perform(post("/api/v1/stock-counts/"+id+"/post").header("Authorization",manager).contentType(MediaType.APPLICATION_JSON).content("{\"expectedVersion\":\"1\"}")).andExpect(status().isBadRequest());
        var scoped=create("stock-counts",Map.of("warehouseId",""+warehouse,"productId",""+product,"locationId",""+secondLocation),staff);
        assertThat(scoped.path("lines").size()).isEqualTo(1);assertThat(scoped.path("lines").get(0).path("locationId").asText()).isEqualTo(""+secondLocation);
    }
    @Test void documentSearchUsesStatusPartnerAndVietnameseDayBoundaries() throws Exception {
        var first=create("receipts",receipt("1","2026-12-20"),staff);var next=create("receipts",receipt("1","2026-12-20"),staff);
        jdbc.update("UPDATE phieu_kho SET thoi_diem_tao='2026-11-05T17:00:00' WHERE phieu_id=? AND loai_phieu='NHAP'",Long.parseLong(first.path("id").asText()));
        jdbc.update("UPDATE phieu_kho SET thoi_diem_tao='2026-11-06T17:00:00' WHERE phieu_id=? AND loai_phieu='NHAP'",Long.parseLong(next.path("id").asText()));
        mvc.perform(get("/api/v1/receipts").header("Authorization",staff).param("warehouseId",""+warehouse).param("fromDate","2026-11-06").param("toDate","2026-11-06").param("status","DRAFT").param("partnerId",""+supplier).param("search",first.path("code").asText())).andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1)).andExpect(jsonPath("$.content[0].id").value(first.path("id").asText()));
        mvc.perform(get("/api/v1/receipts").header("Authorization",staff).param("warehouseId",""+warehouse).param("status","INVALID")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/receipts").header("Authorization",staff).param("warehouseId",""+warehouse).param("search","%")).andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
    }
    @Test void expiryReportsUseDisjointBucketsAndHidePricesFromStaff() throws Exception {
        for(int offset:new int[]{-1,0,6,7,14,15,29,30}) {
            var r=create("receipts",receipt("1",LocalDate.of(2026,11,6).plusDays(Math.max(0,offset)).toString()),staff);action("receipts",r.path("id").asText(),"post","0",manager);
            if(offset<0)jdbc.update("UPDATE lo_hang SET han_su_dung=? WHERE lo_hang_id=?",java.sql.Date.valueOf(LocalDate.of(2026,11,6).plusDays(offset)),Long.parseLong(r.path("lines").get(0).path("lotId").asText()));
        }
        mvc.perform(get("/api/v1/reports/expiry").header("Authorization",staff).param("warehouseId",""+warehouse).param("withinDays","7")).andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(2)).andExpect(jsonPath("$.content[0].unitCost").doesNotExist());
        mvc.perform(get("/api/v1/reports/expiry").header("Authorization",staff).param("warehouseId",""+warehouse).param("withinDays","15")).andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(4));
        mvc.perform(get("/api/v1/reports/expiry").header("Authorization",staff).param("warehouseId",""+warehouse).param("withinDays","30").param("includeExpired","true")).andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(7));
        mvc.perform(get("/api/v1/reports/dashboard").header("Authorization",staff).param("warehouseId",""+warehouse)).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/reports/dashboard").header("Authorization",manager).param("warehouseId",""+warehouse)).andExpect(status().isOk()).andExpect(jsonPath("$.expiryBuckets[0].lotCount").value(1)).andExpect(jsonPath("$.expiryBuckets[1].lotCount").value(2)).andExpect(jsonPath("$.stockByUnit[0].physicalQuantity").value("8.000")).andExpect(jsonPath("$.stockByUnit[0].eligibleQuantity").value("7.000"));
    }
    @Test void periodReportReconcilesLedgerAndSeparatesLossFromCountError() throws Exception {
        var r=create("receipts",receipt("10","2026-12-20"),staff);action("receipts",r.path("id").asText(),"post","0",manager);
        var i=create("issues",issue("3"),staff);action("issues",i.path("id").asText(),"post","0",manager);
        for(var adjustment:List.of(List.of("6","NATURAL_LOSS"),List.of("5","COUNT_ERROR"))) {
            var c=create("stock-counts",Map.of("warehouseId",""+warehouse),staff);String id=c.path("id").asText();
            var body=Map.of("expectedVersion","0","lines",List.of(Map.of("id",c.path("lines").get(0).path("id").asText(),"countedQuantity",adjustment.get(0),"reasonCode",adjustment.get(1))));
            mvc.perform(patch("/api/v1/stock-counts/"+id).header("Authorization",staff).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body))).andExpect(status().isOk());action("stock-counts",id,"post","1",manager);
        }
        mvc.perform(get("/api/v1/reports/period").header("Authorization",manager).param("warehouseId",""+warehouse).param("fromDate","2026-11-06").param("toDate","2026-11-06"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.content[0].openingQuantity").value("0.000")).andExpect(jsonPath("$.content[0].receivedQuantity").value("10.000")).andExpect(jsonPath("$.content[0].issuedQuantity").value("3.000")).andExpect(jsonPath("$.content[0].adjustmentQuantity").value("-2.000")).andExpect(jsonPath("$.content[0].closingQuantity").value("5.000")).andExpect(jsonPath("$.content[0].lossQuantity").value("1.000")).andExpect(jsonPath("$.content[0].lossRate").value("10.00"));
        mvc.perform(get("/api/v1/reports/losses").header("Authorization",manager).param("warehouseId",""+warehouse).param("reasonCode","COUNT_ERROR"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1)).andExpect(jsonPath("$.content[0].lossQuantity").value("0.000"));
        mvc.perform(get("/api/v1/reports/period").header("Authorization",staff).param("warehouseId",""+warehouse)).andExpect(status().isForbidden());
        jdbc.update("UPDATE m SET thoi_diem_phat_sinh='2026-11-05T03:00:00' FROM nhat_ky_kho m JOIN vi_tri_kho s ON s.vi_tri_id=m.vi_tri_id WHERE m.da_ghi_so=1 AND m.loai_ban_ghi<>'CHAT_LUONG' AND s.kho_id=?",warehouse);
        var empty=create("issues",issue("5"),staff);action("issues",empty.path("id").asText(),"post","0",manager);
        mvc.perform(get("/api/v1/reports/period").header("Authorization",manager).param("warehouseId",""+warehouse).param("fromDate","2026-11-07").param("toDate","2026-11-07")).andExpect(status().isOk()).andExpect(jsonPath("$.content[0].lossRate").isEmpty());
    }
    @Test void countWorkbookUsesPostedDocumentAndAppliesCurrentPricePermissions() throws Exception {
        var seed=create("receipts",receipt("10","2026-12-20"),staff);
        action("receipts",seed.path("id").asText(),"post","0",manager);
        var snapshot=create("stock-counts",Map.of("warehouseId",""+warehouse),staff);
        String id=snapshot.path("id").asText(),path="/api/v1/stock-counts/"+id+"/xlsx";
        mvc.perform(get(path).header("Authorization",manager)).andExpect(status().isConflict());
        var input=Map.of("expectedVersion","0","lines",List.of(Map.of("id",snapshot.path("lines").get(0).path("id").asText(),"countedQuantity","0","reasonCode","DAMAGED")));
        mvc.perform(patch("/api/v1/stock-counts/"+id).header("Authorization",staff).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(input))).andExpect(status().isOk());
        action("stock-counts",id,"post","1",manager);
        var managerBytes=mvc.perform(get(path).header("Authorization",manager)).andExpect(status().isOk()).andExpect(header().string("Cache-Control","no-store"))
                .andExpect(content().contentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")).andReturn().getResponse().getContentAsByteArray();
        var staffBytes=mvc.perform(get(path).header("Authorization",staff)).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        assertThat(workbookXml(managerBytes)).contains("Biên bản kiểm kê","Thực tế","Chênh lệch","Đơn giá","Hư hỏng");
        assertThat(workbookXml(staffBytes)).contains("Biên bản kiểm kê","Thực tế").doesNotContain("Đơn giá","18000.00");
        mvc.perform(get(path)).andExpect(status().isUnauthorized());
        assertThat(stock()).isEqualByComparingTo("0");
    }
    @Test void exportsEnforceDocumentStatePriceProjectionAndSpreadsheetScope() throws Exception {
        var r=create("receipts",receipt("10","2026-12-20"),staff);String id=r.path("id").asText();
        mvc.perform(get("/api/v1/receipts/"+id+"/pdf").header("Authorization",manager)).andExpect(status().isConflict());
        action("receipts",id,"post","0",manager);
        var own=mvc.perform(get("/api/v1/receipts/"+id+"/pdf").header("Authorization",staff)).andExpect(status().isOk()).andExpect(content().contentType("application/pdf")).andReturn().getResponse().getContentAsByteArray();
        assertThat(pdfText(own)).contains("Phiếu nhập kho","Đơn giá","18000.00");
        var viewer=mvc.perform(get("/api/v1/receipts/"+id+"/pdf").header("Authorization",bearer("viewer",RoleCode.ROLE_STAFF))).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        assertThat(pdfText(viewer)).doesNotContain("Đơn giá","18000.00");
        var outbound=create("issues",issue("1"),staff);action("issues",outbound.path("id").asText(),"post","0",manager);
        var issuePdf=mvc.perform(get("/api/v1/issues/"+outbound.path("id").asText()+"/pdf").header("Authorization",staff)).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        assertThat(pdfText(issuePdf)).contains("Phiếu xuất kho").doesNotContain("Đơn giá");
        var c=create("stock-counts",Map.of("warehouseId",""+warehouse),staff);String countId=c.path("id").asText();
        var body=Map.of("expectedVersion","0","lines",List.of(Map.of("id",c.path("lines").get(0).path("id").asText(),"countedQuantity","8","reasonCode","NATURAL_LOSS")));
        mvc.perform(patch("/api/v1/stock-counts/"+countId).header("Authorization",staff).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body))).andExpect(status().isOk());action("stock-counts",countId,"post","1",manager);
        var countPdf=mvc.perform(get("/api/v1/stock-counts/"+countId+"/pdf").header("Authorization",manager)).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        assertThat(pdfText(countPdf)).contains("Biên bản kiểm kê","Hao hụt tự nhiên");
        var workbook=mvc.perform(get("/api/v1/reports/inventory.xlsx").header("Authorization",manager).param("warehouseId",""+warehouse).param("productId",""+product)).andExpect(status().isOk()).andExpect(content().contentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")).andReturn().getResponse().getContentAsByteArray();
        assertThat(workbook[0]).isEqualTo((byte)'P');assertThat(workbook[1]).isEqualTo((byte)'K');
        mvc.perform(get("/api/v1/reports/inventory.xlsx").header("Authorization",staff).param("warehouseId",""+warehouse)).andExpect(status().isForbidden());
        var directory=java.nio.file.Path.of("target/export-verification");java.nio.file.Files.createDirectories(directory);
        java.nio.file.Files.write(directory.resolve("receipt-owner.pdf"),own);java.nio.file.Files.write(directory.resolve("receipt-viewer.pdf"),viewer);java.nio.file.Files.write(directory.resolve("issue.pdf"),issuePdf);java.nio.file.Files.write(directory.resolve("count.pdf"),countPdf);java.nio.file.Files.write(directory.resolve("inventory.xlsx"),workbook);
    }
    @Test void stockReportsGroupMixedUnitsAndAlertOnEligibleQuantity() throws Exception {
        jdbc.update("UPDATE san_pham SET ton_toi_thieu=10 WHERE san_pham_id=?",product);
        var r=create("receipts",receipt("5","2026-12-20"),staff);action("receipts",r.path("id").asText(),"post","0",manager);
        long otherUnit=insert("INSERT INTO don_vi_tinh(ma_don_vi,ten_don_vi,so_chu_so_thap_phan) OUTPUT INSERTED.don_vi_id VALUES (?,N'Thùng',0)","TH-"+suffix);
        long category=jdbc.queryForObject("SELECT nhom_hang_id FROM san_pham WHERE san_pham_id=?",Long.class,product);
        long otherProduct=insert("INSERT INTO san_pham(ma_san_pham,ten_san_pham,nhom_hang_id,don_vi_id,ton_toi_thieu) OUTPUT INSERTED.san_pham_id VALUES (?,N'Thùng thử',?,?,3)","PT-"+suffix,category,otherUnit);
        var body=receipt("2","2026-12-20");
        @SuppressWarnings("unchecked")var line=new HashMap<>(((List<Map<String,Object>>)body.get("lines")).getFirst());line.put("productId",""+otherProduct);body.put("lines",List.of(line));var second=create("receipts",body,staff);action("receipts",second.path("id").asText(),"post","0",manager);
        mvc.perform(get("/api/v1/reports/dashboard").header("Authorization",manager).param("warehouseId",""+warehouse)).andExpect(status().isOk()).andExpect(jsonPath("$.stockByUnit.length()").value(2)).andExpect(jsonPath("$.lowStockProductCount").value(2)).andExpect(jsonPath("$.inventoryValue").value("126000.00"));
        mvc.perform(get("/api/v1/reports/period").header("Authorization",manager).param("warehouseId",""+warehouse)).andExpect(status().isOk()).andExpect(jsonPath("$.summaryByUnit.length()").value(2));
    }
    @Test @Transactional(propagation=Propagation.NOT_SUPPORTED)
    void reportSnapshotIsConsistentDuringIndependentPosting() throws Exception {
        var r=create("receipts",receipt("10","2026-12-20"),staff);action("receipts",r.path("id").asText(),"post","0",manager);var i=create("issues",issue("8"),staff);
        var ready=new CountDownLatch(2);var start=new CountDownLatch(1);var executor=Executors.newFixedThreadPool(2);
        try {
            var report=executor.submit(()->{ready.countDown();start.await();var response=mvc.perform(get("/api/v1/reports/dashboard").header("Authorization",manager).param("warehouseId",""+warehouse)).andReturn().getResponse();assertThat(response.getStatus()).isEqualTo(200);return json.readTree(response.getContentAsString(java.nio.charset.StandardCharsets.UTF_8));});
            var posting=executor.submit(()->{ready.countDown();start.await();return action("issues",i.path("id").asText(),"post","0",manager);});
            assertThat(ready.await(10,TimeUnit.SECONDS)).isTrue();start.countDown();var data=report.get(20,TimeUnit.SECONDS);posting.get(20,TimeUnit.SECONDS);
            String physical=data.path("stockByUnit").get(0).path("physicalQuantity").asText(),closing=data.path("periodByUnit").get(0).path("closingQuantity").asText();
            assertThat(physical).isIn("10.000","2.000");assertThat(closing).isEqualTo(physical);assertThat(stock()).isEqualByComparingTo("2");
        }finally{start.countDown();executor.shutdownNow();}
    }
    @Test @Transactional(propagation=Propagation.NOT_SUPPORTED)
    void concurrentQuarantineAndIssueCannotExportAfterQualityWasBlocked() throws Exception {
        var r=create("receipts",receipt("10","2026-12-20"),staff);action("receipts",r.path("id").asText(),"post","0",manager);var i=create("issues",issue("8"),staff);String lot=r.path("lines").get(0).path("lotId").asText();
        var ready=new CountDownLatch(2);var start=new CountDownLatch(1);var executor=Executors.newFixedThreadPool(2);
        try {
            var quality=executor.submit(()->{ready.countDown();start.await();return mvc.perform(patch("/api/v1/lots/"+lot+"/quality").header("Authorization",manager).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("expectedVersion","0","qualityStatus","QUARANTINED","reason","Kiểm tra đồng thời")))).andReturn().getResponse().getStatus();});
            var posting=executor.submit(()->{ready.countDown();start.await();return mvc.perform(post("/api/v1/issues/"+i.path("id").asText()+"/post").header("Authorization",manager).contentType(MediaType.APPLICATION_JSON).content("{\"expectedVersion\":\"0\"}")).andReturn().getResponse().getStatus();});
            assertThat(ready.await(10,TimeUnit.SECONDS)).isTrue();start.countDown();assertThat(quality.get(20,TimeUnit.SECONDS)).isEqualTo(200);int issueStatus=posting.get(20,TimeUnit.SECONDS);assertThat(issueStatus).isIn(200,409);
            assertThat(stock()).isEqualByComparingTo(issueStatus==200?"2":"10");assertThat(jdbc.queryForObject("SELECT trang_thai_chat_luong FROM lo_hang WHERE lo_hang_id=?",String.class,Long.parseLong(lot))).isEqualTo("QUARANTINED");
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM nhat_ky_kho WHERE loai_ban_ghi='CHAT_LUONG' AND lo_hang_id=?",Integer.class,Long.parseLong(lot))).isEqualTo(1);
        }finally{start.countDown();executor.shutdownNow();}
    }
    @Test @Transactional(propagation=Propagation.NOT_SUPPORTED)
    void applicationLockTimeoutLeavesDraftAndStockUnchangedUntilSafeRetry() throws Exception {
        var r=create("receipts",receipt("10","2026-12-20"),staff);action("receipts",r.path("id").asText(),"post","0",manager);var i=create("issues",issue("8"),staff);
        try(var connection=jdbc.getDataSource().getConnection()){
            connection.setAutoCommit(false);
            try(var statement=connection.createStatement()){statement.executeQuery("SELECT COUNT(*) FROM kho").close();}
            try(var statement=connection.prepareStatement("DECLARE @r int;EXEC @r=sys.sp_getapplock @Resource=?,@LockMode='Exclusive',@LockOwner='Transaction',@DbPrincipal='public';SELECT @r;")){statement.setString(1,"inventory:"+warehouse+":"+product);try(var result=statement.executeQuery()){result.next();assertThat(result.getInt(1)).isGreaterThanOrEqualTo(0);}}
            mvc.perform(post("/api/v1/issues/"+i.path("id").asText()+"/post").header("Authorization",manager).contentType(MediaType.APPLICATION_JSON).content("{\"expectedVersion\":\"0\"}")).andExpect(status().isServiceUnavailable()).andExpect(jsonPath("$.code").value("INVENTORY_BUSY"));
            assertThat(stock()).isEqualByComparingTo("10");assertThat(jdbc.queryForObject("SELECT trang_thai FROM phieu_kho WHERE loai_phieu='XUAT' AND phieu_id=?",String.class,Long.parseLong(i.path("id").asText()))).isEqualTo("DRAFT");connection.rollback();
        }
        action("issues",i.path("id").asText(),"post","0",manager);assertThat(stock()).isEqualByComparingTo("2");
    }
    @Test void invalidDatesPricesAndForeignLocationsAreRejectedBeforeAnyReceiptIsStored() throws Exception {
        long foreign=insert("INSERT INTO vi_tri_kho(kho_id,ma_vi_tri,ten_khu,ten_ke,ten_tang) OUTPUT INSERTED.vi_tri_id VALUES (?,'X','X','1','1')",otherWarehouse);
        for(var change:List.of(Map.of("manufacturedDate","2026-11-07"),Map.of("manufacturedDate","2027-01-01"),Map.of("unitCost","-1"),Map.of("locationId",""+foreign))) {
            var body=receipt("1","2026-12-20");@SuppressWarnings("unchecked")var line=new HashMap<>(((List<Map<String,Object>>)body.get("lines")).getFirst());line.putAll(change);body.put("lines",List.of(line));
            mvc.perform(post("/api/v1/receipts").header("Idempotency-Key",UUID.randomUUID().toString()).header("Authorization",staff).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body))).andExpect(status().isBadRequest());
        }
        mvc.perform(get("/api/v1/receipts").header("Authorization",staff).param("warehouseId",""+warehouse).param("fromDate","0001-01-01")).andExpect(status().isBadRequest());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM phieu_kho WHERE loai_phieu='NHAP' AND kho_id=?",Integer.class,warehouse)).isZero();
    }
    String pdfText(byte[] bytes)throws Exception{try(var document=org.apache.pdfbox.Loader.loadPDF(bytes)){return new org.apache.pdfbox.text.PDFTextStripper().getText(document);}}
    String workbookXml(byte[] bytes)throws Exception {
        var sheets=new StringBuilder();
        try(var zip=new java.util.zip.ZipInputStream(new java.io.ByteArrayInputStream(bytes))) {
            for(var entry=zip.getNextEntry();entry!=null;entry=zip.getNextEntry()) if(entry.getName().startsWith("xl/worksheets/")&&entry.getName().endsWith(".xml")) sheets.append(new String(zip.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8));
        }
        if(sheets.isEmpty())throw new IllegalStateException("Workbook sheets are missing.");
        return sheets.toString();
    }
    List<Integer> concurrentPost(String resource,String first,String second) throws Exception {
        var ready=new CountDownLatch(2);var start=new CountDownLatch(1);var executor=Executors.newFixedThreadPool(2);
        try {
            var tasks=new ArrayList<Future<Integer>>();
            for(String id:List.of(first,second)) tasks.add(executor.submit(()->{ready.countDown();if(!start.await(10,TimeUnit.SECONDS)) throw new IllegalStateException("barrier timeout");return mvc.perform(post("/api/v1/"+resource+"/"+id+"/post").header("Authorization",manager).contentType(MediaType.APPLICATION_JSON).content("{\"expectedVersion\":\"0\"}")).andReturn().getResponse().getStatus();}));
            assertThat(ready.await(10,TimeUnit.SECONDS)).isTrue();start.countDown();return List.of(tasks.get(0).get(20,TimeUnit.SECONDS),tasks.get(1).get(20,TimeUnit.SECONDS));
        }finally {start.countDown();executor.shutdownNow();}
    }
    @AfterEach void cleanupCommittedFixtures() {
        if(TestTransaction.isActive()) return;
        jdbc.update("DELETE FROM nhat_ky_kho WHERE kho_id=?",warehouse);
        jdbc.update("DELETE b FROM ton_kho b JOIN vi_tri_kho s ON s.vi_tri_id=b.vi_tri_id WHERE s.kho_id=?",warehouse);
        jdbc.update("DELETE l FROM chi_tiet_phieu_kho l JOIN phieu_kho d ON d.phieu_id=l.phieu_id WHERE d.kho_id=?",warehouse);
        jdbc.update("DELETE FROM phieu_kho WHERE kho_id=?",warehouse);
        jdbc.update("DELETE FROM lo_hang WHERE san_pham_id=?",product);
        jdbc.update("DELETE FROM vi_tri_kho WHERE kho_id=?",warehouse);
        jdbc.update("DELETE FROM san_pham WHERE san_pham_id=?",product);
        jdbc.update("DELETE FROM don_vi_tinh WHERE ma_don_vi=?","IU-"+suffix);
        jdbc.update("DELETE FROM nhom_hang WHERE ma_nhom_hang=?","IC-"+suffix);
        jdbc.update("DELETE FROM doi_tac WHERE doi_tac_id IN (?,?)",supplier,customer);
        for(String role:List.of("a","s","m")) {
            String username="inv."+role+suffix;
            jdbc.update("DELETE r FROM nguoi_dung_vai_tro r JOIN nguoi_dung a ON a.nguoi_dung_id=r.nguoi_dung_id WHERE a.ten_dang_nhap=?",username);jdbc.update("DELETE w FROM nguoi_dung_kho w JOIN nguoi_dung a ON a.nguoi_dung_id=w.nguoi_dung_id WHERE a.ten_dang_nhap=?",username);jdbc.update("DELETE FROM nguoi_dung WHERE ten_dang_nhap=?",username);
        }jdbc.update("DELETE FROM kho WHERE kho_id IN (?,?)",warehouse,otherWarehouse);
    }
    Map<String,Object> issue(String quantity) { return Map.of("warehouseId",""+warehouse,"customerId",""+customer,"allocationMode","AUTO","lines",List.of(Map.of("productId",""+product,"quantity",quantity))); }
    Map<String,Object> receipt(String quantity, String expiry) {
        return new HashMap<>(Map.of("warehouseId", "" + warehouse, "supplierId", "" + supplier, "note", "Phiếu thử",
            "lines", List.of(Map.of("productId", "" + product, "locationId", "" + location, "manufacturedDate", "2026-11-01", "expiryDate", expiry, "quantity", quantity, "unitCost", "18000.00"))));
    }
    JsonNode create(String resource, Object body, String token) throws Exception {
        return createWithKey(resource,body,token,UUID.randomUUID().toString(),false);
    }
    JsonNode createWithKey(String resource,Object body,String token,String key,boolean replayed) throws Exception {
        var response = mvc.perform(post("/api/v1/" + resource).header("Idempotency-Key",key).header("Authorization", token).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)))
            .andExpect(header().string("Idempotent-Replayed",Boolean.toString(replayed)))
            .andExpect(status().isCreated()).andReturn().getResponse();
        return json.readTree(response.getContentAsString(java.nio.charset.StandardCharsets.UTF_8));
    }
    JsonNode action(String resource, String id, String action, String version, String token) throws Exception {
        var response = mvc.perform(post("/api/v1/" + resource + "/" + id + "/" + action).header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(Map.of("expectedVersion", version)))).andExpect(status().isOk()).andReturn().getResponse();
        return json.readTree(response.getContentAsString(java.nio.charset.StandardCharsets.UTF_8));
    }
    long insert(String sql, Object... args) { return jdbc.queryForObject(sql, Long.class, args); }
    java.math.BigDecimal stock() { return jdbc.queryForObject("SELECT COALESCE(SUM(b.so_luong_ton),0) FROM ton_kho b JOIN vi_tri_kho s ON s.vi_tri_id=b.vi_tri_id WHERE s.kho_id=?", java.math.BigDecimal.class, warehouse); }
    String bearer(String role, RoleCode code) {
        var user = users.saveAndFlush(new AppUser("inv." + role + suffix, "Người thử", "unused-test-hash", Set.of(code), Set.of(warehouse)));
        return "Bearer " + tokens.issueFor(user).value();
    }
}
