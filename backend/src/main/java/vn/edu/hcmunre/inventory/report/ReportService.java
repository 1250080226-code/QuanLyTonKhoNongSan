package vn.edu.hcmunre.inventory.report;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hcmunre.inventory.auth.SessionUser;
import vn.edu.hcmunre.inventory.common.PageResponse;
import vn.edu.hcmunre.inventory.inventory.*;
import static vn.edu.hcmunre.inventory.inventory.StockViews.*;
import static vn.edu.hcmunre.inventory.inventory.StockSupport.*;

@Service @Transactional(readOnly=true)
public class ReportService {
    private final ReportRepository reports;private final PeriodRepository periods;private final StockRepository stock;private final StockSupport support;private final InventoryLock locks;
    public ReportService(ReportRepository reports,PeriodRepository periods,StockRepository stock,StockSupport support,InventoryLock locks){this.reports=reports;this.periods=periods;this.stock=stock;this.support=support;this.locks=locks;}
    private record Context(long warehouse,SessionUser user,LocalDate today,ReportFilter.Range range,java.time.Instant capturedAt) {}
    private Context begin(SessionUser user,ReportFilter filter,boolean management) {
        long warehouse=identifier(filter.warehouseId());var current=support.access(user,warehouse);if(management)requireManager(current);
        pagination(filter.pageNumber(),filter.pageSize());filter.product();filter.location();
        locks.stockGate();locks.warehouse(warehouse,true);var capturedAt=support.now();var today=capturedAt.atZone(java.time.ZoneId.of("Asia/Ho_Chi_Minh")).toLocalDate();return new Context(warehouse,current,today,filter.range(today),capturedAt);
    }
    public Map<String,Object> inventory(SessionUser user,ReportFilter filter,boolean expiry) {
        return inventory(begin(user,filter,false),filter,expiry);
    }
    private Map<String,Object> inventory(Context context,ReportFilter filter,boolean expiry) {
        boolean prices=manager(context.user);var page=reports.inventory(context.warehouse,filter,context.today,expiry);
        var rows=page.content().stream().map(row->{var result=map("product",product(row),"lotId",id(row,"lo_hang_id"),"locationId",id(row,"vi_tri_id"),"locationCode",row.get("ma_vi_tri"),"batchCode",row.get("ma_lo"),"expiryDate",date(row,"han_su_dung").toString(),"daysToExpiry",number(row,"days_to_expiry"),"qualityStatus",row.get("trang_thai_chat_luong"),"quantityOnHand",quantity(amount(row,"so_luong_ton")),"eligibleQuantity",number(row,"eligible")==1?quantity(amount(row,"so_luong_ton")):"0.000");if(prices){result.put("unitCost",money(amount(row,"don_gia_nhap")));result.put("value",money(amount(row,"so_luong_ton").multiply(amount(row,"don_gia_nhap"))));}return result;}).toList();
        var result=page(context,filter,page,rows);result.put("summaryByUnit",summaries(reports.stockSummary(context.warehouse,filter,context.today,expiry),prices));return result;
    }
    public Map<String,Object> lowStock(SessionUser user,ReportFilter filter) {
        return lowStock(begin(user,filter,false),filter);
    }
    private Map<String,Object> lowStock(Context context,ReportFilter filter) {
        var page=reports.lowStock(context.warehouse,filter,context.today);
        var rows=page.content().stream().map(row->map("product",product(row),"quantityOnHand",quantity(amount(row,"physical_quantity")),"eligibleQuantity",quantity(amount(row,"eligible_quantity")),"safetyStock",quantity(amount(row,"ton_toi_thieu")),"shortage",quantity(amount(row,"ton_toi_thieu").subtract(amount(row,"eligible_quantity"))))).toList();return page(context,filter,page,rows);
    }
    public Map<String,Object> dashboard(SessionUser user,ReportFilter filter) {
        var context=begin(user,filter,true);var result=metadata(context);result.put("fromDate",context.range.from().toString());result.put("toDate",context.range.to().toString());
        var stockSummary=reports.stockSummary(context.warehouse,filter,context.today,false);result.put("stockByUnit",summaries(stockSummary,true));
        result.put("topStock",reports.topStock(context.warehouse).stream().map(row->map("productId",id(row,"san_pham_id"),"code",row.get("ma_san_pham"),"name",row.get("ten_san_pham"),"unitCode",row.get("ma_don_vi"),"quantityOnHand",quantity(amount(row,"physical_quantity")))).toList());
        var buckets=new LinkedHashMap<String,Long>();for(String key:List.of("EXPIRED","DAYS_0_6","DAYS_7_14","DAYS_15_29","DAYS_30_PLUS"))buckets.put(key,0L);
        for(var row:reports.expiryBuckets(context.warehouse,context.today))buckets.put((String)row.get("bucket"),number(row,"lot_count"));
        result.put("expiryBuckets",buckets.entrySet().stream().map(entry->map("bucket",entry.getKey(),"lotCount",entry.getValue())).toList());
        var low=reports.lowStock(context.warehouse,filter,context.today);result.put("lowStockProductCount",low.totalElements());
        result.put("inventoryValue",money(stockSummary.stream().map(row->amount(row,"inventory_value")).reduce(BigDecimal.ZERO,BigDecimal::add)));
        result.put("periodByUnit",periods.summary(context.warehouse,filter,context.range).stream().map(row->periodView(row,false)).toList());result.put("postedDocuments",periods.postedCounts(context.warehouse,context.range));return result;
    }
    public Map<String,Object> period(SessionUser user,ReportFilter filter) {
        return period(begin(user,filter,true),filter);
    }
    private Map<String,Object> period(Context context,ReportFilter filter) {
        var data=periods.period(context.warehouse,filter,context.range);
        var result=page(context,filter,data,data.content().stream().map(row->periodView(row,true)).toList());result.put("fromDate",context.range.from().toString());result.put("toDate",context.range.to().toString());
        result.put("summaryByUnit",periods.summary(context.warehouse,filter,context.range).stream().map(row->periodView(row,false)).toList());return result;
    }
    private Map<String,Object> periodView(Map<String,Object> row,boolean withProduct) {
        var result=new LinkedHashMap<String,Object>();if(withProduct)result.put("product",product(row));else result.put("unitCode",row.get("ma_don_vi"));
        for(var pair:List.of(new String[]{"opening_quantity","openingQuantity"},new String[]{"received_quantity","receivedQuantity"},new String[]{"issued_quantity","issuedQuantity"},new String[]{"adjustment_quantity","adjustmentQuantity"},new String[]{"closing_quantity","closingQuantity"},new String[]{"positive_adjustment","positiveAdjustment"},new String[]{"loss_quantity","lossQuantity"}))result.put(pair[1],quantity(amount(row,pair[0])));
        for(var pair:List.of(new String[]{"opening_value","openingValue"},new String[]{"received_value","receivedValue"},new String[]{"issued_value","issuedValue"},new String[]{"adjustment_value","adjustmentValue"},new String[]{"closing_value","closingValue"},new String[]{"loss_value","lossValue"}))result.put(pair[1],money(amount(row,pair[0])));
        BigDecimal denominator=amount(row,"opening_quantity").add(amount(row,"received_quantity")).add(amount(row,"positive_adjustment"));
        result.put("lossRate",denominator.signum()<=0?null:amount(row,"loss_quantity").multiply(BigDecimal.valueOf(100)).divide(denominator,2,java.math.RoundingMode.HALF_UP).toPlainString());return result;
    }
    public Map<String,Object> losses(SessionUser user,ReportFilter filter) {
        return losses(begin(user,filter,true),filter);
    }
    private Map<String,Object> losses(Context context,ReportFilter filter) {
        var data=periods.losses(context.warehouse,filter,context.range);
        var rows=data.content().stream().map(row->{BigDecimal delta=amount(row,"chenh_lech_so_luong");boolean loss=delta.signum()<0&&Set.of("NATURAL_LOSS","DAMAGED","EXPIRED").contains(row.get("ma_ly_do"));return map("id",id(row,"bien_dong_id"),"product",product(row),"batchCode",row.get("ma_lo"),"locationCode",row.get("ma_vi_tri"),"sourceCode",row.get("ma_phieu_kiem_ke"),"quantityDelta",quantity(delta),"lossQuantity",quantity(loss?delta.negate():BigDecimal.ZERO),"reasonCode",row.get("ma_ly_do"),"reason",row.get("ly_do"),"unitCost",money(amount(row,"don_gia_nhap")),"adjustmentValue",money(delta.multiply(amount(row,"don_gia_nhap"))),"occurredAt",time(row.get("thoi_diem_phat_sinh")),"createdByName",row.get("ten_hien_thi"));}).toList();
        var result=page(context,filter,data,rows);result.put("fromDate",context.range.from().toString());result.put("toDate",context.range.to().toString());
        result.put("summaryByReason",periods.lossSummary(context.warehouse,filter,context.range).stream().map(row->map("unitCode",row.get("ma_don_vi"),"reasonCode",row.get("ma_ly_do"),"decreaseQuantity",quantity(amount(row,"decrease_quantity")),"increaseQuantity",quantity(amount(row,"increase_quantity")),"lossQuantity",quantity(amount(row,"loss_quantity")),"adjustmentValue",money(amount(row,"adjustment_value")))).toList());return result;
    }
    public Map<String,Object> exportSnapshot(SessionUser user,String kind,ReportFilter filter,int maximumRows) {
        var context=begin(user,filter,true);var batch=filter.withPage(0,maximumRows);
        var data=switch(kind){case "inventory"->inventory(context,batch,false);case "expiry"->inventory(context,batch,true);case "low-stock"->lowStock(context,batch);case "period"->period(context,batch);case "losses"->losses(context,batch);default->throw vn.edu.hcmunre.inventory.common.ApiException.notFound();};
        if(((Number)data.get("totalElements")).longValue()>maximumRows)throw vn.edu.hcmunre.inventory.common.ApiException.invalid("File giới hạn "+maximumRows+" dòng. Hãy thu hẹp bộ lọc.");return data;
    }
    private Map<String,Object> metadata(Context context){return map("warehouseId",""+context.warehouse,"warehouseName",stock.warehouse(context.warehouse).get("ten_kho"),"businessDate",context.today.toString(),"generatedAt",context.capturedAt.toString());}
    private Map<String,Object> page(Context context,ReportFilter filter,PageResponse<Map<String,Object>> data,List<Map<String,Object>> rows){var result=metadata(context);result.putAll(map("content",rows,"page",filter.pageNumber(),"size",filter.pageSize(),"totalElements",data.totalElements(),"totalPages",data.totalPages()));return result;}
    private List<Map<String,Object>> summaries(List<Map<String,Object>> rows,boolean prices){return rows.stream().map(row->{var result=map("unitCode",row.get("ma_don_vi"),"physicalQuantity",quantity(amount(row,"physical_quantity")),"eligibleQuantity",quantity(amount(row,"eligible_quantity")));if(prices){result.put("inventoryValue",money(amount(row,"inventory_value")));result.put("eligibleValue",money(amount(row,"eligible_value")));}return result;}).toList();}
}
