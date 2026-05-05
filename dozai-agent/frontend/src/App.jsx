import { useState } from 'react';
import StatusBar       from './components/StatusBar';
import GeneratorPanel  from './components/GeneratorPanel';
import DocumentPreview from './components/DocumentPreview';

export default function App() {
  const [result,  setResult]  = useState(null);
  const [loading, setLoading] = useState(false);

  return (
    <div style={{ display: 'flex', flexDirection: 'column', height: '100vh', background: '#080808' }}>
      <StatusBar />

      <div style={{ flex: 1, display: 'flex', overflow: 'hidden' }}>
        <GeneratorPanel onResult={setResult} onLoading={setLoading} />

        {/* Preview / placeholder */}
        {result ? (
          <DocumentPreview result={result} />
        ) : (
          <div style={{
            flex: 1, display: 'flex', flexDirection: 'column',
            alignItems: 'center', justifyContent: 'center',
            gap: 24, color: '#1a1a1a',
          }}>
            {loading ? (
              <>
                <div style={{
                  width: 48, height: 48, border: '2px solid #1B4ED8',
                  borderTopColor: 'transparent', borderRadius: '50%',
                  animation: 'spin 0.9s linear infinite',
                }} />
                <p style={{ fontFamily: "'Syne',sans-serif", fontSize: 13, color: '#333' }}>
                  Generating document…
                </p>
              </>
            ) : (
              <>
                <svg width="80" height="80" viewBox="0 0 80 80" fill="none">
                  <rect width="80" height="80" rx="16" fill="#111" />
                  <rect x="20" y="22" width="40" height="5" rx="2" fill="#1e1e1e" />
                  <rect x="20" y="34" width="32" height="4" rx="2" fill="#1e1e1e" />
                  <rect x="20" y="44" width="36" height="4" rx="2" fill="#1e1e1e" />
                  <rect x="20" y="54" width="28" height="4" rx="2" fill="#1e1e1e" />
                </svg>
                <p style={{ fontFamily: "'DM Serif Display',serif", fontSize: 22, color: '#2a2a2a', fontWeight: 400 }}>
                  Your document will appear here
                </p>
                <p style={{ fontFamily: "'Syne',sans-serif", fontSize: 12, color: '#222' }}>
                  Enter a prompt and press Generate
                </p>
              </>
            )}
          </div>
        )}
      </div>

      <style>{`@keyframes spin{from{transform:rotate(0deg)}to{transform:rotate(360deg)}}`}</style>
    </div>
  );
}
