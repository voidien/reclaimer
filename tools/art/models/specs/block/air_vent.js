// An air vent over a whole face: a square frame, a round brass collar and iron louvres. The same from every side, so it needs no second way up.
module.exports = {
  about: "an air vent: a square frame, a brass collar, louvres over a dark duct", particle: "iron",
  build(m, P) {
    const all = col => ({ paint: { all: P.fill(col) } });
    m.box(null, "iron", [-5, 0, -5], [10, 0.6, 10], { plain: true, name: "duct", ...all("iron:0") });
    for (const [x, z, w, d] of [[-8, -8, 16, 2], [-8, 6, 16, 2], [-8, -6, 2, 12], [6, -6, 2, 12]]) m.box(null, "andesite", [x, 0, z], [w, 2.5, d], { plain: true, name: "frame" });
    for (const [x, z, w, d] of [[-6, -6, 12, 1], [-6, 5, 12, 1], [-6, -5, 1, 10], [5, -5, 1, 10]]) m.box(null, "brass", [x, 0, z], [w, 3, d], { plain: true, name: "collar" });
    for (const z of [-4, -2, 0, 2]) m.box(null, "iron", [-5, 1.1, z + 0.5], [10, 0.7, 1], { plain: true, name: "louvre" });
    for (const x of [-7.5, 6.5]) for (const z of [-7.5, 6.5]) m.box(null, "copper", [x, 2.5, z], [1, 0.4, 1], { plain: true, name: "bolt" });
  },
};
