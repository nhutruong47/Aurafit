package com.aurafit.business.auth.service.impl;

import com.aurafit.business.auth.entity.OtpVerification;
import com.aurafit.business.auth.service.OtpService;
import com.aurafit.common.exception.BadRequestException;
import com.aurafit.business.auth.repository.OtpVerificationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;

@Service
public class OtpServiceImpl implements OtpService {

    private static final int OTP_TTL_MINUTES = 5;
    private static final int OTP_LENGTH = 6;
    private static final int MAX_FAILED_ATTEMPTS = 5;

    private final OtpVerificationRepository repository;
    private final SecureRandom random = new SecureRandom();

    public OtpServiceImpl(OtpVerificationRepository repository) {
        this.repository = repository;
    }

    /**
     * Generates a new OTP and (over)writes the verification record for the
     * given email. Registration data is persisted alongside the OTP so Step 2
     * only needs to verify the code.
     */
    @Transactional
    public void store(String email, String fullName, String phone, String passwordHash, String purpose) {
        LocalDateTime now = LocalDateTime.now();
        OtpVerification entry = repository.findByEmail(email).orElseGet(OtpVerification::new);

        if (entry.getId() != null && entry.getExpiresAt() != null) {
            LocalDateTime createdTime = entry.getExpiresAt().minusMinutes(OTP_TTL_MINUTES);
            if (now.isBefore(createdTime.plusMinutes(1))) {
                throw new BadRequestException("Bạn thao tác quá nhanh. Vui lòng đợi 1 phút trước khi yêu cầu gửi lại mã OTP.");
            }
        }

        String code = generateOtp();

        entry.setEmail(email);
        entry.setOtpCode(code);
        entry.setExpiresAt(now.plusMinutes(OTP_TTL_MINUTES));
        entry.setFullName(fullName);
        entry.setPhone(phone);
        entry.setPasswordHash(passwordHash);
        entry.setPurpose(purpose);
        entry.setFailedAttempts(0);
        repository.save(entry);
    }

    /**
     * Retrieves the stored OTP record for the given email and purpose.
     */
    public OtpVerification getValidEntry(String email, String purpose) {
        OtpVerification entry = repository.findByEmail(email)
                .orElseThrow(() -> new BadRequestException("Bạn chưa yêu cầu mã xác thực OTP. Vui lòng yêu cầu lại."));
        if (entry.isExpired()) {
            repository.deleteByEmail(email);
            throw new BadRequestException("Mã xác thực OTP đã hết hạn. Vui lòng yêu cầu gửi lại mã mới.");
        }
        if (!purpose.equals(entry.getPurpose())) {
            throw new BadRequestException("Mã xác thực OTP không hợp lệ cho thao tác này. Vui lòng yêu cầu lại.");
        }
        return entry;
    }

    /**
     * Verifies that the supplied code matches the stored entry.
     * Enforces a maximum failed-attempt limit and invalidates the OTP once exceeded.
     */
    @Transactional(noRollbackFor = BadRequestException.class)
    public void verify(String email, String inputCode, String purpose) {
        OtpVerification entry = getValidEntry(email, purpose);
        if (!entry.getOtpCode().equals(inputCode)) {
            int attempts = entry.getFailedAttempts() + 1;
            if (attempts >= MAX_FAILED_ATTEMPTS) {
                repository.deleteByEmail(email);
                throw new BadRequestException("Bạn đã nhập sai mã OTP quá 5 lần. Vui lòng yêu cầu gửi lại mã mới.");
            }
            entry.setFailedAttempts(attempts);
            repository.save(entry);
            throw new BadRequestException("Mã xác thực OTP không chính xác. Vui lòng thử lại.");
        }
    }

    /**
     * Removes the OTP record after successful verification.
     */
    @Transactional
    public void remove(String email) {
        repository.deleteByEmail(email);
    }

    private String generateOtp() {
        int bound = (int) Math.pow(10, OTP_LENGTH - 1);  // 100_000
        return String.valueOf(bound + random.nextInt(bound * 9)); // 100000 – 999999
    }
}
