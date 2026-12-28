package com.nexthorizon.service;

import com.nexthorizon.config.AppConfig;
import com.nexthorizon.exception.AppException;

import javax.mail.Authenticator;
import javax.mail.Message;
import javax.mail.MessagingException;
import javax.mail.PasswordAuthentication;
import javax.mail.Session;
import javax.mail.Transport;
import javax.mail.internet.InternetAddress;
import javax.mail.internet.MimeMessage;
import java.nio.charset.StandardCharsets;
import java.util.Properties;

/**
 * SMTP-backed password reset mailer using Jakarta Mail 1.6.7 (javax.mail namespace).
 * Never logs raw reset tokens, reset links, message bodies, or SMTP credentials.
 */
public class SmtpPasswordResetMailer implements PasswordResetMailer {

    @Override
    public boolean isConfigured() {
        return AppConfig.isSmtpConfigured();
    }

    @Override
    public void sendPasswordResetEmail(String recipientEmail, String recipientName, String resetLink, int expiryMinutes) {
        if (!isConfigured()) {
            throw AppException.serviceUnavailable(
                "Password recovery email delivery is not configured on this server. Contact the system administrator to configure SMTP settings."
            );
        }

        String host = AppConfig.getSmtpHost();
        int port = AppConfig.getSmtpPort();
        String username = AppConfig.getSmtpUsername();
        String password = AppConfig.getSmtpPassword();
        String from = AppConfig.getSmtpFrom();
        boolean startTls = AppConfig.isSmtpStartTls();
        boolean ssl = AppConfig.isSmtpSsl();
        int timeoutMs = AppConfig.getSmtpTimeoutMs();

        Properties mailProps = new Properties();
        mailProps.put("mail.smtp.host", host);
        mailProps.put("mail.smtp.port", String.valueOf(port));
        mailProps.put("mail.smtp.connectiontimeout", String.valueOf(timeoutMs));
        mailProps.put("mail.smtp.timeout", String.valueOf(timeoutMs));
        mailProps.put("mail.smtp.writetimeout", String.valueOf(timeoutMs));

        boolean useAuth = username != null && !username.isBlank();
        mailProps.put("mail.smtp.auth", String.valueOf(useAuth));
        if (ssl) {
            mailProps.put("mail.smtp.ssl.enable", "true");
            mailProps.put("mail.smtp.ssl.checkserveridentity", "true");
        } else if (startTls) {
            mailProps.put("mail.smtp.starttls.enable", "true");
            mailProps.put("mail.smtp.starttls.required", "true");
            mailProps.put("mail.smtp.ssl.checkserveridentity", "true");
        }

        Session session = useAuth
            ? Session.getInstance(mailProps, new Authenticator() {
                @Override
                protected PasswordAuthentication getPasswordAuthentication() {
                    return new PasswordAuthentication(username, password);
                }
            })
            : Session.getInstance(mailProps);

        try {
            MimeMessage message = new MimeMessage(session);
            message.setFrom(new InternetAddress(from));
            message.setRecipient(Message.RecipientType.TO, new InternetAddress(recipientEmail));
            message.setSubject("Next Horizon — Password Reset Request", StandardCharsets.UTF_8.name());

            String safeName = (recipientName == null || recipientName.isBlank()) ? "there" : recipientName.trim();
            String body = "Hello " + safeName + ",\n\n"
                + "We received a request to reset your Next Horizon account password.\n"
                + "Use the link below to set a new password (valid for " + expiryMinutes + " minutes):\n\n"
                + resetLink + "\n\n"
                + "If you did not request a password reset, you can safely ignore this email.\n\n"
                + "— Next Horizon";
            message.setText(body, StandardCharsets.UTF_8.name());

            Transport.send(message);
        } catch (MessagingException ex) {
            // Do not log tokens, reset links, recipient addresses, or SMTP credentials.
            System.err.println("[NextHorizon][SMTP] Failed to deliver password reset email: " + ex.getClass().getSimpleName());
            throw AppException.serviceUnavailable(
                "Password recovery email could not be sent right now. Please try again later or contact the system administrator."
            );
        }
    }
}
