# API Reference

Base URL for local development: `http://localhost:8080`

All request/response bodies use JSON. The examples use placeholder values; never commit real access or refresh tokens.

## Authentication

The following endpoints are public:

| Method | Path | Purpose | Success |
|---|---|---|---|
| POST | `/api/v1/auth/register` | Create an account | 201 |
| POST | `/api/v1/auth/login` | Authenticate with email/password | 200 |
| POST | `/api/v1/auth/refresh` | Rotate a refresh token | 200 |
| POST | `/api/v1/auth/logout` | Revoke the supplied refresh token | 204 |

### Register

`POST /api/v1/auth/register`

Request:

```json
{
  "displayName": "Manohar",
  "email": "manohar@example.com",
  "password": "use-a-strong-password"
}
```

Validation:
- Display name is required and at most 100 characters.
- Email must be valid and at most 254 characters.
- Password is 12–72 characters and no more than 72 UTF-8 bytes (BCrypt input limit).

A successful response contains the user profile, a 15-minute Bearer access token and a 7-day refresh token. The refresh token is opaque, randomly generated, and only its SHA-256 hash is persisted.

### Login

`POST /api/v1/auth/login`

Request:

```json
{
  "email": "manohar@example.com",
  "password": "use-a-strong-password"
}
```

Unknown emails and incorrect passwords return the same generic authentication error.

### Refresh

`POST /api/v1/auth/refresh`

Request:

```json
{
  "refreshToken": "<refresh-token-returned-by-register-or-login>"
}
```

The current refresh token is revoked and a new token pair is issued. Reusing a revoked or expired refresh token is rejected.

### Logout

`POST /api/v1/auth/logout`

Request:

```json
{
  "refreshToken": "<current-refresh-token>"
}
```

Returns `204 No Content`. Logout revokes the supplied refresh token. An already-issued access token remains valid until its short expiry (15 minutes).

## Authenticated requests

Every endpoint outside the public authentication paths and health endpoint requires:

```http
Authorization: Bearer <access-token>
```

The access token contains:
- `sub`: normalized user email
- `userId`: user UUID
- `platformRole`: `USER` or `ADMIN`
- `iss`: `https://ai-trip-war-room.local`
- `iat` and `exp`: issue and expiry timestamps

Trip-scoped roles (`VIEWER`, `PLANNER`, `LEADER`) are stored in trip memberships and are checked in the trip/application layer. They are deliberately not treated as global user authorities.

## Trip Management

All trip endpoints require a valid access token. The server identifies the caller from the JWT `userId` claim; clients must not send a user ID to choose whose membership is used.

| Method | Path | Purpose | Success |
|---|---|---|---|
| POST | `/api/v1/trips` | Create a trip room | 201 |
| POST | `/api/v1/trips/join` | Join a room using its invite code | 200 |
| GET | `/api/v1/trips/{tripId}` | Read trip details and participants | 200 |

### Create a trip

`POST /api/v1/trips`

Request:

```json
{
  "destination": "Lisbon, Portugal",
  "startDate": "2026-11-10",
  "endDate": "2026-11-14",
  "totalBudget": 1200,
  "maxParticipants": 8
}
```

`currencyCode` is optional and defaults to `USD`; supply a three-letter ISO currency code when the trip budget uses another currency. `maxParticipants` includes the leader and must be between 2 and 100. The end date must be on or after the start date.

The creator is automatically assigned the `LEADER` role and is counted as the first participant. A successful response (201) looks like:

```json
{
  "tripId": "d7e2f2e8-b75e-4e65-9d3e-2d4eb559abf7",
  "inviteCode": "AB-7Q2K",
  "status": "drafting",
  "leaderUserId": "d7e2f2e8-b75e-4e65-9d3e-2d4eb559abf7",
  "createdAt": "2026-09-18T10:15:00Z",
  "maxParticipants": 8,
  "participantCount": 1
}
```

Invite codes are randomly generated in the `XX-XXXX` format. Share them only with intended participants.

### Join a trip

`POST /api/v1/trips/join`

Request:

```json
{
  "inviteCode": "AB-7Q2K"
}
```

A successful response contains the trip details and participant list. New participants receive the `VIEWER` role by default; a later, separate role-management operation can grant planning permissions. Joining is idempotent for an existing member. Finalized trips and trips at capacity reject new members with `409 Conflict`.

### Get trip details

`GET /api/v1/trips/{tripId}`

Only existing members can read trip details. A non-member receives `403 Forbidden`; an unknown trip receives `404 Not Found`. The response includes each participant's user ID, display name, trip role and join timestamp. The invite code is not returned from this endpoint.

