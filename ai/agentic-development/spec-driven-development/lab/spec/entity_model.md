# Entity model

```mermaid
erDiagram
  TENANT ||--o{ ROOM : owns
  TENANT ||--o{ BOOKING : scopes
  ROOM ||--o{ BOOKING : reserved_for
  ROOM {
    string room_id PK
    string tenant_id
    int capacity
  }
  BOOKING {
    long id PK
    string tenant_id
    string room_id FK
    string owner_id
    date check_in
    date check_out
    int guests
    string status
  }
```

Tenant and identity are synthetic application context, not separate database tables. Globally unique room_id with tenant/room composite FK prevents booking against another tenant's room. State transitions confirmed→cancelled only; no booking write from search. Physical column types in migrations; Oracle alternative manual.
