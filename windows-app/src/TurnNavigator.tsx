import React, { useEffect, useRef, useState } from 'react';

/**
 * 轮次导航条 —— 照 dsh 的 TurnNavigator
 * 来源：packages/client/ui-chat/src/client/chat/TurnNavigator.tsx
 *       TurnNavigator.module.css
 *
 * 规格：
 *   · 固定在对话区右侧，垂直居中
 *   · 每个 turn 一个 10px 高的标记，内部 20×2px 横线
 *   · 激活态 scaleX(1) + 主文字色；未加载 scaleX(0.4) + 0.6 透明
 *   · hover 时右侧弹出 100px 高的预览卡（提问 1 行 + 回答 3 行）
 *   · 上下 24px 渐隐遮罩
 */

export interface TurnItem {
  index: number;
  prompt: string;
  response: string;
  active?: boolean;
  busy?: boolean;
}

export function TurnNavigator({
  items, onNavigate,
}: {
  items: TurnItem[];
  onNavigate?: (index: number) => void;
}) {
  const [hovered, setHovered] = useState<number | null>(null);
  const scrollerRef = useRef<HTMLDivElement>(null);

  if (!items.length) return null;

  return (
    <div className="tn-slot" aria-label="对话轮次导航">
      <div className="tn-frame">
        <div
          ref={scrollerRef}
          className={
            'tn-scroller' +
            (items.length > 1 && hovered === null ? ' tn-fade-both' : '')
          }
        >
          <div className="tn-marks" style={{ height: items.length * 12 }}>
            {items.map((it) => {
              const cls = [
                'tn-mark',
                it.active ? 'tn-mark-active' : '',
                it.busy ? 'tn-mark-busy' : ''
              ].filter(Boolean).join(' ');

              return (
                <button
                  key={it.index}
                  type="button"
                  className={cls}
                  style={{ top: it.index * 12 }}
                  aria-label={`第 ${it.index + 1} 轮`}
                  onMouseEnter={() => setHovered(it.index)}
                  onMouseLeave={() => setHovered(null)}
                  onClick={() => onNavigate?.(it.index)}
                />
              );
            })}
          </div>

          {hovered !== null && items[hovered] && (
            <div
              className="tn-preview"
              style={{ top: Math.max(0, hovered * 12 - 40) }}
            >
              <div className="tn-preview-prompt">{items[hovered].prompt || '（空）'}</div>
              {items[hovered].response && (
                <div className="tn-preview-response">{items[hovered].response}</div>
              )}
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
