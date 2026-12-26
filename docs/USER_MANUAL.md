# Frontline user manual

## A. Introduction

Frontline is a customer-support desk. A customer submits a request, a manager routes it to an agent, and the agent and customer work on it in a shared ticket conversation. Tickets keep their status history, messages, and files after closure and restart.

| Role | Main responsibilities |
| --- | --- |
| Customer | Create and track owned tickets, share messages and files, close or reopen tickets, and leave feedback. |
| Agent | Work on currently assigned tickets, reply to customers, share files, and resolve issues. |
| Manager | Monitor the desk queue, assign and reassign agents, set priority, review progress, and read feedback. |
| Super admin | Use desk-management tools, inspect staff roles and status, and manage outstanding invitations and onboarding. |

A request starts **Open**, becomes **Assigned** when routed, and can move to **In progress**. An agent or manager can resolve an assigned or in-progress ticket with a written summary. The customer or manager can then **Close** it or **Reopen** it if follow-up is needed. Reopened tickets can reenter the same workflow. Resolved and closed tickets retain readable conversation and files. New messages and uploads require an active ticket. A customer can submit feedback once per ticket after resolution or closure.

## B. Getting started

Use Windows PowerShell, Java 21, the pinned Maven 3.9.16 wrapper or an installed Maven 3.9.x, Node.js at least 22.13 in the 22.x line or 24+, npm 10+, and PostgreSQL 18. See [QUICK_START.md](QUICK_START.md) for the exact PostgreSQL commands that create `frontline_local`, `frontline_dev`, and `frontline_test`. The local profile binds to loopback and Flyway runs during Spring Boot startup.

1. From the repository root, set `JAVA_HOME` to the installed Java 21 JDK and prepend its `bin` directory to PATH if necessary.
2. Run `Copy-Item .\scripts\local.env.ps1.example .\scripts\local.env.ps1`. Edit the copy and set the database password. It is ignored by Git.
3. Run `.\scripts\Start-Backend.ps1`. A successful start exposes Swagger at <http://127.0.0.1:8080/frontline/v1/swagger-ui/index.html> and the OpenAPI JSON at <http://127.0.0.1:8080/frontline/v1/v3/api-docs>.
4. In a second terminal, run `Set-Location .\frontend`, `npm.cmd ci`, and `npm.cmd run dev -- --strictPort`. Open <http://localhost:5173>. Its development proxy calls Spring Boot at <http://127.0.0.1:8080/frontline/v1>.
5. Test with a demo account below. To stop, use **Ctrl+C** in each terminal. To restart, repeat steps 3 and 4, skipping npm install when dependencies are already present.

| Setting | Local purpose |
| --- | --- |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | JDBC URL and PostgreSQL role credentials. The example points to `127.0.0.1:5432/frontline_dev`. |
| `JWT_SECRET` | Server signing key. The launcher generates it into the private `.frontline-local/jwt.key` file and reloads it on restart. |
| `SPRING_PROFILES_ACTIVE=local` | Enables loopback local configuration. |
| `FRONTLINE_DEMO_ENABLED`, `FRONTLINE_DEMO_PASSWORD` | Explicit opt-in and initial password for local sample accounts. |
| `FRONTLINE_LOCAL_MAIL_MODE`, `MAIL_USERNAME`, `MAIL_PASSWORD` | Selects the file mailbox or configured SMTP. |
| `FRONTLINE_LOCAL_AI_MODE`, `API_KEY` | Selects the deterministic local suggestion or an actual configured AI provider. |
| `FRONTLINE_BACKEND_ORIGIN`, `VITE_API_BASE_URL` | Optional frontend settings in `frontend/.env.local` when the backend origin or API path differs. Only public values belong in Vite configuration. |

## C. Login and account setup

Open <http://localhost:5173> and choose **Customer** or **Staff**. Agents, managers, and super admins use **Staff**. Enter the account email and password and select **Sign in**. The workspace opens for the current role.

| Example email | Tab and role |
| --- | --- |
| `siddhijaiswal@frontline.com`, `prajwalgawade@frontline.com` | Customer |
| `abidkasu@frontline.com`, `atharvaghongade@frontline.com` | Staff, agent |
| `deeppatil@frontline.com` | Staff, manager |
| `atharvabhatkande@frontline.com` | Staff, super admin |

