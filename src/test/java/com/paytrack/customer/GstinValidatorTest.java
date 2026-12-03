package com.paytrack.customer;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GstinValidatorTest {

    // checksum worked by hand: weighted sum 221, 221 % 36 = 5, (36 - 5) = 31 -> 'V'
    private static final String VALID = "27AAPFU0939F1ZV";

    @Test
    void validGstinAccepted() {
        assertTrue(GstinValidator.isValid(VALID));
        assertEquals("27", GstinValidator.stateCode(VALID));
    }

    @Test
    void lowercaseAndSpacesAreTolerated() {
        assertTrue(GstinValidator.isValid("  27aapfu0939f1zv "));
    }

    @Test
    void wrongChecksumRejected() {
        assertFalse(GstinValidator.isValid("27AAPFU0939F1ZW"));
    }

    @Test
    void wrongFormatRejected() {
        assertFalse(GstinValidator.isValid(null));
        assertFalse(GstinValidator.isValid(""));
        assertFalse(GstinValidator.isValid("27AAPFU0939F1Z"));     // 14 chars
        assertFalse(GstinValidator.isValid("27AAPFU0939F1XV"));    // 14th char must be Z
        assertFalse(GstinValidator.isValid("AAAAPFU0939F1ZV"));    // state code not digits
    }

    @Test
    void unknownStateCodeRejected() {
        assertFalse(GstinValidator.isValid("00AAPFU0939F1ZV"));
        assertTrue(GstinValidator.isValidStateCode("27"));
        assertTrue(GstinValidator.isValidStateCode("99"));
        assertFalse(GstinValidator.isValidStateCode("50"));
        assertFalse(GstinValidator.isValidStateCode("7"));
    }
}
