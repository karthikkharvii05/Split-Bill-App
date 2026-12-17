package com.smartbillapp.service;

import com.smartbillapp.config.MailConfig;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Properties;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class EmailServiceTest {

    @Mock
    private JavaMailSender primaryMailSender;

    @Mock
    private JavaMailSender alternateMailSender;

    @Mock
    private MailConfig mailConfig;

    private EmailService emailService;

    @BeforeEach
    void setUp() {
        emailService = new EmailService(primaryMailSender, mailConfig);
        ReflectionTestUtils.setField(emailService, "senderEmail", "testsender@gmail.com");
        ReflectionTestUtils.setField(emailService, "primaryPort", 465);

        MimeMessage mimeMessage = new MimeMessage(Session.getInstance(new Properties()));
        when(primaryMailSender.createMimeMessage()).thenReturn(mimeMessage);
        when(alternateMailSender.createMimeMessage()).thenReturn(mimeMessage);
    }

    @Test
    void sendOtpEmail_validEmail_sendsSuccessfully() {
        emailService.sendOtpEmail("user@example.com", "123456", "Subject", "Title", "Desc");

        verify(primaryMailSender, times(1)).send(any(MimeMessage.class));
    }

    @Test
    void sendOtpEmail_blankEmail_skipsSending() {
        emailService.sendOtpEmail("", "123456", "Subject", "Title", "Desc");
        emailService.sendOtpEmail(null, "123456", "Subject", "Title", "Desc");

        verify(primaryMailSender, never()).send(any(MimeMessage.class));
    }

    @Test
    void sendOtpEmail_invalidEmailFormat_skipsSending() {
        emailService.sendOtpEmail("invalid-email-format", "123456", "Subject", "Title", "Desc");

        verify(primaryMailSender, never()).send(any(MimeMessage.class));
    }

    @Test
    void sendOtpEmail_primaryFails_attemptsAlternatePortFallback() {
        doThrow(new MailSendException("Port 465 connection failed"))
                .when(primaryMailSender).send(any(MimeMessage.class));

        when(mailConfig.buildMailSender(587)).thenReturn(alternateMailSender);

        emailService.sendOtpEmail("user@example.com", "123456", "Subject", "Title", "Desc");

        verify(primaryMailSender, times(1)).send(any(MimeMessage.class));
        verify(mailConfig, times(1)).buildMailSender(587);
        verify(alternateMailSender, times(1)).send(any(MimeMessage.class));
    }

    @Test
    void sendHtmlEmail_validEmail_sendsSuccessfully() {
        emailService.sendHtmlEmail("user@example.com", "Subject", "<p>Hello</p>");

        verify(primaryMailSender, times(1)).send(any(MimeMessage.class));
    }

    @Test
    void mailConfig_stripsSpacesFromPassword() {
        MailConfig config = new MailConfig();
        ReflectionTestUtils.setField(config, "host", "smtp.gmail.com");
        ReflectionTestUtils.setField(config, "port", 465);
        ReflectionTestUtils.setField(config, "username", "kkharvi246@gmail.com");
        ReflectionTestUtils.setField(config, "password", "yisk xurd okxj sbok");

        JavaMailSender sender = config.javaMailSender();
        assertTrue(sender instanceof JavaMailSenderImpl);
        JavaMailSenderImpl impl = (JavaMailSenderImpl) sender;

        assertEquals("yiskxurdokxjsbok", impl.getPassword(), "Spaces must be stripped from Google App Password");
        assertEquals("kkharvi246@gmail.com", impl.getUsername());
        assertEquals(465, impl.getPort());
        assertEquals("smtp.gmail.com", impl.getHost());
    }
}
