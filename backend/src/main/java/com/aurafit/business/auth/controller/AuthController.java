package com.aurafit.business.auth.controller;

import com.aurafit.business.auth.dto.request.AuthRequest;
import com.aurafit.business.auth.dto.request.ForgotPasswordRequest;
import com.aurafit.business.auth.dto.request.OtpRequestDTO;
import com.aurafit.business.auth.dto.request.RegisterRequest;
import com.aurafit.business.auth.dto.request.ResetPasswordRequest;
import com.aurafit.business.auth.dto.request.VerifyOtpRequestDTO;
import com.aurafit.common.dto.response.ApiResponse;
import com.aurafit.business.auth.dto.response.AuthResponseDTO;
import com.aurafit.business.auth.dto.response.OtpSentResponse;
import com.aurafit.common.exception.UnauthorizedException;
import com.aurafit.business.auth.service.AuthService;
import com.aurafit.business.user.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "Authentication", description = "Registration, login, OTP, and session management")
public class AuthController {

    private static final Duration REFRESH_COOKIE_MAX_AGE = Duration.ofDays(7);

    private final AuthService authService;
    private final UserService userService;

    @Value("${app.auth.cookie-secure:false}")
    private boolean cookieSecure;

    public AuthController(AuthService authService, UserService userService) {
        this.authService = authService;
        this.userService = userService;
    }

    // ── Registration ─────────────────────────────────────────────────────

    @PostMapping("/register")
    @Operation(summary = "Register a new customer account",
            description = "Gmail addresses require OTP verification first. Other emails are registered directly.")
    public ResponseEntity<ApiResponse<?>> register(@Valid @RequestBody RegisterRequest request) {
        boolean isGmail = request.getEmail() != null
                && request.getEmail().toLowerCase().endsWith("@gmail.com");

        if (isGmail) {
            OtpSentResponse result = authService.requestOtp(
                    new OtpRequestDTO(
                            request.getEmail(),
                            request.getFullName(),
                            request.getPhone(),
                            request.getPassword()));
            return ResponseEntity.ok(ApiResponse.success(
                    "Email Gmail can xac thuc OTP. Ma xac thuc da duoc gui.", result));
        }

        userService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Đăng ký tài khoản thành công.", HttpStatus.CREATED));
    }

    // ── OTP Flow ─────────────────────────────────────────────────────────

    /**
     * Step 1 — Request OTP.
     * POST /api/auth/register/request-otp
     */
    @PostMapping("/register/request-otp")
    @Operation(summary = "Request an OTP code for Gmail registration")
    public ResponseEntity<ApiResponse<OtpSentResponse>> requestOtp(
            @Valid @RequestBody OtpRequestDTO request) {

        OtpSentResponse result = authService.requestOtp(request);
        return ResponseEntity.ok(ApiResponse.success("Gửi mã xác thực OTP thành công.", result));
    }

    /**
     * Step 2 — Verify OTP & Register.
     * POST /api/auth/register/verify-otp
     */
    @PostMapping("/register/verify-otp")
    @Operation(summary = "Verify OTP and complete registration")
    public ResponseEntity<ApiResponse<AuthResponseDTO>> verifyOtp(
            @Valid @RequestBody VerifyOtpRequestDTO request) {

        AuthResponseDTO result = authService.verifyOtpAndRegister(request);
        ResponseCookie cookie = buildRefreshCookie(result.refreshToken());
        return ResponseEntity.status(HttpStatus.CREATED)
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(ApiResponse.success("Đăng ký tài khoản thành công!", result));
    }

    // ── Login & Session ──────────────────────────────────────────────────

    @PostMapping("/login")
    @Operation(summary = "Login",
            description = "Returns access token in body and writes refresh token to HttpOnly cookie")
    public ResponseEntity<ApiResponse<AuthResponseDTO>> login(@Valid @RequestBody AuthRequest request) {
        AuthResponseDTO authResponse = userService.login(request);
        ResponseCookie cookie = buildRefreshCookie(authResponse.refreshToken());
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(ApiResponse.success("Đăng nhập thành công.", authResponse));
    }

    @PostMapping("/refresh")
    @Operation(summary = "Refresh access token",
            description = "Reads refresh token from HttpOnly cookie and issues a new access token")
    public ResponseEntity<ApiResponse<AuthResponseDTO>> refresh(HttpServletRequest request) {
        String refreshToken = extractRefreshTokenFromCookies(request);
        AuthResponseDTO authResponse = userService.refresh(refreshToken);
        ResponseCookie cookie = buildRefreshCookie(authResponse.refreshToken());
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(ApiResponse.success("Cập nhật phiên đăng nhập thành công.", authResponse));
    }

    @PostMapping("/logout")
    @Operation(summary = "Logout",
            description = "Invalidates the refresh token and clears the HttpOnly cookie")
    public ResponseEntity<ApiResponse<Void>> logout(HttpServletRequest request) {
        userService.logout(readRefreshTokenFromCookies(request));

        ResponseCookie cookie = ResponseCookie.from("refreshToken", "")
                .httpOnly(true)
                .secure(cookieSecure)
                .path("/")
                .maxAge(Duration.ZERO)
                .sameSite("Strict")
                .build();
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(ApiResponse.success("Đăng xuất thành công.", HttpStatus.OK));
    }

    @PostMapping("/password/request-otp")
    @Operation(summary = "Request a password-reset OTP")
    public ResponseEntity<ApiResponse<OtpSentResponse>> requestPasswordResetOtp(
            @Valid @RequestBody ForgotPasswordRequest request) {
        OtpSentResponse result = authService.requestPasswordResetOtp(request.email());
        return ResponseEntity.ok(ApiResponse.success(
                "Nếu email tồn tại, mã xác thực đã được gửi.", result));
    }

    @PostMapping("/password/reset")
    @Operation(summary = "Reset the password with an OTP")
    public ResponseEntity<ApiResponse<Void>> resetPassword(
            @Valid @RequestBody ResetPasswordRequest request) {
        authService.resetPassword(request.email(), request.otpCode(), request.newPassword());
        return ResponseEntity.ok(ApiResponse.success(
                "Đặt lại mật khẩu thành công. Vui lòng đăng nhập lại.", HttpStatus.OK));
    }

    // ── Private helpers ──────────────────────────────────────────────────

    private ResponseCookie buildRefreshCookie(String refreshToken) {
        return ResponseCookie.from("refreshToken", refreshToken)
                .httpOnly(true)
                .secure(cookieSecure)   // true in production via REFRESH_COOKIE_SECURE
                .path("/")
                .maxAge(REFRESH_COOKIE_MAX_AGE)
                .sameSite("Strict")
                .build();
    }

    private String extractRefreshTokenFromCookies(HttpServletRequest request) {
        String refreshToken = readRefreshTokenFromCookies(request);
        if (refreshToken == null) {
            throw new UnauthorizedException("Phiên làm việc đã hết hạn, vui lòng đăng nhập lại.");
        }
        return refreshToken;
    }

    private String readRefreshTokenFromCookies(HttpServletRequest request) {
        if (request == null) {
            return null;
        }
        Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            for (Cookie cookie : cookies) {
                if ("refreshToken".equals(cookie.getName())) {
                    return cookie.getValue();
                }
            }
        }
        return null;
    }
}
