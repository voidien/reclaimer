// The projector table: front -Z. The lens is in the middle, top at y 14; nothing over y 16.
module.exports = {
  about: "a projector table: an iron plinth with vents and a brass rim, four fins leaning in at the corners, a cyan lens in a copper ring, an andesite control ledge in front. Static",
  particle: "iron",
  build(m, P) {
    m.box(null, "andesite", [-8, 0, -8], [16, 2, 16], { name: "foot", paint: { sides: P.rivets({ every: 5, inset: 0 }) } });
    m.box(null, "iron", [-7, 2, -7], [14, 6, 14], { name: "plinth", paint: { sides: P.grille({ u: 3, v: 1, w: 8, h: 4 }) } });
    m.box(null, "iron", [-7.5, 8, -7.5], [15, 1.8, 15], { name: "deck", plain: true });
    m.box(null, "brass", [-8, 8.3, -8], [1.6, 2, 16], { name: "rim", mirror: true });
    m.box(null, "brass", [-6.4, 8.3, 6.4], [12.8, 2, 1.6], { name: "rim back" });
    // fins: a wide root and a tip nearer the middle, on the slant
    for (const x of [-1, 1]) for (const z of [-1, 1]) {
      const a = x * z > 0 ? 45 : -45;
      m.c(null, "iron", [x * 6.1, 11.4, z * 6.1], [3.4, 3.8, 2], { rot: [0, a, 0], name: "fin root", plain: true });
      m.c(null, "brass", [x * 5.5, 13.8, z * 5.5], [2.4, 2.6, 1.8], { rot: [0, a, 0], name: "fin" });
      m.c(null, "cyan", [x * 4.8, 14.7, z * 4.8], [1.2, 1.2, 0.9], { rot: [0, a, 0], name: "emitter" });
    }
    m.ring(null, [0, 10.7, 0], 3.9, 2.2, 1.4, "y", "copper", { name: "focus ring" });
    m.c(null, "cyan", [0, 11, 0], [5.6, 2.4, 5.6], { name: "lens" });
    m.c(null, "hot", [0, 12.5, 0], [3.4, 0.9, 3.4], { name: "lens top" });
    m.c(null, "andesite", [0, 9.4, -6.15], [10, 1.5, 3.4], { rot: [-22.5, 0, 0], name: "ledge", plain: true, paint: { top: P.pixels(1, 1, ["b.a.mm.b", "........"], { b: "brass:4", a: "amber:2", m: "iron:1" }) } });
  },
};
