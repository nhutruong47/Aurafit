package com.aurafit.order.controller;

import com.aurafit.business.order.controller.OrderController;
import com.aurafit.business.order.service.OrderService;
import com.aurafit.business.user.repository.UserRepository;
import com.aurafit.business.user.service.UserService;
import com.aurafit.common.exception.GlobalExceptionHandler;
import com.aurafit.common.exception.ResourceNotFoundException;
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

import java.time.LocalDate;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * R-16: the extend endpoint acts on behalf of the logged-in customer, never on an arbitrary order id alone.
 */
@WebMvcTest(OrderController.class)
@ContextConfiguration(classes = {
        OrderController.class,
        GlobalExceptionHandler.class,
        SecurityConfig.class,
        JwtAuthenticationFilter.class
})
class OrderControllerExtendTest {

    private static final LocalDate NEW_END_DATE = LocalDate.of(2026, 12, 24);

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private OrderService orderService;

    @MockBean
    private UserService userService;

    @MockBean
    private JwtTokenProvider jwtTokenProvider;

    @MockBean
    private UserDetailsService userDetailsService;

    @MockBean
    private UserRepository userRepository;

    @Test
    void anonymousUserCannotExtendAnOrder() throws Exception {
        mockMvc.perform(post("/api/orders/10/extend").param("newEndDate", NEW_END_DATE.toString()))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(orderService);
    }

    @Test
    void extensionIsRequestedOnBehalfOfTheLoggedInCustomer() throws Exception {
        when(userService.getUserIdByEmail("customer-b@aurafit.vn")).thenReturn(2L);
        when(orderService.extendRentalOrder(10L, 2L, NEW_END_DATE))
                .thenThrow(new ResourceNotFoundException("RentalOrder", "id", 10L));

        mockMvc.perform(post("/api/orders/10/extend")
                        .with(user("customer-b@aurafit.vn").roles("CUSTOMER"))
                        .param("newEndDate", NEW_END_DATE.toString()))
                .andExpect(status().isNotFound());

        verify(orderService).extendRentalOrder(eq(10L), eq(2L), eq(NEW_END_DATE));
    }

    @Test
    void ownerRequestReachesTheService() throws Exception {
        when(userService.getUserIdByEmail("customer-a@aurafit.vn")).thenReturn(1L);

        mockMvc.perform(post("/api/orders/10/extend")
                        .with(user("customer-a@aurafit.vn").roles("CUSTOMER"))
                        .param("newEndDate", NEW_END_DATE.toString()))
                .andExpect(status().isOk());

        verify(orderService).extendRentalOrder(eq(10L), eq(1L), any(LocalDate.class));
    }
}
