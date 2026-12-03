package com.paytrack.invoice;

import com.paytrack.customer.Customer;
import com.paytrack.customer.CustomerRepository;
import com.paytrack.numbering.InvoiceSeries;
import com.paytrack.numbering.InvoiceSeriesRepository;
import com.paytrack.tenant.Tenant;
import com.paytrack.tenant.TenantRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.NoSuchElementException;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class InvoiceServiceTest {

    @Autowired InvoiceService service;
    @Autowired TenantRepository tenants;
    @Autowired CustomerRepository customers;
    @Autowired InvoiceSeriesRepository seriesRepo;

    Long tenantId;
    Long customerId;

    @BeforeEach
    void setUp() {
        Tenant t = new Tenant();
        t.setName("Svc Tenant " + System.nanoTime());
        t.setStateCode("27");
        tenantId = tenants.save(t).getId();

        Customer c = new Customer();
        c.setTenantId(tenantId);
        c.setName("Customer");
        c.setBillingAddress("Addr");
        c.setShippingAddress("Addr");
        c.setShippingStateCode("27");
        customerId = customers.save(c).getId();

        InvoiceSeries s = new InvoiceSeries();
        s.setTenantId(tenantId);
        s.setSeriesCode("INV");
        s.setFinancialYear("2026-27");
        s.setPrefix("MS/");
        seriesRepo.save(s);
    }

    private static void money(String expected, BigDecimal actual) {
        assertEquals(0, new BigDecimal(expected).compareTo(actual),
                "expected " + expected + " but was " + actual);
    }

    private Invoice issuedInvoice() {
        // 10 x 100.00, 18% GST, same state, insurer 60%
        InvoiceDraftRequest req = new InvoiceDraftRequest(customerId, new BigDecimal("60"),
                List.of(new LineRequest("Item", "1234", new BigDecimal("10"),
                        new BigDecimal("100.00"), BigDecimal.ZERO, new BigDecimal("18"))));
        Invoice draft = service.createDraft(tenantId, req);
        return service.issue(tenantId, draft.getId(), LocalDate.of(2026, 12, 1));
    }

    @Test
    void issueSetsNumberTotalsAndSplit() {
        Invoice inv = issuedInvoice();
        assertEquals(InvoiceStatus.ISSUED, inv.getStatus());
        assertEquals(1L, inv.getNumber());
        assertEquals("MS/2026-27/00001", inv.getInvoiceNo());
        money("1180.00", inv.getGrandTotal());
        money("90.00", inv.getCgstTotal());
        money("708.00", inv.getInsurerTotal());
        money("472.00", inv.getPatientTotal());
        money("1180.00", inv.getInsurerTotal().add(inv.getPatientTotal()));
    }

    @Test
    void issuingTwiceFails() {
        Invoice inv = issuedInvoice();
        assertThrows(IllegalStateException.class,
                () -> service.issue(tenantId, inv.getId(), LocalDate.of(2026, 12, 1)));
    }

    @Test
    void payersArePaidSeparately() {
        Invoice inv = issuedInvoice();

        Invoice afterInsurer = service.recordPayment(tenantId, inv.getId(), Payer.INSURER, new BigDecimal("708.00"));
        assertEquals(InvoiceStatus.PARTIALLY_PAID, afterInsurer.getStatus());
        money("0.00", afterInsurer.getInsurerBalance());
        money("472.00", afterInsurer.getPatientBalance());

        assertThrows(IllegalArgumentException.class,
                () -> service.recordPayment(tenantId, inv.getId(), Payer.PATIENT, new BigDecimal("500.00")));

        Invoice done = service.recordPayment(tenantId, inv.getId(), Payer.PATIENT, new BigDecimal("472.00"));
        assertEquals(InvoiceStatus.PAID, done.getStatus());
    }

    @Test
    void otherTenantCannotIssueOrPay() {
        Invoice inv = issuedInvoice();
        Long otherTenant = tenantId + 100000;
        assertThrows(NoSuchElementException.class,
                () -> service.recordPayment(otherTenant, inv.getId(), Payer.INSURER, new BigDecimal("1.00")));
    }
}
