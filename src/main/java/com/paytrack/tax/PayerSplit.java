package com.paytrack.tax;

import java.math.BigDecimal;

public record PayerSplit(
        BigDecimal insurerTaxable, BigDecimal insurerCgst, BigDecimal insurerSgst,
        BigDecimal insurerIgst, BigDecimal insurerTotal,
        BigDecimal patientTaxable, BigDecimal patientCgst, BigDecimal patientSgst,
        BigDecimal patientIgst, BigDecimal patientTotal) {}
