package com.paytrack.recurring;

import com.paytrack.customer.Customer;
import com.paytrack.customer.CustomerRepository;
import com.paytrack.invoice.Invoice;
import com.paytrack.invoice.InvoiceRepository;
import com.paytrack.invoice.InvoiceStatus;
import com.paytrack.invoice.LineRequest;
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
import java.time.YearMonth;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class RecurringServiceTest {

    @Autowired RecurringService service;
    @Autowired RecurringTemplateRepository templates;
    @Autowired RecurringRunRepository runs;
    @Autowired InvoiceRepository invoices;
    @Autowired TenantRepository tenantRepo;
    @Autowired CustomerRepository customerRepo;
    @Autowired InvoiceSeriesRepository seriesRepo;

    Long tenantId;
    Long customerId;

    @BeforeEach
    void setUp() {
        runs.deleteAll();
        templates.deleteAll();

        Tenant t = new Tenant();
        t.setName("Rec Tenant " + System.nanoTime());
        t.setStateCode("27");
        tenantId = tenantRepo.save(t).getId();

        Customer c = new Customer();
        c.setTenantId(tenantId);
        c.setName("Customer");
        c.setBillingAddress("Addr");
        c.setShippingAddress("Addr");
        c.setShippingStateCode("27");
        customerId = customerRepo.save(c).getId();

        InvoiceSeries s = new InvoiceSeries();
        s.setTenantId(tenantId);
        s.setSeriesCode("INV");
        s.setFinancialYear("2026-27");
        s.setPrefix("MS/");
        seriesRepo.save(s);
    }

    private RecurringTemplateRequest request(int day) {
        // 10 x 100.00, 18% GST, same state, insurer 60%
        return new RecurringTemplateRequest(customerId, "Monthly supply", new BigDecimal("60"), day,
                List.of(new LineRequest("Item", "1234", new BigDecimal("10"),
                        new BigDecimal("100.00"), BigDecimal.ZERO, new BigDecimal("18"))));
    }

    private List<Invoice> invoicesSorted() {
        return invoices.findByTenantId(tenantId).stream()
                .sorted(Comparator.comparing(Invoice::getNumber)).toList();
    }

    private static void money(String expected, BigDecimal actual) {
        assertEquals(0, new BigDecimal(expected).compareTo(actual),
                "expected " + expected + " but was " + actual);
    }

    @Test
    void shortMonthsClampToLastDay() {
        assertEquals(LocalDate.of(2027, 2, 28), RecurringService.runDateFor(YearMonth.of(2027, 2), 31));
        assertEquals(LocalDate.of(2028, 2, 29), RecurringService.runDateFor(YearMonth.of(2028, 2), 31));
        assertEquals(LocalDate.of(2026, 4, 30), RecurringService.runDateFor(YearMonth.of(2026, 4), 31));
        assertEquals(LocalDate.of(2026, 12, 31), RecurringService.runDateFor(YearMonth.of(2026, 12), 31));
    }

    @Test
    void firstRunDateIsThisMonthOrNext() {
        LocalDate today = LocalDate.of(2026, 12, 2);
        assertEquals(LocalDate.of(2026, 12, 5), service.create(tenantId, request(5), today).getNextRunDate());
        assertEquals(LocalDate.of(2027, 1, 1), service.create(tenantId, request(1), today).getNextRunDate());
    }

    @Test
    void invalidDayRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> service.create(tenantId, request(32), LocalDate.of(2026, 12, 2)));
        assertThrows(IllegalArgumentException.class,
                () -> service.create(tenantId, request(0), LocalDate.of(2026, 12, 2)));
    }

    @Test
    void issuesOnChosenDayOnceAndMovesToNextMonth() {
        RecurringTemplate t = service.create(tenantId, request(31), LocalDate.of(2026, 12, 2));
        assertEquals(LocalDate.of(2026, 12, 31), t.getNextRunDate());

        // not due yet
        assertEquals(0, service.runDue(LocalDate.of(2026, 12, 30)));
        assertEquals(0, invoicesSorted().size());

        // due on the 31st: one issued invoice, with the insurer/patient split
        assertEquals(1, service.runDue(LocalDate.of(2026, 12, 31)));
        List<Invoice> list = invoicesSorted();
        assertEquals(1, list.size());
        Invoice first = list.get(0);
        assertEquals(InvoiceStatus.ISSUED, first.getStatus());
        assertEquals(1L, first.getNumber());
        assertEquals("MS/2026-27/00001", first.getInvoiceNo());
        assertEquals(LocalDate.of(2026, 12, 31), first.getIssueDate());
        money("1180.00", first.getGrandTotal());
        money("708.00", first.getInsurerTotal());
        money("472.00", first.getPatientTotal());

        // running again the same day must not create a duplicate
        assertEquals(0, service.runDue(LocalDate.of(2026, 12, 31)));
        assertEquals(1, invoicesSorted().size());

        // next month: 31 Jan, then February clamps to 28
        assertEquals(1, service.runDue(LocalDate.of(2027, 1, 31)));
        RecurringTemplate after = templates.findById(t.getId()).orElseThrow();
        assertEquals(LocalDate.of(2027, 2, 28), after.getNextRunDate());
        assertEquals(2, invoicesSorted().size());
        assertEquals(2L, invoicesSorted().get(1).getNumber());
    }

    @Test
    void inactiveTemplateIsSkipped() {
        RecurringTemplate t = service.create(tenantId, request(5), LocalDate.of(2026, 12, 2));
        t.setActive(false);
        templates.save(t);
        assertEquals(0, service.runDue(LocalDate.of(2026, 12, 5)));
        assertEquals(0, invoicesSorted().size());
    }

    @Test
    void twoInstancesRunningTogetherIssueOnlyOnce() throws Exception {
        service.create(tenantId, request(5), LocalDate.of(2026, 12, 2));
        LocalDate runDay = LocalDate.of(2026, 12, 5);

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> futures = List.of(
                pool.submit(() -> { start.await(); return service.runDue(runDay); }),
                pool.submit(() -> { start.await(); return service.runDue(runDay); }));
        start.countDown();
        int total = 0;
        for (Future<Integer> f : futures) total += f.get(60, TimeUnit.SECONDS);
        pool.shutdown();

        assertEquals(1, total, "only one of the two runs may issue the invoice");
        assertEquals(1, invoicesSorted().size());
    }
}
