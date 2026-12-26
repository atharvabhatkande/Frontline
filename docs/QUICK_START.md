# Frontline quick start for IntelliJ IDEA on Windows

## Prerequisites

Install a Java 21 JDK, PostgreSQL 18, and Node.js 22.13+ in the 22.x line or Node.js 24+. Use npm 10+ with the checked-in lockfile. Use `mvnw.cmd` to download the pinned Maven 3.9.16, or use an installed Maven 3.9.x with the launcher's `-Maven` parameter. Local verification used Java 21.0.9, Maven 3.9.11, PostgreSQL 18.4, Node.js 26.15, and npm 11.21. [Maven Wrapper documentation](https://maven.apache.org/tools/mavenwrapper.html)

1. Select **File → Open** and open the `Frontline` repository root, which contains `pom.xml` and `frontend/`. If IntelliJ prompts you to load the Maven project, accept and wait for dependencies to resolve.
2. Open **File → Project Structure → Project** and set **SDK** to a Java 21 JDK. If Maven sync uses a different Java version, open **Settings → Build, Execution, Deployment → Build Tools → Maven → Importing** and set **JDK for importer** to the project JDK. [JetBrains JDK settings](https://support.jetbrains.com/hc/en-us/articles/40252201177618-Which-JDK-is-IntelliJ-IDEA-using-for-your-project)
3. Open IntelliJ’s **Terminal** and use PowerShell for the commands below. Start in the repository root.

## Create the databases once

Start your PostgreSQL Windows service if needed. Adjust the `psql.exe` path for your installation.

```powershell
Get-Service 'postgresql*'
& 'C:\Program Files\PostgreSQL\18\bin\psql.exe' -h 127.0.0.1 -U postgres -d postgres
```

At the `psql` prompt run these commands. Enter a new local password when prompted by `\password`.

```sql
CREATE ROLE frontline_local LOGIN;
\password frontline_local
CREATE DATABASE frontline_dev OWNER frontline_local;
CREATE DATABASE frontline_test OWNER frontline_local;
\q
```

An existing role or database can be reused when it has the intended owner and contains only the corresponding local development or test data.

## Run the backend in IntelliJ IDEA

Create a private local signing key from the repository root. This uses the same key file as the optional PowerShell launcher. Run it once.

```powershell
New-Item -ItemType Directory -Path .frontline-local -Force | Out-Null
if (!(Test-Path -LiteralPath .frontline-local\jwt.key)) {
    $keyBytes = [byte[]]::new(48)
    $rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
    try { $rng.GetBytes($keyBytes) } finally { $rng.Dispose() }
    [System.IO.File]::WriteAllText((Join-Path $PWD.Path '.frontline-local\jwt.key'), [Convert]::ToBase64String($keyBytes))
}
```

1. Open **Run → Edit Configurations**, select **+ → Application**, and name it `Frontline Backend`.
2. Set **Main class** to `com.atharva.frontline.FrontlineApplication`, **JRE** to Java 21, and **Working directory** to the repository root. If prompted for a classpath module, select the Maven module that contains `src/main/java`. [JetBrains Application run configuration](https://www.jetbrains.com/help/idea/run-debug-configuration-java-application.html)
3. Open the **Environment variables** editor and add the entries below. Keep **Store as project file** unchecked so the configuration stays local. [JetBrains environment variable settings](https://www.jetbrains.com/help/idea/program-arguments-and-environment-variables.html)

| Variable | Value |
| --- | --- |
| `SPRING_PROFILES_ACTIVE` | `local` |
| `DB_URL` | `jdbc:postgresql://127.0.0.1:5432/frontline_dev` |
| `DB_USERNAME` | `frontline_local` |
| `DB_PASSWORD` | The password you chose for `frontline_local` |
| `JWT_SECRET` | The contents of `.frontline-local/jwt.key` |
| `MAIL_USERNAME` | `frontline@frontline.demo.invalid` |
| `MAIL_PASSWORD` | `unused-by-file-mailbox` |
| `API_KEY` | `unused-by-local-copilot` |
| `FRONTLINE_DEMO_ENABLED` | `true` to create demo accounts and tickets on your local database |
| `FRONTLINE_DEMO_PASSWORD` | `Frontline-Local-Demo-2026!` for the demo sign-in below |

Select **Apply → OK**, then choose `Frontline Backend` in the toolbar and click **Run** or **Debug**. Wait for `Started FrontlineApplication` in the Run window. Flyway applies and validates migrations at startup. With demo seeding enabled, startup creates six demo accounts and four sample tickets. The local profile uses a file mailbox and mock Copilot by default, so the sample mail and AI values above are development placeholders.

If IntelliJ reports missing Lombok-generated methods during its build, reload the Maven project and check **Settings → Build, Execution, Deployment → Compiler → Annotation Processors → Enable annotation processing**.

## Run the React frontend in IntelliJ IDEA

Open a separate IntelliJ **Terminal** tab at the repository root and install the locked dependencies.

```powershell
Set-Location .\frontend
npm.cmd ci
```

To start the frontend from the Run toolbar, open **Run → Edit Configurations → + → npm** if the template is available. Name it `Frontline Frontend`, select `frontend/package.json`, choose **Command** `run-script` and **Scripts** `dev`, and select your installed Node.js runtime. Save and click **Run**. Check that Vite reports port 5173. If it chooses a different port, stop the other process using port 5173 and restart Vite so local invitation links continue to work. [JetBrains npm run configuration](https://www.jetbrains.com/help/idea/run-debug-configuration-npm.html)

You can also run Vite from the same Terminal tab after `npm.cmd ci`.

```powershell
npm.cmd run dev -- --strictPort
```

Visit Swagger to confirm the backend is responding, then open the frontend to sign in. Vite forwards API and WebSocket traffic to port 8080.

| Service | Address |
| --- | --- |
| Frontend | <http://localhost:5173> |
| Backend API base | <http://127.0.0.1:8080/frontline/v1> |
| Swagger UI | <http://127.0.0.1:8080/frontline/v1/swagger-ui/index.html> |
| OpenAPI JSON | <http://127.0.0.1:8080/frontline/v1/v3/api-docs> |

### Local demo sign-in

All six demo accounts use the configured `FRONTLINE_DEMO_PASSWORD`. With the example settings it is `Frontline-Local-Demo-2026!`. The runner creates missing accounts and preserves passwords on accounts already created.

| Sign-in tab | Role | Email |
| --- | --- | --- |
| Staff | Super admin | `admin@frontline.demo.invalid` |
| Staff | Manager | `manager@frontline.demo.invalid` |
| Staff | Agent | `ava@frontline.demo.invalid`, `noah@frontline.demo.invalid` |
| Customer | Customer | `maya@frontline.demo.invalid`, `jordan@frontline.demo.invalid` |

### Try one complete ticket

1. As Maya, choose **New ticket**, enter a subject and description, then select **Create ticket**.
2. In a separate browser profile, sign in as the manager. Open **Ticket queue**, select the new ticket, choose Ava under **Assign agent**, and confirm.
3. As Ava, open **My assignments**, select the ticket, and select **Start work**. Send a reply. Ask Copilot for a suggestion and use **Use in reply** only if you want to copy it into the composer. **Send message** is a separate action.
4. As Ava, select **Resolve ticket**, enter a resolution summary, and confirm. As Maya, read the resolution, close the ticket, and submit feedback. The manager can read it in the ticket details.

The local profile writes email to `.frontline-local/mail/` and returns labeled mock Copilot suggestions. See [the user manual](USER_MANUAL.md) for invitation redemption, actual provider settings, screenshots, and troubleshooting.

## Verify and stop

For the optional PowerShell launcher or terminal-based backend verification, open an IntelliJ **Terminal** tab at the repository root. Set `JAVA_HOME` to the Java 21 JDK folder and prepare the ignored settings file once. If the settings file already exists, open your existing copy and keep its settings.

```powershell
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-21' # Use your actual JDK path.
if (!(Test-Path .\scripts\local.env.ps1)) {
    Copy-Item .\scripts\local.env.ps1.example .\scripts\local.env.ps1
}
notepad .\scripts\local.env.ps1
```

Set `DB_PASSWORD` in that file, then run tests against the dedicated `frontline_test` database. For an optional terminal-based startup, run `.\scripts\Start-Backend.ps1` after stopping the IDE backend.

```powershell
.\scripts\Start-Backend.ps1 -Verify
.\scripts\Start-Backend.ps1 -Package
# Stop any backend using port 8080 before starting the built JAR.
.\scripts\Start-Backend.ps1 -RunJar
```

If using installed Maven, supply its path, for example `-Maven 'C:\tools\apache-maven\bin\mvn.cmd'`.

```powershell
Set-Location .\frontend
npm.cmd run typecheck
npm.cmd run lint
npm.cmd test
npm.cmd run build
```

Use the red **Stop** button in IntelliJ for processes launched from the toolbar. Press **Ctrl+C** in the corresponding Terminal tab for processes started there. To restart, select and run the same configurations or commands. PostgreSQL retains the tickets, messages, and files.
