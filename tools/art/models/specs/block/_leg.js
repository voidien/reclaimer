// One block of a landing leg, as if it stood out of a floor: a thick sleeve with a bright piston beside it, and the end with its foot.
module.exports = foot => ({
  about: foot ? "a landing leg's foot: the piston runs into a round pad" : "one length of a landing leg: a square sleeve, a piston and a hose",
  particle: "andesite",
  build(m, P) {
    const h = foot ? 7 : 16;
    m.box(null, "andesite", [-3, 0, -3], [6, h, 6], { paint: { sides: foot ? [] : [P.seam("h", 8)] }, name: "sleeve" });
    m.box(null, "brass", [-3.5, foot ? 4.5 : 11, -3.5], [7, 2, 7], { name: "band" });
    m.box(null, "iron", [-1, 0, 3], [2, h, 2], { plain: true, name: "hose rail" });
    m.box(null, "copper", [-5, 0, -1], [2, h, 2], { mirror: true, plain: true, name: "piston" });
    if (!foot) return;
    m.box(null, "plain", [-2, 7, -2], [4, 6, 4], { plain: true, name: "ram" });
    m.box(null, "iron", [-4, 12, -4], [8, 1.5, 8], { name: "ankle" });
    m.box(null, "andesite", [-7, 13.5, -7], [14, 1.5, 14], { paint: { sides: P.hazard(0, 2, "h") }, name: "pad" });
    m.box(null, "iron", [-6, 15, -6], [12, 1, 12], { plain: true, name: "sole" });
  },
});
