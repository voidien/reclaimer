// Afterburner: a utility mount. Hold sprint for half as much speed again, a few seconds at a time.
const { cone, fire } = require("./_tools_drives.js");
module.exports = {
  about: "a short iron burner can in a saddle, flared brass petals, an orange throat, two copper fuel flasks on top",
  tier: 2,
  build(m, P) {
    const Y = 2.05;
    m.c(null, "iron", [0, 0.25, 0.4], [2.8, 0.5, 2.6], { name: "foot" });
    m.c(null, "andesite", [0, 0.85, 0.5], [1.9, 0.9, 1.4], { name: "saddle" });
    m.drum(null, "iron", [0, Y, 0.45], 1.15, 2, "z", { name: "can" });
    m.drum(null, "brass", [0, Y, -0.5], 1.28, 0.4, "z", { name: "collar" });
    cone(m, null, "brass", [0, Y, -1.25], 1.05, 1.7, 1.3, 1.2, 0.28, { name: "petal" });
    fire(m, null, "ember", [0, Y, -1], 1.4);
    for (const s of [-1, 1]) m.c(null, "copper", [s * 0.6, Y + 1.35, 0.55], [0.75, 0.75, 1.7], { name: "flask" + s });
    m.c(null, "iron", [0, Y + 1.36, 0.6], [2.15, 0.9, 0.4], { name: "strap" });
  },
};
