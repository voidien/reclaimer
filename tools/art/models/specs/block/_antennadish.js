// A dish on a short mount, open away from the face it is on: an eight-sided bowl in three steps, a feed on two struts.
module.exports = across => ({
  about: "an antenna dish: a stepped bowl on a mount, a feed over its middle", particle: "andesite",
  build(m, P) {
    const box = (mat, x, y, z, w, h, d, name) => across ? m.box(null, mat, [z, y, x], [d, h, w], { plain: true, name }) : m.box(null, mat, [x, y, z], [w, h, d], { plain: true, name });
    box("iron", -4, 0, -3, 8, 1, 6, "foot");
    box("andesite", -1.5, 1, -1.5, 3, 3, 3, "mount");
    for (const x of [-3, 2]) box("brass", x, 1, -1, 1, 3.5, 2, "yoke");
    m.drum(null, "iron", [0, 4.5, 0], 4.9, 1, "y", { name: "bowl's floor" });
    m.ring(null, [0, 5.3, 0], 5, 2.4, 1.2, "y", "andesite", { name: "bowl" });
    m.ring(null, [0, 6.4, 0], 6.6, 2, 2, "y", "andesite", { name: "rim" });
    for (const z of [-6.2, 5.4]) box("iron", -0.4, 6, z, 0.8, 4.6, 0.8, "strut");
    box("iron", -0.5, 10.4, -6.3, 1, 0.8, 12.6, "arm");
    m.c(null, "brass", [0, 9.7, 0], [2, 1.5, 2], { name: "feed" });
    m.c(null, "copper", [0, 8.6, 0], [1, 1, 1], { name: "horn" });
  },
});
