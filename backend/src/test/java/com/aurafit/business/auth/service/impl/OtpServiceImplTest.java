package com.aurafit.business.auth.service.impl;

import com.aurafit.business.auth.entity.OtpVerification;
import com.aurafit.business.auth.repository.OtpVerificationRepository;
import com.aurafit.common.exception.BadRequestException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OtpServiceImplTest {

    @Mock
    private OtpVerificationRepository repository;

    private OtpServiceImpl otpService;

    @BeforeEach
    void setUp() {
        otpService = new OtpServiceImpl(repository);
    }

    @Test
    void verify_incrementsFailedAttemptsAndDeletesOnFifthFailure() {
        OtpVerification entry = OtpVerification.builder()
                .id(1L)
                .email("user@gmail.com")
                .otpCode("123456")
                .purpose("REGISTRATION")
                .expiresAt(LocalDateTime.now().plusMinutes(5))
                .failedAttempts(0)
                .build();

        when(repository.findByEmail("user@gmail.com")).thenReturn(Optional.of(entry));

        for (int i = 1; i <= 4; i++) {
            assertThrows(BadRequestException.class,
                    () -> otpService.verify("user@gmail.com", "000000", "REGISTRATION"));
            assertEquals(i, entry.getFailedAttempts());
        }
        verify(repository, never()).deleteByEmail("user@gmail.com");

        assertThrows(BadRequestException.class,
                () -> otpService.verify("user@gmail.com", "000000", "REGISTRATION"));
        verify(repository).deleteByEmail("user@gmail.com");
    }

    @Test
    void verify_succeedsWithMatchingCode() {
        OtpVerification entry = OtpVerification.builder()
                .id(1L)
                .email("user@gmail.com")
                .otpCode("654321")
                .purpose("PASSWORD_RESET")
                .expiresAt(LocalDateTime.now().plusMinutes(5))
                .failedAttempts(2)
                .build();

        when(repository.findByEmail("user@gmail.com")).thenReturn(Optional.of(entry));

        otpService.verify("user@gmail.com", "654321", "PASSWORD_RESET");
        verify(repository, never()).deleteByEmail(any());
    }

    @Test
    void verify_rejectsExpiredOtpAndDeletesEntry() {
        OtpVerification expired = OtpVerification.builder()
                .id(2L)
                .email("expired@gmail.com")
                .otpCode("111111")
                .purpose("REGISTRATION")
                .expiresAt(LocalDateTime.now().minusSeconds(1))
                .build();

        when(repository.findByEmail("expired@gmail.com")).thenReturn(Optional.of(expired));

        assertThrows(BadRequestException.class,
                () -> otpService.verify("expired@gmail.com", "111111", "REGISTRATION"));
        verify(repository).deleteByEmail("expired@gmail.com");
    }

    @Test
    void verify_rejectsMismatchedPurpose() {
        OtpVerification entry = OtpVerification.builder()
                .id(3L)
                .email("user@gmail.com")
                .otpCode("222222")
                .purpose("REGISTRATION")
                .expiresAt(LocalDateTime.now().plusMinutes(4))
                .build();

        when(repository.findByEmail("user@gmail.com")).thenReturn(Optional.of(entry));

        assertThrows(BadRequestException.class,
                () -> otpService.verify("user@gmail.com", "222222", "PASSWORD_RESET"));
    }

    @Test
    void store_enforcesOneMinuteResendCooldown() {
        OtpVerification recent = OtpVerification.builder()
                .id(4L)
                .email("fast@gmail.com")
                .otpCode("333333")
                .purpose("REGISTRATION")
                // Created 20s ago => expires in 4m40s => within 1m cooldown window
                .expiresAt(LocalDateTime.now().plusMinutes(4).plusSeconds(40))
                .build();

        when(repository.findByEmail("fast@gmail.com")).thenReturn(Optional.of(recent));

        assertThrows(BadRequestException.class,
                () -> otpService.store("fast@gmail.com", "Name", "0900000000", "hash", "REGISTRATION"));
        verify(repository, never()).save(any());
    }
}
