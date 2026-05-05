package com.dozai.agent.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.*;

/**
 * VizService
 * ──────────
 * Delegates chart/diagram rendering to the Python Flask visualization
 * microservice (viz-service/). Renders images as base64 PNG/SVG and
 * injects them back into the document result.
 */
@Service
public class VizService {

    private static final Logger log = LoggerFactory.getLogger(VizService.class);

    @Value("${viz.service-url:http://localhost:5050}")
    private String vizUrl;

    @Value("${viz.enabled:true}")
    private boolean enabled;

    private final RestTemplate restTemplate;

    public VizService(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    // ─── Render a single chart ───────────────────────────────────────────────

    public String renderChart(String vizType, String title, List<Map<String, Object>> data) {
        if (!enabled) return null;
        return renderSingle(vizType, title, data, null);
    }

    // ─── Render a diagram ────────────────────────────────────────────────────

    public String renderDiagram(String vizType, String title, Map<String, Object> extra) {
        if (!enabled) return null;
        return renderSingle(vizType != null ? vizType : "flowchart", title, null, extra);
    }

    // ─── Batch render ────────────────────────────────────────────────────────

    public List<String> renderBatch(List<Map<String, Object>> chartSpecs) {
        if (!enabled || chartSpecs == null || chartSpecs.isEmpty()) return List.of();

        String url = vizUrl + "/render/batch";
        Map<String, Object> body = Map.of(
            "charts", chartSpecs,
            "format", "png",
            "dpi",    150,
            "width",  1200,
            "height", 700
        );

        try {
            HttpHeaders h = new HttpHeaders();
            h.setContentType(MediaType.APPLICATION_JSON);
            @SuppressWarnings("unchecked")
            ResponseEntity<Map> resp = restTemplate.exchange(
                url, HttpMethod.POST, new HttpEntity<>(body, h), Map.class);

            if (resp.getStatusCode().is2xxSuccessful() && resp.getBody() != null) {
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> results =
                    (List<Map<String, Object>>) resp.getBody().get("results");
                List<String> images = new ArrayList<>();
                if (results != null) {
                    for (var r : results) {
                        Boolean ok  = (Boolean) r.get("success");
                        String  img = (String)  r.get("image");
                        String  mime = (String) r.getOrDefault("mimeType", "image/png");
                        images.add((ok != null && ok && img != null)
                            ? "data:" + mime + ";base64," + img
                            : null);
                    }
                }
                return images;
            }
        } catch (Exception e) {
            log.warn("Batch render failed: {}", e.getMessage());
        }
        return List.of();
    }

    // ─── Health check ────────────────────────────────────────────────────────

    public boolean isReachable() {
        try {
            ResponseEntity<String> r = restTemplate.getForEntity(vizUrl + "/health", String.class);
            return r.getStatusCode().is2xxSuccessful();
        } catch (Exception e) {
            return false;
        }
    }

    // ─── Private helpers ─────────────────────────────────────────────────────

    private String renderSingle(String vizType, String title, List<Map<String, Object>> data, Map<String, Object> extra) {
        String url = vizUrl + "/render";

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("vizType", vizType != null ? vizType : "auto");
        payload.put("title",   title);
        payload.put("format",  "png");
        payload.put("dpi",     150);
        payload.put("width",   1200);
        payload.put("height",  700);

        if (data != null && !data.isEmpty())   payload.put("data",  data);
        if (extra != null && !extra.isEmpty()) payload.putAll(extra);

        try {
            HttpHeaders h = new HttpHeaders();
            h.setContentType(MediaType.APPLICATION_JSON);
            @SuppressWarnings("unchecked")
            ResponseEntity<Map> resp = restTemplate.exchange(
                url, HttpMethod.POST, new HttpEntity<>(payload, h), Map.class);

            if (resp.getStatusCode().is2xxSuccessful() && resp.getBody() != null) {
                Boolean ok  = (Boolean) resp.getBody().get("success");
                String  img = (String)  resp.getBody().get("image");
                String  mime = (String) resp.getBody().getOrDefault("mimeType", "image/png");
                if (ok != null && ok && img != null) {
                    return "data:" + mime + ";base64," + img;
                }
            }
        } catch (Exception e) {
            log.warn("Viz render failed for '{}': {}", title, e.getMessage());
        }
        return null;
    }
}
