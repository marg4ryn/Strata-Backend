package io.github.marg4ryn.strata.repositoryanalysis.validation;

import io.github.marg4ryn.strata.repositoryanalysis.dto.AnalysisRequest;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.time.LocalDate;

public class DateRangeValidator implements ConstraintValidator<ValidDateRange, AnalysisRequest> {

    private static final LocalDate MIN_START_DATE = LocalDate.of(1970, 1, 1);

    @Override
    public boolean isValid(AnalysisRequest request, ConstraintValidatorContext context) {
        if (request == null || request.startDate() == null || request.endDate() == null) {
            return true;
        }

        boolean isValid = true;
        context.disableDefaultConstraintViolation();

        if (request.startDate().isBefore(MIN_START_DATE)) {
            context.buildConstraintViolationWithTemplate("Start date cannot be before 1970-01-01")
                    .addConstraintViolation();
            isValid = false;
        }

        if (request.startDate().isAfter(request.endDate())) {
            context.buildConstraintViolationWithTemplate("Invalid date range: start date must be before or equal to end date")
                    .addConstraintViolation();
            isValid = false;
        }

        return isValid;
    }
}