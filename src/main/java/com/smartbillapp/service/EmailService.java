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
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");

            helper.setFrom("kkharvi246@gmail.com", "Smart Bill App");
            helper.setTo(toEmail);
            helper.setSubject(subject);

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
                """.formatted(title, description, otpCode);

            helper.setText(htmlBody, true);
            mailSender.send(message);
            logger.info("Real email sent successfully to {} with subject: {}", toEmail, subject);
        } catch (Exception e) {
            logger.warn("Could not send SMTP email to {} (Fallback active). Error: {}", toEmail, e.getMessage());
            logger.info("=================================================");
            logger.info("  DEMO/FALLBACK OTP FOR {}: [{}]", toEmail, otpCode);
            logger.info("=================================================");
        }
    }
}
