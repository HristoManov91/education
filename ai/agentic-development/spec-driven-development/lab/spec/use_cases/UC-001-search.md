# UC-001 — Search available rooms

**Status:** Approved
**Requirements:** FR-001, FR-004, NFR-001
**Uses rules:** —

## Actor
Guest with trusted identity.

## Preconditions
Catalog exists. No reservation is required to search.

## Main Success Scenario
1. Guest provides check-in, check-out and guest count.
2. System validates the stay and scope.
3. System selects scoped rooms of sufficient capacity without an overlapping confirmed booking.
4. System returns room IDs sorted ascending; search does not create a booking.

### A1: Invalid stay
Reject invalid/missing dates, check-out not after check-in or guest count outside 1–4; no write.

### A2: No availability
Return empty list, no write.

### A3: Missing or unknown identity
Reject request without disclosing rooms.

### BR-001: Stay validity
Check-out strictly after check-in; dates valid, guests integer 1–4.

### BR-002: Half-open occupancy
Two valid stays overlap only if existing check-in is before requested check-out AND existing check-out is after requested check-in. Only confirmed bookings occupy rooms; capacity must meet guest count.

### BR-003: Scoped ordered result
Only rooms in actor tenant, ascending room identifier; search never writes.

## Postconditions
No booking created or modified.
