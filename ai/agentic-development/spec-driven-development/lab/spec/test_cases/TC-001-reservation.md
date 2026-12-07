# TC-001 — Reserve and cancel

**Status:** Approved
**Process:** BP-001
**Path:** search, book, cancel, search_again
**Use cases:** UC-001, UC-002, UC-003, UC-001

Search valid stay with four guests → A102 available; reserve A102 → confirmed booking ID; cancel same ID → cancelled; search same dates → A102 available again. State is created through API, not direct insert between steps. Independent postcondition: one cancelled booking, no confirmed booking.
