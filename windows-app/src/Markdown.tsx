import React from 'react';

/** 轻量 Markdown 渲染：标题/列表/代码块/表格/引用/链接/加粗/行内代码。 */
function inline(text: string): React.ReactNode[] {
  const out: React.ReactNode[] = [];
  const parts = String(text).split(/(`[^`]+`)/g);
  parts.forEach((part, pi) => {
    if (part.startsWith('`') && part.endsWith('`') && part.length > 2) {
      out.push(<code key={`c${pi}`}>{part.slice(1, -1)}</code>);
      return;
    }
    const re = /\[([^\]]+)\]\(([^)\s]+)\)|\*\*([^*]+)\*\*|__([^_]+)__|\*([^*]+)\*/g;
    let last = 0;
    let m: RegExpExecArray | null;
    while ((m = re.exec(part))) {
      if (m.index > last) out.push(part.slice(last, m.index));
      if (m[1]) {
        out.push(
          <a key={`a${pi}${m.index}`} href={m[2]} onClick={(e) => {
            e.preventDefault();
            window.pocket?.openExternal?.(m![2]);
          }}>{m[1]}</a>
        );
      } else if (m[3]) {
        out.push(<strong key={`b${pi}${m.index}`}>{m[3]}</strong>);
      } else if (m[4]) {
        out.push(<strong key={`b2${pi}${m.index}`}>{m[4]}</strong>);
      } else if (m[5]) {
        out.push(<em key={`i${pi}${m.index}`}>{m[5]}</em>);
      }
      last = m.index + m[0].length;
    }
    if (last < part.length) out.push(part.slice(last));
  });
  return out;
}

export function Markdown({ text, className }: { text: string; className?: string }) {
  const lines = String(text || '').split('\n');
  const blocks: React.ReactNode[] = [];
  let i = 0;
  let key = 0;

  while (i < lines.length) {
    const line = lines[i];

    if (/^```/.test(line.trim())) {
      const buf: string[] = [];
      i++;
      while (i < lines.length && !/^```/.test(lines[i].trim())) { buf.push(lines[i]); i++; }
      i++;
      blocks.push(<pre key={key++}><code>{buf.join('\n')}</code></pre>);
      continue;
    }

    if (/^\s*\|/.test(line) && /^\s*\|[\s:|-]+\|\s*$/.test(lines[i + 1] || '')) {
      const header = line.split('|').slice(1, -1).map((c) => c.trim());
      i += 2;
      const rows: string[][] = [];
      while (i < lines.length && /^\s*\|/.test(lines[i])) {
        rows.push(lines[i].split('|').slice(1, -1).map((c) => c.trim()));
        i++;
      }
      blocks.push(
        <table key={key++}>
          <thead><tr>{header.map((h, hi) => <th key={hi}>{inline(h)}</th>)}</tr></thead>
          <tbody>{rows.map((r, ri) => <tr key={ri}>{r.map((c, ci) => <td key={ci}>{inline(c)}</td>)}</tr>)}</tbody>
        </table>
      );
      continue;
    }

    const h = /^(#{1,6})\s+(.*)$/.exec(line);
    if (h) {
      const level = Math.min(h[1].length, 3);
      const Tag = (`h${level}` as any);
      blocks.push(<Tag key={key++}>{inline(h[2])}</Tag>);
      i++;
      continue;
    }

    if (/^>\s?/.test(line)) {
      const buf: string[] = [];
      while (i < lines.length && /^>\s?/.test(lines[i])) { buf.push(lines[i].replace(/^>\s?/, '')); i++; }
      blocks.push(<blockquote key={key++}>{inline(buf.join(' '))}</blockquote>);
      continue;
    }

    if (/^\s*([-*+]|\d+\.)\s+/.test(line)) {
      const ordered = /^\s*\d+\./.test(line);
      const items: string[] = [];
      while (i < lines.length && /^\s*([-*+]|\d+\.)\s+/.test(lines[i])) {
        items.push(lines[i].replace(/^\s*([-*+]|\d+\.)\s+/, ''));
        i++;
      }
      const Tag = ordered ? 'ol' : 'ul';
      blocks.push(
        React.createElement(Tag, { key: key++ },
          items.map((it, ii) => <li key={ii}>{inline(it)}</li>))
      );
      continue;
    }

    if (/^\s*([-*_])\1{2,}\s*$/.test(line)) { blocks.push(<hr key={key++} />); i++; continue; }

    if (!line.trim()) { i++; continue; }

    const buf: string[] = [];
    while (i < lines.length && lines[i].trim() &&
      !/^```/.test(lines[i].trim()) &&
      !/^(#{1,6})\s/.test(lines[i]) &&
      !/^\s*>/.test(lines[i]) &&
      !/^\s*([-*+]|\d+\.)\s+/.test(lines[i]) &&
      !/^\s*\|/.test(lines[i])) {
      buf.push(lines[i]);
      i++;
    }
    blocks.push(<p key={key++}>{inline(buf.join(' '))}</p>);
  }

  return <div className={className || 'md'}>{blocks}</div>;
}
