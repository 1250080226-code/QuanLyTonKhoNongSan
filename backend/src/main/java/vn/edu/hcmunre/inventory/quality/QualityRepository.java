package vn.edu.hcmunre.inventory.quality;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.edu.hcmunre.inventory.common.*;
import vn.edu.hcmunre.inventory.inventory.StockRepository;

@Repository
public class QualityRepository {
    private static final String FROM=" FROM phieu_kiem_tra_cl q JOIN lo_hang l ON l.lo_hang_id=q.lo_hang_id JOIN san_pham p ON p.san_pham_id=l.san_pham_id JOIN don_vi_tinh u ON u.don_vi_id=p.don_vi_id"
        +" JOIN nguoi_dung a ON a.nguoi_dung_id=q.nguoi_kiem_tra LEFT JOIN yeu_cau_xuat y ON y.yeu_cau_id=q.yeu_cau_id ";
    private static final String COLUMNS="q.*,l.ma_lo,l.han_su_dung,"+StockRepository.PRODUCT_COLUMNS+",a.ten_hien_thi AS inspector_name,y.ma_yeu_cau";
    private final JdbcTemplate jdbc;
    public QualityRepository(JdbcTemplate jdbc) {this.jdbc=jdbc;}
    static LocalDateTime utc(Instant time) {return LocalDateTime.ofInstant(time,ZoneOffset.UTC);}

