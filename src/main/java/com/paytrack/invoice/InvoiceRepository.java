package com.paytrack.invoice;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface InvoiceRepository extends JpaRepository<Invoice, Long> {

    Optional<Invoice> findByIdAndTenantId(Long id, Long tenantId);

    List<Invoice> findByTenantId(Long tenantId);
    boolean existsByOriginalInvoiceId(Long originalInvoiceId);

}