module.exports = {
  about: "a small jet cluster: a thin mount, a low iron valve block, four copper nozzles splayed round a brass cap with a cyan pip, two feed lines. Jets +Y, plate y 0; 14 x 14, 10 high",
  particle: "andesite",
  build(m, P) {
    m.box(null, "andesite", [-7, 0, -7], [14, 2, 14], { name: "plate", paint: { top: [P.bolt(1, 1), P.bolt(11, 1), P.bolt(1, 11), P.bolt(11, 11)] }, plain: true });
    m.box(null, "iron", [-4, 2, -4], [8, 3, 8], { name: "valve block", plain: true, paint: { sides: P.band(0, 1, "brass") } });
    m.c(null, "brass", [0, 6.3, 0], [3, 3.4, 3], { name: "cap", plain: true });
    m.c(null, "cyan", [0, 8.3, 0], [1.6, 0.8, 1.6], { name: "pip" });
    const mouth = { top: [P.fill("copper:4"), P.pixels(1, 1, ["dd", "dd"], { d: "iron:0" })] };
    for (const [x, z] of [[1, 0], [-1, 0], [0, 1], [0, -1]]) {
      const rot = x ? [0, 0, -22.5 * x] : [22.5 * z, 0, 0], about = [3.2 * x, 5, 3.2 * z];
      m.c(null, "copper", [3.2 * x, 5.6, 3.2 * z], [2, 2, 2], { rot, about, name: "throat", plain: true, paint: { sides: P.fill("copper:2") } });
      m.c(null, "copper", [3.2 * x, 7.1, 3.2 * z], [2.9, 1.4, 2.9], { rot, about, name: "cone", plain: true });
      m.c(null, "copper", [3.2 * x, 8.6, 3.2 * z], [3.9, 1.8, 3.9], { rot, about, name: "mouth", plain: true, paint: mouth });
    }
    for (const s of [-1, 1]) m.pipe(null, "copper", [[5.2 * s, 1.6, 5.2 * s], [5.2 * s, 3.6, 5.2 * s], [3.2 * s, 3.6, 5.2 * s], [3.2 * s, 3.6, 3.6 * s]], 1.1, { name: "feed" });
  },
};
