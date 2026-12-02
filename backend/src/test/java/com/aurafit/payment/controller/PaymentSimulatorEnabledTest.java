package com.aurafit.payment.controller;

import com.aurafit.business.payment.controller.PaymentSimulatorController;
import com.aurafit.business.payment.controller.SePayWebhookController;
import com.aurafit.business.payment.dto.request.SePayWebhookRequest;
import com.aurafit.business.payment.service.PaymentService;
import com.aurafit.business.user.repository.UserRepository;
import com.aurafit.common.exception.GlobalExceptionHandler;
import com.aurafit.config.SecurityConfig;
import com.aurafit.security.JwtAuthenticationFilter;
import com.aurafit.security.JwtTokenProvider;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * R-01: developers keep the local "Test Thanh Toán" button when they opt in explicitly.
 */
@WebMvcTest(PaymentSimulatorController.class)
@ContextConfiguration(classes = {
        SePayWebhookController.class,
        PaymentSimulatorController.class,
        GlobalExceptionHandler.class,
        SecurityConfig.class,
        JwtAuthenticationFilter.class
})
@TestPropertySource(properties = "app.dev.payment-simulator.enabled=true")
class PaymentSimulatorEnabledTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private PaymentService paymentService;

    @MockBean
    private JwtTokenProvider jwtTokenProvider;

    @MockBean
    private UserDetailsService userDetailsService;

    @MockBean
    private UserRepository userRepository;

    @Test
    void simulatorWorksWhenExplicitlyEnabled() throws Exception {
        mockMvc.perform(post("/api/public/payment/test-webhook")
                        .contentType(APPLICATION_JSON)
                        .content(PaymentWebhookEndpointsTest.WEBHOOK_BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        verify(paymentService).processTestWebhook(any(SePayWebhookRequest.class));
    }
}
