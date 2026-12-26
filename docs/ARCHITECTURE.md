# Backend architecture

This document covers the backend rules that the code enforces. See [API_CONTRACT.md](API_CONTRACT.md) for endpoints and payloads, and [FRONTEND_ARCHITECTURE.md](FRONTEND_ARCHITECTURE.md) for the React application.

## Request flow

Controllers accept validated request DTOs and stay thin. Services own business rules, resource authorization, and transaction boundaries. Repositories use Spring Data JPA, and mappers build response DTOs. Entities share created and updated timestamps through `Audit`. Flyway owns the schema: JPA schema generation and Open Session in View are both disabled.

## Access rules

| Area | Rule |
| --- | --- |
| Invitations | Agents invite customers. Managers also invite agents, and super admins also invite managers. Nobody can invite a super admin. Codes are random, stored as SHA-256 digests, valid for 50 minutes, and consumed in the registration transaction. The inviter's permissions are checked again at redemption. |
| Authentication | Customers and staff are separate account types with separate login routes. Requests are stateless and check the account's current status every time. Access tokens last 15 minutes. |
| Sessions | Refresh tokens are stored as digests, scoped to an account type, and replaced on every refresh. A session ends 50 minutes after sign-in, and rotation does not extend it. Logout deletes the refresh token. An access token already issued stays valid until it expires. |
| Tickets | Customers see their own tickets. Agents see tickets they are currently assigned. Managers and super admins see the whole desk and control assignment and priority. |
| Hidden resources | A ticket outside the caller's scope returns the same `404` as a ticket that does not exist. |
| Routes | `SecurityConfig` lists every allowed route and denies everything else. |

## Ticket lifecycle

Status changes take a database lock on the ticket and compare the caller's `expectedStatus` with the current one, so a stale action returns `409`. Every change is recorded in `ticket_transition`. PostgreSQL enforces at most one current assignment per ticket through a partial unique index. Ticket creation accepts an optional `Idempotency-Key` scoped to the customer.

## Conversations and attachments

Messages can be sent only while a ticket is active, and history stays readable afterwards. Each message can carry a client-generated UUID so that a retry does not create a duplicate. Clients page through history with an exclusive message ID cursor, which also covers catch-up after a reconnect.

Attachments accept PNG, JPEG, and UTF-8 TXT or LOG files. Validation checks the name, size, content, and decoded image dimensions. The bytes are stored in PostgreSQL, so metadata and content commit together and a database backup contains both. Default limits are 5 MB per file, 20 MB and 20 files per ticket, and 100 MB and 200 files per uploader.

## Live updates

Clients connect with STOMP at `/frontline/v1/ws` and send the bearer token in the CONNECT frame. Subscriptions are authorized, and access is checked again before each delivery, so an agent stops receiving a conversation as soon as the ticket is reassigned. Clients cannot publish to the broker; all writes go through REST.

Events are published after the database transaction commits. Broker delivery and email are best effort, and REST remains the source of truth. The broker runs in process, so live updates assume a single backend instance.

## Copilot

`POST /copilot/chat` requires a ticket the staff member can already access. The model gets one read-only tool, which returns ticket numbers and statuses from that customer's history. The tool checks the caller's account and ticket access again when it runs. Replies are suggestions: the Copilot cannot send messages or change tickets.

## Database migrations

| Version | Purpose |
| --- | --- |
| V1–V4 | Base tables, ticket details, message customer links, and ticket subject |
| V5 | Hashed, account-scoped refresh tokens and invitation codes. Existing refresh tokens and pending invitations are deleted; accounts are kept. |
| V6 | Categories, closure time, idempotency keys, transition log, and the single-current-assignment rule. Conflicting older assignments return to the unassigned queue. |
| V7 | One conversation per ticket with older duplicates merged, message retry keys, and attachments |

## Known limitations

- Login throttling and attachment malware scanning are not implemented.
- The first super admin is created only by the local demo initializer. A production setup needs its own provisioning step.
- CORS is not configured, so the frontend must be served from the same origin or through a proxy.
- Swagger UI is public and should be restricted before a public deployment.
- Role changes and account suspension have no UI or endpoint.
