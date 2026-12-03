package com.paytrack.tax;

import org.junit.jupiter.api.Test;
import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class PayerSplitCalculatorTest {

    private final TaxEngine engine = new TaxEngine();
    private final PayerSplitCalculator calc = new PayerSplitCalculator();

    private static BigDecimal d(String s) { return new BigDecimal(s); }

    // 10 x 100.00, 18%, same state: taxable 1000, CGST 90, SGST 90, total 1180. Insurer 60%.
    // insurer: 600 + 54 + 54 = 708.00 ; patient: 400 + 36 + 36 = 472.00 ; sum 1180.00
    @Test
    void sixtyFortySplit() {
        TaxResult r = engine.calculateLine(d("10"), d("100.00"), d("0"), d("18"), "27", "27");
        PayerSplit s = calc.split(r, d("60"));
        assertEquals(d("600.00"), s.insurerTaxable());
        assertEquals(d("54.00"), s.insurerCgst());
        assertEquals(d("54.00"), s.insurerSgst());
        assertEquals(d("708.00"), s.insurerTotal());
        assertEquals(d("400.00"), s.patientTaxable());
        assertEquals(d("36.00"), s.patientCgst());
        assertEquals(d("36.00"), s.patientSgst());
        assertEquals(d("472.00"), s.patientTotal());
    }

    // Odd-paisa case: taxable 89.99, CGST 2.25, SGST 2.25, total 94.49. Insurer 50%.
    // insurer taxable 44.995 -> 45.00 ; patient 44.99
    // insurer cgst/sgst 1.125 -> 1.13 each ; patient 1.12 each
    // insurer total 47.26 ; patient total 47.23 ; sum 94.49 (no paisa lost)
    @Test
    void oddPaisaStillAddsUp() {
        TaxResult r = engine.calculateLine(d("3"), d("33.33"), d("10"), d("5"), "27", "27");
        PayerSplit s = calc.split(r, d("50"));
        assertEquals(d("45.00"), s.insurerTaxable());
        assertEquals(d("44.99"), s.patientTaxable());
        assertEquals(d("1.13"), s.insurerCgst());
        assertEquals(d("1.12"), s.patientCgst());
        assertEquals(d("47.26"), s.insurerTotal());
        assertEquals(d("47.23"), s.patientTotal());
        assertEquals(r.lineTotal(), s.insurerTotal().add(s.patientTotal()));
    }

    // Inter-state: IGST is split too. 5 x 250.00, 12%: IGST 150, total 1400. Insurer 100%.
    @Test
    void fullInsurerInterState() {
        TaxResult r = engine.calculateLine(d("5"), d("250.00"), d("0"), d("12"), "27", "29");
        PayerSplit s = calc.split(r, d("100"));
        assertEquals(d("150.00"), s.insurerIgst());
        assertEquals(d("1400.00"), s.insurerTotal());
        assertEquals(d("0.00"), s.patientTotal());
    }

    @Test
    void invalidPercentageRejected() {
        TaxResult r = engine.calculateLine(d("1"), d("100.00"), d("0"), d("18"), "27", "27");
        assertThrows(IllegalArgumentException.class, () -> calc.split(r, d("101")));
        assertThrows(IllegalArgumentException.class, () -> calc.split(r, d("-1")));
    }
}

