// Matrices (three rows of four), boxes and the checks that look at solids: touching, buried and flickering faces.
const mul = (a, b) => { const o = []; for (let i = 0; i < 3; i++) for (let j = 0; j < 4; j++) o.push(a[i * 4] * b[j] + a[i * 4 + 1] * b[4 + j] + a[i * 4 + 2] * b[8 + j] + (j === 3 ? a[i * 4 + 3] : 0)); return o; };
const I = [1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0];
/** Turn about p: x first, then y, then z (degrees), as GeckoLib does. s: scale. */
const turn = (p, d, s = [1, 1, 1]) => {
  const [x, y, z] = d.map(v => v * Math.PI / 180), cx = Math.cos(x), sx = Math.sin(x), cy = Math.cos(y), sy = Math.sin(y), cz = Math.cos(z), sz = Math.sin(z);
  const m = [cz * cy, cz * sy * sx - sz * cx, cz * sy * cx + sz * sx, 0, sz * cy, sz * sy * sx + cz * cx, sz * sy * cx - cz * sx, 0, -sy, cy * sx, cy * cx, 0];
  for (let i = 0; i < 3; i++) for (let j = 0; j < 3; j++) m[i * 4 + j] *= s[j];
  for (let i = 0; i < 3; i++) m[i * 4 + 3] = p[i] - m[i * 4] * p[0] - m[i * 4 + 1] * p[1] - m[i * 4 + 2] * p[2]; return m;
};
const put = (m, p) => [0, 4, 8].map(i => m[i] * p[0] + m[i + 1] * p[1] + m[i + 2] * p[2] + m[i + 3]);
const dir = (m, p) => [0, 4, 8].map(i => m[i] * p[0] + m[i + 1] * p[1] + m[i + 2] * p[2]);
const dot = (a, b) => a[0] * b[0] + a[1] * b[1] + a[2] * b[2], sub = (a, b) => a.map((v, i) => v - b[i]), cross = (a, b) => [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]], len = a => Math.hypot(...a);
const lerp = (a, b, k) => a + (b - a) * k;
/** An animation channel's value at time s: { "0": [x,y,z], ... }, or a function of the time. */
function sample(ch, s, ease) {
  if (typeof ch === "function") return ch(s);
  const k = Object.keys(ch).map(Number).sort((a, b) => a - b), v = t => ch[Object.keys(ch).find(q => +q === t)]; if (s <= k[0]) return v(k[0]); if (s >= k[k.length - 1]) return v(k[k.length - 1]);
  let i = 1; while (k[i] < s) i++; let q = (s - k[i - 1]) / (k[i] - k[i - 1]); if (ease === "easeInOutSine") q = 0.5 - Math.cos(Math.PI * q) / 2; return v(k[i - 1]).map((a, j) => lerp(a, v(k[i])[j], q));
}
/** Where each bone stands, at rest or at a time of an animation. */
function boneMats(m, anim, t) {
  const at = {}; for (const b of m.bones) { const A = anim && anim.bones[b.name] || {}, r = A.rot ? sample(A.rot, t, A.ease) : [0, 0, 0], g = A.move ? sample(A.move, t, A.ease) : [0, 0, 0], s = A.scale ? sample(A.scale, t, A.ease) : [1, 1, 1], L = turn(b.pivot, b.rot.map((v, i) => v + r[i]), s); for (let i = 0; i < 3; i++) L[i * 4 + 3] += g[i]; at[b.name] = b.parent ? mul(at[b.parent], L) : L; } return at;
}
/** The six faces of a cube: four corners from the top left as seen from outside (the canvas's order: left top, right top, right bottom, left bottom) and the way it looks. */
const SIDES = { front: [[1, 1, 0], [0, 1, 0], [0, 0, 0], [1, 0, 0], [0, 0, -1]], back: [[0, 1, 1], [1, 1, 1], [1, 0, 1], [0, 0, 1], [0, 0, 1]], right: [[1, 1, 1], [1, 1, 0], [1, 0, 0], [1, 0, 1], [1, 0, 0]], left: [[0, 1, 0], [0, 1, 1], [0, 0, 1], [0, 0, 0], [-1, 0, 0]],
  top: [[1, 1, 1], [0, 1, 1], [0, 1, 0], [1, 1, 0], [0, 1, 0]], bottom: [[1, 0, 0], [0, 0, 0], [0, 0, 1], [1, 0, 1], [0, -1, 0]] };
