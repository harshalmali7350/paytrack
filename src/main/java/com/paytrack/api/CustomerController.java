package com.paytrack.api;

import com.paytrack.customer.Customer;
import com.paytrack.customer.CustomerRequest;
import com.paytrack.customer.CustomerService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/customers")
public class CustomerController {

    public record CustomerResponse(Long id, String name, String gstin, String billingAddress,
                                   String shippingAddress, String shippingStateCode,
                                   Integer paymentTermsDays, BigDecimal creditLimit) {
        static CustomerResponse from(Customer c) {
            return new CustomerResponse(c.getId(), c.getName(), c.getGstin(), c.getBillingAddress(),
                    c.getShippingAddress(), c.getShippingStateCode(),
                    c.getPaymentTermsDays(), c.getCreditLimit());
        }
    }

    private final CustomerService service;

    public CustomerController(CustomerService service) {
        this.service = service;
    }

    private static Long tenantId(Jwt jwt) {
        return ((Number) jwt.getClaim("tenantId")).longValue();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CustomerResponse create(@AuthenticationPrincipal Jwt jwt, @RequestBody CustomerRequest req) {
        return CustomerResponse.from(service.create(tenantId(jwt), req));
    }

    @GetMapping
    public List<CustomerResponse> list(@AuthenticationPrincipal Jwt jwt) {
        return service.list(tenantId(jwt)).stream().map(CustomerResponse::from).toList();
    }
}
