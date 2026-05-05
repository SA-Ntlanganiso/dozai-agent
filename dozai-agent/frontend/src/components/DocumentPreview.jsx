import { useEffect, useRef, useState } from 'react';
import { Download, Copy, Check } from 'lucide-react';

// ── Minimal markdown → HTML ───────────────────────────────────────────────────
const esc = s => String(s).replace(/&/g,'&amp;').replace(/</g,'&lt;').replace(/>/g,'&gt;');
const MONO = "'JetBrains Mono', monospace";

function inl(t) {
  return t
    .replace(/\*\*([^*\n]+?)\*\*/g, '<strong>$1</strong>')
    .replace(/\*([^*\n]+?)\*/g, '<em>$1</em>')
    .replace(/`([^`\n]+)`/g, `<code style="font-family:${MONO};font-size:11px;background:#1a1a1a;color:#7dd3fc;padding:2px 6px;border-radius:3px;">$1</code>`)
    .replace(/\[([^\]]+)\]\(([^)]+)\)/g, '<a href="$2" style="color:#60a5fa;">$1</a>');
}

function md2html(md) {
  if (!md) return '';
  const lines = md.split('\n');
  const out = [];
  let i = 0;
  while (i < lines.length) {
    const line = lines[i].replace(/\s+$/, '');

    if (line.startsWith('```')) {
      let code = ''; i++;
      while (i < lines.length && !lines[i].startsWith('```')) { code += esc(lines[i]) + '\n'; i++; }
      out.push(`<pre style="font-family:${MONO};font-size:11px;background:#111;border:1px solid #222;padding:16px;border-radius:8px;overflow-x:auto;margin:16px 0;">${code.trimEnd()}</pre>`);
      i++; continue;
    }

    const hm = line.match(/^(#{1,6})\s+(.+)$/);
    if (hm) {
      const l = hm[1].length;
      const sizes = ['28px','22px','17px','14px','13px','12px'];
      const topM  = ['40px','32px','24px','16px','12px','10px'];
      out.push(`<h${l} style="font-family:'DM Serif Display',serif;font-size:${sizes[l-1]};font-weight:400;color:#F0EDEA;margin:${topM[l-1]} 0 10px;${l<=2?'border-bottom:1px solid #1f1f1f;padding-bottom:8px;':''}">${inl(hm[2])}</h${l}>`);
      i++; continue;
    }

    if (/^[-*]\s/.test(line)) {
      out.push('<ul style="margin:10px 0 16px;padding-left:0;list-style:none;">');
      while (i < lines.length && /^[-*]\s/.test(lines[i])) {
        const t = lines[i].replace(/^[-*]\s/, '');
        out.push(`<li style="display:flex;gap:10px;margin:5px 0;color:#b0aba5;"><span style="color:#2563eb;">›</span><span>${inl(t)}</span></li>`);
        i++;
      }
      out.push('</ul>'); continue;
    }

    if (/^\d+\.\s/.test(line)) {
      out.push('<ol style="margin:10px 0 16px;padding-left:0;list-style:none;">');
      let n = 1;
      while (i < lines.length && /^\d+\.\s/.test(lines[i])) {
        const t = lines[i].replace(/^\d+\.\s/, '');
        out.push(`<li style="display:flex;gap:12px;margin:5px 0;color:#b0aba5;"><span style="color:#555;min-width:18px;">${n++}.</span><span>${inl(t)}</span></li>`);
        i++;
      }
      out.push('</ol>'); continue;
    }

    if (line.trim() === '---' || line.trim() === '***') {
      out.push('<hr style="border:none;border-top:1px solid #1f1f1f;margin:24px 0;" />');
      i++; continue;
    }

    if (line.trim() === '') { i++; continue; }

    let p = '';
    while (i < lines.length && lines[i].trim() !== '' && !lines[i].startsWith('#') && !lines[i].startsWith('```') && !/^[-*\d]/.test(lines[i])) {
      p += (p ? ' ' : '') + lines[i].replace(/\s+$/, ''); i++;
    }
    if (p) out.push(`<p style="margin:0 0 14px;line-height:1.9;color:#b0aba5;">${inl(p)}</p>`);
  }
  return out.join('\n');
}

