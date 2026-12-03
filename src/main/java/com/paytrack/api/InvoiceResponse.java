package com.paytrack.api;

import com.paytrack.invoice.Invoice;
import com.paytrack.invoice.InvoiceStatus;

import java.math.BigDecimal;
import java.time.LocalDate;

public record InvoiceResponse(
        Long id, String invoiceNo, InvoiceStatus status,
        LocalDate issueDate, LocalDate dueDate,
        BigDecimal subtotal, BigDecimal grandTotal,
        PayerBlock insurer, PayerBlock patient) {

    public record PayerBlock(BigDecimal sharePct, BigDecimal taxable, BigDecimal cgst,
                             BigDecimal sgst, BigDecimal igst, BigDecimal total,
                             BigDecimal paid, BigDecimal balance) {}

    public static InvoiceResponse from(Invoice i) {
        BigDecimal patientPct = new BigDecimal("100").subtract(i.getInsurerPct());
        return new InvoiceResponse(
                i.getId(), i.getInvoiceNo(), i.getStatus(), i.getIssueDate(), i.getDueDate(),
                i.getSubtotal(), i.getGrandTotal(),
                new PayerBlock(i.getInsurerPct(), i.getInsurerTaxable(), i.getInsurerCgst(),
                        i.getInsurerSgst(), i.getInsurerIgst(), i.getInsurerTotal(),
                        i.getInsurerPaid(), i.getInsurerBalance()),
                new PayerBlock(patientPct, i.getPatientTaxable(), i.getPatientCgst(),
                        i.getPatientSgst(), i.getPatientIgst(), i.getPatientTotal(),
                        i.getPatientPaid(), i.getPatientBalance()));
    }
}
