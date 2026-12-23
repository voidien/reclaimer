// Draws from the exported files alone, the way the game reads them: GeckoLib 4.9.3's BakedModelFactory, GeoQuad and RenderUtil for .geo.json,
// vanilla's FaceInfo and BlockFaceUV for block JSON. Then the still sheet of one model and the contact sheet of many.
const png = require("./png.js"), G = require("./geom.js"), DEG = Math.PI / 180;
/** Reads files of one folder laid out as assets/void_reclaimer/ (or of a map of them), once each. */
const reader = src => { const seen = {}, raw = p => typeof src === "string" ? (require("fs").existsSync(src + "/" + p) ? require("fs").readFileSync(src + "/" + p) : null) : src[p] || null; return { raw, json: p => { const b = raw(p); return b && JSON.parse(b); }, tex: p => seen[p] || (seen[p] = raw(p) && png.decode(raw(p))) }; };
// a box's corners by name, as VertexSet and FaceInfo list them: 0 = least, 1 = most, in x y z
const GECKO = { west: ["011", "010", "000", "001"], east: ["110", "111", "101", "100"], north: ["010", "110", "100", "000"], south: ["111", "011", "001", "101"], up: ["011", "111", "110", "010"], down: ["000", "100", "101", "001"] };
const JAVA = { down: ["001", "000", "100", "101"], up: ["010", "011", "111", "110"], north: ["110", "100", "000", "010"], south: ["011", "001", "101", "111"], west: ["010", "000", "001", "011"], east: ["111", "101", "100", "110"] };
const HALF = G.turn([0, 0, 0], [0, 180, 0]);
const at = (k, o, s) => [0, 1, 2].map(i => o[i] + (k[i] === "1" ? s[i] : 0));
/** Quads of a GeckoLib model in render space (16 a block), then turned half round so its front (+Z in the file) looks to -Z as in the specs; `boxes` of it are its cubes as solids there, each by its bone. */
function gecko(R, geo, texture, accent, anim, t) {
  const g = R.json(geo)["minecraft:geometry"][0], D = g.description, tex = R.tex(texture), acc = accent && R.tex(accent), out = [], mats = {}, boxes = [];
  const val = (ch, d) => { if (!ch) return d; const k = {}; for (const [s, v] of Object.entries(ch)) k[s] = v.vector || v; const ease = Object.values(ch).find(v => v.easing); return G.sample(k, t, ease && ease.easing); };
  const half = p => [-p[0], p[1], -p[2]];
  for (const b of g.bones) {
    const A = anim && anim.bones[b.name] || {}, r = b.rotation || [0, 0, 0], ar = val(A.rotation, [0, 0, 0]), ap = val(A.position, [0, 0, 0]), as = val(A.scale, [1, 1, 1]), pv = [-b.pivot[0], b.pivot[1], b.pivot[2]];
    const L = G.turn(pv, [-(r[0] + ar[0]), -(r[1] + ar[1]), r[2] + ar[2]], as); [-ap[0], ap[1], ap[2]].forEach((v, i) => L[i * 4 + 3] += v); if (b.parent && !mats[b.parent]) throw new Error(geo + ": bone " + b.name + " comes before its parent"); mats[b.name] = b.parent ? G.mul(mats[b.parent], L) : L;
    for (const c of b.cubes || []) {
      const f = c.inflate || 0, s = c.size, o = [-(c.origin[0] + s[0]) - f, c.origin[1] - f, c.origin[2] - f], sz = s.map(v => v + 2 * f), cr = c.rotation || [0, 0, 0], cp = c.pivot || [0, 0, 0], M = G.mul(mats[b.name], G.turn([-cp[0], cp[1], cp[2]], [-cr[0], -cr[1], cr[2]]));
      boxes.push({ bone: b.name, s: G.solid(G.mul(HALF, M), o, sz) });
      for (const side in GECKO) {
        let uv, us; if (Array.isArray(c.uv)) { const [w, h, d] = s.map(Math.floor), [u, v] = c.uv; [uv, us] = { west: [[u + d + w, v + d], [d, h]], east: [[u, v + d], [d, h]], north: [[u + d, v + d], [w, h]], south: [[u + d + w + d, v + d], [w, h]], up: [[u + d, v], [w, d]], down: [[u + d + w, v + d], [w, -d]] }[side]; }
        else { const q = c.uv[side]; if (!q) continue; uv = q.uv; us = q.uv_size; }
        const n = side === "west" ? [-1, 0, 0] : side === "east" ? [1, 0, 0] : side === "up" ? [0, 1, 0] : side === "down" ? [0, -1, 0] : side === "north" ? [0, 0, -1] : [0, 0, 1], x1 = uv[0] / D.texture_width, x2 = (uv[0] + us[0]) / D.texture_width, y1 = uv[1] / D.texture_height, y2 = (uv[1] + us[1]) / D.texture_height;
        out.push({ p: GECKO[side].map(k => half(G.put(M, at(k, o, sz)))), n: half(G.dir(M, n)), uv: [[x2, y1], [x1, y1], [x1, y2], [x2, y2]], tex, acc, bone: b.name });
      }
    }
  }
  out.mats = mats; out.boxes = boxes; return out;
}
/** Quads of a block's JSON (and of its moving parts), its middle at x = z = 0. */
function java(R, paths) {
  const out = []; for (const p of paths) { const j = R.json(p); for (const e of j.elements) {
    const s = e.to.map((v, i) => v - e.from[i]), r = e.rotation, M = r ? G.turn(r.origin, ["x", "y", "z"].map(a => a === r.axis ? r.angle : 0)) : G.I;
    for (const side in e.faces) { const f = e.faces[side], [u1, v1, u2, v2] = f.uv.map(v => v / 16), k = (f.rotation || 0) / 90, U = [[u1, v1], [u1, v2], [u2, v2], [u2, v1]], ref = j.textures[f.texture.slice(1)].split(":")[1];
      out.push({ p: JAVA[side].map(c => G.put(M, at(c, e.from, s)).map((v, i) => i === 1 ? v : v - 8)), n: G.dir(M, { up: [0, 1, 0], down: [0, -1, 0], north: [0, 0, -1], south: [0, 0, 1], west: [-1, 0, 0], east: [1, 0, 0] }[side]), uv: [0, 1, 2, 3].map(i => U[(i + k) % 4]), tex: R.tex("textures/" + ref + ".png"), cull: true, full: !!e.neoforge_data, mode: j.render_type }); } } }
  return out;
}
/** Where an entity's files live: geo/entity, or geo/block when its spec says `home: "block"`. */
const home = (R, kind, id) => kind === "entity" && !R.raw(`geo/entity/${id}.geo.json`) && R.raw(`geo/block/${id}.geo.json`) ? "block" : kind;
/** The kinds that are parts of a body: their textures lie together, each with an accent mask. */
const PART = { module: 1, section: 1 };
/** Loads one model by kind and id. at: { anim: name, t: seconds }. */
function load(R, kind, id, when) {
  if (kind === "block") { const list = [`models/block/${id}.json`]; for (const p of R.parts || []) list.push(`models/block/${id}_${p}.json`); return java(R, list.filter(p => R.raw(p))); }
  const at = home(R, kind, id), tex = PART[kind] ? "textures/entity/body/" : `textures/${at}/`, A = when && R.json(`animations/${at}/${id}.animation.json`);
  return gecko(R, `geo/${at}/${id}.geo.json`, `${tex}${id}.png`, PART[kind] && R.raw(`${tex}${id}_accent.png`) ? `${tex}${id}_accent.png` : null, A && A.animations[Object.keys(A.animations).find(k => k.endsWith("." + when.anim))], when && when.t);
}
const bounds = Q => { const lo = [9e9, 9e9, 9e9], hi = [-9e9, -9e9, -9e9]; for (const q of Q) for (const p of q.p) p.forEach((v, i) => { lo[i] = Math.min(lo[i], v); hi[i] = Math.max(hi[i], v); }); return { lo, hi, mid: lo.map((v, i) => (v + hi[i]) / 2) }; };
const GLYPH = { a: "25755", b: "65656", c: "34443", d: "65556", e: "74647", f: "74644", g: "34553", h: "55755", i: "72227", j: "11152", k: "55655", l: "44447", m: "57755", n: "65555", o: "25552", p: "65644", q: "25563", r: "65655", s: "34216", t: "72222", u: "55557", v: "55552", w: "55775", x: "55255", y: "55222", z: "71247", 0: "75557", 1: "26227", 2: "61247", 3: "61216", 4: "55711", 5: "74616", 6: "34757", 7: "71222", 8: "75757", 9: "75716", _: "00007", "-": "00700", ".": "00002", "/": "11244", " ": "00000" };
class Page {
  /** ss: samples a side of each pixel. */
  constructor(w, h, ss = 2) { this.s = ss; this.w = w * ss; this.h = h * ss; this.px = new Uint8Array(this.w * this.h * 3); this.z = new Float32Array(this.w * this.h).fill(1e9); }
  rect(x, y, w, h, rgb) { const s = this.s; for (let j = Math.round(y * s); j < Math.min(this.h, Math.round((y + h) * s)); j++) for (let i = Math.round(x * s); i < Math.min(this.w, Math.round((x + w) * s)); i++) { const o = (j * this.w + i) * 3; this.px[o] = rgb[0]; this.px[o + 1] = rgb[1]; this.px[o + 2] = rgb[2]; } }
  text(x, y, t, rgb = [240, 232, 220], k = 2) { for (const ch of t.toLowerCase()) { const g = GLYPH[ch] || GLYPH["-"]; for (let r = 0; r < 5; r++) for (let c = 0; c < 3; c++) if (+g[r] & (4 >> c)) this.rect(x + c * k, y + r * k, k, k, rgb); x += 4 * k; } }
  image(x, y, im, k, back) { for (let v = 0; v < im.h; v++) for (let u = 0; u < im.w; u++) { const o = (v * im.w + u) * 4; if (im.px[o + 3] > 25) this.rect(x + u * k, y + v * k, k, k, im.px.subarray(o, o + 3)); else if (back) this.rect(x + u * k, y + v * k, k, k, (u + v) % 2 ? [58, 40, 34] : [48, 33, 28]); } }
  /** view: { yaw, pitch degrees, x, y: where `mid` lands, scale: pixels a unit, mid, clip: [x, y, w, h], dim: how lit (1 day, under it space) }. yaw 0 looks at the front, 180 at the back. */
  draw(Q, v) {
    const s = this.s, ya = v.yaw * DEG, pi = v.pitch * DEG, Z = v.scale * s, m = v.mid || [0, 0, 0], cy = Math.cos(ya), sy = Math.sin(ya), cp = Math.cos(pi), sp = Math.sin(pi), dim = v.dim == null ? 1 : v.dim, clip = (v.clip || [0, 0, this.w / s, this.h / s]).map(q => q * s);
    const R = p => { const x = p[0] * cy + p[2] * sy, z = -p[0] * sy + p[2] * cy; return [x, p[1] * cp + z * sp, z * cp - p[1] * sp]; }, L = [0.45, 0.75, -0.5], ll = Math.hypot(...L), ACC = [0x7f, 0xd4, 0xff];
    const X0 = clip[0], X1 = clip[0] + clip[2] - 1, Y0 = clip[1], Y1 = clip[1] + clip[3] - 1, late = [];
    const one = (q, blend) => {
      const n = R(q.n), nl = Math.hypot(...n); if (q.cull && n[2] > 1e-6) return; const flip = n[2] > 0 ? -1 : 1, li = q.full ? 1 : dim * (0.5 + 0.62 * Math.max(0, flip * (n[0] * L[0] + n[1] * L[1] + n[2] * L[2]) / ll / nl)), T = q.tex, A = q.acc; if (!T) return;
      const S = q.p.map(p => { const r = R(p.map((c, i) => c - m[i])); return [v.x * s - r[0] * Z, v.y * s - r[1] * Z, r[2]]; });
      for (const [a, b, c] of [[0, 1, 2], [0, 2, 3]]) {
        const P = S[a], B = S[b], C = S[c], ar = (B[0] - P[0]) * (C[1] - P[1]) - (B[1] - P[1]) * (C[0] - P[0]); if (Math.abs(ar) < 1e-6) continue;
        const xa = Math.max(X0, Math.ceil(Math.min(P[0], B[0], C[0]) - 0.5)), xb = Math.min(X1, Math.floor(Math.max(P[0], B[0], C[0]) + 0.5)), ya = Math.max(Y0, Math.ceil(Math.min(P[1], B[1], C[1]) - 0.5)), yb = Math.min(Y1, Math.floor(Math.max(P[1], B[1], C[1]) + 0.5));
        for (let y = ya; y <= yb; y++) for (let x = xa; x <= xb; x++) {
          const kc = ((B[0] - P[0]) * (y - P[1]) - (B[1] - P[1]) * (x - P[0])) / ar, kb = ((x - P[0]) * (C[1] - P[1]) - (y - P[1]) * (C[0] - P[0])) / ar; if (kb < -1e-6 || kc < -1e-6 || kb + kc > 1.000001) continue;
          const z = P[2] + kb * (B[2] - P[2]) + kc * (C[2] - P[2]), i = y * this.w + x; if (z >= this.z[i]) continue;
          const u = q.uv[a][0] + kb * (q.uv[b][0] - q.uv[a][0]) + kc * (q.uv[c][0] - q.uv[a][0]), w = q.uv[a][1] + kb * (q.uv[b][1] - q.uv[a][1]) + kc * (q.uv[c][1] - q.uv[a][1]);
          // keep to the face's own patch at its very edge, as the card's rules for pixel middles do
          const [u0, u1] = [q.uv[0][0], q.uv[2][0]].sort((g, h) => g - h), [w0, w1] = [q.uv[0][1], q.uv[2][1]].sort((g, h) => g - h), e = 1e-5, tu = Math.floor(Math.min(u1 - e, Math.max(u0 + e, u)) * T.w), tv = Math.floor(Math.min(w1 - e, Math.max(w0 + e, w)) * T.h), o = (tv * T.w + tu) * 4, al = T.px[o + 3];
          if (al < 26) continue; const d = i * 3; if (al < 255 && q.mode === "minecraft:translucent" && !blend) { late.push(q); return; }
          const f = blend ? al / 255 : 1; for (let k = 0; k < 3; k++) { let col = T.px[o + k] * li; if (A) col += A.px[(Math.floor(tv * A.h / T.h) * A.w + Math.floor(tu * A.w / T.w)) * 4 + k] * ACC[k] / 255 * 0.55; this.px[d + k] = Math.min(255, this.px[d + k] * (1 - f) + col * f); } if (!blend) this.z[i] = z;
        }
      }
    };
    for (const q of Q) one(q, false); for (const q of [...new Set(late)]) one(q, true);
  }
  /** Lines of one block's edges at the same view, behind and before the model alike. */
  outline(v, rgb = [250, 220, 170], box = [[-8, 0, -8], [8, 16, 8]]) {
    const s = this.s, ya = v.yaw * DEG, pi = v.pitch * DEG, m = v.mid || [0, 0, 0], pr = p => { const q = p.map((c, i) => c - m[i]), x = q[0] * Math.cos(ya) + q[2] * Math.sin(ya), z = -q[0] * Math.sin(ya) + q[2] * Math.cos(ya); return [v.x * s - x * v.scale * s, v.y * s - (q[1] * Math.cos(pi) + z * Math.sin(pi)) * v.scale * s, z * Math.cos(pi) - q[1] * Math.sin(pi)]; };
    const C = [0, 1, 2, 3, 4, 5, 6, 7].map(i => pr([box[i & 1][0], box[i >> 1 & 1][1], box[i >> 2][2]]));
    for (let i = 0; i < 8; i++) for (const b of [1, 2, 4]) if (!(i & b)) { const [a, c] = [C[i], C[i | b]], N = Math.ceil(Math.max(Math.abs(c[0] - a[0]), Math.abs(c[1] - a[1]))); for (let k = 0; k <= N; k++) { const x = Math.round(a[0] + (c[0] - a[0]) * k / N), y = Math.round(a[1] + (c[1] - a[1]) * k / N), z = a[2] + (c[2] - a[2]) * k / N; for (let dx = 0; dx < s; dx++) for (let dy = 0; dy < s; dy++) { const X = x + dx, Y = y + dy, o = Y * this.w + X; if (X >= 0 && Y >= 0 && X < this.w && Y < this.h && z < this.z[o] + 0.02) rgb.forEach((g, q) => this.px[o * 3 + q] = g); } } }
  }
  save() { const s = this.s, w = this.w / s, h = this.h / s, out = new Uint8Array(w * h * 4); for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) { const o = (y * w + x) * 4; for (let k = 0; k < 3; k++) { let t = 0; for (let j = 0; j < s; j++) for (let i = 0; i < s; i++) t += this.px[((y * s + j) * this.w + x * s + i) * 3 + k]; out[o + k] = t / s / s; } out[o + 3] = 255; } return png.encode(w, h, out); }
}
const BG = [[158, 102, 77], [147, 95, 71]], SPACE = [11, 15, 26], FRONT = { yaw: -32, pitch: 22 }, BACK = { yaw: 148, pitch: 22 }, SIDE = { yaw: 90, pitch: 8 };
/** Pixels a unit so the model fits a w by h panel from any of our views. */
const fit = (B, w, h, most) => { const d = B.hi.map((v, i) => v - B.lo[i]), flat = Math.hypot(d[0], d[2]); return Math.min(most, w * 0.86 / Math.max(flat, 0.1), h * 0.86 / (d[1] * 0.93 + flat * 0.38)); };
/** The still of one model: front, back and side, then scale, game distance and the sheet; a second row of frames when it moves. */
function still(R, kind, id, { shipped, anims = [], failed } = {}) {
  const Q = load(R, kind, id), B = bounds(Q), W = 1500, H = 470, pg = new Page(W, H + anims.length * 230), most = kind === "module" ? 78 : 24, z = fit(B, 390, H - 40, most);
  [FRONT, BACK, SIDE].forEach((v, i) => { pg.rect(i * 390, 0, 390, H, BG[i % 2]); pg.draw(Q, { ...v, x: i * 390 + 195, y: H / 2 + 10, mid: B.mid, scale: z, clip: [i * 390, 0, 390, H] }); });
  pg.text(8, 8, id + (failed ? " - refused" : ""), failed ? [255, 90, 80] : undefined); pg.rect(1170, 0, 330, 210, BG[1]);
  if (kind === "module" && shipped) { const T = load(shipped, "module", "thruster_mk2"), k = Math.min(26, 180 / Math.max(6, B.hi[1] - B.lo[1] + 1.5), 200 / (B.hi[0] - B.lo[0] + 6)); pg.draw(T, { ...FRONT, x: 1240, y: 140, scale: k, clip: [1170, 0, 330, 210] }); pg.draw(Q, { ...FRONT, x: 1375, y: 140, mid: [0, 0, 0], scale: k, clip: [1170, 0, 330, 210] }); pg.text(1178, 194, "by thruster_mk2"); }
  else { const U = { lo: B.lo.map((v, i) => Math.min(v, [-8, 0, -8][i])), hi: B.hi.map((v, i) => Math.max(v, [8, 16, 8][i])) }, k = fit(U, 330, 200, 12), v = { ...FRONT, x: 1335, y: 105, mid: U.lo.map((q, i) => (q + U.hi[i]) / 2), scale: k, clip: [1170, 0, 330, 210] }; pg.draw(Q, v); pg.outline(v); pg.text(1178, 194, "in one block"); }
  // as seen in the game: a block 4 off is about 190 pixels high on a 1080 screen, 12 off about 64
  pg.rect(1170, 210, 330, 90, SPACE); const near = kind === "module" ? 12 : 6, S = fit(B, 84, 88, near); [[1215, S], [1290, S * 0.6], [1343, S * 0.33]].forEach(([x, k]) => pg.draw(Q, { ...FRONT, x, y: 255, mid: B.mid, scale: k, dim: 0.75, clip: [1170, 210, 330, 90] })); pg.draw(Q, { ...BACK, x: 1420, y: 255, mid: B.mid, scale: S, dim: 0.75, clip: [1375, 210, 125, 90] });
  pg.rect(1170, 300, 330, 170, [40, 28, 24]); const texs = kind === "block" ? [`textures/block/${id}.png`, `textures/block/${id}_particle.png`] : PART[kind] ? [`textures/entity/body/${id}.png`, `textures/entity/body/${id}_accent.png`] : [`textures/${home(R, kind, id)}/${id}.png`]; let x = 1174; const ims = texs.map(t => R.tex(t)).filter(Boolean), k = Math.max(0.5, Math.min(Math.floor(162 / ims[0].h), Math.floor(320 / ims.reduce((n, i) => n + i.w + 2, 0)) || 0.5)); for (const im of ims) { pg.image(x, 304, im, k, true); x += (im.w + 2) * k; }
  anims.forEach(([n, len, yaw = FRONT.yaw], r) => { for (let i = 0; i < 5; i++) { const y = H + r * 230; pg.rect(i * 300, y, 300, 230, BG[(i + r + 1) % 2]); const q = load(R, kind, id, { anim: n, t: len * i / 5 }); pg.draw(q, { ...FRONT, yaw, x: i * 300 + 150, y: y + 118, mid: B.mid, scale: fit(B, 290, 210, most), clip: [i * 300, y, 300, 230] }); pg.text(i * 300 + 8, y + 8, i ? (len * i / 5).toFixed(2) + " s" : n); } });
  return pg.save();
}
/** Many on one sheet: each front above and back below, at one scale for all of a kind unless each: true. list: [[reader, kind, id], ...] */
function contact(list, { cols = 8, cell = 185, each = false } = {}) {
  cols = Math.min(cols, list.length); const rows = Math.ceil(list.length / cols), ch = cell * 1.9 | 0, pg = new Page(cols * cell, rows * ch), all = list.map(([R, k, id]) => { const Q = load(R, k, id); return { Q, B: bounds(Q), k, id }; }), by = {};
  for (const a of all) by[a.k] = Math.min(by[a.k] || 60, fit(a.B, cell, ch / 2 - 14, 60));
  all.forEach((a, i) => { const x = i % cols * cell, y = Math.floor(i / cols) * ch, z = each ? fit(a.B, cell, ch / 2 - 14, 60) : by[a.k]; pg.rect(x, y, cell, ch, BG[(i % cols + Math.floor(i / cols)) % 2]); [[FRONT, ch * 0.29], [BACK, ch * 0.76]].forEach(([v, dy]) => pg.draw(a.Q, { ...v, x: x + cell / 2, y: y + dy, mid: a.B.mid, scale: z, clip: [x, y, cell, ch] })); pg.text(x + 5, y + 5, a.id, undefined, a.id.length * 8 > cell - 10 ? 1.5 : 2); });
  return pg.save();
}
module.exports = { reader, home, load, still, contact, bounds, Page, gecko, java, fit, FRONT, BACK, SIDE, BG };