The example demo password is `Frontline-Local-Demo-2026!`. If you changed the initial password in local settings before seeding, use that value. Account seeding does not reset existing passwords.

To onboard a new account:

1. As staff, open **Invitations**. Enter the invitee email and select an allowed role, then **Send invitation**. An agent can invite customers, a manager can also invite agents, and a super admin can also invite managers.
2. In local file-mail mode, find the message for the invitee in `.frontline-local/mail/`. Copy the invitation code. Codes expire after 50 minutes and are valid once.
3. In another browser profile, open the sign-in page, select the correct **Customer** or **Staff** tab, and choose **Redeem your invitation**. Fill in the same email, code, and a password. Customers also supply a name and phone number.
4. Select **Redeem invitation** and sign in. The invitation disappears from **Pending invitations** after refresh. To invalidate an outstanding code, select **Revoke** next to the recipient and confirm.

Use the account menu at the top right and select **Sign out**. Tokens are held in tab memory. Refreshing the web page starts a new sign-in. While the page remains open, the app rotates credentials until the backend session expires. Sign in again when prompted. For a failed login, confirm the tab, email, and password. For failed redemption, check the email, role tab, expiration, and whether the code was used or revoked.

## D. Customer user guide

1. **Overview** shows counts for your tickets, recent activity, and links to **New ticket** and **View all tickets**.
2. Select **New ticket**, enter a subject, pick a category, and describe the problem. Select **Create ticket**. The saved ticket opens with a ticket number and **Open** status.
3. Open **My tickets** to review your requests. Use **Status** and **Sort by** to update the server list. **Search this page** matches a subject or ticket number among the shown results. Select a row to open its details.
4. In the ticket, read **Request details**, **Ticket information**, and **Status history**. Assignment and status change as the support team works on the request.
5. Type under **Your message**, then select **Send message**. Replies appear in **Conversation**. Select **Load more messages** when shown. The connection indicator reports when the app is reconnecting.
6. Under **Attachments**, choose a PNG, JPEG, TXT, or LOG file and select **Upload attachment**. The default file cap is 5 MiB. To link a file to your own message, select **Attach file** beneath that message before uploading. Use its download icon to get the original bytes.
7. After resolution, read the summary under **Resolution**. Select **Close ticket** and **Confirm close** if the result is satisfactory, or **Reopen ticket** and **Confirm reopen** for further help.
8. On a resolved or closed ticket, choose 1–5 under **Feedback**, optionally add a comment, then **Submit feedback**. A saved rating is shown on the ticket. Only one rating is accepted per ticket.

## E. Agent user guide

1. Sign in on **Staff**. Use the **Agent workspace** overview or **My assignments**. Counts and list results use your current assignments. Use **Status**, **Sort**, and **Search this page**.
2. Select a ticket. Check the requester, assigned agent, priority, and status. Select **Start work**, then **Confirm start**, on an assigned or eligible reopened ticket. The customer sees the updated state.
3. Enter a reply in **Your message** and select **Send message**. Use **Attachments** to view, download, or upload a file while the ticket is active.
4. In **AI Copilot**, type a request such as “Draft a reply asking the customer to retry the link,” then select **Ask Copilot**. In local mode the reply is a predefined demonstration. Edit **Editable suggestion**, select **Use in reply**, then review the text in **Your message**. Select **Send message** only when ready. The standalone **Copilot** page accepts an accessible ticket number for drafting or querying its permitted history.
5. Select **Resolve ticket**, fill in **Resolution summary**, and select **Confirm resolution**. The customer can see the summary. Managers own assignment changes. If a ticket is reassigned to someone else, it leaves your list and the previous details become unavailable.

## F. Manager user guide

1. Sign in on **Staff**. **Support desk** displays all-ticket, unassigned, in-progress, and resolved counts from the backend, plus recently updated tickets.
2. Open **Ticket queue**. Use **Assignment → Unassigned** to see work awaiting routing, or **Assigned** for routed work. Use **Status**, **Priority**, **Category**, **Sort**, and the ticket number or subject **Search**. Use **Previous** and **Next** when available.
3. Select a ticket. Under **Manage ticket**, choose an active agent and select **Assign ticket**, then **Confirm assignment**. To replace the current owner, choose another agent, select **Reassign ticket**, and confirm. Reopen a finished ticket before reassignment.
4. Choose a value under **Priority** and select **Save priority**. Read progress in **Status history**. A manager can start work or resolve an eligible ticket with an assignee and can close or reopen when the lifecycle permits.
5. Open **Agents** to review active agents and their assignment counts. Select **View assignments** to open the queue filtered to that agent.
6. On a ticket, read the customer's saved rating and comment under **Feedback**. A ticket without a submitted rating explains that state. Queue figures and changes use real ticket data and live notifications.

