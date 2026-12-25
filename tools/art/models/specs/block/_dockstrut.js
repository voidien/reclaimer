// One block of a dock's strut, as if it stood out of a floor: four posts tied by rings round a screw, and the end with its padded head.
module.exports = head => ({
  about: head ? "a dock strut's head: the screw runs into a padded plate" : "one length of a dock strut: four posts, two rings and a screw",
  particle: "andesite",
  build(m, P) {
    const h = head ? 9 : 16;
    for (const x of [-4, 2.5]) for (const z of [-4, 2.5]) m.box(null, "andesite", [x, 0, z], [1.5, h, 1.5], { plain: true, name: "post" });
    for (const y of head ? [0, 7.5] : [0, 8]) {
      for (const z of [-3.5, 2.5]) m.box(null, "iron", [-2.5, y, z], [5, 1, 1], { plain: true, name: "tie" });
      for (const x of [-3.5, 2.5]) m.box(null, "iron", [x, y, -2.5], [1, 1, 5], { plain: true, name: "side tie" });
    }
    m.box(null, "iron", [-2.5, head ? 7.75 : 8.25, -0.5], [5, 0.5, 1], { plain: true, name: "arm" });
    m.box(null, "copper", [-1, 0, -1], [2, head ? 12 : 16, 2], { plain: true, name: "screw" });
    if (!head) return void m.box(null, "brass", [-1.75, 4, -1.75], [3.5, 1.5, 3.5], { plain: true, name: "nut" });
    m.box(null, "brass", [-2.5, 9, -2.5], [5, 1.5, 5], { name: "collar" });
    m.box(null, "andesite", [-6, 12, -6], [12, 2, 12], { paint: { sides: P.hazard(0, 2, "h") }, name: "plate" });
    m.box(null, "tan", [-5.5, 14, -5.5], [11, 2, 11], { paint: { sides: P.seam("h", 1) }, name: "pad" });
  },
});
