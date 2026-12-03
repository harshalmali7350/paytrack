package com.paytrack.recurring;

import com.paytrack.customer.CustomerRepository;
import com.paytrack.invoice.Invoice;
import com.paytrack.invoice.InvoiceDraftRequest;
import com.paytrack.invoice.InvoiceService;
import com.paytrack.invoice.LineRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.NoSuchElementException;
import java.util.stream.Collectors;

@Service
public class RecurringService {

    private static final Logger log = LoggerFactory.getLogger(RecurringService.class);
    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private final RecurringTemplateRepository templates;
    private final RecurringRunRepository runs;
    private final CustomerRepository customers;
    private final InvoiceService invoiceService;
    private final TransactionTemplate tx;

    public RecurringService(RecurringTemplateRepository templates, RecurringRunRepository runs,
                            CustomerRepository customers, InvoiceService invoiceService,
                            PlatformTransactionManager txManager) {
        this.templates = templates;
        this.runs = runs;
        this.customers = customers;
        this.invoiceService = invoiceService;
        this.tx = new TransactionTemplate(txManager);
    }

    /** Day 29-31 in a shorter month becomes that month's last day. */
    static LocalDate runDateFor(YearMonth ym, int dayOfMonth) {
        return ym.atDay(Math.min(dayOfMonth, ym.lengthOfMonth()));
    }

    @Transactional
    public RecurringTemplate create(Long tenantId, RecurringTemplateRequest req, LocalDate today) {
        customers.findByIdAndTenantId(req.customerId(), tenantId)
                .orElseThrow(() -> new NoSuchElementException("Customer not found"));
        if (req.lines() == null || req.lines().isEmpty()) {
            throw new IllegalArgumentException("Template needs at least one line");
        }
        if (req.dayOfMonth() == null || req.dayOfMonth() < 1 || req.dayOfMonth() > 31) {
            throw new IllegalArgumentException("dayOfMonth must be between 1 and 31");
        }
        BigDecimal pct = req.insurerPct() == null ? BigDecimal.ZERO : req.insurerPct();
        if (pct.signum() < 0 || pct.compareTo(HUNDRED) > 0) {
            throw new IllegalArgumentException("insurerPct must be between 0 and 100");
        }

        RecurringTemplate t = new RecurringTemplate();
        t.setTenantId(tenantId);
        t.setCustomerId(req.customerId());
        t.setName(req.name());
        t.setInsurerPct(pct);
        t.setDayOfMonth(req.dayOfMonth());

        YearMonth ym = YearMonth.from(today);
        LocalDate first = runDateFor(ym, req.dayOfMonth());
        if (first.isBefore(today)) {
            first = runDateFor(ym.plusMonths(1), req.dayOfMonth());
        }
        t.setNextRunDate(first);

        int lineNo = 1;
        for (LineRequest r : req.lines()) {
            RecurringTemplateLine l = new RecurringTemplateLine();
            l.setTenantId(tenantId);
            l.setTemplate(t);
            l.setLineNo(lineNo++);
            l.setDescription(r.description());
            l.setHsnCode(r.hsnCode());
            l.setQuantity(r.quantity());
            l.setUnitPrice(r.unitPrice());
            l.setDiscountPct(r.discountPct() == null ? BigDecimal.ZERO : r.discountPct());
            l.setTaxRatePct(r.taxRatePct());
            t.getLines().add(l);
        }
        return templates.save(t);
    }

    /** Issues every due invoice. Returns how many invoices were created. */
    public int runDue(LocalDate today) {
        int created = 0;
        for (Long id : templates.findDueIds(today)) {
            try {
                Integer n = tx.execute(status -> processOne(id, today));
                created += n == null ? 0 : n;
            } catch (Exception e) {
                log.error("Recurring template {} failed, will retry next run: {}", id, e.getMessage());
            }
        }
        return created;
    }

    private int processOne(Long id, LocalDate today) {
        RecurringTemplate t = templates.lockById(id).orElse(null);
        if (t == null || !t.isActive()) {
            return 0; // locked by another instance, or switched off
        }
        int created = 0;
        int guard = 0;
        while (!t.getNextRunDate().isAfter(today) && guard++ < 12) {
            LocalDate runDate = t.getNextRunDate();
            String period = YearMonth.from(runDate).toString();

            if (!runs.existsByTemplateIdAndPeriod(t.getId(), period)) {
                Invoice draft = invoiceService.createDraft(t.getTenantId(), toRequest(t));
                Invoice issued = invoiceService.issue(t.getTenantId(), draft.getId(), runDate);

                RecurringRun run = new RecurringRun();
                run.setTenantId(t.getTenantId());
                run.setTemplateId(t.getId());
                run.setPeriod(period);
                run.setInvoiceId(issued.getId());
                runs.save(run);
                created++;
            }
            t.setNextRunDate(runDateFor(YearMonth.from(runDate).plusMonths(1), t.getDayOfMonth()));
        }
        if (created > 0) {
            t.setLastRunAt(Instant.now());
        }
        templates.save(t);
        return created;
    }

    private InvoiceDraftRequest toRequest(RecurringTemplate t) {
        return new InvoiceDraftRequest(t.getCustomerId(), t.getInsurerPct(),
                t.getLines().stream()
                        .map(l -> new LineRequest(l.getDescription(), l.getHsnCode(), l.getQuantity(),
                                l.getUnitPrice(), l.getDiscountPct(), l.getTaxRatePct()))
                        .collect(Collectors.toList()));
    }
}

