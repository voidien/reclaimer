// A handrail lying on a floor: one bar on two brackets, a hand's width off the plate. The bar runs on into the next block's.
module.exports = across => ({
  about: "a handrail on two brackets, for crew who float", particle: "brass",
  build(m, P) {
    const box = (mat, x, y, z, w, h, d, name) => across ? m.box(null, mat, [z, y, x], [d, h, w], { plain: true, name }) : m.box(null, mat, [x, y, z], [w, h, d], { plain: true, name });
    for (const z of [-5.5, 3.5]) {
      box("iron", -1.5, 0, z, 3, 0.5, 2, "foot");
      box("andesite", -0.5, 0.5, z + 0.5, 1, 1.5, 1, "bracket");
    }
    box("brass", -0.75, 2, -8, 1.5, 1.5, 16, "bar");
  },
});
