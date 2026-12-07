# Requirements

| ID | Use cases | Requirement |
| --- | --- | --- |
| FR-001 | UC-001 | Guest can inspect available rooms for a valid stay. |
| FR-002 | UC-002 | Guest can reserve a scoped available room; competing requests cannot both reserve overlapping stays. |
| FR-003 | UC-003 | Guest can cancel own reservation without affecting another guest. |
| FR-004 | UC-001, UC-002, UC-003 | Guest is limited to authenticated fixture tenant and own cancellation. |
| NFR-001 | UC-001 | Available rooms ordered by room identifier ascending. |
| C-001 | — | Database-first migration, domain layer independent from frameworks; see architecture/ADR-001.md. |
