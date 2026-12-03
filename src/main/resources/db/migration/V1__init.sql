CREATE TABLE tenant (
                        id            BIGINT AUTO_INCREMENT PRIMARY KEY,
                        name          VARCHAR(200) NOT NULL,
                        gstin         VARCHAR(15),
                        state_code    CHAR(2) NOT NULL,
                        created_at    TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB;

CREATE TABLE app_user (
                          id            BIGINT AUTO_INCREMENT PRIMARY KEY,
                          tenant_id     BIGINT NOT NULL,
                          email         VARCHAR(200) NOT NULL,
                          password_hash VARCHAR(100) NOT NULL,
                          role          VARCHAR(20) NOT NULL,
                          active        BOOLEAN NOT NULL DEFAULT TRUE,
                          created_at    TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                          UNIQUE KEY uq_user_email (tenant_id, email),
                          CONSTRAINT fk_user_tenant FOREIGN KEY (tenant_id) REFERENCES tenant(id),
                          CONSTRAINT ck_user_role CHECK (role IN ('OWNER','FINANCE_MANAGER','ACCOUNTANT','COLLECTOR','READ_ONLY'))
) ENGINE=InnoDB;

CREATE TABLE customer (
                          id               BIGINT AUTO_INCREMENT PRIMARY KEY,
                          tenant_id        BIGINT NOT NULL,
                          name             VARCHAR(200) NOT NULL,
                          gstin            VARCHAR(15),
                          billing_address  VARCHAR(500) NOT NULL,
                          shipping_address VARCHAR(500) NOT NULL,
                          shipping_state_code CHAR(2) NOT NULL,
                          payment_terms_days INT NOT NULL DEFAULT 30,
                          credit_limit     DECIMAL(14,2) NOT NULL DEFAULT 0,
                          created_at       TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                          KEY ix_customer_tenant (tenant_id),
                          CONSTRAINT fk_customer_tenant FOREIGN KEY (tenant_id) REFERENCES tenant(id)
) ENGINE=InnoDB;

CREATE TABLE invoice_series (
                                id             BIGINT AUTO_INCREMENT PRIMARY KEY,
                                tenant_id      BIGINT NOT NULL,
                                series_code    VARCHAR(10) NOT NULL,
                                financial_year VARCHAR(9) NOT NULL,
                                prefix         VARCHAR(20) NOT NULL,
                                next_number    BIGINT NOT NULL DEFAULT 1,
                                UNIQUE KEY uq_series (tenant_id, series_code, financial_year),
                                CONSTRAINT fk_series_tenant FOREIGN KEY (tenant_id) REFERENCES tenant(id)
) ENGINE=InnoDB;

CREATE TABLE invoice (
                         id                   BIGINT AUTO_INCREMENT PRIMARY KEY,
                         tenant_id            BIGINT NOT NULL,
                         customer_id          BIGINT NOT NULL,
                         series_code          VARCHAR(10),
                         financial_year       VARCHAR(9),
                         number               BIGINT,
                         invoice_no           VARCHAR(40),
                         status               VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
                         invoice_type         VARCHAR(10) NOT NULL DEFAULT 'INVOICE',
                         original_invoice_id  BIGINT,
                         issue_date           DATE,
                         due_date             DATE,
                         supply_type          VARCHAR(10),
                         subtotal             DECIMAL(14,2) NOT NULL DEFAULT 0,
                         discount_total       DECIMAL(14,2) NOT NULL DEFAULT 0,
                         cgst_total           DECIMAL(14,2) NOT NULL DEFAULT 0,
                         sgst_total           DECIMAL(14,2) NOT NULL DEFAULT 0,
                         igst_total           DECIMAL(14,2) NOT NULL DEFAULT 0,
                         grand_total          DECIMAL(14,2) NOT NULL DEFAULT 0,
                         amount_paid          DECIMAL(14,2) NOT NULL DEFAULT 0,
                         created_at           TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                         UNIQUE KEY uq_invoice_number (tenant_id, series_code, financial_year, number),
                         KEY ix_invoice_tenant (tenant_id, status),
                         CONSTRAINT fk_inv_tenant   FOREIGN KEY (tenant_id) REFERENCES tenant(id),
                         CONSTRAINT fk_inv_customer FOREIGN KEY (customer_id) REFERENCES customer(id),
                         CONSTRAINT fk_inv_original FOREIGN KEY (original_invoice_id) REFERENCES invoice(id),
                         CONSTRAINT ck_inv_status CHECK (status IN ('DRAFT','ISSUED','PARTIALLY_PAID','PAID','VOID')),
                         CONSTRAINT ck_inv_type CHECK (invoice_type IN ('INVOICE','CREDIT_NOTE'))
) ENGINE=InnoDB;

CREATE TABLE invoice_line (
                              id              BIGINT AUTO_INCREMENT PRIMARY KEY,
                              tenant_id       BIGINT NOT NULL,
                              invoice_id      BIGINT NOT NULL,
                              line_no         INT NOT NULL,
                              description     VARCHAR(300) NOT NULL,
                              hsn_code        VARCHAR(8),
                              quantity        DECIMAL(12,3) NOT NULL,
                              unit_price      DECIMAL(14,2) NOT NULL,
                              discount_pct    DECIMAL(5,2) NOT NULL DEFAULT 0,
                              tax_rate_pct    DECIMAL(5,2) NOT NULL,
                              taxable_amount  DECIMAL(14,2) NOT NULL DEFAULT 0,
                              cgst_amount     DECIMAL(14,2) NOT NULL DEFAULT 0,
                              sgst_amount     DECIMAL(14,2) NOT NULL DEFAULT 0,
                              igst_amount     DECIMAL(14,2) NOT NULL DEFAULT 0,
                              line_total      DECIMAL(14,2) NOT NULL DEFAULT 0,
                              KEY ix_line_invoice (invoice_id),
                              CONSTRAINT fk_line_invoice FOREIGN KEY (invoice_id) REFERENCES invoice(id) ON DELETE CASCADE,
                              CONSTRAINT fk_line_tenant  FOREIGN KEY (tenant_id) REFERENCES tenant(id)
) ENGINE=InnoDB;