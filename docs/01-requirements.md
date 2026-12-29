# Requirements and scope

## Problem
ProtectYou adjusters handle motor and property claims in six markets using legacy screens,
spreadsheets and email. The Claims Workbench gives them one place to work a caseload.

## Assumptions
| # | Assumption | Reason |
|---|------------|--------|
| A1 | We build both backend and frontend. The brief's line about a "separate team" conflicts with its constraints and deliverables. | Deliverables require both. |
| A2 | The six markets are SG, HK, AU, MY, TH, ID. | The brief does not name them; illustrative only. |
| A3 | Each claim has one currency. Totals are never converted or added across currencies. | No FX source; a blended total would mislead. |
| A4 | Claims already exist (first notification of loss happens elsewhere). Data is seeded. | The workbench is for handling, not intake. |
| A5 | Adjusters sign in and may see and change only the claims assigned to them. There are no roles. | Claims hold claimant and financial data; ownership is the smallest rule that protects it. |

## Adjuster workflow
1. **Triage:** what is on my desk, what is urgent, what is my open exposure?
2. **Review:** claim, claimant, policy, loss details, history.
3. **Act:** move status, set the reserve, record a payment.
4. **Evidence:** attach and download documents.
5. **Coordinate:** message a partner repairer and see whether it was delivered.

## In scope
| ID | Requirement | Acceptance check |
|----|-------------|------------------|
| F1 | Caseload list with filter, search, sort, paging | Filters survive page reload |
| F2 | Caseload summary: open count, stale count, outstanding exposure per currency | Matches sum of claim figures |
| F3 | Claim detail with timeline | Every change appears with actor and time |
| F4 | Status transitions enforced by the server | Illegal move returns 422; UI offers only legal moves |
| F5 | Reserve and payments | Paid can never exceed reserve |
| F6 | Document upload and download | Bad type or size over 10 MB is rejected |
| F7 | Repairer messages, delivered asynchronously | Shows PENDING, SENT or FAILED; failed can be retried |
| N1 | No lost updates | Stale write returns 409 and the UI says so |
| N2 | Safe retries for money and messages | Same `requestId` does not duplicate |
| N3 | Consistent errors | RFC 9457 problem details with a `code` |
| N4 | Runs locally with JDK 17 and Node only | No database server or Docker |

## Business rules
- Transitions: `NEW → UNDER_REVIEW`; `UNDER_REVIEW → AWAITING_INFO | APPROVED | REJECTED`;
  `AWAITING_INFO → UNDER_REVIEW | REJECTED`; `APPROVED → CLOSED | UNDER_REVIEW`;
  `REJECTED → CLOSED | UNDER_REVIEW`; `CLOSED → UNDER_REVIEW` (reopen).
- A reason is required to reject, to request information, and to send a claim back to review.
- `outstanding = reserve − paid`. It is the liability exposure.
- The reserve cannot go below the amount already paid.
- Payments are allowed only on `APPROVED` claims and cannot exceed outstanding.
- `REJECTED` and `CLOSED` require outstanding to be zero, so exposure is released deliberately.
- Reserve cannot be changed on a `CLOSED` or `REJECTED` claim.
- A `CLOSED` claim accepts no new messages or documents; reopen it first. Existing ones stay readable.
- A claim is *stale* if it is open (not `CLOSED` or `REJECTED`) and unchanged for 7 days.

## Out of scope
Intake, roles and supervisor access, claim reassignment, authority limits, fraud scoring, FX, inbound repairer
replies, real email or API delivery, virus scanning, deployment.

## Priority
1. Caseload, detail, status (core workflow)
2. Reserve and payments (exposure)
3. Documents
4. Repairer messaging
