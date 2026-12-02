package com.aurafit.business.auth.controller;

import com.aurafit.business.auth.dto.request.VerifyOtpRequestDTO;
import com.aurafit.business.auth.dto.response.AuthResponseDTO;
import com.aurafit.business.auth.service.AuthService;
import com.aurafit.business.user.service.UserService;
import com.aurafit.common.exception.UnauthorizedException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuthControllerLogoutTest {

    @Test
    void logoutInvalidatesTheRefreshTokenAndExpiresTheCookie() {
        UserService userService = mock(UserService.class);
        AuthController controller = new AuthController(mock(AuthService.class), userService);

        var response = controller.logout(null);

        verify(userService).logout(null);
        String setCookie = response.getHeaders().getFirst(HttpHeaders.SET_COOKIE);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(setCookie)
                .contains("refreshToken=")
                .contains("Max-Age=0")
                .contains("Path=/")
                .contains("HttpOnly")
                .contains("SameSite=Strict");
    }

    @Test
    void verifyOtpSetsHttpOnlyRefreshCookie() {
        AuthService authService = mock(AuthService.class);
        UserService userService = mock(UserService.class);
        AuthController controller = new AuthController(authService, userService);

        VerifyOtpRequestDTO request = new VerifyOtpRequestDTO("user@gmail.com", "123456");
        AuthResponseDTO authResponse = new AuthResponseDTO("access-jwt", "refresh-jwt", null);
        when(authService.verifyOtpAndRegister(request)).thenReturn(authResponse);

        var response = controller.verifyOtp(request);

        String setCookie = response.getHeaders().getFirst(HttpHeaders.SET_COOKIE);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(setCookie)
                .contains("refreshToken=refresh-jwt")
                .contains("HttpOnly")
                .contains("SameSite=Strict")
                .contains("Path=/");
    }

    @Test
    void refreshRejectsRequestWithoutRefreshCookie() {
        AuthController controller = new AuthController(mock(AuthService.class), mock(UserService.class));
        MockHttpServletRequest request = new MockHttpServletRequest();

        assertThrows(UnauthorizedException.class, () -> controller.refresh(request));
    }
}
