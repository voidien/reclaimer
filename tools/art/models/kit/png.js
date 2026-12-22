// PNG in and out, 8 bits a channel, no libraries.
const zlib = require("zlib");
const T = [...Array(256)].map((_, n) => { for (let k = 0; k < 8; k++) n = n & 1 ? 0xedb88320 ^ (n >>> 1) : n >>> 1; return n >>> 0; });
const crc = b => { let c = ~0; for (let i = 0; i < b.length; i++) c = T[(c ^ b[i]) & 255] ^ (c >>> 8); return ~c >>> 0; };
const chunk = (t, d) => { const o = Buffer.alloc(12 + d.length); o.writeUInt32BE(d.length); o.write(t, 4, "latin1"); d.copy(o, 8); o.writeUInt32BE(crc(o.subarray(4, 8 + d.length)), 8 + d.length); return o; };
/** px: RGBA bytes, w * h * 4. */
function encode(w, h, px) {
  const raw = Buffer.alloc((w * 4 + 1) * h), ih = Buffer.alloc(13);
  for (let y = 0; y < h; y++) Buffer.from(px.buffer, px.byteOffset + y * w * 4, w * 4).copy(raw, y * (w * 4 + 1) + 1);
  ih.writeUInt32BE(w); ih.writeUInt32BE(h, 4); ih[8] = 8; ih[9] = 6;
  return Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk("IHDR", ih), chunk("IDAT", zlib.deflateSync(raw, { level: 6 })), chunk("IEND", Buffer.alloc(0))]);
}
function decode(b) {
  let p = 8, w, h, bits, type, pal, trns; const id = [];
  while (p < b.length) {
    const n = b.readUInt32BE(p), t = b.toString("latin1", p + 4, p + 8), d = b.subarray(p + 8, p + 8 + n); p += 12 + n;
    if (t === "IHDR") { w = d.readUInt32BE(0); h = d.readUInt32BE(4); bits = d[8]; type = d[9]; if (d[12]) throw new Error("interlaced PNG"); }
    else if (t === "PLTE") pal = d; else if (t === "tRNS") trns = d; else if (t === "IDAT") id.push(d);
  }
  const ch = { 0: 1, 2: 3, 3: 1, 4: 2, 6: 4 }[type], raw = zlib.inflateSync(Buffer.concat(id)), bpp = Math.max(1, ch * bits >> 3), st = Math.ceil(w * ch * bits / 8), px = new Uint8Array(w * h * 4);
  let prev = Buffer.alloc(st);
  for (let y = 0; y < h; y++) {
    const f = raw[y * (st + 1)], r = Buffer.from(raw.subarray(y * (st + 1) + 1, (y + 1) * (st + 1)));
    for (let i = 0; i < st; i++) {
      const a = i >= bpp ? r[i - bpp] : 0, u = prev[i], c = i >= bpp ? prev[i - bpp] : 0;
      let v = 0; if (f === 1) v = a; else if (f === 2) v = u; else if (f === 3) v = (a + u) >> 1; else if (f === 4) { const q = a + u - c, x = Math.abs(q - a), k = Math.abs(q - u), z = Math.abs(q - c); v = x <= k && x <= z ? a : k <= z ? u : c; }
      r[i] = (r[i] + v) & 255;
    }
    for (let x = 0; x < w; x++) {
      const o = (y * w + x) * 4, s = i => bits === 8 ? r[x * ch + i] : bits === 16 ? r[(x * ch + i) * 2] : (r[x * bits >> 3] >> (8 - bits - (x * bits & 7))) & ((1 << bits) - 1);
      if (type === 3) { const k = s(0); px[o] = pal[k * 3]; px[o + 1] = pal[k * 3 + 1]; px[o + 2] = pal[k * 3 + 2]; px[o + 3] = trns && k < trns.length ? trns[k] : 255; }
      else if (type === 0 || type === 4) { const g = bits < 8 ? s(0) * 255 / ((1 << bits) - 1) : s(0); px[o] = px[o + 1] = px[o + 2] = g; px[o + 3] = type === 4 ? s(1) : 255; }
      else { px[o] = s(0); px[o + 1] = s(1); px[o + 2] = s(2); px[o + 3] = type === 6 ? s(3) : 255; }
    }
    prev = r;
  }
  return { w, h, px };
}
module.exports = { encode, decode };
