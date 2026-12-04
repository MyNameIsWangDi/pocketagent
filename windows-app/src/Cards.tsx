import React from 'react';
import type { CardPayload } from './types';
import { Markdown } from './Markdown';
import { IcChevron, IcLink } from './icons';

/* ==================================================== mini app UI renderer */

const NODE = (n: any): React.CSSProperties => {
  const s: React.CSSProperties = {};
  if (n.bg) s.background = n.bg;
  if (n.color) s.color = n.color;
  if (n.radius !== undefined) s.borderRadius = n.radius;
  if (n.border) s.border = `${n.borderWidth ?? 1}px solid ${n.border}`;
  if (n.shadow) s.boxShadow = `0 ${n.shadow}px ${n.shadow * 2.4}px rgba(46,52,110,.12)`;
  if (n.opacity !== undefined) s.opacity = n.opacity;
  if (n.padding !== undefined) s.padding = n.padding;
  if (n.paddingX !== undefined) { s.paddingLeft = n.paddingX; s.paddingRight = n.paddingX; }
  if (n.paddingY !== undefined) { s.paddingTop = n.paddingY; s.paddingBottom = n.paddingY; }
  if (n.width !== undefined) s.width = n.width;
  if (n.height !== undefined) s.height = n.height;
  if (n.size !== undefined) s.fontSize = n.size;
  if (n.fontWeight === 'bold' || n.weight === 'bold') s.fontWeight = 700;
  else if (n.fontWeight === 'medium' || n.weight === 'medium') s.fontWeight = 600;
  if (n.italic) s.fontStyle = 'italic';
  if (n.textAlign) s.textAlign = n.textAlign === 'start' ? 'left' : n.textAlign === 'end' ? 'right' : n.textAlign;
  if (n.lineHeight) s.lineHeight = n.lineHeight;
  if (n.gradient) {
    const [a, b] = String(n.gradient).split(',');
    s.background = `linear-gradient(135deg, ${a?.trim()}, ${b?.trim() || a?.trim()})`;
  }
  return s;
};

const box = (n: any, extra: React.CSSProperties = {}): React.CSSProperties => {
  const dir = n.type === 'row' ? 'row' : 'column';
  const justifyMap: Record<string, string> = {
    start: 'flex-start', center: 'center', end: 'flex-end',
    between: 'space-between', around: 'space-around', evenly: 'space-evenly'
  };
  const alignMap: Record<string, string> = { start: 'flex-start', center: 'center', end: 'flex-end', stretch: 'stretch' };
  const s: React.CSSProperties = Object.assign({
    display: 'flex',
    flexDirection: dir as any,
    gap: n.gap ?? 8,
    justifyContent: justifyMap[n.justify || 'start'] || 'flex-start',
    alignItems: alignMap[n.align || (n.type === 'row' ? 'center' : 'stretch')] || 'stretch'
  }, NODE(n), extra);
  if (n.flex) s.flex = n.flex;
  if (n.scroll) { s.overflowY = 'auto'; s.maxHeight = n.height || 420; }
  if (n.type === 'grid') {
    s.display = 'grid';
    s.gridTemplateColumns = `repeat(${n.columns || 2}, minmax(0, 1fr))`;
  }
  return s;
};

