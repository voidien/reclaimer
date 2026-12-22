// Heavy Salvage Tool: a tool mount, for a Mech or bigger. It cuts a wreck's heavy parts free.
module.exports = {
  about: "a thick rust-orange cutter slung between twin braces; an arc burns between two iron tines",
  tier: 2,
  build(m, P) {
    const Y = 2.75, H = "heavy_salvage_tool_head";
    m.c(null, "iron", [0, 0.3, 0.5], [4, 0.6, 3.2], { name: "foot", paint: { front: P.hazard(0, 2) } });
    for (const s of [-1, 1]) {
      m.c(null, "andesite", [s * 1.65, 1.8, 0.75], [0.5, 2.8, 0.9], { rot: [-14, 0, 0], name: "brace" + s });
      m.c(null, "iron", [s * 1.65, 1.35, 1.55], [0.36, 2.3, 0.5], { rot: [-42, 0, 0], name: "stay" + s });
      m.c(null, "brass", [s * 1.72, Y, 0.4], [0.55, 0.95, 0.95], { name: "hub" + s });
    }
    m.bone(H, "heavy_salvage_tool_mount", [0, Y, 0.4]);
    m.c(H, "copper", [0, Y, 0.45], [2.7, 2.4, 2.7], { name: "housing", paint: { top: [P.grille({ u: 3, v: 3, w: 5, h: 5 })], left: [P.rivets()], right: [P.rivets()], back: [P.panel(2, 2, 7, 6, "iron", true), P.grille({ u: 3, v: 3, w: 5, h: 4 })] } });
    m.c(H, "iron", [0, Y, 0.45], [2.85, 2.55, 0.6], { name: "strap" });
    m.c(H, "copper", [0, Y + 1.3, 1], [1.5, 0.5, 1.3], { name: "motor hump" });
    m.c(H, "iron", [0, Y, -1.1], [2.1, 1.7, 0.7], { name: "neck" });
    for (const s of [-1, 1]) {
      m.c(H, "iron", [0, Y + s * 0.95, -2.05], [1.2, 0.6, 2], { name: "tine" + s });
      m.c(H, "copper", [0, Y + s * 0.72, -2.88], [0.8, 0.5, 0.5], { name: "electrode" + s });
    }
    m.c(H, "amber", [0, Y, -2.8], [0.5, 1.1, 0.5], { name: "arc", paint: { sides: [P.fill("amber:4"), P.pixels(0, 0, ["w.", "w.", ".w", ".w", "w."], { w: "amber:5" })] } });
    m.c(H, "amber", [0, Y, -1.5], [1, 0.7, 0.2], { name: "throat" });
    m.pipe(H, "brass", [[1.05, Y + 1.35, 0.3], [1.05, Y + 1.35, -1.1], [1.05, Y + 0.5, -1.1]], 0.36, { name: "plasma line" });
  },
  anim: { idle: { length: 5, bones: { heavy_salvage_tool_head: { rot: t => [4 * Math.sin(t * Math.PI * 2 / 5), 0, 0], step: 0.5 } } } },
};