// ── Chart injector ────────────────────────────────────────────────────────────
function injectCharts(html, charts) {
  if (!html || !charts?.length) return html;
  let result = html;
  for (const chart of charts) {
    const patterns = [
      new RegExp(`\\[CHART:\\s*${chart.title?.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')}\\s*\\]`, 'gi'),
      new RegExp(`\\{\\{CHART:${chart.chartIndex}\\}\\}`, 'g'),
    ];
    const img = chart.renderedImage
      ? `<div style="margin:24px 0;"><p style="font-family:'Syne',sans-serif;font-size:11px;color:#555;margin-bottom:8px;text-transform:uppercase;letter-spacing:.06em;">📊 ${esc(chart.title || 'Chart')}</p><img src="${chart.renderedImage}" style="max-width:100%;border-radius:8px;border:1px solid #1a1a1a;" /></div>`
      : `<div style="margin:24px 0;padding:16px;background:#111;border-radius:8px;border:1px solid #1a1a1a;font-family:'Syne',sans-serif;font-size:12px;color:#555;">📊 ${esc(chart.title || 'Chart')} — chart rendering pending</div>`;
    for (const p of patterns) result = result.replace(p, img);
  }
  return result;
}

// ─── Component ────────────────────────────────────────────────────────────────
export default function DocumentPreview({ result }) {
  const [copied, setCopied] = useState(false);
  const contentRef = useRef(null);

  const htmlBody = injectCharts(md2html(result?.markdownContent), result?.charts);

  const copyMarkdown = () => {
    navigator.clipboard.writeText(result?.markdownContent || '');
    setCopied(true);
    setTimeout(() => setCopied(false), 2000);
  };

  const downloadHtml = () => {
    const html = `<!DOCTYPE html><html><head><meta charset="utf-8"><title>${esc(result.description || 'Document')}</title>
<link href="https://fonts.googleapis.com/css2?family=DM+Serif+Display&family=Syne:wght@400;600&display=swap" rel="stylesheet">
<style>body{background:#080808;color:#b0aba5;font-family:Syne,sans-serif;max-width:800px;margin:60px auto;padding:0 40px;line-height:1.9;}
h1,h2,h3{font-family:'DM Serif Display',serif;color:#F0EDEA;font-weight:400;}</style>
</head><body>${contentRef.current?.innerHTML || ''}</body></html>`;
    const a = document.createElement('a');
    a.href = URL.createObjectURL(new Blob([html], {type:'text/html'}));
    a.download = `dozai_${Date.now()}.html`;
    a.click();
  };

  if (!result) return null;

  return (
    <div style={{
      flex: 1, display: 'flex', flexDirection: 'column',
      background: '#080808', borderLeft: '1px solid #141414',
    }}>
      {/* Header */}
      <div style={{
        display: 'flex', alignItems: 'center', justifyContent: 'space-between',
        padding: '12px 24px', borderBottom: '1px solid #141414', background: '#0a0a0a',
      }}>
        <div>
          <p style={{ fontSize: 10, color: '#444', letterSpacing: '.08em', marginBottom: 3, fontFamily: "'Syne', sans-serif" }}>
            {result.aiProvider} · {result.wordCount?.toLocaleString()} words · {result.processingTime}ms
          </p>
          <h2 style={{ fontSize: 15, fontWeight: 600, color: '#e0ddd8', fontFamily: "'Syne', sans-serif" }}>
            {result.description}
          </h2>
        </div>
        <div style={{ display: 'flex', gap: 8 }}>
          <button onClick={copyMarkdown} style={btnStyle('#1a1a1a')}>
            {copied ? <Check size={13} color="#22c55e" /> : <Copy size={13} />}
            <span>{copied ? 'Copied' : 'Copy MD'}</span>
          </button>
          <button onClick={downloadHtml} style={btnStyle('#1B4ED8', '#fff')}>
            <Download size={13} />
            <span>Download</span>
          </button>
        </div>
      </div>

      {/* Document body */}
      <div style={{ flex: 1, overflowY: 'auto', padding: '48px 64px', background: '#080808' }}>
        <div
          ref={contentRef}
          dangerouslySetInnerHTML={{ __html: htmlBody }}
          style={{ maxWidth: 720, margin: '0 auto' }}
        />
      </div>
    </div>
  );
}

const btnStyle = (bg, color = '#aaa') => ({
  display: 'flex', alignItems: 'center', gap: 6,
  padding: '7px 14px', borderRadius: 6, border: 'none',
  background: bg, color, cursor: 'pointer',
  fontFamily: "'Syne', sans-serif", fontSize: 12, fontWeight: 600,
});
