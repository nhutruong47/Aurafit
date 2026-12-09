package com.aurafit.business.auth.controller;

import org.junit.jupiter.api.Test;
import org.springframework.web.bind.annotation.PostMapping;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Registration must always go through the OTP flow so every account proves it owns its email.
 * A direct {@code POST /api/auth/register} once created accounts for non-Gmail addresses with no
 * verification at all; this test keeps that endpoint from coming back.
 */
class AuthControllerRegistrationTest {

    @Test
    void registrationIsOnlyExposedThroughTheOtpFlow() {
        List<String> registerPaths = Arrays.stream(AuthController.class.getDeclaredMethods())
                .map(method -> method.getAnnotation(PostMapping.class))
                .filter(mapping -> mapping != null)
                .flatMap(mapping -> Arrays.stream(paths(mapping)))
                .filter(path -> path.startsWith("/register"))
                .toList();

        assertThat(registerPaths)
                .containsExactlyInAnyOrder("/register/request-otp", "/register/verify-otp");
    }

    @Test
    void controllerHasNoDirectRegisterHandler() {
        assertThat(Arrays.stream(AuthController.class.getDeclaredMethods()).map(Method::getName))
                .doesNotContain("register");
    }

    private static String[] paths(PostMapping mapping) {
        return mapping.value().length > 0 ? mapping.value() : mapping.path();
    }
}
