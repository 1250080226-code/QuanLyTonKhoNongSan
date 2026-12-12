package vn.edu.hcmunre.inventory.issue;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

public final class FefoAllocator {
    private FefoAllocator() {}
    public record Candidate(long lotId,long locationId,LocalDate expiryDate,Instant receivedAt,BigDecimal quantity,long balanceVersion,boolean eligible) {}
    public record Allocation(long lotId,long locationId,BigDecimal quantity,long balanceVersion) {}
    public static final class InsufficientStock extends RuntimeException {
        public final BigDecimal available;
        InsufficientStock(BigDecimal available) { super("Insufficient eligible stock");this.available=available; }
    }
    public static List<Allocation> allocate(String strategy,BigDecimal requested,LocalDate date,List<Candidate> candidates) {
        if (!Set.of("FEFO","FIFO").contains(strategy) || requested.signum() <= 0) throw new IllegalArgumentException("Invalid allocation request");
        Comparator<Candidate> order=Comparator.comparing(Candidate::receivedAt).thenComparingLong(Candidate::lotId).thenComparingLong(Candidate::locationId);
        if (strategy.equals("FEFO")) order=Comparator.comparing(Candidate::expiryDate).thenComparing(order);
        var eligible=candidates.stream().filter(row -> row.eligible && row.quantity.signum()>0 && !row.expiryDate.isBefore(date)).sorted(order).toList();
        var result=new ArrayList<Allocation>();
        BigDecimal remaining=requested;
        for (var row:eligible) {
            BigDecimal take=remaining.min(row.quantity);
            result.add(new Allocation(row.lotId,row.locationId,take,row.balanceVersion));
            remaining=remaining.subtract(take);
            if (remaining.signum()==0) return List.copyOf(result);
        }
        throw new InsufficientStock(requested.subtract(remaining));
    }
}
