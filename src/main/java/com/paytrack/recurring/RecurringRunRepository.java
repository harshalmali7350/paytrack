package com.paytrack.recurring;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RecurringRunRepository extends JpaRepository<RecurringRun, Long> {

    boolean existsByTemplateIdAndPeriod(Long templateId, String period);
    
}

