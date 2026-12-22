// Runaway Thruster: a thruster mount, for a Mech or bigger; an old part found in wrecks. Set on its axis, as thruster_mk2 is.
const { fire } = require("./_tools_drives.js");
module.exports = {
  about: "an oversized scorched bell in three plain steps, a piece broken out of its lip and one patched in copper, an orange glow deep in its throat",
  tier: 2,
  build(m, P) {
    const crack = P.pixels(2, 0, ["e..", ".E.", ".e.", "..e"], { e: "ember:2", E: "ember:4" });
    m.c(null, "iron", [0, 0, 0.45], [2.8, 0.5, 1.9], { name: "mount plate" });
    m.drum(null, "iron", [0, 0, 0.3], 1.15, 1.6, "z", { name: "chamber" });
    m.drum(null, "copper", [0, 0, -0.5], 1.35, 0.4, "z", { name: "clamp" });
    // the bell: three hoops, each wider and further out than the last. Going round from +X: 2 is the top, 4 is -X
    m.ring(null, [0, 0, -0.98], 1.24, 0.7, 0.42, "z", "rusty", { name: "throat", plain: true });
    m.ring(null, [0, 0, -1.6], 1.56, 0.8, 0.4, "z", "iron", { name: "bell", plain: true });
    m.ring(null, [0, 0, -2.4], 1.9, 1.0, 0.36, "z", ["andesite", null, null, "andesite", "andesite", "copper", "andesite", "andesite"], { name: "lip", plain: true });
    m.ring(null, [0, 0, -2.4], 1.9, 1.0, 0.36, "z", [null, null, "andesite", null, null, null, null, null], { name: "cracked", plain: true, paint: { top: [crack] } });
    m.ring(null, [0, 0, -2.12], 1.86, 0.44, 0.34, "z", [null, "andesite", null, null, null, null, null, null], { name: "broken stub", plain: true });
    fire(m, null, "ember", [0, 0, -0.85], 1.4);
    m.pipe(null, "copper", [[1.4, 0, 0.8], [1.4, 0, -0.5]], 0.62, { name: "feed" });
  },
};
