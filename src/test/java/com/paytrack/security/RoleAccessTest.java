package com.paytrack.security;

import com.jayway.jsonpath.JsonPath;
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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class RoleAccessTest {

    @Autowired WebApplicationContext ctx;
    @Autowired TenantRepository tenants;
    @Autowired AppUserRepository users;
    @Autowired PasswordEncoder encoder;

    MockMvc mvc;
    Long tenantId;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(ctx)
                .apply(SecurityMockMvcConfigurers.springSecurity()).build();
        Tenant t = new Tenant();
        t.setName("Role Tenant " + System.nanoTime());
        t.setStateCode("27");
        tenantId = tenants.save(t).getId();
    }

    private String tokenFor(Role role) throws Exception {
        AppUser u = new AppUser();
        u.setTenantId(tenantId);
        u.setEmail(role.name().toLowerCase() + System.nanoTime() + "@test.com");
        u.setPasswordHash(encoder.encode("secret123"));
        u.setRole(role);
        users.save(u);

        String body = "{\"tenantId\":" + tenantId + ",\"email\":\"" + u.getEmail()
                + "\",\"password\":\"secret123\"}";
        MvcResult r = mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andReturn();
        return "Bearer " + JsonPath.read(r.getResponse().getContentAsString(), "$.token");
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder json(
            org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder b,
            String token, String body) {
        return b.header("Authorization", token).contentType(MediaType.APPLICATION_JSON).content(body);
    }

    @Test
    void readOnlyCanReadButNotWrite() throws Exception {
        String token = tokenFor(Role.READ_ONLY);
        mvc.perform(get("/api/invoices").header("Authorization", token)).andExpect(status().isOk());
        mvc.perform(json(post("/api/invoices"), token, "{}")).andExpect(status().isForbidden());
        mvc.perform(json(post("/api/customers"), token, "{}")).andExpect(status().isForbidden());
        mvc.perform(json(post("/api/invoices/1/payments"), token,
                "{\"payer\":\"INSURER\",\"amount\":1}")).andExpect(status().isForbidden());
    }

    @Test
    void collectorCanPayButNotIssueOrCreate() throws Exception {
        String token = tokenFor(Role.COLLECTOR);
        // allowed: the request reaches the service, which finds no such invoice -> 404
        mvc.perform(json(post("/api/invoices/999999/payments"), token,
                "{\"payer\":\"PATIENT\",\"amount\":1}")).andExpect(status().isNotFound());
        mvc.perform(json(post("/api/invoices/999999/issue"), token, "{}")).andExpect(status().isForbidden());
        mvc.perform(json(post("/api/invoices"), token, "{}")).andExpect(status().isForbidden());
    }

    @Test
    void accountantCannotCreditNoteOrCreateRecurring() throws Exception {
        String token = tokenFor(Role.ACCOUNTANT);
        mvc.perform(json(post("/api/invoices/1/credit-note"), token, "{}")).andExpect(status().isForbidden());
        mvc.perform(json(post("/api/recurring"), token, "{}")).andExpect(status().isForbidden());
        // issuing is allowed: reaches the service, no such invoice -> 404
        mvc.perform(json(post("/api/invoices/999999/issue"), token, "{}")).andExpect(status().isNotFound());
    }

    @Test
    void financeManagerPassesTheCreditNoteCheck() throws Exception {
        String token = tokenFor(Role.FINANCE_MANAGER);
        mvc.perform(json(post("/api/invoices/999999/credit-note"), token, "{}"))
                .andExpect(status().isNotFound());
    }
}