function UiNodeView({ node, onAction }: { node: any; onAction?: (a: string, v?: any) => void }) {
  if (!node) return null;
  const t = node.type || 'text';
  const children = (node.children || []).map((c: any, i: number) => (
    <UiNodeView key={i} node={c} onAction={onAction} />
  ));

  switch (t) {
    case 'column': case 'row': case 'grid': case 'stack': case 'center': case 'scroll':
      return (
        <div style={box(t === 'center' ? { ...node, align: 'center', justify: 'center' } : node,
          t === 'scroll' ? { overflowY: 'auto', maxHeight: node.height || 420 } : {})}>
          {children}
        </div>
      );
    case 'card': case 'surface':
      return (
        <div style={box(node, {
          background: node.bg || 'var(--surface)',
          border: `1px solid ${node.border || 'var(--border-soft)'}`,
          borderRadius: node.radius ?? 18,
          padding: node.padding ?? 14,
          boxShadow: '0 2px 10px rgba(46,52,110,.05)'
        })}>{children}</div>
      );
    case 'title': return <div style={Object.assign({ fontSize: 19, fontWeight: 700, letterSpacing: '-0.3px' }, NODE(node))}>{node.text || node.value}</div>;
    case 'label': return <div style={Object.assign({ fontSize: 12, color: 'var(--text-2)', fontWeight: 600 }, NODE(node))}>{node.text || node.value}</div>;
    case 'text': return <div style={Object.assign({ fontSize: 13.5, lineHeight: 1.65 }, NODE(node))}>{node.text || node.value || ''}</div>;
    case 'emoji': return <div style={Object.assign({ fontSize: node.size || 26 }, NODE(node))}>{node.emoji || node.text}</div>;
    case 'badge': case 'tag': {
      const accent = node.color || 'var(--brand)';
      return (
        <span style={Object.assign({
          display: 'inline-flex', alignItems: 'center', gap: 4,
          fontSize: 11, fontWeight: 650, padding: '2px 9px', borderRadius: 99,
          background: t === 'badge' ? 'var(--brand-soft)' : 'var(--surface-2)',
          color: accent
        }, NODE(node))}>{node.text || node.label}</span>
      );
    }
    case 'button': {
      const variant = node.variant || 'primary';
      const base: React.CSSProperties = {
        display: 'inline-flex', alignItems: 'center', justifyContent: 'center', gap: 6,
        padding: '9px 16px', borderRadius: node.radius ?? 12, fontSize: 13, fontWeight: 620,
        cursor: 'pointer', border: '1px solid transparent', width: node.width || undefined
      };
      const skin: React.CSSProperties =
        variant === 'primary' ? { background: node.accent || 'linear-gradient(135deg,var(--brand-2),var(--brand))', color: '#fff' }
          : variant === 'danger' ? { background: 'var(--danger-soft)', color: 'var(--danger)' }
            : variant === 'ghost' ? { background: 'transparent', color: 'var(--text-2)' }
              : { background: 'var(--surface)', border: '1px solid var(--border)', color: 'var(--text)' };
      return (
        <button style={Object.assign(base, skin, NODE(node))}
          onClick={() => onAction?.(node.action || 'action', node.text || node.label)}>
          {node.text || node.label}
        </button>
      );
    }
    case 'input': case 'textarea':
      return (
        <input
          style={Object.assign({
            width: '100%', padding: '9px 12px', borderRadius: 11,
            border: '1px solid var(--border)', background: 'var(--surface-2)', fontSize: 13, outline: 'none'
          }, NODE(node))}
          placeholder={node.placeholder || node.hint || ''}
          defaultValue={node.value || ''}
          onBlur={(e) => onAction?.(node.action || 'input', e.target.value)}
        />
      );
    case 'switch': case 'checkbox': {
      const on = node.checked ?? false;
      return (
        <div style={Object.assign({ display: 'flex', alignItems: 'center', gap: 8 }, NODE(node))}
          onClick={() => onAction?.(node.action || 'toggle', !on)}>
          <div className={`switch ${on ? 'on' : ''}`} />
          <span style={{ fontSize: 13 }}>{node.label || node.text}</span>
        </div>
      );
    }
    case 'slider': case 'progress': case 'ring': {
      const pct = Math.max(0, Math.min(100, Number(node.percent ?? node.value ?? 0)));
      return (
        <div style={Object.assign({ display: 'flex', flexDirection: 'column', gap: 6 }, NODE(node))}>
          {node.label && <div style={{ fontSize: 12, color: 'var(--text-2)' }}>{node.label}</div>}
          <div className="bar"><i style={{ width: `${pct}%` }} /></div>
          <div style={{ fontSize: 11, color: 'var(--text-3)', textAlign: 'right' }}>{pct}%</div>
        </div>
      );
    }
    case 'stats': case 'stat': {
      const items = node.items || node.stats || [];
      return (
        <div className="stat-grid">
          {items.map((s: any, i: number) => (
            <div className="stat-cell" key={i}>
              <div className="sl">{s.label}</div>
              <div className="sv">{s.value}</div>
            </div>
          ))}
          {!items.length && <div className="stat-cell"><div className="sl">{node.label}</div><div className="sv">{node.value}</div></div>}
        </div>
      );
    }
    case 'list': {
      const items = node.items || [];
      return (
        <div className="list-rows">
          {items.map((it: any, i: number) => (
            <div key={i} className="list-row">
              {(it.emoji || it.image) && (
                <div className="li">{it.image ? <img src={it.image} alt="" /> : it.emoji}</div>
              )}
              <div className="lm">
                <div className="ll">{it.label}</div>
                {it.hint && <div className="lh">{it.hint}</div>}
              </div>
              {it.value !== undefined && <div className="lv">{it.value}</div>}
            </div>
          ))}
        </div>
      );
    }
    case 'table': {
      const cols = node.columns || [];
      const rows = node.rows || [];
      return (
        <table className="tbl">
          <thead><tr>{cols.map((c: string, i: number) => <th key={i}>{c}</th>)}</tr></thead>
          <tbody>{rows.map((r: any[], ri: number) => (
            <tr key={ri}>{r.map((c, ci) => <td key={ci}>{String(c)}</td>)}</tr>
          ))}</tbody>
        </table>
      );
    }
    case 'divider': return <div style={{ height: 1, background: 'var(--border-soft)', margin: '4px 0' }} />;
    case 'spacer': return <div style={{ height: node.height ?? 10 }} />;
    case 'alert': case 'empty': case 'loading':
      return (
        <div style={{
          padding: '11px 13px', borderRadius: 12, fontSize: 12.5,
          background: t === 'alert' ? 'var(--warn-soft)' : 'var(--surface-2)',
          color: t === 'alert' ? 'var(--warn)' : 'var(--text-2)',
          border: '1px solid var(--border-soft)'
        }}>{node.text || node.label || (t === 'loading' ? '加载中…' : '暂无数据')}</div>
      );
    case 'image':
      return (
        <img src={node.src || node.imageUrl} alt={node.alt || ''}
          style={Object.assign({ width: '100%', borderRadius: node.radius ?? 12, objectFit: 'cover' }, NODE(node))} />
      );
    default:
      return <div style={NODE(node)}>{node.text || node.label || children}</div>;
  }
}

