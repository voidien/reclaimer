module.exports = {
  about: "an electromagnet: a horseshoe of dark iron in an andesite cradle, thick copper windings round both legs, a brass yoke, two flat pole shoes with an open gap, a junction box with two cables. Poles +Y, ending at y 16; back y 0",
  particle: "iron",
  build(m, P) {
    m.box(null, "andesite", [-8, 0, -8], [16, 3, 16], { name: "cradle", plain: true, paint: { sides: P.rivets() } });
    m.box(null, "andesite", [6.6, 3, -5], [1.4, 3, 10], { mirror: true, name: "cheek", plain: true });
    m.box(null, "brass", [-6.6, 3, -3.6], [13.2, 3, 7.2], { name: "yoke", plain: true });
    m.box(null, "iron", [2.9, 6, -3], [3.6, 7, 6], { mirror: true, name: "leg", plain: true });
    m.box(null, "copper", [2, 6.6, -4.2], [5.6, 5.4, 8.4], { mirror: true, name: "winding", paint: { sides: P.coil(2) } });
    m.box(null, "iron", [1.8, 12.6, -6], [6.2, 3.4, 12], { mirror: true, name: "pole shoe", plain: true, paint: { top: [P.fill("metallic:1"), c => c.rect(1, 1, 4, 10, "metallic:3"), c => c.rect(2, 2, 2, 8, "metallic:2")], sides: P.band(0, 1, "metallic") } });
    m.c(null, "cyan", [0, 6.2, 0], [1.6, 0.8, 4], { name: "field light" });
    // junction box and its cables
    m.box(null, "iron", [-2.6, 2.9, 4.4], [5.2, 3, 3.2], { name: "junction box", plain: true, paint: { back: P.lamps(1, 1, 2, { mat: "amber", every: 2 }) } });
    for (const s of [-1, 1]) m.pipe(null, "copper", [[2 * s, 4.6, 6.4], [4.8 * s, 4.6, 6.4], [4.8 * s, 8, 6.4], [4.8 * s, 8, 4]], 1, { name: "cable" });
  },
};
