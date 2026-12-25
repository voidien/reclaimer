// A freight crate, a whole block: steel posts and rails round tan panels, two straps over it. Looks alike from every side.
module.exports = {
  about: "a strapped freight crate", particle: "tan",
  build(m, P) {
    m.box(null, "tan", [-7, 1, -7], [14, 14, 14], { plain: true, paint: { sides: [P.seam("h", 0.33), P.seam("h", 0.67)], ends: [P.seam("v", 0.33), P.seam("v", 0.67)] }, name: "panels" });
    for (const y of [0, 14]) {
      for (const z of [-8, 6]) m.box(null, "andesite", [-8, y, z], [16, 2, 2], { plain: true, name: "rail" });
      for (const x of [-8, 6]) m.box(null, "andesite", [x, y, -6], [2, 2, 12], { plain: true, name: "side rail" });
    }
    for (const x of [-8, 6]) for (const z of [-8, 6]) m.box(null, "andesite", [x, 2, z], [2, 12, 2], { plain: true, name: "post" });
    for (const x of [-3.5, 2.5]) {
      for (const z of [-7.4, 6.9]) m.box(null, "iron", [x, 2, z], [1, 12, 0.5], { plain: true, name: "strap" });
      for (const y of [0.6, 14.9]) m.box(null, "iron", [x, y, -6], [1, 0.5, 12], { plain: true, name: "strap over" });
    }
    for (const z of [-7.75, 6.95]) m.box(null, "brass", [-1.5, 6.5, z], [3, 3, 0.8], { plain: true, name: "plate" });
  },
};
