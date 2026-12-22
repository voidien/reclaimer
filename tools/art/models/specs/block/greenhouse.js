// A glass dome over a planted tray, the same from its four sides. Translucent.
module.exports = {
  about: "a greenhouse: an andesite tray on brass feet with a copper water pipe round it, rows of plain green plants in dark soil, a faceted glass dome on brass ribs, a vent cap. Static, translucent",
  particle: "andesite",
  build(m, P) {
    m.mat("pane", { ramp: ["#4C93AD", "#74C0DA", "#9FE2FF", "#BCEBFF", "#D6F4FF", "#F4F6F7"], b: 2, alpha: 50, flat: 1, metal: 0 });
    m.mat("soil", { ramp: ["#17110D", "#221912", "#2E2118", "#3B2B1E", "#4A3726", "#5A4430"], b: 2, rough: 1, metal: 0 });
    m.mat("leaf", { ramp: ["#16351C", "#1F4D27", "#2C6A34", "#3F8A44", "#5FA957", "#8CC873"], b: 3, rough: 1, metal: 0 });
    for (const x of [-6.4, 6.4]) for (const z of [-6.4, 6.4]) m.c(null, "brass", [x, 0.6, z], [3, 1.2, 3], { name: "foot" });
    m.box(null, "andesite", [-7.4, 1.05, -7.4], [14.8, 3.85, 14.8], { name: "tray", plain: true, paint: { sides: P.seam("h", 2) } });
    for (const s of [-1, 1]) { m.c(null, "copper", [0, 4.4, s * 7.4], [16, 1.2, 1.2], { name: "pipe x" }); m.c(null, "copper", [s * 7.4, 4.36, 0], [1.2, 1.2, 13.6], { name: "pipe z" }); }
    // a flat port in the middle of each side; water in at the front, oxygen out at the back
    for (const s of [-1, 1]) { m.c(null, "brass", [0, 2.5, s * 7.4], [5, 2.8, 0.9], { name: "valve", paint: { sides: P.pit(1, 1, 3, 1) } }); m.c(null, "iron", [s * 7.4, 2.5, 0], [0.9, 2.8, 5], { name: "port", plain: true }); }
    m.box(null, "soil", [-6.8, 4.6, -6.8], [13.6, 1, 13.6], { name: "soil" });
    // low rows
    const row = c => { for (let u = 0; u < c.w; u++) for (let v = 0; v < c.h; v++) if ((u * 7 + v * 3) % 5 === 0) c.add(u, v, 2); else if ((u * 3 + v) % 4 === 0) c.add(u, v, -1); };
    for (const z of [-4.6, 4.6]) for (const x of [-4.4, 0, 4.4]) m.c(null, "leaf", [x, 6.5, z], [2.8, 2, 2.4], { name: "tuft", seed: x * 3 + z, paint: { all: row } });
    // tall ones: two crossed cards each
    const card = ["..l..l.", ".ll.ll.", "..lsl..", "l..s.ll", ".llsll.", "...s...", ".l.s.l.", "..lsl.."], paint = { all: c => { c.t.fill(null); if (c.w > 3) P.pixels(0, 0, card, { l: "leaf:4", s: "leaf:2" })(c); } };
    for (const [x, z] of [[-3, 0], [2.4, 0.2]]) for (const a of [45, -45]) m.c(null, "leaf", [x, 9.4, z], [7, 8, 0.12], { rot: [0, a, 0], name: "stem", paint });
    // the dome: wall, two facets, crown. Each pane is glass with its brass ribs painted in; a facet narrows, so its corners are cut away
    const pane = (lose, bottom) => c => { const q = c.h > 1 ? lose / c.h : 0; for (let v = 0; v < c.h; v++) { const e = Math.round((c.h - 1 - v) * q); for (let u = 0; u < c.w; u++) c.set(u, v, u < e || u >= c.w - e ? null : u === e || u === c.w - 1 - e || (c.w > 9 && u === c.w >> 1) ? "brass:" + (u === e ? 4 : 3) : v === 0 ? "brass:4" : bottom && v === c.h - 1 ? "brass:2" : "pane:" + ((u + v) % 7 === 2 ? 5 : 2)); } };
    const none = c => c.t.fill(null);
    const facet = (half, y, len, deg, next, name) => { const mid = y + len / 2; for (const s of [-1, 1]) {
      m.c(null, "pane", [0, mid, s * half], [2 * half, len, 0.2], { about: [0, y, s * half], rot: [s * -deg, 0, 0], name: name + " z" + s, free: "a pane in its ribs", paint: { front: pane(half - next, !deg), back: pane(half - next, !deg), top: none, bottom: none, left: none, right: none } });
      m.c(null, "pane", [s * half, mid, 0], [0.2, len, 2 * half], { about: [s * half, y, 0], rot: [0, 0, s * deg], name: name + " x" + s, free: "a pane in its ribs", paint: { left: pane(half - next, !deg), right: pane(half - next, !deg), top: none, bottom: none, front: none, back: none } }); } };
    facet(7, 5, 4, 0, 7, "wall"); facet(7, 9, 4, 22.5, 5.47, "facet a"); facet(5.47, 12.7, 3, 45, 3.35, "facet b");
    m.c(null, "pane", [0, 14.8, 0], [6.8, 0.2, 6.8], { name: "crown", free: "a pane in its ribs", paint: { ends: pane(0, true), sides: none } });
    m.c(null, "brass", [0, 15.4, 0], [3, 1.2, 3], { name: "vent cap", paint: { top: P.grille({ u: 0, v: 0, w: 3, h: 3 }) } });
  },
};
