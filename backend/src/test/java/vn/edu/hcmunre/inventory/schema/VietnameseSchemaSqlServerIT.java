package vn.edu.hcmunre.inventory.schema;

import static org.assertj.core.api.Assertions.assertThat;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@SpringBootTest
class VietnameseSchemaSqlServerIT {
    @Autowired JdbcTemplate jdbc;

    @DynamicPropertySource
    static void isolatedDatabase(DynamicPropertyRegistry registry) {
        String url=System.getenv("INVENTORY_TEST_JDBC_URL");
        if(url==null||!url.matches(".*databaseName=NongSanInventory_Test_[a-f0-9]{32};.*"))
            throw new IllegalStateException("Use scripts/test-backend.ps1 with an owned test database.");
        registry.add("spring.datasource.url",()->url);
        registry.add("app.bootstrap.enabled",()->false);
    }
    @Test
    void nineteenBusinessTablesRemainWithVietnameseNames() {
        var tables=jdbc.queryForList("SELECT name FROM sys.tables WHERE schema_id=SCHEMA_ID('dbo') AND name NOT IN ('lich_su_cap_nhat_csdl','sysdiagrams')",String.class);
        assertThat(tables).containsExactlyInAnyOrder("nguoi_dung","nguoi_dung_vai_tro","nguoi_dung_kho","kho","nhom_hang","don_vi_tinh",
            "san_pham","thang_mua_vu_san_pham","doi_tac","vi_tri_kho","lo_hang","ton_kho","phieu_kho","chi_tiet_phieu_kho","nhat_ky_kho",
            // V17: xuất kho theo yêu cầu khách hàng và kiểm tra chất lượng 3 điểm.
            "yeu_cau_xuat","chi_tiet_yeu_cau","phieu_kiem_tra_cl","chi_tiet_kiem_tra");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM sys.columns c JOIN sys.tables t ON t.object_id=c.object_id WHERE t.schema_id=SCHEMA_ID('dbo') AND t.name NOT IN ('lich_su_cap_nhat_csdl','sysdiagrams')",Integer.class)).isEqualTo(192); // V18: +6 cột thanh toán
        assertThat(jdbc.queryForList("SELECT name FROM sys.columns WHERE object_id=OBJECT_ID('dbo.san_pham')",String.class)).contains("ma_san_pham","du_lieu_anh");
    }
    @Test
    void unifiedModelKeepsTrustedForeignKeysAndHistoricalMigrations() {
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM sys.foreign_keys",Integer.class)).isEqualTo(38);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM sys.foreign_keys WHERE is_disabled=1 OR is_not_trusted=1",Integer.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM sys.check_constraints WHERE is_disabled=1 OR is_not_trusted=1",Integer.class)).isZero();
        assertThat(jdbc.queryForList("SELECT version FROM dbo.lich_su_cap_nhat_csdl WHERE success=1",String.class)).contains("12","13","14","15","16","17","18");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM sys.views WHERE name IN ('v_cong_no_phieu_nhap','v_doanh_thu_phieu_xuat')",Integer.class)).isZero();
    }
}
