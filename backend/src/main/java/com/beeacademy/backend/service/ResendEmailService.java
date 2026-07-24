package com.beeacademy.backend.service;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.util.Base64;
import java.util.List;

@Slf4j
@Service
public class ResendEmailService {

    private static final String SEND_EMAIL_PATH = "/emails";

    private final RestClient restClient;
    private final String apiKey;
    private final String from;

    public ResendEmailService(
            RestClient.Builder restClientBuilder,
            @Value("${app.resend.base-url:https://api.resend.com}") String baseUrl,
            @Value("${app.resend.api-key:}") String apiKey,
            @Value("${app.resend.from:Bee Academy <onboarding@resend.dev>}") String from,
            @Value("${app.resend.user-agent:bee-academy-backend/1.0}") String userAgent) {
        this.apiKey = apiKey;
        this.from = from;
        this.restClient = restClientBuilder
                .baseUrl(baseUrl)
                .defaultHeader("User-Agent", userAgent)
                .build();
    }

    public void sendHtml(String to, String subject, String html) {
        sendHtml(to, subject, html, List.of());
    }

    public void sendHtml(String to, String subject, String html, List<EmailAttachment> attachments) {
        if (!StringUtils.hasText(apiKey)) {
            throw new IllegalStateException("RESEND_API_KEY is not configured");
        }
        if (!StringUtils.hasText(from)) {
            throw new IllegalStateException("RESEND_FROM is not configured");
        }

        SendEmailRequest request = new SendEmailRequest(
                from,
                List.of(to),
                subject,
                html,
                attachments == null || attachments.isEmpty() ? null : attachments);

        try {
            SendEmailResponse response = restClient.post()
                    .uri(SEND_EMAIL_PATH)
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("Authorization", "Bearer " + apiKey)
                    .body(request)
                    .retrieve()
                    .body(SendEmailResponse.class);
            log.debug("Resend accepted email to {} with id {}", to, response != null ? response.id() : null);
        } catch (RestClientResponseException ex) {
            throw new IllegalStateException(
                    "Resend email send failed with HTTP %d: %s"
                            .formatted(ex.getStatusCode().value(), ex.getResponseBodyAsString()),
                    ex);
        }
    }

    public static EmailAttachment attachment(String filename, byte[] content) {
        return new EmailAttachment(
                filename,
                Base64.getEncoder().encodeToString(content));
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private record SendEmailRequest(
            String from,
            List<String> to,
            String subject,
            String html,
            List<EmailAttachment> attachments
    ) {
    }

    public record EmailAttachment(
            String filename,
            String content
    ) {
    }

    private record SendEmailResponse(String id) {
    }
}
