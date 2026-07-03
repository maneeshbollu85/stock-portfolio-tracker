package com.stocktracker.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

/**
 * Simple email sender for Watchlist alerts (Phase 7).
 *
 * <p>Beginner note: We use {@link JavaMailSender} (Spring Boot starter-mail) and send HTML emails
 * rendered by Thymeleaf templates.</p>
 */
@Service
@RequiredArgsConstructor
public class EmailService {

    private final JavaMailSender mailSender;
    private final TemplateEngine templateEngine;

    @Value("${spring.mail.username:}")
    private String fromAddress;

    public void sendAlertEmail(String userEmail, String stockSymbol, BigDecimal currentPrice, BigDecimal targetPrice) {
        if (userEmail == null || userEmail.isBlank()) {
            throw new IllegalArgumentException("userEmail is required");
        }
        if (stockSymbol == null || stockSymbol.isBlank()) {
            throw new IllegalArgumentException("stockSymbol is required");
        }

        BigDecimal current = nvl(currentPrice).setScale(2, RoundingMode.HALF_UP);
        BigDecimal target = nvl(targetPrice).setScale(2, RoundingMode.HALF_UP);

        Context ctx = new Context();
        ctx.setVariables(Map.of(
                "symbol", stockSymbol.toUpperCase(),
                "currentPrice", current.toPlainString(),
                "targetPrice", target.toPlainString()
        ));

        String subject = "Target reached: " + stockSymbol.toUpperCase();
        String html = templateEngine.process("email/watchlist-alert", ctx);

        sendHtml(userEmail, subject, html);
    }

    public void sendWelcomeEmail(String userEmail) {
        if (userEmail == null || userEmail.isBlank()) {
            throw new IllegalArgumentException("userEmail is required");
        }
        Context ctx = new Context();
        ctx.setVariables(Map.of("email", userEmail));
        String subject = "Welcome to Stock Portfolio Tracker";
        String html = templateEngine.process("email/welcome", ctx);
        sendHtml(userEmail, subject, html);
    }

    private void sendHtml(String to, String subject, String html) {
        try {
            var message = mailSender.createMimeMessage();
            var helper = new MimeMessageHelper(message, "UTF-8");
            helper.setTo(to);
            helper.setSubject(subject);
            if (fromAddress != null && !fromAddress.isBlank()) {
                helper.setFrom(fromAddress);
            }
            helper.setText(html, true);
            mailSender.send(message);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to send email: " + e.getMessage(), e);
        }
    }

    private static BigDecimal nvl(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }
}

