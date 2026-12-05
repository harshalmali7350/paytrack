# PayTrack

PayTrack is a Java/Spring Boot REST API for managing customers, invoices, invoice payments, recurring invoice templates, and invoice PDF downloads. It uses tenant-aware data access so authenticated requests operate within the tenant carried in the user's JWT.

> **Project status:** Backend APIs and database migrations are present. A frontend/UI and production deployment are not documented as complete yet. The API examples below are based on the controllers currently in this repository.

## Features

- Tenant-scoped customer and invoice operations
- Customer GSTIN and address details
- Create invoice drafts, issue invoices, and record payments
- Split invoice payments between `INSURER` and `PATIENT`
- Create recurring invoice templates
- Generate invoice PDFs through short-lived signed download links
- JWT-based stateless authentication and role-based authorization
- MySQL persistence with Flyway migrations
- Docker image build support and GitHub Actions test workflow

## Technology Stack

- Java 21
- Spring Boot
- Spring Web MVC, Spring Data JPA, Spring Security, and Bean Validation
- JWT bearer-token authentication
- MySQL 8 and Flyway
- Maven
- OpenPDF
- Docker and GitHub Actions

## Prerequisites

- JDK 21
- MySQL 8
- Git
- Docker (optional, for building/running the container)

The included Maven Wrapper (`mvnw` / `mvnw.cmd`) downloads and uses the configured Maven distribution; a separate Maven installation is not normally required.

## Configure MySQL

Create a database and a user that can access it. Example for a local development database (change the password to your own):

```sql
CREATE DATABASE paytrack;
CREATE USER 'paytrack'@'localhost' IDENTIFIED BY 'change-this-password';
GRANT ALL PRIVILEGES ON paytrack.* TO 'paytrack'@'localhost';
```

Flyway runs the versioned SQL migrations from `src/main/resources/db/migration` when the application starts. Hibernate is configured to validate the schema rather than create it.

## Configuration

The application reads these environment variables:

| Variable | Purpose | Default / example |
|---|---|---|
| `DB_URL` | MySQL JDBC connection URL | `jdbc:mysql://localhost:3306/paytrack?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true` |
| `DB_USERNAME` | Database user | `paytrack` |
| `DB_PASSWORD` | Database password | Set your local/production password |
| `PAYTRACK_JWT_SECRET` | Secret used to sign and verify JWTs | Set a strong, private secret of at least 32 bytes |
| `PORT` | HTTP port | `8080` |

For local development, create `src/main/resources/application-local.properties` (it is imported optionally by the main configuration) and set:

```properties
DB_URL=jdbc:mysql://localhost:3306/paytrack?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true
DB_USERNAME=paytrack
DB_PASSWORD=change-this-password
PAYTRACK_JWT_SECRET=replace-with-a-private-random-secret-of-at-least-32-bytes
PORT=8080
```

Do not commit passwords, JWT secrets, or other credentials. Use your deployment platform's secret/environment-variable settings for production.

## Run Locally

Start MySQL and ensure the database/user and configuration above are ready. From the repository root, run:

### Windows (PowerShell)

```powershell
.\mvnw.cmd clean test
.\mvnw.cmd spring-boot:run
```

### Linux / macOS / Git Bash

```bash
./mvnw clean test
./mvnw spring-boot:run
```

The API listens on `http://localhost:8080` by default. It is a backend API, so opening `/` in a browser may not show a web page.

## Build and Run the JAR

```bash
./mvnw clean package
java -jar target/paytrack-0.0.1-SNAPSHOT.jar
```

On Windows, use `mvnw.cmd` instead of `./mvnw`.

## Docker

Build the image from the repository root:

```bash
docker build -t paytrack .
```

Run it with your MySQL connection and secrets configured. For Docker Desktop connecting to MySQL running on the host, `host.docker.internal` can be used as the database hostname:

```bash
docker run --rm -p 8080:8080 \
  -e DB_URL='jdbc:mysql://host.docker.internal:3306/paytrack?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true' \
  -e DB_USERNAME='paytrack' \
  -e DB_PASSWORD='change-this-password' \
  -e PAYTRACK_JWT_SECRET='replace-with-a-private-random-secret-of-at-least-32-bytes' \
  paytrack
```

The database must be reachable from the container. Do not put real credentials directly into shell history or commit a secrets file.

## Authentication

There is no public registration endpoint in the current API. A user account must already exist in the database before login. Authenticate with the tenant ID, email, and password:

