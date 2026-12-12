package vn.edu.hcmunre.inventory.inventory;

import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.edu.hcmunre.inventory.common.*;
import static vn.edu.hcmunre.inventory.inventory.StockViews.*;

@Repository
public class LotRepository {
    private static final String FROM=" FROM lo_hang l JOIN san_pham p ON p.san_pham_id=l.san_pham_id JOIN don_vi_tinh u ON u.don_vi_id=p.don_vi_id JOIN chi_tiet_phieu_kho rl ON rl.lo_hang_id=l.lo_hang_id AND rl.loai_phieu='NHAP' JOIN phieu_kho r ON r.phieu_id=rl.phieu_id AND r.loai_phieu='NHAP' JOIN kho w ON w.kho_id=r.kho_id JOIN vi_tri_kho sl ON sl.vi_tri_id=rl.vi_tri_id ";
    private static final String COLUMNS="l.*,"+StockRepository.PRODUCT_COLUMNS+",r.kho_id,w.ten_kho,rl.don_gia_nhap,rl.so_luong AS received_quantity,sl.ma_vi_tri,sl.ten_khu,sl.ten_ke,sl.ten_tang,(SELECT COALESCE(SUM(b.so_luong_ton),0) FROM ton_kho b JOIN vi_tri_kho s ON s.vi_tri_id=b.vi_tri_id WHERE b.lo_hang_id=l.lo_hang_id AND s.kho_id=r.kho_id) AS physical_quantity";
    private final JdbcTemplate jdbc;
    public LotRepository(JdbcTemplate jdbc) {this.jdbc=jdbc;}
    public Map<String,Object> get(long id,boolean lock) {
        var rows=jdbc.queryForList("SELECT "+COLUMNS+FROM.replace("lo_hang l ","lo_hang l "+(lock?"WITH(UPDLOCK,ROWLOCK) ":""))+"WHERE l.lo_hang_id=? AND r.trang_thai='POSTED'",id);
        if(rows.isEmpty()) throw ApiException.notFound();return rows.getFirst();
    }
    public PageResponse<Map<String,Object>> list(long warehouse,Long product,String search,String quality,int page,int size) {
        String filter=" WHERE r.kho_id=? AND r.trang_thai='POSTED'";var args=new ArrayList<Object>(List.of(warehouse));
        if(product!=null){filter+=" AND l.san_pham_id=?";args.add(product);}
        if(quality!=null&&!quality.isBlank()){filter+=" AND l.trang_thai_chat_luong=?";args.add(quality);}
        if(search!=null&&!search.isBlank()){filter+=" AND (l.ma_lo LIKE ? ESCAPE '~' OR p.ma_san_pham LIKE ? ESCAPE '~' OR p.ten_san_pham LIKE ? ESCAPE '~')";String term="%"+search.strip().replace("~","~~").replace("%","~%").replace("_","~_").replace("[","~[")+"%";args.addAll(List.of(term,term,term));}
        long total=jdbc.queryForObject("SELECT COUNT_BIG(*)"+FROM+filter,Long.class,args.toArray());var query=new ArrayList<>(args);query.add(page*size);query.add(size);
        return new PageResponse<>(jdbc.queryForList("SELECT "+COLUMNS+FROM+filter+" ORDER BY l.han_su_dung,l.lo_hang_id OFFSET ? ROWS FETCH NEXT ? ROWS ONLY",query.toArray()),page,size,total,(int)((total+size-1)/size));
    }
    public void change(Map<String,Object> lot,String status,String reason,long user) {
        long id=number(lot,"lo_hang_id");
        jdbc.update("UPDATE lo_hang SET trang_thai_chat_luong=?,phien_ban=phien_ban+1 WHERE lo_hang_id=?",status,id);
        jdbc.update("INSERT INTO nhat_ky_kho(loai_ban_ghi,lo_hang_id,kho_id,trang_thai_truoc,trang_thai_chat_luong,ly_do,nguoi_tao,da_ghi_so) VALUES ('CHAT_LUONG',?,?,?,?,?,?,1)",id,number(lot,"kho_id"),lot.get("trang_thai_chat_luong"),status,reason,user);
    }
    public List<Map<String,Object>> history(long lot) {return jdbc.queryForList("SELECT c.*,c.nhat_ky_id AS thay_doi_id,c.thoi_diem_phat_sinh AS thoi_diem_thay_doi,a.ten_hien_thi FROM nhat_ky_kho c JOIN nguoi_dung a ON a.nguoi_dung_id=c.nguoi_tao WHERE c.lo_hang_id=? AND c.loai_ban_ghi='CHAT_LUONG' ORDER BY c.nhat_ky_id DESC",lot);}
}
