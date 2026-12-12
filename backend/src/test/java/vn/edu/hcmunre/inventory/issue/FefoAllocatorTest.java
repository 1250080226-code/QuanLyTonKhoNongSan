package vn.edu.hcmunre.inventory.issue;

import static org.assertj.core.api.Assertions.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.List;
import org.junit.jupiter.api.Test;

class FefoAllocatorTest {
    final LocalDate today=LocalDate.of(2026,11,6);
    FefoAllocator.Candidate lot(long id,int expiry,int received,String quantity,boolean eligible) {
        return new FefoAllocator.Candidate(id,1,today.plusDays(expiry),Instant.parse("2026-11-01T00:00:00Z").plusSeconds(received),new BigDecimal(quantity),0,eligible);
    }
    @Test void fefoSplitsAcrossLotsAndExcludesExpiredOrUnavailableGoods() {
        var candidates=List.of(lot(1,-1,0,"100",true),lot(2,2,1,"30",true),lot(3,4,2,"50",true),lot(4,1,0,"99",false));
        var plan=FefoAllocator.allocate("FEFO",new BigDecimal("60"),today,candidates);
        assertThat(plan).extracting(FefoAllocator.Allocation::lotId).containsExactly(2L,3L);
        assertThat(plan).extracting(FefoAllocator.Allocation::quantity).containsExactly(new BigDecimal("30"),new BigDecimal("30"));
        assertThatThrownBy(()->FefoAllocator.allocate("FEFO",new BigDecimal("81"),today,candidates)).isInstanceOf(FefoAllocator.InsufficientStock.class);
    }
    @Test void fifoUsesReceiptTimeWhileFefoTiesRemainDeterministicAndTodayIsValid() {
        var candidates=List.of(lot(5,4,0,"1.125",true),lot(3,0,10,"2",true),lot(2,0,10,"2",true));
        assertThat(FefoAllocator.allocate("FIFO",new BigDecimal("1"),today,candidates).getFirst().lotId()).isEqualTo(5);
        assertThat(FefoAllocator.allocate("FEFO",new BigDecimal("2.125"),today,candidates)).extracting(FefoAllocator.Allocation::lotId).containsExactly(2L,3L);
        assertThat(candidates.getFirst().quantity()).isEqualByComparingTo("1.125");
    }
}
