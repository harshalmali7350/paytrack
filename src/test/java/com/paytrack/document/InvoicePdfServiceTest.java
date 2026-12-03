package com.paytrack.document;

import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import com.paytrack.customer.Customer;
import com.paytrack.customer.CustomerRepository;
import com.paytrack.invoice.Invoice;
import com.paytrack.invoice.InvoiceDraftRequest;
import com.paytrack.invoice.InvoiceService;
import com.paytrack.invoice.LineRequest;
import com.paytrack.invoice.Payer;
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
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.NoSuchElementException;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class InvoicePdfServiceTest {

    @Autowired InvoiceService service;
    @Autowired InvoicePdfService pdf;
    @Autowired TenantRepository tenants;
    @Autowired CustomerRepository customers;
    @Autowired InvoiceSeriesRepository seriesRepo;

    Long tenantId;
    Long customerId;

    @BeforeEach
    void setUp() {
        Tenant t = new Tenant();
        t.setName("Pdf Tenant " + System.nanoTime());
        t.setStateCode("27");
        tenantId = tenants.save(t).getId();

        Customer c = new Customer();
        c.setTenantId(tenantId);
        c.setName("Customer");
        c.setBillingAddress("Addr");
        c.setShippingAddress("Addr");
        c.setShippingStateCode("27");
        customerId = customers.save(c).getId();

        for (String[] s : new String[][]{{"INV", "MS/"}, {"CN", "CN/"}}) {
            InvoiceSeries series = new InvoiceSeries();
            series.setTenantId(tenantId);
            series.setSeriesCode(s[0]);
            series.setFinancialYear("2026-27");
            series.setPrefix(s[1]);
            seriesRepo.save(series);
        }
    }

    private InvoiceDraftRequest request() {
        // 10 x 100.00, 18% GST, same state, insurer 60%: insurer 708.00, patient 472.00
        return new InvoiceDraftRequest(customerId, new BigDecimal("60"),
                List.of(new LineRequest("Item", "1234", new BigDecimal("10"),
                        new BigDecimal("100.00"), BigDecimal.ZERO, new BigDecimal("18"))));
    }

    private Invoice issued() {
        Invoice draft = service.createDraft(tenantId, request());
        return service.issue(tenantId, draft.getId(), LocalDate.of(2026, 12, 1));
    }

    private String text(byte[] bytes) throws Exception {
        PdfReader reader = new PdfReader(bytes);
        return new PdfTextExtractor(reader).getTextFromPage(1);
    }

    @Test
    void invoicePdfShowsBothPayersSeparately() throws Exception {
        Invoice inv = issued();
        service.recordPayment(tenantId, inv.getId(), Payer.INSURER, new BigDecimal("708.00"));

        byte[] bytes = pdf.render(tenantId, inv.getId());
        assertEquals("%PDF", new String(bytes, 0, 4, StandardCharsets.US_ASCII));

        String text = text(bytes);
        assertTrue(text.contains("TAX INVOICE"), text);
        assertTrue(text.contains("INSURER"), text);
        assertTrue(text.contains("PATIENT"), text);
        assertTrue(text.contains("708.00"), text);
        assertTrue(text.contains("472.00"), text);
    }

    @Test
    void creditNotePdfIsLabelledAndLinked() throws Exception {
        Invoice inv = issued();
        Invoice cn = service.createCreditNote(tenantId, inv.getId(), LocalDate.of(2026, 12, 2));
        String text = text(pdf.render(tenantId, cn.getId()));
        assertTrue(text.contains("CREDIT NOTE"), text);
        assertTrue(text.contains("Against invoice"), text);
    }

    @Test
    void draftHasNoPdf() {
        Invoice draft = service.createDraft(tenantId, request());
        assertThrows(IllegalStateException.class, () -> pdf.render(tenantId, draft.getId()));
    }

    @Test
    void otherTenantCannotRender() {
        Invoice inv = issued();
        assertThrows(NoSuchElementException.class,
                () -> pdf.render(tenantId + 100000, inv.getId()));
    }
}

