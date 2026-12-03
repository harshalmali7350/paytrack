package com.paytrack.invoice;

import com.paytrack.customer.Customer;
import com.paytrack.customer.CustomerRepository;
import com.paytrack.tenant.Tenant;
import com.paytrack.tenant.TenantRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
class TenantIsolationTest {

    @Autowired TenantRepository tenants;
    @Autowired CustomerRepository customers;
    @Autowired InvoiceRepository invoices;

    private Tenant newTenant(String name) {
        Tenant t = new Tenant();
        t.setName(name + " " + System.nanoTime());
        t.setStateCode("27");
        return tenants.save(t);
    }

    private Customer newCustomer(Long tenantId) {
        Customer c = new Customer();
        c.setTenantId(tenantId);
        c.setName("Customer of " + tenantId);
        c.setBillingAddress("Addr");
        c.setShippingAddress("Addr");
        c.setShippingStateCode("27");
        return customers.save(c);
    }

    private Invoice newInvoice(Long tenantId, Long customerId) {
        Invoice i = new Invoice();
        i.setTenantId(tenantId);
        i.setCustomerId(customerId);
        return invoices.save(i);
    }

    @Test
    void tenantBCannotReadTenantAInvoice() {
        Tenant a = newTenant("Tenant A");
        Tenant b = newTenant("Tenant B");
        Invoice invA = newInvoice(a.getId(), newCustomer(a.getId()).getId());

        // owner can read it
        assertTrue(invoices.findByIdAndTenantId(invA.getId(), a.getId()).isPresent());

        // other tenant cannot: same id, different tenant -> empty (becomes 404 in the controller)
        assertTrue(invoices.findByIdAndTenantId(invA.getId(), b.getId()).isEmpty());

        // list for B must not contain A's invoice
        assertEquals(0, invoices.findByTenantId(b.getId()).size());
        assertEquals(1, invoices.findByTenantId(a.getId()).size());
    }
}
