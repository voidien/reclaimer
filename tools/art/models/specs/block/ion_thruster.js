// The electric engine: grid at +Y, mounting plate at y 0. Low and wide: the Chemical Thruster beside it is the tall bell.
module.exports = {
  about: "an ion thruster: an iron drum in three copper coils, four brass clamps down the sides, a flat grid over a cyan disc, a cathode arm beside the mouth. Static",
  particle: "iron",
  build(m, P) {
    m.box(null, "andesite", [-8, 0, -8], [16, 2, 16], { name: "plate", plain: true, paint: { sides: P.rivets({ every: 5, inset: 0 }), top: P.rivets() } });
    m.drum(null, "iron", [0, 5.7, 0], 5.6, 7.6, "y", { name: "drum", plain: true });
    for (const [i, y] of [3.2, 5.7, 8.2].entries()) m.drum(null, "copper", [0, y, 0], 6.9, 1.4, "y", { name: "coil" + i, paint: { sides: c => { for (let u = 0; u < c.w; u++) c.set(u, 0, "copper:" + (u % 2 ? 2 : 4)); } } });
    // the mouth: a ring proud of a lit disc, thin bars over it
    m.ring(null, [0, 10.7, 0], 6.9, 2.6, 1.5, "y", "andesite", { name: "mouth" });
    m.c(null, "cyan", [0, 10.4, 0], [10.6, 0.8, 10.6], { name: "disc", paint: { top: c => { for (let v = 0; v < c.h; v++) for (let u = 0; u < c.w; u++) { const d = Math.hypot(u - (c.w - 1) / 2, v - (c.h - 1) / 2); c.set(u, v, "cyan:" + (d < 2.3 ? 5 : d < 3.8 ? 4 : d < 5.2 ? 2 : 1)); } } } });
    for (const x of [-2.9, 0, 2.9]) m.c(null, "iron", [x, 11.45, 0], [0.7, 0.5, 12.6], { name: "bar x" + x, plain: true });
    for (const z of [-2.9, 0, 2.9]) m.c(null, "iron", [0, 11.35, z], [12.6, 0.5, 0.7], { name: "bar z" + z, plain: true });
    // four clamps, each with a hook over the mouth
    for (const s of [-1, 1]) {
      m.c(null, "brass", [s * 7.35, 7, 0], [1.2, 10.4, 2.6], { name: "clamp x" + s, paint: { sides: P.bolt(1, 1) } }); m.c(null, "brass", [s * 6.6, 12.2, 0], [2.5, 0.9, 2.5], { name: "hook x" + s });
      m.c(null, "brass", [0, 7, s * 7.35], [2.6, 10.4, 1.2], { name: "clamp z" + s, paint: { sides: P.bolt(1, 1) } }); m.c(null, "brass", [0, 12.2, s * 6.6], [2.5, 0.9, 2.5], { name: "hook z" + s });
    }
    // power socket on the plate, cathode arm in the free corner
    m.box(null, "brass", [-7.7, 1.5, -7.7], [2.6, 2.6, 2.6], { name: "socket", paint: { all: P.pit(1, 1, 1, 1) } });
    m.box(null, "iron", [6, 1.5, -7.6], [1.6, 11.6, 1.6], { name: "cathode post", plain: true });
    m.box(null, "brass", [5.7, 12, -7.9], [2.2, 2, 2.2], { name: "cathode head" });
    m.c(null, "copper", [5.4, 14.1, -6.7], [3.4, 1, 1.2], { rot: [0, 0, -22.5], name: "cathode arm" });
    m.c(null, "cyan", [3.7, 14.8, -6.7], [1, 1, 1], { name: "cathode tip" });
  },
};
