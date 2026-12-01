package com.campusflow.erp.util;

import com.campusflow.erp.exception.BusinessValidationException;

import java.util.regex.Pattern;

public final class PhoneValidationUtils {

    public static final String INDIAN_MOBILE_REGEX = "^[6-9]\\d{9}$";
    public static final String INDIAN_MOBILE_OPTIONAL_REGEX = "^$|^[6-9]\\d{9}$";
    public static final String INDIAN_MOBILE_MESSAGE =
            "must be a valid 10-digit Indian mobile number starting with 6, 7, 8, or 9 (maximum 10 digits).";

    private static final Pattern INDIAN_MOBILE_PATTERN = Pattern.compile(INDIAN_MOBILE_REGEX);

    private PhoneValidationUtils() {
    }

    /**
     * Validates an optional phone field as a 10-digit Indian mobile number starting with 6-9.
     */
    public static String validateOptionalIndianPhone(String rawPhone, String fieldLabel) {
        if (rawPhone == null || rawPhone.isBlank()) {
            return null;
        }
        String cleaned = rawPhone.trim();
        if (!INDIAN_MOBILE_PATTERN.matcher(cleaned).matches()) {
            throw new BusinessValidationException(fieldLabel + " " + INDIAN_MOBILE_MESSAGE);
        }
        return cleaned;
    }
}