/** A box `o` to `o + size` under the matrix `M`: its middle, and its three ways with half its length along each. */
const solid = (M, o, size) => ({ M, o, size, mid: put(M, o.map((v, i) => v + size[i] / 2)), ax: [0, 1, 2].map(i => { const v = [M[i], M[4 + i], M[8 + i]], l = len(v) || 1; return { d: v.map(q => q / l), h: size[i] * l / 2 }; }) });
function solids(m, mats) { return m.cubes.map(c => ({ c, ...solid(c.rot ? mul(mats[c.bone], turn(c.pivot, c.rot)) : mats[c.bone], c.o, c.size), open: Object.values(c.faces).some(f => f.t.some(t => !t || t.a < 255)) })); }
const corners = (s, side) => SIDES[side].slice(0, 4).map(k => put(s.M, k.map((v, i) => s.c.o[i] + v * s.c.size[i])));
const inside = (s, p, eps = 0) => { const d = sub(p, s.mid); return s.ax.every(a => Math.abs(dot(d, a.d)) <= a.h + eps); };
/** Do two boxes touch over a patch (not only at an edge or a corner)? */
function touch(a, b) {
  const d = sub(b.mid, a.mid), axes = [...a.ax.map(x => x.d), ...b.ax.map(x => x.d)]; for (const x of a.ax) for (const y of b.ax) { const c = cross(x.d, y.d), l = len(c); if (l > 1e-4) axes.push(c.map(v => v / l)); }
  let thin = 0; for (const [i, n] of axes.entries()) { const r = s => s.ax.reduce((t, x) => t + Math.abs(dot(x.d, n)) * x.h, 0), over = r(a) + r(b) - Math.abs(dot(d, n)); if (over < -0.012) return false; if (i < 3 && over < 0.05) thin++; } return thin < 2;
}
/** The nearest two points of the segments p to q and r to s are this far apart. */
function segments(p, q, r, s) {
  const u = sub(q, p), v = sub(s, r), w = sub(p, r), a = dot(u, u), b = dot(u, v), c = dot(v, v), d = dot(u, w), e = dot(v, w), D = a * c - b * b, cl = x => Math.max(0, Math.min(1, x));
  let k = D > 1e-9 ? cl((b * e - c * d) / D) : 0, h = c > 1e-9 ? (b * k + e) / c : 0; if (h < 0 || h > 1) { h = cl(h); k = a > 1e-9 ? cl((b * h - d) / a) : 0; } return len(w.map((x, i) => x + u[i] * k - v[i] * h));
}
/**
 * How far apart two boxes stand; under 0 how deep they are in each other: the shortest push that would part them. Past `far` the exact gap is not
 * worked out: what comes back is then more than `far`, and no more than the gap.
 */
