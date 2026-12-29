# API contract (v1)

Base path `/api/v1`. JSON unless noted.

**Authentication:** session cookie. Every endpoint except login needs a signed-in adjuster. Writes
must send header `X-XSRF-TOKEN` with the value of the `XSRF-TOKEN` cookie. The actor is always the
signed-in adjuster.

**Authorisation:** an adjuster can reach only claims assigned to them, including their timeline,
documents and messages. Anything belonging to another adjuster returns 404 `NOT_FOUND`, exactly like
a claim, document or message that does not exist. Lists and totals cover the adjuster's own claims.
The contract is shaped around adjuster screens, not database tables.

| Method and path | Purpose |
|-----------------|---------|
| `POST /auth/login` | Form fields `username`, `password` → 204 |
| `POST /auth/logout` | End the session → 204 |
| `GET /auth/me` | The signed-in adjuster |
| `GET /claims?status&market&type&q&sort&page&size` | Caseload |
| `GET /claims/summary` | Counts and exposure per currency |
| `GET /claims/{id}` | Full claim view |
| `POST /claims/{id}/status` | `{toStatus, reason?, expectedVersion}` |
| `PUT /claims/{id}/reserve` | `{amount, reason, expectedVersion}` |
| `POST /claims/{id}/payments` | `{amount, reference, requestId, expectedVersion}` |
| `GET /claims/{id}/events` | Timeline, newest first |
| `GET /claims/{id}/documents` | List |
| `POST /claims/{id}/documents` | multipart fields `file`, optional `requestId` |
| `GET /documents/{id}/content` | Download |
| `GET /repairers?market` | Partner repairers |
| `GET /claims/{id}/messages` | List with delivery status |
| `POST /claims/{id}/messages` | `{repairerId, body, requestId}` → 202 |
| `POST /messages/{id}/retry` | Retry a FAILED message → 202 |

`sort` is one of `updatedAt`, `reportedAt`, `priority`, `outstanding`, with `,asc` or `,desc`.

## Shapes
**Claim list item:** `id, claimNumber, claimantName, type, market, status, priority, currency,
outstanding, reportedAt, updatedAt, stale`

**Claim detail:** list item fields plus `version, lossDate, description, reserve, paid, assignee,
claimant {name,email,phone}, policy {policyNumber,type,startDate,endDate}, allowedTransitions[]`

**Page:** `{items, page, size, totalItems, totalPages}`

**Summary:** `{openCount, staleCount, exposure: [{currency, outstanding, claimCount}]}`

## Errors
`application/problem+json`: `{title, status, detail, code, errors?}`

| Status | code | Meaning |
|--------|------|---------|
| 400 | `VALIDATION` | Bad input; `errors` maps field to message |
| 401 | `UNAUTHENTICATED` | No session, or it expired |
| 401 | `BAD_CREDENTIALS` | Wrong username or password |
| 403 | `FORBIDDEN` | CSRF token missing or wrong |
| 404 | `NOT_FOUND` | No such resource |
| 409 | `STALE_CLAIM` | Changed since you loaded it |
| 409 | `DUPLICATE_REQUEST` | `requestId` reused for something else |
| 409 | `CONFLICT` | Database constraint refused the change (for example a simultaneous duplicate) |
| 413 | `FILE_TOO_LARGE` | Over 10 MB |
| 422 | `RULE_VIOLATION` | Business rule refused |
| 503 | `SERVICE_UNAVAILABLE` | Database busy or unreachable |
| 500 | `INTERNAL` | Unexpected error; details are only in the server log |
