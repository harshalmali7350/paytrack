package com.paytrack.document;

import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.paytrack.customer.Customer;
import com.paytrack.customer.CustomerRepository;
import com.paytrack.invoice.Invoice;
import com.paytrack.invoice.InvoiceLine;
import com.paytrack.invoice.InvoiceRepository;
import com.paytrack.invoice.InvoiceStatus;
import com.paytrack.invoice.InvoiceType;
import com.paytrack.tenant.Tenant;
import com.paytrack.tenant.TenantRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.NoSuchElementException;

@Service
public class InvoicePdfService {

    private static final Font TITLE = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16);
    private static final Font BOLD = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9);
    private static final Font NORMAL = FontFactory.getFont(FontFactory.HELVETICA, 9);

    private final InvoiceRepository invoices;
    private final CustomerRepository customers;
    private final TenantRepository tenants;

    public InvoicePdfService(InvoiceRepository invoices, CustomerRepository customers,
                             TenantRepository tenants) {
        this.invoices = invoices;
        this.customers = customers;
        this.tenants = tenants;
    }

    @Transactional(readOnly = true)
    public byte[] render(Long tenantId, Long invoiceId) {
        Invoice inv = invoices.findByIdAndTenantId(invoiceId, tenantId)
                .orElseThrow(() -> new NoSuchElementException("Invoice not found"));
        if (inv.getStatus() == InvoiceStatus.DRAFT) {
            throw new IllegalStateException("A draft has no document yet. Issue it first.");
        }
        Customer c = customers.findByIdAndTenantId(inv.getCustomerId(), tenantId)
                .orElseThrow(() -> new NoSuchElementException("Customer not found"));
        Tenant t = tenants.findById(tenantId)
                .orElseThrow(() -> new NoSuchElementException("Tenant not found"));
        String originalNo = inv.getOriginalInvoiceId() == null ? null
                : invoices.findByIdAndTenantId(inv.getOriginalInvoiceId(), tenantId)
                .map(Invoice::getInvoiceNo).orElse(null);

        boolean credit = inv.getInvoiceType() == InvoiceType.CREDIT_NOTE;
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            Document doc = new Document(PageSize.A4, 36, 36, 36, 36);
            PdfWriter.getInstance(doc, out);
            doc.open();

            doc.add(new Paragraph(credit ? "CREDIT NOTE" : "TAX INVOICE", TITLE));
            doc.add(new Paragraph("No: " + inv.getInvoiceNo()
                    + "    Date: " + inv.getIssueDate()
                    + "    Due: " + inv.getDueDate(), NORMAL));
            if (credit && originalNo != null) {
                doc.add(new Paragraph("Against invoice: " + originalNo, NORMAL));
            }
            doc.add(new Paragraph(" "));

            doc.add(new Paragraph("From: " + t.getName()
                    + (t.getGstin() == null ? "" : "   GSTIN: " + t.getGstin())
                    + "   State: " + t.getStateCode(), NORMAL));
            doc.add(new Paragraph("Bill to: " + c.getName()
                    + (c.getGstin() == null ? "" : "   GSTIN: " + c.getGstin()), NORMAL));
            doc.add(new Paragraph("Billing address: " + c.getBillingAddress(), NORMAL));
            doc.add(new Paragraph("Ship to: " + c.getShippingAddress()
                    + "   Place of supply: " + c.getShippingStateCode(), NORMAL));
            doc.add(new Paragraph(" "));

            doc.add(linesTable(inv));
            doc.add(new Paragraph(" "));
            doc.add(totalsTable(inv));
            doc.add(new Paragraph(" "));
            doc.add(new Paragraph("Payer split", BOLD));
            doc.add(payerTable(inv));

            doc.close();
        } catch (Exception e) {
            throw new IllegalStateException("Could not generate PDF: " + e.getMessage(), e);
        }
        return out.toByteArray();
    }

    private PdfPTable linesTable(Invoice inv) throws Exception {
        PdfPTable table = new PdfPTable(7);
        table.setWidthPercentage(100);
        table.setWidths(new float[]{4f, 1.3f, 1.6f, 1.1f, 1.8f, 1.8f, 2f});
        for (String h : new String[]{"Description", "Qty", "Rate", "Disc %", "Taxable", "GST", "Total"}) {
            table.addCell(cell(h, BOLD, Element.ALIGN_LEFT));
        }
        for (InvoiceLine l : inv.getLines()) {
            BigDecimal gst = l.getCgstAmount().add(l.getSgstAmount()).add(l.getIgstAmount());
            table.addCell(cell(l.getDescription(), NORMAL, Element.ALIGN_LEFT));
            table.addCell(cell(l.getQuantity().stripTrailingZeros().toPlainString(), NORMAL, Element.ALIGN_RIGHT));
            table.addCell(cell(money(l.getUnitPrice()), NORMAL, Element.ALIGN_RIGHT));
            table.addCell(cell(money(l.getDiscountPct()), NORMAL, Element.ALIGN_RIGHT));
            table.addCell(cell(money(l.getTaxableAmount()), NORMAL, Element.ALIGN_RIGHT));
            table.addCell(cell(money(gst), NORMAL, Element.ALIGN_RIGHT));
            table.addCell(cell(money(l.getLineTotal()), NORMAL, Element.ALIGN_RIGHT));
        }
        return table;
    }

    private PdfPTable totalsTable(Invoice inv) throws Exception {
        PdfPTable table = new PdfPTable(2);
        table.setWidthPercentage(50);
        table.setHorizontalAlignment(Element.ALIGN_RIGHT);
        row(table, "Subtotal", inv.getSubtotal(), NORMAL);
        row(table, "Discount", inv.getDiscountTotal(), NORMAL);
        row(table, "CGST", inv.getCgstTotal(), NORMAL);
        row(table, "SGST", inv.getSgstTotal(), NORMAL);
        row(table, "IGST", inv.getIgstTotal(), NORMAL);
        row(table, "Grand total", inv.getGrandTotal(), BOLD);
        return table;
    }

    private PdfPTable payerTable(Invoice inv) throws Exception {
        BigDecimal patientPct = new BigDecimal("100").subtract(inv.getInsurerPct());
        PdfPTable table = new PdfPTable(3);
        table.setWidthPercentage(100);
        table.setWidths(new float[]{3f, 3f, 3f});
        table.addCell(cell("", BOLD, Element.ALIGN_LEFT));
        table.addCell(cell("INSURER", BOLD, Element.ALIGN_RIGHT));
        table.addCell(cell("PATIENT", BOLD, Element.ALIGN_RIGHT));
        payerRow(table, "Share %", inv.getInsurerPct(), patientPct, NORMAL);
        payerRow(table, "Taxable", inv.getInsurerTaxable(), inv.getPatientTaxable(), NORMAL);
        payerRow(table, "CGST", inv.getInsurerCgst(), inv.getPatientCgst(), NORMAL);
        payerRow(table, "SGST", inv.getInsurerSgst(), inv.getPatientSgst(), NORMAL);
        payerRow(table, "IGST", inv.getInsurerIgst(), inv.getPatientIgst(), NORMAL);
        payerRow(table, "Total", inv.getInsurerTotal(), inv.getPatientTotal(), BOLD);
        payerRow(table, "Paid", inv.getInsurerPaid(), inv.getPatientPaid(), NORMAL);
        payerRow(table, "Balance", inv.getInsurerBalance(), inv.getPatientBalance(), BOLD);
        return table;
    }

    private void row(PdfPTable table, String label, BigDecimal value, Font font) {
        table.addCell(cell(label, font, Element.ALIGN_LEFT));
        table.addCell(cell(money(value), font, Element.ALIGN_RIGHT));
    }

    private void payerRow(PdfPTable table, String label, BigDecimal insurer, BigDecimal patient, Font font) {
        table.addCell(cell(label, font, Element.ALIGN_LEFT));
        table.addCell(cell(money(insurer), font, Element.ALIGN_RIGHT));
        table.addCell(cell(money(patient), font, Element.ALIGN_RIGHT));
    }

    private PdfPCell cell(String text, Font font, int align) {
        PdfPCell c = new PdfPCell(new Phrase(text, font));
        c.setHorizontalAlignment(align);
        c.setPadding(3f);
        return c;
    }

    private static String money(BigDecimal v) {
        return v.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }
}