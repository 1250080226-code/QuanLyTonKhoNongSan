package vn.edu.hcmunre.inventory.count;

import java.math.BigDecimal;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.edu.hcmunre.inventory.inventory.StockRepository;
import static vn.edu.hcmunre.inventory.inventory.StockViews.*;

@Repository
public class CountRepository {
    private final JdbcTemplate jdbc;
    public CountRepository(JdbcTemplate jdbc) {this.jdbc=jdbc;}
    public long create(String code,long warehouse,String note,long user) {return jdbc.queryForObject("INSERT INTO phieu_kho(loai_phieu,ma_phieu,kho_id,ghi_chu,nguoi_tao) OUTPUT INSERTED.phieu_id VALUES ('KIEM_KE',?,?,?,?)",Long.class,code,warehouse,note,user);}
    public void snapshot(long id,Map<String,Object> row) {jdbc.update("INSERT INTO chi_tiet_phieu_kho(phieu_id,loai_phieu,lo_hang_id,vi_tri_id,so_luong_so_sach,phien_ban_ton_khi_chup) VALUES (?,'KIEM_KE',?,?,?,?)",id,number(row,"lo_hang_id"),number(row,"vi_tri_id"),amount(row,"so_luong_ton"),number(row,"phien_ban"));}
    public List<Map<String,Object>> lines(long id) {
        return jdbc.queryForList("SELECT cl.*,cl.chi_tiet_id AS chi_tiet_kiem_ke_id,cl.phieu_id AS phieu_kiem_ke_id,b.so_luong_ton,b.phien_ban AS current_balance_version,l.ma_lo,l.han_su_dung,s.ma_vi_tri,rl.don_gia_nhap,"+StockRepository.PRODUCT_COLUMNS+" FROM chi_tiet_phieu_kho cl JOIN ton_kho b ON b.lo_hang_id=cl.lo_hang_id AND b.vi_tri_id=cl.vi_tri_id JOIN lo_hang l ON l.lo_hang_id=cl.lo_hang_id JOIN vi_tri_kho s ON s.vi_tri_id=cl.vi_tri_id JOIN san_pham p ON p.san_pham_id=l.san_pham_id JOIN don_vi_tinh u ON u.don_vi_id=p.don_vi_id JOIN chi_tiet_phieu_kho rl ON rl.lo_hang_id=l.lo_hang_id AND rl.loai_phieu='NHAP' WHERE cl.phieu_id=? AND cl.loai_phieu='KIEM_KE' ORDER BY cl.chi_tiet_id",id);
    }
    public void line(long id,BigDecimal actual,String reasonCode,String reason) {jdbc.update("UPDATE chi_tiet_phieu_kho SET so_luong_thuc_te=?,ma_ly_do=?,ly_do=? WHERE chi_tiet_id=? AND loai_phieu='KIEM_KE'",actual,reasonCode,reason,id);}
    public void edit(long id,String note) {jdbc.update("UPDATE phieu_kho SET ghi_chu=?,phien_ban=phien_ban+1 WHERE phieu_id=? AND loai_phieu='KIEM_KE'",note,id);}
}
