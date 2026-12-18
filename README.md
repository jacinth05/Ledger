# Ledger · Smart Expense Management System

## Live Demo

[Open Ledger](https://ledger-pfxk.onrender.com/)

## Start on Windows

1. Extract the entire ZIP into a writable folder, such as Documents. Open the Ledger folder in VS Code.
2. Check `java -version` in PowerShell. Java 21 is the tested runtime. If Java is missing, install a JDK 21 distribution and add its bin folder to PATH.
3. Double-click **Start-Ledger.cmd**. Keep the window open. Alternatively run `java -jar ledger.jar` from this folder and visit http://127.0.0.1:8080 in your browser. Wait until the console prints Started LedgerApplication.
4. Click **Create account**. Use a new email and a unique password of at least eight characters. There is no default account. Registration creates your own categories.
5. Stop with Ctrl+C. Start again from the same folder to see your records.

The supplied JAR bundles the frontend, backend and dependencies. The default local profile stores data in a file under ./data. This H2 database is for local use on your computer. Protect this folder and keep it out of Git. Close Ledger before backing it up. If you want MySQL from day one, complete the next section before entering any records. Switching databases does not copy accounts or records. Use the same host throughout a session.

![Dashboard with example figures](docs/dashboard.png)

## Use MySQL

Install and start MySQL 8 with enforced CHECK constraints. Open database/setup.sql in Workbench. Replace CHANGE_ME with a new password and execute the script as an administrator once. This creates a dedicated application user and an empty database. The Flyway migration in backend/src/main/resources/db/migration creates the five tables and indexes at startup. Do not manually run the migration as well.

From the folder containing ledger.jar, run these PowerShell commands.

```powershell
Copy-Item .env.example .env
$bytes = New-Object byte[] 32
$rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
$rng.GetBytes($bytes)
$rng.Dispose()
[Convert]::ToBase64String($bytes)
notepad.exe .env
```

Paste your generated Base64 value into JWT_SECRET and the database password into DB_PASSWORD. Keep spring.profiles.active=mysql and confirm the port. Use unquoted Java properties syntax. Escape literal backslashes as double backslashes. Save as .env, without .txt. Avoid saving your actual password in the SQL script. Do not commit the secrets. Restart the app. Check the console for the mysql profile and jdbc:mysql. The supplied Flyway version may warn about MySQL 8.4 being newer than its tested range. The initial migration and app workflow were tested against MySQL 8.4 here. Back up an existing database before upgrades.

## Try a complete month

Use Add transaction to enter ₹30,000 of Salary income, then ₹2,000 of Food and ₹1,000 of Transport expenses in the same month. Open Budget and save ₹5,000. Overview should show ₹27,000 net balance, ₹3,000 spent, ₹2,000 of the limit remaining and 60% used. Edit or delete a transaction and reopen Overview. Limits can be exceeded. The balance is income minus expenses for the selected month, with no prior balance carried over.

Transactions opens on the selected month. Clear filters displays all dates. Search matches description or category. Sort by date or amount. The pencil edits an entry and the bin asks before deletion. Move entries out of a category before removing it. Categories are private to the signed-in account.

## Develop and rebuild

Use JDK 21, Node.js 22.12+ or 24 and npm. The Maven wrapper downloads Maven on first use. Internet access is needed to rebuild. The prebuilt app can run locally offline. Stop the packaged app before starting the development backend.

Terminal 1 in the project root (PowerShell)

```powershell
Set-Location backend
.\mvnw.cmd clean verify
.\mvnw.cmd spring-boot:run
```

Terminal 2 in the project root

```powershell
Set-Location frontend
npm.cmd ci
npm.cmd test
npm.cmd run dev
```

Open the Vite URL, normally http://localhost:5173. Vite proxies /api to 127.0.0.1:8080. Edit frontend/src and backend/src/main/java/in/ledger. When starting Java from backend, .env and the local data directory are relative to backend. Copy the root .env into backend if you want the same MySQL connection.

Run `.\Build.cmd` in the root to test and rebuild ledger.jar on Windows. On Linux or macOS use `sh build.sh`. Both scripts replace backend/src/main/resources/static with generated frontend files. Edit the source in frontend/src. A clean Git checkout requires the build script to generate static assets. The ZIP contains the compiled assets as well.

## Learning guide

| Concept | Files to examine |
| --- | --- |
| HTML, CSS Grid, Flexbox, forms, responsive layouts | frontend/index.html and src/style.css |
| React props, state, context, BrowserRouter, navigation | frontend/src/main.jsx |
| Hooks, reusable components, filters, useParams, useRef, useMemo, useCallback | frontend/src/pages.jsx |
| Axios, promises, interceptors, async/await | frontend/src/api.js |
| Java constructors, methods, enums in framework APIs, collections, loops, decisions and BigDecimal | LedgerService.java |
| Dependency injection, DTO records, REST CRUD | LedgerController.java, LedgerService.java |
| Entities, inheritance, Spring Data interfaces, owner-scoped queries | Models.java and Repositories.java |
| Validation and exceptions | Errors.java, input records |
| BCrypt, role checks, CSRF, authentication, JWT and refresh | SecurityConfig.java and AuthController.java |
| SQL keys, constraints, indexes, relationships | db/migration/V1__ledger.sql |
| Automated checks | LedgerTests.java and frontend/src/format.test.js |

The backend keeps related classes together in one Java package for easier navigation. A controller gets the authenticated user ID from the verified token. The service checks ownership, applies business rules and asks repositories to read or write data. Amounts use BigDecimal and DECIMAL(12,2). API responses encode money as decimal strings.

## APIs and testing

Swagger UI runs locally at http://127.0.0.1:8080/swagger-ui/index.html and the OpenAPI document at /v3/api-docs. A snapshot is included in openapi.json. Import Ledger.postman_collection.json into Postman and run it in order with cookies enabled. This local walkthrough creates a random test account, writes example data, checks the summary and removes its example entries. The account remains. Use a development database.

GET /api/auth/csrf supplies the cookie and the header name and value for auth POST requests. Send both with register, login, refresh and logout. Use the accessToken from login for Swagger Authorize or the Authorization Bearer header on business endpoints. Access tokens expire in 15 minutes. Refresh cookies rotate and have a seven-day lifetime. Logout revokes the refresh token. An already issued access token stays valid until expiry. The React app keeps access tokens in memory.

## Deploy on an HTTPS server

The single JAR serves both React and /api. Use a Linux server with Java 21, MySQL and nginx. The included deployment templates assume a dedicated ledger system account, an existing DNS record and TLS certificate, and a reverse proxy on the same machine.

1. Provision a private MySQL database with a dedicated user. Adapt database/setup.sql for the actual host. Use a verified TLS connection for a remote DB and restrict network access. Back up before migrations.
2. Put ledger.jar in /opt/ledger. Give the service account read access. Configure /etc/ledger.env with DB_URL, DB_USERNAME, DB_PASSWORD and a new JWT_SECRET, one per line. Restrict access to the file. The supplied systemd unit activates prod, binds to loopback, enables Secure cookies and disables API documentation.
3. Install deploy/ledger.service under /etc/systemd/system. Run `sudo systemctl daemon-reload` then `sudo systemctl enable --now ledger`. Inspect `sudo journalctl -u ledger`.
4. Update the domain and certificate paths in deploy/nginx.conf. Place the result under /etc/nginx/conf.d/ledger.conf. Run `sudo nginx -t` and reload nginx. Only expose the HTTPS proxy and HTTP redirect publicly. Keep port 8080 and MySQL private. The proxy limits registration and login attempts.
5. Verify registration, login, cookie flags, refresh, private data isolation, backups and restore on staging. Check dependency updates and review security before handling real financial data. The server deployment templates have not been run on a live host.

## Troubleshooting

- If port 8080 is occupied, stop the other Spring Boot app or run `java -jar ledger.jar --server.port=8090` and open http://127.0.0.1:8090 manually.
- If PowerShell blocks npm.ps1, use npm.cmd. If Java is missing from a new terminal, check `Get-Command java` and JAVA_HOME.
- If MySQL rejects access, verify the database name, password, host and privileges. An invalid JWT_SECRET must be replaced with the Base64 output above.
- A locked local database usually means another copy is running. Close that copy instead of deleting your data.
- If a page is stale after switching profiles, sign out and refresh. For production use HTTPS, since the prod cookie will not be sent over ordinary HTTP.
