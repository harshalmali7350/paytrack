package com.paytrack.recurring;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;

@Component
public class RecurringScheduler {

    private static final Logger log = LoggerFactory.getLogger(RecurringScheduler.class);

    private final RecurringService service;
    private final Clock clock;

    public RecurringScheduler(RecurringService service, Clock clock) {
        this.service = service;
        this.clock = clock;
    }

    @Scheduled(cron = "${paytrack.recurring.cron:0 30 2 * * *}", zone = "Asia/Kolkata")
    public void runDaily() {
        int n = service.runDue(LocalDate.now(clock));
        log.info("Recurring run finished, {} invoice(s) issued", n);
    }
}

