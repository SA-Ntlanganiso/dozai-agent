package com.dozai.agent.controller;

import com.dozai.agent.model.DocumentRequest;
import com.dozai.agent.model.DocumentResult;
import com.dozai.agent.service.GeminiService;
import com.dozai.agent.service.OllamaService;
import com.dozai.agent.service.VizService;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api")
public class DocumentController {

    private static final Logger log = LoggerFactory.getLogger(DocumentController.class);

    private final GeminiService geminiService;
    private final OllamaService ollamaService;
    private final VizService    vizService;

    public DocumentController(GeminiService g, OllamaService o, VizService v) {
        this.geminiService = g;
        this.ollamaService = o;
        this.vizService    = v;
    }

    // ─── Health ──────────────────────────────────────────────────────────────

    @GetMapping("/health")
    public ResponseEntity<Map<String, Object>> health() {
        return ResponseEntity.ok(Map.of(
            "status",        "ok",
            "service",       "DOZAI Agent",
            "ollamaOnline",  ollamaService.isEnabled() && ollamaService.isReachable(),
            "vizOnline",     vizService.isReachable(),
            "timestamp",     System.currentTimeMillis()
        ));
    }

    // ─── Generate Document ───────────────────────────────────────────────────

    /**
     * POST /api/documents/generate
     * Body: { prompt, format, provider, ollamaModel, generateCharts }
     */
    @PostMapping("/documents/generate")
    public ResponseEntity<Map<String, Object>> generateDocument(
            @RequestBody DocumentRequest req) {

        log.info("Generate → provider={} | format={} | prompt_len={}",
                 req.getProvider(), req.getFormat(), req.getPrompt().length());

        if (req.getPrompt() == null || req.getPrompt().isBlank())
            return badRequest("prompt cannot be empty");

        String provider = req.getProvider() != null ? req.getProvider().toLowerCase() : "gemini";

        try {
            DocumentResult result;

            if ("ollama".equals(provider)) {
                // ── Ollama (AMD GPU tunnel) ──────────────────────────────────
                String systemPrompt = buildOllamaSystem(req.getFormat());
                String rawText = ollamaService.chat(systemPrompt, req.getPrompt(), req.getOllamaModel());
                result = DocumentResult.ok(
                    rawText,
                    extractTitle(rawText, req.getPrompt()),
                    "Ollama / " + (req.getOllamaModel() != null ? req.getOllamaModel() : ollamaService.getDefaultModel()),
                    req.getFormat(),
                    0L
                );
            } else {
                // ── Gemini ───────────────────────────────────────────────────
                result = geminiService.generateDocument(
                    req.getPrompt(), req.getFormat(), req.isGenerateCharts());
            }

            if (!result.isSuccess()) return serverError(result.getError());

            // ── Render charts via Python viz service ─────────────────────────
            if (req.isGenerateCharts() && !result.getCharts().isEmpty()) {
                List<String> renderedImages = vizService.renderBatch(
                    buildVizSpecs(result.getCharts()));

                List<Map<String, Object>> enriched = new ArrayList<>(result.getCharts());
                for (int i = 0; i < enriched.size() && i < renderedImages.size(); i++) {
                    Map<String, Object> chart = new LinkedHashMap<>(enriched.get(i));
                    chart.put("renderedImage", renderedImages.get(i));
                    enriched.set(i, chart);
                }
                result.setCharts(enriched);
            }

            return ResponseEntity.ok(toMap(result));

        } catch (Exception e) {
            log.error("Generation error", e);
            return serverError(e.getMessage());
        }
    }

    // ─── Ollama endpoints ────────────────────────────────────────────────────

