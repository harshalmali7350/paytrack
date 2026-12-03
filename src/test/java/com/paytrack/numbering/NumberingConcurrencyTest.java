package com.paytrack.numbering;

import com.paytrack.tenant.Tenant;
import com.paytrack.tenant.TenantRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
@ActiveProfiles("test")
class NumberingConcurrencyTest {

    @Autowired NumberingService numbering;
    @Autowired TenantRepository tenants;
    @Autowired InvoiceSeriesRepository seriesRepo;
    @Autowired PlatformTransactionManager txManager;

    @Test
    void twentyParallelIssuesGetTwentyConsecutiveNumbers() throws Exception {
        Tenant t = new Tenant();
        t.setName("Test Tenant " + System.nanoTime());
        t.setStateCode("27");
        t = tenants.save(t);
        final Long tenantId = t.getId();

        InvoiceSeries s = new InvoiceSeries();
        s.setTenantId(tenantId);
        s.setSeriesCode("INV");
        s.setFinancialYear("2026-27");
        s.setPrefix("MS/");
        seriesRepo.save(s);

        int n = 20;
        ExecutorService pool = Executors.newFixedThreadPool(n);
        CountDownLatch ready = new CountDownLatch(n);
        CountDownLatch start = new CountDownLatch(1);
        TransactionTemplate tx = new TransactionTemplate(txManager);

        List<Future<Long>> futures = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            futures.add(pool.submit(() -> {
                ready.countDown();
                start.await();
                return tx.execute(status ->
                        numbering.next(tenantId, "INV", "2026-27").number());
            }));
        }

        ready.await();
        start.countDown();

        List<Long> numbers = new ArrayList<>();
        for (Future<Long> f : futures) {
            numbers.add(f.get(60, TimeUnit.SECONDS));
        }
        pool.shutdown();

        Collections.sort(numbers);
        List<Long> expected = new ArrayList<>();
        for (long i = 1; i <= n; i++) expected.add(i);

        assertEquals(expected, numbers, "numbers must be exactly 1..20, no gaps, no duplicates");
    }
}
