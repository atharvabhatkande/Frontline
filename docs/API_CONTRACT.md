# Frontline API contract

## Connection and authentication

REST base path is `/frontline/v1`. Swagger UI is at `/frontline/v1/swagger-ui/index.html` and the OpenAPI JSON is at `/frontline/v1/v3/api-docs`. Use JSON and send `Authorization: Bearer <accessToken>` on protected REST requests. Access tokens expire after 15 minutes. The frontend should use the same origin in production or a reverse proxy during development. REST CORS configuration for a separate browser origin is pending.

| Endpoint | Request | Success |
| --- | --- | --- |
| `POST /auth/customer/login`, `POST /auth/user/login` | `{"username":"siddhijaiswal@frontline.com","password":"<password>"}` | `200` with `data.accessToken`, `data.refreshToken`, and `data.role` |
| `POST /auth/customer/register` | `username`, `password`, invitation `code`, `firstName`, `lastName`, `phoneNumber` | `201` |
| `POST /auth/user/register` | `username`, `password`, invitation `code` | `201` |
| `POST /auth/{customer,user}/refresh` | `{"refreshToken":"<current token>"}` | `200` with replacement access and refresh tokens and the current `role`. Replace both tokens and serialize refresh calls. |
| `POST /auth/{customer,user}/logout` | `{"refreshToken":"<current token>"}` | `200`. Clear both tokens locally. The previous access token expires on its normal schedule. |
| `POST /invite` | `{"email":"siddhijaiswal@frontline.com","role":"CUSTOMER"}` | `201`. Requires staff bearer authentication. Agents invite customers, managers can also invite agents, and super admins can also invite managers. |
| `GET /invite?page=0&size=10` | Returns pending, unexpired invitations. Agents and managers see their own invitations. Super admins see all outstanding invitations. Items contain `id`, `email`, `role`, `createdAt`, and `expiresAt`. Codes are omitted. |
| `DELETE /invite/{id}` | Revokes a pending invitation. The issuer or a super admin can revoke it. Returns `200` with a message or `404` for missing, expired, redeemed, or out-of-scope invitations. |

The role is one of `CUSTOMER`, `AGENT`, `MANAGER`, or `SUPER_ADMIN`. The SPA uses it for navigation; protected APIs still apply backend authorization.

## Roles and ticket routes

| Role | Ticket permissions |
| --- | --- |
| `CUSTOMER` | Open tickets, read owned tickets and history, close or reopen eligible tickets, and submit or read owned feedback. Exchange messages and share attachments on owned tickets. |
| `AGENT` | List current assignments, read their ticket history, start work or resolve tickets, exchange messages, share attachments, and use scoped Copilot. |
| `MANAGER`, `SUPER_ADMIN` | See the desk queue and all ticket details, history, feedback, conversations, and attachments. Reply or add attachments while a ticket is active. Assign and reassign agents, change priority, and operate ticket status within the transition rules. |

