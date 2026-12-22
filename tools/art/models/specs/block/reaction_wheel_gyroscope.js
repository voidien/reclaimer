// A caged flywheel, the same from its four sides.
module.exports = {
  about: "a reaction wheel: a square andesite cage with brass corners, a heavy copper-rimmed iron wheel on an upright spindle, a leaning brass gimbal. Parts wheel (spins about y through 0,8,0) and ring (rocks about x through 0,8,0; its rest lean is in the file, so turn it 0 to -45)",
  particle: "andesite",
  build(m, P) {
    for (const x of [-7, 7]) for (const z of [-7, 7]) m.c(null, "andesite", [x, 8, z], [1.8, 11, 1.8], { name: "post", plain: true });
    for (const y of [1, 15]) for (const s of [-1, 1]) { m.c(null, "andesite", [0, y, s * 7], [11, 1.8, 1.8], { name: "rail x", plain: true }); m.c(null, "andesite", [s * 7, y, 0], [1.8, 1.8, 11], { name: "rail z", plain: true }); }
    for (const x of [-6.5, 6.5]) for (const y of [1.5, 14.5]) for (const z of [-6.5, 6.5]) m.c(null, "brass", [x, y, z], [3, 3, 3], { name: "corner", paint: { all: c => c.set(1, 1, "brass:5") } });
    // flat cross-bars hold the spindle: no round hole, nothing for a shaft
    m.c(null, "iron", [0, 0.9, 0], [12.4, 1.4, 4.6], { name: "bar low", plain: true }); m.c(null, "iron", [0, 15.1, 0], [12.4, 1.4, 4.6], { name: "bar high", plain: true });
    m.c(null, "copper", [0, 13.2, 0], [4, 2.6, 4], { name: "winding high", paint: { sides: P.coil(2) } }); m.c(null, "copper", [0, 2.8, 0], [4, 2.6, 4], { name: "winding low", paint: { sides: P.coil(2) } });
    m.c(null, "cyan", [0, 15.7, 0], [2, 0.6, 2], { name: "pip" });
    m.part("wheel");
    m.drum("wheel", "copper", [0, 8, 0], 5.8, 5, "y", { name: "rim", paint: { sides: [P.band(0, 1, "iron"), P.band(-1, 1, "iron")] } });
    m.drum("wheel", "iron", [0, 8, 0], 4.1, 5.8, "y", { name: "web" });
    m.c("wheel", "brass", [0, 8, 0], [2.6, 8.2, 2.6], { name: "spindle" });
    m.part("ring");
    const o = { about: [0, 8, 0], rot: [22.5, 0, 0] };
    for (const s of [-1, 1]) { m.c("ring", "brass", [0, 8, s * 6.9], [8, 1.7, 1.4], { ...o, name: "gimbal z" }); m.c("ring", "brass", [s * 6.9, 8, 0], [1.4, 1.7, 8], { ...o, name: "gimbal x" }); for (const t of [-1, 1]) m.c("ring", "brass", [s * 5.2, 8, t * 5.2], [2.6, 1.5, 2.6], { ...o, name: "gimbal corner" }); }
  },
};
