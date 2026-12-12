package vn.edu.hcmunre.inventory.inventory;

import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.edu.hcmunre.inventory.common.*;

@Repository
public class DocumentRepository {
    public enum Kind {
        RECEIPT("NHAP","phieu_nhap"), ISSUE("XUAT","phieu_xuat"), COUNT("KIEM_KE","phieu_kiem_ke");
        public final String databaseType;
        final String prefix;
        Kind(String databaseType,String prefix) {this.databaseType=databaseType;this.prefix=prefix;}
        String projection() {
            return "d.*,d.phieu_id AS "+prefix+"_id,d.ma_phieu AS ma_"+prefix
                +(this==RECEIPT?",d.doi_tac_id AS nha_cung_cap_id":this==ISSUE?",d.doi_tac_id AS khach_hang_id":"");
        }
    }
    private final JdbcTemplate jdbc;
    public DocumentRepository(JdbcTemplate jdbc) {this.jdbc=jdbc;}
    public Map<String,Object> header(Kind kind,long id,boolean lock) {
        var rows=jdbc.queryForList("SELECT "+kind.projection()+",w.ten_kho,a.ten_hien_thi AS creator_name FROM phieu_kho d "+(lock?"WITH(UPDLOCK,ROWLOCK) ":"")
            +"JOIN kho w ON w.kho_id=d.kho_id JOIN nguoi_dung a ON a.nguoi_dung_id=d.nguoi_tao WHERE d.phieu_id=? AND d.loai_phieu=?",id,kind.databaseType);
        if(rows.isEmpty()) throw ApiException.notFound();return rows.getFirst();
    }
    public PageResponse<Map<String,Object>> list(Kind kind,long warehouse,int page,int size) {return list(kind,warehouse,page,size,DocumentFilter.EMPTY);}
    public PageResponse<Map<String,Object>> list(Kind kind,long warehouse,int page,int size,DocumentFilter filter) {
        String from=" FROM phieu_kho d JOIN kho w ON w.kho_id=d.kho_id JOIN nguoi_dung a ON a.nguoi_dung_id=d.nguoi_tao";
        if(kind!=Kind.COUNT)from+=" JOIN doi_tac partner ON partner.doi_tac_id=d.doi_tac_id AND partner.loai_doi_tac=d.loai_doi_tac";
        var clause=filter.clause(kind,warehouse);long total=jdbc.queryForObject("SELECT COUNT_BIG(*)"+from+clause.sql(),Long.class,clause.args().toArray());
        var args=new ArrayList<>(clause.args());args.add(page*size);args.add(size);
        var rows=jdbc.queryForList("SELECT "+kind.projection()+",w.ten_kho,a.ten_hien_thi AS creator_name"+from+clause.sql()+" ORDER BY d.phieu_id DESC OFFSET ? ROWS FETCH NEXT ? ROWS ONLY",args.toArray());
        return new PageResponse<>(rows.stream().map(row->StockViews.header(row,kind.prefix)).toList(),page,size,total,(int)((total+size-1)/size));
    }
    public void finish(Kind kind,long id,boolean posted,long user,Instant time) {
        var utc=LocalDateTime.ofInstant(time,ZoneOffset.UTC);
        if(posted) jdbc.update("UPDATE phieu_kho SET trang_thai='POSTED',nguoi_ghi_so=?,thoi_diem_ghi_so=?,phien_ban=phien_ban+1 WHERE phieu_id=? AND loai_phieu=?",user,utc,id,kind.databaseType);
        else jdbc.update("UPDATE phieu_kho SET da_huy=1,nguoi_huy=?,thoi_diem_huy=?,phien_ban=phien_ban+1 WHERE phieu_id=? AND loai_phieu=?",user,utc,id,kind.databaseType);
    }
    public Map<String,Object> viewHeader(Kind kind,Map<String,Object> row,vn.edu.hcmunre.inventory.auth.SessionUser user) {
        var view=StockViews.header(row,kind.prefix);
        boolean draft="DRAFT".equals(row.get("trang_thai"))&&!Boolean.TRUE.equals(row.get("da_huy"));
        view.put("canEdit",draft&&(StockSupport.manager(user)||StockViews.number(row,"nguoi_tao")==user.id()));
        view.put("canPost",draft&&StockSupport.manager(user));return view;
    }
}
