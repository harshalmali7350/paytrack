package com.paytrack.customer;

import java.math.BigDecimal;

public record CustomerRequest(
        String name,
        String gstin,
        String billingAddress,
        String shippingAddress,
        String shippingStateCode,
        Integer paymentTermsDays,
        BigDecimal creditLimit) {}

