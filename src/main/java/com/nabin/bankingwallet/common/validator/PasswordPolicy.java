package com.nabin.bankingwallet.common.validator;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import org.springframework.stereotype.Component;

import java.util.regex.Pattern;

/**
 * Password policy validator.
 * Enforces strong password requirements:
 * - Minimum 8 characters
 * - At least one uppercase letter
 * - At least one lowercase letter
 * - At least one digit
 * - At least one special character
 */
@Component
public class PasswordPolicy {

    private static final int MIN_LENGTH = 8;
    private static final int MAX_LENGTH = 128;
    private static final Pattern UPPERCASE_PATTERN = Pattern.compile("[A-Z]");
    private static final Pattern LOWERCASE_PATTERN = Pattern.compile("[a-z]");
    private static final Pattern DIGIT_PATTERN = Pattern.compile("\\d");
    private static final Pattern SPECIAL_CHAR_PATTERN = Pattern.compile("[!@#$%^&*()_+\\-=\\[\\]{};':\"\\\\|,.<>/?]");

    /**
     * Validates a password against the policy.
     *
     * @param password the password to validate
     * @return null if valid, error message if invalid
     */
    public String validate(String password) {
        if (password == null || password.isEmpty()) {
            return "Password is required";
        }

        if (password.length() < MIN_LENGTH) {
            return "Password must be at least " + MIN_LENGTH + " characters long";
        }

        if (password.length() > MAX_LENGTH) {
            return "Password must not exceed " + MAX_LENGTH + " characters";
        }

        if (!UPPERCASE_PATTERN.matcher(password).find()) {
            return "Password must contain at least one uppercase letter";
        }

        if (!LOWERCASE_PATTERN.matcher(password).find()) {
            return "Password must contain at least one lowercase letter";
        }

        if (!DIGIT_PATTERN.matcher(password).find()) {
            return "Password must contain at least one digit";
        }

        if (!SPECIAL_CHAR_PATTERN.matcher(password).find()) {
            return "Password must contain at least one special character (!@#$%^&*()_+-=[]{};':\"\\|,.<>/?)";
        }

        return null; // Valid
    }

    /**
     * Checks if a password meets the policy requirements.
     *
     * @param password the password to check
     * @return true if valid, false otherwise
     */
    public boolean isValid(String password) {
        return validate(password) == null;
    }

    /**
     * Validates a password and throws an exception if invalid.
     *
     * @param password the password to validate
     * @throws IllegalArgumentException if the password is invalid
     */
    public void validateAndThrow(String password) {
        String error = validate(password);
        if (error != null) {
            throw new IllegalArgumentException("Invalid password: " + error);
        }
    }
}