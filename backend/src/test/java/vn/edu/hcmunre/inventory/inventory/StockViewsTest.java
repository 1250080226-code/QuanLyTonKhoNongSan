package vn.edu.hcmunre.inventory.inventory;

import java.sql.Timestamp;
import java.util.TimeZone;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class StockViewsTest {
    @Test void sqlServerUtcDateTimeIsIndependentOfJvmTimezone() {
        var original=TimeZone.getDefault();
        try {
            for(String zone:new String[]{"Asia/Ho_Chi_Minh","UTC","America/New_York"}) {
                TimeZone.setDefault(TimeZone.getTimeZone(zone));
                assertThat(StockViews.time(Timestamp.valueOf("2026-11-06 03:00:00"))).as(zone).isEqualTo("2026-11-06T03:00:00Z");
            }
        }finally {TimeZone.setDefault(original);}
    }
}