| Method and path | Input and success |
| --- | --- |
| `POST /ticket/open-ticket` | Body `subject` (1–255), `description` (1–10000), optional `category` (defaults to `GENERAL`). An optional `Idempotency-Key` of 1–128 ASCII letters, digits, dots, underscores, colons or hyphens is scoped to the customer. Retry the same body with the same key. Returns `201` with `message` and `ticketNumber`. Reusing the key with a different body returns `409`. |
| `GET /ticket?ticketNo=…` | `200` with detail including category, priority, status, current assignee (ID, email and assignment time), creation/update times, and available resolution/closure details. Authorized staff also get `requester` with `firstName`, `lastName`, and `email` when available. Nullable fields use JSON null. |
| `GET /ticket/all` | Customer-only page of owned tickets, optionally filtered by `status`. |
| `GET /ticket/history?ticketNo=…` | Page of status transitions in recorded order. Items include `fromStatus`, `status`, `resolutionComment`, and `createdAt`. Legacy tickets may have shorter histories. |
| `GET /ticket/queue` | Manager page. Optional filters `status`, `priority`, `category`, `q` (literal case-insensitive substring of subject or ticket number), `agentId`, and a choice of `assigned=true` or `unassigned=true`. `agentId` cannot be combined with `unassigned=true`. Items include `ticketNumber`, `subject`, `category`, `ticketStatus`, `priority`, `agentId`, `assignedAgentEmail`, `createdAt`, and `updatedAt`. |
| `GET /user/agents` | Manager page of active agents, including those without assignments. Items have `agentId`, `agentUsername`, and `ticketsAssigned`. |
| `GET /user/staff?page=0&size=15` | Super-admin-only, read-only staff directory. Items have `id`, `username`, `role`, and `enabled`. Passwords and tokens are omitted. |
| `GET /assign/agent` | `200` with the caller's current assignments. Optional `status`. Items use `ticketNo` and `status` and include subject, priority, category, `assignedAt`, `updatedAt`, and `assignedById`. |
| `POST /assign`, `POST /assign/escalate` | Manager action. Body `{"ticketNo":"<number>","agentId":12}`. Include `expectedAgentId` on escalation to detect changes since the queue was loaded. Returns `201` with a message. A same-assignee retry succeeds without a new assignment. |
| `PATCH /ticket/set-priority` | Manager body `{"ticketNo":"<number>","priority":"HIGH"}`. Returns `200` with a message. |
| `PATCH /ticket/status?ticketNo=…` | Body `expectedStatus`, `status`, and `resolutionComment` only when resolving (required, max 1000 characters). Returns `200` with current ticket detail. Refresh the ticket and reconsider the action on `409`. A matching repeat succeeds without a second transition. |
| `POST /rating?ticketNo=…` | Owner body `{"rating":5,"description":"Fixed quickly"}`. Rating is an integer from 1 to 5. Description is optional, max 255 characters. Returns `201`; feedback is limited to one submission per ticket across reopening. |
| `GET /rating?ticketNo=…` | Owner or manager. `200` with `rating`, `description`, and `createdAt`. Returns `404` when no feedback exists. |
| `POST /copilot/chat` | Staff body `{"ticketNo":"<number>","message":"Show recent ticket statuses"}`. Returns `200` with `{"response":"…","mode":"live"}` outside the usual response envelope. The loopback-only profile can return `mode: "local"` with a deterministic reply suggestion. |

Pagination is zero-based with `page` and `size` (1–100). Default size is 5 except history, which defaults to 20. `name` accepts the fields below. `sortDirection` accepts `asc` or `desc`; default sorting is `id desc` except history, which uses fixed chronological order.

- Manager queue and customer tickets support `id`, `createdAt`, `updatedAt`, `subject`, `ticketNo`, `ticketStatus`, `resolvedAt`, and `closedAt`.
- Agent assignments support `id`, `createdAt`, `updatedAt`, `ticket.ticketNo`, and `ticket.updatedAt`.
- Agent directory supports `id`, `username`, and `createdAt`.

Categories are `GENERAL`, `ACCOUNT`, `BILLING`, `TECHNICAL`, and `OTHER`. Priorities are `LOW`, `MEDIUM`, and `HIGH`. REST timestamps are ISO local date-times. STOMP event time is an ISO instant.

## Status transitions

| From | To | Action and roles |
| --- | --- | --- |
| Creation | `OPEN` | Customer opens a ticket. |
| `OPEN`, `RE_OPENED` | `ASSIGNED` | Manager assigns or reassigns an active agent through the assignment endpoints. |
| `ASSIGNED`, `RE_OPENED` | `IN_PROGRESS` | Current agent or manager. An assignee is required. |
| `ASSIGNED`, `IN_PROGRESS`, `RE_OPENED` | `RESOLVED` | Current agent or manager. An assignee and resolution comment are required. |
| `RESOLVED` | `CLOSED` | Owner or manager. |
| `RESOLVED`, `CLOSED` | `RE_OPENED` | Owner or manager. Prior resolution remains in history. |

