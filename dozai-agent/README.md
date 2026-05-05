# DOZAI Agent

Minimal full-stack AI document generator with:

- **Spring Boot** backend — routes between Gemini and Ollama
- **Ollama** running on a remote **AMD GPU** Ubuntu server, accessed via tunnel
- **Google Gemini** for cloud-based generation
- **Python Flask** viz microservice — renders charts/diagrams as PNG
- **React + Vite** frontend — dark editorial UI

```
┌──────────────────────────────────────────────────────┐
│                 React Frontend :5173                 │
└──────────────────┬───────────────────────────────────┘
                   │ REST
┌──────────────────▼───────────────────────────────────┐
│              Spring Boot :8080                       │
│   ┌──────────────┐   ┌──────────────┐               │
│   │ GeminiService│   │ OllamaService│               │
│   └──────┬───────┘   └──────┬───────┘               │
└──────────┼────────────────── ┼──────────────────────┘
           │                  │ HTTP (tunnel)
    Gemini API          ┌──────▼────────────────────┐
                        │  Remote AMD GPU Ubuntu    │
                        │  Ollama  :11434           │
                        │  ROCm-accelerated         │
                        └───────────────────────────┘
           ┌──────────────────────────────────────────┐
           │        Python Viz Service :5050          │
           │  matplotlib / networkx / numpy           │
           └──────────────────────────────────────────┘
```

---

## Quick Start

### 1 — Environment variables

Copy `.env.example` to `.env`:

```bash
cp .env.example .env
```

Edit `.env`:

```env
GEMINI_API_KEY=your-google-gemini-api-key

# URL of your Ollama tunnel (see tunnel options below)
OLLAMA_TUNNEL_URL=http://localhost:11434
OLLAMA_MODEL=llama3
```

### 2 — AMD GPU tunnel (choose one)

#### A) SSH local port forward (simplest)
```bash
# Run on your LOCAL machine:
ssh -N -L 11434:localhost:11434 user@YOUR_GPU_SERVER_IP
# Then set: OLLAMA_TUNNEL_URL=http://localhost:11434
```

#### B) Cloudflared (public URL, no firewall config needed)
```bash
# On GPU server:
curl -L --output cloudflared https://github.com/cloudflare/cloudflared/releases/latest/download/cloudflared-linux-amd64
chmod +x cloudflared
./cloudflared tunnel --url http://localhost:11434
# Copy the printed URL → OLLAMA_TUNNEL_URL=https://xxxx.trycloudflare.com
```

#### C) Ngrok
```bash
# On GPU server:
ngrok http 11434
# Copy https URL → OLLAMA_TUNNEL_URL=https://xxxx.ngrok-free.app
```

### 3 — Ollama on AMD GPU Ubuntu server

```bash
# Install Ollama (auto-detects ROCm for AMD GPUs)
curl -fsSL https://ollama.ai/install.sh | sh

# Pull a model
ollama pull llama3        # ~4.7 GB
# or
ollama pull mistral       # ~4.1 GB
ollama pull phi3          # ~2.3 GB  (fast on modest GPUs)

# Start server (binds to all interfaces for tunnel)
OLLAMA_HOST=0.0.0.0 ollama serve
```

AMD ROCm note: Ollama's install script automatically detects RX 6000/7000 series
and CDNA MI-series cards via ROCm. Verify GPU is used: `rocm-smi`

### 4 — Run with Docker Compose

```bash
docker compose up --build
```

- Frontend: http://localhost:5173
- Backend:  http://localhost:8080
- Viz:      http://localhost:5050

### 5 — Run manually (dev)

**Backend:**
```bash
cd backend
GEMINI_API_KEY=xxx OLLAMA_TUNNEL_URL=http://localhost:11434 \
  mvn spring-boot:run
```

**Viz service:**
```bash
cd viz-service
pip install -r requirements.txt
python app.py
```

**Frontend:**
```bash
cd frontend
npm install
npm run dev
```

---

## API Reference

### `POST /api/documents/generate`
```json
{
  "prompt": "Write a report on AMD ROCm",
  "format": "report",
  "provider": "gemini",       // or "ollama"
  "ollamaModel": "llama3",    // optional override
  "generateCharts": true
}
```

### `GET /api/ollama/status`
Returns tunnel reachability + available models.

### `POST /api/ollama/generate`
```json
{ "prompt": "...", "model": "mistral" }
```

### `POST /api/viz/render`
```json
{
  "vizType": "bar",
  "title": "My Chart",
  "data": [{"label":"Q1","value":42}]
}
```
Supported viz types: `bar`, `line`, `pie`, `donut`, `scatter`, `histogram`,
`heatmap`, `area`, `funnel`, `flowchart`, `timeline`, `mind_map`, `network_graph`

### `GET /api/health`
System health: backend + Ollama tunnel + viz service.

---

## Project Structure

```
dozai-agent/
├── backend/                    Spring Boot
│   ├── pom.xml
│   └── src/main/java/com/dozai/agent/
│       ├── DoZaiAgentApplication.java
│       ├── config/AppConfig.java        (CORS, RestTemplates)
│       ├── controller/DocumentController.java
│       ├── model/{DocumentRequest,DocumentResult}.java
│       └── service/
│           ├── GeminiService.java       (Gemini API client)
│           ├── OllamaService.java       (AMD GPU tunnel client)
│           └── VizService.java          (Python viz caller)
├── viz-service/                Python Flask
│   ├── app.py
│   ├── requirements.txt
│   └── renderers/charts.py     (matplotlib renderers)
├── frontend/                   React + Vite
│   └── src/
│       ├── App.jsx
│       ├── config/api.js
│       └── components/
│           ├── StatusBar.jsx
│           ├── GeneratorPanel.jsx
│           └── DocumentPreview.jsx
└── docker-compose.yml
```
