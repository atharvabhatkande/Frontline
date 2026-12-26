# Frontline

Frontline is a full-stack customer support desk. Customers open tickets, managers route them, and agents resolve them through a live conversation, with an AI copilot to help draft replies.

**Stack:** Java 21, Spring Boot 3.5, PostgreSQL, React 19, TypeScript, WebSocket (STOMP), Spring AI with Gemini

![Manager ticket queue with search, status, priority and category filters](docs/screenshots/08-manager-queue.png)

## Contents

- [Overview](#overview)
- [Key features](#key-features)
- [Technology stack](#technology-stack)
- [Architecture](#architecture)
- [Database design](#database-design)
- [Roles and permissions](#roles-and-permissions)
- [Main workflows](#main-workflows)
- [API](#api)
- [Security](#security)
- [AI Copilot](#ai-copilot)
- [Real-time communication](#real-time-communication)
- [Project structure](#project-structure)
- [Getting started](#getting-started)
- [Tests](#tests)
- [Screenshots](#screenshots)
- [Future enhancements](#future-enhancements)
- [Attribution](#attribution)

## Overview

### The problem

Support teams that work from a shared inbox lose track of requests. Tickets have no clear owner, two people answer the same customer, and nobody can see what is stuck.

### The approach

Frontline gives each ticket one owner, one status, and one permanent record. Each role gets its own workspace, and the backend decides what each account can see and do. Queues and conversations update live, so nobody has to refresh the page.

## Key features

- **Ticket lifecycle** with categories, priorities, status history, resolution summaries, closure, and reopening
- **Assignment and reassignment** by managers, with one current agent per ticket enforced in the database
- **Live conversations** between the customer and support staff, with catch-up after a lost connection
- **Private attachments** (PNG, JPEG, TXT, LOG) with content checks and storage quotas
- **AI Copilot** that drafts replies and looks up a customer's ticket history for staff to review
- **Invitation-based onboarding** with single-use codes and role limits on who can invite whom
- **Customer feedback** with a rating and comment after resolution
- **Email notifications** when a ticket is received, assigned, or resolved
- **Four workspaces** for customers, agents, managers, and super admins, with light and dark themes

## Technology stack

| Layer | Technologies |
| --- | --- |
| Backend | Java 21, Spring Boot 3.5.15, Spring Web, Spring Security, Spring Data JPA, Bean Validation, Lombok |
| Database | PostgreSQL, Flyway migrations |
| Authentication | JWT access tokens (JJWT), rotating refresh tokens, BCrypt |
| Real time | Spring WebSocket with STOMP and an in-process broker |
| AI | Spring AI 1.1.5, Gemini through its OpenAI-compatible endpoint |
| Email | Spring Mail over SMTP |
| API docs | springdoc OpenAPI and Swagger UI |
| Frontend | React 19, TypeScript, Vite, Tailwind CSS 4, React Router, TanStack Query, Axios, React Hook Form, Zod, STOMP.js, Radix UI |
| Testing | JUnit 5, Spring Boot Test, Vitest |

## Architecture

```mermaid
flowchart LR
    subgraph Browser
        UI["React application"]
    end

    subgraph Backend["Spring Boot, /frontline/v1"]
        SEC["Security filter<br/>JWT authentication"]
        API["REST controllers"]
        WS["STOMP endpoint /ws"]
        SVC["Services<br/>rules, access checks, transactions"]
        COP["Copilot service"]
        EVT["After-commit notifications"]
        REPO["JPA repositories"]
    end

    DB[("PostgreSQL")]
    GEM["Gemini API"]
    SMTP["SMTP server"]

    UI -- "REST" --> SEC --> API --> SVC
    UI -- "WebSocket" --> WS
    API --> COP
    COP --> SVC
    COP -- "Spring AI" --> GEM
    SVC --> REPO --> DB
    SVC --> EVT
    EVT -- "live events" --> WS
    EVT -- "ticket emails" --> SMTP
    SVC -- "invitations" --> SMTP
```

The backend is layered: controllers handle HTTP, services hold business rules and access checks, and repositories handle persistence. Notifications are sent only after the database transaction commits. See [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) for the detailed rules.

## Database design

```mermaid
erDiagram
    CUSTOMER ||--o{ TICKET : opens
    TICKET ||--o{ TICKET_ASSIGNMENT : "is assigned through"
    USERS ||--o{ TICKET_ASSIGNMENT : "works on"
    TICKET ||--o{ TICKET_TRANSITION : records
    TICKET ||--o| CHAT : has
    CHAT ||--o{ HISTORY : "contains messages"
    CUSTOMER |o--o{ HISTORY : sends
    USERS |o--o{ HISTORY : sends
    TICKET ||--o{ TICKET_ATTACHMENT : stores
    HISTORY |o--o{ TICKET_ATTACHMENT : "may link to"
    TICKET ||--o| CUSTOMER_FEEDBACK : receives
    USERS ||--o{ INVITATION : issues

    TICKET {
        bigint id PK
        varchar ticket_number UK
        varchar subject
        varchar category
        varchar priority
        varchar ticket_status
        bigint customer_id FK
    }
    TICKET_ASSIGNMENT {
        bigint id PK
        bigint ticket_id FK
        bigint agent_id FK
        bigint assigned_by FK
        boolean is_current_agent
    }
    HISTORY {
        bigint id PK
        bigint chat_id FK
        bigint customer_id FK
        bigint agent_id FK
        text message
        uuid client_message_id
    }
    TICKET_ATTACHMENT {
        uuid id PK
        bigint ticket_id FK
        bigint message_id FK
        varchar file_name
        bigint size_bytes
        bytea content
    }
```

Customers and staff (`users`) are stored in separate tables. `history` holds conversation messages, and `refresh_token` holds hashed session credentials. Flyway migrations are in [`src/main/resources/db/migration`](src/main/resources/db/migration) and run at startup.

## Roles and permissions

| Capability | Customer | Agent | Manager | Super admin |
| --- | :---: | :---: | :---: | :---: |
| Open tickets and give feedback | Yes | | | |
| View tickets | Own | Assigned | All | All |
| Send messages and attachments | Own | Assigned | All | All |
| Start work and resolve | | Assigned | All | All |
| Close and reopen | Own | | All | All |
| Assign, reassign, and set priority | | | Yes | Yes |
| Use the AI Copilot | | Assigned | All | All |
| Invite accounts | | Customers | Customers, agents | Customers, agents, managers |
| View the staff directory | | | | Yes |

## Main workflows

### Ticket lifecycle

```mermaid
stateDiagram-v2
    [*] --> OPEN: customer opens
    OPEN --> ASSIGNED: manager assigns
    ASSIGNED --> IN_PROGRESS: work starts
    ASSIGNED --> RESOLVED: resolved with summary
    IN_PROGRESS --> RESOLVED: resolved with summary
    RESOLVED --> CLOSED: customer or manager closes
    RESOLVED --> RE_OPENED: customer or manager reopens
    CLOSED --> RE_OPENED: customer or manager reopens
    RE_OPENED --> ASSIGNED: manager assigns
    RE_OPENED --> IN_PROGRESS: work resumes
    RE_OPENED --> RESOLVED: resolved with summary
```

### From request to resolution

1. A customer opens a ticket and receives an email. The ticket appears on the manager queue.
2. A manager assigns an agent. The ticket appears in the agent's list, and the customer is notified.
3. The agent and customer exchange messages and files on the ticket.
4. The agent resolves the ticket with a written summary.
5. The customer closes it and leaves a rating, or reopens it.

### Onboarding

A staff member sends an invitation by email. The recipient redeems the single-use code to register with the invited role. There is no open sign-up.

## API

The base path is `/frontline/v1`. With the backend running, Swagger UI is at <http://localhost:8080/frontline/v1/swagger-ui/index.html>.

| Area | Endpoints |
| --- | --- |
| Authentication | `POST /auth/{customer,user}/login`, `/register`, `/refresh`, `/logout` |
| Invitations | `POST /invite`, `GET /invite`, `DELETE /invite/{id}` |
| Tickets | `POST /ticket/open-ticket`, `GET /ticket`, `GET /ticket/all`, `GET /ticket/queue`, `GET /ticket/history`, `PATCH /ticket/status`, `PATCH /ticket/set-priority` |
| Assignment | `POST /assign`, `POST /assign/escalate`, `GET /assign/agent` |
| Conversations | `POST /chat`, `POST /chat/messages`, `GET /chat/messages` |
| Attachments | `POST /attachments`, `GET /attachments`, `GET /attachments/{id}/download` |
| Feedback | `POST /rating`, `GET /rating` |
| Staff | `GET /user/agents`, `GET /user/staff` |
| Copilot | `POST /copilot/chat` |

Requests, responses, status rules, and error formats are in the [API contract](docs/API_CONTRACT.md).

## Security

- Passwords are hashed with BCrypt.
- Access tokens last 15 minutes. Refresh tokens rotate on every use, and only their SHA-256 digests are stored.
- The frontend keeps tokens in memory, so a page reload requires a new sign-in.
- Every API route is explicitly allowed for specific roles. Everything else is denied.
- Services check ticket access on every request. A ticket the caller cannot access returns the same `404` as one that does not exist.
- Uploads are checked for type, content, size, and quota, and are always served as downloads.
- Secrets are read from environment variables.

This project has not been hardened for production. [Known limitations](docs/ARCHITECTURE.md#known-limitations) lists what is missing.

## AI Copilot

Staff can ask the Copilot about a ticket or have it draft a reply. It uses the Spring AI `ChatClient` with Gemini's OpenAI-compatible endpoint; the default model is `gemini-2.5-flash`.

The model can call one read-only tool, which returns ticket numbers and statuses from the selected customer's history. The tool applies the same access rules as the rest of the application. Drafts are editable, and nothing reaches the customer until the staff member sends it.

The `local` profile returns a predefined, clearly labeled reply by default, so the application runs without an API key.

## Real-time communication

Clients connect with STOMP over WebSocket at `/frontline/v1/ws` and authenticate in the CONNECT frame.

| Destination | Purpose |
| --- | --- |
| `/topic/manager` | Desk-wide ticket changes for managers and super admins |
| `/user/queue/tickets` | Ticket changes for one account, including removal after reassignment |
| `/topic/conversations/{ticketNumber}` | New messages and attachments on one ticket |

Access is checked when a client subscribes and again before each delivery. Clients send data through REST only, and reload missed messages through REST after reconnecting.

## Project structure

```text
Frontline/
├── src/main/java/com/atharva/frontline/
│   ├── config/         WebSocket, Spring AI and Copilot
│   ├── controller/     REST endpoints
│   ├── dto/            Request and response models
│   ├── entity/         JPA entities
│   ├── events/         Ticket and conversation events
│   ├── exception/      Error types and global handler
│   ├── filter/         JWT request filter
│   ├── local/          Demo data and file mailbox (local profile only)
│   ├── mapper/         Entity to DTO mapping
│   ├── repository/     Spring Data repositories
│   ├── security/       Route rules, authentication, ticket access
│   └── service/        Business logic
├── src/main/resources/ Configuration and Flyway migrations
├── src/test/           Backend tests
├── frontend/src/
│   ├── api/, auth/     HTTP client and session handling
│   ├── features/       Customer, staff and sign-in screens
│   ├── components/     Shared UI
│   ├── hooks/          Session, theme and socket hooks
│   ├── routes/         Role-aware routing
│   └── tests/          Frontend tests
├── docs/               Technical documentation and screenshots
└── scripts/            Windows launcher and settings template
```

## Getting started

These are the short steps. [docs/QUICK_START.md](docs/QUICK_START.md) has a detailed guide for IntelliJ IDEA on Windows.

### Prerequisites

- Java 21 JDK
- PostgreSQL (developed with version 18)
- Node.js 22.13 or later in the 22.x line, or 24 and later, with npm
- Optional: an SMTP account and a Gemini API key

Maven is not required because the repository includes the Maven wrapper.

### 1. Create the database

Run these commands in `psql` as an administrator:

```sql
CREATE ROLE frontline_local LOGIN;
\password frontline_local
CREATE DATABASE frontline_dev OWNER frontline_local;
```

Flyway creates the tables when the backend starts.

### 2. Configure the environment

| Variable | Required | Purpose |
| --- | :---: | --- |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | Yes | PostgreSQL connection |
| `JWT_SECRET` | Yes | Token signing key, at least 32 bytes. The Windows launcher generates one. |
| `MAIL_USERNAME`, `MAIL_PASSWORD` | Yes | SMTP credentials. Placeholders work with the `local` profile. |
| `API_KEY` | Yes | Gemini API key. A placeholder works with the `local` profile. |
| `SPRING_PROFILES_ACTIVE` | No | Set to `local` for the file mailbox and mock Copilot |
| `MAIL_HOST`, `MAIL_PORT` | No | SMTP server, defaults to Gmail on port 587 |
| `FRONTLINE_AI_BASE_URL`, `FRONTLINE_AI_MODEL` | No | AI endpoint and model |
| `FRONTLINE_INVITATION_REGISTRATION_URL` | No | Registration link included in invitation emails |
| `FRONTLINE_DEMO_ENABLED`, `FRONTLINE_DEMO_PASSWORD` | No | Creates demo accounts and tickets in the `local` profile |

Templates with placeholders are in [`scripts/local.env.ps1.example`](scripts/local.env.ps1.example) for Windows and [`.env.example`](.env.example) for other shells. The private copies are ignored by Git.

### 3. Run the backend

On Windows, copy the template, set `JAVA_HOME` and your database password, and start the launcher:

```powershell
Copy-Item .\scripts\local.env.ps1.example .\scripts\local.env.ps1
notepad .\scripts\local.env.ps1
.\scripts\Start-Backend.ps1
```

On macOS or Linux, edit your copy of the template before loading it:

```bash
cp .env.example .env
# Edit .env, then:
set -a; . ./.env; set +a
sh ./mvnw spring-boot:run
```

The API starts at <http://localhost:8080/frontline/v1>.

### 4. Run the frontend

```bash
cd frontend
npm ci
npm run dev
```

Open <http://localhost:5173>. Vite forwards API and WebSocket traffic to the backend. To use a different backend address, copy `frontend/.env.example` to `frontend/.env.local` and edit it.

### 5. Sign in

Both templates enable demo data, which creates six local accounts and four sample tickets:

| Sign-in tab | Role | Email |
| --- | --- | --- |
| Staff | Super admin | `atharvabhatkande@frontline.com` |
| Staff | Manager | `deeppatil@frontline.com` |
| Staff | Agent | `abidkasu@frontline.com`, `atharvaghongade@frontline.com` |
| Customer | Customer | `siddhijaiswal@frontline.com`, `prajwalgawade@frontline.com` |

The password is the value of `FRONTLINE_DEMO_PASSWORD` in your copy of the template. These are sample addresses, so keep the file mailbox enabled while demo data is in use. Use demo data only with a private local database.

## Tests

Backend tests cover role boundaries, sessions, the ticket lifecycle, conversations, attachments, and database migrations. They need a separate PostgreSQL database that can be safely discarded. On Windows, create `frontline_test` and run:

```powershell
.\scripts\Start-Backend.ps1 -Verify
```

Run the frontend checks from `frontend/`:

```bash
npm run typecheck
npm run lint
npm test
npm run build
```

## Screenshots

All accounts and tickets shown are demo data.

| Sign in | Customer dashboard |
| --- | --- |
| ![Sign-in page](docs/screenshots/01-login.png) | ![Customer dashboard](docs/screenshots/02-customer-dashboard.png) |

| New ticket | Ticket conversation |
| --- | --- |
| ![New ticket form](docs/screenshots/03-ticket-creation.png) | ![Customer view of a resolved ticket](docs/screenshots/04-customer-ticket-details.png) |

| Agent workspace | AI Copilot (local demonstration mode) |
| --- | --- |
| ![Agent view of an assigned ticket](docs/screenshots/05-agent-workspace.png) | ![Copilot draft panel](docs/screenshots/06-copilot.png) |

| Manager dashboard | Ticket queue |
| --- | --- |
| ![Manager dashboard](docs/screenshots/07-manager-dashboard.png) | ![Manager ticket queue](docs/screenshots/08-manager-queue.png) |

| Super admin dashboard | Invitations |
| --- | --- |
| ![Super admin dashboard](docs/screenshots/09-super-admin.png) | ![Invitation management](docs/screenshots/10-invitations.png) |

## Future enhancements

- Login throttling and attachment malware scanning
- Production setup for the first administrator, CORS, and restricted API docs
- Account suspension and role management for super admins
- Reporting on resolution times and agent workload
- Copilot actions that staff confirm, such as reassignment and priority changes
- An external message broker to support more than one backend instance

## Documentation

- [Quick start for Windows](docs/QUICK_START.md)
- [User manual](docs/USER_MANUAL.md)
- [Backend architecture](docs/ARCHITECTURE.md)
- [Frontend architecture](docs/FRONTEND_ARCHITECTURE.md)
- [API contract](docs/API_CONTRACT.md)
- [Manual test checklist](docs/MANUAL_TEST_CHECKLIST.md)

## Attribution

Developed by [Atharva Bhatkande](https://github.com/atharvabhatkande). Frontline began as an internship capstone project in June 2026 and was later extended with the React frontend, the AI Copilot, attachments, and stronger access control. The Git history keeps the original commits and authorship.
