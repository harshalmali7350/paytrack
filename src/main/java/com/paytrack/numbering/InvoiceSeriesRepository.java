package com.paytrack.numbering;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Optional;

public interface InvoiceSeriesRepository extends JpaRepository<InvoiceSeries, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from InvoiceSeries s where s.tenantId = :tenantId "
            + "and s.seriesCode = :seriesCode and s.financialYear = :fy")
    Optional<InvoiceSeries> findForUpdate(@Param("tenantId") Long tenantId,
                                          @Param("seriesCode") String seriesCode,
                                          @Param("fy") String fy);

    boolean existsByTenantIdAndSeriesCodeAndFinancialYear(Long tenantId, String seriesCode, String financialYear);
}
