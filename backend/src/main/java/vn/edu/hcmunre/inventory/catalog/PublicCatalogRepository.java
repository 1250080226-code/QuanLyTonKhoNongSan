package vn.edu.hcmunre.inventory.catalog;

import java.util.Locale;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.stereotype.Repository;
import vn.edu.hcmunre.inventory.common.*;

@Repository
public class PublicCatalogRepository {
    private static final String VISIBLE = """
            FROM san_pham p JOIN nhom_hang c ON c.nhom_hang_id=p.nhom_hang_id
            JOIN don_vi_tinh u ON u.don_vi_id=p.don_vi_id
            WHERE p.cong_khai=1 AND p.dang_hoat_dong=1 AND c.dang_hoat_dong=1 AND u.dang_hoat_dong=1
            """;
    private static final String COLUMNS = """
            SELECT p.san_pham_id,p.ma_san_pham,p.ten_san_pham,p.nhom_hang_id,c.ten_nhom_hang,u.ma_don_vi,
            p.mo_ta_cong_khai,p.quy_cach_dong_goi,p.tieu_chuan_chat_luong,p.co_anh,p.phien_ban_anh,p.nhiet_do_bao_quan_toi_thieu,p.nhiet_do_bao_quan_toi_da,
            p.che_do_mua_vu,p.ghi_chu_mua_vu,
            (SELECT STRING_AGG(CONVERT(varchar(2),sm.thang),',') FROM thang_mua_vu_san_pham sm WHERE sm.san_pham_id=p.san_pham_id) AS season_months
            """;
    private static final String CATEGORIES = """
            FROM nhom_hang c WHERE c.dang_hoat_dong=1 AND EXISTS
            (SELECT 1 FROM san_pham p JOIN don_vi_tinh u ON u.don_vi_id=p.don_vi_id
             WHERE p.nhom_hang_id=c.nhom_hang_id AND p.cong_khai=1 AND p.dang_hoat_dong=1 AND u.dang_hoat_dong=1)
            """;
    private final NamedParameterJdbcTemplate jdbc;
    public PublicCatalogRepository(NamedParameterJdbcTemplate jdbc) { this.jdbc=jdbc; }

    public PageResponse<PublicCatalogDtos.Product> products(String search, Long category, int page, int size) {
        var params = new MapSqlParameterSource().addValue("offset", Math.multiplyExact(page,size)).addValue("size",size);
        String where = VISIBLE;
        if (!search.isEmpty()) {
            where += " AND (LOWER(p.ma_san_pham) LIKE :search ESCAPE '!' OR LOWER(p.ten_san_pham) LIKE :search ESCAPE '!')";
            params.addValue("search", "%" + search.toLowerCase(Locale.ROOT).replace("!","!!").replace("%","!%").replace("_","!_").replace("[","![") + "%");
        }
        if (category != null) { where += " AND p.nhom_hang_id=:category"; params.addValue("category",category); }
        long total = jdbc.queryForObject("SELECT COUNT_BIG(*) " + where, params, Long.class);
        var rows = jdbc.query(COLUMNS + where + " ORDER BY p.ma_san_pham,p.san_pham_id OFFSET :offset ROWS FETCH NEXT :size ROWS ONLY", params,
                PublicCatalogRepository::productRow);
        return new PageResponse<>(rows,page,size,total,(int)((total+size-1)/size));
    }

    public PublicCatalogDtos.Product product(long id) {
        // Reuse exactly the public projection and visibility predicate, never CatalogService.view().
        var rows = jdbc.query(COLUMNS + VISIBLE + " AND p.san_pham_id=:id", new MapSqlParameterSource("id",id),
                PublicCatalogRepository::productRow);
        if (rows.isEmpty()) throw ApiException.notFound();
        return rows.getFirst();
    }

    private static PublicCatalogDtos.Product productRow(java.sql.ResultSet r, int row) throws java.sql.SQLException {
        String months = r.getString("season_months");
        var monthList = months == null ? java.util.List.<Integer>of()
                : java.util.Arrays.stream(months.split(",")).map(Integer::valueOf).sorted().toList();
        return new PublicCatalogDtos.Product(r.getString("san_pham_id"),r.getString("ma_san_pham"),r.getString("ten_san_pham"),
                r.getString("nhom_hang_id"),r.getString("ten_nhom_hang"),r.getString("ma_don_vi"),r.getString("mo_ta_cong_khai"),
                r.getString("quy_cach_dong_goi"),r.getString("tieu_chuan_chat_luong"),r.getBoolean("co_anh"),r.getString("phien_ban_anh"),
                r.getString("nhiet_do_bao_quan_toi_thieu"),r.getString("nhiet_do_bao_quan_toi_da"),
                r.getString("che_do_mua_vu"),monthList,r.getString("ghi_chu_mua_vu"));
    }

    public byte[] image(long id) {
        // Join publication in the image query so guessing an internal image ID cannot bypass it.
        var rows = jdbc.query("SELECT p.du_lieu_anh "
                + VISIBLE + " AND p.san_pham_id=:id AND p.co_anh=1 AND p.du_lieu_anh IS NOT NULL", new MapSqlParameterSource("id",id), (r,n)->r.getBytes("du_lieu_anh"));
        if (rows.isEmpty() || rows.getFirst()==null) throw ApiException.notFound();
        return rows.getFirst();
    }

    public PageResponse<PublicCatalogDtos.Category> categories(int page, int size) {
        var params = new MapSqlParameterSource().addValue("offset",Math.multiplyExact(page,size)).addValue("size",size);
        long total = jdbc.queryForObject("SELECT COUNT_BIG(*) " + CATEGORIES, params, Long.class);
        var rows = jdbc.query("SELECT c.nhom_hang_id,c.ten_nhom_hang " + CATEGORIES
                + " ORDER BY c.ma_nhom_hang,c.nhom_hang_id OFFSET :offset ROWS FETCH NEXT :size ROWS ONLY",params,
                (r,n)->new PublicCatalogDtos.Category(r.getString(1),r.getString(2)));
        return new PageResponse<>(rows,page,size,total,(int)((total+size-1)/size));
    }
}
