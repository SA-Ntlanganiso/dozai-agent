package com.dozai.agent.model;

import java.util.List;
import java.util.Map;

// ─── Inbound ─────────────────────────────────────────────────────────────────

public class DocumentRequest {
    private String prompt;
    private String format;           // "document" | "report" | "summary" | "analysis"
    private String provider;         // "gemini" | "ollama"
    private String ollamaModel;      // override default model (e.g. "mistral", "phi3")
    private boolean generateCharts;
    private boolean generateDiagrams;

    // getters/setters
    public String getPrompt()            { return prompt; }
    public void   setPrompt(String p)    { prompt = p; }
    public String getFormat()            { return format; }
    public void   setFormat(String f)    { format = f; }
    public String getProvider()          { return provider; }
    public void   setProvider(String p)  { provider = p; }
    public String getOllamaModel()       { return ollamaModel; }
    public void   setOllamaModel(String m){ ollamaModel = m; }
    public boolean isGenerateCharts()    { return generateCharts; }
    public void setGenerateCharts(boolean g){ generateCharts = g; }
    public boolean isGenerateCharts(boolean b){ return generateCharts; }
    public boolean isGenerateDiagrams()  { return generateDiagrams; }
    public void setGenerateDiagrams(boolean g){ generateDiagrams = g; }
}
