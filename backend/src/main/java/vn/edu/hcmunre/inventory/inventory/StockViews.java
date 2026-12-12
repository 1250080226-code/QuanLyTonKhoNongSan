package vn.edu.hcmunre.inventory.inventory;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;

public final class StockViews {
    private StockViews() {}
    public static Map<String,Object> map(Object... pairs) {
        Map<String,Object> result = new LinkedHashMap<>();
        for (int i=0; i<pairs.length; i+=2) result.put((String)pairs[i], pairs[i+1]);
        return result;
    }
    public static long number(Map<String,Object> row, String key) { return ((Number)row.get(key)).longValue(); }
    public static String id(Map<String,Object> row, String key) { return Long.toString(number(row, key)); }
    public static BigDecimal amount(Map<String,Object> row, String key) { return (BigDecimal)row.get(key); }
    public static String quantity(BigDecimal amount) { return amount.setScale(3).toPlainString(); }
    public static String money(BigDecimal amount) { return amount.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString(); }
    public static LocalDate date(Map<String,Object> row, String key) { return ((java.sql.Date)row.get(key)).toLocalDate(); }
    // DATETIME2 has no zone; every persisted business timestamp is UTC.
    public static String time(Object value) { return value == null ? null : ((Timestamp)value).toLocalDateTime().toInstant(ZoneOffset.UTC).toString(); }
    public static Map<String,Object> product(Map<String,Object> row) {
        return map("id", id(row,"san_pham_id"), "code", row.get("ma_san_pham"), "name", row.get("ten_san_pham"),
            "hasImage", row.get("co_anh"), "imageVersion", id(row,"phien_ban_anh"), "unitCode", row.get("ma_don_vi"));
    }
    public static Map<String,Object> header(Map<String,Object> row, String type) {
        return map("id", id(row,type+"_id"), "code", row.get("ma_"+type), "warehouseId", id(row,"kho_id"),
            "warehouseName", row.get("ten_kho"), "status", row.get("trang_thai"), "version", id(row,"phien_ban"),
            "note", row.get("ghi_chu"), "createdBy", id(row,"nguoi_tao"), "createdByName", row.get("creator_name"),
            "createdAt", time(row.get("thoi_diem_tao")), "postedAt", time(row.get("thoi_diem_ghi_so")),
            "isCancelled", Boolean.TRUE.equals(row.get("da_huy")), "cancelledAt", time(row.get("thoi_diem_huy")),
            "cancelledBy", row.get("nguoi_huy")==null?null:id(row,"nguoi_huy"));
    }
}
