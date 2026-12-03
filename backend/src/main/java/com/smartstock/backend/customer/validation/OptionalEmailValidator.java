package com.smartstock.backend.customer.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.util.regex.Pattern;

public class OptionalEmailValidator implements ConstraintValidator<OptionalEmail, String> {
    private static final Pattern EMAIL_PATTERN = Pattern.compile(
        "^[A-Za-z0-9.!#$%&'*+/=?^_`{|}~-]+@[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?(?:\\.[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?)+$"
    );

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        return isValidAddress(value);
    }

    public static boolean isValidAddress(String value) {
        return value == null || value.isBlank() || EMAIL_PATTERN.matcher(value.trim()).matches();
    }
}