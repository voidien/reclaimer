// The ring station, 14 blocks across, a hologram on the Holo Projector (`entity/station`). Its bones and their pivots are the ones the first model had.
// Everything goes round the middle: `at` lays a cube at `a` degrees (0 the front, 90 the right) and `r` out, its own front looking outward.
module.exports = {
  about: "a ring station: an andesite hub under a copper dome, three rings one in another with lit windows and brass rails, three glass sun wings, three booms, three pairs of long curved docking arms in brass collars",
  density: 1,
  build(m, P) {
    const Y = 113.6, S = "st";
    m.bone(S, "root", [0, Y, 0]);
    const at = (bone, mat, a, r, y, size, name, o = {}) => m.c(bone, mat, [Math.sin(a * Math.PI / 180) * r, y, -Math.cos(a * Math.PI / 180) * r], size, { ...o, rot: [0, -a, 0], name: name + a });
    /** n bars round the middle; every other one a hair bigger, so the joints don't flicker. */
    const hoop = (n, mat, r, y, size, name, paint) => { for (let i = 0; i < n; i++) at(S, mat, i * 360 / n, r, y, size, name, { paint, plain: true, grow: i % 2 ? 0.05 : 0 }); };
    const stack = (mat, y, h, r, name, paint) => m.drum(S, mat, [0, y + h / 2, 0], r, h, "y", { name, paint: paint && { sides: paint } });
    const panes = (u, v, n, step, w = 3, h = 2) => c => { for (let i = 0; i < n; i++) { c.rect(u + i * step - 1, v - 1, w + 2, h + 2, "iron:1"); c.rect(u + i * step, v, w, h, i % 4 === 2 ? "glass:2" : "amber:3"); c.set(u + i * step, v, i % 4 === 2 ? "glass:4" : "amber:4"); } };
    // hub, from the bottom up
    m.c(S, "iron", [0, 37.6, 0], [2, 36, 2], { name: "keel mast", paint: { sides: P.coil(6) } });
    m.c(S, "brass", [0, 21, 0], [4, 4, 4], { name: "keel tip" });
    stack("copper", 53.6, 8.2, 3.4, "keel foot"); stack("brass", 61.4, 2, 7, "keel collar");
    stack("andesite", 63, 15, 6, "keel", P.seam("h", 0.5));
    stack("iron", 77.6, 16, 10, "stem", [P.grille({ u: 1, v: 3, h: 10, w: 6, step: 3 })]);
    stack("brass", 76.4, 2.4, 11, "stem trim");
    stack("andesite", 93.6, 12.2, 14, "lower hub", [panes(4, 5, 1, 1, 4, 3)]);
    stack("andesite", 105.6, 16, 18, "hub", [P.band(1, 2, "brass"), P.band(-3, 2, "brass"), panes(2, 7, 2, 7, 4, 3)]);
    stack("iron", 121.5, 8, 14, "upper hub", [panes(4, 3, 1, 1, 4, 2)]);
    stack("brass", 128.8, 1.6, 14.6, "dome sill");
    stack("copper", 129.8, 7.9, 9.4, "dome"); stack("copper", 137.4, 5, 6.5, "dome top"); stack("brass", 142, 3.6, 3.4, "dome cap");
    m.c(S, "iron", [0, 161, 0], [2, 32, 2], { name: "mast", paint: { sides: P.coil(6) } });
    m.c(S, "brass", [0, 156, 0], [6, 1.4, 6], { name: "mast vane" }); m.c(S, "cyan", [0, 177.6, 0], [3, 3, 3], { name: "mast lamp" });
    for (const a of [0, 120, 240]) { at(S, "iron", a, 5.4, 145.6, [1.6, 16, 1.6], "aerial"); at(S, "cyan", a, 5.4, 154.2, [2, 2, 2], "aerial lamp"); }
    // the three rings
    hoop(12, "iron", 30.4, Y, [16.4, 6, 6], "hub ring", { front: P.band(2, 2, "copper"), back: P.band(2, 2, "copper") });
    for (let a = 0; a < 360; a += 60) { at(S, "brass", a, 41, Y, [2.4, 2.4, 22], "spoke"); at(S, "iron", a, 23, Y, [4, 4, 12], "root"); }
    hoop(16, "andesite", 51.2, Y, [21, 8, 10], "ring", { front: panes(3, 3, 3, 7), back: panes(3, 3, 3, 7) });
    hoop(16, "copper", 51.2, Y + 5, [20.4, 2, 6], "ring roof"); hoop(16, "iron", 51.2, Y - 4.4, [20.4, 1.2, 6], "ring floor");
    hoop(24, "andesite", 108.8, Y, [29.4, 8, 10], "rim", { front: [panes(4, 3, 3, 9), c => c.rect(0, 0, 1, c.h, "iron:2")], back: [panes(4, 3, 3, 9), c => c.rect(0, 0, 1, c.h, "iron:2")] });
    hoop(24, "brass", 108.8, Y + 5, [28.8, 2, 6], "rim rail"); hoop(24, "iron", 108.8, Y - 4.4, [28.8, 1.2, 6], "rim floor");
    for (let a = 0; a < 360; a += 60) { at(S, "brass", a, 114.6, Y, [8, 7.6, 3], "port"); at(S, "cyan", a, 116.2, Y, [3, 3, 1.4], "port lamp"); }
    // booms between the two outer rings
    m.bone("br", S, [0, Y, 0]);
    for (const a of [-60, 60, 180]) {
      at("br", "iron", a, 80, Y - 0.2, [4, 3, 50], "boom", { paint: { left: P.grille({ u: 2, v: 1, w: 46, h: 1, dir: "v", step: 4 }), right: P.grille({ u: 2, v: 1, w: 46, h: 1, dir: "v", step: 4 }) } });
      at("br", "copper", a, 80, Y, [8, 6, 8], "boom pod", { paint: { sides: P.lamps(2, 2, 2, { mat: "amber", every: 3 }) } });
      for (const r of [70, 90]) at("br", "brass", a, r, Y - 0.2, [5.4, 4.4, 2], "boom collar" + r);
    }
    // sun wings
    m.bone("sol", S, [0, Y, 0]);
    const cells = c => { c.rect(0, 0, c.w, c.h, "brass:3"); for (let v = 1; v < c.h - 1; v++) for (let u = 1; u < c.w - 1; u++) c.set(u, v, u % 5 === 0 || v % 6 === 0 ? "brass:1" : "glass:" + ((u + v) % 9 === 3 ? 4 : 3)); };
    for (const a of [-30, 90, -150]) { at("sol", "brass", a, 14.5, 133.6, [2, 2, 16], "wing arm"); at("sol", "brass", a, 28.8, 133.6, [16, 1, 14], "wing", { paint: { ends: cells } }); }
    // the docking arms: one drawn at the front, the other two turned to 120 degrees either way
    for (const [b, turn] of [["py", 0], ["py_1", 120], ["py_2", -120]]) {
      m.bone(b, S, [0, Y, 0], [0, turn, 0]);
      m.c(b, "iron", [0, Y, -51.2], [12, 12.4, 12.4], { name: b + " root", paint: { front: P.lens(5, 5, 3) } });
      for (const s of [1, -1]) {
        const p = (mat, dy, z, rot, size, name, o = {}) => m.c(b, mat, [0, Y + s * dy, -z], size, { rot: [s * rot, 0, 0], name: `${b} ${name} ${s}`, ...o });
        const spar = [P.band(3, 2, "iron", "v"), P.seam("h", 0.33), P.seam("h", 0.66)], on = { front: spar, back: spar };
        p("andesite", 6.4, 64, 26.6, [s > 0 ? 8 : 7.8, 6, 29], "shin", { paint: { ends: spar } });
        p("andesite", 24, 84.8, -35.5, [8, 28, 6], "arm 1", { paint: on }); p("andesite", 48, 96.8, -17.4, [7.8, 28, 6], "arm 2", { paint: on });
        p("andesite", 73.6, 100.8, 0, [8, 27, 6], "arm 3", { paint: on }); p("andesite", 96, 97.6, 18.4, [7.8, 22, 6], "arm 4", { paint: on });
        p("copper", 19.2, 75.2, -35, [2, 16, 12], "web");
        for (const [i, dy, z, r, h, d] of [[1, 12.8, 76.8, 40, 8, 6], [2, 35.2, 92.8, -26, 6, 8], [3, 60.8, 100.8, -9, 6, 8], [4, 86.4, 100.8, 9, 6, 8]]) p("brass", dy, z, r, [10, h, d], "collar " + i, { plain: true });
        p("copper", 106.24, 94.4, 18, [10, 4, 8], "clamp"); p("cyan", 108.6, 93.7, 18, [4, 2, 4], "clamp lamp");
      }
    }
  },
};
