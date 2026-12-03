package com.paytrack.api;

import com.paytrack.recurring.RecurringService;
import com.paytrack.recurring.RecurringTemplate;
import com.paytrack.recurring.RecurringTemplateRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Map;

@RestController
@RequestMapping("/api/recurring")
public class RecurringController {

    private final RecurringService service;
    private final Clock clock;

    public RecurringController(RecurringService service, Clock clock) {
        this.service = service;
        this.clock = clock;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> create(@AuthenticationPrincipal Jwt jwt,
                                      @RequestBody RecurringTemplateRequest req) {
        Long tenantId = ((Number) jwt.getClaim("tenantId")).longValue();
        RecurringTemplate t = service.create(tenantId, req, LocalDate.now(clock));
        return Map.of("id", t.getId(), "nextRunDate", t.getNextRunDate().toString());
    }
}
