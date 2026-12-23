// Thruster Mk II: the engine of the middle game, on a thruster mount. Set on its axis; the kit's stills stand it beside every other module for size.
const { cone, fire, spoke } = require("./_tools_drives.js");
module.exports = {
  about: "a clean engine: an andesite chamber with a copper coil, a wide brass bell of eight plates with a dark lip, two steering flaps, two feed pipes",
  tier: 2,
  build(m, P) {
    m.c(null, "iron", [0, 0, 0.4], [2.6, 0.5, 2], { name: "mount plate" });
    m.drum(null, "andesite", [0, 0, 0.2], 1.1, 1.5, "z", { name: "chamber" });
    m.drum(null, "copper", [0, 0, -0.6], 1.0, 0.5, "z", { name: "coil" });
    m.drum(null, "brass", [0, 0, -0.95], 1.16, 0.3, "z", { name: "collar" });
    cone(m, null, "brass", [0, 0, -1.7], 1.0, 1.6, 1.4, 1.22, 0.28, { name: "bell" });
    m.ring(null, [0, 0, -2.4], 1.72, 0.3, 0.3, "z", "iron", { name: "lip" });
    fire(m, null, "cyan", [0, 0, -1.3], 1.3);
    for (const s of [1, -1]) {
      const id = "nozzle_flap_" + (s > 0 ? "top" : "bottom"); m.bone(id, "thruster_mk2_mount", [0, s * 1.78, -2.4]);
      m.c(id, "andesite", [0, s * 1.84, -2.8], [1.4, 0.26, 1.02], { name: "flap" + s });
    }
    for (const s of [1, -1]) m.pipe(null, "copper", [[s * 1.4, 0, 0.9], [s * 1.4, 0, -0.6], [s * 0.8, 0, -0.6]], 0.4, { name: "feed" + s });
  },
};
