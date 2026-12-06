# PayTrack v1.0.0: Design Document

Multi-tenant invoicing and collections platform for Meridian Supplies. Phase 1, release v1.0.0, submission 7 Dec 2026.

## 1. Scope

PayTrack lets a distributor (a tenant) manage customers, issue GST invoices and credit notes, record payments, and generate PDFs. Phase 1 delivers the tenant model, customers with GSTIN validation, invoices with a server-side tax engine, gapless numbering, the invoice lifecycle, PDF documents with signed links, recurring invoices (change request of 22 Nov), and the client-specific rule (separate insurer and patient billing).

Phase 1 acceptance does not include Redis, RabbitMQ, or a React front end.

## 2. Technology and deviation from the brief

- Java 21, built and run locally on JDK 24
- Spring Boot 4.2
- Spring Security with JWT
- Spring Data JPA
- Flyway
- MySQL 8
- JUnit 5
- GitHub Actions
- Docker
- OpenPDF

**Deviation:** MySQL is used instead of PostgreSQL. MySQL 8 InnoDB supports the required transactional features, including row locks with `SELECT ... FOR UPDATE`, `SKIP LOCKED`, and DDL-free migrations through Flyway.

The cost is that MySQL has no row-level security, so tenant isolation is enforced entirely in the application layer.

Redis, RabbitMQ, and the React front end are not part of Phase 1 acceptance and are not built in v1.0.0.

## 3. Tenant isolation

- Every business table carries a `tenant_id` column.
- The tenant ID comes only from the signed JWT `tenantId` claim, never from a request body or URL.
- Every repository read uses `findByIdAndTenantId` or `findByTenantId`.
- Another tenant's record is reported as 404 rather than 403, preventing it from being revealed.
- Isolation is tested at repository, service, and HTTP levels.

The HTTP test logs in as users from two real tenants. It creates and issues an invoice as tenant A, then verifies that tenant B receives 404 when reading, paying, or generating a PDF link for it and receives an empty invoice list.

## 4. Authentication and roles

Login accepts `tenantId`, `email`, and `password`. Passwords are stored using BCrypt. A successful login returns an HS256 JWT valid for 8 hours and containing `tenantId` and `role` claims.

Roles:

- Owner
- Finance manager
- Accountant
- Collector
- Read-only

| Action | Roles allowed |
|---|---|
| Read and download PDF | All roles |
| Record payment | Owner, finance manager, accountant, collector |
| Create customer | Owner, finance manager, accountant |
| Create draft | Owner, finance manager, accountant |
| Issue invoice | Owner, finance manager, accountant |
| Create credit note | Owner, finance manager |
| Create recurring template | Owner, finance manager |

Anything not listed is denied by default with HTTP 403.

- Request without a token: HTTP 401
- Request not allowed for the caller's role: HTTP 403
- Record belonging to another tenant: HTTP 404

## 5. Data model

Flyway migrations V1 through V5 create:

- `tenant`
- `app_user`
- `customer`
- `invoice_series`
- `invoice`
- `invoice_line`
- `recurring_template`
- `recurring_template_line`
- `recurring_run`

Money uses `DECIMAL(14,2)`. Quantities use `DECIMAL(12,3)`.

Released migrations are never edited. Changes must be introduced in a new migration version.

## 6. Invoice numbering

There is one `invoice_series` row per tenant for each series code and financial year.

Issuing an invoice runs in one transaction:

1. Lock the series row with `SELECT ... FOR UPDATE`.
2. Read `next_number`.
3. Increment the counter.
4. Save the invoice.

The numbering service requires an existing transaction using `Propagation.MANDATORY`. If saving the invoice fails, the transaction rolls back and the invoice number is not lost.

Numbers are assigned only when an invoice is issued, never when a draft is created.

A database unique key on `(tenant, series, financial year, number)` provides additional protection.

The financial year runs from 1 April to 31 March. For example:

