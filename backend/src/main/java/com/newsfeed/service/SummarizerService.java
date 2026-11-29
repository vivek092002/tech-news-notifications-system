package com.newsfeed.service;

import com.fasterxml.jackson.databind.JsonNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

@Service
public class SummarizerService {

    private static final Logger log = LoggerFactory.getLogger(SummarizerService.class);

    private final RestClient restClient;
    private final String apiKey;
    private final String model;

    public SummarizerService(
            @Value("${app.gemini.api-key:}") String apiKey,
            @Value("${app.gemini.model:gemini-2.5-flash}") String model) {
        this.restClient = RestClient.create();
        this.apiKey = apiKey;
        this.model = model;
    }

    /**
     * Generates a 40-50 word summary using Gemini API, falling back to extractive truncation
     * when the API key is not configured or rate-limited.
     */
    public String summarizeIn50Words(String title, String content) {
        if (apiKey == null || apiKey.isBlank()) {
            return truncateToWords(content, 50);
        }

        String truncatedInput = content.length() > 3500 ? content.substring(0, 3500) : content;
        String prompt = "Summarize this tech news article in 40 to 50 words. "
                + "Be factual, concise, and direct. Do not include any introductory phrases.\n\n"
                + "Title: " + title + "\n\nContent: " + truncatedInput;

        Map<String, Object> requestBody = Map.of(
                "contents", List.of(Map.of(
                        "parts", List.of(Map.of("text", prompt))
                ))
        );

        try {
            String url = String.format(
                    "https://generativelanguage.googleapis.com/v1beta/models/%s:generateContent?key=%s",
                    model, apiKey);

            JsonNode response = restClient.post()
                    .uri(url)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(requestBody)
                    .retrieve()
                    .body(JsonNode.class);

            if (response != null) {
                String text = response.path("candidates")
                        .path(0)
                        .path("content")
                        .path("parts")
                        .path(0)
                        .path("text")
                        .asText("");
                if (!text.isBlank()) {
                    return truncateToWords(text.trim(), 55);
                }
            }
        } catch (Exception e) {
            log.warn("Gemini API summarization failed, using extractive fallback: {}", e.getMessage());
        }

        return truncateToWords(content, 50);
    }

    private String truncateToWords(String text, int maxWords) {
        if (text == null || text.isBlank()) {
            return "";
        }
        String[] words = text.trim().split("\\s+");
        if (words.length <= maxWords) {
            return String.join(" ", words);
        }
        return String.join(" ", Arrays.copyOfRange(words, 0, maxWords)) + "...";
    }
}
