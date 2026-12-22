// Light Ion Drive: a thruster mount for a Mech and up. The Ion Drive's little sister: very little push, a high top speed.
// The mount is on the axis of the engine, as the Ion Drive's is, so both fit the same pod.
const { spoke } = require("./_tools_drives.js");
module.exports = {
  about: "the Ion Drive at two thirds: one brass accelerator ring on a bare glowing core, held by three rails, a narrow lit grid across its front",
  tier: 2,
  build(m, P) {
    m.c(null, "iron", [0, 0, 0.4], [1.9, 0.4, 1.3], { name: "mount plate" });
    m.drum(null, "andesite", [0, 0, 0.1], 0.8, 1.0, "z", { name: "body" });
    m.c(null, "brass", [0, 0, 0.7], [0.85, 0.85, 0.4], { name: "cap" });
    m.drum(null, "cyan", [0, 0, -1.1], 0.55, 1.6, "z", { name: "core", paint: { sides: P.fill("cyan:2") } });
    m.drum(null, "brass", [0, 0, -1.05], 1.0, 0.5, "z", { name: "ring" });
    for (let i = 0; i < 3; i++) spoke(m, null, "iron", [0, 0, -0.9], i * 120, 0.95, [0.34, 0.34, 1.64], { name: "rail" + i });
    // the front: a rim, and set back in it a dark plate with the grid burning through
    m.ring(null, [0, 0, -1.95], 1.05, 0.4, 0.36, "z", "brass", { name: "grid rim" });
    const lit = c => { c.rect(0, 0, c.w, c.h, "iron:0"); for (let v = 0; v < c.h; v++) for (let u = 0; u < c.w; u++) if (u % 2 && v % 2) c.set(u, v, u === (c.w - 1) / 2 && v === (c.h - 1) / 2 ? "cyan:5" : "cyan:4"); };
    m.drum(null, "iron", [0, 0, -1.78], 0.95, 0.16, "z", { name: "grid back", plain: true, paint: { front: P.fill("iron:0") } });
    m.c(null, "iron", [0, 0, -1.98], [1.7, 1.7, 0.2], { name: "grid", plain: true, paint: { front: [lit] } });
  },
};
