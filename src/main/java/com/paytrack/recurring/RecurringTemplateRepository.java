package com.paytrack.recurring;

import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface RecurringTemplateRepository extends JpaRepository<RecurringTemplate, Long> {


    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "-2"))
    @Query("select t from RecurringTemplate t where t.active = true "
            + "and t.nextRunDate <= :today order by t.id")
    List<RecurringTemplate> findDueForUpdate(@Param("today") LocalDate today);

    Optional<RecurringTemplate> findByIdAndTenantId(Long id, Long tenantId);

    @Query("select t.id from RecurringTemplate t where t.active = true "
            + "and t.nextRunDate <= :today order by t.id")
    List<Long> findDueIds(@Param("today") LocalDate today);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "-2"))
    @Query("select t from RecurringTemplate t where t.id = :id")
    Optional<RecurringTemplate> lockById(@Param("id") Long id);

}
