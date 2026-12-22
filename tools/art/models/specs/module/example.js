// A throwaway: a small pressure pump. It shows most of the kit once; copy the shape of the file, not the pump.
module.exports = {
  about: "a pressure pump: a dial in front, a cog that turns on its right side, a sensing eye on top",
  tier: 2,                                                      // 1 rusted and patched, 2 worn, 3 as 2 (say more with brass and light)
  build(m, P) {
    // foot: stands on y = 0, on the module's mount bone (null)
    m.c(null, "iron", [0, 0.25, 0], [3.2, 0.5, 2.8], { name: "foot" });
    m.c(null, "brass", [0, 0.65, 0], [2.6, 0.3, 2.2], { name: "collar" });
    // body: the dial is painted, the rim round it is real
    m.c(null, "andesite", [0, 1.9, 0], [2.2, 2.2, 1.8], { name: "body", paint: { back: [P.grille({ u: 2, v: 2, h: 5 })], left: [P.seam("h", 0.5), P.rivets()], right: [P.rivets()] } });
    m.ring(null, [0, 1.9, -0.95], 0.8, 0.3, 0.26, "z", "brass", { name: "rim" });
    m.c(null, "iron", [0, 1.9, -0.95], [1.4, 1.4, 0.2], { name: "dial", paint: { front: [P.fill("iron:1"), P.pixels(0, 0, ["..mm..", ".....a", "m...am", "...a..", "..b..."], { m: "metallic:4", a: "amber:3", b: "brass:4" })] } });
    // cap and eye: cyan, because it senses
    m.c(null, "iron", [0, 3.15, 0], [2.5, 0.4, 2.1], { name: "cap" });
    m.drum(null, "brass", [0, 3.5, 0], 0.62, 0.5, "y", { name: "eye seat" });
    m.c(null, "cyan", [0, 3.9, 0], [0.75, 0.6, 0.75], { name: "eye", paint: { top: P.fill("cyan:5") } });
    // a pipe on the left: out of the body, down, into the foot
    m.pipe(null, "copper", [[-1, 2.5, 0.3], [-1.55, 2.5, 0.3], [-1.55, 0.35, 0.3]], 0.42, { collar: "brass", name: "pipe" });
    // the cog has a bone of its own at its axle, so it can turn
    m.bone("example_cog", "example_mount", [1.1, 1.9, 0.1]);
    m.cog("example_cog", "brass", [1.35, 1.9, 0.1], 0.95, 0.3, "x", { name: "cog" });
    m.c("example_cog", "iron", [1.4, 1.9, 0.1], [0.7, 0.36, 0.36], { name: "axle" });
  },
  anim: { idle: { length: 4, yaw: 40, bones: { example_cog: { rot: { 0: [0, 0, 0], 4: [360, 0, 0] } } } } },
};
