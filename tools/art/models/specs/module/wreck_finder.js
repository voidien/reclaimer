// Sensor. Points at your wrecks and shells: a ship's compass in a fork, its amber arrow above the glass.
module.exports = {
  about: "a round dark compass bowl tipped forward in a brass fork, a big amber arrow standing over its card",
  tier: 2,
  build(m, P) {
    m.c(null, "iron", [0, 0.25, 0], [2.6, 0.5, 2.2], { name: "foot" });
    m.c(null, "andesite", [0, 0.8, 0.1], [1.4, 0.7, 1.4], { name: "neck" });
    m.c(null, "brass", [0, 1.25, 0.1], [4.4, 0.35, 0.8], { name: "fork" });
    m.c(null, "brass", [2.08, 1.95, 0.1], [0.35, 1.5, 0.7], { name: "fork arm", mirror: true });
    m.bone("wreck_finder_case", "wreck_finder_mount", [0, 2.35, 0.1], [-24, 0, 0]);
    const b = "wreck_finder_case", y = 2.35, z = 0.1;
    m.drum(b, "iron", [0, y - 0.15, z], 1.45, 0.8, "y", { name: "case" });
    m.c(b, "brass", [0, y, z], [4.0, 0.36, 0.36], { name: "trunnion" });
    m.ring(b, [0, y + 0.3, z], 1.65, 0.45, 0.32, "y", "andesite", { name: "rim" });
    m.c(b, "iron", [0, y + 0.3, z], [2.25, 0.2, 2.25], { name: "card", paint: { top: [P.fill("glass:0"), P.pixels(0, 0, ["....m....", ".........", "....g....", "...g.g...", "m.g...g.m", "...g.g...", "....g....", ".........", "....m...."], { m: "metallic:5", g: "glass:3" })] } });
    m.bone("wreck_finder_needle", b, [0, y + 0.8, z], [0, -42, 0]);
    const n = "wreck_finder_needle", h = y + 0.95, lit = { top: P.fill("amber:3"), sides: P.fill("amber:2") };
    m.c(n, "brass", [0, y + 0.75, z], [0.5, 1.0, 0.5], { name: "pin" });
    m.c(n, "amber", [0, h, z - 0.5], [0.4, 0.3, 1.5], { name: "shaft", paint: lit });
    m.c(n, "amber", [0, h, z - 1.2], [0.95, 0.38, 0.95], { rot: [0, 45, 0], name: "head", paint: lit });
    m.c(n, "metallic", [0, h, z + 0.85], [0.78, 0.36, 1.2], { name: "tail", paint: { all: P.fill("metallic:3") } });
  },
  anim: { idle: { length: 6, bones: { wreck_finder_needle: { rot: { 0: [0, 0, 0], 1: [0, 28, 0], 1.6: [0, 14, 0], 2.2: [0, 20, 0], 4: [0, 20, 0], 5: [0, -8, 0], 6: [0, 0, 0] }, ease: "easeInOutSine" } } } },
};
