package com.paytrack.customer;

import com.paytrack.tenant.Tenant;
import com.paytrack.tenant.TenantRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class CustomerServiceTest {

    @Autowired CustomerService service;
    @Autowired TenantRepository tenants;

    Long tenantId;

    @BeforeEach
    void setUp() {
        Tenant t = new Tenant();
        t.setName("Cust Tenant " + System.nanoTime());
        t.setStateCode("27");
        tenantId = tenants.save(t).getId();
    }

    private CustomerRequest request(String gstin, String stateCode) {
        return new CustomerRequest("Acme Traders", gstin, "12 Main Road", "Plot 5, Industrial Area",
                stateCode, 45, new BigDecimal("50000.00"));
    }

    @Test
    void validCustomerIsSavedForTheTenant() {
        Customer c = service.create(tenantId, request("27aapfu0939f1zv", "27"));
        assertEquals(tenantId, c.getTenantId());
        assertEquals("27AAPFU0939F1ZV", c.getGstin());
        assertEquals(45, c.getPaymentTermsDays());
        assertEquals(1, service.list(tenantId).size());
    }

    @Test
    void customerWithoutGstinIsAllowed() {
        Customer c = service.create(tenantId, request(null, "29"));
        assertNull(c.getGstin());
    }

    @Test
    void badGstinRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> service.create(tenantId, request("27AAPFU0939F1ZW", "27")));
        assertEquals(0, service.list(tenantId).size());
    }

    @Test
    void badStateCodeAndNegativeLimitRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> service.create(tenantId, request(null, "50")));
        CustomerRequest negative = new CustomerRequest("X", null, "A", "B", "27", 30, new BigDecimal("-1"));
        assertThrows(IllegalArgumentException.class, () -> service.create(tenantId, negative));
    }
}
