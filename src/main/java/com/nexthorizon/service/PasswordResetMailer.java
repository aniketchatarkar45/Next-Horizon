package com.nexthorizon.service;

/**
 * Contract for delivering password reset emails without exposing raw tokens in logs or API responses.
 */
public interface PasswordResetMailer {
    boolean isConfigured();

    void sendPasswordResetEmail(String recipientEmail, String recipientName, String resetLink, int expiryMinutes);
}
