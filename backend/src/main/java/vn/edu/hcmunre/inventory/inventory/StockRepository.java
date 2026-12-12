package vn.edu.hcmunre.inventory.inventory;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.edu.hcmunre.inventory.auth.*;
import vn.edu.hcmunre.inventory.common.*;
import static vn.edu.hcmunre.inventory.inventory.StockViews.*;

@Repository
public class StockRepository {
    public static final String PRODUCT_COLUMNS = "p.san_pham_id,p.ma_san_pham,p.ten_san_pham,p.co_anh,p.phien_ban_anh,u.ma_don_vi,u.so_chu_so_thap_phan";
    public static final String BALANCE_FROM = " FROM ton_kho b JOIN lo_hang l ON l.lo_hang_id=b.lo_hang_id JOIN vi_tri_kho s ON s.vi_tri_id=b.vi_tri_id JOIN kho w ON w.kho_id=s.kho_id JOIN san_pham p ON p.san_pham_id=l.san_pham_id JOIN don_vi_tinh u ON u.don_vi_id=p.don_vi_id JOIN nhom_hang c ON c.nhom_hang_id=p.nhom_hang_id JOIN chi_tiet_phieu_kho rl ON rl.lo_hang_id=l.lo_hang_id AND rl.loai_phieu='NHAP' JOIN phieu_kho r ON r.phieu_id=rl.phieu_id AND r.loai_phieu='NHAP' ";
    public static final String ELIGIBLE = "l.trang_thai_chat_luong='AVAILABLE' AND l.han_su_dung>=? AND s.dang_hoat_dong=1 AND w.dang_hoat_dong=1 AND p.dang_hoat_dong=1 AND u.dang_hoat_dong=1 AND c.dang_hoat_dong=1 AND b.so_luong_ton>0 AND r.trang_thai='POSTED'";
    private final JdbcTemplate jdbc;
    public StockRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }
    public Map<String,Object> warehouse(long id) { return one("SELECT * FROM kho WHERE kho_id=?", id); }
    public Map<String,Object> product(long id) { return one("SELECT p.san_pham_id,p.ma_san_pham,p.ten_san_pham,p.co_anh,p.phien_ban_anh,p.nguyen_tac_xuat,p.dang_hoat_dong,u.ma_don_vi,u.so_chu_so_thap_phan,u.dang_hoat_dong AS unit_active,c.dang_hoat_dong AS category_active FROM san_pham p JOIN don_vi_tinh u ON u.don_vi_id=p.don_vi_id JOIN nhom_hang c ON c.nhom_hang_id=p.nhom_hang_id WHERE p.san_pham_id=?", id); }
    public Map<String,Object> location(long id) { return one("SELECT * FROM vi_tri_kho WHERE vi_tri_id=?", id); }
    public void partner(boolean supplier, long id) {
        var row=one("SELECT dang_hoat_dong FROM doi_tac WHERE doi_tac_id=? AND loai_doi_tac=?",id,supplier?"NCC":"KH");
        if (!Boolean.TRUE.equals(row.get("dang_hoat_dong"))) throw ApiException.invalid("Đối tác đã ngừng hoạt động.");
    }
    public SessionUser current(SessionUser principal) {
        var rows = jdbc.queryForList("SELECT dang_hoat_dong,phien_ban_dang_nhap FROM nguoi_dung WITH (HOLDLOCK) WHERE nguoi_dung_id=?", principal.id());
        if (rows.isEmpty() || !Boolean.TRUE.equals(rows.getFirst().get("dang_hoat_dong")) || number(rows.getFirst(),"phien_ban_dang_nhap") != principal.tokenVersion()) throw ApiException.unauthorized();
        Set<RoleCode> roles = new HashSet<>(jdbc.query("SELECT ma_vai_tro FROM nguoi_dung_vai_tro WHERE nguoi_dung_id=?", (r,i) -> RoleCode.valueOf(r.getString(1)), principal.id()));
        Set<Long> warehouses = new HashSet<>(jdbc.query("SELECT kho_id FROM nguoi_dung_kho WHERE nguoi_dung_id=?", (r,i) -> r.getLong(1), principal.id()));
        return new SessionUser(principal.id(), principal.username(), principal.displayName(), roles, warehouses, principal.tokenVersion());
    }
    public void receive(long lot, long location, BigDecimal quantity, long line, long user,java.time.Instant time) {
        jdbc.update("INSERT INTO ton_kho(lo_hang_id,vi_tri_id,so_luong_ton) VALUES (?,?,?)", lot, location, quantity);
        jdbc.update("INSERT INTO nhat_ky_kho(loai_ban_ghi,chi_tiet_id,loai_phieu,lo_hang_id,vi_tri_id,kho_id,chenh_lech_so_luong,da_ghi_so,nguoi_tao,thoi_diem_phat_sinh) SELECT 'NHAP',?,'NHAP',?,vi_tri_id,kho_id,?,1,?,? FROM vi_tri_kho WHERE vi_tri_id=?",line,lot,quantity,user,java.time.LocalDateTime.ofInstant(time,java.time.ZoneOffset.UTC),location);
    }
    public List<Map<String,Object>> candidates(long warehouse,long product,LocalDate today) {
        return jdbc.queryForList("SELECT "+PRODUCT_COLUMNS+",b.*,l.ma_lo,l.han_su_dung,l.trang_thai_chat_luong,l.hang_chat_luong,s.ma_vi_tri,rl.don_gia_nhap,r.thoi_diem_ghi_so,CASE WHEN "+ELIGIBLE+" THEN 1 ELSE 0 END AS eligible"+BALANCE_FROM+" WHERE s.kho_id=? AND p.san_pham_id=? ORDER BY l.han_su_dung,r.thoi_diem_ghi_so,l.lo_hang_id,b.vi_tri_id",java.sql.Date.valueOf(today),warehouse,product);
    }
    public List<Map<String,Object>> snapshot(long warehouse,Long product,Long location) {
        String filter=" WHERE s.kho_id=? AND r.trang_thai='POSTED'";var args=new ArrayList<Object>(List.of(warehouse));
        if(product!=null){filter+=" AND p.san_pham_id=?";args.add(product);}if(location!=null){filter+=" AND b.vi_tri_id=?";args.add(location);}
        return jdbc.queryForList("SELECT TOP (1001) "+PRODUCT_COLUMNS+",b.*,l.ma_lo,l.han_su_dung,s.ma_vi_tri,rl.don_gia_nhap"+BALANCE_FROM+filter+" ORDER BY p.san_pham_id,l.lo_hang_id,b.vi_tri_id",args.toArray());
    }
    public List<Long> productsAt(long warehouse) {
        return jdbc.queryForList("SELECT DISTINCT l.san_pham_id FROM ton_kho b JOIN lo_hang l ON l.lo_hang_id=b.lo_hang_id JOIN vi_tri_kho s ON s.vi_tri_id=b.vi_tri_id WHERE s.kho_id=?",Long.class,warehouse);
    }
    public void change(long lot,long location,BigDecimal delta,long expected,String source,long sourceId,long user,java.time.Instant time) {
        if(!Set.of("phan_bo_xuat_id","chi_tiet_kiem_ke_id").contains(source)) throw new IllegalArgumentException("Unknown source");
        int updated=jdbc.update("UPDATE ton_kho SET so_luong_ton=so_luong_ton+?,phien_ban=phien_ban+1 WHERE lo_hang_id=? AND vi_tri_id=? AND phien_ban=? AND so_luong_ton+?>=0",delta,lot,location,expected,delta);
        if(updated!=1) throw StockSupport.conflict("BALANCE_CHANGED","Tồn kho đã thay đổi hoặc không đủ. Hãy tải lại phân bổ.");
        var utc=java.time.LocalDateTime.ofInstant(time,java.time.ZoneOffset.UTC);
        if(source.equals("phan_bo_xuat_id")) {
            int posted=jdbc.update("UPDATE nhat_ky_kho SET da_ghi_so=1,nguoi_tao=?,thoi_diem_phat_sinh=? WHERE nhat_ky_id=? AND loai_ban_ghi='XUAT' AND da_ghi_so=0 AND lo_hang_id=? AND vi_tri_id=? AND chenh_lech_so_luong=? AND phien_ban_ton_da_xem=?",user,utc,sourceId,lot,location,delta,expected);
            if(posted!=1)throw StockSupport.conflict("ALLOCATION_CHANGED","Phân bổ xuất đã thay đổi. Hãy tải lại phiếu.");
        } else jdbc.update("INSERT INTO nhat_ky_kho(loai_ban_ghi,chi_tiet_id,loai_phieu,lo_hang_id,vi_tri_id,kho_id,chenh_lech_so_luong,da_ghi_so,nguoi_tao,thoi_diem_phat_sinh) SELECT 'KIEM_KE',?,'KIEM_KE',?,vi_tri_id,kho_id,?,1,?,? FROM vi_tri_kho WHERE vi_tri_id=?",sourceId,lot,delta,user,utc,location);
    }
    private Map<String,Object> one(String sql, Object... args) {
        var rows = jdbc.queryForList(sql, args);
        if (rows.isEmpty()) throw ApiException.notFound();
        return rows.getFirst();
    }
    public PageResponse<Map<String,Object>> balances(long warehouse, Long product, int page, int size, LocalDate today, boolean prices) {
        String filter = " WHERE s.kho_id=? AND r.trang_thai='POSTED'" + (product == null ? "" : " AND p.san_pham_id=?");
        List<Object> args = new ArrayList<>(List.of(warehouse)); if (product != null) args.add(product);
        long total = jdbc.queryForObject("SELECT COUNT_BIG(*)" + BALANCE_FROM + filter, Long.class, args.toArray());
        List<Object> query = new ArrayList<>(); query.add(java.sql.Date.valueOf(today)); query.addAll(args); query.add(page*size); query.add(size);
        var rows = jdbc.queryForList("SELECT " + PRODUCT_COLUMNS + ",l.ma_lo,l.han_su_dung,l.trang_thai_chat_luong,b.*,s.ma_vi_tri,rl.don_gia_nhap,CASE WHEN " + ELIGIBLE + " THEN 1 ELSE 0 END AS eligible" + BALANCE_FROM + filter + " ORDER BY p.ma_san_pham,l.han_su_dung,l.lo_hang_id,b.vi_tri_id OFFSET ? ROWS FETCH NEXT ? ROWS ONLY", query.toArray());
        var views = rows.stream().map(row -> {
            var view = map("product", StockViews.product(row), "lotId", id(row,"lo_hang_id"), "locationId", id(row,"vi_tri_id"), "locationCode", row.get("ma_vi_tri"),
                "batchCode", row.get("ma_lo"), "expiryDate", date(row,"han_su_dung").toString(), "qualityStatus", row.get("trang_thai_chat_luong"),
                "quantityOnHand", quantity(amount(row,"so_luong_ton")), "eligibleQuantity", number(row,"eligible") == 1 ? quantity(amount(row,"so_luong_ton")) : "0.000", "balanceVersion", id(row,"phien_ban"));
            if (prices) { view.put("unitCost", money(amount(row,"don_gia_nhap"))); view.put("value", money(amount(row,"don_gia_nhap").multiply(amount(row,"so_luong_ton")))); }
            return view;
        }).toList();
        return new PageResponse<>(views,page,size,total,(int)((total+size-1)/size));
    }
    public PageResponse<Map<String,Object>> movements(long warehouse,int page,int size) {
        String from=" FROM nhat_ky_kho m JOIN vi_tri_kho s ON s.vi_tri_id=m.vi_tri_id JOIN lo_hang l ON l.lo_hang_id=m.lo_hang_id JOIN san_pham p ON p.san_pham_id=l.san_pham_id JOIN don_vi_tinh u ON u.don_vi_id=p.don_vi_id JOIN nguoi_dung a ON a.nguoi_dung_id=m.nguoi_tao JOIN chi_tiet_phieu_kho cl ON cl.chi_tiet_id=m.chi_tiet_id JOIN phieu_kho d ON d.phieu_id=cl.phieu_id WHERE m.kho_id=? AND m.da_ghi_so=1 AND m.loai_ban_ghi<>'CHAT_LUONG'";
        long total=jdbc.queryForObject("SELECT COUNT_BIG(*)"+from,Long.class,warehouse);
        var rows=jdbc.queryForList("SELECT "+PRODUCT_COLUMNS+",m.*,s.ma_vi_tri,l.ma_lo,a.ten_hien_thi,d.ma_phieu AS source_code"+from+" ORDER BY m.nhat_ky_id DESC OFFSET ? ROWS FETCH NEXT ? ROWS ONLY",warehouse,page*size,size);
        var views=rows.stream().map(row->map("id",id(row,"nhat_ky_id"),"product",StockViews.product(row),"batchCode",row.get("ma_lo"),"locationCode",row.get("ma_vi_tri"),"quantityDelta",quantity(amount(row,"chenh_lech_so_luong")),"sourceCode",row.get("source_code"),"type",switch(row.get("loai_ban_ghi").toString()){case "NHAP"->"RECEIPT";case "XUAT"->"ISSUE";default->"STOCK_COUNT";},"occurredAt",time(row.get("thoi_diem_phat_sinh")),"createdByName",row.get("ten_hien_thi"))).toList();
        return new PageResponse<>(views,page,size,total,(int)((total+size-1)/size));
    }
}
