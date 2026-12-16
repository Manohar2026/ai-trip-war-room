# Initial Relational Data Model

This is the proposed starting model for PostgreSQL. It is refined as each use case is implemented.

## Main relationships

```mermaid
erDiagram
    USER ||--o{ TRIP_MEMBERSHIP : joins
    TRIP ||--o{ TRIP_MEMBERSHIP : contains
    USER ||--o{ TRIP : creates
    TRIP ||--o{ ITINERARY_ITEM : schedules
    VENUE ||--o{ ITINERARY_ITEM : selected_for
    VENUE ||--o{ VENUE_DIETARY_TAG : has
    TRIP ||--o{ CHAT_MESSAGE : stores
    USER ||--o{ CHAT_MESSAGE : sends
    ITINERARY_ITEM ||--o{ ITEM_VOTE : receives
    USER ||--o{ ITEM_VOTE : casts
    TRIP ||--o{ TRIP_EXPENSE : tracks
    TRIP_EXPENSE ||--o{ EXPENSE_SPLIT : allocates
    USER ||--o{ EXPENSE_SPLIT : owes
    USER ||--o{ INTERACTION : creates
    TRIP ||--o{ TRIP_EVENT : records

    USER {
        uuid id PK
        varchar email UK
        varchar password_hash
        varchar display_name
    }
    TRIP {
        uuid id PK
        uuid creator_user_id FK
        uuid leader_user_id FK
        varchar destination
        date start_date
        date end_date
        numeric total_budget
        varchar currency_code
        varchar invite_code UK
        integer max_participants
        varchar status
    }
    TRIP_MEMBERSHIP {
        uuid id PK
        uuid trip_id FK
        uuid user_id FK
        varchar role
        timestamptz joined_at
    }
    VENUE {
        uuid id PK
        varchar name
        varchar category
        numeric price_per_person
        time opens_at
        time closes_at
        numeric latitude
        numeric longitude
    }
    ITINERARY_ITEM {
        uuid id PK
        uuid trip_id FK
        uuid venue_id
        varchar title
        varchar category
        integer day_index
        time start_time
        time end_time
        varchar lifecycle_stage
        uuid pinned_by_user_id FK
        bigint position_version
    }
    VENUE_DIETARY_TAG {
        uuid venue_id FK
        varchar tag
    }
```

## Tables and responsibilities

| Table | Responsibility |
|---|---|
| `users` | Account identity and password hash |
| `trips` | Destination, dates, creator, leader, budget, invite code and participant capacity |
| `trip_memberships` | User-to-trip membership and trip-specific role |
| `venues` | Structured destination venue metadata |
| `venue_dietary_tags` | Dietary tags supported by each venue |
| `itinerary_items` | Pinned trip cards, scheduled day/time, lifecycle and optimistic position version |
| `item_votes` | One participant's vote per contested item |
| `chat_messages` | Persisted participant, AI and system messages |
| `trip_expenses` | Expense amount, payer and split strategy |
| `expense_splits` | Exact amount allocated to each participant |
| `interactions` | Likes and other signals for recommendations |
| `trip_events` | Auditable events used to reconcile session analytics |

## Important constraints to implement

- Unique user email and unique trip invite code.
- Unique (`trip_id`, `user_id`) membership.
- Trip capacity is between 2 and 100 and includes the leader.
- One vote per user per itinerary item.
- Unique (`venue_id`, `tag`) dietary tag.
- Positive venue prices and expense amounts.
- Latitude in [-90, 90] and longitude in [-180, 180].
- Itinerary end time must be after start time; day indexes are zero-based from the trip start date.
- A position update succeeds only when the supplied `expectedPositionVersion` equals the stored `position_version`; the database increments the value atomically.
- `position_version` starts at zero and increments on each accepted move.
- Monetary columns use `NUMERIC(12, 2)` (Java `BigDecimal`).
- Use UTC instants for scheduled events and preserve the trip's destination timezone for display/validation.

## Design notes

A trip-specific role lives on `trip_memberships`: the same user may be a Leader on one trip and a Viewer on another. Platform administration is a separate authority and must not be inferred from trip membership.

The PRD names six core entities. The membership, expense/split and event tables above are supporting entities used to model authorization, exact budget allocation and auditable analytics.


## Itinerary board implementation notes

Migration `V4__create_itinerary_items.sql` creates the first board table. It stores the card title/category and scheduled day/time, lifecycle stage (`DRAFTING`, `VOTING`, `LOCKED`), the pinning user and the current `position_version`.

The `venue_id` column is nullable and is not yet constrained by a foreign key because the venue catalogue table is introduced in a later milestone. Once `VenueMetadata` exists, a later migration can add the foreign-key relationship and venue-backed card fields.

Moves use one atomic SQL compare-and-set update:

- Match by item ID, trip ID, current lifecycle (`DRAFTING`) and client-supplied position version.
- Update the day/time and increment `position_version` by one.
- If no row is updated, reload the latest item and return it in a `409 Conflict` response.

This implements the PRD's stale-write reconciliation rule without issuing an explicit database row-lock query. A Leader can lock a Drafting item and later override that lock back to Drafting. The Voting transition is reserved for the voting milestone.
