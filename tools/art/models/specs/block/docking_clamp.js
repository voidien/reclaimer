// The docking port: face at +Y, back at y 0. World up is +Z for a sideways one (directionalBlock turns it by x 90), so the pips sit there.
module.exports = {
  about: "a docking port: an octagonal collar round a dark well, four brass jaws at the quarters on iron knuckles with copper pistons behind. Parts jaw_n jaw_e jaw_s jaw_w, open at rest; each closes by turning about 14 degrees inward about its knuckle (y 6, 6 out from the middle)",
  particle: "andesite",
  build(m, P) {
    m.drum(null, "iron", [0, 2.4, 0], 7.7, 4.6, "y", { name: "base", plain: true });
    m.ring(null, [0, 5.1, 0], 7.05, 1.8, 1.6, "y", "brass", { name: "hoop" });
    m.c(null, "pit", [0, 4.8, 0], [10.4, 0.6, 10.4], { name: "well" });
    m.drum(null, "iron", [0, 5.4, 0], 2.2, 1, "y", { name: "well boss" });
    // the collar: four corner blocks, stepped inward as a cone
    m.ring(null, [0, 10.3, 0], 6.75, 10.6, 2.4, "y", [null, "andesite"], { name: "collar", paint: { sides: P.band(1, 1, "brass") } });
    m.ring(null, [0, 9, 0], 5.2, 7.8, 1.4, "y", [null, "iron"], { name: "cone", paint: { ends: P.hazard(0, 2), sides: P.hazard(0, 1) } });
    for (const s of [-1, 1]) m.c(null, "cyan", [s * 4.8, 15.5, 4.8], [1.8, 0.8, 1.8], { rot: [0, 45, 0], name: "pip" + s });
    // jaws and pistons
    const four = [["n", 0, -1], ["e", 1, 0], ["s", 0, 1], ["w", -1, 0]];
    for (const [k, dx, dz] of four) {
      const at = (r, y) => [dx * r, y, dz * r], sz = (w, h, d) => dx ? [d, h, w] : [w, h, d], J = m.part("jaw_" + k);
      m.c(null, "copper", at(7.45, 8.6), sz(1.4, 6.4, 0.9), { name: "piston " + k });
      m.c(J, "iron", at(6, 6.6), sz(5, 2.4, 2.4), { name: "knuckle " + k, plain: true });
      m.c(J, "brass", at(6.2, 10.4), sz(3.8, 7, 1.7), { name: "arm " + k });
      m.c(J, "brass", at(6.35, 14.3), sz(4.2, 2.6, 2.7), { name: "claw " + k });
      m.c(J, "iron", at(4.7, 14.2), sz(3.2, 1.8, 1), { name: "grip " + k, plain: true });
    }
  },
};
