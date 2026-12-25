// A heat radiator lying on a floor: thin upright fins on a plate, copper pipes through them. The same lines run on into the next panel.
module.exports = across => ({
  about: "a heat radiator panel: fins from front to back, two copper pipes through them", particle: "andesite",
  build(m, P) {
    const box = (mat, x, y, z, w, h, d, opt) => across ? m.box(null, mat, [z, y, x], [d, h, w], opt) : m.box(null, mat, [x, y, z], [w, h, d], opt);
    box("iron", -8, 0, -8, 16, 1, 16, { plain: true, name: "plate" });
    for (let i = 0; i < 6; i++) box("andesite", -7.4 + i * 2.8, 1, -8, 0.8, 3, 16, { plain: true, name: "fin " + i });
    for (const z of [-5, 3]) box("copper", -8, 1.5, z, 16, 1.5, 2, { plain: true, name: "pipe" });
  },
});
