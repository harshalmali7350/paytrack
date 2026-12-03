ALTER TABLE invoice
    ADD UNIQUE KEY uq_invoice_original (original_invoice_id);
