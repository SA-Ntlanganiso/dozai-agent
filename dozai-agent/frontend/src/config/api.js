import axios from 'axios';

const BASE = import.meta.env.VITE_API_URL || '';

export const api = axios.create({
  baseURL: BASE,
  timeout: 180_000,   // 3-min for Ollama inference
  headers: { 'Content-Type': 'application/json' },
});

// ─── Document generation ─────────────────────────────────────────────────────
export const generateDocument = (payload) =>
  api.post('/api/documents/generate', payload).then(r => r.data);

// ─── Ollama ───────────────────────────────────────────────────────────────────
export const ollamaStatus    = () => api.get('/api/ollama/status').then(r => r.data);
export const ollamaGenerate  = (prompt, model) =>
  api.post('/api/ollama/generate', { prompt, model }).then(r => r.data);

// ─── Viz ─────────────────────────────────────────────────────────────────────
export const vizStatus  = () => api.get('/api/viz/status').then(r => r.data);
export const renderViz  = (payload) =>
  api.post('/api/viz/render', payload).then(r => r.data);

// ─── Health ───────────────────────────────────────────────────────────────────
export const health = () => api.get('/api/health').then(r => r.data);