Reassigning an `ASSIGNED` or `IN_PROGRESS` ticket preserves its status. Finished tickets must be reopened before reassignment. The assigned agent can still read resolved and closed tickets while the assignment is current. Owners can submit feedback while a ticket is resolved or closed.

## Response examples

```http
POST /frontline/v1/ticket/open-ticket
Authorization: Bearer <accessToken>
Idempotency-Key: customer-ticket-42
Content-Type: application/json

{"subject":"Sign-in issue","description":"Sign-in fails after resetting my password.","category":"ACCOUNT"}
```

```json
{"data":{"message":"Ticket Opened Successfully","ticketNumber":"0A503000-B094-4C80-A066-C0714FC74CF7"},"errors":null}
```

```http
PATCH /frontline/v1/ticket/status?ticketNo=0A503000-B094-4C80-A066-C0714FC74CF7
Authorization: Bearer <accessToken>
Content-Type: application/json

{"expectedStatus":"IN_PROGRESS","status":"RESOLVED","resolutionComment":"The session was reset."}
```

A paged result uses `{"data":{"data":[…],"page":0,"size":5,"totalElements":1,"totalPages":1,"last":true},"errors":null}`.

## Conversations

The owner, current assignee, managers, and super admins can read a ticket's conversation. Those roles can send messages on `OPEN`, `ASSIGNED`, `IN_PROGRESS`, and `RE_OPENED` tickets. History stays readable on `RESOLVED` and `CLOSED` tickets. Former assignees lose REST and live access after reassignment.

| Endpoint | Request and response |
| --- | --- |
| `POST /chat` | Optional setup route. Send `{"ticketNo":"<number>"}` or include a first `message` on an active ticket. Returns `201` with a message or `409` when the conversation already exists. |
| `POST /chat/messages?ticketNo=…` | Send `{"message":"I attached the log","clientMessageId":"3cacbded-b1dc-497b-849b-a5917d289922"}`. Text must contain 1–4,000 characters and cannot be entirely whitespace. A new message automatically creates its conversation if needed. Returns `201` with the saved message. |
| `GET /chat/messages?ticketNo=…&afterId=0&size=20` | Returns `200` with cursor-paginated history in ascending message ID order. `afterId` is exclusive and `size` accepts 1–100. Use `nextAfterId` while `hasMore` is true. A ticket without messages returns an empty list. |

Generate a UUID for each outgoing message and reuse it on retries from the same account. The same UUID and text returns the original message without broadcasting again. Reusing the UUID for different text returns `409`. New sends on finished tickets return `409`; a matching retry can still return its previous result.

```json
{
  "data": {
    "data": [{
      "id": 42,
      "ticketNumber": "0A503000-B094-4C80-A066-C0714FC74CF7",
      "message": "I attached the log",
      "sender": {"accountType":"CUSTOMER","accountId":7,"displayName":"Siddhi Jaiswal","role":"CUSTOMER"},
      "createdAt":"2026-12-16T10:02:00",
      "clientMessageId":"3cacbded-b1dc-497b-849b-a5917d289922"
    }],
    "nextAfterId":42,
    "hasMore":false
  },
  "errors":null
}
```

Legacy message senders may have null details or `accountType: "UNKNOWN"`. Render messages and filenames as plain text.

## Private attachments

All attachment actions require a bearer token, the ticket number, and permission to access that ticket. Uploads are allowed on active tickets. Attachments on resolved and closed tickets remain available to authorized readers.

