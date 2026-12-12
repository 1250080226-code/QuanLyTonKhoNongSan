package vn.edu.hcmunre.inventory.report;

import java.time.LocalDate;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.edu.hcmunre.inventory.common.PageResponse;
import vn.edu.hcmunre.inventory.inventory.StockRepository;

@Repository
public class ReportRepository {
    private final JdbcTemplate jdbc;
    public ReportRepository(JdbcTemplate jdbc){this.jdbc=jdbc;}
    public List<Map<String,Object>> topStock(long warehouse) {
        return jdbc.queryForList("WITH totals AS (SELECT p.san_pham_id,p.ma_san_pham,p.ten_san_pham,u.ma_don_vi,SUM(b.so_luong_ton) physical_quantity"+StockRepository.BALANCE_FROM+" WHERE s.kho_id=? AND r.trang_thai='POSTED' GROUP BY p.san_pham_id,p.ma_san_pham,p.ten_san_pham,u.ma_don_vi), ranked AS (SELECT *,ROW_NUMBER() OVER(PARTITION BY ma_don_vi ORDER BY physical_quantity DESC,ma_san_pham,san_pham_id) position FROM totals WHERE physical_quantity>0) SELECT * FROM ranked WHERE position<=5 ORDER BY ma_don_vi,position",warehouse);
    }
    private record Where(String sql,List<Object> args) {}
    private Where stockFilter(long warehouse,ReportFilter filter,LocalDate today,boolean expiry) {
        String sql=" WHERE s.kho_id=? AND r.trang_thai='POSTED'";var args=new ArrayList<Object>(List.of(warehouse));
        if(expiry||!Boolean.TRUE.equals(filter.includeZero()))sql+=" AND b.so_luong_ton>0";
        if(filter.product()!=null){sql+=" AND p.san_pham_id=?";args.add(filter.product());}
        if(filter.location()!=null){sql+=" AND b.vi_tri_id=?";args.add(filter.location());}
        if(filter.qualityStatus()!=null&&!filter.qualityStatus().isBlank()){sql+=" AND l.trang_thai_chat_luong=?";args.add(filter.qualityStatus());}
        if(expiry){sql+=" AND l.han_su_dung<?";args.add(java.sql.Date.valueOf(today.plusDays(filter.expiryDays())));if(!Boolean.TRUE.equals(filter.includeExpired())){sql+=" AND l.han_su_dung>=?";args.add(java.sql.Date.valueOf(today));}}
        return new Where(sql,args);
    }
    public PageResponse<Map<String,Object>> inventory(long warehouse,ReportFilter filter,LocalDate today,boolean expiry) {
        var where=stockFilter(warehouse,filter,today,expiry);String from=StockRepository.BALANCE_FROM+where.sql();
        long total=jdbc.queryForObject("SELECT COUNT_BIG(*)"+from,Long.class,where.args().toArray());var args=new ArrayList<Object>();args.add(java.sql.Date.valueOf(today));args.add(java.sql.Date.valueOf(today));args.addAll(where.args());args.add(filter.pageNumber()*filter.pageSize());args.add(filter.pageSize());
        var rows=jdbc.queryForList("SELECT "+StockRepository.PRODUCT_COLUMNS+",b.*,l.ma_lo,l.han_su_dung,l.trang_thai_chat_luong,s.ma_vi_tri,rl.don_gia_nhap,DATEDIFF(day,?,l.han_su_dung) AS days_to_expiry,CASE WHEN "+StockRepository.ELIGIBLE+" THEN 1 ELSE 0 END AS eligible"+from+" ORDER BY l.han_su_dung,p.ma_san_pham,l.lo_hang_id,b.vi_tri_id OFFSET ? ROWS FETCH NEXT ? ROWS ONLY",args.toArray());
        return new PageResponse<>(rows,filter.pageNumber(),filter.pageSize(),total,(int)((total+filter.pageSize()-1)/filter.pageSize()));
    }
    public List<Map<String,Object>> stockSummary(long warehouse,ReportFilter filter,LocalDate today,boolean expiry) {
        var where=stockFilter(warehouse,filter,today,expiry);var args=new ArrayList<Object>(List.of(java.sql.Date.valueOf(today),java.sql.Date.valueOf(today)));args.addAll(where.args());
        return jdbc.queryForList("SELECT u.ma_don_vi,SUM(b.so_luong_ton) AS physical_quantity,SUM(CASE WHEN "+StockRepository.ELIGIBLE+" THEN b.so_luong_ton ELSE 0 END) AS eligible_quantity,SUM(b.so_luong_ton*rl.don_gia_nhap) AS inventory_value,SUM(CASE WHEN "+StockRepository.ELIGIBLE+" THEN b.so_luong_ton*rl.don_gia_nhap ELSE 0 END) AS eligible_value"+StockRepository.BALANCE_FROM+where.sql()+" GROUP BY u.ma_don_vi ORDER BY u.ma_don_vi",args.toArray());
    }
    public List<Map<String,Object>> expiryBuckets(long warehouse,LocalDate today) {
        return jdbc.queryForList("WITH aging AS(SELECT l.lo_hang_id,DATEDIFF(day,?,l.han_su_dung) AS days_left"+StockRepository.BALANCE_FROM+" WHERE s.kho_id=? AND r.trang_thai='POSTED' AND b.so_luong_ton>0) SELECT CASE WHEN days_left<0 THEN 'EXPIRED' WHEN days_left<7 THEN 'DAYS_0_6' WHEN days_left<15 THEN 'DAYS_7_14' WHEN days_left<30 THEN 'DAYS_15_29' ELSE 'DAYS_30_PLUS' END AS bucket,COUNT(DISTINCT lo_hang_id) AS lot_count FROM aging GROUP BY CASE WHEN days_left<0 THEN 'EXPIRED' WHEN days_left<7 THEN 'DAYS_0_6' WHEN days_left<15 THEN 'DAYS_7_14' WHEN days_left<30 THEN 'DAYS_15_29' ELSE 'DAYS_30_PLUS' END",java.sql.Date.valueOf(today),warehouse);
    }
    public PageResponse<Map<String,Object>> lowStock(long warehouse,ReportFilter filter,LocalDate today) {
        String from=" FROM san_pham p JOIN don_vi_tinh u ON u.don_vi_id=p.don_vi_id JOIN nhom_hang c ON c.nhom_hang_id=p.nhom_hang_id LEFT JOIN(SELECT p.san_pham_id,SUM(b.so_luong_ton) AS physical_quantity,SUM(CASE WHEN "+StockRepository.ELIGIBLE+" THEN b.so_luong_ton ELSE 0 END) AS eligible_quantity"+StockRepository.BALANCE_FROM+" WHERE s.kho_id=? AND r.trang_thai='POSTED' GROUP BY p.san_pham_id) stock ON stock.san_pham_id=p.san_pham_id WHERE p.dang_hoat_dong=1 AND u.dang_hoat_dong=1 AND c.dang_hoat_dong=1 AND COALESCE(stock.eligible_quantity,0)<p.ton_toi_thieu";
        var args=new ArrayList<Object>(List.of(java.sql.Date.valueOf(today),warehouse));if(filter.product()!=null){from+=" AND p.san_pham_id=?";args.add(filter.product());}
        long total=jdbc.queryForObject("SELECT COUNT_BIG(*)"+from,Long.class,args.toArray());var query=new ArrayList<>(args);query.add(filter.pageNumber()*filter.pageSize());query.add(filter.pageSize());
        var rows=jdbc.queryForList("SELECT "+StockRepository.PRODUCT_COLUMNS+",p.ton_toi_thieu,COALESCE(stock.physical_quantity,0) AS physical_quantity,COALESCE(stock.eligible_quantity,0) AS eligible_quantity"+from+" ORDER BY p.ma_san_pham OFFSET ? ROWS FETCH NEXT ? ROWS ONLY",query.toArray());
        return new PageResponse<>(rows,filter.pageNumber(),filter.pageSize(),total,(int)((total+filter.pageSize()-1)/filter.pageSize()));
    }
}
