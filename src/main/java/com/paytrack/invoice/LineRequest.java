package com.paytrack.invoice;

import java.math.BigDecimal;

public record LineRequest(
        String description,
        String hsnCode,
        BigDecimal quantity,
        BigDecimal unitPrice,
        BigDecimal discountPct,
        BigDecimal taxRatePct) {}

