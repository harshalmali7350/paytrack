# PayTrack

Multi-tenant invoicing and collections platform for Meridian Supplies.
Release v1.0.0. Design details: see the design document in the submission.

## Stack

Java 21, Spring Boot 4, Spring Security (JWT), Spring Data JPA, Flyway, MySQL 8,
JUnit 5, GitHub Actions, Docker.

## What it does

- Tenants with users in five roles (owner, finance manager, accountant, collector, read-only)
- Customers with GSTIN validation, addresses, payment terms and credit limit
- GST invoices with server-side totals (CGST and SGST within a state, IGST across states)
- Gapless invoice numbers per financial year, safe under concurrency
- Lifecycle: draft, issued, partially paid, paid. Issued invoices are never edited;
  corrections use a linked credit note
- Invoice and credit-note PDFs, downloaded through a signed 15-minute link
- Recurring invoices from a monthly template (change request)
- Client rule: every invoice is split between two payers (insurer and patient) with
  separate totals, GST, payments and balances

## Run locally

1. Create the database and user in MySQL 8:

   ```sql
   CREATE DATABASE paytrack CHARACTER SET utf8mb4;
   CREATE USER 'paytrack'@'localhost' IDENTIFIED BY 'choose-a-password';
   GRANT ALL PRIVILEGES ON paytrack.* TO 'paytrack'@'localhost';
   ```

2. Set environment variables (never commit them):

   | Variable | Meaning |
   |---|---|
   | `DB_PASSWORD` | database password |
   | `PAYTRACK_JWT_SECRET` | at least 32 random characters |
   | `DB_URL` | optional, default is local MySQL on port 3306 |
   | `DB_USERNAME` | optional, default `paytrack` |
   | `PAYTRACK_SEED_ENABLED` | `true` creates demo data on start |
   | `PAYTRACK_SEED_PASSWORD` | password of the demo owner (8+ characters) |

3. Start: `mvn spring-boot:run`. Flyway creates the tables.

With the seed on, a demo tenant (id 1) and the login `owner@meridian.test` are created.

## Quick tour of the API

```bash
# log in, returns {"token": "..."}
curl -X POST http://localhost:8080/api/auth/login -H "Content-Type: application/json" \
  -d '{"tenantId":1,"email":"owner@meridian.test","password":"<seed password>"}'

# customers, invoices (send the token as: Authorization: Bearer <token>)
POST /api/customers
POST /api/invoices                 create a draft
POST /api/invoices/{id}/issue
POST /api/invoices/{id}/payments   {"payer":"INSURER","amount":708.00}
POST /api/invoices/{id}/credit-note
GET  /api/invoices, GET /api/invoices/{id}
GET  /api/invoices/{id}/pdf-link   returns a signed, expiring URL
POST /api/recurring                monthly template
```

A user of one tenant gets 404 for another tenant's records. Without a token the API
answers 401, and a role without permission gets 403.

## Tests

`mvn test` runs 44 tests against MySQL. Create a second database `paytrack_test`
and a local `src/test/resources/application-test.properties` with its URL, user and
password (this file is git-ignored). GitHub Actions runs the same tests on every push
using a clean MySQL service container.

The tests cover: 20 parallel issues get 20 consecutive numbers, three hand-calculated
GST invoices, tenant isolation over HTTP, roles, recurring invoices (including two
instances at once), GSTIN checksum, PDF content, signed links and credit notes.

## Deploy (Docker)

The `Dockerfile` builds the jar and runs it. Provide the same environment variables
as above, with `DB_URL` pointing at a hosted MySQL over TLS, for example
`jdbc:mysql://HOST:PORT/DBNAME?sslMode=REQUIRED`. The server listens on `$PORT`.

## Known limitations

Credit notes reverse the whole invoice; there is no VOID endpoint yet; the payer split
is a percentage; the recurring job runs once a day, so it only fires while the
service is awake (missed days are caught up on the next run).
