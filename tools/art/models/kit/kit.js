// The shared hand: colours, materials, paint helpers and the model builder. A spec is written against this file only.
// Units: 16 = one block. Up is +Y, the FRONT is -Z, +X is the model's own right hand. Everything stands on y = 0, middle at x = z = 0.
const RAMP = {
  andesite: ["#2E3236", "#43484D", "#5B6166", "#767C80", "#959A9C", "#B6BAB9"],
  iron: ["#0E0F13", "#16181E", "#20232B", "#2C3039", "#3A3F4A", "#4C5260"],
  brass: ["#4A3214", "#6E4B1C", "#96682A", "#BF8B3A", "#E0B054", "#F5D88A"],
  copper: ["#3B1E14", "#5E2E1D", "#8A4428", "#B65E36", "#D98250", "#F0A97A"],
  tan: ["#4A3520", "#6E5232", "#8A6740", "#B58C61", "#CFA67C", "#E6C6A0"],
  cyan: ["#1A86A6", "#2FC0E0", "#5AD8F0", "#8BE8F7", "#C4F4FD", "#E6FBFF"],
  flame: ["#2FC0E0", "#8BE8F7", "#8BE8F7", "#E6FBFF", "#E6FBFF", "#FFFFFF"],
  // added for the models: from style.json's own ramps
  glass: ["#0B0F1A", "#141B2C", "#1D2C3A", "#2A5D70", "#74C0DA", "#D6F4FF"],
  silicon: ["#5A4128", "#8A6740", "#B58C61", "#D9B38C", "#E6C6A0", "#F0D8BC"],
  ice: ["#2A5D70", "#4C93AD", "#74C0DA", "#9FE2FF", "#BCEBFF", "#D6F4FF"],
  metallic: ["#3C444C", "#5F6A74", "#8A949D", "#B8C2CC", "#CBD3DB", "#DCE3EA"],
  carbon: ["#24222D", "#3A3746", "#534F62", "#6E6A80", "#817C93", "#948FA6"],
  amber: ["#6E3A0C", "#B8701E", "#F2A33A", "#F7B955", "#FFE29A", "#FFF6D8"],
  red: ["#4A1013", "#8C2226", "#C8363B", "#E8605A", "#F7A08F", "#FFE0D6"],
  ember: ["#5E2E1D", "#B65E36", "#FF9638", "#F7B955", "#FFE29A", "#FFF6D8"],
  green: ["#1B4A26", "#2F8A40", "#5BD16A", "#8BE396", "#BFF2C6", "#E9FCEC"],
};
/** r: ramp, b: its everyday step (0 dark to 5 light), rust: share of rust patches, glow: a light (accent: it goes on the accent mask and takes the player's colour). */
const MAT = {
  andesite: { r: "andesite", b: 3, metal: 1 }, iron: { r: "iron", b: 3, metal: 1 }, brass: { r: "brass", b: 3, metal: 1 }, copper: { r: "copper", b: 3, metal: 1 }, tan: { r: "tan", b: 3, metal: 1 },
  rusty: { r: "andesite", b: 2, rust: 0.42, metal: 1 }, scrap: { r: "iron", b: 4, rust: 0.3, metal: 1 }, primer: { r: "tan", b: 3, rust: 0.24, metal: 1 },
  plain: { r: "andesite", b: 4, flat: 1 }, pit: { r: "iron", b: 1, dark: 1 },
  cyan: { r: "cyan", b: 2, glow: 1, accent: 1 }, hot: { r: "cyan", b: 4, glow: 1, accent: 1 }, flame: { r: "flame", b: 2, glow: 1, accent: 1 },
  glass: { r: "glass", b: 2, glass: 1 }, clearglass: { r: "glass", b: 3, glass: 1, alpha: 110 },
  dust: { r: "silicon", b: 2, rough: 1 }, ice: { r: "ice", b: 2, rough: 1 }, metallic: { r: "metallic", b: 2, rough: 1 }, carbon: { r: "carbon", b: 2, rough: 1 },
  amber: { r: "amber", b: 2, glow: 1 }, red: { r: "red", b: 2, glow: 1 }, ember: { r: "ember", b: 2, glow: 1 }, green: { r: "green", b: 2, glow: 1 },
};
const FACES = ["front", "back", "right", "left", "top", "bottom"], GROUP = { all: FACES, sides: ["front", "back", "right", "left"], ends: ["top", "bottom"] };
const hash = (a, b, c) => { let h = (a * 374761393 + b * 668265263 + c * 2147483647) | 0; h = Math.imul(h ^ (h >>> 13), 1274126177); return ((h ^ (h >>> 16)) >>> 0) / 4294967295; };
const strHash = s => { let h = 7; for (const c of s) h = Math.imul(h, 31) + c.charCodeAt(0) | 0; return h & 0xffffff; };
const clamp = (v, a, b) => Math.max(a, Math.min(b, v));