## Collaborative Itinerary Board

All board endpoints require a valid access token and trip membership. Trip membership roles are scoped to one trip.

### Assign a trip role

`PUT /api/v1/trips/{tripId}/members/{memberUserId}/role`

Only the current Trip Leader can change another member's role. The endpoint accepts `VIEWER` or `PLANNER`; Leader transfer is deliberately a separate administrative operation.

Request:

```json
{
  "role": "PLANNER"
}
```

### Get the board

`GET /api/v1/trips/{tripId}/itinerary-items`

Returns the trip's itinerary cards ordered by `dayIndex` and `startTime`. `dayIndex` is zero-based relative to the trip start date.

### Pin an item

`POST /api/v1/trips/{tripId}/itinerary-items`

Creating an itinerary card is the pin action. A new item starts in `DRAFTING`, is pinned by the authenticated caller, and receives `positionVersion = 0`.

Request:

```json
{
  "title": "Belém Tower",
  "description": "Visit the historic tower",
  "category": "ACTIVITY",
  "dayIndex": 0,
  "startTime": "09:00:00",
  "endTime": "11:00:00"
}
```

Allowed categories: `ACTIVITY`, `LODGING`, `DINING`, `TRANSPORT`, `OTHER`. The day index must be within the trip's date range, and the end time must be later than the start time. The venue catalogue is a later milestone, so `venueId` is currently nullable and can be linked once the venue module exists.

### Move an item

`PATCH /api/v1/trips/{tripId}/itinerary-items/{itemId}/position`

A client must send the `positionVersion` it last read. The server performs an atomic compare-and-set update and increments the version only when the supplied version matches the current version.

Request:

```json
{
  "dayIndex": 1,
  "startTime": "12:00:00",
  "endTime": "13:00:00",
  "expectedPositionVersion": 0
}
```

A successful response contains the new position and incremented `positionVersion`. When the version is stale, the server returns `409 Conflict` with an `ITINERARY_POSITION_CONFLICT` error and the authoritative `currentItem` so the client can reconcile before retrying. If another request wins between the initial read and the database update, the losing request receives the same conflict shape.

### Lock, override and remove

| Method | Path | Purpose | Success |
|---|---|---|---|
| POST | `/api/v1/trips/{tripId}/itinerary-items/{itemId}/lock` | Leader locks an item | 200 |
| POST | `/api/v1/trips/{tripId}/itinerary-items/{itemId}/unlock` | Leader overrides a lock and returns the item to Drafting | 200 |
| DELETE | `/api/v1/trips/{tripId}/itinerary-items/{itemId}` | Planner/Leader removes a Drafting item | 204 |

Viewers can read the board but cannot pin or move items. Planners and Leaders can pin and move Drafting items. Only the Leader can lock or override a lock. A locked item cannot be moved or removed until the Leader unlocks it. The `VOTING` lifecycle stage is part of the state model; transitions through the voting workflow will be added with the voting milestone.

## Health

`GET /actuator/health` is public and provides the application health response.

## Error behavior

- `400 Bad Request`: invalid request body, invalid UUID path value, or end date before start date.
- `401 Unauthorized`: invalid credentials, invalid/revoked/expired refresh token, missing/invalid access token, or authenticated user account not found.
- `403 Forbidden`: a non-member requests trip or board data, a Viewer attempts to modify the board, or a non-Leader attempts to lock an item or change member roles.
- `404 Not Found`: unknown trip ID or invite code.
- `409 Conflict`: duplicate registration, full trip, attempt to join a finalized trip, attempted mutation of a non-Drafting item, or a stale itinerary position version.

Itinerary service errors use a stable JSON shape so the React client and other consumers do not need to parse framework-specific error responses.

Permission and lifecycle errors return:

```json
{
  "status": 403,
  "error": "FORBIDDEN",
  "message": "The Viewer role cannot modify the itinerary board"
}
```

For a locked-item move, the HTTP status and JSON `status` are both `409`, and `error` is `CONFLICT`.

A stale position version returns the same status/message fields plus the authoritative item:

```json
{
  "error": "ITINERARY_POSITION_CONFLICT",
  "message": "The item changed since you last read it. Reconcile using currentItem and retry.",
  "currentItem": {
    "itemId": "<item-uuid>",
    "positionVersion": 1,
    "dayIndex": 1
  },
  "status": 409
}
```

The `currentItem` object also includes the remaining itinerary card fields documented by the board response.
