# PayTrack — Project Documentation

> **Project title:** PayTrack v1.0.0  
> **Prepared by:** Harshal Mali (`@harshalmali7350`)  
> **Team:** Individual project (update this if you worked with a team)  
> **Source code:** [github.com/harshalmali7350/paytrack](https://github.com/harshalmali7350/paytrack)  
> **Project/deployment URL:** [https://paytrack-eight-zeta.vercel.app](https://paytrack-eight-zeta.vercel.app)  
> **Release/submission date:** 7 December 2026

---

## 1. Project Overview

PayTrack is a multi-tenant invoicing and collections platform for distributors. It helps organizations manage customers, create and issue GST-compliant invoices, record payments, create credit notes, and generate downloadable PDF documents. Each organization (tenant) has its own users and business records, separated from those of other tenants.

The platform supports an invoice lifecycle from draft to issued, partially paid, and paid. Once an invoice has been issued, its amounts and lines are not edited; corrections are represented by a linked credit note. Each invoice also supports a split between an insurer and a patient, with separate totals, payments, and balances.

**Project scope note:** The repository describes a backend/API application. A React or other frontend is not included in this release.

## 2. Objectives

- Manage tenant-specific users and customer records.
- Validate customer GSTIN details and store billing, address, payment-term, and credit-limit information.
- Create GST invoices with server-calculated CGST, SGST, or IGST.
- Assign sequential invoice numbers safely, including when invoices are issued concurrently.
- Record payments and track invoice balances, including insurer and patient payer balances.
- Create credit notes for corrections to issued invoices.
- Generate invoice and credit-note PDFs and provide secure, time-limited download links.
- Support recurring invoice templates and protect tenant data with authentication and authorization.

## 3. Technology Stack

| Area | Technology |
|---|---|
| Programming language | Java 21 (the design document notes local development with JDK 24) |
| Application framework | Spring Boot 4.2 |
| Web/API | Spring Boot Web MVC |
| Authentication and authorization | Spring Security, JWT bearer tokens, role-based access |
| Persistence | Spring Data JPA / Hibernate |
| Database | MySQL 8 with InnoDB |
| Database migrations | Flyway |
| Input validation | Spring Boot Validation |
| PDF generation | OpenPDF |
| Testing | JUnit 5 and Spring Boot test support |
| Build tool | Maven (Maven Wrapper is included) |
| CI | GitHub Actions |
| Containerization | Docker |
| Source control | Git and GitHub |

**Database decision:** The design uses MySQL 8 rather than PostgreSQL. Tenant isolation is enforced in application queries and authorization logic.

## 4. System Architecture

PayTrack follows a backend REST API architecture. A client sends HTTP requests to the Spring Boot application. The application authenticates the request, checks the user's role and tenant, validates input, applies business rules, and uses Spring Data JPA to read or write data in MySQL. Flyway manages database schema changes. The application can be packaged and run in Docker.

```text
API client
   │ HTTP request (JWT bearer token for protected endpoints)
   ▼
Spring Boot REST API
   ├── Authentication and role authorization (Spring Security / JWT)
   ├── Request validation and business rules
   ├── Tenant-scoped application services
   ├── Invoice, GST, payment, credit-note and recurring-invoice logic
   ├── PDF generation and signed download links
   ▼
Spring Data JPA
   ▼
MySQL 8 (schema managed by Flyway)
```

### Tenant isolation and security

- Every business record is associated with a tenant.
- The authenticated JWT supplies the tenant identity; clients cannot choose another tenant by changing a request body or URL.
- Repository reads are scoped to the current tenant. A record belonging to another tenant is returned as not found.
- Requests without a valid token are unauthorized; authenticated users without the required role are forbidden.
- Passwords are stored using BCrypt. JWTs have an eight-hour validity period according to the design document.
- PDF download links are signed and expire after 15 minutes.

## 5. Main Features

- Multiple tenants and five roles: owner, finance manager, accountant, collector, and read-only.
- Customer management with GSTIN validation, addresses, payment terms, and credit limits.
- GST invoice creation and server-side tax calculations: CGST/SGST for intra-state supplies and IGST for inter-state supplies.
- Gapless invoice numbering per financial year, protected against concurrent issuance.
- Invoice lifecycle: draft, issued, partially paid, and paid.
- Invoice payments split between insurer and patient.
- Credit notes linked to the original invoice.
- Invoice and credit-note PDF generation with signed, expiring download links.
- Monthly recurring invoice templates, processed by a scheduled job.
- Tenant isolation and role-based access control.

## 6. How the Project Works

1. An administrator configures the MySQL database and supplies the required environment variables; secrets are kept outside the repository.
2. The application starts with `mvn spring-boot:run` or as a Docker container. Flyway creates and updates the database schema.
3. A user signs in through `POST /api/auth/login` with a tenant ID, email, and password and receives a JWT.
4. The client sends the JWT as `Authorization: Bearer <token>` when calling protected API endpoints.
5. Authorized users create customers and draft invoices. The server validates input and calculates tax and totals.
6. When an invoice is issued, the server assigns its financial-year number inside a transaction, preventing duplicates or gaps during concurrent requests.
7. Users can record payments, view balances, create a credit note where needed, and request a signed PDF download link.
8. Recurring invoice templates are processed by a daily scheduled task.

### Run locally

Prerequisites: Java 21 or compatible JDK, Maven (or the included Maven Wrapper), and MySQL 8.

1. Create a MySQL database named `paytrack` and a database user with access to it.
2. Set `DB_PASSWORD` and `PAYTRACK_JWT_SECRET` in the environment. `DB_URL` and `DB_USERNAME` can also be set if the defaults do not match your local setup. Do not commit credentials or secrets.
3. From the repository root, run:

```bash
./mvnw spring-boot:run
```

On Windows, run `mvnw.cmd spring-boot:run`. See the repository README for optional demo seed settings and API examples. To run tests, configure the separate `paytrack_test` database as described in the README and run `./mvnw test`.

## 7. Screenshots and Visual Evidence

This release is a backend/API project, so it does not include login, dashboard, or transaction-history UI screens. Use screenshots of the running service/API tests (for example, successful login, customer/invoice requests, and generated PDF output) in this section if required by the submission.

The repository includes an image file that may be used as project evidence:

![PayTrack repository image](img.png)

**Additional screenshot slots (replace these notes with your own screenshots):**

- API login response with the token hidden/redacted.
- Customer or invoice API request and response.
- Invoice PDF or credit-note PDF generated by the application.
- Successful test run or deployed service, if available.

Do not include real passwords, JWTs, secret keys, or personal/customer data in screenshots.

## 8. My Contribution

As the repository owner and individual contributor, I worked on the PayTrack project deliverables represented in this repository, including:

- Building the Java/Spring Boot backend and REST API structure.
- Implementing tenant-aware customer, invoice, payment, and credit-note functionality.
- Adding authentication, role-based authorization, and tenant data protection.
- Implementing GST calculations, invoice numbering, PDF generation, and recurring invoice support.
- Configuring database persistence and migrations, tests, and Docker/CI support.
- Preparing the README, design notes, and project documentation.

Edit this section if some items were completed by teammates or are not part of your own contribution.

## 9. Testing and Limitations

The README documents a test suite covering invoice numbering under concurrency, GST calculations, tenant isolation, roles, recurring invoices, GSTIN validation, PDF generation, signed links, and credit notes. GitHub Actions runs tests on pushes using a MySQL service container.

Known limitations documented for v1.0.0 include full-invoice rather than partial credit notes, no VOID endpoint, percentage-based payer splits, and a recurring scheduler that depends on the service being awake (missed runs are caught up at the next execution).

## 10. Conclusion

PayTrack provides a backend foundation for managing customer invoicing and collections with GST calculations, tenant separation, role-based access, payment tracking, credit notes, recurring invoices, and PDF documents. The project demonstrates practical use of Java and Spring Boot, relational database design, transactional processing, API security, automated testing, and containerized deployment. Future improvements could include a dedicated web interface, partial credit notes, an invoice void workflow, and richer reporting and analytics.

## References

- Source repository: [https://github.com/harshalmali7350/paytrack](https://github.com/harshalmali7350/paytrack)
- Project README: [README.md](README.md)
- Design document: [Design.md](Design.md)
- Project/deployment URL listed in repository metadata: [https://paytrack-eight-zeta.vercel.app](https://paytrack-eight-zeta.vercel.app)
