import React from 'react';

type P = { size?: number; className?: string; style?: React.CSSProperties; strokeWidth?: number };

const S = ({ size = 18, className, style, children, strokeWidth = 1.9 }: P & { children: React.ReactNode }) => (
  <svg width={size} height={size} viewBox="0 0 24 24" fill="none" stroke="currentColor"
    strokeWidth={strokeWidth} strokeLinecap="round" strokeLinejoin="round"
    className={className} style={style}>
    {children}
  </svg>
);

export const IcPlus = (p: P) => <S {...p}><path d="M12 5v14M5 12h14" /></S>;
export const IcSearch = (p: P) => <S {...p}><circle cx="11" cy="11" r="7" /><path d="m20 20-3.5-3.5" /></S>;
export const IcChat = (p: P) => <S {...p}><path d="M20 14a2 2 0 0 1-2 2H8l-4 4V6a2 2 0 0 1 2-2h12a2 2 0 0 1 2 2z" /></S>;
export const IcSend = (p: P) => <S {...p}><path d="M4.5 12h15M12.5 4.5 20 12l-7.5 7.5" /></S>;
export const IcStop = (p: P) => <S {...p}><rect x="7" y="7" width="10" height="10" rx="2" fill="currentColor" stroke="none" /></S>;
export const IcSettings = (p: P) => <S {...p}><circle cx="12" cy="12" r="3" /><path d="M19.4 15a1.7 1.7 0 0 0 .3 1.9l.1.1a2 2 0 1 1-2.8 2.8l-.1-.1a1.7 1.7 0 0 0-1.9-.3 1.7 1.7 0 0 0-1 1.5V21a2 2 0 1 1-4 0v-.1a1.7 1.7 0 0 0-1.1-1.5 1.7 1.7 0 0 0-1.9.3l-.1.1a2 2 0 1 1-2.8-2.8l.1-.1a1.7 1.7 0 0 0 .3-1.9 1.7 1.7 0 0 0-1.5-1H3a2 2 0 1 1 0-4h.1a1.7 1.7 0 0 0 1.5-1.1 1.7 1.7 0 0 0-.3-1.9l-.1-.1a2 2 0 1 1 2.8-2.8l.1.1a1.7 1.7 0 0 0 1.9.3H9a1.7 1.7 0 0 0 1-1.5V3a2 2 0 1 1 4 0v.1a1.7 1.7 0 0 0 1 1.5 1.7 1.7 0 0 0 1.9-.3l.1-.1a2 2 0 1 1 2.8 2.8l-.1.1a1.7 1.7 0 0 0-.3 1.9V9a1.7 1.7 0 0 0 1.5 1H21a2 2 0 1 1 0 4h-.1a1.7 1.7 0 0 0-1.5 1z" /></S>;
export const IcTools = (p: P) => <S {...p}><path d="M14.7 6.3a4 4 0 0 0 5 5L9 22H4v-5z" /><path d="M18 2l4 4-3 3-4-4z" /></S>;
export const IcGrid = (p: P) => <S {...p}><rect x="3" y="3" width="7" height="7" rx="2" /><rect x="14" y="3" width="7" height="7" rx="2" /><rect x="3" y="14" width="7" height="7" rx="2" /><rect x="14" y="14" width="7" height="7" rx="2" /></S>;
export const IcPlug = (p: P) => <S {...p}><path d="M9 3v6M15 3v6" /><path d="M6 9h12v3a6 6 0 0 1-12 0z" /><path d="M12 18v3" /></S>;
export const IcChart = (p: P) => <S {...p}><path d="M4 20V10M10 20V4M16 20v-7M22 20H2" /></S>;
export const IcSpark = (p: P) => <S {...p}><path d="M12 3l1.9 5.1L19 10l-5.1 1.9L12 17l-1.9-5.1L5 10l5.1-1.9z" /><path d="M19 16l.9 2.1L22 19l-2.1.9L19 22l-.9-2.1L16 19l2.1-.9z" /></S>;
export const IcMic = (p: P) => <S {...p}><rect x="9" y="3" width="6" height="11" rx="3" /><path d="M5 11a7 7 0 0 0 14 0M12 18v3" /></S>;
export const IcChevron = (p: P) => <S {...p}><path d="m9 18 6-6-6-6" /></S>;
export const IcChevronDown = (p: P) => <S {...p}><path d="m6 9 6 6 6-6" /></S>;
export const IcTrash = (p: P) => <S {...p}><path d="M3 6h18M8 6V4h8v2M6 6l1 14h10l1-14" /></S>;
export const IcCopy = (p: P) => <S {...p}><rect x="9" y="9" width="12" height="12" rx="2" /><path d="M5 15V5a2 2 0 0 1 2-2h10" /></S>;
export const IcRefresh = (p: P) => <S {...p}><path d="M21 12a9 9 0 1 1-3-6.7L21 8" /><path d="M21 3v5h-5" /></S>;
export const IcX = (p: P) => <S {...p}><path d="M18 6 6 18M6 6l12 12" /></S>;
export const IcCheck = (p: P) => <S {...p}><path d="m5 13 4 4L19 7" /></S>;
export const IcPin = (p: P) => <S {...p}><path d="M12 17v5M9 3h6l-1 6 3 3v2H7v-2l3-3z" /></S>;
export const IcMore = (p: P) => <S {...p}><circle cx="12" cy="5" r="1" fill="currentColor" /><circle cx="12" cy="12" r="1" fill="currentColor" /><circle cx="12" cy="19" r="1" fill="currentColor" /></S>;
export const IcSidebar = (p: P) => <S {...p}><rect x="3" y="3" width="18" height="18" rx="3" /><path d="M9 3v18" /></S>;
export const IcBrain = (p: P) => <S {...p}><path d="M9 4a3 3 0 0 0-3 3 3 3 0 0 0-1 5.8V15a3 3 0 0 0 4 2.8V20h2V4z" /><path d="M15 4a3 3 0 0 1 3 3 3 3 0 0 1 1 5.8V15a3 3 0 0 1-4 2.8V20h-2" /></S>;
export const IcBolt = (p: P) => <S {...p}><path d="M13 2 4 14h7l-1 8 9-12h-7z" /></S>;
export const IcLayers = (p: P) => <S {...p}><path d="m12 3 9 5-9 5-9-5z" /><path d="m3 13 9 5 9-5" /></S>;
export const IcUser = (p: P) => <S {...p}><circle cx="12" cy="8" r="4" /><path d="M5 21a7 7 0 0 1 14 0" /></S>;
export const IcLink = (p: P) => <S {...p}><path d="M10 13a5 5 0 0 0 7 0l2-2a5 5 0 0 0-7-7l-1 1" /><path d="M14 11a5 5 0 0 0-7 0l-2 2a5 5 0 0 0 7 7l1-1" /></S>;
export const IcMinimize = (p: P) => <S {...p}><path d="M5 12h14" /></S>;
export const IcMaximize = (p: P) => <S {...p}><rect x="5" y="5" width="14" height="14" rx="2" /></S>;
export const IcFolder = (p: P) => <S {...p}><path d="M3 7a2 2 0 0 1 2-2h4l2 2h8a2 2 0 0 1 2 2v9a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z" /></S>;
export const IcNote = (p: P) => <S {...p}><path d="M5 3h9l5 5v13H5z" /><path d="M14 3v5h5M8 13h8M8 17h5" /></S>;
export const IcWallet = (p: P) => <S {...p}><rect x="3" y="6" width="18" height="13" rx="3" /><path d="M16 12h3M3 10h18" /></S>;
export const IcBell = (p: P) => <S {...p}><path d="M18 9a6 6 0 1 0-12 0c0 6-2 7-2 7h16s-2-1-2-7" /><path d="M10 20a2 2 0 0 0 4 0" /></S>;
export const IcHome = (p: P) => <S {...p}><path d="m3 10 9-7 9 7v9a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z" /><path d="M9 21v-7h6v7" /></S>;
export const IcWand = (p: P) => <S {...p}><path d="M15 4V2M15 10V8M12 6h-2M20 6h-2" /><path d="M3 21 17 7l2 2L5 23z" /></S>;
export const IcArrowUp = (p: P) => <S {...p}><path d="M12 19V5M6 11l6-6 6 6" /></S>;
export const IcClock = (p: P) => <S {...p}><circle cx="12" cy="12" r="9" /><path d="M12 7v5l3 2" /></S>;
export const IcGlobe = (p: P) => <S {...p}><circle cx="12" cy="12" r="9" /><path d="M3 12h18M12 3a15 15 0 0 1 0 18 15 15 0 0 1 0-18" /></S>;
export const IcZap = IcBolt;
export const IcCode = (p: P) => <S {...p}><path d="m9 18-6-6 6-6M15 6l6 6-6 6" /></S>;
export const IcBook = (p: P) => <S {...p}><path d="M4 4h7a3 3 0 0 1 3 3v13a3 3 0 0 0-3-3H4z" /><path d="M20 4h-4a3 3 0 0 0-3 3v13a3 3 0 0 1 3-3h4z" /></S>;
export const IcWrench = (p: P) => <S {...p}><path d="M14.7 6.3a4 4 0 0 0 5 5L9 22H4v-5z" /><path d="M18 2l4 4-3 3-4-4z" /></S>;
export const IcShield = (p: P) => <S {...p}><path d="M12 3l8 3v6c0 5-3.5 8-8 9-4.5-1-8-4-8-9V6z" /></S>;
export const IcThumbUp = (p: P) => <S {...p}><path d="M7 22V10l5-8a2 2 0 0 1 2 2v5h5a2 2 0 0 1 2 2.3l-1.3 7A2 2 0 0 1 17.7 22z" /><path d="M3 22h4V10H3z" /></S>;
export const IcThumbDown = (p: P) => <S {...p}><path d="M17 2v12l-5 8a2 2 0 0 1-2-2v-5H5a2 2 0 0 1-2-2.3l1.3-7A2 2 0 0 1 6.3 2z" /><path d="M21 2h-4v12h4z" /></S>;
export const IcPlug2 = (p: P) => <S {...p}><path d="M9 3v6M15 3v6" /><path d="M6 9h12v3a6 6 0 0 1-12 0z" /></S>;