/* ============================================================== card views */

function StatGrid({ stats }: { stats: any[] }) {
  return (
    <div className="stat-grid">
      {stats.map((s, i) => (
        <div className="stat-cell" key={i}>
          <div className="sl">{s.label}</div>
          <div className="sv">{s.value}</div>
        </div>
      ))}
    </div>
  );
}

function ListRows({ items, onPrompt }: { items: any[]; onPrompt?: (t: string) => void }) {
  return (
    <div className="list-rows">
      {items.map((it, i) => {
        const clickable = !!(it.url || it.actionPrompt);
        return (
          <div key={i} className={`list-row ${clickable ? 'clickable' : ''}`}
            onClick={() => {
              if (it.url) window.pocket?.openExternal?.(it.url);
              else if (it.actionPrompt) onPrompt?.(it.actionPrompt);
            }}>
            {(it.emoji || it.image) && (
              <div className="li">{it.image ? <img src={it.image} alt="" /> : it.emoji}</div>
            )}
            <div className="lm">
              <div className="ll">{it.label}</div>
              {(it.hint || it.value) && <div className="lh">{it.hint || it.value}</div>}
            </div>
            {it.value !== undefined && it.hint && <div className="lv">{it.value}</div>}
            {clickable && <IcChevron size={14} className="chev" />}
          </div>
        );
      })}
    </div>
  );
}

