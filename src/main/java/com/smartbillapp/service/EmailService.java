package com.smartbillapp.service;

import com.smartbillapp.config.MailConfig;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Service
public class EmailService {

    private static final Logger logger = LoggerFactory.getLogger(EmailService.class);

    private final JavaMailSender primaryMailSender;
    private final MailConfig mailConfig;

    @Value("${spring.mail.username:kkharvi246@gmail.com}")
    private String senderEmail;

    @Value("${spring.mail.port:465}")
    private int primaryPort;

    public EmailService(JavaMailSender primaryMailSender, MailConfig mailConfig) {
        this.primaryMailSender = primaryMailSender;
        this.mailConfig = mailConfig;
    }

    /**
     * Sends an OTP email in real time directly to the user's email inbox.
     * Uses SSL (port 465) with automatic fallback to STARTTLS (port 587)
     * if the network blocks or filters the primary port.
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

        String fromAddress = (senderEmail != null && !senderEmail.isBlank()) ? senderEmail.trim() : "kkharvi246@gmail.com";

        // Plain text version for maximum spam-filter deliverability
        String plainText = title + "\n\n"
                + description + "\n\n"
                + "Your Verification Code: " + otpCode + "\n\n"
                + "This code is valid for 5 minutes. Do not share it with anyone.\n\n"
                + "— Smart Bill App (Expense Sharing Made Simple)";

        // Rich HTML version
        String htmlBody = buildOtpHtmlBody(title, description, otpCode);

        // Attempt 1: Try with primary mail sender (Port 465 SSL)
        boolean sent = trySendEmail(primaryMailSender, fromAddress, toEmail, subject, plainText, htmlBody);

        // Attempt 2: If primary port encountered a network or port-block issue, try alternate port (587 STARTTLS)
        if (!sent && mailConfig != null) {
            int alternatePort = (primaryPort == 465) ? 587 : 465;
            logger.warn("Primary SMTP port {} connection failed. Attempting real-time retry on alternate port {}...", primaryPort, alternatePort);
            try {
                JavaMailSender alternateSender = mailConfig.buildMailSender(alternatePort);
                sent = trySendEmail(alternateSender, fromAddress, toEmail, subject, plainText, htmlBody);
            } catch (Exception e) {
                logger.error("Alternate port {} configuration error: {}", alternatePort, e.getMessage());
            }
        }

        if (sent) {
            logger.info("✅ Real-time OTP email successfully delivered to: {} | Subject: {}", toEmail, subject);
        } else {
            logger.error("❌ Failed to send OTP email to {} after trying both SSL and STARTTLS ports.", toEmail);
            logger.warn("Possible causes:");
            logger.warn("  1. Gmail App Password in application.properties is incorrect or expired");
            logger.warn("  2. 2-Step Verification is not enabled on the sender Gmail account");
            logger.warn("  3. Outbound SMTP connection blocked by local firewall / network");
            logger.info("=== FALLBACK — OTP for {} is: {} ===", toEmail, otpCode);
        }
    }

    private boolean trySendEmail(JavaMailSender sender, String fromAddress, String toEmail, String subject, String plainText, String htmlBody) {
        try {
            MimeMessage message = sender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");

            helper.setFrom(fromAddress, "Smart Bill App");
            helper.setReplyTo(fromAddress);
            helper.setTo(toEmail);
            helper.setSubject(subject);
            helper.setText(plainText, htmlBody);
            helper.setPriority(1); // High priority transactional email

            sender.send(message);
            return true;
        } catch (Exception e) {
            logger.error("SMTP transmission error to {}: {} ({})", toEmail, e.getMessage(), e.getClass().getSimpleName());
            return false;
        }
    }

    private String buildOtpHtmlBody(String title, String description, String otpCode) {
        return """
                <!DOCTYPE html>
                <html>
                <head>
                    <meta charset="UTF-8">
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
                        <div class="note">This verification code is valid for <strong>5 minutes</strong>. Do not share it with anyone.</div>
                        <div class="footer">&copy; Smart Bill App &mdash; Expense Sharing Made Simple</div>
                    </div>
                </body>
                </html>
                """.formatted(title, description, otpCode);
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
        String fromAddress = (senderEmail != null && !senderEmail.isBlank()) ? senderEmail.trim() : "kkharvi246@gmail.com";
        try {
            MimeMessage message = primaryMailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(fromAddress, "Smart Bill App");
            helper.setReplyTo(fromAddress);
            helper.setTo(toEmail);
            helper.setSubject(subject);
            helper.setText(htmlBody, true);
            primaryMailSender.send(message);
            logger.info("✅ HTML email sent to: {} | Subject: {}", toEmail, subject);
        } catch (Exception e) {
            logger.error("❌ Failed to send HTML email to {}: {}", toEmail, e.getMessage());
        }
    }
}
