# UC-002 — Reserve a room

**Status:** Approved
**Requirements:** FR-002, FR-004
**Uses rules:** UC-001 BR-001, UC-001 BR-002

## Actor
Guest with trusted identity.

## Preconditions
Catalog exists. Prior search is optional and is not a reservation.

## Main Success Scenario
1. Guest supplies room, stay and guest count.
2. System validates stay, identity, room scope and capacity.
3. System atomically rechecks occupancy and creates one confirmed booking for actor.
4. System returns created booking ID and confirmed status.

### A1: Invalid stay
Reject invalid/missing dates or guest count outside valid bounds.

### A2: Unavailable or inadequate capacity
Reject overlap or insufficient capacity; concurrent conflicting requests cannot both succeed.

### A3: Room not found or outside tenant
Return not found without disclosing another tenant's room.

### A4: Missing or unknown identity
Reject without creating any booking.

### BR-001: Atomic reservation
Competing reservations of the same room and overlapping dates: at most one confirms. All supported writers follow same room locking policy and recheck availability.

### BR-002: Identity and capacity
Booking belongs to actor tenant/owner, scoped room and sufficient capacity. No write when rejected.

## Postconditions
Exactly one confirmed booking on success, otherwise no new booking.
