package com.paytrack.recurring;

import com.paytrack.invoice.LineRequest;
import java.math.BigDecimal;
import java.util.List;

public record RecurringTemplateRequest(
        Long customerId,
        String name,
        BigDecimal insurerPct,
        Integer dayOfMonth,
        List<LineRequest> lines) {}
