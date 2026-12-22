// Ion Drive: a thruster mount, for a Frigate, Shuttle or Titan. Little push, a very high top speed.
// Set as thruster_mk2 is: the mount is on the axis of the engine, so both fit the same pod.
const { spoke } = require("./_tools_drives.js");
module.exports = {
  about: "a straight round drive: two fat brass accelerator rings on a glowing core, held by four rails, a wide lit grid across its open front; no bell",
  tier: 3,
  build(m, P) {
    m.c(null, "iron", [0, 0, 0.45], [2.8, 0.5, 1.9], { name: "mount plate" });
    m.drum(null, "andesite", [0, 0, 0.1], 1.2, 1.5, "z", { name: "body" });
    m.c(null, "brass", [0, 0, 1.0], [1.3, 1.3, 0.5], { name: "cap" });
    m.drum(null, "cyan", [0, 0, -1.95], 0.9, 1.6, "z", { name: "core", paint: { sides: P.fill("cyan:2") } });
    for (let i = 0; i < 2; i++) m.drum(null, "brass", [0, 0, -0.98 - i * 1.0], 1.5, 0.5, "z", { name: "ring" + i });
    for (let i = 0; i < 4; i++) spoke(m, null, "iron", [0, 0, -1.6], 45 + i * 90, 1.45, [0.4, 0.4, 2.7], { name: "rail" + i });
    // the front: a deep rim, and set back in it a dark plate with the grid burning through
    m.ring(null, [0, 0, -3.1], 1.5, 0.8, 0.4, "z", "brass", { name: "grid rim" });
    const lit = c => { c.rect(0, 0, c.w, c.h, "iron:0"); for (let v = 0; v < c.h; v++) for (let u = 0; u < c.w; u++) if (u % 2 && v % 2) c.set(u, v, Math.hypot(u - (c.w - 1) / 2, v - (c.h - 1) / 2) < 2.2 ? "cyan:5" : "cyan:3"); };
    m.drum(null, "iron", [0, 0, -2.95], 1.36, 0.2, "z", { name: "grid back", plain: true, paint: { front: P.fill("iron:0") } });
    m.c(null, "iron", [0, 0, -3.12], [2.25, 2.25, 0.3], { name: "grid", plain: true, paint: { front: [lit] } });
  },
};
