# Frontend architecture

The four workspaces live in `frontend/`. See [QUICK_START.md](QUICK_START.md) for startup and [USER_MANUAL.md](USER_MANUAL.md) for the running UI.

## Architecture

| Area | Responsibility |
| --- | --- |
| `src/api`, `src/types`, `src/config` | Shared Axios defaults, public and authenticated clients, API errors, wire types, environment config, and TanStack Query defaults. |
| `src/auth`, `src/features/auth` | Session lifecycle, role validation, refresh rotation, and React Hook Form and Zod forms for sign-in and invitation redemption. |
| `src/features/customer` | Customer dashboard and tickets, shared ticket detail, messages, files and feedback, and reusable ticket UI. |
| `src/features/staff` | Staff dashboards, assignments and manager queue, assignment and priority controls, directories, invitations, and editable Copilot suggestions. |
| `src/hooks/use-ticket-socket.ts` | Authenticated STOMP, queue invalidation, ticket subscription, reconnect, and authorization-loss handling through REST refresh. |
| `src/layouts`, `src/routes`, `src/components` | Responsive shell, mobile and collapsible desktop navigation, role guards, shared UI primitives, and status states. |
| `src/tests` | Vitest coverage for token handling, customer workflows, API contracts, message merging, and staff action rules. |

## Design conventions

Use semantic Tailwind colors and the shared shadcn-style components. Keep visible focus, accessible field labels, keyboard-operable menus and confirmation dialogs, and plain-text display of ticket content. Use inline errors for forms and toasts for action results. Use shared loading, empty, forbidden, and retry states. Appearance preference is the only persistent browser setting.

## Route inventory

| Entry | Routes |
| --- | --- |
| Public | `/`, `/auth/{customer,staff}/login`, and `/auth/{customer,staff}/register`. Cross-role navigation shows `/forbidden`. |
| Customer | `/customer`, `/customer/tickets`, `/customer/tickets/new`, `/customer/tickets/:ticketNo` |
| Agent | `/agent`, `/agent/assignments`, `/agent/assignments/:ticketNo`, `/agent/copilot`, `/agent/invitations` |
| Manager | `/manager`, `/manager/queue`, `/manager/queue/:ticketNo`, `/manager/agents`, `/manager/invitations`, `/manager/copilot` |
| Super admin | `/admin`, `/admin/queue`, `/admin/queue/:ticketNo`, `/admin/agents`, `/admin/staff`, `/admin/invitations`, `/admin/copilot` |

## API and session strategy

Use [API_CONTRACT.md](API_CONTRACT.md). The session keeps rotating bearer and refresh credentials in memory. Reload requires sign-in. A session or role change clears the query cache. Backend checks remain authoritative. [OWASP session management guidance](https://cheatsheetseries.owasp.org/cheatsheets/Session_Management_Cheat_Sheet.html)

Ticket list totals come from real API pages. Search in customer and agent lists is page-local. Manager search and the assigned and unassigned views use backend filters. Share one ticket detail implementation across roles, with requester data and actions only where authorized. Keep REST as the source of conversation replay cursors and merge live messages by ID. Copilot suggestions are plain editable text and enter the reply composer only on request. Sending remains an explicit action.

Vite proxies the same-origin API path to the backend. `FRONTLINE_BACKEND_ORIGIN` configures the development proxy; `VITE_API_BASE_URL` is public browser configuration. [Vite environment variables](https://vite.dev/guide/env-and-mode)

## Local verification

Run `npm.cmd ci`, `npm.cmd run typecheck`, `npm.cmd run lint`, `npm.cmd test`, and `npm.cmd run build` from `frontend/`. The local full-stack check exercises real REST and sockets with Edge, Spring Boot, and PostgreSQL.
