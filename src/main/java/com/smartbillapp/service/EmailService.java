package com.smartbillapp.service;

import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

@Service
public class EmailService {

    private static final Logger logger = LoggerFactory.getLogger(EmailService.class);
    private final JavaMailSender mailSender;

    public EmailService(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    public void sendOtpEmail(String toEmail, String otpCode, String subject, String title, String description) {
        try {
            // Validate email format
            if (toEmail == null || toEmail.trim().isEmpty()) {
                logger.error("Email address is null or empty!");
                throw new IllegalArgumentException("Email address cannot be empty");
            }

            if (!toEmail.matches("^[A-Za-z0-9+_.-]+@(.+)$")) {
                logger.error("Invalid email format: {}", toEmail);
                throw new IllegalArgumentException("Invalid email format: " + toEmail);
            }

            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");

            String senderEmail = "kkharvi246@gmail.com";
            helper.setFrom(senderEmail, "Smart Bill App");
            helper.setTo(toEmail);
            helper.setSubject(subject);

            logger.info("Preparing to send OTP email to: {}", toEmail);

            String htmlBody = """
                    <!DOCTYPE html>
                    <html>
                    <head>
                        <style>
                            body { font-family: 'Segoe UI', Arial, sans-serif; background-color: #0f172a; color: #f8fafc; margin: 0; padding: 20px; }
                            .card { max-width: 480px; margin: 0 auto; background: #1e293b; border-radius: 12px; padding: 30px; border: 1px solid #334155; box-shadow: 0 10px 25px rgba(0,0,0,0.5); }
                            .logo { font-size: 24px; font-weight: 700; color: #38bdf8; text-align: center; margin-bottom: 20px; }
                            .title { font-size: 20px; font-weight: 600; color: #ffffff; text-align: center; margin-bottom: 10px; }
                            .desc { font-size: 14px; color: #94a3b8; text-align: center; margin-bottom: 25px; line-height: 1.5; }
                            .otp-box { font-size: 32px; font-weight: 800; letter-spacing: 6px; color: #10b981; background: #0f172a; padding: 15px; border-radius: 8px; text-align: center; border: 1px dashed #059669; margin-bottom: 25px; }
                            .footer { font-size: 12px; color: #64748b; text-align: center; margin-top: 20px; }
                        </style>
                    </head>
                    <body>
                        <div class="card">
                            <div class="logo">⚡ Smart Bill</div>
                            <div class="title">%s</div>
                            <div class="desc">%s</div>
                            <div class="otp-box">%s</div>
                            <div class="desc" style="font-size:12px;">This code is valid for <strong>5 minutes</strong>. Do not share this code with anyone.</div>
                            <div class="footer">&copy; Smart Bill App. All rights reserved.</div>
                        </div>
                    </body>
                    </html>
                    """
                    .formatted(title, description, otpCode);

            helper.setText(htmlBody, true);
            mailSender.send(message);
            logger.info("✅ OTP email sent successfully to: {} | Subject: {}", toEmail, subject);
        } catch (IllegalArgumentException e) {
            logger.error("❌ Validation error while sending OTP to {}: {}", toEmail, e.getMessage());
            throw e;
        } catch (Exception e) {
            logger.error("❌ Failed to send SMTP email to {}: {} | Exception: {}", toEmail, e.getMessage(),
                    e.getClass().getSimpleName());
            logger.warn("Possible causes:");
            logger.warn("  1. SMTP configuration issue (host/port/credentials)");
            logger.warn("  2. Gmail app password is incorrect or expired");
            logger.warn("  3. Gmail has blocked the login attempt (2FA/Less Secure Apps)");
            logger.warn("  4. Network connectivity issue");
            logger.info("Logging OTP for debugging purposes - DEMO/FALLBACK MODE:");
            logger.info("=================================================");
            logger.info("  To Email: {}", toEmail);
            logger.info("  OTP Code: {}", otpCode);
            logger.info("  Subject: {}", subject);
            logger.info("=================================================");
            throw new RuntimeException("Failed to send OTP email to " + toEmail + ". Please check email configuration.",
                    e);
        }
    }
}
