package com.paytrack.api;

import com.paytrack.document.InvoicePdfService;
import com.paytrack.document.SignedLinkService;
import com.paytrack.invoice.InvoiceService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.util.Map;

@RestController
public class DocumentController {

    private static final Duration LINK_TTL = Duration.ofMinutes(15);

    private final InvoiceService invoiceService;
    private final SignedLinkService links;
    private final InvoicePdfService pdf;

    public DocumentController(InvoiceService invoiceService, SignedLinkService links,
                              InvoicePdfService pdf) {
        this.invoiceService = invoiceService;
        this.links = links;
        this.pdf = pdf;
    }

    /** Needs login. Another tenant's invoice gives 404. */
    @GetMapping("/api/invoices/{id}/pdf-link")
    public Map<String, Object> pdfLink(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        Long tenantId = ((Number) jwt.getClaim("tenantId")).longValue();
        invoiceService.get(tenantId, id);
        String token = links.sign(id, tenantId, LINK_TTL);
        return Map.of("url", "/api/documents/" + token, "expiresInSeconds", LINK_TTL.toSeconds());
    }

    /** Public: the signed token is the proof. */
    @GetMapping("/api/documents/{token:.+}")
    public ResponseEntity<byte[]> download(@PathVariable String token) {
        SignedLinkService.Claims claims = links.verify(token)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "Link is invalid or has expired"));
        byte[] bytes = pdf.render(claims.tenantId(), claims.invoiceId());
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "inline; filename=\"document-" + claims.invoiceId() + ".pdf\"")
                .body(bytes);
    }
}