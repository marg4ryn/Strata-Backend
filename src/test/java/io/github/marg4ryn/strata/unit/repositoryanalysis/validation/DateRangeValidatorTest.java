package io.github.marg4ryn.strata.unit.repositoryanalysis.validation;

import jakarta.validation.ConstraintValidatorContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import io.github.marg4ryn.strata.repositoryanalysis.validation.DateRangeValidator;
import io.github.marg4ryn.strata.repositoryanalysis.dto.AnalysisRequest;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DateRangeValidatorTest {

    private DateRangeValidator validator;

    @Mock
    private ConstraintValidatorContext context;

    @Mock
    private ConstraintValidatorContext.ConstraintViolationBuilder violationBuilder;

    @BeforeEach
    void setUp() {
        validator = new DateRangeValidator();

        lenient().when(context.buildConstraintViolationWithTemplate(anyString()))
                .thenReturn(violationBuilder);
        lenient().when(violationBuilder.addConstraintViolation())
                .thenReturn(context);
    }

    @Test
    void shouldReturnTrueWhenRequestIsNull() {
        boolean result = validator.isValid(null, context);

        assertTrue(result);
        verify(context, never()).disableDefaultConstraintViolation();
    }

    @Test
    void shouldReturnTrueWhenStartDateIsNull() {
        AnalysisRequest request =  new AnalysisRequest(
                "url",
                null,
                LocalDate.of(2024, 12, 31)
        );

        boolean result = validator.isValid(request, context);

        assertTrue(result);
        verify(context, never()).disableDefaultConstraintViolation();
    }

    @Test
    void shouldReturnTrueWhenEndDateIsNull() {
        AnalysisRequest request =
                new AnalysisRequest(
                        "url",
                        LocalDate.of(2024, 1, 1),
                        null
                );

        boolean result = validator.isValid(request, context);

        assertTrue(result);
        verify(context, never()).disableDefaultConstraintViolation();
    }

    @Test
    void shouldReturnTrueForValidDateRange() {
        AnalysisRequest request =
                new AnalysisRequest(
                        "url",
                        LocalDate.of(2020, 1, 1),
                        LocalDate.of(2024, 12, 31)
                );

        boolean result = validator.isValid(request, context);

        assertTrue(result);
        verify(context).disableDefaultConstraintViolation();
        verify(context, never()).buildConstraintViolationWithTemplate(anyString());
    }

    @Test
    void shouldReturnTrueWhenStartDateEqualsEndDate() {
        LocalDate sameDate = LocalDate.of(2024, 6, 15);
        AnalysisRequest request =
                new AnalysisRequest(
                        "url",
                        sameDate,
                        sameDate
                );

        boolean result = validator.isValid(request, context);

        assertTrue(result);
        verify(context).disableDefaultConstraintViolation();
        verify(context, never()).buildConstraintViolationWithTemplate(anyString());
    }

    @Test
    void shouldReturnTrueWhenStartDateIsExactlyMinDate() {
        AnalysisRequest request =
                new AnalysisRequest(
                        "url",
                        LocalDate.of(1970, 1, 1),
                        LocalDate.of(2024, 12, 31)
                );

        boolean result = validator.isValid(request, context);

        assertTrue(result);
        verify(context).disableDefaultConstraintViolation();
        verify(context, never()).buildConstraintViolationWithTemplate(anyString());
    }

    @Test
    void shouldReturnFalseWhenStartDateIsBeforeMinDate() {
        AnalysisRequest request =
                new AnalysisRequest(
                        "url",
                        LocalDate.of(1969, 12, 31),
                        LocalDate.of(2024, 12, 31)
                );

        boolean result = validator.isValid(request, context);

        assertFalse(result);
        verify(context).disableDefaultConstraintViolation();
        verify(context).buildConstraintViolationWithTemplate(
                "Start date cannot be before 1970-01-01"
        );
        verify(violationBuilder).addConstraintViolation();
    }

    @Test
    void shouldReturnFalseWhenStartDateIsAfterEndDate() {
        AnalysisRequest request =
                new AnalysisRequest(
                        "url",
                        LocalDate.of(2024, 12, 31),
                        LocalDate.of(2024, 1, 1)
                );

        boolean result = validator.isValid(request, context);

        assertFalse(result);
        verify(context).disableDefaultConstraintViolation();
        verify(context).buildConstraintViolationWithTemplate(
                "Invalid date range: start date must be before or equal to end date"
        );
        verify(violationBuilder).addConstraintViolation();
    }

    @Test
    void shouldReturnFalseWithMultipleViolations() {
        AnalysisRequest request =
                new AnalysisRequest(
                        "url",
                        LocalDate.of(1969, 12, 31),
                        LocalDate.of(1969, 6, 1)
                );

        boolean result = validator.isValid(request, context);

        assertFalse(result);
        verify(context).disableDefaultConstraintViolation();
        verify(context).buildConstraintViolationWithTemplate(
                "Start date cannot be before 1970-01-01"
        );
        verify(context).buildConstraintViolationWithTemplate(
                "Invalid date range: start date must be before or equal to end date"
        );
        verify(violationBuilder, times(2)).addConstraintViolation();
    }

    @Test
    void shouldReturnFalseWhenStartDateIsOneDayBeforeMinDate() {
        AnalysisRequest request =
                new AnalysisRequest(
                        "url",
                        LocalDate.of(1969, 12, 31),
                        LocalDate.of(2024, 12, 31)
                );

        boolean result = validator.isValid(request, context);

        assertFalse(result);
    }

    @Test
    void shouldReturnTrueWhenStartDateIsOneDayAfterMinDate() {
        AnalysisRequest request =
                new AnalysisRequest(
                        "url",
                        LocalDate.of(2000, 1, 2),
                        LocalDate.of(2024, 12, 31)
                );

        boolean result = validator.isValid(request, context);

        assertTrue(result);
    }

    @Test
    void shouldReturnFalseWhenStartDateIsOneDayAfterEndDate() {
        AnalysisRequest request =
                new AnalysisRequest(
                        "url",
                        LocalDate.of(2024, 6, 16),
                        LocalDate.of(2024, 6, 15)
                );

        boolean result = validator.isValid(request, context);

        assertFalse(result);
    }
}