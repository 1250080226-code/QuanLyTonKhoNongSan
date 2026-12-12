package vn.edu.hcmunre.inventory.issue;

import java.math.BigDecimal;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.edu.hcmunre.inventory.inventory.StockRepository;

@Repository
public class IssueRepository {
    private final JdbcTemplate jdbc;
    public IssueRepository(JdbcTemplate jdbc) {this.jdbc=jdbc;}
    public long create(String code,long warehouse,long customer,String mode,String reason,String note,long user) {
        return jdbc.queryForObject("INSERT INTO phieu_kho(loai_phieu,ma_phieu,kho_id,doi_tac_id,loai_doi_tac,che_do_phan_bo,ly_do_chon_thu_cong,ghi_chu,nguoi_tao) OUTPUT INSERTED.phieu_id VALUES ('XUAT',?,?,?,'KH',?,?,?,?)",Long.class,code,warehouse,customer,mode,reason,note,user);
    }
    public void edit(long id,long customer,String mode,String reason,String note) {
        jdbc.update("DELETE a FROM nhat_ky_kho a JOIN chi_tiet_phieu_kho l ON l.chi_tiet_id=a.chi_tiet_id WHERE l.phieu_id=? AND l.loai_phieu='XUAT' AND a.da_ghi_so=0",id);
        jdbc.update("DELETE FROM chi_tiet_phieu_kho WHERE phieu_id=? AND loai_phieu='XUAT'",id);
        jdbc.update("UPDATE phieu_kho SET doi_tac_id=?,che_do_phan_bo=?,ly_do_chon_thu_cong=?,ghi_chu=?,phien_ban=phien_ban+1 WHERE phieu_id=? AND loai_phieu='XUAT'",customer,mode,reason,note,id);
    }
    public long line(long id,long product,BigDecimal quantity) {
        return jdbc.queryForObject("INSERT INTO chi_tiet_phieu_kho(phieu_id,loai_phieu,san_pham_id,so_luong) OUTPUT INSERTED.chi_tiet_id VALUES (?,'XUAT',?,?)",Long.class,id,product,quantity);
    }
    public long allocation(long line,long lot,long location,BigDecimal quantity,long version) {
        return jdbc.queryForObject("INSERT INTO nhat_ky_kho(loai_ban_ghi,chi_tiet_id,loai_phieu,lo_hang_id,vi_tri_id,kho_id,chenh_lech_so_luong,phien_ban_ton_da_xem,da_ghi_so,nguoi_tao) OUTPUT INSERTED.nhat_ky_id SELECT 'XUAT',l.chi_tiet_id,'XUAT',?,s.vi_tri_id,s.kho_id,?,?,0,d.nguoi_tao FROM chi_tiet_phieu_kho l JOIN phieu_kho d ON d.phieu_id=l.phieu_id JOIN vi_tri_kho s ON s.vi_tri_id=? WHERE l.chi_tiet_id=? AND l.loai_phieu='XUAT' AND d.trang_thai='DRAFT' AND d.da_huy=0 AND s.kho_id=d.kho_id",Long.class,lot,quantity.negate(),version,location,line);
    }
    public List<Map<String,Object>> lines(long id) {
        return jdbc.queryForList("SELECT il.*,il.chi_tiet_id AS chi_tiet_xuat_id,il.phieu_id AS phieu_xuat_id,il.so_luong AS so_luong_yeu_cau,"+StockRepository.PRODUCT_COLUMNS+" FROM chi_tiet_phieu_kho il JOIN san_pham p ON p.san_pham_id=il.san_pham_id JOIN don_vi_tinh u ON u.don_vi_id=p.don_vi_id WHERE il.phieu_id=? AND il.loai_phieu='XUAT' ORDER BY il.chi_tiet_id",id);
    }
    public List<Map<String,Object>> allocations(long line) {
        return jdbc.queryForList("SELECT a.*,a.nhat_ky_id AS phan_bo_xuat_id,-a.chenh_lech_so_luong AS so_luong,l.ma_lo,l.han_su_dung,s.ma_vi_tri,rl.don_gia_nhap FROM nhat_ky_kho a JOIN lo_hang l ON l.lo_hang_id=a.lo_hang_id JOIN vi_tri_kho s ON s.vi_tri_id=a.vi_tri_id JOIN chi_tiet_phieu_kho rl ON rl.lo_hang_id=l.lo_hang_id AND rl.loai_phieu='NHAP' WHERE a.chi_tiet_id=? AND a.loai_ban_ghi='XUAT' ORDER BY a.nhat_ky_id",line);
    }
    public String customerName(long id) {return jdbc.queryForObject("SELECT ten_doi_tac FROM doi_tac WHERE doi_tac_id=? AND loai_doi_tac='KH'",String.class,id);}
}
