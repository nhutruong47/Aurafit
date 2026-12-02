package com.aurafit.shipping.controller;

import com.aurafit.business.order.repository.RentalOrderRepository;
import com.aurafit.business.order.service.OrderService;
import com.aurafit.business.shipping.controller.GhnWebhookController;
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

import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * R-08: until operations configure GHN_WEBHOOK_TOKEN, the webhook rejects every caller (fail-closed).
 */
@WebMvcTest(GhnWebhookController.class)
@ContextConfiguration(classes = {
        GhnWebhookController.class,
        GlobalExceptionHandler.class,
        SecurityConfig.class,
        JwtAuthenticationFilter.class
})
@TestPropertySource(properties = "ghn.webhook-token=")
class GhnWebhookTokenNotConfiguredTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private OrderService orderService;

    @MockBean
    private RentalOrderRepository rentalOrderRepository;

    @MockBean
    private JwtTokenProvider jwtTokenProvider;

    @MockBean
    private UserDetailsService userDetailsService;

    @MockBean
    private UserRepository userRepository;

    @Test
    void rejectsAnonymousCallerWithEmptyToken() throws Exception {
        mockMvc.perform(post(GhnWebhookControllerSecurityTest.WEBHOOK_URL)
                        .header("X-Webhook-Token", "")
                        .contentType(APPLICATION_JSON)
                        .content(GhnWebhookControllerSecurityTest.DELIVERED_EVENT))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(rentalOrderRepository, orderService);
    }

    @Test
    void rejectsLoggedInCustomer() throws Exception {
        mockMvc.perform(post(GhnWebhookControllerSecurityTest.WEBHOOK_URL)
                        .with(user("customer@aurafit.vn").roles("CUSTOMER"))
                        .header("X-Webhook-Token", "guess")
                        .contentType(APPLICATION_JSON)
                        .content(GhnWebhookControllerSecurityTest.CANCEL_EVENT))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(rentalOrderRepository, orderService);
    }
}
