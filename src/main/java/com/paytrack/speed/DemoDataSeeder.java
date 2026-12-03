package com.paytrack.seed;

import com.paytrack.customer.Customer;
import com.paytrack.customer.CustomerRepository;
import com.paytrack.numbering.InvoiceSeries;
import com.paytrack.numbering.InvoiceSeriesRepository;
import com.paytrack.tenant.Tenant;
import com.paytrack.tenant.TenantRepository;
import com.paytrack.user.AppUser;
import com.paytrack.user.AppUserRepository;
import com.paytrack.user.Role;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;

/** Creates a demo tenant, owner login, invoice series and two customers. Runs only when switched on. */
@Component
@ConditionalOnProperty(name = "paytrack.seed.enabled", havingValue = "true")
public class DemoDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);
    private static final String TENANT_NAME = "Meridian Supplies";
    private static final String OWNER_EMAIL = "owner@meridian.test";

    private final TenantRepository tenants;
    private final AppUserRepository users;
    private final InvoiceSeriesRepository series;
    private final CustomerRepository customers;
    private final PasswordEncoder encoder;
    private final Clock clock;
    private final String password;

    public DemoDataSeeder(TenantRepository tenants, AppUserRepository users,
                          InvoiceSeriesRepository series, CustomerRepository customers,
                          PasswordEncoder encoder, Clock clock,
                          @Value("${paytrack.seed.password:}") String password) {
        this.tenants = tenants;
        this.users = users;
        this.series = series;
        this.customers = customers;
        this.encoder = encoder;
        this.clock = clock;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (password == null || password.length() < 8) {
            log.warn("Demo seed skipped: set paytrack.seed.password (at least 8 characters)");
            return;
        }
        Tenant tenant = tenants.findFirstByName(TENANT_NAME).orElseGet(() -> {
            Tenant t = new Tenant();
            t.setName(TENANT_NAME);
            t.setGstin("27AAPFU0939F1ZV");
            t.setStateCode("27");
            return tenants.save(t);
        });
        Long tenantId = tenant.getId();

        if (users.findByTenantIdAndEmail(tenantId, OWNER_EMAIL).isEmpty()) {
            AppUser u = new AppUser();
            u.setTenantId(tenantId);
            u.setEmail(OWNER_EMAIL);
            u.setPasswordHash(encoder.encode(password));
            u.setRole(Role.OWNER);
            users.save(u);
        }

        int fyStart = financialYearStart(LocalDate.now(clock));
        for (int start : new int[]{fyStart, fyStart + 1}) {
            String fy = String.format("%d-%02d", start, (start + 1) % 100);
            addSeries(tenantId, "INV", "MS/", fy);
            addSeries(tenantId, "CN", "CN/", fy);
        }

        if (customers.findByTenantId(tenantId).isEmpty()) {
            addCustomer(tenantId, "Acme Traders (Maharashtra)", "27", 30, "100000.00");
            addCustomer(tenantId, "Bharat Stores (Karnataka)", "29", 45, "250000.00");
        }
        log.info("Demo data ready. Login with tenantId={} and email={}", tenantId, OWNER_EMAIL);
    }

    private static int financialYearStart(LocalDate d) {
        return d.getMonthValue() >= 4 ? d.getYear() : d.getYear() - 1;
    }

    private void addSeries(Long tenantId, String code, String prefix, String fy) {
        if (series.existsByTenantIdAndSeriesCodeAndFinancialYear(tenantId, code, fy)) {
            return;
        }
        InvoiceSeries s = new InvoiceSeries();
        s.setTenantId(tenantId);
        s.setSeriesCode(code);
        s.setPrefix(prefix);
        s.setFinancialYear(fy);
        series.save(s);
    }

    private void addCustomer(Long tenantId, String name, String state, int terms, String limit) {
        Customer c = new Customer();
        c.setTenantId(tenantId);
        c.setName(name);
        c.setBillingAddress("1 Market Road");
        c.setShippingAddress("Warehouse 5, Industrial Area");
        c.setShippingStateCode(state);
        c.setPaymentTermsDays(terms);
        c.setCreditLimit(new BigDecimal(limit));
        customers.save(c);
    }
}