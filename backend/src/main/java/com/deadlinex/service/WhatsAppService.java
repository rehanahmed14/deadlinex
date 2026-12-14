package com.deadlinex.service;

import com.deadlinex.exception.BadRequestException;
import com.deadlinex.model.User;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;

@Service
public class WhatsAppService {

    private static final Logger log = LoggerFactory.getLogger(WhatsAppService.class);

    private final boolean enabled;
    private final String accountSid;
    private final String authToken;
    private final String fromNumber;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    public WhatsAppService(
            @Value("${app.whatsapp.enabled:false}") boolean enabled,
            @Value("${app.whatsapp.twilio-account-sid:}") String accountSid,
            @Value("${app.whatsapp.twilio-auth-token:}") String authToken,
            @Value("${app.whatsapp.from-number:whatsapp:+14155238886}") String fromNumber) {
        this.enabled = enabled;
        this.accountSid = accountSid;
        this.authToken = authToken;
        this.fromNumber = fromNumber;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void sendDeadlineAlert(User user, String title, String message) {
        if (user == null || !Boolean.TRUE.equals(user.getWhatsappEnabled())
                || user.getWhatsappNumber() == null || user.getWhatsappNumber().isBlank()) {
            return;
        }
        String bodyText = String.format("*DeadlineX Alert*%n%s%n%s", title, message);
        sendMessage(user.getWhatsappNumber(), bodyText, false);
    }

    public String sendTestMessage(User user) {
        if (user.getWhatsappNumber() == null || user.getWhatsappNumber().isBlank()) {
            throw new BadRequestException("Please enter and save your WhatsApp number first (e.g. +919876543210).");
        }
        String bodyText = String.format(
                "Hi %s! Your DeadlineX WhatsApp deadline alerts are active.",
                user.getFullName());
        return sendMessage(user.getWhatsappNumber(), bodyText, true);
    }

    private String sendMessage(String toPhoneNumber, String bodyText, boolean throwOnDisabled) {
        String normalizedTo = toPhoneNumber.startsWith("whatsapp:")
                ? toPhoneNumber
                : "whatsapp:" + toPhoneNumber;

        if (!enabled) {
            log.info("[DEV WHATSAPP] To: {} | Message: {}", normalizedTo, bodyText);
            if (throwOnDisabled) {
                return "WhatsApp API is in local preview mode (WHATSAPP_ENABLED=false). Logged message for " + toPhoneNumber + ".";
            }
            return "logged";
        }

        if (accountSid == null || accountSid.isBlank() || authToken == null || authToken.isBlank()) {
            log.warn("WHATSAPP_ENABLED=true but Twilio SID/Token are missing.");
            if (throwOnDisabled) {
                throw new BadRequestException("Twilio Account SID and Auth Token must be configured to send live WhatsApp messages.");
            }
            return "unconfigured";
        }

        try {
            String form = "To=" + encode(normalizedTo)
                    + "&From=" + encode(fromNumber)
                    + "&Body=" + encode(bodyText);

            String basicAuth = Base64.getEncoder()
                    .encodeToString((accountSid + ":" + authToken).getBytes(StandardCharsets.UTF_8));

            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create("https://api.twilio.com/2010-04-01/Accounts/" + accountSid + "/Messages.json"))
                    .timeout(Duration.ofSeconds(15))
                    .header("Authorization", "Basic " + basicAuth)
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(form))
                    .build();

            HttpResponse<String> res = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() >= 200 && res.statusCode() < 300) {
                log.info("Sent WhatsApp alert to {}", normalizedTo);
                return "WhatsApp test message sent to " + toPhoneNumber;
            } else {
                log.error("Twilio WhatsApp API returned {}: {}", res.statusCode(), res.body());
                if (throwOnDisabled) {
                    throw new BadRequestException("Twilio WhatsApp error (" + res.statusCode() + "): check SID, token, and sandbox join.");
                }
            }
        } catch (BadRequestException e) {
            throw e;
        } catch (Exception e) {
            log.error("Failed to send WhatsApp message to {}", normalizedTo, e);
            if (throwOnDisabled) {
                throw new BadRequestException("Failed to reach Twilio WhatsApp API: " + e.getMessage());
            }
        }
        return "error";
    }

    private String encode(String val) {
        return URLEncoder.encode(val, StandardCharsets.UTF_8);
    }
}
