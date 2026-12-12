package vn.edu.hcmunre.inventory.receipt;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.edu.hcmunre.inventory.common.*;
import vn.edu.hcmunre.inventory.inventory.*;
import static vn.edu.hcmunre.inventory.inventory.DocumentRepository.Kind.RECEIPT;

@Repository
public class ReceiptRepository {
    private final JdbcTemplate jdbc;
    private final DocumentRepository documents;
    public ReceiptRepository(JdbcTemplate jdbc,DocumentRepository documents) {this.jdbc=jdbc;this.documents=documents;}
    public Map<String,Object> header(long id,boolean lock) {
        var row=documents.header(RECEIPT,id,lock);
        row.put("ten_nha_cung_cap",jdbc.queryForObject("SELECT ten_doi_tac FROM doi_tac WHERE doi_tac_id=? AND loai_doi_tac='NCC'",String.class,row.get("doi_tac_id")));
        return row;
    }
    public long create(String code,long warehouse,long supplier,String note,long user) {
        return jdbc.queryForObject("INSERT INTO phieu_kho(loai_phieu,ma_phieu,kho_id,doi_tac_id,loai_doi_tac,ghi_chu,nguoi_tao) OUTPUT INSERTED.phieu_id VALUES ('NHAP',?,?,?,'NCC',?,?)",Long.class,code,warehouse,supplier,note,user);
    }
    public List<Map<String,Object>> lines(long id) {
        return jdbc.queryForList("SELECT rl.*,rl.chi_tiet_id AS chi_tiet_nhap_id,rl.phieu_id AS phieu_nhap_id,l.ma_lo,l.san_pham_id,l.ma_lo_nha_cung_cap,l.ngay_san_xuat,l.han_su_dung,s.ma_vi_tri,"+StockRepository.PRODUCT_COLUMNS
            +" FROM chi_tiet_phieu_kho rl JOIN lo_hang l ON l.lo_hang_id=rl.lo_hang_id JOIN san_pham p ON p.san_pham_id=l.san_pham_id JOIN don_vi_tinh u ON u.don_vi_id=p.don_vi_id JOIN vi_tri_kho s ON s.vi_tri_id=rl.vi_tri_id WHERE rl.phieu_id=? AND rl.loai_phieu='NHAP' ORDER BY rl.chi_tiet_id",id);
    }
    public void clearLines(long id) {
        var lots=jdbc.queryForList("SELECT lo_hang_id FROM chi_tiet_phieu_kho WHERE phieu_id=? AND loai_phieu='NHAP'",Long.class,id);
        jdbc.update("DELETE FROM chi_tiet_phieu_kho WHERE phieu_id=? AND loai_phieu='NHAP'",id);
        for(long lot:lots)jdbc.update("DELETE FROM lo_hang WHERE lo_hang_id=?",lot);
    }
    public void add(long receipt,String batch,long product,long location,ReceiptDtos.Line line,BigDecimal quantity,BigDecimal cost) {
        long lot=jdbc.queryForObject("INSERT INTO lo_hang(ma_lo,san_pham_id,ma_lo_nha_cung_cap,ngay_san_xuat,han_su_dung) OUTPUT INSERTED.lo_hang_id VALUES (?,?,?,?,?)",Long.class,batch,product,line.supplierLotCode(),java.sql.Date.valueOf(line.manufacturedDate()),java.sql.Date.valueOf(line.expiryDate()));
        jdbc.update("INSERT INTO chi_tiet_phieu_kho(phieu_id,loai_phieu,lo_hang_id,vi_tri_id,so_luong,don_gia_nhap) VALUES (?,'NHAP',?,?,?,?)",receipt,lot,location,quantity,cost);
    }
    public void edit(long id,long supplier,String note) {jdbc.update("UPDATE phieu_kho SET doi_tac_id=?,ghi_chu=?,phien_ban=phien_ban+1 WHERE phieu_id=? AND loai_phieu='NHAP'",supplier,note,id);}
    public void finish(long id,boolean posted,long user,Instant time) {documents.finish(RECEIPT,id,posted,user,time);}
    public PageResponse<Map<String,Object>> list(long warehouse,int page,int size,DocumentFilter filter) {return documents.list(RECEIPT,warehouse,page,size,filter);}
}