| Endpoint | Request and response |
| --- | --- |
| `POST /attachments?ticketNo=…[&messageId=42]` | Send `multipart/form-data` with a binary part named `file`. Omit `messageId` for a ticket-level attachment. To attach to a message, send the message first and use its returned ID. Only the message author can add an attachment to it. Returns `201` with attachment metadata. |
| `GET /attachments?ticketNo=…[&messageId=42]` | Returns a `200` metadata page. Omit `messageId` to list all attachments for the ticket. Use `page` and `size` (default 20, maximum 100). |
| `GET /attachments/{id}/download?ticketNo=…` | Returns the original bytes as `application/octet-stream` with attachment disposition and no-store caching. Fetch with an authenticated request and treat the response as a blob. |

```bash
curl -X POST -H "Authorization: Bearer <accessToken>" \
  -F "file=@server.log;type=text/plain" \
  "https://<host>/frontline/v1/attachments?ticketNo=<number>&messageId=42"
```

```json
{"data":{"id":"0ef98b51-14ca-4b48-831b-7442b685dc52","messageId":42,"fileName":"server.log","contentType":"text/plain","sizeBytes":381,"createdAt":"2026-12-16T10:03:00"},"errors":null}
```

Accepted formats are PNG, JPEG, and UTF-8 TXT or LOG. Each filename is limited to 150 characters and cannot contain path separators, colon, or control characters. Default limits are 5 MiB per file, 6 MiB per request, 20 MiB and 20 files per ticket, and 100 MiB and 200 files per uploader. Image validation caps decoded dimensions at 12 million pixels. Deployments can adjust request and storage quotas. Invalid names or empty uploads return `400`, size and quota violations return `413`, and unsupported or mismatched media return `415`.

## Live ticket updates

Connect STOMP over `ws(s)://<host>/frontline/v1/ws` from the same origin. Include `Authorization: Bearer <accessToken>` in the STOMP CONNECT frame. Reconnect with a freshly issued token after renewal, resubscribe, and refetch through REST. Events are best-effort notifications after database commit.

| Destination | Recipient and payload |
| --- | --- |
| `/topic/manager` | Managers and super admins. Payload has `type`, `ticketId`, `ticketNumber`, `subject`, `priority`, `status`, and `occurredAt`. |
| `/user/queue/tickets` | Each account's own notifications. Payload is `{"type":"REASSIGNED","ticketNumber":"…"}`. The owner and new assignee receive the change; the former assignee gets `REMOVED` and should remove the ticket from its queue. Feedback notifications go to the owner and manager topic. |
| `/topic/conversations/{ticketNumber}` | Subscribe to one authorized ticket using its exact ticket number. `MESSAGE_CREATED` carries `ticketNumber` and the saved `message` object. `ATTACHMENT_ADDED` carries `ticketNumber` and attachment metadata in `attachment`. File bytes are only available through the REST download. |

Queue event types are `CREATED`, `ASSIGNED`, `REASSIGNED`, `STATUS_CHANGED`, `PRIORITY_CHANGED`, `FEEDBACK_SUBMITTED`, and private `REMOVED`. Conversation permissions are checked on subscription and again before delivery. Send through REST. Wildcard subscriptions and client STOMP sends are denied.

After reconnecting, subscribe first and buffer incoming conversation events while fetching messages using the last REST cursor. Upsert messages by ID and advance the catch-up cursor using `nextAfterId` from REST. Live delivery can arrive out of order and should not advance the REST cursor by itself. Refetch attachment metadata after reconnect. On `REMOVED`, close the former assignee's view and unsubscribe from the conversation.

## Errors

Errors use the same envelope. A validation entry can identify a `field`; other errors return null for the field. Resource paths conceal out-of-scope tickets with the same `404` used for missing tickets.

```json
{"data":null,"errors":[{"message":"Cannot change ticket from OPEN to RESOLVED","time":"2026-12-16T10:00:00Z","statusCode":409,"field":null}]}
```

Handle `400` for invalid input, `401` for missing or invalid authentication, `403` for a disallowed action, `404` for missing or hidden records, `409` for conflicting state, `413` for size or storage limits, `415` for unsupported media, and `500` for an internal failure.
