package com.paytrack.numbering;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NumberingService {

    public record IssuedNumber(String seriesCode, String financialYear, long number, String formatted) {}

    private final InvoiceSeriesRepository repo;

    public NumberingService(InvoiceSeriesRepository repo) {
        this.repo = repo;
    }

    /** Runs inside the SAME transaction that saves the invoice, so a rollback also rolls back the counter (no gaps). */
    @Transactional(propagation = Propagation.MANDATORY)
    public IssuedNumber next(Long tenantId, String seriesCode, String financialYear) {
        InvoiceSeries s = repo.findForUpdate(tenantId, seriesCode, financialYear)
                .orElseThrow(() -> new IllegalStateException(
                        "No invoice series " + seriesCode + " for FY " + financialYear));
        long n = s.getNextNumber();
        s.setNextNumber(n + 1);
        String formatted = s.getPrefix() + financialYear + "/" + String.format("%05d", n);
        return new IssuedNumber(seriesCode, financialYear, n, formatted);
    }
}