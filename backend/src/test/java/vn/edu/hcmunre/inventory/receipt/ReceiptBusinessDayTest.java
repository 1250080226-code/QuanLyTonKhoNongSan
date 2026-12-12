package vn.edu.hcmunre.inventory.receipt;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import vn.edu.hcmunre.inventory.auth.*;
import vn.edu.hcmunre.inventory.inventory.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class ReceiptBusinessDayTest {
    @Test void receiptValidationKeepsTheCapturedDayWhenTheClockAdvances(){
        var receipts=mock(ReceiptRepository.class);var stock=mock(StockRepository.class);var support=mock(StockSupport.class);var locks=mock(InventoryLock.class);
        var user=new SessionUser(1,"test","test",Set.of(RoleCode.ROLE_WAREHOUSE_MANAGER),Set.of(1L),0);
        var header=Map.<String,Object>of("kho_id",1L,"phieu_nhap_id",11L,"nha_cung_cap_id",8L,"trang_thai","DRAFT","phien_ban",0L,"nguoi_tao",1L);
        var line=new HashMap<String,Object>();line.putAll(Map.of("san_pham_id",2L,"vi_tri_id",4L,"lo_hang_id",3L,"chi_tiet_nhap_id",12L,"ngay_san_xuat",Date.valueOf("2026-11-06"),"han_su_dung",Date.valueOf("2026-11-06"),"so_luong",BigDecimal.ONE,"don_gia_nhap",BigDecimal.ONE));
        var eventTime=Instant.parse("2026-11-06T16:59:59.999Z");
        when(receipts.header(eq(11L),anyBoolean())).thenReturn(header);
        when(receipts.lines(11L)).thenReturn(List.of(line),List.of());
        when(support.access(user,1L)).thenReturn(user);
        when(support.activeProduct(2L)).thenReturn(Map.of("so_chu_so_thap_phan",3));
        when(support.now()).thenReturn(eventTime);
        when(support.today()).thenReturn(LocalDate.of(2026,11,7));
        new ReceiptService(receipts,stock,support,locks).action(user,11,"0",true);
        verify(stock).receive(3L,4L,BigDecimal.ONE,12L,1L,eventTime);
        verify(support,never()).today();
    }
}
