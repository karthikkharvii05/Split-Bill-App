package com.smartbillapp.controller;

import com.smartbillapp.dto.RegisterRequest;
import com.smartbillapp.model.OtpToken;
import com.smartbillapp.security.CustomUserDetails;
import com.smartbillapp.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserService userService;

    public AuthController(UserService userService) {
        this.userService = userService;
    }

    /**
     * Returns the currently authenticated user's info.
     */
    @GetMapping("/me")
    public ResponseEntity<?> getCurrentUser(@AuthenticationPrincipal CustomUserDetails userDetails) {
        if (userDetails == null) {
            return ResponseEntity.status(401).body(Map.of("error", "Not authenticated"));
        }
        return ResponseEntity.ok(Map.of(
                "id", userDetails.getId(),
                "name", userDetails.getUser().getFullName(),
                "email", userDetails.getUsername()));
    }

    /**
     * Send OTP for Registration.
     */
    @PostMapping("/send-otp")
    public ResponseEntity<?> sendOtp(@RequestBody Map<String, String> body) {
        try {
            String email = body.get("email");
            if (email == null || email.isBlank()) {
                return ResponseEntity.badRequest().body(Map.of("error", "Email is required"));
            }

            // Validate email format
            if (!email.matches("^[A-Za-z0-9+_.-]+@(.+)$")) {
                return ResponseEntity.badRequest().body(Map.of("error", "Invalid email address format"));
            }

            userService.sendRegistrationOtp(email);
            return ResponseEntity.ok(Map.of(
                    "message", "Verification code sent successfully to " + email,
                    "email", email));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
        } catch (RuntimeException ex) {
            // Email sending failed
            return ResponseEntity.status(503).body(Map.of(
                    "error",
                    "Could not send verification code to your email. Please check that the email address is correct and try again. If the problem persists, please contact support.",
                    "details", ex.getMessage()));
        } catch (Exception ex) {
            return ResponseEntity.internalServerError()
                    .body(Map.of("error", "Failed to send verification code: " + ex.getMessage()));
        }
    }

    /**
     * Register a new user with OTP code.
     */
    @PostMapping("/register-with-otp")
    public ResponseEntity<?> registerWithOtp(@RequestBody Map<String, String> body) {
        try {
            String fullName = body.get("fullName");
            String email = body.get("email");
            String password = body.get("password");
            String otpCode = body.get("otpCode");

            if (fullName == null || email == null || password == null || otpCode == null) {
                return ResponseEntity.badRequest().body(Map.of("error", "All fields including OTP code are required."));
            }

            RegisterRequest request = new RegisterRequest();
            request.setFullName(fullName);
            request.setEmail(email);
            request.setPassword(password);

            userService.registerUserWithOtp(request, otpCode);
            return ResponseEntity.ok(Map.of("message", "Registration successful! Please sign in."));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
        } catch (Exception ex) {
            return ResponseEntity.internalServerError()
                    .body(Map.of("error", "Registration failed. " + ex.getMessage()));
        }
    }

    /**
     * Standard register endpoint (backward compatible).
     */
    @PostMapping("/register")
    public ResponseEntity<?> register(@Valid @RequestBody RegisterRequest request) {
        try {
            userService.registerUser(request);
            return ResponseEntity.ok(Map.of("message", "Registration successful! Please sign in."));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
        } catch (Exception ex) {
            return ResponseEntity.internalServerError().body(Map.of("error", "Registration failed. Please try again."));
        }
    }

    /**
     * Resend OTP code.
     */
    @PostMapping("/resend-otp")
    public ResponseEntity<?> resendOtp(@RequestBody Map<String, String> body) {
        try {
            String email = body.get("email");
            String typeStr = body.getOrDefault("type", "VERIFICATION");
            OtpToken.TokenType tokenType = OtpToken.TokenType.valueOf(typeStr.toUpperCase());

            if (email == null || email.isBlank()) {
                return ResponseEntity.badRequest().body(Map.of("error", "Email is required"));
            }

            userService.resendOtp(email, tokenType);
            return ResponseEntity.ok(Map.of(
                    "message", "A new verification code has been sent to " + email,
                    "email", email));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
        } catch (RuntimeException ex) {
            // Email sending failed
            return ResponseEntity.status(503).body(Map.of(
                    "error", "Could not resend the verification code. Please check your email address and try again.",
                    "details", ex.getMessage()));
        } catch (Exception ex) {
            return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
        }
    }

    /**
     * Forgot password — Send reset OTP code.
     */
    @PostMapping("/forgot-password")
    public ResponseEntity<?> forgotPassword(@RequestBody Map<String, String> body) {
        try {
            String email = body.get("email");
            if (email == null || email.isBlank()) {
                return ResponseEntity.badRequest().body(Map.of("error", "Email address is required."));
            }

            userService.sendForgotPasswordOtp(email);
            return ResponseEntity.ok(Map.of(
                    "message", "Password reset code sent to your email.",
                    "email", email));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
        } catch (RuntimeException ex) {
            // Email sending failed
            return ResponseEntity.status(503).body(Map.of(
                    "error", "Could not send password reset code. Please verify your email address and try again.",
                    "details", ex.getMessage()));
        } catch (Exception ex) {
            return ResponseEntity.internalServerError()
                    .body(Map.of("error", "Failed to send reset code: " + ex.getMessage()));
        }
    }

    /**
     * Reset password using OTP code.
     */
    @PostMapping("/reset-password")
    public ResponseEntity<?> resetPassword(@RequestBody Map<String, String> body) {
        try {
            String email = body.get("email");
            String otpCode = body.get("otpCode");
            String newPassword = body.get("newPassword");

            if (email == null || otpCode == null || newPassword == null) {
                return ResponseEntity.badRequest()
                        .body(Map.of("error", "Email, OTP code, and new password are required."));
            }

            userService.resetPassword(email, otpCode, newPassword);
            return ResponseEntity
                    .ok(Map.of("message", "Password reset successful! You can now sign in with your new password."));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
        } catch (Exception ex) {
            return ResponseEntity.internalServerError()
                    .body(Map.of("error", "Failed to reset password: " + ex.getMessage()));
        }
    }
}