export function CardView({ card, onPrompt }: { card: CardPayload; onPrompt?: (text: string) => void }) {
  if (!card) return null;

  if (card.type === 'miniApp' && card.miniApp) {
    return (
      <div className="pcard hl">
        <div className="phead">
          <div className="pe">{card.miniApp.emoji || '🧩'}</div>
          <div>
            <div className="pt">{card.miniApp.name}</div>
            <div className="ps">小程序</div>
          </div>
        </div>
        <div className="pbody">
          {card.miniApp.view
            ? <UiNodeView node={card.miniApp.view} onAction={() => {}} />
            : <div className="muted small">（无界面）</div>}
        </div>
      </div>
    );
  }

  if (card.type === 'ui' && card.ui) {
    return (
      <div className="pcard">
        <div className="pbody" style={{ paddingTop: 14 }}>
          <UiNodeView node={card.ui} onAction={(a, v) => onPrompt?.(v || a)} />
        </div>
      </div>
    );
  }

  return (
    <div className={`pcard ${card.type === 'confirm' ? 'hl' : ''}`} style={card.accent ? { borderColor: card.accent + '55' } : undefined}>
      {(card.title || card.emoji) && (
        <div className="phead">
          {card.emoji && <div className="pe" style={card.accent ? { background: card.accent + '18', borderColor: card.accent + '44' } : undefined}>{card.emoji}</div>}
          <div style={{ minWidth: 0 }}>
            {card.title && <div className="pt">{card.title}</div>}
            {card.subtitle && <div className="ps">{card.subtitle}</div>}
          </div>
        </div>
      )}
      <div className="pbody">
        {card.type === 'web' && card.url && (
          <a className="row small" href={card.url} onClick={(e) => { e.preventDefault(); window.pocket?.openExternal?.(card.url!); }}
            style={{ wordBreak: 'break-all' }}>
            <IcLink size={13} /> {card.url}
          </a>
        )}
        {card.type === 'web' && card.html && (
          <iframe className="html-frame" srcDoc={card.html} sandbox="allow-scripts allow-same-origin" title="html" />
        )}
        {card.markdown && <Markdown text={card.markdown} className="md md-card" />}
        {!!card.stats?.length && <StatGrid stats={card.stats} />}
        {!!card.items?.length && <ListRows items={card.items} onPrompt={onPrompt} />}
        {card.table && (
          <table className="tbl">
            <thead><tr>{(card.table.columns || []).map((c, i) => <th key={i}>{c}</th>)}</tr></thead>
            <tbody>{(card.table.rows || []).map((r, ri) => (
              <tr key={ri}>{r.map((c, ci) => <td key={ci}>{String(c)}</td>)}</tr>
            ))}</tbody>
          </table>
        )}
        {!!card.links?.length && (
          <div className="list-rows" style={{ marginTop: 6 }}>
            {card.links.map((l, i) => (
              <div key={i} className="list-row clickable" onClick={() => window.pocket?.openExternal?.(l.url)}>
                <div className="li"><IcLink size={14} /></div>
                <div className="lm"><div className="ll">{l.label}</div><div className="lh">{l.url}</div></div>
                <IcChevron size={14} className="chev" />
              </div>
            ))}
          </div>
        )}
        {!!card.images?.length && (
          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fill,minmax(120px,1fr))', gap: 8, marginTop: 8 }}>
            {card.images.map((src, i) => (
              <img key={i} src={src} alt="" style={{ width: '100%', borderRadius: 12, objectFit: 'cover' }} />
            ))}
          </div>
        )}
      </div>
      {card.type === 'confirm' && (
        <div className="pfoot">
          <button className="btn primary" onClick={() => onPrompt?.(card.actionPrompt || '确认')}>
            {card.confirmLabel || '确认'}
          </button>
          <button className="btn outline" onClick={() => onPrompt?.('取消')}>取消</button>
        </div>
      )}
    </div>
  );
}

export { UiNodeView };