function gap(a, b, far = Infinity) {
  const d = sub(b.mid, a.mid), axes = [...a.ax.map(x => x.d), ...b.ax.map(x => x.d)]; for (const x of a.ax) for (const y of b.ax) { const c = cross(x.d, y.d), l = len(c); if (l > 1e-4) axes.push(c.map(v => v / l)); }
  let most = -Infinity; for (const n of axes) { const r = s => s.ax.reduce((t, x) => t + Math.abs(dot(x.d, n)) * x.h, 0), apart = Math.abs(dot(d, n)) - r(a) - r(b); if (apart > most) most = apart; if (most > far) return most; }
  if (most <= 0) return most;
  const pts = s => [0, 1, 2, 3, 4, 5, 6, 7].map(k => s.mid.map((v, i) => v + s.ax.reduce((t, x, j) => t + (k >> j & 1 ? 1 : -1) * x.h * x.d[i], 0))), A = pts(a), B = pts(b);
  const off = (s, p) => { const e = sub(p, s.mid); return Math.hypot(...s.ax.map(x => Math.max(0, Math.abs(dot(e, x.d)) - x.h))); }, EDGES = [0, 1, 2, 3, 4, 5, 6, 7].flatMap(k => [1, 2, 4].filter(j => !(k & j)).map(j => [k, k | j]));
  let least = Math.min(...A.map(p => off(b, p)), ...B.map(p => off(a, p))); for (const [i, j] of EDGES) for (const [k, l] of EDGES) least = Math.min(least, segments(A[i], A[j], B[k], B[l])); return least;
}
/** Groups of cubes that hang together. */
function groups(S) { const g = S.map((_, i) => i), f = i => g[i] === i ? i : (g[i] = f(g[i])); for (let i = 0; i < S.length; i++) for (let j = i + 1; j < S.length; j++) if (f(i) !== f(j) && touch(S[i], S[j])) g[f(i)] = f(j); const by = {}; S.forEach((s, i) => (by[f(i)] = by[f(i)] || []).push(s)); return Object.values(by).sort((a, b) => b.length - a.length); }
/** Is this face wholly under one other solid cube of the same bone? */
function buried(S, s, side) { const n = dir(s.M, SIDES[side][4]), P = corners(s, side), mid = [0, 1, 2].map(i => (P[0][i] + P[2][i]) / 2), Q = P.map(p => p.map((v, i) => lerp(v, mid[i], 0.002) + n[i] * 0.004)); return S.some(o => o !== s && !o.open && o.c.bone === s.c.bone && Q.every(p => inside(o, p))); }
/** Pairs of faces that look the same way out of the same plane and overlap in sight: the card can't tell which is in front. */
function flicker(S, tol = 0.024) {
  const F = []; for (const s of S) for (const side in s.c.faces) if (!s.c.faces[side].buried) { const n = dir(s.M, SIDES[side][4]), l = len(n), N = n.map(v => v / l), p = corners(s, side); F.push({ s, side, p, n: N, d: dot(N, p[0]) }); }
  const bad = [];
  for (let i = 0; i < F.length; i++) for (let j = i + 1; j < F.length; j++) {
    const a = F[i], b = F[j]; if (a.s === b.s || dot(a.n, b.n) < 0.9998 || Math.abs(a.d - b.d) > tol) continue;
    const U = sub(a.p[1], a.p[0]), u = U.map(v => v / len(U)), v = cross(a.n, u), flat = q => q.map(p => [dot(p, u), dot(p, v)]); let poly = flat(b.p), A = flat(a.p);
    const area = q => { let t = 0; q.forEach((p, k) => { const n = q[(k + 1) % q.length]; t += p[0] * n[1] - p[1] * n[0]; }); return t / 2; }; if (area(A) < 0) A = A.reverse();
    for (let k = 0; k < 4 && poly.length; k++) { const p = A[k], q = A[(k + 1) % 4], side = r => (q[0] - p[0]) * (r[1] - p[1]) - (q[1] - p[1]) * (r[0] - p[0]), out = []; poly.forEach((r, h) => { const w = poly[(h + 1) % poly.length], x = side(r), y = side(w); if (x >= 0) out.push(r); if (x * y < 0) out.push([0, 1].map(c => r[c] + (w[c] - r[c]) * x / (x - y))); }); poly = out; }
    if (poly.length < 3 || Math.abs(area(poly)) < 0.02) continue;
    const back = poly.map(([x, y]) => [0, 1, 2].map(c => u[c] * x + v[c] * y + a.n[c] * (Math.max(a.d, b.d) + 0.004))); if (S.some(o => o !== a.s && o !== b.s && !o.open && back.every(p => inside(o, p, 0.001)))) continue;
    bad.push({ a: a.s.c.name, fa: a.side, b: b.s.c.name, fb: b.side, area: Math.abs(area(poly)) });
  }
  return bad;
}
module.exports = { mul, turn, put, dir, dot, sub, cross, len, sample, boneMats, solid, gap, solids, corners, inside, SIDES, groups, buried, flicker, I };
