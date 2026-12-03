package bg.hristomanov.education.designdebt;

import java.time.Instant;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Отделни концепции; един deployable не означава един domain model. */
public final class CruiseModels {
    private CruiseModels() {}

    public enum Direction { OUTBOUND, INBOUND }
    public enum Status { PENDING, COMPLETED, CANCELLED }

    public record Fare(String id, Direction direction, Instant departure, long cents) {
        public Fare {
            if (id == null || id.isBlank() || cents < 0) {
                throw new IllegalArgumentException("Invalid fare");
            }
            Objects.requireNonNull(direction);
            Objects.requireNonNull(departure);
        }
    }

    public record Search(List<Fare> offers) {
        public Search { offers = List.copyOf(offers); }

        public List<Fare> futureOffers(Instant now) {
            Objects.requireNonNull(now);
            return offers.stream().filter(fare -> fare.departure().isAfter(now)).toList();
        }
    }

    public static final class Selection {
        private final Map<Direction, Fare> fares;

        private Selection(Map<Direction, Fare> fares) {
            this.fares = Map.copyOf(fares);
        }

        public static Selection empty() { return new Selection(Map.of()); }

        // tag::selection-replace[]
        public Selection select(Fare fare) {
            Objects.requireNonNull(fare);
            Map<Direction, Fare> next = new EnumMap<>(Direction.class);
            next.putAll(fares);
            next.put(fare.direction(), fare);
            return new Selection(next);
        }
        // end::selection-replace[]

        public Map<Direction, Fare> fares() { return fares; }

        public boolean complete() {
            return fares.containsKey(Direction.OUTBOUND) && fares.containsKey(Direction.INBOUND);
        }

        public long totalCents() {
            return fares.values().stream().mapToLong(Fare::cents).reduce(0L, Math::addExact);
        }
    }

    public static final class Booking {
        private final String id;
        private final Selection selection;
        private final long totalCents;
        private final Status status;

        private Booking(String id, Selection selection, Status status) {
            if (id == null || id.isBlank() || !selection.complete()) {
                throw new IllegalArgumentException("Booking requires complete selection");
            }
            this.id = id;
            this.selection = selection;
            this.totalCents = selection.totalCents();
            this.status = status;
        }

        public static Booking create(String id, Selection selection) {
            return new Booking(id, Objects.requireNonNull(selection), Status.PENDING);
        }

        public Booking transition(Status target) {
            if (status != Status.PENDING || (target != Status.COMPLETED && target != Status.CANCELLED)) {
                throw new IllegalStateException("Invalid booking transition");
            }
            return new Booking(id, selection, target);
        }

        public String id() { return id; }
        public Selection selection() { return selection; }
        public long totalCents() { return totalCents; }
        public Status status() { return status; }
    }

    public record LegacyFare(Fare fare, boolean selected) {
        public LegacyFare { Objects.requireNonNull(fare); }
    }

    /** Миграция на snapshot; конфликтът отива за reconciliation, не се скрива. */
    public static Selection migrate(List<LegacyFare> legacy) {
        Selection result = Selection.empty();
        for (LegacyFare item : List.copyOf(legacy)) {
            if (!item.selected()) continue;
            if (result.fares().containsKey(item.fare().direction())) {
                throw new IllegalArgumentException("Ambiguous legacy selection");
            }
            result = result.select(item.fare());
        }
        return result;
    }
}
