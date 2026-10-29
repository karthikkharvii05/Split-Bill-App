package com.smartbillapp.service;

import com.smartbillapp.dto.RegisterRequest;
import com.smartbillapp.dto.UserSummaryDTO;
import com.smartbillapp.exception.ResourceNotFoundException;
import com.smartbillapp.model.OtpToken;
import com.smartbillapp.model.User;
import com.smartbillapp.repository.OtpTokenRepository;
import com.smartbillapp.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;

@Service
public class UserService {

    private static final Logger logger = LoggerFactory.getLogger(UserService.class);

    private final UserRepository userRepository;
    private final OtpTokenRepository otpTokenRepository;
    private final EmailService emailService;
    private final PasswordEncoder passwordEncoder;
    private final SecureRandom random = new SecureRandom();

    public UserService(UserRepository userRepository,
            OtpTokenRepository otpTokenRepository,
            EmailService emailService,
            PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.otpTokenRepository = otpTokenRepository;
        this.emailService = emailService;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * Generates an OTP, saves it to the database, then dispatches the email
     * asynchronously. The HTTP response returns immediately after the DB save
     * — SMTP latency can never cause a 503 error to the frontend.
     */
    @Transactional
    public void sendRegistrationOtp(String email) {
        String cleanEmail = email.toLowerCase().trim();

        if (cleanEmail.isEmpty() || !cleanEmail.matches("^[A-Za-z0-9+_.-]+@(.+)$")) {
            throw new IllegalArgumentException("Invalid email address format: " + cleanEmail);
        }

        if (userRepository.existsByEmail(cleanEmail)) {
            throw new IllegalArgumentException("Email is already registered! Please sign in instead.");
        }

        String otp = generateOtpCode();
        OtpToken token = new OtpToken(cleanEmail, otp, OtpToken.TokenType.VERIFICATION, 5);
        otpTokenRepository.save(token);
        logger.info("OTP saved to DB for email: {} — dispatching email asynchronously.", cleanEmail);

        // @Async — runs in a background thread; never blocks this request
        emailService.sendOtpEmail(
                cleanEmail,
                otp,
                "Smart Bill — Verify Your Email",
                "Email Verification Code",
                "Thank you for registering with Smart Bill! Use the 6-digit code below to verify your email and complete your account setup.");
    }

    @Transactional
    public UserSummaryDTO registerUserWithOtp(RegisterRequest request, String otpCode) {
        String cleanEmail = request.getEmail().toLowerCase().trim();
        if (userRepository.existsByEmail(cleanEmail)) {
            throw new IllegalArgumentException("Email is already registered!");
        }

        verifyOtp(cleanEmail, otpCode, OtpToken.TokenType.VERIFICATION);

        User user = new User(
                cleanEmail,
                passwordEncoder.encode(request.getPassword()),
                request.getFullName().trim());

        User savedUser = userRepository.save(user);
        return new UserSummaryDTO(savedUser.getId(), savedUser.getEmail(), savedUser.getFullName());
    }

    @Transactional
    public UserSummaryDTO registerUser(RegisterRequest request) {
        String cleanEmail = request.getEmail().toLowerCase().trim();
        if (userRepository.existsByEmail(cleanEmail)) {
            throw new IllegalArgumentException("Email is already registered!");
        }

        User user = new User(
                cleanEmail,
                passwordEncoder.encode(request.getPassword()),
                request.getFullName().trim());

        User savedUser = userRepository.save(user);
        return new UserSummaryDTO(savedUser.getId(), savedUser.getEmail(), savedUser.getFullName());
    }

    /**
     * Sends a password reset OTP. Saves OTP to DB, emails asynchronously.
     */
    @Transactional
    public void sendForgotPasswordOtp(String email) {
        String cleanEmail = email.toLowerCase().trim();

        if (cleanEmail.isEmpty() || !cleanEmail.matches("^[A-Za-z0-9+_.-]+@(.+)$")) {
            throw new IllegalArgumentException("Invalid email address format: " + cleanEmail);
        }

        User user = userRepository.findByEmail(cleanEmail)
                .orElseThrow(() -> new ResourceNotFoundException("No account found with email: " + cleanEmail));

        String otp = generateOtpCode();
        OtpToken token = new OtpToken(cleanEmail, otp, OtpToken.TokenType.PASSWORD_RESET, 5);
        otpTokenRepository.save(token);
        logger.info("Password reset OTP saved for: {} — dispatching email asynchronously.", cleanEmail);

        emailService.sendOtpEmail(
                cleanEmail,
                otp,
                "Smart Bill — Password Reset Request",
                "Reset Your Password",
                "We received a request to reset the password for " + user.getFullName()
                        + ". Use the 6-digit code below to proceed. If you did not request this, you can safely ignore this email.");
    }

    @Transactional
    public void resetPassword(String email, String otpCode, String newPassword) {
        String cleanEmail = email.toLowerCase().trim();
        if (newPassword == null || newPassword.length() < 8) {
            throw new IllegalArgumentException("Password must be at least 8 characters.");
        }

        verifyOtp(cleanEmail, otpCode, OtpToken.TokenType.PASSWORD_RESET);

        User user = userRepository.findByEmail(cleanEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + cleanEmail));

        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);
    }

    /**
     * Resends an OTP (VERIFICATION or PASSWORD_RESET). Async email dispatch.
     */
    @Transactional
    public void resendOtp(String email, OtpToken.TokenType tokenType) {
        String cleanEmail = email.toLowerCase().trim();

        if (cleanEmail.isEmpty() || !cleanEmail.matches("^[A-Za-z0-9+_.-]+@(.+)$")) {
            throw new IllegalArgumentException("Invalid email address format: " + cleanEmail);
        }

        String otp = generateOtpCode();
        OtpToken token = new OtpToken(cleanEmail, otp, tokenType, 5);
        otpTokenRepository.save(token);
        logger.info("Resend OTP saved for: {} type: {} — dispatching email asynchronously.", cleanEmail, tokenType);

        String subject = tokenType == OtpToken.TokenType.VERIFICATION
                ? "Smart Bill — Resent Verification Code"
                : "Smart Bill — Resent Password Reset Code";
        String title = tokenType == OtpToken.TokenType.VERIFICATION
                ? "Email Verification Code"
                : "Reset Your Password";
        String desc = "Your new 6-digit code is below. It expires in 5 minutes.";

        emailService.sendOtpEmail(cleanEmail, otp, subject, title, desc);
    }

    @Transactional
    public void verifyOtp(String email, String otpCode, OtpToken.TokenType tokenType) {
        String cleanEmail = email.toLowerCase().trim();
        OtpToken token = otpTokenRepository
                .findTopByEmailAndTokenTypeAndVerifiedFalseOrderByCreatedAtDesc(cleanEmail, tokenType)
                .orElseThrow(
                        () -> new IllegalArgumentException("Invalid or expired OTP code. Please request a new code."));

        if (token.isExpired()) {
            throw new IllegalArgumentException("OTP code has expired! Please click Resend Code.");
        }

        if (!token.getOtpCode().equals(otpCode.trim())) {
            throw new IllegalArgumentException("Incorrect OTP code. Please check your email and try again.");
        }

        token.setVerified(true);
        otpTokenRepository.save(token);
    }

    @Transactional(readOnly = true)
    public UserSummaryDTO getUserSummaryByEmail(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with email: " + email));
        return new UserSummaryDTO(user.getId(), user.getEmail(), user.getFullName());
    }

    private String generateOtpCode() {
        int code = 100000 + random.nextInt(900000);
        return String.valueOf(code);
    }
}