/** The texels of one face, seen from outside: column 0 on the viewer's left, row 0 at the top. Top and bottom are seen by one who stands in front. */
class Canvas {
  constructor(w, h, mats, mat, seed, face) { this.w = w; this.h = h; this.mats = mats; this.mat = mat; this.M = mats[mat]; this.seed = seed; this.face = face; this.t = Array(w * h).fill(null); }
  at(u, v) { if (u < 0) u += this.w; if (v < 0) v += this.h; return u >= 0 && v >= 0 && u < this.w && v < this.h ? v * this.w + u : -1; }
  /** col: a step 0..5 of the face's own ramp, "brass" (its everyday step), "brass:5" (that step), or null for a hole. */
  parse(col) {
    if (col === null) return null;
    if (typeof col === "number") return { r: this.M.r, i: clamp(col, 0, 5), a: this.M.alpha || 255, k: this.mat };
    const [n, i] = col.split(":"), M = this.mats[n]; if (!M) throw new Error(`no material "${n}" (have ${Object.keys(this.mats).join(" ")})`);
    return { r: M.r, i: i == null ? M.b : clamp(+i, 0, 5), a: M.alpha || 255, k: n };
  }
  set(u, v, col) { const p = this.at(Math.round(u), Math.round(v)); if (p >= 0) this.t[p] = this.parse(col); return this; }
  /** Lighter (+) or darker (-) by d steps. */
  add(u, v, d) { const p = this.at(Math.round(u), Math.round(v)); if (p >= 0 && this.t[p]) this.t[p] = { ...this.t[p], i: clamp(this.t[p].i + d, 0, 5) }; return this; }
  rect(u, v, w, h, col) { if (u < 0) u += this.w; if (v < 0) v += this.h; for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) if (u + x < this.w && v + y < this.h) this.set(u + x, v + y, col); return this; }
  /** The same rectangle with a lit top and left edge and a dark bottom and right one: raised. deep: the other way round. */
  bevel(u, v, w, h, col, deep) {
    if (u < 0) u += this.w; if (v < 0) v += this.h;
    this.rect(u, v, w, h, col); const s = deep ? -1 : 1;
    for (let x = 0; x < w; x++) { if (h > 1) { this.add(u + x, v, s); this.add(u + x, v + h - 1, -s); } }
    for (let y = 1; y < h - 1; y++) if (w > 2) { this.add(u, v + y, s); this.add(u + w - 1, v + y, -s); }
    return this;
  }
}
/** The everyday look of a material on a face: lit along the top and left, dark along the bottom and right, lightly worn; rusted at Mk I. */
function base(c, wear, soft) {
  const M = c.M, { w, h, seed } = c, big = Math.min(w, h) >= 4;
  for (let v = 0; v < h; v++) for (let u = 0; u < w; u++) {
    const n = hash(u, v, seed), n2 = hash(u >> 1, v >> 1, seed + 3); let i = M.b, mat = null;
    if (M.flat) { c.set(u, v, i); continue; }
    if (M.glow) { const edge = Math.min(u, v, w - 1 - u, h - 1 - v); c.set(u, v, clamp(i + (Math.min(w, h) >= 3 ? (edge === 0 ? -1 : edge >= 2 ? 1 : 0) : 0), 0, 5)); continue; }
    if (M.glass) { const d = (u + v) % 9; i += big ? (d === 3 ? 2 : d === 4 ? 1 : 0) : 0; if (u === 0 || v === h - 1) i--; c.set(u, v, clamp(i, 0, 5)); continue; }
    if (M.rough) { i += n > 0.72 ? 1 : n < 0.25 ? -1 : 0; if (n2 < 0.12) i--; }
    else { if (n > 0.93) i++; else if (n < 0.07) i--; if (n2 > 0.9 && big) i--; }
    if (soft) { c.set(u, v, clamp(i, 0, 5)); continue; }
    if (h > 2) { if (v === 0) i++; if (v === h - 1) i--; }
    if (w > 2 && !(M.dark)) { if (u === 0 && v > 0 && v < h - 1) i += n > 0.25 ? 1 : 0; if (u === w - 1) i--; }
    const rust = (M.rust || 0) + (M.metal && M.r !== "copper" && M.r !== "brass" ? wear : 0);
    if (rust && hash(u >> 1, v >> 1, seed + 7) < rust && n > 0.2) { mat = n > 0.7 ? "copper:2" : "copper:1"; }
    else if (wear > 0.2 && M.r === "brass" && n2 < 0.3) i--;
    c.set(u, v, mat || clamp(i, 0, 5));
  }
}
/** Paint helpers: each gives a function of the canvas. u, v are texels, 0 at the left and top; a negative one counts from the right or the bottom. */
const P = {
  /** A rivet in each corner, `in` texels from the edge; every: also one each so many texels along the top and bottom. */
  rivets: ({ inset = 1, every = 0, mat } = {}) => c => {
    if (c.w < 2 * inset + 3 || c.h < 2 * inset + 2) return; const top = mat ? mat + ":5" : clamp(c.M.b + 2, 0, 5), us = new Set([inset, c.w - 1 - inset]);
    if (every) for (let u = inset + every; u < c.w - 1 - inset - every / 2; u += every) us.add(Math.round(u));
    for (const u of us) for (const v of [inset, c.h - 1 - inset]) { c.set(u, v, top); if (c.h > 7) c.add(u, v + 1, -2); }
  },
  /** One bolt head, 2 by 2, lit from the top left. */
  bolt: (u, v, mat = "brass") => c => { c.set(u, v, mat + ":5"); c.set(u + 1, v, mat + ":3"); c.set(u, v + 1, mat + ":3"); c.set(u + 1, v + 1, mat + ":1"); },
  /** A joint between two plates: a dark line and the lit lip under or beside it. at: texel, or a share of the face when under 1. */
  seam: (dir = "h", at = 0.5) => c => { const n = dir === "h" ? c.h : c.w, k = at > 0 && at < 1 ? Math.round(at * n) : at < 0 ? n + at : at; for (let i = 0; i < (dir === "h" ? c.w : c.h); i++) { dir === "h" ? c.add(i, k, -2).add(i, k + 1, 1) : c.add(k, i, -2).add(k + 1, i, 1); } },
  /** Dark slots with a lit lip: air holes. dir "h": slots lie flat. No box given: the face less a border of 2. */
  grille: ({ u = 2, v = 2, w, h, step = 2, dir = "h", mat = "pit", hole = false } = {}) => c => {
    const W = w || c.w - 2 * u, H = h || c.h - 2 * v; for (let i = 0; i < (dir === "h" ? H : W); i++) for (let j = 0; j < (dir === "h" ? W : H); j++) { const x = u + (dir === "h" ? j : i), y = v + (dir === "h" ? i : j); if (i % step === 0) c.set(x, y, hole ? null : mat); else if (i % step === 1) c.add(x, y, 1); }
  },
  /** A sunk box: dark, with its lower lip lit. */
  pit: (u, v, w, h, mat = "pit") => c => { c.rect(u, v, w, h, mat); const U = u < 0 ? c.w + u : u, V = v < 0 ? c.h + v : v; for (let x = 0; x < w; x++) { c.add(U + x, V, -1); if (V + h < c.h) c.add(U + x, V + h, 1); } },
  /** A raised (or, deep, sunk) plate of another or the same metal. */
  panel: (u, v, w, h, mat, deep) => c => c.bevel(u, v, w || c.w - 2 * u, h || c.h - 2 * v, mat || c.M.b, deep),
  /** A flat band across the face with its own lit and dark edge. at: row (or share); dir "v": it stands. */
  band: (at, size = 2, mat = "brass", dir = "h") => c => { const n = dir === "h" ? c.h : c.w; let k = Math.abs(at) < 1 && at > 0 ? Math.round(at * n - size / 2) : at; if (k < 0) k += n; for (let s = 0; s < size; s++) for (let i = 0; i < (dir === "h" ? c.w : c.h); i++) { const b = c.mats[mat].b + (size > 1 ? (s === 0 ? 1 : s === size - 1 ? -1 : 0) : 0); dir === "h" ? c.set(i, k + s, mat + ":" + b) : c.set(k + s, i, mat + ":" + b); } },
  /** Warning stripes, amber paint on iron. Not a light. */
  hazard: (at = 0, size = 3, dir = "h") => c => { const n = dir === "h" ? c.h : c.w; let k = at < 0 ? n + at : at; for (let s = 0; s < size; s++) for (let i = 0; i < (dir === "h" ? c.w : c.h); i++) { const on = (i + s) % 6 < 3, col = on ? (hash(i, s, c.seed) > 0.85 ? "amber:1" : "amber:2") : "iron:2"; dir === "h" ? c.set(i, k + s, col) : c.set(k + s, i, col); } },
  /** Wound wire: rows of lit, middle, dark. */
  coil: (step = 3, dir = "h") => c => { for (let v = 0; v < c.h; v++) for (let u = 0; u < c.w; u++) { const k = (dir === "h" ? v : u) % step; c.set(u, v, clamp(c.M.b + (k === 0 ? 1 : k === step - 1 ? -2 : 0), 0, 5)); } },
  /** Gear teeth along an edge face: bright and dark by turns. */
  teeth: (step = 2, dir = "v") => c => { for (let v = 0; v < c.h; v++) for (let u = 0; u < c.w; u++) { const k = Math.floor((dir === "v" ? u : v) / step) % 2; c.set(u, v, clamp(c.M.b + (k ? -2 : 1), 0, 5)); } },
  /** A round dial, r texels to its rim: a brass rim, a dark face, ticks and a needle (degrees, 0 up, clockwise). */
  dial: (u, v, r, { rim = "brass", face = "iron:1", needle = "amber:3", turn = 40, ticks = "metallic:4" } = {}) => c => {
    if (u < 0) u += c.w; if (v < 0) v += c.h;
    for (let y = -Math.ceil(r); y <= r; y++) for (let x = -Math.ceil(r); x <= r; x++) { const d = Math.hypot(x, y); if (d > r + 0.3) continue; c.set(u + x, v + y, d > r - 0.7 ? rim + ":" + (x + y < 0 ? 5 : x + y > r * 0.7 ? 1 : 3) : face); }
    if (r >= 3) for (const [x, y] of [[0, -1], [1, 0], [-1, 0]]) c.set(u + x * Math.round(r - 1), v + y * Math.round(r - 1), ticks);
    const a = turn * Math.PI / 180; for (let k = 0; k <= r - 1.4; k += 0.5) c.set(u + Math.sin(a) * k, v - Math.cos(a) * k, needle);
  },
  /** An eye: a dark ring, a glowing ring and a hot middle. mat: cyan (default), amber, red. */
  lens: (u, v, r, mat = "cyan", rim = "iron:1") => c => {
    if (u < 0) u += c.w; if (v < 0) v += c.h; const lo = Math.floor(-r), g = c.mats[mat].b;
    for (let y = lo; y <= Math.ceil(r); y++) for (let x = lo; x <= Math.ceil(r); x++) { const d = Math.hypot(x, y); if (d > r + 0.3) continue; c.set(u + x, v + y, d > r - 0.7 ? rim : mat + ":" + (d < 0.8 ? 5 : d > r - 1.7 ? g - 1 : g)); }
    if (r >= 3) c.set(u - 1, v - 1, mat + ":5");
  },
  /** A pane with a slanted glint, in a dark frame. */
  window: (u, v, w, h, mat = "glass") => c => { if (u < 0) u += c.w; if (v < 0) v += c.h; for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) { const e = x === 0 || y === 0, d = (x + y) % 8; c.set(u + x, v + y, mat + ":" + (e ? 0 : d === 3 ? 4 : d === 4 ? 3 : 2)); } },
  /** A row or block of small lamps: every: texels apart. on: how many burn, the rest are dark. */
  lamps: (u, v, n, { mat = "cyan", every = 2, on = n, dir = "h" } = {}) => c => { for (let i = 0; i < n; i++) c.set(u + (dir === "h" ? i * every : 0), v + (dir === "h" ? 0 : i * every), i < on ? mat + ":" + (c.mats[mat].b + 1) : "iron:1"); },
  /** A level glass: a dark slot filled from the bottom up to share `fill`. */
  gauge: (u, v, w, h, fill = 0.6, mat = "cyan") => c => { if (u < 0) u += c.w; if (v < 0) v += c.h; c.rect(u, v, w, h, "iron:0"); const n = Math.round(h * fill); for (let y = 0; y < n; y++) for (let x = 0; x < w; x++) c.set(u + x, v + h - 1 - y, mat + ":" + (y === n - 1 ? 5 : x === 0 ? 3 : 2)); },
  /** A lit screen: a dark field with thin grid lines and points. dots: [[u, v], ...] inside it. */
  screen: (u, v, w, h, { mat = "cyan", step = 3, dots = [] } = {}) => c => { if (u < 0) u += c.w; if (v < 0) v += c.h; for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) c.set(u + x, v + y, x % step === step - 1 || y % step === step - 1 ? mat + ":0" : "glass:0"); for (const [x, y] of dots) c.set(u + x, v + y, mat + ":5"); },
  /** Burnt dark from one edge inward: "bottom", "top", "left", "right". */
  scorch: (edge = "bottom", depth = 4) => c => { for (let v = 0; v < c.h; v++) for (let u = 0; u < c.w; u++) { const d = { bottom: c.h - 1 - v, top: v, left: u, right: c.w - 1 - u }[edge] + hash(u, 3, c.seed) * 2 - 1; if (d < depth * 0.45) c.set(u, v, "iron:" + (hash(u, v, c.seed + 5) > 0.6 ? 2 : 1)); else if (d < depth) c.add(u, v, -2); } },
  /** More rust, whatever the tier: share 0..1. */
  rust: (share = 0.3) => c => { for (let v = 0; v < c.h; v++) for (let u = 0; u < c.w; u++) if (hash(u >> 1, v >> 1, c.seed + 17) < share) c.set(u, v, hash(u, v, c.seed) > 0.6 ? "copper:2" : "copper:1"); },
  /** Deck plate: short slanted ribs. */
  tread: () => c => { for (let v = 1; v < c.h - 1; v++) for (let u = 1; u < c.w - 1; u++) { const k = (u + (Math.floor(v / 2) % 2) * 2) % 4; if (v % 2 === 1 && k < 2) c.add(u, v, 1); else if (v % 2 === 0 && k < 2) c.add(u, v, -1); } },
  /** By hand: rows of characters, legend maps one to a colour ("." and " " leave the texel alone). */
  pixels: (u, v, rows, legend) => c => rows.forEach((r, y) => [...r].forEach((ch, x) => { if (ch in legend) c.set((u < 0 ? c.w + u : u) + x, (v < 0 ? c.h + v : v) + y, legend[ch]); })),
  /** All of one colour. */
  fill: col => c => c.rect(0, 0, c.w, c.h, col),
};

