package com.paytrack.tax;

import org.springframework.stereotype.Component;
import java.math.BigDecimal;
import java.math.RoundingMode;

@Component
public class TaxEngine {

    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final BigDecimal TWO = new BigDecimal("2");

    public TaxResult calculateLine(BigDecimal quantity, BigDecimal unitPrice,
                                   BigDecimal discountPct, BigDecimal taxRatePct,
                                   String tenantStateCode, String placeOfSupplyStateCode) {

        BigDecimal gross = quantity.multiply(unitPrice);
        BigDecimal discount = gross.multiply(discountPct).divide(HUNDRED, 2, RoundingMode.HALF_UP);
        BigDecimal taxable = gross.setScale(2, RoundingMode.HALF_UP).subtract(discount);

        BigDecimal tax = taxable.multiply(taxRatePct).divide(HUNDRED, 2, RoundingMode.HALF_UP);

        BigDecimal cgst = BigDecimal.ZERO.setScale(2);
        BigDecimal sgst = BigDecimal.ZERO.setScale(2);
        BigDecimal igst = BigDecimal.ZERO.setScale(2);

        if (tenantStateCode.equals(placeOfSupplyStateCode)) {
            cgst = tax.divide(TWO, 2, RoundingMode.HALF_UP);
            sgst = tax.subtract(cgst);
        } else {
            igst = tax;
        }

        BigDecimal lineTotal = taxable.add(cgst).add(sgst).add(igst);
        return new TaxResult(taxable, cgst, sgst, igst, lineTotal);
    }
}

