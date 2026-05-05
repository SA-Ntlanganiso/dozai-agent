import { useState, useEffect } from 'react';
import { Zap, Cpu, FileText, BarChart2, ChevronDown, Loader } from 'lucide-react';
import { generateDocument, ollamaStatus } from '../config/api';

const FORMATS = ['document', 'report', 'summary', 'analysis', 'proposal', 'brief'];

const EXAMPLES = [
  'Write a technical report on the impact of AMD ROCm on open-source AI workloads.',
  'Summarize the key differences between transformer architectures: BERT vs GPT vs T5.',
  'Create a business proposal for an AI-powered document intelligence platform.',
  'Analyse the current state of large language model fine-tuning techniques.',
  'Write a research report on edge AI inference optimization strategies.',
];

export default function GeneratorPanel({ onResult, onLoading }) {
  const [prompt,         setPrompt]         = useState('');
  const [format,         setFormat]         = useState('document');
  const [provider,       setProvider]       = useState('gemini');
  const [ollamaModel,    setOllamaModel]    = useState('');
  const [availModels,    setAvailModels]    = useState([]);
  const [ollamaOnline,   setOllamaOnline]   = useState(false);
  const [generateCharts, setGenerateCharts] = useState(true);
  const [loading,        setLoading]        = useState(false);
  const [error,          setError]          = useState('');

  // Poll Ollama status
  useEffect(() => {
    ollamaStatus()
      .then(d => {
        setOllamaOnline(d.reachable);
        if (d.models?.length) setAvailModels(d.models);
      })
      .catch(() => setOllamaOnline(false));
  }, []);

  const submit = async () => {
    if (!prompt.trim()) return;
    setLoading(true); setError(''); onLoading(true);
    try {
      const data = await generateDocument({
        prompt, format, provider, ollamaModel, generateCharts,
      });
      if (data.success) onResult(data);
      else setError(data.error || 'Generation failed');
    } catch (e) {
      setError(e.response?.data?.error || e.message || 'Request failed');
    } finally {
      setLoading(false); onLoading(false);
    }
  };

  return (
    <div style={{
      width: 400, display: 'flex', flexDirection: 'column',
      background: '#0a0a0a', borderRight: '1px solid #141414',
      padding: '32px 24px', gap: 20, overflowY: 'auto',
    }}>
      {/* Brand */}
      <div style={{ marginBottom: 8 }}>
        <h1 style={{
          fontFamily: "'DM Serif Display', serif", fontSize: 32,
          fontWeight: 400, color: '#F0EDEA', letterSpacing: '-0.02em', lineHeight: 1.1,
        }}>
          DoZAI<br />
          <span style={{ fontStyle: 'italic', color: '#444' }}>Agent</span>
        </h1>
        <p style={{ fontSize: 11, color: '#444', marginTop: 8, fontFamily: "'Syne', sans-serif", letterSpacing: '.04em' }}>
          Gemini · Ollama GPU · Python Viz
        </p>
      </div>

      {/* Provider selector */}
      <div>
        <label style={labelStyle}>AI Provider</label>
        <div style={{ display: 'flex', gap: 8, marginTop: 6 }}>
          {[
            { id: 'gemini', label: 'Gemini', icon: <Zap size={13} /> },
            { id: 'ollama', label: 'Ollama GPU', icon: <Cpu size={13} />, disabled: !ollamaOnline },
          ].map(p => (
            <button
              key={p.id}
              onClick={() => !p.disabled && setProvider(p.id)}
              disabled={p.disabled}
              style={{
                flex: 1, display: 'flex', alignItems: 'center', justifyContent: 'center',
                gap: 6, padding: '9px 0', borderRadius: 8,
                border: provider === p.id ? '1px solid #1B4ED8' : '1px solid #1e1e1e',
                background: provider === p.id ? '#0f172a' : '#111',
                color: p.disabled ? '#333' : provider === p.id ? '#60a5fa' : '#666',
                cursor: p.disabled ? 'not-allowed' : 'pointer',
                fontFamily: "'Syne', sans-serif", fontSize: 12, fontWeight: 600,
                transition: 'all .15s',
              }}
            >
              {p.icon} {p.label}
              {p.id === 'ollama' && !ollamaOnline && (
                <span style={{ fontSize: 9, color: '#ef4444' }}>offline</span>
              )}
            </button>
          ))}
        </div>
      </div>

      {/* Ollama model (when selected + online) */}
      {provider === 'ollama' && ollamaOnline && availModels.length > 0 && (
        <div>
          <label style={labelStyle}>Model</label>
          <div style={{ position: 'relative', marginTop: 6 }}>
            <select
              value={ollamaModel}
              onChange={e => setOllamaModel(e.target.value)}
              style={selectStyle}
            >
              <option value="">Default</option>
              {availModels.map(m => <option key={m} value={m}>{m}</option>)}
            </select>
            <ChevronDown size={12} style={{ position: 'absolute', right: 10, top: '50%', transform: 'translateY(-50%)', color: '#444', pointerEvents: 'none' }} />
          </div>
        </div>
      )}

      {/* Format */}
      <div>
        <label style={labelStyle}>Format</label>
        <div style={{ position: 'relative', marginTop: 6 }}>
          <select value={format} onChange={e => setFormat(e.target.value)} style={selectStyle}>
            {FORMATS.map(f => <option key={f} value={f}>{f.charAt(0).toUpperCase() + f.slice(1)}</option>)}
          </select>
          <ChevronDown size={12} style={{ position: 'absolute', right: 10, top: '50%', transform: 'translateY(-50%)', color: '#444', pointerEvents: 'none' }} />
        </div>
      </div>

      {/* Prompt */}
      <div style={{ flex: 1, display: 'flex', flexDirection: 'column' }}>
        <label style={labelStyle}>Prompt</label>
        <textarea
          value={prompt}
          onChange={e => setPrompt(e.target.value)}
          placeholder="Describe what you want to generate…"
          onKeyDown={e => { if (e.key === 'Enter' && (e.metaKey || e.ctrlKey)) submit(); }}
          style={{
            flex: 1, minHeight: 160, marginTop: 6,
            background: '#111', border: '1px solid #1e1e1e',
            borderRadius: 8, padding: '12px 14px',
            color: '#d0cdc9', fontFamily: "'Syne', sans-serif",
            fontSize: 13, lineHeight: 1.7, resize: 'vertical',
            outline: 'none',
          }}
        />
        {/* Example prompts */}
        <div style={{ marginTop: 8 }}>
          <p style={{ fontSize: 10, color: '#333', marginBottom: 5, letterSpacing: '.04em' }}>EXAMPLES</p>
          {EXAMPLES.slice(0, 3).map((ex, i) => (
            <button key={i} onClick={() => setPrompt(ex)} style={{
              display: 'block', width: '100%', textAlign: 'left',
              padding: '5px 0', background: 'none', border: 'none',
              color: '#444', cursor: 'pointer', fontSize: 11,
              fontFamily: "'Syne', sans-serif", lineHeight: 1.5,
              borderBottom: '1px solid #141414',
              transition: 'color .15s',
            }}
              onMouseEnter={e => e.target.style.color = '#777'}
              onMouseLeave={e => e.target.style.color = '#444'}
            >
              {ex.length > 72 ? ex.slice(0, 70) + '…' : ex}
            </button>
          ))}
        </div>
      </div>

      {/* Options */}
      <label style={{ display: 'flex', alignItems: 'center', gap: 10, cursor: 'pointer' }}>
        <input type="checkbox" checked={generateCharts} onChange={e => setGenerateCharts(e.target.checked)}
          style={{ accentColor: '#1B4ED8' }} />
        <span style={{ fontSize: 12, color: '#666', fontFamily: "'Syne', sans-serif", display: 'flex', alignItems: 'center', gap: 5 }}>
          <BarChart2 size={12} /> Generate charts via Python viz
        </span>
      </label>

      {/* Error */}
      {error && (
        <div style={{ padding: '10px 14px', background: '#1a0808', border: '1px solid #3a1a1a', borderRadius: 8, fontSize: 12, color: '#f87171', fontFamily: "'Syne', sans-serif" }}>
          {error}
        </div>
      )}

      {/* Submit */}
      <button
        onClick={submit}
        disabled={loading || !prompt.trim()}
        style={{
          padding: '14px', borderRadius: 10, border: 'none',
          background: loading || !prompt.trim() ? '#111' : '#1B4ED8',
          color: loading || !prompt.trim() ? '#333' : '#fff',
          cursor: loading || !prompt.trim() ? 'not-allowed' : 'pointer',
          fontFamily: "'Syne', sans-serif", fontSize: 14, fontWeight: 700,
          letterSpacing: '.04em', display: 'flex', alignItems: 'center',
          justifyContent: 'center', gap: 8, transition: 'all .2s',
        }}
      >
        {loading ? (
          <><Loader size={15} style={{ animation: 'spin 1s linear infinite' }} /> Generating…</>
        ) : (
          <><FileText size={15} /> Generate  <span style={{ opacity: .5, fontWeight: 400, fontSize: 11 }}>⌘↵</span></>
        )}
      </button>

      <style>{`@keyframes spin { from{transform:rotate(0deg)} to{transform:rotate(360deg)} }`}</style>
    </div>
  );
}

const labelStyle = {
  fontSize: 10, color: '#555', letterSpacing: '.08em',
  textTransform: 'uppercase', fontFamily: "'Syne', sans-serif",
};

const selectStyle = {
  width: '100%', padding: '9px 32px 9px 12px',
  background: '#111', border: '1px solid #1e1e1e',
  borderRadius: 8, color: '#d0cdc9',
  fontFamily: "'Syne', sans-serif", fontSize: 13,
  appearance: 'none', outline: 'none', cursor: 'pointer',
};
