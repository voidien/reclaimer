// The Crew Station: the front (-Z) is where its sitter looks, with the console there; the back is to +Z. Lower and plainer than the Helm it stands beside.
module.exports = {
  about: "a crew chair: a low andesite pedestal on an iron foot, a padded brown pan and short back with a brass rail, brass arm rests, and at the knees a small slanted console on an iron post with a dark glass screen and a copper dial. Static",
  particle: "andesite", json: { display: { gui: { rotation: [30, 225, 0], translation: [0, -1.4, 0], scale: [0.52, 0.52, 0.52] } } },
  build(m, P) {
    m.mat("pad", { ramp: ["#3B1E14", "#4F2B1E", "#6B3F2A", "#8A5A3C", "#A87450", "#C4946C"], b: 3, metal: 0 });
    // dark glass: it fills the low part of its sitter's view, behind their hotbar, so only its lines are bright
    m.mat("glass", { ramp: ["#0B2028", "#102D38", "#163D4A", "#1E5262", "#2E7C90", "#55B9C9"], b: 1, metal: 0 });
    const readout = c => { for (let v = 0; v < c.h; v++) for (let u = 0; u < c.w; u++) c.set(u, v, v === 0 || u === 0 ? 2 : 1); for (let u = 1; u < c.w - 1; u++) if (u % 3) c.set(u, c.h >> 1, 4); c.set(c.w >> 1, Math.max(0, (c.h >> 1) - 1), 5); };
    // a quilted cushion, as the Uplink Seat's: soft rolls n texels high, a seam down the middle, a brass button where the seams cross
    const pad = (n, middle) => c => { const k = c.w >> 1; for (let v = 0; v < c.h; v++) for (let u = 0; u < c.w; u++) { const r = v % n, seam = r === n - 1 && v < c.h - 2, i = u === c.w - 1 || v === c.h - 1 ? 2 : r === 0 || u === 0 ? 4 : 3; c.set(u, v, seam ? (middle && (u === k || u === k - 1) ? "brass:4" : 2) : middle && u === k && c.w > 6 ? i - 1 : i); } };
    // foot and pedestal
    m.box(null, "iron", [-6, 0, -3], [12, 1.6, 10], { name: "foot", plain: true, paint: { sides: P.rivets({ every: 4, inset: 0 }) } });
    m.box(null, "andesite", [-3.5, 1.6, -0.6], [7, 3.6, 6.2], { name: "pedestal", paint: { left: P.grille({ u: 1, v: 1, w: 4, h: 2 }), right: P.grille({ u: 1, v: 1, w: 4, h: 2 }) } });
    // the pan and its cushion
    m.box(null, "andesite", [-6, 5.2, -3.6], [12, 1.6, 11], { name: "pan", plain: true });
    m.box(null, "pad", [-5, 6.7, -4], [10, 2, 9.4], { name: "cushion", paint: { sides: pad(9), top: pad(5, true) } });
    // the back: a shell, its cushion and a rail
    m.box(null, "andesite", [-5.4, 6.8, 5.6], [10.8, 9.6, 1.8], { name: "back shell", paint: { back: [P.rivets(), P.panel(3, 2, 5, 5, "iron")] } });
    m.box(null, "pad", [-4.4, 8.4, 4.2], [8.8, 7.4, 1.8], { name: "back cushion", paint: { sides: pad(9), front: pad(4, true) } });
    m.box(null, "brass", [-5.8, 16, 5.3], [11.6, 1.3, 2.4], { name: "back rail", plain: true });
    // arm rests, in brass on iron posts
    m.box(null, "iron", [-7, 5.8, 3.2], [1.4, 5, 1.4], { name: "arm post", mirror: true, plain: true });
    m.box(null, "brass", [-7.4, 10.6, -1.6], [2, 1.2, 7.6], { name: "arm rest", mirror: true, plain: true });
    // the console: a post up from the foot, a slanted desk, its screen and lamps
    m.box(null, "iron", [-1.4, 0.1, -7], [2.8, 9.6, 2.2], { name: "console post", plain: true, paint: { front: [P.band(1, 1, "brass"), P.band(7, 1, "brass")] } });
    m.pipe(null, "copper", [[2.3, 9.6, -5.6], [2.3, 3.2, -5.6], [2.3, 3.2, -1], [2.3, 3.2, 0]], 1, { collar: "brass", name: "pipe" });
    m.box(null, "iron", [-2.6, 0.05, -7.6], [5.2, 1.2, 5.2], { name: "console foot", plain: true });
    m.c(null, "andesite", [0, 10.6, -5.9], [11, 2, 4.6], { name: "desk", rot: [22.5, 0, 0], paint: { front: P.rivets({ every: 4 }), bottom: P.fill("iron:2") } });
    m.c(null, "brass", [0, 12.1, -7.7], [11.4, 1, 1], { name: "desk lip", rot: [22.5, 0, 0], plain: true });
    m.c(null, "glass", [-1.4, 11.7, -5.5], [5.4, 0.5, 2.8], { name: "screen", rot: [22.5, 0, 0], paint: { top: readout } });
    m.c(null, "copper", [3.4, 11.7, -5.5], [2.4, 0.9, 2.4], { name: "dial", rot: [22.5, 0, 0], plain: true, paint: { top: P.fill("copper:4") } });
  },
};
