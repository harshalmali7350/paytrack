CREATE TABLE recurring_template (
                                    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
                                    tenant_id      BIGINT NOT NULL,
                                    customer_id    BIGINT NOT NULL,
                                    name           VARCHAR(200) NOT NULL,
                                    insurer_pct    DECIMAL(5,2) NOT NULL DEFAULT 0,
                                    day_of_month   INT NOT NULL,
                                    next_run_date  DATE NOT NULL,
                                    active         BOOLEAN NOT NULL DEFAULT TRUE,
                                    last_run_at    TIMESTAMP NULL,
                                    created_at     TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                                    KEY ix_rec_due (active, next_run_date),
                                    KEY ix_rec_tenant (tenant_id),
                                    CONSTRAINT fk_rec_tenant   FOREIGN KEY (tenant_id) REFERENCES tenant(id),
                                    CONSTRAINT fk_rec_customer FOREIGN KEY (customer_id) REFERENCES customer(id),
                                    CONSTRAINT ck_rec_day CHECK (day_of_month BETWEEN 1 AND 31),
                                    CONSTRAINT ck_rec_pct CHECK (insurer_pct >= 0 AND insurer_pct <= 100)
) ENGINE=InnoDB;

CREATE TABLE recurring_template_line (
                                         id           BIGINT AUTO_INCREMENT PRIMARY KEY,
                                         tenant_id    BIGINT NOT NULL,
                                         template_id  BIGINT NOT NULL,
                                         line_no      INT NOT NULL,
                                         description  VARCHAR(300) NOT NULL,
                                         hsn_code     VARCHAR(8),
                                         quantity     DECIMAL(12,3) NOT NULL,
                                         unit_price   DECIMAL(14,2) NOT NULL,
                                         discount_pct DECIMAL(5,2) NOT NULL DEFAULT 0,
                                         tax_rate_pct DECIMAL(5,2) NOT NULL,
                                         KEY ix_rec_line_template (template_id),
                                         CONSTRAINT fk_rec_line_template FOREIGN KEY (template_id) REFERENCES recurring_template(id) ON DELETE CASCADE,
                                         CONSTRAINT fk_rec_line_tenant   FOREIGN KEY (tenant_id) REFERENCES tenant(id)
) ENGINE=InnoDB;

CREATE TABLE recurring_run (
                               id          BIGINT AUTO_INCREMENT PRIMARY KEY,
                               tenant_id   BIGINT NOT NULL,
                               template_id BIGINT NOT NULL,
                               period      CHAR(7) NOT NULL,
                               invoice_id  BIGINT NOT NULL,
                               created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                               UNIQUE KEY uq_rec_run (template_id, period),
                               CONSTRAINT fk_run_template FOREIGN KEY (template_id) REFERENCES recurring_template(id),
                               CONSTRAINT fk_run_invoice  FOREIGN KEY (invoice_id) REFERENCES invoice(id),
                               CONSTRAINT fk_run_tenant   FOREIGN KEY (tenant_id) REFERENCES tenant(id)
) ENGINE=InnoDB;
