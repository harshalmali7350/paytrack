package com.paytrack.recurring;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "recurring_run")
@Getter
@Setter
public class RecurringRun {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", nullable = false, updatable = false)
    private Long tenantId;

    @Column(name = "template_id", nullable = false)
    private Long templateId;

    @Column(nullable = false, length = 7)
    private String period;

    @Column(name = "invoice_id", nullable = false)
    private Long invoiceId;
}

