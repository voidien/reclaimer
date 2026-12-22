// Trim, so no foot and no mount: a shape for each body that wears it, in that body's own units and lying on its plates. The body's rig names its shape
// (`part` in body_rigs) and the bone it hangs on. mech: the knight's breastplate (entity/_knight.js), measured from the pivot of its chest bone.
const F = 0.695, WAIST = 20.5;                               // the knight's page scale, and the height its chest turns about
module.exports = {
  about: "brass trim: a rim of brass round the knight's breastplate, bolted at its corners, with a strap over each shoulder to the pack; a belt and braces on the Diver", tier: 2, density: 2, worn: true,
  build(m, P) {
    m.bone("brass_trim_mech", "brass_trim", [0, 0, 0]);
    const c = (name, mat, [x, y, z], size, o = {}) => m.c("brass_trim_mech", mat, [x * F, (y - WAIST) * F, z * F], size.map(v => v * F), { name, free: "it lies on the body's plates", ...o });
    const pair = { mirror: true };
    c("rim side", "brass", [6.75, 26.4, -5.05], [1.3, 8.6, 1.5], pair);
    c("rim top", "brass", [0, 31.25, -5.3], [11, 1.3, 1.7]); c("rim bottom", "brass", [0, 21.75, -5.05], [11, 1.2, 1.7]);
    for (const y of [31.1, 21.85]) { c("corner", "brass", [6.55, y, -5.3], [2.5, 2.5, 1.9], { ...pair, plain: true, paint: { front: P.fill("brass:4") } }); c("bolt", "iron", [6.55, y, -6.35], [1.1, 1.1, 0.5], { ...pair, plain: true }); }
    c("strap", "brass", [4.9, 31.6, -0.5], [1.6, 0.8, 8.8], pair); c("buckle", "copper", [4.9, 31.75, -2.6], [2.2, 1, 1.4], { ...pair, plain: true });
    c("rail", "brass", [7.05, 24.6, -1], [0.6, 1, 7.6], pair);
    require("./_brass_trim_diver.js")(m, P);                 // the Diver's, on its own bone
  },
};
