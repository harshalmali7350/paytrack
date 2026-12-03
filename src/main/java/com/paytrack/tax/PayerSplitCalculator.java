package com.paytrack.tax;

import org.springframework.stereotype.Component;
import java.math.BigDecimal;
import java.math.RoundingMode;

@Component
public class PayerSplitCalculator {

    private static final BigDecimal HUNDRED = new BigDecimal("100");

    public PayerSplit split(TaxResult line, BigDecimal insurerPct) {
        if (insurerPct.signum() < 0 || insurerPct.compareTo(HUNDRED) > 0) {
            throw new IllegalArgumentException("insurerPct must be between 0 and 100");
        }
        BigDecimal iTaxable = part(line.taxable(), insurerPct);
        BigDecimal iCgst = part(line.cgst(), insurerPct);
        BigDecimal iSgst = part(line.sgst(), insurerPct);
        BigDecimal iIgst = part(line.igst(), insurerPct);
        BigDecimal iTotal = iTaxable.add(iCgst).add(iSgst).add(iIgst);

        return new PayerSplit(
                iTaxable, iCgst, iSgst, iIgst, iTotal,
                line.taxable().subtract(iTaxable),
                line.cgst().subtract(iCgst),
                line.sgst().subtract(iSgst),
                line.igst().subtract(iIgst),
                line.lineTotal().subtract(iTotal));
    }

    private static BigDecimal part(BigDecimal amount, BigDecimal pct) {
        return amount.multiply(pct).divide(HUNDRED, 2, RoundingMode.HALF_UP);
    }
}

