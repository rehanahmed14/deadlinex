package com.deadlinex.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final boolean mailEnabled;
    private final String fromAddress;

    public EmailService(ObjectProvider<JavaMailSender> mailSenderProvider,
                        @Value("${app.mail.enabled:false}") boolean mailEnabled,
                        @Value("${app.mail.from:no-reply@deadlinex.edu}") String fromAddress) {
        this.mailSenderProvider = mailSenderProvider;
        this.mailEnabled = mailEnabled;
        this.fromAddress = fromAddress;
    }

    public boolean isMailEnabled() {
        return mailEnabled;
    }

    public void sendLoginOtpEmail(String toEmail, String studentName, String otpCode) {
        if (!mailEnabled) {
            log.info("[DEV EMAIL OTP] To: {} ({}) | Login Verification Code: {}", toEmail, studentName, otpCode);
            return;
        }
        JavaMailSender sender = mailSenderProvider.getIfAvailable();
        if (sender == null) {
            log.warn("MAIL_ENABLED=true but JavaMailSender bean is unavailable. Logging OTP instead for {}", toEmail);
            return;
        }
        SimpleMailMessage msg = new SimpleMailMessage();
        msg.setFrom(fromAddress);
        msg.setTo(toEmail);
        msg.setSubject("DeadlineX Login Verification Code: " + otpCode);
        msg.setText(String.format(
                "Hi %s,%n%nYour DeadlineX login verification code is: %s%n%nThis code expires in 10 minutes. If you did not request this login, please ignore this email.%n",
                studentName, otpCode));
        sender.send(msg);
        log.info("Sent login verification OTP email to {}", toEmail);
    }
}
