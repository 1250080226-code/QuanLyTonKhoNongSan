package vn.edu.hcmunre.inventory.inventory;

import jakarta.validation.constraints.*;
import java.time.*;
import java.util.*;
import org.springframework.format.annotation.DateTimeFormat;
import vn.edu.hcmunre.inventory.common.ApiException;

public record DocumentFilter(@Size(max=200) String search,@Pattern(regexp="|DRAFT|POSTED") String status,
        @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate fromDate,@DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate toDate,String partnerId,Boolean cancelled) {
    public static final DocumentFilter EMPTY=new DocumentFilter(null,null,null,null,null,null);
    public record Clause(String sql,List<Object> args) {}
    public Clause clause(DocumentRepository.Kind kind,long warehouse) {
        if((fromDate!=null&&(fromDate.getYear()<1900||fromDate.getYear()>9998))||(toDate!=null&&(toDate.getYear()<1900||toDate.getYear()>9998)))throw ApiException.invalid("Ngày lọc phải trong khoảng năm 1900 đến 9998.");
        if(fromDate!=null&&toDate!=null&&fromDate.isAfter(toDate))throw ApiException.invalid("Ngày bắt đầu phải trước hoặc bằng ngày kết thúc.");
        String sql=" WHERE d.kho_id=? AND d.loai_phieu=?";var args=new ArrayList<Object>(List.of(warehouse,kind.databaseType));
        if(status!=null&&!status.isBlank()){sql+=" AND d.trang_thai=?";args.add(status);}
        if(cancelled!=null){sql+=" AND d.da_huy=?";args.add(cancelled);}
        if(fromDate!=null){sql+=" AND d.thoi_diem_tao>=?";args.add(utc(fromDate));}
        if(toDate!=null){if(toDate.getYear()>=9999)throw ApiException.invalid("Ngày kết thúc không hợp lệ.");sql+=" AND d.thoi_diem_tao<?";args.add(utc(toDate.plusDays(1)));}
        if(partnerId!=null&&!partnerId.isBlank()) {
            if(kind==DocumentRepository.Kind.COUNT)throw ApiException.invalid("Phiếu kiểm kê không có đối tác.");
            sql+=" AND d.doi_tac_id=?";args.add(StockSupport.identifier(partnerId));
        }
        if(search!=null&&!search.isBlank()){
            String term="%"+search.strip().replace("~","~~").replace("%","~%").replace("_","~_").replace("[","~[")+"%";
            sql+=" AND (d.ma_phieu LIKE ? ESCAPE '~'";args.add(term);
            if(kind!=DocumentRepository.Kind.COUNT){sql+=" OR partner.ten_doi_tac LIKE ? ESCAPE '~'";args.add(term);}
            sql+=")";
        }return new Clause(sql,args);
    }
    private static LocalDateTime utc(LocalDate date){return LocalDateTime.ofInstant(date.atStartOfDay(ZoneId.of("Asia/Ho_Chi_Minh")).toInstant(),ZoneOffset.UTC);}
}
