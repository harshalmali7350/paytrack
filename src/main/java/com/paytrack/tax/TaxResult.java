package com.paytrack.tax;

import java.math.BigDecimal;

public record TaxResult(
        BigDecimal taxable,
        BigDecimal cgst,
        BigDecimal sgst,
        BigDecimal igst,
        BigDecimal lineTotal) {}
