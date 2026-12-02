package com.aurafit.shipping.controller;

import com.aurafit.business.order.entity.RentalOrder;
import com.aurafit.business.order.enums.OrderStatus;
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

import java.util.Optional;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * R-08: only a caller holding the shared webhook token (GHN) may change shipping status.
 * A logged-in customer must not be able to cancel an order through this endpoint.
 */
@WebMvcTest(GhnWebhookController.class)
@ContextConfiguration(classes = {
        GhnWebhookController.class,
        GlobalExceptionHandler.class,
        SecurityConfig.class,
        JwtAuthenticationFilter.class
})
@TestPropertySource(properties = "ghn.webhook-token=" + GhnWebhookControllerSecurityTest.TOKEN)
class GhnWebhookControllerSecurityTest {

    static final String TOKEN = "ghn-webhook-token-for-tests";
    static final String WEBHOOK_URL = "/api/webhook/ghn";
    static final String CANCEL_EVENT = """
            {"OrderCode": "GHN123", "Status": "cancel"}
            """;
    static final String DELIVERED_EVENT = """
            {"OrderCode": "GHN123", "Status": "delivered"}
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private OrderService orderService;

    @MockBean
    private RentalOrderRepository rentalOrderRepository;

    @MockBean
    private JwtTokenProvider jwtTokenProvider;

    @MockBean
    private UserRepository userRepository;

    @MockBean
    private UserDetailsService userDetailsService;

    @Test
    void loggedInCustomerCannotForgeAShippingStatus() throws Exception {
        mockMvc.perform(post(WEBHOOK_URL)
                        .with(user("customer@aurafit.vn").roles("CUSTOMER"))
                        .contentType(APPLICATION_JSON)
                        .content(CANCEL_EVENT))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(rentalOrderRepository, orderService);
    }

    @Test
    void rejectsAWrongToken() throws Exception {
        mockMvc.perform(post(WEBHOOK_URL)
                        .header("X-Webhook-Token", "wrong-token")
                        .contentType(APPLICATION_JSON)
                        .content(CANCEL_EVENT))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(rentalOrderRepository, orderService);
    }

    @Test
    void acceptsGhnWithAValidHeaderTokenAndNoLogin() throws Exception {
        givenShippingOrder();

        mockMvc.perform(post(WEBHOOK_URL)
                        .header("X-Webhook-Token", TOKEN)
                        .contentType(APPLICATION_JSON)
                        .content(DELIVERED_EVENT))
                .andExpect(status().isOk());

        verify(orderService).markOrderRented(10L);
    }

    @Test
    void acceptsAValidTokenInTheQueryString() throws Exception {
        givenShippingOrder();

        mockMvc.perform(post(WEBHOOK_URL)
                        .param("token", TOKEN)
                        .contentType(APPLICATION_JSON)
                        .content(DELIVERED_EVENT))
                .andExpect(status().isOk());

        verify(orderService).markOrderRented(10L);
    }

    private void givenShippingOrder() {
        RentalOrder order = RentalOrder.builder().id(10L).status(OrderStatus.SHIPPING).build();
        when(rentalOrderRepository.findByGhnOrderCode("GHN123")).thenReturn(Optional.of(order));
    }
}
