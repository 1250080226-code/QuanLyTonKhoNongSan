package vn.edu.hcmunre.inventory.report;

import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.edu.hcmunre.inventory.common.PageResponse;
import vn.edu.hcmunre.inventory.inventory.StockRepository;

@Repository
public class PeriodRepository {
    private final JdbcTemplate jdbc;
    public PeriodRepository(JdbcTemplate jdbc){this.jdbc=jdbc;}
    private record Query(String sql,List<Object> args) {}
    private Query totals(long warehouse,ReportFilter filter,ReportFilter.Range range) {
        String from=" FROM nhat_ky_kho m JOIN vi_tri_kho s ON s.vi_tri_id=m.vi_tri_id JOIN lo_hang l ON l.lo_hang_id=m.lo_hang_id JOIN san_pham p ON p.san_pham_id=l.san_pham_id JOIN don_vi_tinh u ON u.don_vi_id=p.don_vi_id JOIN chi_tiet_phieu_kho rl ON rl.lo_hang_id=l.lo_hang_id AND rl.loai_phieu='NHAP' LEFT JOIN chi_tiet_phieu_kho cl ON cl.chi_tiet_id=m.chi_tiet_id AND cl.loai_phieu='KIEM_KE' WHERE s.kho_id=? AND m.da_ghi_so=1 AND m.loai_ban_ghi<>'CHAT_LUONG' AND m.thoi_diem_phat_sinh<?";
        var args=new ArrayList<Object>(List.of(range.start(),warehouse,range.end()));
        if(filter.product()!=null){from+=" AND p.san_pham_id=?";args.add(filter.product());}
        if(filter.location()!=null){from+=" AND m.vi_tri_id=?";args.add(filter.location());}
        String sql="WITH source AS(SELECT "+StockRepository.PRODUCT_COLUMNS+",m.chenh_lech_so_luong,CASE WHEN m.loai_ban_ghi='NHAP' THEN m.chi_tiet_id END AS chi_tiet_nhap_id,CASE WHEN m.loai_ban_ghi='XUAT' THEN m.nhat_ky_id END AS phan_bo_xuat_id,CASE WHEN m.loai_ban_ghi='KIEM_KE' THEN m.chi_tiet_id END AS chi_tiet_kiem_ke_id,cl.ma_ly_do,rl.don_gia_nhap,CASE WHEN m.thoi_diem_phat_sinh<? THEN 1 ELSE 0 END AS opening"+from+"), totals AS(SELECT san_pham_id,ma_san_pham,ten_san_pham,co_anh,phien_ban_anh,ma_don_vi,";
        sql+=sum("opening=1","chenh_lech_so_luong","opening_quantity")+","+sum("opening=0 AND chi_tiet_nhap_id IS NOT NULL","chenh_lech_so_luong","received_quantity")+","+sum("opening=0 AND phan_bo_xuat_id IS NOT NULL","-chenh_lech_so_luong","issued_quantity")+","+sum("opening=0 AND chi_tiet_kiem_ke_id IS NOT NULL","chenh_lech_so_luong","adjustment_quantity")+","+sum("opening=0 AND chi_tiet_kiem_ke_id IS NOT NULL AND chenh_lech_so_luong>0","chenh_lech_so_luong","positive_adjustment")+","+sum("opening=0 AND chi_tiet_kiem_ke_id IS NOT NULL AND chenh_lech_so_luong<0 AND ma_ly_do IN ('NATURAL_LOSS','DAMAGED','EXPIRED')","-chenh_lech_so_luong","loss_quantity")+",SUM(chenh_lech_so_luong) AS closing_quantity,";
        sql+=sum("opening=1","chenh_lech_so_luong*don_gia_nhap","opening_value")+","+sum("opening=0 AND chi_tiet_nhap_id IS NOT NULL","chenh_lech_so_luong*don_gia_nhap","received_value")+","+sum("opening=0 AND phan_bo_xuat_id IS NOT NULL","-chenh_lech_so_luong*don_gia_nhap","issued_value")+","+sum("opening=0 AND chi_tiet_kiem_ke_id IS NOT NULL","chenh_lech_so_luong*don_gia_nhap","adjustment_value")+",SUM(chenh_lech_so_luong*don_gia_nhap) AS closing_value,"+sum("opening=0 AND chi_tiet_kiem_ke_id IS NOT NULL AND chenh_lech_so_luong<0 AND ma_ly_do IN ('NATURAL_LOSS','DAMAGED','EXPIRED')","-chenh_lech_so_luong*don_gia_nhap","loss_value")+" FROM source GROUP BY san_pham_id,ma_san_pham,ten_san_pham,co_anh,phien_ban_anh,ma_don_vi) ";
        return new Query(sql,args);
    }
    private static String sum(String condition,String expression,String name){return "SUM(CASE WHEN "+condition+" THEN "+expression+" ELSE 0 END) AS "+name;}
    public PageResponse<Map<String,Object>> period(long warehouse,ReportFilter filter,ReportFilter.Range range) {
        var query=totals(warehouse,filter,range);long total=jdbc.queryForObject(query.sql+"SELECT COUNT_BIG(*) FROM totals",Long.class,query.args.toArray());var args=new ArrayList<>(query.args);args.add(filter.pageNumber()*filter.pageSize());args.add(filter.pageSize());
        return new PageResponse<>(jdbc.queryForList(query.sql+"SELECT * FROM totals ORDER BY ma_san_pham,san_pham_id OFFSET ? ROWS FETCH NEXT ? ROWS ONLY",args.toArray()),filter.pageNumber(),filter.pageSize(),total,(int)((total+filter.pageSize()-1)/filter.pageSize()));
    }
    public List<Map<String,Object>> summary(long warehouse,ReportFilter filter,ReportFilter.Range range) {
        var query=totals(warehouse,filter,range);
        return jdbc.queryForList(query.sql+"SELECT ma_don_vi,SUM(opening_quantity) AS opening_quantity,SUM(received_quantity) AS received_quantity,SUM(issued_quantity) AS issued_quantity,SUM(adjustment_quantity) AS adjustment_quantity,SUM(positive_adjustment) AS positive_adjustment,SUM(closing_quantity) AS closing_quantity,SUM(loss_quantity) AS loss_quantity,SUM(opening_value) AS opening_value,SUM(received_value) AS received_value,SUM(issued_value) AS issued_value,SUM(adjustment_value) AS adjustment_value,SUM(closing_value) AS closing_value,SUM(loss_value) AS loss_value FROM totals GROUP BY ma_don_vi ORDER BY ma_don_vi",query.args.toArray());
    }
    private Query lossSource(long warehouse,ReportFilter filter,ReportFilter.Range range) {
        String from=" FROM nhat_ky_kho m JOIN chi_tiet_phieu_kho cl ON cl.chi_tiet_id=m.chi_tiet_id AND cl.loai_phieu='KIEM_KE' JOIN phieu_kho sc ON sc.phieu_id=cl.phieu_id AND sc.loai_phieu='KIEM_KE' JOIN vi_tri_kho s ON s.vi_tri_id=m.vi_tri_id JOIN lo_hang l ON l.lo_hang_id=m.lo_hang_id JOIN san_pham p ON p.san_pham_id=l.san_pham_id JOIN don_vi_tinh u ON u.don_vi_id=p.don_vi_id JOIN chi_tiet_phieu_kho rl ON rl.lo_hang_id=l.lo_hang_id AND rl.loai_phieu='NHAP' JOIN nguoi_dung a ON a.nguoi_dung_id=m.nguoi_tao WHERE s.kho_id=? AND m.da_ghi_so=1 AND m.loai_ban_ghi='KIEM_KE' AND sc.trang_thai='POSTED' AND m.thoi_diem_phat_sinh>=? AND m.thoi_diem_phat_sinh<?";
        var args=new ArrayList<Object>(List.of(warehouse,range.start(),range.end()));
        if(filter.product()!=null){from+=" AND p.san_pham_id=?";args.add(filter.product());}
        if(filter.location()!=null){from+=" AND m.vi_tri_id=?";args.add(filter.location());}
        if(filter.reasonCode()!=null&&!filter.reasonCode().isBlank()){from+=" AND cl.ma_ly_do=?";args.add(filter.reasonCode());}
        return new Query(from,args);
    }
    public PageResponse<Map<String,Object>> losses(long warehouse,ReportFilter filter,ReportFilter.Range range) {
        var source=lossSource(warehouse,filter,range);long total=jdbc.queryForObject("SELECT COUNT_BIG(*)"+source.sql,Long.class,source.args.toArray());var query=new ArrayList<>(source.args);query.add(filter.pageNumber()*filter.pageSize());query.add(filter.pageSize());
        var rows=jdbc.queryForList("SELECT "+StockRepository.PRODUCT_COLUMNS+",m.nhat_ky_id AS bien_dong_id,m.chenh_lech_so_luong,m.thoi_diem_phat_sinh,l.ma_lo,s.ma_vi_tri,sc.ma_phieu AS ma_phieu_kiem_ke,cl.ma_ly_do,cl.ly_do,rl.don_gia_nhap,a.ten_hien_thi"+source.sql+" ORDER BY m.thoi_diem_phat_sinh DESC,m.nhat_ky_id DESC OFFSET ? ROWS FETCH NEXT ? ROWS ONLY",query.toArray());
        return new PageResponse<>(rows,filter.pageNumber(),filter.pageSize(),total,(int)((total+filter.pageSize()-1)/filter.pageSize()));
    }
    public List<Map<String,Object>> lossSummary(long warehouse,ReportFilter filter,ReportFilter.Range range) {
        var source=lossSource(warehouse,filter,range);
        return jdbc.queryForList("SELECT u.ma_don_vi,cl.ma_ly_do,SUM(CASE WHEN m.chenh_lech_so_luong<0 THEN -m.chenh_lech_so_luong ELSE 0 END) AS decrease_quantity,SUM(CASE WHEN m.chenh_lech_so_luong>0 THEN m.chenh_lech_so_luong ELSE 0 END) AS increase_quantity,SUM(CASE WHEN m.chenh_lech_so_luong<0 AND cl.ma_ly_do IN ('NATURAL_LOSS','DAMAGED','EXPIRED') THEN -m.chenh_lech_so_luong ELSE 0 END) AS loss_quantity,SUM(m.chenh_lech_so_luong*rl.don_gia_nhap) AS adjustment_value"+source.sql+" GROUP BY u.ma_don_vi,cl.ma_ly_do ORDER BY u.ma_don_vi,cl.ma_ly_do",source.args.toArray());
    }
    public Map<String,Object> postedCounts(long warehouse,ReportFilter.Range range) {
        var result=new LinkedHashMap<String,Object>();
        for(var entry:List.of(Map.entry("receipts","NHAP"),Map.entry("issues","XUAT"),Map.entry("stockCounts","KIEM_KE")))
            result.put(entry.getKey(),jdbc.queryForObject("SELECT COUNT_BIG(*) FROM phieu_kho WHERE loai_phieu=? AND kho_id=? AND trang_thai='POSTED' AND thoi_diem_ghi_so>=? AND thoi_diem_ghi_so<?",Long.class,entry.getValue(),warehouse,range.start(),range.end()));
        return result;
    }
}
