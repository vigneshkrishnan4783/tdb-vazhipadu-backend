package com.tdb.vazhipadu.order.domain;

import com.tdb.vazhipadu.common.exception.BusinessRuleViolationException;
import java.util.regex.Pattern;

/**
 * Normalizes and validates devotee phone numbers so storage and search lookups use a consistent format.
 */
public final class PhoneNumberNormalizer {

    private static final Pattern VALID_PHONE = Pattern.compile("^\\+?[0-9]{10,15}$");

    private PhoneNumberNormalizer() {
    }

    public static String normalize(String rawPhone) {
        if (rawPhone == null || rawPhone.isBlank()) {
            throw new BusinessRuleViolationException("INVALID_PHONE_NUMBER", "Devotee phone number is required");
        }
        String compact = rawPhone.trim().replaceAll("[\\s()-]+", "");
        if (!VALID_PHONE.matcher(compact).matches()) {
            throw new BusinessRuleViolationException(
                    "INVALID_PHONE_NUMBER",
                    "Phone number must contain 10 to 15 digits with an optional leading '+'"
            );
        }
        return compact;
    }
}
