package com.paytrack.invoice;

import java.math.BigDecimal;
import java.util.List;

public record InvoiceDraftRequest(
        Long customerId,
        BigDecimal insurerPct,
        List<LineRequest> lines) {}