    public long create(String code,long lot,long warehouse,String type,Long request,String result,String grade,String action,BigDecimal sample,BigDecimal weighed,BigDecimal temperature,BigDecimal humidity,String note,long user,Instant time) {
        return jdbc.queryForObject("INSERT INTO phieu_kiem_tra_cl(ma_phieu_kiem_tra,lo_hang_id,kho_id,loai_kiem_tra,yeu_cau_id,ket_qua,hang_ket_luan,xu_ly_khong_dat,ty_le_mau,so_luong_can_lai,nhiet_do,do_am,ghi_chu,nguoi_kiem_tra,thoi_diem_kiem_tra) OUTPUT INSERTED.phieu_kiem_tra_id VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
            Long.class,code,lot,warehouse,type,request,result,grade,action,sample,weighed,temperature,humidity,note,user,utc(time));
    }
    public void criterion(long check,String code,String value,boolean passed) {
        jdbc.update("INSERT INTO chi_tiet_kiem_tra(phieu_kiem_tra_id,tieu_chi,gia_tri_do,dat) VALUES (?,?,?,?)",check,code,value,passed);
    }
    public void markLot(long lot,String grade,Instant time) {
        jdbc.update("UPDATE lo_hang SET hang_chat_luong=?,thoi_diem_kiem_tra_gan_nhat=?,phien_ban=phien_ban+1 WHERE lo_hang_id=?",grade,utc(time),lot);
    }
    public Map<String,Object> get(long id) {
        var rows=jdbc.queryForList("SELECT "+COLUMNS+FROM+"WHERE q.phieu_kiem_tra_id=?",id);
        if(rows.isEmpty()) throw ApiException.notFound();return rows.getFirst();
    }
    public List<Map<String,Object>> criteria(long check) {
        return jdbc.queryForList("SELECT tieu_chi,gia_tri_do,dat FROM chi_tiet_kiem_tra WHERE phieu_kiem_tra_id=? ORDER BY chi_tiet_kiem_tra_id",check);
    }
    public PageResponse<Map<String,Object>> list(long warehouse,Long lot,String type,String result,int page,int size) {
        String filter="WHERE q.kho_id=?";var args=new ArrayList<Object>(List.of(warehouse));
        if(lot!=null){filter+=" AND q.lo_hang_id=?";args.add(lot);}
        if(type!=null&&!type.isBlank()){filter+=" AND q.loai_kiem_tra=?";args.add(type);}
        if(result!=null&&!result.isBlank()){filter+=" AND q.ket_qua=?";args.add(result);}
        long total=jdbc.queryForObject("SELECT COUNT_BIG(*)"+FROM+filter,Long.class,args.toArray());
        var query=new ArrayList<>(args);query.add(page*size);query.add(size);
        return new PageResponse<>(jdbc.queryForList("SELECT "+COLUMNS+FROM+filter+" ORDER BY q.phieu_kiem_tra_id DESC OFFSET ? ROWS FETCH NEXT ? ROWS ONLY",query.toArray()),page,size,total,(int)((total+size-1)/size));
    }
    /** Yêu cầu xuất dùng cho kiểm tra lúc xuất: kho, trạng thái và các sản phẩm trong đơn. */
    public Map<String,Object> request(long id) {
        var rows=jdbc.queryForList("SELECT yeu_cau_id,ma_yeu_cau,kho_id,trang_thai FROM yeu_cau_xuat WHERE yeu_cau_id=?",id);
        if(rows.isEmpty()) throw ApiException.invalid("Không tìm thấy yêu cầu xuất.");return rows.getFirst();
    }
    public boolean requestHasProduct(long request,long product) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM chi_tiet_yeu_cau WHERE yeu_cau_id=? AND san_pham_id=?",Integer.class,request,product)>0;
    }
    /** Lô còn tồn (chưa hư hỏng) và mốc kiểm tra gần nhất để lập lịch kiểm tra định kỳ. */
    public List<Map<String,Object>> schedule(long warehouse) {
        return jdbc.queryForList("SELECT TOP (500) l.lo_hang_id,l.ma_lo,l.han_su_dung,l.trang_thai_chat_luong,l.hang_chat_luong,l.thoi_diem_kiem_tra_gan_nhat,l.phien_ban,"+StockRepository.PRODUCT_COLUMNS
            +",c.ma_nhom_hang,c.ten_nhom_hang,c.chu_ky_kiem_tra_ngay,r.thoi_diem_ghi_so AS received_at,stock.on_hand"
            +" FROM lo_hang l JOIN san_pham p ON p.san_pham_id=l.san_pham_id JOIN don_vi_tinh u ON u.don_vi_id=p.don_vi_id JOIN nhom_hang c ON c.nhom_hang_id=p.nhom_hang_id"
            +" JOIN chi_tiet_phieu_kho rl ON rl.lo_hang_id=l.lo_hang_id AND rl.loai_phieu='NHAP' JOIN phieu_kho r ON r.phieu_id=rl.phieu_id AND r.loai_phieu='NHAP' AND r.trang_thai='POSTED'"
            +" CROSS APPLY (SELECT SUM(b.so_luong_ton) AS on_hand FROM ton_kho b JOIN vi_tri_kho s ON s.vi_tri_id=b.vi_tri_id WHERE b.lo_hang_id=l.lo_hang_id AND s.kho_id=r.kho_id) stock"
            +" WHERE r.kho_id=? AND l.trang_thai_chat_luong<>'DAMAGED' AND stock.on_hand>0 ORDER BY COALESCE(l.thoi_diem_kiem_tra_gan_nhat,r.thoi_diem_ghi_so),l.lo_hang_id",warehouse);
    }
    public List<Map<String,Object>> intervals() {
        return jdbc.queryForList("SELECT nhom_hang_id,ma_nhom_hang,ten_nhom_hang,chu_ky_kiem_tra_ngay,dang_hoat_dong FROM nhom_hang ORDER BY ma_nhom_hang");
    }
    public void interval(long category,int days) {
        if(jdbc.update("UPDATE nhom_hang SET chu_ky_kiem_tra_ngay=? WHERE nhom_hang_id=?",days,category)!=1) throw ApiException.notFound();
    }
    /** Tỷ lệ không đạt theo mặt hàng và loại kiểm tra trong khoảng thời gian. */
    public List<Map<String,Object>> failureByProduct(long warehouse,LocalDateTime from,LocalDateTime to) {
        return jdbc.queryForList("SELECT "+StockRepository.PRODUCT_COLUMNS+",COUNT(*) AS total,"
            +"SUM(CASE WHEN q.ket_qua='KHONG_DAT' THEN 1 ELSE 0 END) AS failed,"
            +"SUM(CASE WHEN q.loai_kiem_tra='XUAT' THEN 1 ELSE 0 END) AS export_total,"
            +"SUM(CASE WHEN q.loai_kiem_tra='XUAT' AND q.ket_qua='KHONG_DAT' THEN 1 ELSE 0 END) AS export_failed"
            +" FROM phieu_kiem_tra_cl q JOIN lo_hang l ON l.lo_hang_id=q.lo_hang_id JOIN san_pham p ON p.san_pham_id=l.san_pham_id JOIN don_vi_tinh u ON u.don_vi_id=p.don_vi_id"
            +" WHERE q.kho_id=? AND q.thoi_diem_kiem_tra>=? AND q.thoi_diem_kiem_tra<? GROUP BY "+StockRepository.PRODUCT_COLUMNS+" ORDER BY p.ma_san_pham",warehouse,from,to);
    }
    /** Tỷ lệ không đạt (kiểm tra định kỳ/xuất) theo số ngày đã lưu kho tính từ lúc ghi sổ nhập. */
    public List<Map<String,Object>> failureByStorageAge(long warehouse,LocalDateTime from,LocalDateTime to) {
        return jdbc.queryForList("SELECT bucket,COUNT(*) AS total,SUM(CASE WHEN ket_qua='KHONG_DAT' THEN 1 ELSE 0 END) AS failed FROM ("
            +"SELECT q.ket_qua,CASE WHEN DATEDIFF(day,r.thoi_diem_ghi_so,q.thoi_diem_kiem_tra)<=7 THEN '0_7' WHEN DATEDIFF(day,r.thoi_diem_ghi_so,q.thoi_diem_kiem_tra)<=30 THEN '8_30' ELSE 'OVER_30' END AS bucket"
            +" FROM phieu_kiem_tra_cl q JOIN chi_tiet_phieu_kho rl ON rl.lo_hang_id=q.lo_hang_id AND rl.loai_phieu='NHAP' JOIN phieu_kho r ON r.phieu_id=rl.phieu_id"
            +" WHERE q.kho_id=? AND q.loai_kiem_tra IN ('DINH_KY','XUAT') AND q.thoi_diem_kiem_tra>=? AND q.thoi_diem_kiem_tra<?) x GROUP BY bucket",warehouse,from,to);
    }
    /** Đơn thiếu hàng hoặc xuất một phần (duyệt ít hơn yêu cầu, hoặc thực xuất ít hơn duyệt). */
    public List<Map<String,Object>> shortages(long warehouse,LocalDateTime from,LocalDateTime to) {
        return jdbc.queryForList("SELECT y.yeu_cau_id,y.ma_yeu_cau,y.trang_thai,y.thoi_diem_tao,c.ten_doi_tac,"+StockRepository.PRODUCT_COLUMNS+",ct.so_luong_yeu_cau,ct.so_luong_duyet,ct.so_luong_thuc_xuat"
            +" FROM yeu_cau_xuat y JOIN doi_tac c ON c.doi_tac_id=y.doi_tac_id JOIN chi_tiet_yeu_cau ct ON ct.yeu_cau_id=y.yeu_cau_id JOIN san_pham p ON p.san_pham_id=ct.san_pham_id JOIN don_vi_tinh u ON u.don_vi_id=p.don_vi_id"
            +" WHERE y.kho_id=? AND y.thoi_diem_tao>=? AND y.thoi_diem_tao<? AND (ct.so_luong_duyet<ct.so_luong_yeu_cau OR ct.so_luong_thuc_xuat<ct.so_luong_duyet) ORDER BY y.yeu_cau_id DESC,ct.chi_tiet_yeu_cau_id",warehouse,from,to);
    }
    /** Xuất kho theo khách hàng: tổng thực xuất của các đơn đã ghi sổ trong kỳ. */
    public List<Map<String,Object>> issuedByCustomer(long warehouse,LocalDateTime from,LocalDateTime to) {
        return jdbc.queryForList("SELECT c.doi_tac_id,c.ma_doi_tac,c.ten_doi_tac,"+StockRepository.PRODUCT_COLUMNS+",COUNT(DISTINCT y.yeu_cau_id) AS request_count,SUM(ct.so_luong_thuc_xuat) AS issued"
            +" FROM yeu_cau_xuat y JOIN doi_tac c ON c.doi_tac_id=y.doi_tac_id JOIN chi_tiet_yeu_cau ct ON ct.yeu_cau_id=y.yeu_cau_id JOIN san_pham p ON p.san_pham_id=ct.san_pham_id JOIN don_vi_tinh u ON u.don_vi_id=p.don_vi_id"
            +" JOIN phieu_kho d ON d.yeu_cau_id=y.yeu_cau_id AND d.trang_thai='POSTED'"
            +" WHERE y.kho_id=? AND y.trang_thai IN ('DA_XUAT','HOAN_TAT') AND d.thoi_diem_ghi_so>=? AND d.thoi_diem_ghi_so<? AND ct.so_luong_thuc_xuat>0"
            +" GROUP BY c.doi_tac_id,c.ma_doi_tac,c.ten_doi_tac,"+StockRepository.PRODUCT_COLUMNS+" ORDER BY c.ma_doi_tac,p.ma_san_pham",warehouse,from,to);
    }
}
