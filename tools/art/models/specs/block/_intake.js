// An air scoop lying on a hull: a slanting hood on two cheeks, a brass rim round its mouth, louvres in it and a dark well behind them.
// Its mouth looks to the front; `across` turns it to the side, for a wall, where a block's model can't be rolled.
module.exports = across => ({
  about: "a grille-mouthed scoop under a slanting hood", particle: "andesite",
  build(m, P) {
    const box = (mat, [x, y, z], [w, h, d], opt = {}) => {
      const lean = opt.lean || 0;
      const o = { plain: !opt.paint, ...opt };
      delete o.lean;
      if (across) m.box(null, mat, [z, y, x], [d, h, w], { ...o, ...(lean ? { rot: [0, 0, -lean] } : {}) });
      else m.box(null, mat, [x, y, z], [w, h, d], { ...o, ...(lean ? { rot: [lean, 0, 0] } : {}) });
    };
    box("andesite", [-8, 0, -8], [16, 2, 16], { name: "foot", paint: { top: P.rivets({ every: 4 }) } });
    // The well, dark, that the louvres stand before.
    box("pit", [-6, 2, -4], [12, 5, 9], { name: "well" });
    box("pit", [-6, 7, -4], [12, 1.5, 3], { name: "well top" });
    // The cheeks, in steps that end inside the hood.
    [[-7, 8.55], [-3, 6.9], [1, 5.24]].forEach(([z, h]) => {
      for (const x of [-7.5, 6]) box("andesite", [x, 2, z], [1.5, h, 4], { name: "cheek" });
    });
    for (const x of [-7.5, 6]) box("andesite", [x, 2, 5], [1.5, 3.9, 2], { name: "cheek end" });
    // The hood, highest at the mouth, and its foot at the back.
    box("andesite", [-7.9, 7.6, -7.6], [15.8, 1.6, 15.6], { lean: 22.5, name: "hood", paint: { top: [P.rivets({ every: 5 }), P.seam("v", 0.5)] } });
    box("iron", [-6, 2, 6], [12, 3.2, 1.4], { name: "back" });
    // The rim of the mouth.
    box("brass", [-8, 10.6, -7.9], [16, 1.6, 1.8], { name: "brow" });
    for (const x of [-8, 6.5]) box("brass", [x, 2, -7.9], [1.5, 8.6, 1.2], { name: "jamb" });
    box("brass", [-6.5, 2, -7.9], [13, 0.9, 1.2], { name: "sill" });
    for (const y of [3.6, 5.6, 7.6, 9.4]) box("iron", [-6.5, y, -7.2], [13, 0.6, 2.6], { lean: -22.5, name: "louvre" });
  },
});