    @GetMapping("/ollama/status")
    public ResponseEntity<Map<String, Object>> ollamaStatus() {
        boolean reachable = ollamaService.isEnabled() && ollamaService.isReachable();
        return ResponseEntity.ok(Map.of(
            "enabled",     ollamaService.isEnabled(),
            "reachable",   reachable,
            "tunnelUrl",   ollamaService.getTunnelUrl(),
            "defaultModel",ollamaService.getDefaultModel(),
            "models",      reachable ? ollamaService.listModels() : List.of()
        ));
    }

    @PostMapping("/ollama/generate")
    public ResponseEntity<Map<String, Object>> ollamaGenerate(
            @RequestBody Map<String, String> body) {
        String prompt = body.getOrDefault("prompt", "");
        String model  = body.get("model");
        if (prompt.isBlank()) return badRequest("prompt required");
        try {
            String text = ollamaService.generate(prompt, model);
            return ResponseEntity.ok(Map.of("success", true, "text", text));
        } catch (Exception e) {
            return serverError(e.getMessage());
        }
    }

    // ─── Viz endpoints ───────────────────────────────────────────────────────

    @PostMapping("/viz/render")
    public ResponseEntity<Map<String, Object>> renderChart(
            @RequestBody Map<String, Object> body) {
        String vizType = (String) body.getOrDefault("vizType", "bar");
        String title   = (String) body.getOrDefault("title", "Chart");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> data = (List<Map<String, Object>>) body.get("data");

        String image = vizService.renderChart(vizType, title, data != null ? data : List.of());
        if (image == null) return serverError("Viz service unavailable or render failed");
        return ResponseEntity.ok(Map.of("success", true, "image", image));
    }

    @GetMapping("/viz/status")
    public ResponseEntity<Map<String, Object>> vizStatus() {
        return ResponseEntity.ok(Map.of("reachable", vizService.isReachable()));
    }

    // ─── Helpers ─────────────────────────────────────────────────────────────

    private String buildOllamaSystem(String format) {
        return """
            You are DOZAI, an expert document generator. Generate a well-structured,
            professional markdown document. Format: %s.
            Use proper markdown headings, lists, tables, and bold/italic where relevant.
            Be thorough and professional. Output raw markdown only.
            """.formatted(format != null ? format.toUpperCase() : "DOCUMENT");
    }

    private String extractTitle(String markdown, String fallback) {
        if (markdown == null) return fallback;
        for (String line : markdown.split("\n")) {
            if (line.startsWith("# ")) return line.substring(2).trim();
        }
        return fallback.length() > 60 ? fallback.substring(0, 57) + "…" : fallback;
    }

    private List<Map<String, Object>> buildVizSpecs(List<Map<String, Object>> charts) {
        List<Map<String, Object>> specs = new ArrayList<>();
        for (var chart : charts) {
            Map<String, Object> spec = new LinkedHashMap<>(chart);
            spec.putIfAbsent("vizType", "bar");
            spec.putIfAbsent("data", defaultChartData());
            specs.add(spec);
        }
        return specs;
    }

    private List<Map<String, Object>> defaultChartData() {
        return List.of(
            Map.of("label", "Q1", "value", 42),
            Map.of("label", "Q2", "value", 67),
            Map.of("label", "Q3", "value", 55),
            Map.of("label", "Q4", "value", 89)
        );
    }

    private Map<String, Object> toMap(DocumentResult r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("success",         r.isSuccess());
        m.put("markdownContent", r.getMarkdownContent());
        m.put("description",     r.getDescription());
        m.put("format",          r.getFormat());
        m.put("aiProvider",      r.getAiProvider());
        m.put("wordCount",       r.getWordCount());
        m.put("processingTime",  r.getProcessingTime());
        m.put("charts",          r.getCharts());
        m.put("diagrams",        r.getDiagrams());
        return m;
    }

    private ResponseEntity<Map<String, Object>> badRequest(String msg) {
        return ResponseEntity.badRequest().body(Map.of("success", false, "error", msg));
    }

    private ResponseEntity<Map<String, Object>> serverError(String msg) {
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                             .body(Map.of("success", false, "error", msg));
    }
}
