package vn.edu.hcmunre.inventory.auth;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

public final class LoginAttemptLimiter {
    private final int maximumAttempts;
    private final Duration window;
    private final int maximumPeers;
    private final Map<String, Window> peers = new HashMap<>();
    public LoginAttemptLimiter(int maximumAttempts, Duration window, int maximumPeers) {
        this.maximumAttempts = maximumAttempts; this.window = window; this.maximumPeers = maximumPeers;
    }
    public synchronized boolean tryAcquire(String peer, Instant now) {
        var current = peers.get(peer);
        if (current != null && !now.isBefore(current.until)) { peers.remove(peer); current = null; }
        if (current == null) {
            if (peers.size() >= maximumPeers) peers.entrySet().removeIf(e -> !now.isBefore(e.getValue().until));
            // Do not evict a blocked live peer: that would let address rotation
            // reopen its quota and make the memory bound ineffective.
            if (peers.size() >= maximumPeers) return false;
            current = new Window(now.plus(window));
            peers.put(peer, current);
        }
        if (current.attempts >= maximumAttempts) return false;
        current.attempts++;
        return true;
    }
    private static final class Window {
        private final Instant until;
        private int attempts;
        private Window(Instant until) { this.until = until; }
    }
}
