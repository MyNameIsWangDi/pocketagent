import React from 'react';

/* 插件可用的设计系统组件（霜蓝令牌），让外部插件与主界面风格一致 */

const cx = (...a: any[]) => a.filter(Boolean).join(' ');

export const Panel = ({ children, style, className }: any) => (
  <div className={cx('panel', className)} style={style}>{children}</div>
);

export const Row = ({ children, gap = 8, wrap, between, style, className }: any) => (
  <div className={cx('row', wrap && 'wrap', between && 'between', className)}
    style={{ gap, ...style }}>{children}</div>
);

export const Col = ({ children, gap = 10, style, className }: any) => (
  <div style={{ display: 'flex', flexDirection: 'column', gap, ...style }} className={className}>{children}</div>
);

export const Grid = ({ children, min = 240, gap = 10, style }: any) => (
  <div style={{ display: 'grid', gridTemplateColumns: `repeat(auto-fit, minmax(${min}px, 1fr))`, gap, ...style }}>
    {children}
  </div>
);

export const Title = ({ children, sub, style }: any) => (
  <div style={style}>
    <div style={{ fontSize: 20, fontWeight: 700, letterSpacing: '-0.3px' }}>{children}</div>
    {sub && <div style={{ fontSize: 12.8, color: 'var(--text-2)', marginTop: 4 }}>{sub}</div>}
  </div>
);

export const Text = ({ children, muted, small, mono, style }: any) => (
  <div style={{
    fontSize: small ? 11.5 : 13.5,
    color: muted ? 'var(--text-3)' : 'var(--text)',
    fontFamily: mono ? 'var(--mono)' : undefined,
    lineHeight: 1.6, ...style
  }}>{children}</div>
);

export const Btn = ({ children, variant = 'outline', size, onClick, disabled, style }: any) => (
  <button className={`btn ${variant} ${size === 'sm' ? 'sm' : ''}`} onClick={onClick} disabled={disabled} style={style}>
    {children}
  </button>
);

export const Input = ({ value, onChange, placeholder, type, mono, rows }: any) =>
  rows ? (
    <textarea className="textarea" rows={rows} value={value} onChange={(e) => onChange?.(e.target.value)} placeholder={placeholder} />
  ) : (
    <input className="input" type={type} value={value} placeholder={placeholder}
      style={mono ? { fontFamily: 'var(--mono)' } : undefined}
      onChange={(e) => onChange?.(e.target.value)} />
  );

export const Field = ({ label, children }: any) => (
  <div className="field">
    {label && <label>{label}</label>}
    {children}
  </div>
);

export const Badge = ({ children, kind }: any) => (
  <span className={`pill ${kind || ''}`}>{children}</span>
);

export const Switch = ({ on, onChange }: any) => (
  <div className={`switch ${on ? 'on' : ''}`} onClick={() => onChange?.(!on)} />
);

export const Divider = ({ style }: any) => <div className="divider" style={style} />;

export const Empty = ({ children }: any) => <div className="empty-hint">{children}</div>;

export const ItemCard = ({ icon, title, desc, children, onClick }: any) => (
  <div className="item-card" onClick={onClick} style={onClick ? { cursor: 'pointer' } : undefined}>
    <div className="ic-top">
      {icon && <div className="ic-ico">{icon}</div>}
      <div style={{ minWidth: 0, flex: 1 }}>
        <div className="ic-name">{title}</div>
        {desc && <div className="ic-desc">{desc}</div>}
      </div>
    </div>
    {children}
  </div>
);

export const Stat = ({ label, value, hint }: any) => (
  <div className="kpi">
    <div className="kl">{label}</div>
    <div className="kv">{value}</div>
    {hint && <div className="ks">{hint}</div>}
  </div>
);

export const Stack = Grid;

export const ui = {
  Panel, Row, Col, Grid, Title, Text, Btn, Input, Field,
  Badge, Switch, Divider, Empty, ItemCard, Stat, Stack
};

export type UiKit = typeof ui;
