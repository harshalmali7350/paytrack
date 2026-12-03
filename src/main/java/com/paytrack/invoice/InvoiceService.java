package com.paytrack.invoice;

import com.paytrack.customer.Customer;
import com.paytrack.customer.CustomerRepository;
import com.paytrack.numbering.NumberingService;
import com.paytrack.tax.PayerSplit;
import com.paytrack.tax.PayerSplitCalculator;
import com.paytrack.tax.TaxEngine;
import com.paytrack.tax.TaxResult;
import com.paytrack.tenant.Tenant;
import com.paytrack.tenant.TenantRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.NoSuchElementException;

@Service
public class InvoiceService {

    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final String DEFAULT_SERIES = "INV";

    private final InvoiceRepository invoices;
    private final CustomerRepository customers;
    private final TenantRepository tenants;
    private final TaxEngine taxEngine;
    private final PayerSplitCalculator splitCalculator;
    private final NumberingService numbering;

    public InvoiceService(InvoiceRepository invoices, CustomerRepository customers,
                          TenantRepository tenants, TaxEngine taxEngine,
                          PayerSplitCalculator splitCalculator, NumberingService numbering) {
        this.invoices = invoices;
        this.customers = customers;
        this.tenants = tenants;
        this.taxEngine = taxEngine;
        this.splitCalculator = splitCalculator;
        this.numbering = numbering;
    }

    @Transactional
    public Invoice createDraft(Long tenantId, InvoiceDraftRequest req) {
        Customer customer = customers.findByIdAndTenantId(req.customerId(), tenantId)
                .orElseThrow(() -> new NoSuchElementException("Customer not found"));
        if (req.lines() == null || req.lines().isEmpty()) {
            throw new IllegalArgumentException("Invoice needs at least one line");
        }
        BigDecimal pct = req.insurerPct() == null ? BigDecimal.ZERO : req.insurerPct();
        if (pct.signum() < 0 || pct.compareTo(HUNDRED) > 0) {
            throw new IllegalArgumentException("insurerPct must be between 0 and 100");
        }

        Invoice inv = new Invoice();
        inv.setTenantId(tenantId);
        inv.setCustomerId(customer.getId());
        inv.setInsurerPct(pct);

        int lineNo = 1;
        for (LineRequest r : req.lines()) {
            InvoiceLine l = new InvoiceLine();
            l.setTenantId(tenantId);
            l.setInvoice(inv);
            l.setLineNo(lineNo++);
            l.setDescription(r.description());
            l.setHsnCode(r.hsnCode());
            l.setQuantity(r.quantity());
            l.setUnitPrice(r.unitPrice());
            l.setDiscountPct(r.discountPct() == null ? BigDecimal.ZERO : r.discountPct());
            l.setTaxRatePct(r.taxRatePct());
            inv.getLines().add(l);
        }
        return invoices.save(inv);
    }

    @Transactional
    public Invoice issue(Long tenantId, Long invoiceId, LocalDate issueDate) {
        Invoice inv = load(tenantId, invoiceId);
        if (inv.getStatus() != InvoiceStatus.DRAFT) {
            throw new IllegalStateException("Only a DRAFT invoice can be issued");
        }
        Customer customer = customers.findByIdAndTenantId(inv.getCustomerId(), tenantId)
                .orElseThrow(() -> new NoSuchElementException("Customer not found"));
        Tenant tenant = tenants.findById(tenantId)
                .orElseThrow(() -> new NoSuchElementException("Tenant not found"));

        String tenantState = tenant.getStateCode();
        String supplyState = customer.getShippingStateCode();
        BigDecimal zero = new BigDecimal("0.00");

        BigDecimal gross = zero, taxable = zero, cgst = zero, sgst = zero, igst = zero, grand = zero;
        BigDecimal iTaxable = zero, iCgst = zero, iSgst = zero, iIgst = zero, iTotal = zero;

        for (InvoiceLine l : inv.getLines()) {
            TaxResult t = taxEngine.calculateLine(l.getQuantity(), l.getUnitPrice(),
                    l.getDiscountPct(), l.getTaxRatePct(), tenantState, supplyState);
            PayerSplit s = splitCalculator.split(t, inv.getInsurerPct());

            l.setTaxableAmount(t.taxable());
            l.setCgstAmount(t.cgst());
            l.setSgstAmount(t.sgst());
            l.setIgstAmount(t.igst());
            l.setLineTotal(t.lineTotal());
            l.setInsurerTaxable(s.insurerTaxable());
            l.setInsurerCgst(s.insurerCgst());
            l.setInsurerSgst(s.insurerSgst());
            l.setInsurerIgst(s.insurerIgst());

            gross = gross.add(l.getQuantity().multiply(l.getUnitPrice()).setScale(2, RoundingMode.HALF_UP));
            taxable = taxable.add(t.taxable());
            cgst = cgst.add(t.cgst());
            sgst = sgst.add(t.sgst());
            igst = igst.add(t.igst());
            grand = grand.add(t.lineTotal());

            iTaxable = iTaxable.add(s.insurerTaxable());
            iCgst = iCgst.add(s.insurerCgst());
            iSgst = iSgst.add(s.insurerSgst());
            iIgst = iIgst.add(s.insurerIgst());
            iTotal = iTotal.add(s.insurerTotal());
        }

        inv.setSubtotal(gross);
        inv.setDiscountTotal(gross.subtract(taxable));
        inv.setCgstTotal(cgst);
        inv.setSgstTotal(sgst);
        inv.setIgstTotal(igst);
        inv.setGrandTotal(grand);

        inv.setInsurerTaxable(iTaxable);
        inv.setInsurerCgst(iCgst);
        inv.setInsurerSgst(iSgst);
        inv.setInsurerIgst(iIgst);
        inv.setInsurerTotal(iTotal);
        // patient share = whole minus insurer share, so the two always add up exactly
        inv.setPatientTaxable(taxable.subtract(iTaxable));
        inv.setPatientCgst(cgst.subtract(iCgst));
        inv.setPatientSgst(sgst.subtract(iSgst));
        inv.setPatientIgst(igst.subtract(iIgst));
        inv.setPatientTotal(grand.subtract(iTotal));

        inv.setSupplyType(tenantState.equals(supplyState) ? "INTRA" : "INTER");
        inv.setIssueDate(issueDate);
        inv.setDueDate(issueDate.plusDays(customer.getPaymentTermsDays()));

        String fy = financialYear(issueDate);
        String series = inv.getInvoiceType() == InvoiceType.CREDIT_NOTE ? "CN" : DEFAULT_SERIES;
        NumberingService.IssuedNumber n = numbering.next(tenantId, series, fy);
        inv.setSeriesCode(n.seriesCode());
        inv.setFinancialYear(n.financialYear());
        inv.setNumber(n.number());
        inv.setInvoiceNo(n.formatted());

        inv.setStatus(InvoiceStatus.ISSUED);
        return invoices.save(inv);
    }

