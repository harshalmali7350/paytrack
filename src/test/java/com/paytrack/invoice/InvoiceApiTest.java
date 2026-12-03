package com.paytrack.invoice;

import com.jayway.jsonpath.JsonPath;
import com.paytrack.customer.Customer;
import com.paytrack.customer.CustomerRepository;
import com.paytrack.numbering.InvoiceSeries;
import com.paytrack.numbering.InvoiceSeriesRepository;
import com.paytrack.tenant.Tenant;
import com.paytrack.tenant.TenantRepository;
import com.paytrack.user.AppUser;
import com.paytrack.user.AppUserRepository;
import com.paytrack.user.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDate;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;

@SpringBootTest
@ActiveProfiles("test")
class InvoiceApiTest {

    @Autowired WebApplicationContext ctx;
    @Autowired TenantRepository tenants;
    @Autowired CustomerRepository customers;
    @Autowired InvoiceSeriesRepository seriesRepo;
    @Autowired AppUserRepository users;
    @Autowired PasswordEncoder encoder;

    MockMvc mvc;
    Long tenantA, tenantB, customerA;
    String emailA, emailB;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(ctx)
                .apply(SecurityMockMvcConfigurers.springSecurity()).build();

        tenantA = newTenant("API Tenant A");
        tenantB = newTenant("API Tenant B");
        emailA = newUser(tenantA);
        emailB = newUser(tenantB);

        Customer c = new Customer();
        c.setTenantId(tenantA);
        c.setName("Customer A");
        c.setBillingAddress("Addr");
        c.setShippingAddress("Addr");
        c.setShippingStateCode("27");
        customerA = customers.save(c).getId();

        InvoiceSeries s = new InvoiceSeries();
        s.setTenantId(tenantA);
        s.setSeriesCode("INV");
        s.setFinancialYear(InvoiceService.financialYear(LocalDate.now()));
        s.setPrefix("MS/");
        seriesRepo.save(s);
    }

    private Long newTenant(String name) {
        Tenant t = new Tenant();
        t.setName(name + " " + System.nanoTime());
        t.setStateCode("27");
        return tenants.save(t).getId();
    }

    private String newUser(Long tenantId) {
        AppUser u = new AppUser();
        u.setTenantId(tenantId);
        u.setEmail("owner" + System.nanoTime() + "@test.com");
        u.setPasswordHash(encoder.encode("secret123"));
        u.setRole(Role.OWNER);
        users.save(u);
        return u.getEmail();
    }

    private String login(Long tenantId, String email) throws Exception {
        String body = "{\"tenantId\":" + tenantId + ",\"email\":\"" + email + "\",\"password\":\"secret123\"}";
        MvcResult r = mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andReturn();
        return JsonPath.read(r.getResponse().getContentAsString(), "$.token");
    }

    @Test
    void tenantBGets404ForTenantAInvoice() throws Exception {
        String tokenA = login(tenantA, emailA);
        String tokenB = login(tenantB, emailB);

        String draft = "{\"customerId\":" + customerA + ",\"insurerPct\":60,\"lines\":["
                + "{\"description\":\"Item\",\"hsnCode\":\"1234\",\"quantity\":10,"
                + "\"unitPrice\":100.00,\"discountPct\":0,\"taxRatePct\":18}]}";

        MvcResult created = mvc.perform(post("/api/invoices")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON).content(draft))
                .andExpect(status().isCreated()).andReturn();
        Number id = JsonPath.read(created.getResponse().getContentAsString(), "$.id");

        mvc.perform(post("/api/invoices/" + id + "/issue")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ISSUED"))
                .andExpect(jsonPath("$.grandTotal").value(1180.0))
                .andExpect(jsonPath("$.insurer.total").value(708.0))
                .andExpect(jsonPath("$.patient.total").value(472.0));

        // owner tenant can read it
        mvc.perform(get("/api/invoices/" + id).header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk());

        // other tenant: same id -> 404, and cannot pay it either
        mvc.perform(get("/api/invoices/" + id).header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/invoices/" + id + "/payments")
                        .header("Authorization", "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"payer\":\"INSURER\",\"amount\":1.00}"))
                .andExpect(status().isNotFound());

        // tenant B's own list is empty
        mvc.perform(get("/api/invoices").header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void noTokenMeans401() throws Exception {
        mvc.perform(get("/api/invoices")).andExpect(status().isUnauthorized());
    }

    @Test
    void signedLinkWorksWithoutTokenAndOtherTenantGets404() throws Exception {
        String tokenA = login(tenantA, emailA);
        String tokenB = login(tenantB, emailB);

        String draft = "{\"customerId\":" + customerA + ",\"insurerPct\":60,\"lines\":["
                + "{\"description\":\"Item\",\"hsnCode\":\"1234\",\"quantity\":10,"
                + "\"unitPrice\":100.00,\"discountPct\":0,\"taxRatePct\":18}]}";
        MvcResult created = mvc.perform(post("/api/invoices")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON).content(draft))
                .andExpect(status().isCreated()).andReturn();
        Number id = JsonPath.read(created.getResponse().getContentAsString(), "$.id");
        mvc.perform(post("/api/invoices/" + id + "/issue")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk());

        // another tenant cannot even get a link
        mvc.perform(get("/api/invoices/" + id + "/pdf-link")
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isNotFound());

        // owner gets a link, and the link opens with no login header
        MvcResult link = mvc.perform(get("/api/invoices/" + id + "/pdf-link")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk()).andReturn();
        String url = JsonPath.read(link.getResponse().getContentAsString(), "$.url");
        mvc.perform(get(url))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf"));

        // a changed link is refused
        mvc.perform(get(url + "x")).andExpect(status().isForbidden());
    }
}

