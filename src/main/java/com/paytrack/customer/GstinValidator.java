package com.paytrack.customer;

import java.util.regex.Pattern;

public final class GstinValidator {

    private static final String CHARS = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ";
    private static final Pattern FORMAT =
            Pattern.compile("^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z][1-9A-Z]Z[0-9A-Z]$");

    private GstinValidator() {}

    /** Valid GST state codes: 01 to 38, plus 97 and 99. */
    public static boolean isValidStateCode(String code) {
        if (code == null || !code.matches("[0-9]{2}")) {
            return false;
        }
        int n = Integer.parseInt(code);
        return (n >= 1 && n <= 38) || n == 97 || n == 99;
    }

    public static boolean isValid(String gstin) {
        if (gstin == null) {
            return false;
        }
        String g = gstin.trim().toUpperCase();
        if (!FORMAT.matcher(g).matches()) {
            return false;
        }
        if (!isValidStateCode(g.substring(0, 2))) {
            return false;
        }
        return checkChar(g.substring(0, 14)) == g.charAt(14);
    }

    public static String stateCode(String gstin) {
        return gstin.trim().substring(0, 2);
    }

    static char checkChar(String first14) {
        int sum = 0;
        for (int i = 0; i < 14; i++) {
            int value = CHARS.indexOf(first14.charAt(i));
            int product = value * (i % 2 == 0 ? 1 : 2);
            sum += product / 36 + product % 36;
        }
        return CHARS.charAt((36 - sum % 36) % 36);
    }
}