```bash
curl -X POST http://localhost:8080/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"tenantId":1,"email":"user@example.com","password":"your-password"}'
```

The response contains a JWT token. Send it as a bearer token when calling protected endpoints:

```text
Authorization: Bearer <token>
```

The token expires after 8 hours. Access to write operations is restricted by role in the security configuration.

## API Reference

Base URL for local development: `http://localhost:8080`.

| Method | Endpoint | Purpose | Authentication |
|---|---|---|---|
| `POST` | `/api/auth/login` | Log in and receive a JWT | Public |
| `POST` | `/api/customers` | Create a customer | Bearer token; Owner, Finance Manager, or Accountant |
| `GET` | `/api/customers` | List customers for the authenticated tenant | Bearer token |
| `POST` | `/api/invoices` | Create an invoice draft | Bearer token; Owner, Finance Manager, or Accountant |
| `GET` | `/api/invoices` | List invoices for the authenticated tenant | Bearer token |
| `GET` | `/api/invoices/{id}` | Get an invoice | Bearer token |
| `POST` | `/api/invoices/{id}/issue` | Issue an invoice | Bearer token; Owner, Finance Manager, or Accountant |
| `POST` | `/api/invoices/{id}/payments` | Record a payment | Bearer token; Owner, Finance Manager, Accountant, or Collector |
| `POST` | `/api/recurring` | Create a recurring invoice template | Bearer token; Owner or Finance Manager |
| `GET` | `/api/invoices/{id}/pdf-link` | Create a signed PDF download link | Bearer token |
| `GET` | `/api/documents/{token}` | Download the PDF using a valid signed link | Public link; expires after 15 minutes |

### Example: Create a customer

```bash
curl -X POST http://localhost:8080/api/customers \
  -H 'Authorization: Bearer <token>' \
  -H 'Content-Type: application/json' \
  -d '{
    "name":"Example Customer",
    "gstin":"",
    "billingAddress":"Billing address",
    "shippingAddress":"Shipping address",
    "shippingStateCode":"27",
    "paymentTermsDays":30,
    "creditLimit":50000.00
  }'
```

### Example: Create an invoice draft

```bash
curl -X POST http://localhost:8080/api/invoices \
  -H 'Authorization: Bearer <token>' \
  -H 'Content-Type: application/json' \
  -d '{
    "customerId":1,
    "insurerPct":80.00,
    "lines":[{
      "description":"Consultation",
      "hsnCode":"",
      "quantity":1,
      "unitPrice":1000.00,
      "discountPct":0,
      "taxRatePct":18.00
    }]
  }'
```

### Example: Record a payment

```bash
curl -X POST http://localhost:8080/api/invoices/1/payments \
  -H 'Authorization: Bearer <token>' \
  -H 'Content-Type: application/json' \
  -d '{"payer":"PATIENT","amount":200.00}'
```

`payer` must be `INSURER` or `PATIENT`.

### Example: Create a PDF link

```bash
curl http://localhost:8080/api/invoices/1/pdf-link \
  -H 'Authorization: Bearer <token>'
```

Use the returned `url` to download the PDF before its expiry. Treat the signed URL as a temporary credential and do not share it publicly.

## Project Structure

```text
src/
├── main/
│   ├── java/com/paytrack/
│   │   ├── api/          # REST controllers and API response/error handling
│   │   ├── customer/     # Customer domain and service
│   │   ├── document/     # Invoice PDF and signed links
│   │   ├── invoice/      # Invoice domain and service
│   │   ├── numbering/    # Invoice numbering
│   │   ├── recurring/    # Recurring invoice templates
│   │   ├── security/     # Login, JWT, and authorization
│   │   ├── tax/          # Tax logic
│   │   ├── tenant/       # Tenant domain
│   │   └── user/         # Application users and roles
│   └── resources/
│       ├── db/migration/ # Flyway migrations
│       └── application.properties
└── test/                 # Automated tests
```

## Tests and CI

Run the test suite with `./mvnw clean test` (Windows: `mvnw.cmd clean test`). The repository includes a GitHub Actions workflow that runs tests on pushes and pull requests.

## Current Limitations / Next Steps

- Build and document a frontend/UI for the API.
- Document the process for provisioning the initial tenant and user; no public registration endpoint is currently exposed.
- Add API documentation (for example, OpenAPI) and broader request/response examples.
- Complete production deployment configuration, monitoring, HTTPS, and database backup procedures.

## License

No license has been specified yet.
