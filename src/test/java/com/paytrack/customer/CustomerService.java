package com.paytrack.customer;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
public class CustomerService {

    private final CustomerRepository customers;

    public CustomerService(CustomerRepository customers) {
        this.customers = customers;
    }

    @Transactional
    public Customer create(Long tenantId, CustomerRequest r) {
        if (isBlank(r.name())) {
            throw new IllegalArgumentException("Customer name is required");
        }
        if (isBlank(r.billingAddress()) || isBlank(r.shippingAddress())) {
            throw new IllegalArgumentException("Billing and shipping address are required");
        }
        if (!GstinValidator.isValidStateCode(r.shippingStateCode())) {
            throw new IllegalArgumentException("Invalid shipping state code");
        }
        String gstin = null;
        if (!isBlank(r.gstin())) {
            gstin = r.gstin().trim().toUpperCase();
            if (!GstinValidator.isValid(gstin)) {
                throw new IllegalArgumentException("Invalid GSTIN");
            }
        }
        int terms = r.paymentTermsDays() == null ? 30 : r.paymentTermsDays();
        if (terms < 0) {
            throw new IllegalArgumentException("Payment terms cannot be negative");
        }
        BigDecimal limit = r.creditLimit() == null ? BigDecimal.ZERO : r.creditLimit();
        if (limit.signum() < 0) {
            throw new IllegalArgumentException("Credit limit cannot be negative");
        }

        Customer c = new Customer();
        c.setTenantId(tenantId);
        c.setName(r.name().trim());
        c.setGstin(gstin);
        c.setBillingAddress(r.billingAddress().trim());
        c.setShippingAddress(r.shippingAddress().trim());
        c.setShippingStateCode(r.shippingStateCode());
        c.setPaymentTermsDays(terms);
        c.setCreditLimit(limit);
        return customers.save(c);
    }

    @Transactional(readOnly = true)
    public List<Customer> list(Long tenantId) {
        return customers.findByTenantId(tenantId);
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}

