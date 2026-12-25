// A reel of cable on a frame, standing on a floor: copper wound between two flanges.
module.exports = across => ({
  about: "a reel of copper cable on a frame", particle: "copper",
  build(m, P) {
    const box = (mat, x, y, z, w, h, d, name) => across ? m.box(null, mat, [z, y, x], [d, h, w], { plain: true, name }) : m.box(null, mat, [x, y, z], [w, h, d], { plain: true, name });
    const axis = across ? "z" : "x", at = (x, y, z) => across ? [z, y, x] : [x, y, z];
    for (const x of [-7.5, 6.5]) { box("iron", x, 0, -6, 1, 1, 12, "foot"); box("andesite", x, 1, -1.5, 1, 8, 3, "stand"); }
    for (const z of [-6, 5]) box("iron", -6.5, 0, z, 13, 1, 1, "tie");
    m.drum(null, "copper", at(0, 8, 0), 5, 9, axis, { name: "cable" });
    for (const x of [-5, 5]) m.drum(null, "tan", at(x, 8, 0), 6.5, 1, axis, { name: "flange" });
    m.drum(null, "brass", at(0, 8, 0), 1.2, 15.5, axis, { name: "axle" });
  },
});
