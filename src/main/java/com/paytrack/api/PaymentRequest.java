package com.paytrack.api;

import com.paytrack.invoice.Payer;
import java.math.BigDecimal;

public record PaymentRequest(Payer payer, BigDecimal amount) {}