- 2026-27
- Invoice: `MS/2026-27/00001`
- Credit note: `CN/2026-27/00001`

An automated test starts 20 threads simultaneously and verifies that all numbers are unique and exactly cover the range 1 to 20 without gaps.

## 7. Tax engine and rounding rule

All calculations use `BigDecimal`.

For each line:

1. `gross = quantity × unit price`, rounded to 2 decimals using `HALF_UP`
2. `discount = gross × discountPercent / 100`, rounded to 2 decimals using `HALF_UP`
3. `taxable = gross - discount`
4. `tax = taxable × taxRate / 100`, rounded to 2 decimals using `HALF_UP`

### Place of supply

If the tenant state equals the customer's shipping state:

- `CGST = tax / 2`, rounded using `HALF_UP`
- `SGST = tax - CGST`

This guarantees that the CGST and SGST components add up exactly to the tax.

If the states differ:

- `IGST = tax`
- CGST and SGST are zero

Invoice totals are calculated by summing the resulting line values.

### Hand-calculated test fixtures

1. Intra-state: `1180.00`  
   10 × ₹100.00 at 18% GST

2. Inter-state: `1400.00`  
   5 × ₹250.00 at 12% GST

3. Discounted line with odd-paisa split:
   - Quantity: 3
   - Unit price: ₹33.33
   - Gross: ₹99.99
   - Discount: 10%
   - Taxable: ₹89.99
   - Tax: 5%
   - Tax: ₹4.50
   - Total: ₹94.49

## 8. Lifecycle and credit notes

Invoice states:

- `DRAFT`
- `ISSUED`
- `PARTIALLY_PAID`
- `PAID`
- `VOID`

Rules:

- Only a draft can be issued.
- After issue, invoice amounts, lines, and number are never edited.
- Corrections are represented as credit notes.
- A credit note is a separate document of type `CREDIT_NOTE`.
- It is linked using `original_invoice_id`.
- It copies the original invoice lines and payer split.
- It uses the CN invoice series.
- A database unique key permits only one credit note per invoice.
- A credit note always reverses the full invoice.
- Partial credit notes are not supported.
- The `VOID` state exists in the model but has no endpoint.

## 9. Documents

Invoice and credit-note PDFs are generated server-side using OpenPDF.

A PDF displays:

- Invoice or credit-note details
- Invoice lines
- Tax components
- Insurer and patient blocks
- Totals and balances

### Signed download links

A signed download link token contains:

- Invoice ID
- Tenant ID
- Expiry timestamp

The token:

- Uses HMAC-SHA256
- Expires after 15 minutes
- Can only be created after login
- Requires access to the invoice
- Returns 404 for a record belonging to another tenant
- Uses constant-time signature comparison

Opening a signed link does not require login.

- Invalid signature: HTTP 403
- Expired link: HTTP 403

## 10. Recurring invoices

A recurring template stores:

- Customer
- Payer split
- Invoice lines
- Day of month from 1 to 31

A daily scheduler runs at 02:30 IST.

For each due template:

1. The template is found.
2. A draft is created using the same path as a manual invoice.
3. The draft is issued using the normal issue path.
4. Numbering, tax calculations, and payer split are applied exactly as they are for manual invoices.

Rules:

- Day 29 through 31 runs on the month's last day if the month is shorter.
- Each template is processed in its own transaction.
- The template row is locked using `FOR UPDATE SKIP LOCKED`.
- Two application instances cannot process the same template simultaneously.
- A unique key on `(template, period)` prevents duplicate invoices for the same month.
- If a run fails, the invoice number and run are rolled back.
- The run is retried on the next scheduled execution.
- The clock is injected so tests can simulate months passing.

An automated test starts two application instances in parallel and verifies that exactly one invoice is created.

## 11. Client-specific rule: insurer and patient split

Every invoice is split between an insurer and a patient.

Each invoice carries `insurer_pct`, with a value from 0 to 100.

The patient percentage is:

```text
patient_pct = 100 - insurer_pct

