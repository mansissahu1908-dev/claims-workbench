# Data model

```
adjuster 1─* claim *─1 policy *─1 claimant
                claim 1─* claim_event
                claim 1─* payment
                claim 1─* claim_document
                claim 1─* repairer_message *─1 repairer
```

| Table | Key columns | Notes |
|-------|-------------|-------|
| adjuster | id, name, username (unique), password_hash | BCrypt; also the login account |
| claimant | id, name, email, phone | |
| policy | id, policy_number, type (MOTOR/PROPERTY), market, holder → claimant, start_date, end_date | |
| claim | id, claim_number, policy_id, assignee_id, status, priority, loss_date, reported_at, description, currency, reserve_amount, paid_amount, updated_at, version | `version` drives optimistic locking |
| claim_event | id, claim_id, type, detail, actor_id, occurred_at | Append-only timeline and audit |
| payment | id, claim_id, amount, reference, request_id (unique), created_at | |
| claim_document | id, claim_id, filename, content_type, size_bytes, storage_key, uploaded_by, uploaded_at | Bytes on disk |
| repairer | id, name, market, email | |
| repairer_message | id, claim_id, repairer_id, body, status, attempts, next_attempt_at, request_id (unique), created_by, created_at, sent_at | Doubles as the outbox |

Money is `DECIMAL(15,2)` / `BigDecimal`. Timestamps are stored in UTC.
`reserve_amount` and `paid_amount` live on the claim so exposure queries stay simple;
reserve history is in `claim_event`, payment history in `payment`.
