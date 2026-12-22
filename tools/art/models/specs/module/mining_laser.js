// Mining Laser: a tool mount, for a Mech or bigger. It grinds rock from 16 blocks off.
module.exports = {
  about: "a long cooled barrel in a brass fork, a red lens at its muzzle",
  tier: 2,
  build(m, P) {
    const Y = 2.5, B = "mining_laser_barrel";
    m.c(null, "iron", [0, 0.25, 0.3], [2.8, 0.5, 2.8], { name: "foot" });
    m.drum(null, "iron", [0, 0.7, 0.3], 0.95, 0.5, "y", { name: "swivel" });
    m.c(null, "brass", [0, 1.1, 0.3], [2.8, 0.45, 1.4], { name: "fork bed" });
    for (const s of [-1, 1]) m.c(null, "brass", [s * 1.24, 2.05, 0.3], [0.42, 1.7, 1.1], { name: "fork arm" + s });
    m.bone(B, "mining_laser_mount", [0, Y, 0.3]);
    m.drum(B, "iron", [0, Y, 0.3], 0.36, 3.2, "x", { name: "trunnion" });
    m.c(B, "andesite", [0, Y, 0.75], [1.75, 1.75, 2.5], { name: "breech", paint: { left: [P.grille({ u: 5, v: 2, w: 4, h: 4 })], right: [P.grille({ u: 1, v: 2, w: 4, h: 4 })], back: [P.panel(1, 1, 5, 5, "iron", true), P.gauge(3, 2, 1, 3, 0.7, "red")] } });
    m.c(B, "iron", [0, Y + 1.05, 0.9], [0.9, 0.45, 1.6], { name: "capacitor" });
    m.c(B, "andesite", [0, Y, -2], [0.85, 0.85, 3.2], { name: "barrel" });
    for (let i = 0; i < 3; i++) m.c(B, i % 2 ? "brass" : "iron", [0, Y, -0.8 - i * 0.5], [1.5, 1.5, 0.24], { name: "fin" + i });
    m.c(B, "copper", [0.44, Y + 0.78, -0.9], [0.3, 0.3, 2.4], { name: "feed" });
    m.c(B, "brass", [0, Y, -3.45], [1.2, 1.2, 0.5], { name: "muzzle" });
    m.c(B, "red", [0, Y, -3.7], [0.75, 0.75, 0.3], { name: "lens", paint: { front: [P.fill("red:3"), c => c.rect(1, 1, 1, 1, "red:5")] } });
  },
  anim: { idle: { length: 6, bones: { mining_laser_barrel: { rot: t => [5 * Math.sin(t * Math.PI / 3), 0, 0], step: 0.5 } } } },
};
