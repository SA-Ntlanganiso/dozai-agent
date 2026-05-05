package com.dozai.agent.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class DocumentResult {
    private boolean success;
    private String  markdownContent;
    private String  description;
    private String  format;
    private String  aiProvider;
    private int     wordCount;
    private long    processingTime;
    private String  error;
    private List<Map<String, Object>> charts    = new ArrayList<>();
    private List<Map<String, Object>> diagrams  = new ArrayList<>();

    // ─── Static factories ────────────────────────────────────────────────────

    public static DocumentResult ok(String markdown, String desc, String provider, String format, long ms) {
        var r = new DocumentResult();
        r.success         = true;
        r.markdownContent = markdown;
        r.description     = desc;
        r.aiProvider      = provider;
        r.format          = format;
        r.processingTime  = ms;
        r.wordCount       = markdown == null ? 0 : markdown.split("\\s+").length;
        return r;
    }

    public static DocumentResult fail(String error) {
        var r = new DocumentResult();
        r.success = false;
        r.error   = error;
        return r;
    }

    // ─── Getters / Setters ───────────────────────────────────────────────────

    public boolean isSuccess()                             { return success; }
    public String  getMarkdownContent()                    { return markdownContent; }
    public String  getDescription()                        { return description; }
    public String  getFormat()                             { return format; }
    public String  getAiProvider()                         { return aiProvider; }
    public int     getWordCount()                          { return wordCount; }
    public long    getProcessingTime()                     { return processingTime; }
    public String  getError()                              { return error; }
    public List<Map<String, Object>> getCharts()           { return charts; }
    public void    setCharts(List<Map<String, Object>> c)  { charts = c; }
    public List<Map<String, Object>> getDiagrams()         { return diagrams; }
    public void    setDiagrams(List<Map<String, Object>> d){ diagrams = d; }
}
