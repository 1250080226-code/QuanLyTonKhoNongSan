package vn.edu.hcmunre.inventory.auth;

import static org.assertj.core.api.Assertions.*;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class LoginAttemptLimiterTest {
    @Test
    void boundsAttemptsByPeerAndResetsAfterWindow() {
        var start = Instant.parse("2026-11-06T03:00:00Z");
        var limiter = new LoginAttemptLimiter(2, Duration.ofMinutes(15), 3);
        assertThat(limiter.tryAcquire("peer-a", start)).isTrue();
        assertThat(limiter.tryAcquire("peer-a", start.plusSeconds(1))).isTrue();
        assertThat(limiter.tryAcquire("peer-a", start.plusSeconds(2))).isFalse();
        assertThat(limiter.tryAcquire("peer-b", start.plusSeconds(2))).isTrue();
        assertThat(limiter.tryAcquire("peer-a", start.plusSeconds(900))).isTrue();
    }

    @Test
    void boundsMemoryWithoutEvictingBlockedPeersToBypassLimit() {
        var now = Instant.parse("2026-11-06T03:00:00Z");
        var limiter = new LoginAttemptLimiter(1, Duration.ofMinutes(15), 2);
        assertThat(limiter.tryAcquire("a", now)).isTrue();
        assertThat(limiter.tryAcquire("b", now)).isTrue();
        assertThat(limiter.tryAcquire("c", now)).isFalse();
        assertThat(limiter.tryAcquire("a", now)).isFalse();
        assertThat(limiter.tryAcquire("c", now.plusSeconds(901))).isTrue();
    }
}
