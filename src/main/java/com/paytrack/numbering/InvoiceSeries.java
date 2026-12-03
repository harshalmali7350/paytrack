package com.paytrack.numbering;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "invoice_series")
@Getter
@Setter
public class InvoiceSeries {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", nullable = false, updatable = false)
    private Long tenantId;

    @Column(name = "series_code", nullable = false, length = 10)
    private String seriesCode;

    @Column(name = "financial_year", nullable = false, length = 9)
    private String financialYear;

    @Column(nullable = false, length = 20)
    private String prefix;

    @Column(name = "next_number", nullable = false)
    private Long nextNumber = 1L;
}
