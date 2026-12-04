/**
 * 生成 build/icon.png（256x256）：
 * 霜蓝渐变圆角方块 + 白色四角星火花。
 * 纯 Node 手写 PNG 编码，不依赖图像库。
 */
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const S = 256;
const buf = Buffer.alloc(S * S * 4);

function lerp(a, b, t) { return a + (b - a) * t; }

// 圆角矩形内部判定
function inRoundRect(x, y, pad, r) {
  const min = pad, max = S - pad;
  if (x < min || x > max || y < min || y > max) return false;
  const cx = Math.min(Math.max(x, min + r), max - r);
  const cy = Math.min(Math.max(y, min + r), max - r);
  const dx = x - cx, dy = y - cy;
  return dx * dx + dy * dy <= r * r + 0.5;
}

// 四角星（spark）距离场
function sparkAlpha(x, y) {
  const cx = S / 2, cy = S / 2;
  const dx = Math.abs(x - cx), dy = Math.abs(y - cy);
  const R = 74;      // 长轴
  const w = 26;      // 腰部宽度

  // 竖直瓣
  const v = Math.pow(dx / w, 1.6) + Math.pow(dy / R, 3.2);
  // 水平瓣
  const h = Math.pow(dy / w, 1.6) + Math.pow(dx / R, 3.2);
  const d = Math.min(v, h);
  if (d > 1) return 0;
  return Math.min(1, (1 - d) * 6);
}

for (let y = 0; y < S; y++) {
  for (let x = 0; x < S; x++) {
    const i = (y * S + x) * 4;
    const pad = 12, r = 62;
    if (!inRoundRect(x, y, pad, r)) {
      buf[i] = 0; buf[i + 1] = 0; buf[i + 2] = 0; buf[i + 3] = 0;
      continue;
    }
    // 对角渐变：#6C7CF0 -> #4A5FE0 -> #4353C9
    const t = (x + y) / (S * 2);
    let cr, cg, cb;
    if (t < 0.5) {
      const k = t / 0.5;
      cr = lerp(108, 74, k); cg = lerp(124, 95, k); cb = lerp(240, 224, k);
    } else {
      const k = (t - 0.5) / 0.5;
      cr = lerp(74, 67, k); cg = lerp(95, 83, k); cb = lerp(224, 201, k);
    }
    // 左上高光
    const hl = Math.max(0, 1 - Math.hypot(x - 60, y - 50) / 150) * 0.28;
    cr = Math.min(255, cr + 255 * hl);
    cg = Math.min(255, cg + 255 * hl);
    cb = Math.min(255, cb + 255 * hl);

    // 白色火花
    const sa = sparkAlpha(x, y);
    if (sa > 0) {
      cr = lerp(cr, 255, sa);
      cg = lerp(cg, 255, sa);
      cb = lerp(cb, 255, sa);
    }

    // 边缘抗锯齿（alpha 渐隐）
    let a = 255;
    const edge = Math.min(x - pad, y - pad, S - pad - x, S - pad - y);
    if (edge < 2) a = Math.round(255 * Math.max(0, edge / 2));

    buf[i] = Math.round(cr);
    buf[i + 1] = Math.round(cg);
    buf[i + 2] = Math.round(cb);
    buf[i + 3] = a;
  }
}

/* ---------------- PNG 编码 ---------------- */
function chunk(type, data) {
  const len = Buffer.alloc(4); len.writeUInt32BE(data.length);
  const t = Buffer.from(type, 'ascii');
  const body = Buffer.concat([t, data]);
  const crcTable = chunk.table || (chunk.table = (() => {
    const tab = new Int32Array(256);
    for (let n = 0; n < 256; n++) {
      let c = n;
      for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1;
      tab[n] = c;
    }
    return tab;
  })());
  let crc = -1;
  for (const b of body) crc = crcTable[(crc ^ b) & 0xff] ^ (crc >>> 8);
  const c = Buffer.alloc(4); c.writeInt32BE(crc ^ -1);
  return Buffer.concat([len, body, c]);
}

const ihdr = Buffer.alloc(13);
ihdr.writeUInt32BE(S, 0); ihdr.writeUInt32BE(S, 4);
ihdr[8] = 8; ihdr[9] = 6; ihdr[10] = 0; ihdr[11] = 0; ihdr[12] = 0;

const raw = Buffer.alloc(S * (S * 4 + 1));
for (let y = 0; y < S; y++) {
  raw[y * (S * 4 + 1)] = 0;
  buf.copy(raw, y * (S * 4 + 1) + 1, y * S * 4, (y + 1) * S * 4);
}

const png = Buffer.concat([
  Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]),
  chunk('IHDR', ihdr),
  chunk('IDAT', zlib.deflateSync(raw, { level: 9 })),
  chunk('IEND', Buffer.alloc(0))
]);

const out = path.join(__dirname, '..', 'build', 'icon.png');
fs.mkdirSync(path.dirname(out), { recursive: true });
fs.writeFileSync(out, png);
console.log('icon written:', out, png.length, 'bytes');
