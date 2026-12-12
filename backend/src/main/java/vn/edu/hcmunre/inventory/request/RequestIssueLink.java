package vn.edu.hcmunre.inventory.request;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.edu.hcmunre.inventory.common.ApiException;
import vn.edu.hcmunre.inventory.inventory.StockSupport;
import static vn.edu.hcmunre.inventory.inventory.StockViews.*;

/**
 * Ràng buộc bổ sung cho phiếu xuất được lập từ yêu cầu của khách hàng.
 * Phiếu xuất trực tiếp (yeu_cau_id NULL) không đi qua lớp này nên giữ nguyên hành vi cũ.
 */
@Repository
public class RequestIssueLink {
    /** Yêu cầu chất lượng của một dòng: hạng cần giao và số ngày hạn dùng còn lại tối thiểu. */
    public record Criteria(String grade,Integer minShelfDays) {
        public boolean accepts(Map<String,Object> lot,LocalDate today) {
            if(grade!=null&&!grade.equals(lot.get("hang_chat_luong"))) return false;
            return minShelfDays==null||!date(lot,"han_su_dung").isBefore(today.plusDays(minShelfDays));
        }
    }
    private final JdbcTemplate jdbc;
    public RequestIssueLink(JdbcTemplate jdbc) {this.jdbc=jdbc;}

    public static Long requestOf(Map<String,Object> issueHeader) {
        Object value=issueHeader.get("yeu_cau_id");return value==null?null:((Number)value).longValue();
    }
    public Map<Long,Criteria> criteria(long request) {
        var result=new LinkedHashMap<Long,Criteria>();
        for(var row:jdbc.queryForList("SELECT san_pham_id,hang_yeu_cau,han_dung_con_lai_toi_thieu FROM chi_tiet_yeu_cau WHERE yeu_cau_id=?",request))
            result.put(number(row,"san_pham_id"),new Criteria((String)row.get("hang_yeu_cau"),row.get("han_dung_con_lai_toi_thieu")==null?null:((Number)row.get("han_dung_con_lai_toi_thieu")).intValue()));
        return result;
    }
    /**
     * Số lượng đang giữ cho các đơn đã duyệt chưa xuất (Đã duyệt / Đang soạn) của sản phẩm trong kho.
     * exceptRequest: bỏ qua phần giữ của chính đơn đang xuất (NULL với phiếu xuất trực tiếp).
     */
    public BigDecimal held(long warehouse,long product,Long exceptRequest) {
        String sql="SELECT COALESCE(SUM(ct.so_luong_duyet),0) FROM chi_tiet_yeu_cau ct JOIN yeu_cau_xuat y ON y.yeu_cau_id=ct.yeu_cau_id"
            +" WHERE y.kho_id=? AND ct.san_pham_id=? AND y.trang_thai IN ('DA_DUYET','DANG_SOAN')";
        return exceptRequest==null?jdbc.queryForObject(sql,BigDecimal.class,warehouse,product)
            :jdbc.queryForObject(sql+" AND y.yeu_cau_id<>?",BigDecimal.class,warehouse,product,exceptRequest);
    }
    public void attach(long issue,long request) {
        jdbc.update("UPDATE phieu_kho SET yeu_cau_id=? WHERE phieu_id=? AND loai_phieu='XUAT'",request,issue);
        if(jdbc.update("UPDATE yeu_cau_xuat SET trang_thai='DANG_SOAN',phien_ban=phien_ban+1 WHERE yeu_cau_id=? AND trang_thai='DA_DUYET'",request)!=1)
            throw StockSupport.conflict("REQUEST_STATE","Yêu cầu không còn ở trạng thái Đã duyệt.");
    }
    /** Lô đã được kiểm tra lúc xuất cho đúng yêu cầu này và lần kiểm tra mới nhất của lô là Đạt. */
    public boolean passedExportCheck(long lot,long request) {
        var rows=jdbc.queryForList("SELECT TOP (1) loai_kiem_tra,yeu_cau_id,ket_qua FROM phieu_kiem_tra_cl WHERE lo_hang_id=? ORDER BY phieu_kiem_tra_id DESC",lot);
        if(rows.isEmpty()) return false;
        var last=rows.getFirst();
        return "XUAT".equals(last.get("loai_kiem_tra"))&&"DAT".equals(last.get("ket_qua"))&&last.get("yeu_cau_id")!=null&&number(last,"yeu_cau_id")==request;
    }
    /** Chặn ghi sổ nếu đơn không còn hợp lệ hoặc có lô chưa có phiếu kiểm tra xuất đạt. */
    public void beforePost(long request,Collection<Long> lots) {
        var state=jdbc.queryForList("SELECT trang_thai FROM yeu_cau_xuat WITH(UPDLOCK,ROWLOCK) WHERE yeu_cau_id=?",String.class,request);
        if(state.isEmpty()||!"DANG_SOAN".equals(state.getFirst())) throw StockSupport.conflict("REQUEST_STATE","Yêu cầu xuất không còn ở trạng thái Đang soạn hàng.");
        var missing=new ArrayList<String>();
        for(long lot:new TreeSet<>(lots)) if(!passedExportCheck(lot,request)) missing.add(jdbc.queryForObject("SELECT ma_lo FROM lo_hang WHERE lo_hang_id=?",String.class,lot));
        if(!missing.isEmpty()) throw StockSupport.conflict("QUALITY_CHECK_REQUIRED","Chưa có phiếu kiểm tra chất lượng lúc xuất đạt cho lô: "+String.join(", ",missing)+". Kiểm tra các lô này trước khi ghi sổ.");
    }
    public void afterPost(long request,long issue) {
        jdbc.update("UPDATE ct SET so_luong_thuc_xuat=(SELECT COALESCE(SUM(-a.chenh_lech_so_luong),0) FROM chi_tiet_phieu_kho l JOIN nhat_ky_kho a ON a.chi_tiet_id=l.chi_tiet_id AND a.loai_ban_ghi='XUAT' AND a.da_ghi_so=1 WHERE l.phieu_id=? AND l.loai_phieu='XUAT' AND l.san_pham_id=ct.san_pham_id) FROM chi_tiet_yeu_cau ct WHERE ct.yeu_cau_id=?",issue,request);
        if(jdbc.update("UPDATE yeu_cau_xuat SET trang_thai='DA_XUAT',phien_ban=phien_ban+1 WHERE yeu_cau_id=? AND trang_thai='DANG_SOAN'",request)!=1)
            throw StockSupport.conflict("REQUEST_STATE","Yêu cầu xuất đã thay đổi trạng thái.");
    }
    /** Hủy phiếu nháp lập từ yêu cầu: đơn quay về Đã duyệt, phần giữ hàng vẫn còn hiệu lực. */
    public void afterCancel(long request) {
        jdbc.update("UPDATE yeu_cau_xuat SET trang_thai='DA_DUYET',phien_ban=phien_ban+1 WHERE yeu_cau_id=? AND trang_thai='DANG_SOAN'",request);
    }
    public static ApiException notEditable() {
        return StockSupport.conflict("REQUEST_ISSUE_LOCKED","Phiếu xuất lập từ yêu cầu khách hàng không sửa trực tiếp. Hủy phiếu nháp rồi lập lại từ yêu cầu.");
    }
}
