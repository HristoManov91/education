package bg.hristomanov.education.designdebt;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import static bg.hristomanov.education.designdebt.CruiseModels.*;
import static org.junit.jupiter.api.Assertions.*;

class CruiseModelsTest {
    private static final Instant NOW = Instant.parse("2026-01-01T10:00:00Z");
    private static final Fare OUT = new Fare("out", Direction.OUTBOUND, NOW.plusSeconds(60), 1000);
    private static final Fare IN = new Fare("in", Direction.INBOUND, NOW.plusSeconds(120), 2000);
    private static final Fare OTHER = new Fare("other", Direction.OUTBOUND, NOW.plusSeconds(180), 1500);

    private Selection complete() { return Selection.empty().select(OUT).select(IN); }

    @Test void searchStrictlyExcludesPastAndNow() {
        Fare past = new Fare("past", Direction.OUTBOUND, NOW.minusSeconds(1), 1000);
        Fare now = new Fare("now", Direction.INBOUND, NOW, 1000);
        assertEquals(List.of(OUT), new Search(List.of(past, now, OUT)).futureOffers(NOW));
    }

    @Test void badSearchReuseHidesHistoricalBooking() {
        // Реалистичен bad вариант: history извиква същия future filter като search.
        Booking booking = Booking.create("b", complete());
        Instant later = NOW.plusSeconds(1000);
        Search shared = new Search(List.copyOf(booking.selection().fares().values()));
        assertTrue(shared.futureOffers(later).isEmpty());
        assertEquals(2, booking.selection().fares().size());
        assertEquals(3000, booking.totalCents());
    }

    @Test void searchCopiesMutableInput() {
        List<Fare> source = new ArrayList<>(List.of(OUT));
        Search search = new Search(source);
        source.clear();
        assertEquals(List.of(OUT), search.futureOffers(NOW));
    }

    @Test void invalidFareRejected() {
        assertThrows(IllegalArgumentException.class, () -> new Fare("", Direction.OUTBOUND, NOW, 1));
        assertThrows(IllegalArgumentException.class, () -> new Fare("x", Direction.OUTBOUND, NOW, -1));
        assertThrows(NullPointerException.class, () -> new Fare("x", null, NOW, 1));
    }

    @Test void legacyFlagsCanRepresentTwoSelectedOutboundFares() {
        List<LegacyFare> bad = List.of(new LegacyFare(OUT, true), new LegacyFare(OTHER, true));
        assertEquals(2, bad.stream().filter(LegacyFare::selected).count());
        assertThrows(IllegalArgumentException.class, () -> migrate(bad));
    }

    @Test void replacingFareChangesOnlyOneDirectionAndPreservesPreviousSnapshot() {
        Selection first = complete();
        Selection second = first.select(OTHER);
        assertEquals(OUT, first.fares().get(Direction.OUTBOUND));
        assertEquals(OTHER, second.fares().get(Direction.OUTBOUND));
        assertEquals(IN, second.fares().get(Direction.INBOUND));
        assertEquals(2, second.fares().size());
        assertEquals(3500, second.totalCents());
    }

    @Test void mapCannotBeMutatedOutsideSelection() {
        Selection selected = complete();
        assertThrows(UnsupportedOperationException.class, () -> selected.fares().clear());
    }

    @Test void draftCannotCreateBooking() {
        assertFalse(Selection.empty().complete());
        assertFalse(Selection.empty().select(OUT).complete());
        assertThrows(IllegalArgumentException.class, () -> Booking.create("b", Selection.empty().select(OUT)));
    }

    @Test void completeSelectionHasExactPrice() {
        assertTrue(complete().complete());
        assertEquals(3000, complete().totalCents());
    }

    @Test void priceOverflowIsNotSilent() {
        Fare huge = new Fare("huge", Direction.OUTBOUND, NOW, Long.MAX_VALUE);
        Selection selection = Selection.empty().select(huge).select(IN);
        assertThrows(ArithmeticException.class, selection::totalCents);
        assertThrows(ArithmeticException.class, () -> Booking.create("b", selection));
    }

    @Test void bookingKeepsOriginalSnapshotAfterSelectionChanges() {
        Selection initial = complete();
        Booking booked = Booking.create("b", initial);
        Selection changed = initial.select(OTHER);
        assertEquals(3500, changed.totalCents());
        assertEquals(3000, booked.totalCents());
        assertEquals(OUT, booked.selection().fares().get(Direction.OUTBOUND));
    }

    @Test void completionAndCancellationAreDistinctTerminalStates() {
        Booking pending = Booking.create("b", complete());
        Booking completed = pending.transition(Status.COMPLETED);
        Booking cancelled = pending.transition(Status.CANCELLED);
        assertEquals(Status.PENDING, pending.status());
        assertEquals(Status.COMPLETED, completed.status());
        assertEquals(Status.CANCELLED, cancelled.status());
        assertThrows(IllegalStateException.class, () -> completed.transition(Status.CANCELLED));
        assertThrows(IllegalStateException.class, () -> cancelled.transition(Status.COMPLETED));
    }

    @Test void invalidTargetCannotBeApplied() {
        Booking pending = Booking.create("b", complete());
        assertThrows(IllegalStateException.class, () -> pending.transition(Status.PENDING));
        assertThrows(IllegalStateException.class, () -> pending.transition(null));
    }

    @Test void migrateUnambiguousSnapshotPreservesExpectedPriceAndDirection() {
        Selection result = migrate(List.of(new LegacyFare(OUT, true), new LegacyFare(OTHER, false),
                new LegacyFare(IN, true)));
        assertEquals(OUT, result.fares().get(Direction.OUTBOUND));
        assertEquals(IN, result.fares().get(Direction.INBOUND));
        assertEquals(3000, result.totalCents());
        assertTrue(result.complete());
    }

    @Test void migrationDoesNotInventMissingSelection() {
        Selection draft = migrate(List.of(new LegacyFare(OUT, true), new LegacyFare(IN, false)));
        assertFalse(draft.complete());
        assertEquals(1000, draft.totalCents());
    }
}
