package bg.hristomanov.education.aisecurity;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** Synthetic in-memory trust boundary; not an HTTP endpoint or a model. */
public final class BookingGateway {
    public static final String READ = "booking:read";
    public static final String CANCEL = "booking:cancel";
    public record Actor(String tenant, String subject, Set<String> scopes) {
        public Actor {
            if (tenant == null || tenant.isBlank() || subject == null || subject.isBlank()) {
                throw new SecurityException("Missing identity");
            }
            scopes = Set.copyOf(scopes);
        }
    }
    public record Booking(String id, String tenant, String owner, Instant startsAt,
                          boolean cancelled, long version) {}
    public record BookingView(String id, Instant startsAt, boolean cancelled) {}
    public record Pending(UUID id, String bookingId, Instant expiresAt) {}
    private record Grant(Pending pending, String tenant, String subject, long version) {}

    private final Map<String, Booking> bookings = new HashMap<>();
    private final Map<UUID, Grant> grants = new HashMap<>();
    private final Clock clock;
    private static final Duration TTL = Duration.ofMinutes(5);
    private static final int MAX_PENDING = 100;

    public BookingGateway(Clock clock, Booking... initial) {
        this.clock = Objects.requireNonNull(clock);
        for (Booking booking : initial) {
            if (bookings.putIfAbsent(booking.id(), booking) != null) {
                throw new IllegalArgumentException("Duplicate booking ID");
            }
        }
    }

    private Booking authorized(Actor actor, String id, String scope) {
        if (actor == null || !actor.scopes().contains(scope)) throw denied();
        if (id == null || !id.matches("[A-Z0-9-]{1,32}")) throw denied();
        var booking = bookings.get(id);
        if (booking == null || !booking.tenant().equals(actor.tenant())
                || !booking.owner().equals(actor.subject())) throw denied();
        return booking;
    }
    private static SecurityException denied() {
        return new SecurityException("Operation denied");
    }
    private void cancellable(Booking booking, Instant now) {
        if (booking.cancelled() || booking.startsAt().isBefore(now.plus(Duration.ofHours(24)))) {
            throw denied();
        }
    }
    private static BookingView view(Booking booking) {
        return new BookingView(booking.id(), booking.startsAt(), booking.cancelled());
    }
    public synchronized BookingView read(Actor actor, String id) {
        return view(authorized(actor, id, READ));
    }
    public synchronized Pending requestCancellation(Actor actor, String id) {
        var booking = authorized(actor, id, CANCEL);
        var now = clock.instant();
        cancellable(booking, now);
        grants.values().removeIf(g -> !now.isBefore(g.pending().expiresAt()));
        if (grants.size() >= MAX_PENDING) throw denied();
        var pending = new Pending(UUID.randomUUID(), id, now.plus(TTL));
        grants.put(pending.id(), new Grant(pending, actor.tenant(), actor.subject(), booking.version()));
        return pending;
    }

    /** Only the separately authenticated approval UI/controller may call this, never the agent. */
    public synchronized BookingView approveAndCancel(Actor actor, UUID approvalId) {
        var grant = grants.get(approvalId);
        if (actor == null || grant == null || !grant.tenant().equals(actor.tenant())
                || !grant.subject().equals(actor.subject())) throw denied();
        // Burn a same-owner approval on attempt. All checks and mutation share one lock.
        grants.remove(approvalId);
        var now = clock.instant();
        if (!now.isBefore(grant.pending().expiresAt())) throw denied();
        var booking = authorized(actor, grant.pending().bookingId(), CANCEL);
        if (booking.version() != grant.version()) throw denied();
        cancellable(booking, now);
        var updated = new Booking(booking.id(), booking.tenant(), booking.owner(),
                booking.startsAt(), true, booking.version() + 1);
        bookings.put(updated.id(), updated);
        return view(updated);
    }
}
