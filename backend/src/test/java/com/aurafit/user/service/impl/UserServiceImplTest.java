package com.aurafit.user.service.impl;

import com.aurafit.business.auth.dto.response.AuthResponseDTO;
import com.aurafit.business.user.dto.request.StaffCreateRequest;
import com.aurafit.business.user.dto.response.StaffAccountResponseDTO;
import com.aurafit.business.user.entity.User;
import com.aurafit.business.user.enums.Role;
import com.aurafit.business.user.enums.UserStatus;
import com.aurafit.business.user.service.impl.UserServiceImpl;
import com.aurafit.common.exception.BadRequestException;
import com.aurafit.common.exception.UnauthorizedException;
import com.aurafit.business.user.repository.UserRepository;
import com.aurafit.security.CustomUserDetailsService;
import com.aurafit.security.JwtTokenProvider;
import io.jsonwebtoken.MalformedJwtException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.when;

import java.util.Optional;

@ExtendWith(MockitoExtension.class)
class UserServiceImplTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtTokenProvider jwtTokenProvider;

    @Mock
    private CustomUserDetailsService customUserDetailsService;

    @InjectMocks
    private UserServiceImpl userService;

    @Test
    void createStaffAccount_shouldPersistStaffWithTemporaryPassword() {
        when(userRepository.existsByEmail("staff@aurafit.com")).thenReturn(false);
        when(passwordEncoder.encode("Temp@12345")).thenReturn("encoded-hash");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        StaffCreateRequest request = new StaffCreateRequest(
                "Staff Test",
                "staff@aurafit.com",
                "0909000000",
                UserStatus.ACTIVE,
                "Temp@12345"
        );

        StaffAccountResponseDTO response = userService.createStaffAccount(request);

        assertEquals(Role.STAFF, response.role());
        assertEquals(UserStatus.ACTIVE, response.status());
        verify(userRepository).save(argThat(user ->
                user.getRole() == Role.STAFF &&
                user.getStatus() == UserStatus.ACTIVE &&
                "encoded-hash".equals(user.getPasswordHash())
        ));
    }

    @Test
    void logout_shouldIncrementTokenVersionToRevokeRefreshTokens() {
        User user = new User();
        user.setId(9L);
        user.setEmail("customer@aurafit.com");
        user.setTokenVersion(2);

        when(jwtTokenProvider.extractUsername("refresh-token")).thenReturn("customer@aurafit.com");
        when(userRepository.findByEmail("customer@aurafit.com")).thenReturn(Optional.of(user));

        userService.logout("refresh-token");

        assertEquals(3, user.getTokenVersion());
        verify(userRepository).save(user);
    }

    @Test
    void updateUserStatus_shouldBlockCustomer() {
        User customer = new User();
        customer.setId(12L);
        customer.setEmail("customer@aurafit.com");
        customer.setRole(Role.CUSTOMER);
        customer.setStatus(UserStatus.ACTIVE);

        when(userRepository.findById(12L)).thenReturn(Optional.of(customer));
        when(userRepository.save(customer)).thenReturn(customer);

        var response = userService.updateUserStatus(12L, UserStatus.BLOCKED);

        assertEquals(UserStatus.BLOCKED, response.status());
        verify(userRepository).save(customer);
    }

    @Test
    void updateUserStatus_shouldRejectAdminAccount() {
        User admin = new User();
        admin.setId(1L);
        admin.setRole(Role.ADMIN);
        admin.setStatus(UserStatus.ACTIVE);

        when(userRepository.findById(1L)).thenReturn(Optional.of(admin));

        assertThrows(BadRequestException.class, () -> userService.updateUserStatus(1L, UserStatus.BLOCKED));
        verify(userRepository, never()).save(admin);
    }

    @Test
    void refresh_rejectsBlankTokenWithUnauthorized() {
        assertThrows(UnauthorizedException.class, () -> userService.refresh(""));
        assertThrows(UnauthorizedException.class, () -> userService.refresh(null));
    }

    @Test
    void refresh_mapsMalformedJwtToUnauthorizedInsteadOf500() {
        when(jwtTokenProvider.extractUsername("bad.jwt")).thenThrow(new MalformedJwtException("corrupt"));

        assertThrows(UnauthorizedException.class, () -> userService.refresh("bad.jwt"));
    }

    @Test
    void refresh_rejectsAccessTokenUsedAsRefreshToken() {
        UserDetails details = org.springframework.security.core.userdetails.User
                .withUsername("user@aurafit.com").password("x").roles("CUSTOMER").build();
        when(jwtTokenProvider.extractUsername("access-token")).thenReturn("user@aurafit.com");
        when(jwtTokenProvider.extractTokenType("access-token")).thenReturn("ACCESS");
        when(jwtTokenProvider.extractTokenVersion("access-token")).thenReturn(1);
        when(customUserDetailsService.loadUserByUsername("user@aurafit.com")).thenReturn(details);

        assertThrows(UnauthorizedException.class, () -> userService.refresh("access-token"));
    }

    @Test
    void refresh_rejectsRevokedTokenVersion() {
        UserDetails details = org.springframework.security.core.userdetails.User
                .withUsername("user@aurafit.com").password("x").roles("CUSTOMER").build();
        User user = new User();
        user.setId(5L);
        user.setEmail("user@aurafit.com");
        user.setRole(Role.CUSTOMER);
        user.setStatus(UserStatus.ACTIVE);
        user.setTokenVersion(3);

        when(jwtTokenProvider.extractUsername("old-refresh")).thenReturn("user@aurafit.com");
        when(jwtTokenProvider.extractTokenType("old-refresh")).thenReturn("REFRESH");
        when(jwtTokenProvider.extractTokenVersion("old-refresh")).thenReturn(2);
        when(customUserDetailsService.loadUserByUsername("user@aurafit.com")).thenReturn(details);
        when(jwtTokenProvider.validateToken("old-refresh", details)).thenReturn(true);
        when(userRepository.findByEmail("user@aurafit.com")).thenReturn(Optional.of(user));

        assertThrows(UnauthorizedException.class, () -> userService.refresh("old-refresh"));
    }

    @Test
    void refresh_issuesNewTokensWhenValid() {
        UserDetails details = org.springframework.security.core.userdetails.User
                .withUsername("user@aurafit.com").password("x").roles("CUSTOMER").build();
        User user = new User();
        user.setId(5L);
        user.setFullName("Test User");
        user.setEmail("user@aurafit.com");
        user.setRole(Role.CUSTOMER);
        user.setStatus(UserStatus.ACTIVE);
        user.setTokenVersion(2);

        when(jwtTokenProvider.extractUsername("valid-refresh")).thenReturn("user@aurafit.com");
        when(jwtTokenProvider.extractTokenType("valid-refresh")).thenReturn("REFRESH");
        when(jwtTokenProvider.extractTokenVersion("valid-refresh")).thenReturn(2);
        when(customUserDetailsService.loadUserByUsername("user@aurafit.com")).thenReturn(details);
        when(jwtTokenProvider.validateToken("valid-refresh", details)).thenReturn(true);
        when(userRepository.findByEmail("user@aurafit.com")).thenReturn(Optional.of(user));
        when(jwtTokenProvider.generateToken("user@aurafit.com", 5L, "CUSTOMER", 2)).thenReturn("new-access");
        when(jwtTokenProvider.generateRefreshToken("user@aurafit.com", 5L, "CUSTOMER", 2)).thenReturn("new-refresh");

        AuthResponseDTO response = userService.refresh("valid-refresh");

        assertEquals("new-access", response.accessToken());
        assertEquals("new-refresh", response.refreshToken());
    }
}
