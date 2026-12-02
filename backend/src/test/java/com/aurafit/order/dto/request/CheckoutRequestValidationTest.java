package com.aurafit.order.dto.request;

import com.aurafit.business.order.dto.request.CheckoutItemRequest;
import com.aurafit.business.order.dto.request.CheckoutRequest;
import com.aurafit.business.order.enums.DeliveryMethod;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * R-17: the client must not be able to lower the order total with a negative shipping fee.
 */
class CheckoutRequestValidationTest {

    private static ValidatorFactory validatorFactory;
    private static Validator validator;

    @BeforeAll
    static void createValidator() {
        validatorFactory = Validation.buildDefaultValidatorFactory();
        validator = validatorFactory.getValidator();
    }

    @AfterAll
    static void closeValidator() {
        validatorFactory.close();
    }

    @Test
    void rejectsANegativeShippingFee() {
        Set<ConstraintViolation<CheckoutRequest>> violations = validator.validate(request(new BigDecimal("-50000")));

        assertThat(violations)
                .extracting(violation -> violation.getPropertyPath().toString())
                .contains("shippingFee");
    }

    @Test
    void acceptsZeroPositiveOrMissingShippingFee() {
        for (BigDecimal shippingFee : Arrays.asList(BigDecimal.ZERO, new BigDecimal("32000"), null)) {
            assertThat(validator.validate(request(shippingFee)))
                    .extracting(violation -> violation.getPropertyPath().toString())
                    .doesNotContain("shippingFee");
        }
    }

    private static CheckoutRequest request(BigDecimal shippingFee) {
        LocalDate start = LocalDate.now().plusDays(3);
        return new CheckoutRequest(
                "Khách AuraFit",
                "0900000000",
                "12 Lê Lợi, Quận 1",
                1452,
                "20314",
                DeliveryMethod.GHN_DELIVERY,
                shippingFee,
                List.of(new CheckoutItemRequest("AF-AD-01", 1, start, start.plusDays(2)))
        );
    }
}
