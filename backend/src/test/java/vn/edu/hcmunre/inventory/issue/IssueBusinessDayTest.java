package vn.edu.hcmunre.inventory.issue;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import vn.edu.hcmunre.inventory.auth.*;
import vn.edu.hcmunre.inventory.common.ApiException;
import vn.edu.hcmunre.inventory.inventory.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class IssueBusinessDayTest {
    final IssueRepository issues=mock(IssueRepository.class);
    final DocumentRepository documents=mock(DocumentRepository.class);
    final StockRepository stock=mock(StockRepository.class);
    final StockSupport support=mock(StockSupport.class);
    final InventoryLock locks=mock(InventoryLock.class);
    final vn.edu.hcmunre.inventory.request.RequestIssueLink link=mock(vn.edu.hcmunre.inventory.request.RequestIssueLink.class);
    final SessionUser user=new SessionUser(1,"test","test",Set.of(RoleCode.ROLE_WAREHOUSE_MANAGER),Set.of(1L),0);
    final Map<String,Object> header=new HashMap<>();
    final Map<String,Object> candidate=new HashMap<>();
    final Instant before=Instant.parse("2026-11-06T16:59:59.999Z"),after=Instant.parse("2026-11-06T17:00:00Z");

    IssueBusinessDayTest(){
        header.putAll(Map.of("kho_id",1L,"phieu_xuat_id",11L,"khach_hang_id",8L,"trang_thai","DRAFT","phien_ban",0L));
        when(documents.header(any(),eq(11L),anyBoolean())).thenReturn(header);
        when(documents.viewHeader(any(),anyMap(),eq(user))).thenReturn(new HashMap<>());
        when(support.access(user,1L)).thenReturn(user);
        when(support.activeProduct(2L)).thenReturn(Map.of("so_chu_so_thap_phan",3,"nguyen_tac_xuat","FEFO"));
        when(support.today()).thenReturn(LocalDate.of(2026,11,6));
        when(support.now()).thenReturn(before,after);
        when(issues.lines(11L)).thenReturn(List.of(Map.of("san_pham_id",2L,"chi_tiet_xuat_id",12L,"so_luong_yeu_cau",BigDecimal.ONE)),List.of());
        candidate.putAll(Map.of("lo_hang_id",3L,"vi_tri_id",4L,"han_su_dung",Date.valueOf("2026-11-06"),"thoi_diem_ghi_so",Timestamp.valueOf("2026-11-01 03:00:00"),"so_luong_ton",BigDecimal.TEN,"phien_ban",0L,"eligible",1));
        when(stock.candidates(eq(1L),eq(2L),any(LocalDate.class))).thenAnswer(invocation->{
            var row=new HashMap<>(candidate);if(((Date)row.get("han_su_dung")).toLocalDate().isBefore(invocation.getArgument(2,LocalDate.class)))row.put("eligible",0);return List.of(row);
        });
        when(link.held(anyLong(),anyLong(),any())).thenReturn(BigDecimal.ZERO);
        when(issues.allocation(12L,3L,4L,BigDecimal.ONE,0L)).thenReturn(13L);
        when(issues.allocations(12L)).thenReturn(List.of(Map.of("phan_bo_xuat_id",13L,"lo_hang_id",3L,"vi_tri_id",4L,"so_luong",BigDecimal.ONE,"phien_ban_ton_da_xem",0L)));
    }
    @ParameterizedTest @ValueSource(strings={"AUTO","MANUAL"})
    void expiryValidationAndLedgerUseOneCapturedBusinessDay(String mode){
        header.put("che_do_phan_bo",mode);
        new IssueService(issues,documents,stock,support,locks,link).action(user,11,"0",true);
        var time=ArgumentCaptor.forClass(Instant.class);
        verify(stock).change(eq(3L),eq(4L),eq(BigDecimal.ONE.negate()),eq(0L),eq("phan_bo_xuat_id"),eq(13L),eq(1L),time.capture());
        assertThat(time.getValue()).isEqualTo(before);
        verify(stock).candidates(1L,2L,LocalDate.of(2026,11,6));
        verify(support,times(1)).now();
    }
    @Test void capturesTheDateAfterWaitingForProductLocks(){
        header.put("che_do_phan_bo","AUTO");
        var clock=new AtomicReference<>(before);
        when(support.now()).thenAnswer(invocation->clock.get());
        doAnswer(invocation->{clock.set(after);return null;}).when(locks).products(eq(1L),anyCollection());
        assertThatThrownBy(()->new IssueService(issues,documents,stock,support,locks,link).action(user,11,"0",true)).isInstanceOf(ApiException.class);
        verify(stock).candidates(1L,2L,LocalDate.of(2026,11,7));
        verify(stock,never()).change(anyLong(),anyLong(),any(),anyLong(),anyString(),anyLong(),anyLong(),any());
    }
}
