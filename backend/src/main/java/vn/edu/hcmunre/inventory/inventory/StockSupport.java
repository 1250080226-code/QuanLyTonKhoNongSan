package vn.edu.hcmunre.inventory.inventory;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import vn.edu.hcmunre.inventory.auth.*;
import vn.edu.hcmunre.inventory.common.*;
import static vn.edu.hcmunre.inventory.inventory.StockViews.*;

@Component
public class StockSupport {
    private final StockRepository stock;
    private final Clock clock;
    public StockSupport(StockRepository stock, Clock clock) { this.stock=stock; this.clock=clock; }
    public static LocalDate businessDate(Instant instant) { return instant.atZone(ZoneId.of("Asia/Ho_Chi_Minh")).toLocalDate(); }
    public LocalDate today() { return businessDate(now()); }
    public Instant now() { return clock.instant(); }
    public SessionUser access(SessionUser user, long warehouse) {
        var current = stock.current(user);
        if (!current.canAccess(warehouse)) throw ApiException.forbidden();
        stock.warehouse(warehouse);
        return current;
    }
    public void activeWarehouse(long warehouse) { active(stock.warehouse(warehouse),"dang_hoat_dong"); }
    public Map<String,Object> activeProduct(long id) {
        var product = stock.product(id);
        for (String field : List.of("dang_hoat_dong","unit_active","category_active")) active(product,field);
        return product;
    }
    public void location(long id, long warehouse) {
        var location = stock.location(id);
        if (number(location,"kho_id") != warehouse) throw ApiException.invalid("Vị trí không thuộc kho của phiếu.");
        active(location,"dang_hoat_dong");
    }
    private void active(Map<String,Object> row, String field) {
        if (!Boolean.TRUE.equals(row.get(field))) throw ApiException.invalid("Kho, vị trí hoặc danh mục đã ngừng hoạt động.");
    }
    public static boolean manager(SessionUser user) { return user.isAdmin() || user.roles().contains(RoleCode.ROLE_WAREHOUSE_MANAGER); }
    public static void requireManager(SessionUser user) { if (!manager(user)) throw ApiException.forbidden(); }
    public static long identifier(String value) {
        long id = version(value);
        if (id < 1) throw ApiException.invalid("Mã định danh không hợp lệ.");
        return id;
    }
    public static long version(String value) {
        if (value == null || !value.matches("[0-9]{1,19}")) throw ApiException.invalid("Phiên bản hoặc mã định danh không hợp lệ.");
        try { return Long.parseLong(value); } catch (NumberFormatException ex) { throw ApiException.invalid("Mã định danh không hợp lệ."); }
    }
    public static BigDecimal decimal(String value, int places, boolean zero) {
        if (value == null || !value.matches("[0-9]{1,16}(\\.[0-9]{1,3})?")) throw ApiException.invalid("Số lượng/đơn giá phải là chuỗi số thập phân không âm hợp lệ.");
        var result = new BigDecimal(value);
        if ((!zero && result.signum() == 0) || result.stripTrailingZeros().scale() > places) throw ApiException.invalid("Số lượng/đơn giá không đúng độ chính xác hoặc phải lớn hơn 0.");
        return result;
    }
    public static void expected(Map<String,Object> header, String version) {
        if (number(header,"phien_ban") != version(version)) throw conflict("VERSION_CONFLICT","Phiếu đã thay đổi. Hãy tải lại trước khi sửa hoặc ghi sổ.");
    }
    public static void draft(Map<String,Object> header, SessionUser user, String version) {
        if (!manager(user) && number(header,"nguoi_tao") != user.id()) throw ApiException.forbidden();
        if (!"DRAFT".equals(header.get("trang_thai")) || Boolean.TRUE.equals(header.get("da_huy"))) throw conflict("DOCUMENT_FINALIZED","Chỉ được sửa hoặc ghi sổ phiếu nháp chưa hủy.");
        expected(header,version);
    }
    public static ApiException conflict(String code, String message) { return new ApiException(HttpStatus.CONFLICT,code,message); }
    public static String code(String prefix) { return prefix + UUID.randomUUID().toString().replace("-",""); }
    public static void pagination(int page, int size) { PageResponse.validate(page,size); if (page > Integer.MAX_VALUE/size) throw ApiException.invalid("Trang không hợp lệ."); }
}