/** A paint layer's greys, by how far a texel lies from its metal's everyday step (3 darker to 2 lighter): the game multiplies them by the player's colour. */
const COAT = [104, 140, 176, 208, 232, 250];
const WEAR = { 1: 0.3, 2: 0, 3: 0 }, DENSITY = { module: 4, entity: 2, section: 1, block: 1 };
/** Runs a spec: { kind, id, tier, density, bones, cubes (each with faces painted), anim }. */
function run(spec, id, kind) {
  const errs = [], m = { kind, id, tier: spec.tier || 2, density: spec.density || DENSITY[kind], bones: [], cubes: [], mats: { ...MAT }, spec, errs };
  const has = n => m.bones.find(b => b.name === n), root = kind === "module" ? id + "_mount" : kind === "section" ? id : "root";
  /** A joint, turned about `pivot`. rot: degrees at rest, about x, then y, then z. */
  m.bone = (name, parent, pivot = [0, 0, 0], rot = [0, 0, 0]) => {
    if (kind === "block") throw new Error("a block's JSON has no bones: use m.part(name) for a piece the game moves");
    if (has(name)) throw new Error("two bones named " + name); if (parent && !has(parent)) throw new Error(`bone ${name}: no parent ${parent}`);
    if (!/^[a-z0-9_]+$/.test(name)) throw new Error("bone names are a-z 0-9 _: " + name);
    m.bones.push({ name, parent, pivot, rot }); return name;
  };
  /** Blocks only: cubes on this go to their own file ID_NAME.json, for a block entity renderer to turn. */
  m.part = name => { if (kind !== "block") throw new Error("m.part is for blocks"); m.bones.push({ name, parent: null, pivot: [0, 0, 0], rot: [0, 0, 0], part: 1 }); return name; };
  /** A material of your own: ramp of six "#RRGGBB" dark to light (or a ramp's name), b its everyday step. */
  m.mat = (name, o) => { const r = Array.isArray(o.ramp) ? "own_" + name : o.ramp; if (Array.isArray(o.ramp)) { if (o.ramp.length !== 6) throw new Error("a ramp has six steps"); RAMP[r] = o.ramp; } m.mats[name] = { b: 3, metal: 1, ...o, r }; return name; };
  if (kind === "module") { m.bones.push({ name: id, parent: null, pivot: [0, 0, 0], rot: [0, 0, 0] }, { name: root, parent: id, pivot: [0, 0, 0], rot: [0, 0, 0] }); }
  else if (kind === "entity") m.bones.push({ name: id, parent: null, pivot: [0, 0, 0], rot: [0, 0, 0] }, { name: "root", parent: id, pivot: [0, 0, 0], rot: [0, 0, 0] });
  else if (kind === "section") m.bones.push({ name: id, parent: null, pivot: [0, 0, 0], rot: [0, 0, 0] });
  else m.bones.push({ name: "root", parent: null, pivot: [0, 0, 0], rot: [0, 0, 0] });
  m.root = root;
  /** A cube from its lowest corner. bone: a name, or null for the root. See HOWTO for opt. */
  m.box = (bone, mat, o, size, opt = {}) => {
    bone = bone || root; if (!has(bone)) throw new Error("no bone " + bone); if (!m.mats[mat]) throw new Error(`no material "${mat}" (have ${Object.keys(m.mats).join(" ")})`);
    if (size.some(v => !(v > 0))) throw new Error(`a cube of ${mat} on ${bone} has a side of ${size}`);
    const known = ["rot", "about", "grow", "paint", "mirror", "name", "seed", "skip", "plain", "tier", "free", "keep", "soft", "coat"]; for (const k in opt) if (!known.includes(k)) throw new Error(`unknown cube option "${k}" (have ${known.join(" ")})`);
    if (opt.tier && ![].concat(opt.tier).includes(m.tier)) return;
    const g = opt.grow || 0, c = { n: m.cubes.length, bone, mat, o: o.map(v => v - g), size: size.map(v => v + 2 * g), tex: size, rot: opt.rot && opt.rot.some(v => v) ? opt.rot : null, opt, name: opt.name || `${mat}#${m.cubes.length}` };
    c.pivot = opt.about || c.o.map((v, i) => v + c.size[i] / 2); m.cubes.push(c);
    if (opt.mirror) { const p = opt.paint || {}, q = { ...p }; delete q.left; delete q.right; if (p.right) q.left = p.right; if (p.left) q.right = p.left;
      m.box(bone, mat, [-o[0] - size[0], o[1], o[2]], size, { ...opt, mirror: false, name: c.name + "'", paint: q, rot: opt.rot && [opt.rot[0], -opt.rot[1], -opt.rot[2]], about: opt.about && [-opt.about[0], opt.about[1], opt.about[2]] }); }
  };
  /** A cube by its middle. */
  m.c = (bone, mat, mid, size, opt) => m.box(bone, mat, mid.map((v, i) => v - size[i] / 2), size, opt);
  // a flat piece laid across `axis`: a, b sides in its plane, t along the axis, turned by `deg` in the plane. Quarter turns swap the sides, so blocks can hold them.
  const lay = (bone, mat, mid, a, b, t, axis, deg, opt = {}) => {
    let k = Math.round(deg / 90), r = deg - 90 * k; if (r === -45 && k % 2) { r = 45; k--; } if (k % 2) [a, b] = [b, a];
    const size = axis === "z" ? [a, b, t] : axis === "y" ? [a, t, b] : [t, b, a], rot = axis === "z" ? [0, 0, r] : axis === "y" ? [0, -r, 0] : [-r, 0, 0];
    m.c(bone, mat, mid, size, { ...opt, rot });
  };
  const off = (mid, axis, r, deg) => { const q = deg * Math.PI / 180, x = Math.cos(q) * r, y = Math.sin(q) * r; return axis === "z" ? [mid[0] + x, mid[1] + y, mid[2]] : axis === "y" ? [mid[0] + x, mid[1], mid[2] + y] : [mid[0], mid[1] + y, mid[2] + x]; };
  /** An eight-sided hoop round `mid`, its hole along `axis`: r to the middle of the bar, w wide along the axis, t thick. mats: one name, or a list gone round (null leaves a gap). */
  m.ring = (bone, mid, r, w, t, axis, mats, opt = {}) => { mats = [].concat(mats); const len = 2 * r * Math.tan(Math.PI / 8) + t * 0.42; for (let i = 0; i < 8; i++) { const mat = mats[i % mats.length], g = i % 2 ? 0.05 : 0; if (mat) lay(bone, mat, off(mid, axis, r, i * 45), t + g, len, w + 2 * g, axis, i * 45, { ...opt, name: (opt.name || "ring") + "." + i }); } };
  /** A solid eight-sided drum: r to the flats, len along `axis`. Paint its ends through `paint.front` and so on; "end" faces show best on a cube of their own. */
  m.drum = (bone, mat, mid, r, len, axis, opt = {}) => { const s = 2 * r * Math.tan(Math.PI / 8), soft = { x: ["left", "right"], y: ["top", "bottom"], z: ["front", "back"] }[axis]; [0, 45, 90, 135].forEach((d, i) => lay(bone, mat, mid, 2 * r, s, len + [0.16, 0.08, 0, 0.24][i], axis, d, { soft, ...opt, name: (opt.name || "drum") + "." + i })); };
  /** A cog: a drum with eight teeth (sixteen when fine). */
  m.cog = (bone, mat, mid, r, w, axis, { fine, tooth = r * 0.28, ...opt } = {}) => { m.drum(bone, mat, mid, r - tooth, w, axis, { ...opt, name: (opt.name || "cog") }); const step = fine ? 22.5 : 45, tw = fine ? r * 0.2 : r * 0.34; for (let i = 0; i < 180 / step; i++) lay(bone, mat, mid, 2 * r, tw, w * (0.7 + (i % 4) * 0.06), axis, i * step, { ...opt, name: (opt.name || "cog") + ".t" + i }); };
  /** A pipe through points, each step along one axis; t thick. Elbows get a collar of `collar`. */
  m.pipe = (bone, mat, pts, t, { collar, ...opt } = {}) => { for (let i = 1; i < pts.length; i++) { const a = pts[i - 1], b = pts[i], d = b.map((v, k) => v - a[k]), ax = d.findIndex(v => v); if (d.filter(v => v).length !== 1) throw new Error("each step of a pipe goes along one axis"); const g = i % 2 ? 0 : 0.04; m.c(bone, mat, a.map((v, k) => (v + b[k]) / 2), d.map((v, k) => k === ax ? Math.abs(v) + t - 2 * g * 2 : t - 2 * g), { ...opt, name: (opt.name || "pipe") + "." + i }); if (collar && i < pts.length - 1) m.c(bone, collar, b, [t + 0.3, t + 0.3, t + 0.3], { name: (opt.name || "pipe") + ".elbow" + i }); } };
  spec.build(m, P);
  if (!m.cubes.length) throw new Error("no cubes");
  // paint
  for (const c of m.cubes) {
    const [w, h, d] = c.tex.map(v => Math.max(1, Math.round(v * m.density))), dim = { front: [w, h], back: [w, h], right: [d, h], left: [d, h], top: [w, d], bottom: [w, d] };
    const paint = c.opt.paint || {}; for (const k in paint) if (!FACES.includes(k) && !GROUP[k]) throw new Error(`cube ${c.name}: no face "${k}" (have ${FACES.join(" ")} all sides ends)`);
    c.faces = {};
    for (const f of FACES) {
      if ([].concat(c.opt.skip || []).includes(f)) continue;
      const [nu, nv] = dim[f], cv = new Canvas(nu, nv, m.mats, c.mat, strHash(c.mat + nu + "x" + nv + (f === "top" || f === "bottom" ? f : "")) + (c.opt.seed || 0) * 101, f); base(cv, WEAR[m.tier] || 0, [].concat(c.opt.soft || []).includes(f));
      const todo = Object.keys(GROUP).filter(g => paint[g] && GROUP[g].includes(f)).flatMap(g => paint[g]).concat(paint[f] || []);
      if (!todo.length && !c.opt.plain && !c.opt.soft && Math.min(nu, nv) >= 8 && ["andesite", "iron", "tan"].includes(cv.M.r)) P.rivets()(cv);
      for (const fn of todo) fn(cv);
      const bare = !c.opt.coat || Array.isArray(c.opt.coat) && !c.opt.coat.includes(f); if (c.opt.coat && m.mats[c.mat].glow) throw new Error(`cube ${c.name}: a light takes no coat of paint`);
      c.faces[f] = { w: nu, h: nv, t: cv.t.map(t => t && { coat: t.coat ? t.coat : bare || t.r !== cv.M.r ? 0 : COAT[clamp(t.i - cv.M.b + 3, 0, 5)], rgb: [1, 3, 5].map(i => parseInt(RAMP[t.r][t.i].substr(i, 2), 16)), a: t.a, glow: m.mats[t.k].glow ? 1 : 0, accent: m.mats[t.k].accent ? (t.i >= 4 ? 255 : t.i >= 2 ? 120 : 60) : 0 }) };
    }
  }
  m.anim = spec.anim || {};
  return m;
}
module.exports = { RAMP, MAT, P, FACES, Canvas, run, base, hash, DENSITY };
