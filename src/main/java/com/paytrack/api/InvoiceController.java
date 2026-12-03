package com.paytrack.api;

import com.paytrack.invoice.InvoiceDraftRequest;
import com.paytrack.invoice.InvoiceService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/invoices")
public class InvoiceController {

    private final InvoiceService service;

    public InvoiceController(InvoiceService service) {
        this.service = service;
    }

    private static Long tenantId(Jwt jwt) {
        return ((Number) jwt.getClaim("tenantId")).longValue();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public InvoiceResponse create(@AuthenticationPrincipal Jwt jwt, @RequestBody InvoiceDraftRequest req) {
        return InvoiceResponse.from(service.createDraft(tenantId(jwt), req));
    }

    @PostMapping("/{id}/issue")
    public InvoiceResponse issue(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return InvoiceResponse.from(service.issue(tenantId(jwt), id, LocalDate.now()));
    }

    @PostMapping("/{id}/payments")
    public InvoiceResponse pay(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                               @RequestBody PaymentRequest req) {
        return InvoiceResponse.from(service.recordPayment(tenantId(jwt), id, req.payer(), req.amount()));
    }

    @GetMapping("/{id}")
    public InvoiceResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return InvoiceResponse.from(service.get(tenantId(jwt), id));
    }

    @GetMapping
    public List<InvoiceResponse> list(@AuthenticationPrincipal Jwt jwt) {
        return service.list(tenantId(jwt)).stream().map(InvoiceResponse::from).toList();
    }
}


