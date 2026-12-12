package vn.edu.hcmunre.inventory.request;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.edu.hcmunre.inventory.common.*;
import vn.edu.hcmunre.inventory.inventory.StockRepository;

@Repository
public class RequestRepository {
    private static final String FROM=" FROM yeu_cau_xuat y JOIN kho w ON w.kho_id=y.kho_id JOIN doi_tac c ON c.doi_tac_id=y.doi_tac_id AND c.loai_doi_tac=y.loai_doi_tac"
        +" JOIN nguoi_dung a ON a.nguoi_dung_id=y.nguoi_tao LEFT JOIN nguoi_dung ap ON ap.nguoi_dung_id=y.nguoi_duyet LEFT JOIN nguoi_dung cl ON cl.nguoi_dung_id=y.nguoi_dong"
        +" LEFT JOIN nguoi_dung pay ON pay.nguoi_dung_id=y.nguoi_xac_nhan_thanh_toan ";
    private static final String COLUMNS="y.*,w.ten_kho,c.ma_doi_tac AS customer_code,c.ten_doi_tac AS customer_name,a.ten_hien_thi AS creator_name,ap.ten_hien_thi AS approver_name,cl.ten_hien_thi AS closer_name,pay.ten_hien_thi AS payer_confirm_name,"
        +"CASE WHEN EXISTS(SELECT 1 FROM chi_tiet_yeu_cau ct WHERE ct.yeu_cau_id=y.yeu_cau_id AND (ct.so_luong_duyet<ct.so_luong_yeu_cau OR ct.so_luong_thuc_xuat<ct.so_luong_duyet)) THEN 1 ELSE 0 END AS shortage,"
        +"(SELECT COUNT(*) FROM chi_tiet_yeu_cau ct WHERE ct.yeu_cau_id=y.yeu_cau_id) AS line_count";
    private static final List<String> HOLDING=List.of("DA_DUYET","DANG_SOAN");
    private final JdbcTemplate jdbc;
    public RequestRepository(JdbcTemplate jdbc) {this.jdbc=jdbc;}
    private static LocalDateTime utc(Instant time) {return LocalDateTime.ofInstant(time,ZoneOffset.UTC);}

