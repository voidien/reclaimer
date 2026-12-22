// The stone of a debris storm: darker and cooler than cobblestone, near the asteroids' metal and carbon rock.
const { hash } = require("../../kit/kit.js");
exports.stone = m => m.mat("stone", { ramp: ["#1F2128", "#2F323A", "#434853", "#59606C", "#76808C", "#9BA5B0"], b: 2, metal: 0, rough: 1 });
/** Broken stone: a face split by slanted cracks into flat facets, each of one step, the lit lip on the upper left of a crack. lift: steps paler, for a fresh break. */
exports.broken = (lift = 0) => c => {
  const r = k => hash(c.seed, k, 11), up = c.face === "top" ? 1 : 0, cuts = [0, 1].map(k => { const a = (r(k) * 0.9 + 0.35 + k * 1.5), n = [Math.cos(a), Math.sin(a)]; return { n, d: n[0] * c.w * (0.3 + 0.4 * r(k + 4)) + n[1] * c.h * (0.3 + 0.4 * r(k + 8)) }; });
  const zone = (u, v) => cuts.reduce((t, q, k) => t + (q.n[0] * u + q.n[1] * v > q.d ? 1 << k : 0), 0), tone = [1, 0, 1, -1].map((t, i) => t * (i === 3 ? 1 : r(20 + i) > 0.35 ? 1 : 0));
  for (let v = 0; v < c.h; v++) for (let u = 0; u < c.w; u++) {
    const z = zone(u, v); let i = 2 + lift + up + tone[z];
    if (z !== zone(u + 1, v) || z !== zone(u, v + 1)) i++;
    if (v === 0 || u === 0) i++; if (v === c.h - 1 || u === c.w - 1) i--;
    if (hash(u, v, c.seed) > 0.95) i--;
    c.set(u, v, "stone:" + Math.max(0, Math.min(5, i)));
  }
};
