module.exports = {
  about: "a mooring post: an octagonal bolted foot, an iron bollard, a copper cable reel, a big brass clip ring on top with its gate standing open and a cyan light in the hinge",
  particle: "andesite",
  build(m, P) {
    m.drum(null, "andesite", [0, 0.9, 0], 7, 1.8, "y", { name: "foot" });
    for (const [x, z] of [[1, 1], [-1, 1], [1, -1], [-1, -1]]) m.c(null, "brass", [4.6 * x, 2.1, 4.6 * z], [1.8, 1.2, 1.8], { name: "bolt", plain: true });
    m.drum(null, "iron", [0, 2.2, 0], 4.8, 1.2, "y", { name: "flange low" });
    const wound = c => { for (let v = 0; v < c.h; v++) for (let u = 0; u < c.w; u++) c.set(u, v, ["copper:4", "copper:3", "copper:1"][v % 3]); };
    m.drum(null, "copper", [0, 4.2, 0], 4, 3, "y", { name: "reel", paint: { sides: wound } });
    m.drum(null, "iron", [0, 6, 0], 4.8, 0.9, "y", { name: "flange high" });
    m.c(null, "iron", [0, 6.9, 0], [4, 1.4, 3.6], { name: "bollard", plain: true });
    m.ring(null, [0, 11.2, 0], 3.9, 2.2, 1.7, "z", ["brass", null, "brass", "brass", "brass", "brass", "brass", "brass"], { name: "clip" });
    m.c(null, "cyan", [4.1, 13, 0], [1.4, 1.2, 2.5], { name: "hinge light" });
    m.c(null, "iron", [5.6, 14.3, 0], [1.2, 3.6, 1.4], { rot: [0, 0, -45], name: "gate", plain: true, paint: { all: P.fill("iron:5") } });
  },
};
