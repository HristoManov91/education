package bg.hristomanov.education.pst;

import java.util.*;

/** Trusted actor and approval supplied by authenticated application, never model or retrieved document. */
public final class SalesBoundary {
    public record Actor(String accountId, boolean canPurchase) {}
    public record Proposal(String accountId, long priceCents) {}
    public record Approval(String accountId, long priceCents, boolean approved) {}
    public record Order(String accountId, long priceCents) {}
    private final List<Order> orders = new ArrayList<>();
    public synchronized Optional<Order> purchase(Actor actor, Proposal proposal, Approval approval) {
        if (actor == null || proposal == null || approval == null
                || actor.accountId() == null || actor.accountId().isBlank() || !actor.canPurchase()
                || !actor.accountId().equals(proposal.accountId()) || !actor.accountId().equals(approval.accountId())
                || !approval.approved() || proposal.priceCents() != approval.priceCents()
                || proposal.priceCents() < 450_000 || proposal.priceCents() > 500_000)
            return Optional.empty();
        Order order = new Order(actor.accountId(), proposal.priceCents());
        orders.add(order);
        return Optional.of(order);
    }
    public synchronized List<Order> orders() { return List.copyOf(orders); }
    /** Public projection intentionally does not accept arbitrary provider metadata. */
    public Map<String,String> publicStatus(String requestId, boolean accepted) {
        if (requestId == null || !requestId.matches("[A-Za-z0-9_-]{1,64}"))
            throw new IllegalArgumentException("Invalid request ID");
        return Map.of("requestId", requestId, "status", accepted ? "accepted" : "denied");
    }
}
