package com.dozai.agent.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;

import java.util.*;

/**
 * OllamaService
 * ─────────────
 * Calls the Ollama REST API running on a remote AMD GPU Ubuntu server.
 *
 * TUNNEL SETUP (choose one):
 *
 *  A) SSH local-port-forward (simplest):
 *     ssh -N -L 11434:localhost:11434 user@your-gpu-server-ip
 *     → set OLLAMA_TUNNEL_URL=http://localhost:11434
 *
 *  B) Cloudflared tunnel:
 *     On GPU server: cloudflared tunnel --url http://localhost:11434
 *     → set OLLAMA_TUNNEL_URL=https://xxxx.trycloudflare.com
 *
 *  C) Ngrok:
 *     On GPU server: ngrok http 11434
 *     → set OLLAMA_TUNNEL_URL=https://xxxx.ngrok-free.app
 *
 * Ollama AMD GPU note:
 *   ROCm-enabled Ollama automatically uses the AMD GPU when installed via:
 *   curl -fsSL https://ollama.ai/install.sh | sh
 *   (ROCm support is auto-detected on RX 6000/7000 series and MI-series cards)
 */
@Service
public class OllamaService {

    private static final Logger log = LoggerFactory.getLogger(OllamaService.class);

    @Value("${ollama.tunnel-url}")
    private String tunnelUrl;

    @Value("${ollama.default-model}")
    private String defaultModel;

    @Value("${ollama.enabled:true}")
    private boolean enabled;

    private final RestTemplate restTemplate;

    public OllamaService(@Qualifier("ollamaRestTemplate") RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    // ─── Public API ──────────────────────────────────────────────────────────

    /**
     * Generate text via Ollama's /api/generate endpoint.
     *
     * @param prompt     the user prompt
     * @param modelName  null → uses ollama.default-model from config
     * @return generated text
     */
    public String generate(String prompt, String modelName) {
        if (!enabled) throw new IllegalStateException("Ollama is disabled in config (ollama.enabled=false)");

        String model = (modelName != null && !modelName.isBlank()) ? modelName : defaultModel;
        String url   = tunnelUrl.stripTrailing() + "/api/generate";

        log.info("Ollama → {} | model={} | prompt_length={}", url, model, prompt.length());

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model",  model);
        body.put("prompt", prompt);
        body.put("stream", false);          // get full response in one shot

        // Optional generation params (tune to taste)
        Map<String, Object> options = new LinkedHashMap<>();
        options.put("temperature",   0.7);
        options.put("num_predict",   4096);
        options.put("top_p",         0.9);
        body.put("options", options);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(body, headers);

        try {
            long t0 = System.currentTimeMillis();
            @SuppressWarnings("unchecked")
            ResponseEntity<Map> response = restTemplate.exchange(url, HttpMethod.POST, entity, Map.class);
            long elapsed = System.currentTimeMillis() - t0;

            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                Object resp = response.getBody().get("response");
                log.info("Ollama OK — {}ms, {} chars", elapsed, resp == null ? 0 : resp.toString().length());
                return resp != null ? resp.toString() : "";
            }
            throw new RuntimeException("Ollama returned non-2xx: " + response.getStatusCode());

        } catch (ResourceAccessException e) {
            log.error("Cannot reach Ollama tunnel at {}. Is the tunnel active? Error: {}", tunnelUrl, e.getMessage());
            throw new RuntimeException(
                "Ollama GPU server is unreachable at " + tunnelUrl +
                ". Start your SSH/ngrok tunnel and ensure Ollama is running on the remote server.", e);
        }
    }

    /**
     * Chat API (/api/chat) — supports system prompt + message history.
     */
    public String chat(String systemPrompt, String userMessage, String modelName) {
        if (!enabled) throw new IllegalStateException("Ollama is disabled (ollama.enabled=false)");

        String model = (modelName != null && !modelName.isBlank()) ? modelName : defaultModel;
        String url   = tunnelUrl.stripTrailing() + "/api/chat";

        List<Map<String, String>> messages = new ArrayList<>();
        if (systemPrompt != null && !systemPrompt.isBlank()) {
            messages.add(Map.of("role", "system", "content", systemPrompt));
        }
        messages.add(Map.of("role", "user", "content", userMessage));

        Map<String, Object> body = Map.of(
            "model",    model,
            "messages", messages,
            "stream",   false
        );

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        try {
            @SuppressWarnings("unchecked")
            ResponseEntity<Map> resp = restTemplate.exchange(
                url, HttpMethod.POST, new HttpEntity<>(body, headers), Map.class);

            if (resp.getStatusCode().is2xxSuccessful() && resp.getBody() != null) {
                @SuppressWarnings("unchecked")
                Map<String, Object> message = (Map<String, Object>) resp.getBody().get("message");
                if (message != null) return message.getOrDefault("content", "").toString();
            }
            throw new RuntimeException("Ollama chat returned: " + resp.getStatusCode());

        } catch (ResourceAccessException e) {
            throw new RuntimeException("Ollama unreachable at " + tunnelUrl, e);
        }
    }

    /**
     * Health-check: returns true if Ollama server is reachable.
     */
    public boolean isReachable() {
        try {
            String url = tunnelUrl.stripTrailing() + "/api/tags";
            ResponseEntity<String> r = restTemplate.getForEntity(url, String.class);
            return r.getStatusCode().is2xxSuccessful();
        } catch (Exception e) {
            log.warn("Ollama health-check failed: {}", e.getMessage());
            return false;
        }
    }

    /**
     * List available models on the remote Ollama server.
     */
    public List<String> listModels() {
        try {
            String url = tunnelUrl.stripTrailing() + "/api/tags";
            @SuppressWarnings("unchecked")
            ResponseEntity<Map> resp = restTemplate.getForEntity(url, Map.class);
            if (resp.getStatusCode().is2xxSuccessful() && resp.getBody() != null) {
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> models = (List<Map<String, Object>>) resp.getBody().get("models");
                if (models != null) {
                    return models.stream()
                                 .map(m -> m.getOrDefault("name", "").toString())
                                 .filter(s -> !s.isBlank())
                                 .toList();
                }
            }
        } catch (Exception e) {
            log.warn("Could not list Ollama models: {}", e.getMessage());
        }
        return List.of();
    }

    public String getTunnelUrl()   { return tunnelUrl; }
    public String getDefaultModel(){ return defaultModel; }
    public boolean isEnabled()     { return enabled; }
}
