package vn.edu.hcmunre.inventory.catalog;

import static org.assertj.core.api.Assertions.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import vn.edu.hcmunre.inventory.common.ApiException;

class ProductSeasonalityTest {
    @Test void acceptsSortedDisjointAndCrossYearMonths() {
        assertThat(ProductSeasonality.months("MONTHLY", List.of(11,12,1,2))).containsExactly(1,2,11,12);
        assertThat(ProductSeasonality.months("YEAR_ROUND", null)).isEmpty();
        assertThat(ProductSeasonality.months("UNSPECIFIED", List.of())).isEmpty();
    }
    @Test void rejectsAmbiguousAndInvalidSchedules() {
        for (var months : List.of(List.<Integer>of(), List.of(0), List.of(13), List.of(1,1))) {
            assertThatThrownBy(() -> ProductSeasonality.months("MONTHLY", months)).isInstanceOf(ApiException.class);
        }
        assertThatThrownBy(() -> ProductSeasonality.months("MONTHLY", null)).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> ProductSeasonality.months("MONTHLY", Arrays.asList(1,null))).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> ProductSeasonality.months("YEAR_ROUND", List.of(1))).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> ProductSeasonality.months("UNSPECIFIED", List.of(1))).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> ProductSeasonality.months("AUTO", List.of(1))).isInstanceOf(ApiException.class);
    }
}
