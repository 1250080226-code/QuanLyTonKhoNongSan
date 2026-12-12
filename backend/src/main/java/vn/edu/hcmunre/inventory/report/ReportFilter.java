package vn.edu.hcmunre.inventory.report;

import jakarta.validation.constraints.*;
import java.time.*;
import java.time.temporal.ChronoUnit;
import org.springframework.format.annotation.DateTimeFormat;
import vn.edu.hcmunre.inventory.common.ApiException;
import vn.edu.hcmunre.inventory.inventory.StockSupport;

public record ReportFilter(@NotBlank String warehouseId,String productId,String locationId,
        @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate fromDate,@DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate toDate,
        @Min(0) Integer page,@Min(1) @Max(100) Integer size,@Min(1) @Max(365) Integer withinDays,Boolean includeExpired,Boolean includeZero,
        @Pattern(regexp="|AVAILABLE|QUARANTINED|DAMAGED") String qualityStatus,
        @Pattern(regexp="|NATURAL_LOSS|DAMAGED|EXPIRED|COUNT_ERROR|OTHER") String reasonCode) {
    public int pageNumber(){return page==null?0:page;}
    public int pageSize(){return size==null?20:size;}
    public Long product(){return productId==null||productId.isBlank()?null:StockSupport.identifier(productId);}
    public Long location(){return locationId==null||locationId.isBlank()?null:StockSupport.identifier(locationId);}
    public int expiryDays(){return withinDays==null?30:withinDays;}
    public ReportFilter withPage(int page,int size){return new ReportFilter(warehouseId,productId,locationId,fromDate,toDate,page,size,withinDays,includeExpired,includeZero,qualityStatus,reasonCode);}
    public record Range(LocalDate from,LocalDate to,LocalDateTime start,LocalDateTime end) {}
    public Range range(LocalDate today) {
        LocalDate to=toDate==null?today:toDate,from=fromDate==null?to.withDayOfMonth(1):fromDate;
        if(from.getYear()<1900||to.getYear()>9998||from.isAfter(to)||ChronoUnit.DAYS.between(from,to)>365)throw ApiException.invalid("Kỳ báo cáo tối đa 366 ngày, ngày bắt đầu không sau ngày kết thúc.");
        return new Range(from,to,utc(from),utc(to.plusDays(1)));
    }
    private static LocalDateTime utc(LocalDate day){return LocalDateTime.ofInstant(day.atStartOfDay(ZoneId.of("Asia/Ho_Chi_Minh")).toInstant(),ZoneOffset.UTC);}
}
