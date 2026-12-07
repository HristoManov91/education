# UC-003 — Cancel own booking

**Status:** Approved
**Requirements:** FR-003, FR-004
**Uses rules:** —

## Actor
Guest with trusted identity.

## Preconditions
Booking ID supplied.

## Main Success Scenario
1. Guest requests cancellation by ID.
2. System finds a booking only within actor tenant and owner.
3. System marks confirmed booking cancelled.
4. System returns cancelled status. Cancelled booking no longer occupies room.

### A1: Not found or foreign booking
Return not found without revealing whether another actor owns it; no change.

### A2: Already cancelled
Return cancelled again, no duplicate record or additional state transition.

### A3: Missing or unknown identity
Reject without modifying booking.

### BR-001: Owner scope
Only owner in same tenant can cancel; unknown or foreign ID is not found.

### BR-002: Idempotent cancellation
Confirmed becomes cancelled; repeated cancel returns same status. Cancelled no longer occupies room.

## Postconditions
Owned booking cancelled or unchanged; unrelated bookings unchanged.
