package vn.edu.hcmunre.inventory.report;

import java.time.*;
import org.junit.jupiter.api.Test;
import vn.edu.hcmunre.inventory.common.ApiException;
import static org.assertj.core.api.Assertions.*;

class ReportFilterTest {
    private ReportFilter filter(LocalDate from,LocalDate to){return new ReportFilter("1",null,null,from,to,null,null,null,null,null,null,null);}
    @Test void periodIncludesWholeVietnameseDayAsHalfOpenUtcRange(){var range=filter(LocalDate.of(2026,11,6),LocalDate.of(2026,11,6)).range(LocalDate.of(2026,11,6));assertThat(range.start()).isEqualTo(LocalDateTime.parse("2026-11-05T17:00:00"));assertThat(range.end()).isEqualTo(LocalDateTime.parse("2026-11-06T17:00:00"));}
    @Test void rejectsReversedAndUnboundedPeriods(){assertThatThrownBy(()->filter(LocalDate.of(2026,11,7),LocalDate.of(2026,11,6)).range(LocalDate.of(2026,11,6))).isInstanceOf(ApiException.class);assertThatThrownBy(()->filter(LocalDate.of(2020,1,1),LocalDate.of(2026,11,6)).range(LocalDate.of(2026,11,6))).isInstanceOf(ApiException.class);}
    @Test void expiryChangesAtVietnameseMidnightWithTheSameUtcClock(){
        var before=new vn.edu.hcmunre.inventory.inventory.StockSupport(null,Clock.fixed(Instant.parse("2026-11-06T16:59:59Z"),ZoneOffset.UTC));var after=new vn.edu.hcmunre.inventory.inventory.StockSupport(null,Clock.fixed(Instant.parse("2026-11-06T17:00:00Z"),ZoneOffset.UTC));
        var lot=new vn.edu.hcmunre.inventory.issue.FefoAllocator.Candidate(1,1,LocalDate.of(2026,11,6),Instant.parse("2026-11-01T00:00:00Z"),java.math.BigDecimal.ONE,0,true);
        assertThat(vn.edu.hcmunre.inventory.issue.FefoAllocator.allocate("FEFO",java.math.BigDecimal.ONE,before.today(),java.util.List.of(lot))).hasSize(1);
        assertThatThrownBy(()->vn.edu.hcmunre.inventory.issue.FefoAllocator.allocate("FEFO",java.math.BigDecimal.ONE,after.today(),java.util.List.of(lot))).isInstanceOf(vn.edu.hcmunre.inventory.issue.FefoAllocator.InsufficientStock.class);
    }
}