## G. Super-admin user guide

1. On **Staff**, sign in with a super-admin account. The **Administration** workspace links to the desk queue, agents, staff accounts, invitations, and Copilot.
2. Open **Staff accounts** to view account emails, roles, and enabled or disabled status. This directory is read-only. Role changes and account suspension are outside the current UI.
3. Open **Invitations** and select **Manager**, **Agent**, or **Customer** as appropriate. The list covers outstanding invitations across the desk. Confirm **Revoke invitation** to cancel a code.
4. Invite a manager or agent and send them the sign-in URL, the correct **Staff** tab instructions, and their code through a private channel. There is no super-admin invitation option. The initial administrator is provisioned by the development initializer for this demo.
5. Use **Ticket queue** and **Agents** for the same queue operations available to managers.

## H. End-to-end demonstration

Use separate browser profiles or regular and InPrivate windows to keep each role visible. Sessions are held per tab. Keep the tabs open or be prepared to sign in again after a reload.

| Step | Account and page | Action and expected result |
| --- | --- | --- |
| 1 | Admin → **Invitations** | Enter `swapnilpatil@frontline.com`, select **Manager**, then **Send invitation**. The recipient appears in **Pending invitations**. |
| 2 | New staff profile → **Redeem your invitation** | Select **Staff**. Read the local inbox message, enter the invitee email, code, and a chosen password, and select **Redeem invitation**. Sign in with that account and expect the Manager workspace. |
| 3 | Siddhi → **New ticket** | Enter “Verification link expired”, choose **Account**, and describe when the verification link arrived. Select **Create ticket**. Copy the ticket number from the detail page. |
| 4 | Manager → **Ticket queue** | Select **Unassigned**, search by subject or number, and open the matching ticket. It shows Siddhi as the requester and **Open**. |
| 5 | Manager → ticket → **Manage ticket** | Choose Abid, select **Assign ticket**, and confirm. The ticket becomes **Assigned** and appears in Abid's queue. |
| 6 | Abid → **My assignments** | Open the new ticket, select **Start work**, then confirm. Siddhi sees **In progress**. |
| 7 | Siddhi and Abid → ticket → **Conversation** | Siddhi sends “The link expires before I can open it.” Abid replies “I’ll check the email delivery.” Both replies appear in the other profile. |
| 8 | Siddhi → **Attachments** | Choose a small UTF-8 `verification.log` and select **Upload attachment**. Abid sees its metadata. |
| 9 | Abid → **Attachments** | Select the file's download icon. Open the saved file and confirm the bytes match the original. |
| 10 | Abid → **AI Copilot** | Ask for a reply requesting a retry. Edit the suggestion, select **Use in reply**, and confirm Siddhi receives nothing until Abid selects **Send message**. |
| 11 | Abid → ticket | Select **Resolve ticket**. Enter “A new verification link was issued.” Select **Confirm resolution**. Siddhi sees the written resolution. |
| 12 | Siddhi → ticket | Select **Close ticket** and confirm. Under **Feedback**, choose 5, enter “Helpful support”, and submit. |
| 13 | Manager → same ticket | Read “Helpful support” and the rating under **Feedback**. |
| 14 | Siddhi → same ticket | Select **Reopen ticket** and confirm. The conversation becomes writable again and the previous feedback stays visible. |

## I. Screenshots

These are captures of the running local application with demo accounts.

| Screen | Capture |
| --- | --- |
| Login | [Login](screenshots/01-login.png) |
| Customer dashboard | [Customer dashboard](screenshots/02-customer-dashboard.png) |
| Ticket creation | [New ticket](screenshots/03-ticket-creation.png) |
| Customer ticket details | [Ticket details](screenshots/04-customer-ticket-details.png) |
| Agent workspace | [Assigned ticket](screenshots/05-agent-workspace.png) |
| AI Copilot panel | [Copilot draft](screenshots/06-copilot.png) |
| Manager dashboard | [Support desk](screenshots/07-manager-dashboard.png) |
| Manager queue | [Ticket queue](screenshots/08-manager-queue.png) |
| Super-admin portal | [Administration](screenshots/09-super-admin.png) |
| Invitation management | [Pending invitations](screenshots/10-invitations.png) |

