package com.smartbillapp.service;

import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Service
public class EmailService {

    private static final Logger logger = LoggerFactory.getLogger(EmailService.class);
    private final JavaMailSender mailSender;

    public EmailService(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    /**
     * Sends an OTP email asynchronously so it never blocks the HTTP request thread.
     * If sending fails, the error is logged and the OTP remains in the DB so the
     * user can click "Resend Code" without re-entering their details.
     */
    @Async
    public void sendOtpEmail(String toEmail, String otpCode, String subject, String title, String description) {
        // Validate inputs
        if (toEmail == null || toEmail.isBlank()) {
            logger.error("sendOtpEmail called with null/empty email — skipping send.");
            return;
        }
        if (!toEmail.matches("^[A-Za-z0-9+_.-]+@(.+)$")) {
            logger.error("sendOtpEmail called with invalid email format: {} — skipping send.", toEmail);
            return;
        }

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");

            helper.setFrom("kkharvi246@gmail.com", "Smart Bill App");
            helper.setTo(toEmail);
            helper.setSubject(subject);

            logger.info("Sending OTP email to: {} | Subject: {}", toEmail, subject);

            String htmlBody = """
                    <!DOCTYPE html>
                    <html>
                    <head>
                        <style>
                            body { font-family: 'Segoe UI', Arial, sans-serif; background-color: #F4F6F9; color: #1e293b; margin: 0; padding: 20px; }
                            .card { max-width: 480px; margin: 0 auto; background: #ffffff; border-radius: 12px; padding: 32px; border: 1px solid #E2E8F0; box-shadow: 0 2px 8px rgba(0,0,0,0.06); }
                            .logo { font-size: 22px; font-weight: 700; color: #0B2545; text-align: center; margin-bottom: 20px; letter-spacing: -0.5px; }
                            .title { font-size: 18px; font-weight: 600; color: #0B2545; text-align: center; margin-bottom: 8px; }
                            .desc { font-size: 14px; color: #64748B; text-align: center; margin-bottom: 24px; line-height: 1.6; }
                            .otp-box { font-size: 34px; font-weight: 800; letter-spacing: 10px; color: #059669; background: #F0FDF4; padding: 18px; border-radius: 8px; text-align: center; border: 1px dashed #059669; margin-bottom: 24px; font-variant-numeric: tabular-nums; }
                            .note { font-size: 12px; color: #64748B; text-align: center; margin-bottom: 20px; }
                            .footer { font-size: 11px; color: #94a3b8; text-align: center; border-top: 1px solid #E2E8F0; padding-top: 16px; }
                        </style>
                    </head>
                    <body>
                        <div class="card">
                            <div class="logo">&#x1F4B8; Smart Bill</div>
                            <div class="title">%s</div>
                            <div class="desc">%s</div>
                            <div class="otp-box">%s</div>
                            <div class="note">This code is valid for <strong>5 minutes</strong>. Do not share it with anyone.</div>
                            <div class="footer">&copy; Smart Bill App &mdash; Expense Sharing Made Simple</div>
                        </div>
                    </body>
                    </html>
                    """.formatted(title, description, otpCode);

            helper.setText(htmlBody, true);
            mailSender.send(message);
            logger.info("✅ OTP email sent successfully to: {} | Subject: {}", toEmail, subject);

        } catch (Exception e) {
            logger.error("❌ Failed to send OTP email to {}: {} ({})", toEmail, e.getMessage(), e.getClass().getSimpleName());
            logger.warn("Possible causes:");
            logger.warn("  1. Gmail App Password is incorrect or has been revoked");
            logger.warn("  2. 2-Step Verification is not enabled on the Gmail account");
            logger.warn("  3. Network/firewall is blocking outbound SMTP on port 587");
            logger.warn("  4. SMTP connection timed out");
            logger.info("=== FALLBACK — OTP for {} is: {} ===", toEmail, otpCode);
        }
    }

    /**
     * Sends a plain HTML email (used for trip closure notifications, etc.).
     * Also runs asynchronously to avoid blocking the request.
     */
    @Async
    public void sendHtmlEmail(String toEmail, String subject, String htmlBody) {
        if (toEmail == null || toEmail.isBlank()) {
            logger.error("sendHtmlEmail called with null/empty email — skipping.");
            return;
        }
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom("kkharvi246@gmail.com", "Smart Bill App");
            helper.setTo(toEmail);
            helper.setSubject(subject);
            helper.setText(htmlBody, true);
            mailSender.send(message);
            logger.info("✅ HTML email sent to: {} | Subject: {}", toEmail, subject);
        } catch (Exception e) {
            logger.error("❌ Failed to send HTML email to {}: {}", toEmail, e.getMessage());
        }
    }
}
