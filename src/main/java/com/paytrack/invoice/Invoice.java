package com.paytrack.invoice;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "invoice")
@Getter
@Setter
public class Invoice {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", nullable = false, updatable = false)
    private Long tenantId;

    @Column(name = "customer_id", nullable = false)
    private Long customerId;

    @Column(name = "series_code", length = 10)
    private String seriesCode;

    @Column(name = "financial_year", length = 9)
    private String financialYear;

    private Long number;

    @Column(name = "invoice_no", length = 40)
    private String invoiceNo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private InvoiceStatus status = InvoiceStatus.DRAFT;

    @Enumerated(EnumType.STRING)
    @Column(name = "invoice_type", nullable = false, length = 20)
    private InvoiceType invoiceType = InvoiceType.INVOICE;

    @Column(name = "original_invoice_id")
    private Long originalInvoiceId;

    @Column(name = "issue_date")
    private LocalDate issueDate;

    @Column(name = "due_date")
    private LocalDate dueDate;

    @Column(name = "supply_type", length = 10)
    private String supplyType;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal subtotal = BigDecimal.ZERO;

    @Column(name = "discount_total", nullable = false, precision = 14, scale = 2)
    private BigDecimal discountTotal = BigDecimal.ZERO;

    @Column(name = "cgst_total", nullable = false, precision = 14, scale = 2)
    private BigDecimal cgstTotal = BigDecimal.ZERO;

    @Column(name = "sgst_total", nullable = false, precision = 14, scale = 2)
    private BigDecimal sgstTotal = BigDecimal.ZERO;

    @Column(name = "igst_total", nullable = false, precision = 14, scale = 2)
    private BigDecimal igstTotal = BigDecimal.ZERO;

    @Column(name = "grand_total", nullable = false, precision = 14, scale = 2)
    private BigDecimal grandTotal = BigDecimal.ZERO;

    @Column(name = "amount_paid", nullable = false, precision = 14, scale = 2)
    private BigDecimal amountPaid = BigDecimal.ZERO;

    @Column(name = "insurer_pct", nullable = false, precision = 5, scale = 2)
    private BigDecimal insurerPct = BigDecimal.ZERO;

    @Column(name = "insurer_taxable", nullable = false, precision = 14, scale = 2)
    private BigDecimal insurerTaxable = BigDecimal.ZERO;

    @Column(name = "insurer_cgst", nullable = false, precision = 14, scale = 2)
    private BigDecimal insurerCgst = BigDecimal.ZERO;

    @Column(name = "insurer_sgst", nullable = false, precision = 14, scale = 2)
    private BigDecimal insurerSgst = BigDecimal.ZERO;

    @Column(name = "insurer_igst", nullable = false, precision = 14, scale = 2)
    private BigDecimal insurerIgst = BigDecimal.ZERO;

    @Column(name = "insurer_total", nullable = false, precision = 14, scale = 2)
    private BigDecimal insurerTotal = BigDecimal.ZERO;

    @Column(name = "patient_taxable", nullable = false, precision = 14, scale = 2)
    private BigDecimal patientTaxable = BigDecimal.ZERO;

    @Column(name = "patient_cgst", nullable = false, precision = 14, scale = 2)
    private BigDecimal patientCgst = BigDecimal.ZERO;

    @Column(name = "patient_sgst", nullable = false, precision = 14, scale = 2)
    private BigDecimal patientSgst = BigDecimal.ZERO;

    @Column(name = "patient_igst", nullable = false, precision = 14, scale = 2)
    private BigDecimal patientIgst = BigDecimal.ZERO;

    @Column(name = "patient_total", nullable = false, precision = 14, scale = 2)
    private BigDecimal patientTotal = BigDecimal.ZERO;

    @Column(name = "insurer_paid", nullable = false, precision = 14, scale = 2)
    private BigDecimal insurerPaid = BigDecimal.ZERO;

    @Column(name = "patient_paid", nullable = false, precision = 14, scale = 2)
    private BigDecimal patientPaid = BigDecimal.ZERO;

    @OneToMany(mappedBy = "invoice", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("lineNo ASC")
    private List<InvoiceLine> lines = new ArrayList<>();

    public BigDecimal getInsurerBalance() {
        return insurerTotal.subtract(insurerPaid);
    }

    public BigDecimal getPatientBalance() {
        return patientTotal.subtract(patientPaid);
    }
}