## J. Troubleshooting

| Problem | What to check |
| --- | --- |
| PostgreSQL connection or password error | Run `Get-Service 'postgresql*'`. Try `psql.exe -h 127.0.0.1 -U frontline_local -d frontline_dev` using your installation's executable path. Check that `DB_URL`, role, password, port, and database owner match the settings. |
| Flyway migration error | Read the first migration error in the backend terminal. Confirm that you connected to the intended database. Back up any valuable database before migration repair. Use a separate empty local database to reproduce a fresh install and keep the migration history intact. |
| Backend startup fails | Verify that `JAVA_HOME` points to Java 21, the settings file exists, and the PostgreSQL role can create tables. Run `.\mvnw.cmd -v`. The first wrapper run needs Maven repository access. |
| Frontend startup fails | Run `node -v` and `npm.cmd ci` inside `frontend/`. Use `npm.cmd run dev -- --strictPort` and read the startup URL. |
| Port conflicts | Check `Get-NetTCPConnection -State Listen -LocalPort 5173,8080`. Stop the known process from its terminal. If you change the backend port, also set `FRONTLINE_BACKEND_ORIGIN` in `frontend/.env.local`. |
| CORS or API requests fail in the browser | Use the Vite URL at port 5173 with the same-origin `/frontline/v1` path. Check Swagger directly to verify the backend before checking the proxy. Restart Vite after changing environment settings. |
| Login fails or expires | Check Customer versus Staff and the invitation email. Sign in again after a reload or expiry. Check the seeded database and initial password if using demos. |
| WebSocket is reconnecting | Verify that backend and Vite are both up and serving the same proxied API path. The UI resubscribes and uses REST to retrieve missed conversation messages. Reassignment can remove an agent's access while they are viewing the ticket. |
| File rejected | Use PNG, JPEG, or UTF-8 TXT/LOG, a simple filename, and a file no larger than 5 MiB with default settings. A resolved or closed ticket can still be downloaded but must be reopened for uploads. A size or quota error can also reflect the total on the ticket or uploader account. |
| Invitation email missing | Check `.frontline-local/mail/` in file mode, or the provider's delivery log in SMTP mode. Verify the recipient and sender credentials if using a provider. |
| Copilot fails | Confirm that the signed-in staff account can read the ticket. In live mode check the API key, provider URL, and configured model. The local profile's mock reply needs no external provider. |

### Optional live SMTP and AI

Use the ignored `scripts/local.env.ps1` for secrets.

- For live SMTP, set `FRONTLINE_LOCAL_MAIL_MODE=smtp`, `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, and `MAIL_PASSWORD`. Use a provider that supports authenticated STARTTLS. For Gmail, use the SMTP endpoint on port 587 and follow the account's app-password requirements if enabled. [Google SMTP configuration](https://developers.google.com/workspace/gmail/imap/imap-smtp) [Google app passwords](https://support.google.com/accounts/answer/185833)
- For live AI, set `FRONTLINE_LOCAL_AI_MODE=live` and provide `API_KEY` from Google AI Studio for the default Gemini-compatible endpoint. You can set `FRONTLINE_AI_BASE_URL` and `FRONTLINE_AI_MODEL` for a compatible provider and model. Check the provider's data-handling terms before sending real customer content. [Gemini API keys](https://ai.google.dev/gemini-api/docs/api-key) [Gemini OpenAI compatibility](https://ai.google.dev/gemini-api/docs/openai)
- Restart Spring Boot after editing settings. Check live SMTP and live AI with your own credentials before relying on them.

## K. Known limitations

The local ticket workflow, scoped conversations, attachments, feedback, invitations, and read-only staff directory are available. Customer and agent search covers the displayed page. The agent queue supports filtering and sorting within current assignments. The manager queue supports server-side subject and ticket number search. Copilot suggestions are editable and require a separate action to send.

The local profile and demo accounts are for private loopback testing. Outstanding work includes login throttling, attachment malware scanning, the V6 legacy assignment rollout review, and production provisioning. Cloud deployment is outside this local setup. See the [manual testing checklist](MANUAL_TEST_CHECKLIST.md) for environment-specific follow-up.
