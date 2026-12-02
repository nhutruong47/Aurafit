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
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * R-01: the payment simulator must not exist unless a developer explicitly opts in.
 * The real SePay webhook must stay reachable without a JWT.
 */
@WebMvcTest(SePayWebhookController.class)
@ContextConfiguration(classes = {
        SePayWebhookController.class,
        // Registered here on purpose: its @ConditionalOnProperty must keep it out of the context by default.
        PaymentSimulatorController.class,
        GlobalExceptionHandler.class,
        SecurityConfig.class,
        JwtAuthenticationFilter.class
})
class PaymentWebhookEndpointsTest {

    static final String WEBHOOK_BODY = """
            {"id": 987, "gateway": "BIDV", "transferType": "in", "transferAmount": 300000,
             "content": "ARF55", "accountNumber": "1234567890"}
            """;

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
    void paymentSimulatorIsNotExposedByDefault() throws Exception {
        mockMvc.perform(post("/api/public/payment/test-webhook")
                        .contentType(APPLICATION_JSON)
                        .content(WEBHOOK_BODY))
                .andExpect(status().isNotFound());

        verify(paymentService, never()).processTestWebhook(any());
    }

    @Test
    void realSePayWebhookStaysPublicAndForwardsTheApiKey() throws Exception {
        mockMvc.perform(post("/api/public/payment/sepay-webhooks")
                        .header("Authorization", "Apikey sepay-key")
                        .contentType(APPLICATION_JSON)
                        .content(WEBHOOK_BODY))
                .andExpect(status().isOk());

        verify(paymentService).processSePayWebhook(any(SePayWebhookRequest.class), eq("sepay-key"));
    }
}
