package com.nabin.bankingwallet.common.validator;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import org.springframework.stereotype.Component;

@Component
public class PasswordValidator implements ConstraintValidator<ValidPassword, String> {

    private final PasswordPolicy passwordPolicy;

    public PasswordValidator(PasswordPolicy passwordPolicy) {
        this.passwordPolicy = passwordPolicy;
    }

    @Override
    public boolean isValid(String password, ConstraintValidatorContext context) {
        String errorMessage = passwordPolicy.validate(password);
        if (errorMessage == null) {
            return true;
        }

        context.disableDefaultConstraintViolation();
        context
                .buildConstraintViolationWithTemplate(errorMessage)
                .addConstraintViolation();

        return false;
    }
}