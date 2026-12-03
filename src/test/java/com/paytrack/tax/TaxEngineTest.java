package com.paytrack.tax;

import org.junit.jupiter.api.Test;
import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TaxEngineTest {

    private final TaxEngine engine = new TaxEngine();

    private static BigDecimal d(String s) { return new BigDecimal(s); }

    // Invoice 1: same state (27 -> 27), 10 x 100.00, no discount, 18%
    // taxable 1000.00, tax 180.00, CGST 90.00, SGST 90.00, total 1180.00
    @Test
    void intraState() {
        TaxResult r = engine.calculateLine(d("10"), d("100.00"), d("0"), d("18"), "27", "27");
        assertEquals(d("1000.00"), r.taxable());
        assertEquals(d("90.00"), r.cgst());
        assertEquals(d("90.00"), r.sgst());
        assertEquals(d("0.00"), r.igst());
        assertEquals(d("1180.00"), r.lineTotal());
    }

    // Invoice 2: different state (27 -> 29), 5 x 250.00, no discount, 12%
    // taxable 1250.00, tax 150.00, IGST 150.00, total 1400.00
    @Test
    void interState() {
        TaxResult r = engine.calculateLine(d("5"), d("250.00"), d("0"), d("12"), "27", "29");
        assertEquals(d("1250.00"), r.taxable());
        assertEquals(d("0.00"), r.cgst());
        assertEquals(d("0.00"), r.sgst());
        assertEquals(d("150.00"), r.igst());
        assertEquals(d("1400.00"), r.lineTotal());
    }

    // Invoice 3: same state, 3 x 33.33, 10% discount, 5% tax
    // gross 99.99, discount 10.00 (9.999 -> 10.00), taxable 89.99
    // tax 89.99 x 5% = 4.4995 -> 4.50, CGST 2.25, SGST 2.25, total 94.49
    @Test
    void discountAndRounding() {
        TaxResult r = engine.calculateLine(d("3"), d("33.33"), d("10"), d("5"), "27", "27");
        assertEquals(d("89.99"), r.taxable());
        assertEquals(d("2.25"), r.cgst());
        assertEquals(d("2.25"), r.sgst());
        assertEquals(d("94.49"), r.lineTotal());
    }
}