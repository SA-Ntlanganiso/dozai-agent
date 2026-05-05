import { useState, useEffect } from 'react';
import { health } from '../config/api';

export default function StatusBar() {
  const [status, setStatus] = useState(null);

  useEffect(() => {
    const check = () =>
      health()
        .then(d => setStatus(d))
        .catch(() => setStatus({ ollamaOnline: false, vizOnline: false }));
    check();
    const id = setInterval(check, 30_000);
    return () => clearInterval(id);
  }, []);

  const dot = (on) => (
    <span style={{
      display: 'inline-block', width: 7, height: 7,
      borderRadius: '50%', background: on ? '#22c55e' : '#ef4444',
      boxShadow: on ? '0 0 6px #22c55e88' : 'none',
    }} />
  );

  return (
    <div style={{
      display: 'flex', alignItems: 'center', gap: 20,
      padding: '6px 20px', background: '#0D0D0D',
      borderBottom: '1px solid #1a1a1a',
      fontSize: 11, fontFamily: "'Syne', sans-serif", color: '#555',
      letterSpacing: '0.04em',
    }}>
      <span style={{ color: '#333', fontWeight: 700, letterSpacing: '0.1em' }}>DOZAI AGENT</span>
      <span style={{ flex: 1 }} />
      {status ? (
        <>
          <span style={{ display: 'flex', alignItems: 'center', gap: 6 }}>
            {dot(status.ollamaOnline)} OLLAMA GPU
          </span>
          <span style={{ display: 'flex', alignItems: 'center', gap: 6 }}>
            {dot(status.vizOnline)} VIZ SERVICE
          </span>
          <span style={{ display: 'flex', alignItems: 'center', gap: 6 }}>
            {dot(true)} BACKEND
          </span>
        </>
      ) : (
        <span style={{ color: '#333' }}>connecting…</span>
      )}
    </div>
  );
}
