package vn.edu.hcmunre.inventory.report;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hcmunre.inventory.auth.SessionUser;
import vn.edu.hcmunre.inventory.common.ApiException;
import vn.edu.hcmunre.inventory.count.CountService;
import vn.edu.hcmunre.inventory.issue.IssueService;
import vn.edu.hcmunre.inventory.receipt.ReceiptService;
import vn.edu.hcmunre.inventory.inventory.*;
import static vn.edu.hcmunre.inventory.report.ExportTable.*;

@Service @Transactional(readOnly=true)
public class ExportDataService {
    private static final Map<String,String> REPORTS=Map.of("inventory","Tồn kho hiện tại","expiry","Hàng cận hạn / hết hạn","low-stock","Dưới tồn tối thiểu","period","Nhập – xuất – tồn theo kỳ","losses","Hao hụt và điều chỉnh");
    private static final Map<String,String> REASONS=Map.of("NATURAL_LOSS","Hao hụt tự nhiên","DAMAGED","Hư hỏng","EXPIRED","Hết hạn","COUNT_ERROR","Sai số kiểm đếm","OTHER","Lý do khác");
    private static final Map<String,String> QUALITY=Map.of("AVAILABLE","Đạt chất lượng","QUARANTINED","Đang cách ly","DAMAGED","Hư hỏng");
    private final ReportService reports;private final StockRepository stock;private final InventoryLock locks;
    private final ReceiptService receipts;private final IssueService issues;private final CountService counts;
    private final int maximumRows;
    public ExportDataService(ReportService reports,StockRepository stock,InventoryLock locks,ReceiptService receipts,IssueService issues,CountService counts,@Value("${app.exports.max-rows:5000}") int maximumRows){this.reports=reports;this.stock=stock;this.locks=locks;this.receipts=receipts;this.issues=issues;this.counts=counts;if(maximumRows<1||maximumRows>5000)throw new IllegalArgumentException("Export row limit must be 1..5000");this.maximumRows=maximumRows;}
    public ExportTable report(SessionUser user,String kind,ReportFilter filter) {
        if(!REPORTS.containsKey(kind))throw ApiException.notFound();var first=reports.exportSnapshot(user,kind,filter,maximumRows);var rows=maps(first.get("content"));
        var metadata=new LinkedHashMap<String,String>();metadata.put("Kho",value(first,"warehouseName"));metadata.put("Ngày nghiệp vụ",value(first,"businessDate"));metadata.put("Thời điểm",localTime(value(first,"generatedAt")));
        if(first.containsKey("fromDate"))metadata.put("Kỳ",value(first,"fromDate")+" đến "+value(first,"toDate"));
        if(filter.product()!=null)metadata.put("Nông sản lọc",value(stock.product(filter.product()),"ten_san_pham"));
        if(filter.location()!=null&&!kind.equals("low-stock"))metadata.put("Vị trí lọc",value(stock.location(filter.location()),"ma_vi_tri"));
        if(Set.of("inventory","expiry").contains(kind)&&filter.qualityStatus()!=null&&!filter.qualityStatus().isBlank())metadata.put("Chất lượng lọc",QUALITY.get(filter.qualityStatus()));
        if(kind.equals("expiry"))metadata.put("Phạm vi hạn","Còn dưới "+filter.expiryDays()+" ngày; "+(Boolean.TRUE.equals(filter.includeExpired())?"kèm":"không kèm")+" hàng đã hết hạn");
        if(kind.equals("losses"))metadata.put("Lý do lọc",filter.reasonCode()==null||filter.reasonCode().isBlank()?"Tất cả":REASONS.get(filter.reasonCode()));
        metadata.put("Đối chiếu","Không cộng số lượng khác đơn vị. Giá trị theo giá nhập gốc từng lô; không phải doanh thu.");
        return reportTable(kind,rows,metadata);
    }
    private ExportTable reportTable(String kind,List<Map<String,Object>> data,Map<String,String> metadata) {
        var columns=new ArrayList<>(List.of(text("Mã nông sản",20),text("Tên nông sản",36),text("Đơn vị",12)));var rows=new ArrayList<List<String>>();
        switch(kind) {
            case "inventory","expiry" -> columns.addAll(List.of(text("Lô",38),text("Vị trí",18),text("Hạn dùng",16),text("Chất lượng",24),quantity("Tồn vật lý"),quantity("Có thể xuất"),money("Đơn giá (VND)"),money("Giá trị tồn (VND)")));
            case "low-stock" -> columns.addAll(List.of(quantity("Tồn vật lý"),quantity("Có thể xuất"),quantity("Ngưỡng tối thiểu"),quantity("Thiếu so với ngưỡng")));
            case "period" -> {for(String title:List.of("Đầu kỳ","Nhập","Xuất","Điều chỉnh","Cuối kỳ","Điều chỉnh tăng","Hao hụt"))columns.add(quantity(title));columns.add(money("Tỷ lệ hao hụt (%)"));for(String title:List.of("Giá trị đầu kỳ","Giá trị nhập","Giá trị xuất","Giá trị điều chỉnh","Giá trị cuối kỳ","Giá trị hao hụt"))columns.add(money(title+" (VND)"));}
            case "losses" -> columns.addAll(List.of(text("Lô",38),text("Vị trí",18),text("Chứng từ",38),text("Thời điểm (Việt Nam)",24),text("Lý do",26),text("Giải thích",60),quantity("Điều chỉnh"),quantity("Hao hụt"),money("Đơn giá (VND)"),money("Giá trị điều chỉnh (VND)"),text("Người ghi",26)));
            default -> throw ApiException.notFound();
        }
        for(var item:data) {
            var product=object(item.get("product"));var row=new ArrayList<>(List.of(value(product,"code"),value(product,"name"),value(product,"unitCode")));
            switch(kind) {
                case "inventory","expiry" -> row.addAll(List.of(value(item,"batchCode"),value(item,"locationCode"),value(item,"expiryDate"),QUALITY.get(value(item,"qualityStatus")),value(item,"quantityOnHand"),value(item,"eligibleQuantity"),value(item,"unitCost"),value(item,"value")));
                case "low-stock" -> add(row,item,"quantityOnHand","eligibleQuantity","safetyStock","shortage");
                case "period" -> add(row,item,"openingQuantity","receivedQuantity","issuedQuantity","adjustmentQuantity","closingQuantity","positiveAdjustment","lossQuantity","lossRate","openingValue","receivedValue","issuedValue","adjustmentValue","closingValue","lossValue");
                case "losses" -> row.addAll(List.of(value(item,"batchCode"),value(item,"locationCode"),value(item,"sourceCode"),localTime(value(item,"occurredAt")),REASONS.get(value(item,"reasonCode")),value(item,"reason"),value(item,"quantityDelta"),value(item,"lossQuantity"),value(item,"unitCost"),value(item,"adjustmentValue"),value(item,"createdByName")));
                default -> throw ApiException.notFound();
            }rows.add(row);
        }
        var tones=Set.of("inventory","expiry").contains(kind)?data.stream().map(row->{long days=((Number)row.get("daysToExpiry")).longValue();return days<0?Tone.EXPIRED:days<7?Tone.CRITICAL:days<30?Tone.CAUTION:Tone.NORMAL;}).toList():List.<Tone>of();
        if(!tones.isEmpty())metadata.put("Màu hạn dùng","Đỏ: hết hạn; cam: dưới 7 ngày; vàng: từ 7 đến dưới 30 ngày.");
        return new ExportTable(REPORTS.get(kind),columns,rows,metadata,tones,Map.of(),List.of());
    }
    public ExportTable document(SessionUser user,String resource,long id) {
        locks.stockGate();var data=switch(resource){case "receipts"->receipts.get(user,id);case "issues"->issues.get(user,id);case "stock-counts"->counts.get(user,id);default->throw ApiException.notFound();};
        if(!"POSTED".equals(data.get("status")))throw StockSupport.conflict("DOCUMENT_NOT_POSTED","Chỉ xuất file của phiếu đã ghi sổ.");
        String title=switch(resource){case "receipts"->"Phiếu nhập kho";case "issues"->"Phiếu xuất kho";default->"Biên bản kiểm kê";};
        var metadata=new LinkedHashMap<String,String>();metadata.put("Kho",value(data,"warehouseName"));metadata.put("Trạng thái","Đã ghi sổ");metadata.put("Người lập",value(data,"createdByName"));metadata.put("Ngày lập",localTime(value(data,"createdAt")));metadata.put("Ghi sổ lúc",localTime(value(data,"postedAt")));
        if(data.containsKey("supplierName"))metadata.put("Nhà cung cấp",value(data,"supplierName"));if(data.containsKey("customerName"))metadata.put("Khách hàng",value(data,"customerName"));if(!value(data,"manualReason").isBlank())metadata.put("Lý do chọn lô",value(data,"manualReason"));if(!value(data,"note").isBlank())metadata.put("Ghi chú",value(data,"note"));
        var lines=maps(data.get("lines"));boolean count=resource.equals("stock-counts"),issue=resource.equals("issues");
        boolean prices=lines.stream().anyMatch(line->line.containsKey("unitCost")||maps(line.get("allocations")).stream().anyMatch(allocation->allocation.containsKey("unitCost")));
        var columns=new ArrayList<>(List.of(text("Nông sản / ĐVT",36),text("Lô",32),text("Vị trí",14)));
        if(count)columns.addAll(List.of(quantity("Sổ sách"),quantity("Thực tế"),quantity("Chênh lệch"),text("Lý do",40)));else columns.addAll(List.of(text("Ngày sản xuất / HSD",24),quantity("Số lượng")));
        if(prices)columns.addAll(List.of(money("Đơn giá (VND)"),money(count?"Giá trị chênh lệch":"Thành tiền (VND)")));
        var rows=new ArrayList<List<String>>();
        for(var line:lines){var product=object(line.get("product"));var allocations=issue?maps(line.get("allocations")):List.of(line);
            for(var allocation:allocations){var row=new ArrayList<>(List.of(value(product,"code")+"\n"+value(product,"name")+" · "+value(product,"unitCode"),value(allocation,"batchCode"),value(allocation,"locationCode")));
                if(count)row.addAll(List.of(value(line,"bookQuantity"),value(line,"countedQuantity"),value(line,"variance"),REASONS.getOrDefault(value(line,"reasonCode"),"")+(value(line,"reason").isBlank()?"":"\n"+value(line,"reason"))));
                else row.addAll(List.of((issue?"":value(line,"manufacturedDate")+"\n")+value(allocation,"expiryDate"),value(allocation,"quantity")));
                if(prices)row.addAll(List.of(value(allocation,"unitCost"),value(count?line:allocation,count?"varianceValue":"lineTotal")));rows.add(row);
            }
        }if(rows.size()>maximumRows)throw ApiException.invalid("File giới hạn "+maximumRows+" dòng. Hãy thu hẹp bộ lọc.");
        var totals=new LinkedHashMap<String,String>();
        if(prices) {
            var total=rows.stream().map(row->new java.math.BigDecimal(row.getLast())).reduce(java.math.BigDecimal.ZERO,java.math.BigDecimal::add).setScale(2,java.math.RoundingMode.HALF_UP);
            totals.put(count?"Tổng giá trị chênh lệch (VND)":issue?"Tổng giá vốn xuất (VND)":"Tổng tiền nhập (VND)",total.toPlainString());
        }
        return new ExportTable(title+" · "+value(data,"code"),columns,rows,metadata,List.of(),totals,List.of("Người lập phiếu","Thủ kho",count?"Đại diện kiểm kê":"Người giao / nhận","Người duyệt"));
    }
    private static void add(List<String> row,Map<String,Object> source,String... keys){for(String key:keys)row.add(value(source,key));}
    private static String value(Map<String,Object> row,String key){return row.get(key)==null?"":row.get(key).toString();}
    private static String localTime(String value){return value.isBlank()?"":DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss").withZone(ZoneId.of("Asia/Ho_Chi_Minh")).format(Instant.parse(value));}
    @SuppressWarnings("unchecked") private static Map<String,Object> object(Object value){return (Map<String,Object>)value;}
    @SuppressWarnings("unchecked") private static List<Map<String,Object>> maps(Object value){return value==null?List.of():(List<Map<String,Object>>)value;}
}