    @Transactional
    public Invoice recordPayment(Long tenantId, Long invoiceId, Payer payer, BigDecimal amount) {
        Invoice inv = load(tenantId, invoiceId);
        if (inv.getStatus() != InvoiceStatus.ISSUED && inv.getStatus() != InvoiceStatus.PARTIALLY_PAID) {
            throw new IllegalStateException("Payments allowed only on ISSUED or PARTIALLY_PAID invoices");
        }
        if (amount == null || amount.signum() <= 0) {
            throw new IllegalArgumentException("Payment amount must be positive");
        }
        BigDecimal balance = payer == Payer.INSURER ? inv.getInsurerBalance() : inv.getPatientBalance();
        if (amount.compareTo(balance) > 0) {
            throw new IllegalArgumentException(payer + " balance is " + balance + ", payment " + amount + " is too high");
        }
        if (payer == Payer.INSURER) {
            inv.setInsurerPaid(inv.getInsurerPaid().add(amount));
        } else {
            inv.setPatientPaid(inv.getPatientPaid().add(amount));
        }
        inv.setAmountPaid(inv.getInsurerPaid().add(inv.getPatientPaid()));

        boolean allPaid = inv.getInsurerBalance().signum() == 0 && inv.getPatientBalance().signum() == 0;
        inv.setStatus(allPaid ? InvoiceStatus.PAID : InvoiceStatus.PARTIALLY_PAID);
        return invoices.save(inv);
    }

    @Transactional
    public Invoice createCreditNote(Long tenantId, Long originalId, LocalDate date) {
        Invoice orig = load(tenantId, originalId);
        if (orig.getInvoiceType() != InvoiceType.INVOICE) {
            throw new IllegalStateException("A credit note cannot be credited");
        }
        if (orig.getStatus() == InvoiceStatus.DRAFT || orig.getStatus() == InvoiceStatus.VOID) {
            throw new IllegalStateException("Only an issued invoice can be credited");
        }
        if (invoices.existsByOriginalInvoiceId(originalId)) {
            throw new IllegalStateException("A credit note already exists for this invoice");
        }

        Invoice cn = new Invoice();
        cn.setTenantId(tenantId);
        cn.setCustomerId(orig.getCustomerId());
        cn.setInsurerPct(orig.getInsurerPct());
        cn.setInvoiceType(InvoiceType.CREDIT_NOTE);
        cn.setOriginalInvoiceId(orig.getId());
        for (InvoiceLine o : orig.getLines()) {
            InvoiceLine l = new InvoiceLine();
            l.setTenantId(tenantId);
            l.setInvoice(cn);
            l.setLineNo(o.getLineNo());
            l.setDescription(o.getDescription());
            l.setHsnCode(o.getHsnCode());
            l.setQuantity(o.getQuantity());
            l.setUnitPrice(o.getUnitPrice());
            l.setDiscountPct(o.getDiscountPct());
            l.setTaxRatePct(o.getTaxRatePct());
            cn.getLines().add(l);
        }
        cn = invoices.save(cn);
        return issue(tenantId, cn.getId(), date);
    }

    @Transactional(readOnly = true)
    public Invoice get(Long tenantId, Long invoiceId) {
        return load(tenantId, invoiceId);
    }

    @Transactional(readOnly = true)
    public List<Invoice> list(Long tenantId) {
        return invoices.findByTenantId(tenantId);
    }

    private Invoice load(Long tenantId, Long invoiceId) {
        return invoices.findByIdAndTenantId(invoiceId, tenantId)
                .orElseThrow(() -> new NoSuchElementException("Invoice not found"));
    }

    /** India FY: 1 April to 31 March. 2026-12-01 -> "2026-27", 2027-02-10 -> "2026-27". */
    static String financialYear(LocalDate d) {
        int start = d.getMonthValue() >= 4 ? d.getYear() : d.getYear() - 1;
        return String.format("%d-%02d", start, (start + 1) % 100);
    }
}