    public Map<String,Object> header(long id,boolean lock) {
        if(lock&&jdbc.queryForList("SELECT yeu_cau_id FROM yeu_cau_xuat WITH(UPDLOCK,ROWLOCK) WHERE yeu_cau_id=?",Long.class,id).isEmpty()) throw ApiException.notFound();
        var rows=jdbc.queryForList("SELECT "+COLUMNS+FROM+"WHERE y.yeu_cau_id=?",id);
        if(rows.isEmpty()) throw ApiException.notFound();return rows.getFirst();
    }
    public PageResponse<Map<String,Object>> list(long warehouse,String status,String search,int page,int size) {
        String filter="WHERE y.kho_id=?";var args=new ArrayList<Object>(List.of(warehouse));
        if(status!=null&&!status.isBlank()){filter+=" AND y.trang_thai=?";args.add(status);}
        if(search!=null&&!search.isBlank()){filter+=" AND (y.ma_yeu_cau LIKE ? ESCAPE '~' OR c.ma_doi_tac LIKE ? ESCAPE '~' OR c.ten_doi_tac LIKE ? ESCAPE '~')";String term="%"+search.strip().replace("~","~~").replace("%","~%").replace("_","~_").replace("[","~[")+"%";args.addAll(List.of(term,term,term));}
        long total=jdbc.queryForObject("SELECT COUNT_BIG(*)"+FROM+filter,Long.class,args.toArray());
        var query=new ArrayList<>(args);query.add(page*size);query.add(size);
        return new PageResponse<>(jdbc.queryForList("SELECT "+COLUMNS+FROM+filter+" ORDER BY y.yeu_cau_id DESC OFFSET ? ROWS FETCH NEXT ? ROWS ONLY",query.toArray()),page,size,total,(int)((total+size-1)/size));
    }
    public long create(String code,long warehouse,long customer,LocalDate desired,String address,String note,long user) {
        return jdbc.queryForObject("INSERT INTO yeu_cau_xuat(ma_yeu_cau,kho_id,doi_tac_id,loai_doi_tac,ngay_muon_nhan,dia_chi_giao,ghi_chu,nguoi_tao) OUTPUT INSERTED.yeu_cau_id VALUES (?,?,?,'KH',?,?,?,?)",
            Long.class,code,warehouse,customer,java.sql.Date.valueOf(desired),address,note,user);
    }
    public void addLine(long request,long product,BigDecimal quantity,RequestDtos.Line line) {
        jdbc.update("INSERT INTO chi_tiet_yeu_cau(yeu_cau_id,san_pham_id,so_luong_yeu_cau,hang_yeu_cau,han_dung_con_lai_toi_thieu,do_chin,quy_cach_dong_goi,yeu_cau_khac) VALUES (?,?,?,?,?,?,?,?)",
            request,product,quantity,line.grade(),line.minShelfLifeDays(),blank(line.ripeness()),blank(line.packaging()),blank(line.otherRequirements()));
    }
    public List<Map<String,Object>> lines(long request) {
        return jdbc.queryForList("SELECT ct.*,"+StockRepository.PRODUCT_COLUMNS+",p.nguyen_tac_xuat FROM chi_tiet_yeu_cau ct JOIN san_pham p ON p.san_pham_id=ct.san_pham_id JOIN don_vi_tinh u ON u.don_vi_id=p.don_vi_id WHERE ct.yeu_cau_id=? ORDER BY ct.chi_tiet_yeu_cau_id",request);
    }
    /** Tổng số lượng đang giữ cho các đơn khác đã duyệt nhưng chưa xuất (cùng kho, cùng sản phẩm). */
    public BigDecimal held(long warehouse,long product,long exceptRequest) {
        return jdbc.queryForObject("SELECT COALESCE(SUM(ct.so_luong_duyet),0) FROM chi_tiet_yeu_cau ct JOIN yeu_cau_xuat y ON y.yeu_cau_id=ct.yeu_cau_id WHERE y.kho_id=? AND ct.san_pham_id=? AND y.yeu_cau_id<>? AND y.trang_thai IN ('DA_DUYET','DANG_SOAN')",
            BigDecimal.class,warehouse,product,exceptRequest);
    }
    public Map<String,Object> lastCheck(long lot) {
        var rows=jdbc.queryForList("SELECT TOP (1) q.ma_phieu_kiem_tra,q.loai_kiem_tra,q.ket_qua,q.yeu_cau_id,q.thoi_diem_kiem_tra FROM phieu_kiem_tra_cl q WHERE q.lo_hang_id=? ORDER BY q.phieu_kiem_tra_id DESC",lot);
        return rows.isEmpty()?null:rows.getFirst();
    }
    public void approve(long id,long user,Instant time,String note) {
        jdbc.update("UPDATE yeu_cau_xuat SET trang_thai='DA_DUYET',nguoi_duyet=?,thoi_diem_duyet=?,ghi_chu_duyet=?,phien_ban=phien_ban+1 WHERE yeu_cau_id=? AND trang_thai='CHO_DUYET'",user,utc(time),blank(note),id);
    }
    public void approveLine(long line,long request,BigDecimal quantity) {
        if(jdbc.update("UPDATE chi_tiet_yeu_cau SET so_luong_duyet=? WHERE chi_tiet_yeu_cau_id=? AND yeu_cau_id=?",quantity,line,request)!=1) throw ApiException.invalid("Dòng yêu cầu không thuộc đơn này.");
    }
    public void reject(long id,long user,Instant time,String reason) {
        jdbc.update("UPDATE yeu_cau_xuat SET trang_thai='TU_CHOI',ly_do_tu_choi=?,nguoi_dong=?,thoi_diem_dong=?,phien_ban=phien_ban+1 WHERE yeu_cau_id=? AND trang_thai='CHO_DUYET'",reason,user,utc(time),id);
    }
    public void cancel(long id,long user,Instant time,String reason) {
        jdbc.update("UPDATE yeu_cau_xuat SET trang_thai='DA_HUY',ly_do_huy=?,nguoi_dong=?,thoi_diem_dong=?,phien_ban=phien_ban+1 WHERE yeu_cau_id=? AND trang_thai IN ('CHO_DUYET','DA_DUYET')",reason,user,utc(time),id);
    }
    public void complete(long id,long user,Instant time) {
        jdbc.update("UPDATE yeu_cau_xuat SET trang_thai='HOAN_TAT',nguoi_dong=?,thoi_diem_dong=?,phien_ban=phien_ban+1 WHERE yeu_cau_id=? AND trang_thai='DA_XUAT'",user,utc(time),id);
    }
    public void confirmPayment(long id,BigDecimal amount,String method,String note,long user,Instant time) {
        if(jdbc.update("UPDATE yeu_cau_xuat SET trang_thai_thanh_toan='DA_TT',so_tien_thanh_toan=?,hinh_thuc_thanh_toan=?,ghi_chu_thanh_toan=?,nguoi_xac_nhan_thanh_toan=?,thoi_diem_thanh_toan=?,phien_ban=phien_ban+1"
            +" WHERE yeu_cau_id=? AND trang_thai_thanh_toan='CHUA_TT' AND trang_thai IN ('DA_DUYET','DANG_SOAN','DA_XUAT','HOAN_TAT')",amount,method,note,user,utc(time),id)!=1)
            throw vn.edu.hcmunre.inventory.inventory.StockSupport.conflict("PAYMENT_STATE","Đơn đã được xác nhận thanh toán hoặc chưa ở trạng thái cho phép.");
    }
    public List<Map<String,Object>> issues(long request) {
        return jdbc.queryForList("SELECT d.phieu_id,d.ma_phieu,d.trang_thai,d.da_huy,d.che_do_phan_bo,d.thoi_diem_tao,d.thoi_diem_ghi_so,g.ten_hien_thi AS poster_name FROM phieu_kho d LEFT JOIN nguoi_dung g ON g.nguoi_dung_id=d.nguoi_ghi_so WHERE d.yeu_cau_id=? AND d.loai_phieu='XUAT' ORDER BY d.phieu_id DESC",request);
    }
    /** Truy xuất nguồn gốc: lô đã giao cho đơn này, phiếu nhập và nhà cung cấp của từng lô. */
    public List<Map<String,Object>> trace(long request) {
        return jdbc.queryForList("SELECT "+StockRepository.PRODUCT_COLUMNS+",d.ma_phieu AS issue_code,lo.lo_hang_id,lo.ma_lo,lo.ma_lo_nha_cung_cap,lo.han_su_dung,lo.hang_chat_luong,-a.chenh_lech_so_luong AS so_luong,"
            +"rd.ma_phieu AS receipt_code,rd.thoi_diem_ghi_so AS received_at,sup.ma_doi_tac AS supplier_code,sup.ten_doi_tac AS supplier_name"
            +" FROM phieu_kho d JOIN chi_tiet_phieu_kho il ON il.phieu_id=d.phieu_id AND il.loai_phieu='XUAT' JOIN nhat_ky_kho a ON a.chi_tiet_id=il.chi_tiet_id AND a.loai_ban_ghi='XUAT' AND a.da_ghi_so=1"
            +" JOIN lo_hang lo ON lo.lo_hang_id=a.lo_hang_id JOIN san_pham p ON p.san_pham_id=lo.san_pham_id JOIN don_vi_tinh u ON u.don_vi_id=p.don_vi_id"
            +" JOIN chi_tiet_phieu_kho rl ON rl.lo_hang_id=lo.lo_hang_id AND rl.loai_phieu='NHAP' JOIN phieu_kho rd ON rd.phieu_id=rl.phieu_id JOIN doi_tac sup ON sup.doi_tac_id=rd.doi_tac_id"
            +" WHERE d.yeu_cau_id=? AND d.trang_thai='POSTED' ORDER BY a.nhat_ky_id",request);
    }
    public List<Map<String,Object>> checksOf(long lot) {
        return jdbc.queryForList("SELECT q.phieu_kiem_tra_id,q.ma_phieu_kiem_tra,q.loai_kiem_tra,q.ket_qua,q.hang_ket_luan,q.xu_ly_khong_dat,q.thoi_diem_kiem_tra,a.ten_hien_thi FROM phieu_kiem_tra_cl q JOIN nguoi_dung a ON a.nguoi_dung_id=q.nguoi_kiem_tra WHERE q.lo_hang_id=? ORDER BY q.phieu_kiem_tra_id",lot);
    }
    static List<String> holdingStates() {return HOLDING;}
    static String blank(String value) {return value==null||value.isBlank()?null:value.strip();}
}
