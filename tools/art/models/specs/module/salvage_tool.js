// Tool. Takes our own blocks and wrecks apart: a toothed cutting wheel on a jointed copper arm. The Heavy one burns; this one saws.
module.exports = {
  about: "a toothed cutting wheel with a hot rim on a short copper arm, a brass guard over its top", tier: 1,
  build(m, P) {
    const y = 2.5, A = "salvage_tool_arm", W = "salvage_tool_wheel";
    m.c(null, "iron", [0, 0.25, 0.7], [2.5, 0.5, 2.4], { name: "foot" });
    m.c(null, "andesite", [0, 1.2, 1.0], [1.5, 1.6, 1.4], { name: "post", paint: { sides: P.rivets() } });
    m.bone(A, "salvage_tool_mount", [0, 2.1, 1.0]);
    m.drum(A, "brass", [0, 2.1, 1.0], 0.62, 1.9, "x", { name: "joint" });
    m.c(A, "copper", [0, y, -0.1], [0.95, 0.95, 2.4], { name: "arm", paint: { top: P.coil(3), sides: P.coil(3) } });
    for (const s of [-1, 1]) m.c(A, "iron", [s * 0.62, y, -1.5], [0.3, 0.7, 1.5], { name: "fork" + s });
    m.bone(W, A, [0, y, -1.9]);
    m.drum(W, "hot", [0, y, -1.9], 1.22, 0.3, "x", { name: "hot rim" });
    m.drum(W, "iron", [0, y, -1.9], 1.02, 0.62, "x", { name: "blade" });
    for (let i = 0; i < 4; i++) m.c(W, "andesite", [0, y, -1.9], [0.12 + i * 0.03, 2.95, 0.4], { name: "tooth" + i, rot: [i * 45, 0, 0], plain: true });
    m.c(W, "brass", [0, y, -1.9], [1.35, 0.4, 0.4], { name: "axle" });
    m.c(A, "brass", [0, y + 1.6, -1.5], [0.95, 0.3, 1.9], { name: "guard", rot: [-10, 0, 0] });
    m.c(A, "iron", [0, y + 0.95, -0.55], [0.5, 1.4, 0.4], { name: "guard stay" });
  },
  anim: { idle: { length: 6, bones: { salvage_tool_arm: { rot: t => [4 * Math.sin(t * Math.PI / 3), 0, 0], step: 0.5 }, salvage_tool_wheel: { rot: { 0: [0, 0, 0], 6: [-360, 0, 0] } } } } },
};
