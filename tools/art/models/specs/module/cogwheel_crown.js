// Cogwheel Crown: trim for a head. It stands on the crown of the helm, where every body's rig has a place for it.
module.exports = {
  about: "a crown: a brass hoop on a dark band, a cogwheel standing at each side and a point at each corner, a lamp in the player's colour in the front cog",
  tier: 3,
  build(m, P) {
    m.drum(null, "iron", [0, 0.25, 0], 1.88, 0.5, "y", { name: "band" });
    m.ring(null, [0, 0.8, 0], 1.95, 0.9, 0.32, "y", "brass", { name: "hoop" });
    for (const [x, z] of [[1, 1], [-1, 1], [1, -1], [-1, -1]]) {
      m.c(null, "brass", [x * 1.3, 1.5, z * 1.3], [0.46, 0.9, 0.46], { name: "point" + x + z, rot: [0, 45, 0] });
      m.c(null, "copper", [x * 1.3, 2.1, z * 1.3], [0.62, 0.5, 0.62], { name: "tip" + x + z, plain: true });
    }
    const cog = (n, x, z, axis) => { m.bone(n, "cogwheel_crown_mount", [x, 1.75, z]); m.cog(n, "brass", [x, 1.75, z], 1.0, 0.34, axis, { name: n }); };
    cog("crown_cog", 0, -2.12, "z"); cog("cog_back", 0, 2.12, "z"); cog("cog_left", 2.12, 0, "x"); cog("cog_right", -2.12, 0, "x");
    m.c("crown_cog", "cyan", [0, 1.75, -2.3], [0.7, 0.7, 0.3], { name: "lamp", paint: { front: P.fill("cyan:5") } });
    for (const [n, x, z] of [["cog_back", 0, 2.28], ["cog_left", 2.28, 0], ["cog_right", -2.28, 0]]) m.c(n, "copper", [x, 1.75, z], [0.5, 0.5, 0.5], { name: n + " axle", plain: true });
  },
  anim: { idle: { length: 8, bones: { crown_cog: { rot: { 0: [0, 0, 0], 8: [0, 0, 360] } }, cog_back: { rot: { 0: [0, 0, 0], 8: [0, 0, 360] } }, cog_left: { rot: { 0: [0, 0, 0], 8: [360, 0, 0] } }, cog_right: { rot: { 0: [0, 0, 0], 8: [360, 0, 0] } } } } },
};
