package com.dozai.agent.service;

import com.dozai.agent.model.DocumentResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.*;

/**
 * GeminiService
 * ─────────────
 * Calls the Google Gemini API to generate structured markdown documents.
 * Uses gemini-1.5-flash by default (fast + cheap).
 */
@Service
public class GeminiService {

    private static final Logger log = LoggerFactory.getLogger(GeminiService.class);

    @Value("${gemini.api-key}")
    private String apiKey;

    @Value("${gemini.model:gemini-1.5-flash}")
    private String model;

    @Value("${gemini.base-url}")
    private String baseUrl;

    private final RestTemplate restTemplate;

    public GeminiService(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    // ─── Public API ──────────────────────────────────────────────────────────

    public DocumentResult generateDocument(String prompt, String format, boolean wantCharts) {
        long t0 = System.currentTimeMillis();

        String systemInstructions = buildSystemPrompt(format, wantCharts);
        String fullPrompt         = systemInstructions + "\n\n---\nUser request:\n" + prompt;

        try {
            String raw = callGemini(fullPrompt);
            if (raw == null || raw.isBlank()) return DocumentResult.fail("Gemini returned empty response");

            String   markdown = stripFences(raw);
            String   desc     = extractTitle(markdown, prompt);
            long     elapsed  = System.currentTimeMillis() - t0;

            var result = DocumentResult.ok(markdown, desc, "Gemini " + model, format, elapsed);

            // Extract chart/diagram metadata from the markdown
            if (wantCharts) {
                result.setCharts(extractChartMeta(markdown));
                result.setDiagrams(extractDiagramMeta(markdown));
            }

            log.info("Gemini OK — {}ms | {} words", elapsed, result.getWordCount());
            return result;

        } catch (Exception e) {
            log.error("Gemini error", e);
            return DocumentResult.fail("Gemini API error: " + e.getMessage());
        }
    }

    // ─── Private helpers ─────────────────────────────────────────────────────

    private String callGemini(String prompt) {
        String url = baseUrl + "/" + model + ":generateContent?key=" + apiKey;

        Map<String, Object> part    = Map.of("text", prompt);
        Map<String, Object> content = Map.of("parts", List.of(part));
        Map<String, Object> body    = Map.of("contents", List.of(content));

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        @SuppressWarnings("unchecked")
        ResponseEntity<Map> resp = restTemplate.exchange(
            url, HttpMethod.POST, new HttpEntity<>(body, headers), Map.class);

        if (!resp.getStatusCode().is2xxSuccessful() || resp.getBody() == null) {
            throw new RuntimeException("Gemini returned: " + resp.getStatusCode());
        }

        try {
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> candidates =
                (List<Map<String, Object>>) resp.getBody().get("candidates");
            @SuppressWarnings("unchecked")
            Map<String, Object> c0 = (Map<String, Object>) candidates.get(0).get("content");
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> parts = (List<Map<String, Object>>) c0.get("parts");
            return parts.get(0).getOrDefault("text", "").toString();
        } catch (Exception e) {
            throw new RuntimeException("Failed to parse Gemini response: " + e.getMessage());
        }
    }

    private String buildSystemPrompt(String format, boolean wantCharts) {
        String chartInstructions = wantCharts
            ? """
              
              Where relevant, include chart/diagram placeholders using:
              [CHART: Chart Title] for data charts
              [DIAGRAM: Diagram Title] for flowcharts/architecture diagrams
              These will be rendered by the Python visualization service.
              """
            : "";

        return """
            You are DOZAI, an expert document generator. Generate a well-structured, professional
            markdown document based on the user's request.

            FORMAT TYPE: %s
            
            Rules:
            - Use proper markdown: # H1, ## H2, ### H3, **bold**, *italic*, tables, lists
            - Be thorough, detailed, and professional
            - Include an executive summary or introduction
            - Structure with clear sections
            - Aim for 600-1200 words unless the topic demands more
            - End with a conclusion or next steps where relevant
            %s
            OUTPUT: Raw markdown only. No code fences around the entire document.
            """.formatted(format.toUpperCase(), chartInstructions);
    }

    private String stripFences(String text) {
        if (text == null) return "";
        return text.replaceAll("^```(?:markdown|md)?\\s*\\n", "")
                   .replaceAll("\\n```\\s*$", "")
                   .trim();
    }

    private String extractTitle(String markdown, String fallback) {
        for (String line : markdown.split("\n")) {
            if (line.startsWith("# ")) return line.substring(2).trim();
        }
        // Derive from prompt
        return fallback.length() > 60 ? fallback.substring(0, 57) + "…" : fallback;
    }

    private List<Map<String, Object>> extractChartMeta(String markdown) {
        List<Map<String, Object>> charts = new ArrayList<>();
        int idx = 0;
        for (String line : markdown.split("\n")) {
            if (line.matches("(?i).*\\[CHART:.*")) {
                String title = line.replaceAll("(?i).*\\[CHART:\\s*", "").replaceAll("\\].*", "").trim();
                charts.add(Map.of("chartIndex", idx++, "title", title, "type", "bar"));
            }
        }
        return charts;
    }

    private List<Map<String, Object>> extractDiagramMeta(String markdown) {
        List<Map<String, Object>> diagrams = new ArrayList<>();
        int idx = 0;
        for (String line : markdown.split("\n")) {
            if (line.matches("(?i).*\\[DIAGRAM:.*")) {
                String title = line.replaceAll("(?i).*\\[DIAGRAM:\\s*", "").replaceAll("\\].*", "").trim();
                diagrams.add(Map.of("chartIndex", idx++, "title", title, "type", "flowchart"));
            }
        }
        return diagrams;
    }
}
