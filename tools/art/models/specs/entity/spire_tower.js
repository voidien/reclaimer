// The Terraforming Spire's tower: 24 blocks. Its middle is the middle of the 5 x 5 base; the -Z side here (+Z in the file) is the one the controller block stands on.
// The player's own blocks: the base's outer row (y 0 to 16) and four corner pillars (x and z 24 to 40, y 0 to 144). Under y 144 nothing here leaves x, z -24..24.
const LIGHT = "cyan"; // the emitter's material: "green" gives the old light. It has a bone of its own, so the renderer can draw it at full brightness
module.exports = {
  about: "the Terraforming Spire's tower: buttressed foot, ribbed iron column in three stages, turning brass collars, copper coils and ducts, a crown of six petals round the emitter",
  density: 0.5,
  build(m, P) {
    const T = "tower", riv = P.rivets({ inset: 2, every: 12 });
    m.bone(T, "root", [0, 0, 0]);
    const slab = (mat, y, h, w, name, o = {}) => m.c(T, mat, [0, y + h / 2, 0], [w, h, w], { name, paint: { sides: riv }, ...o });
    // foot
    slab("andesite", 0, 22, 47.6, "foot"); slab("andesite", 22, 10, 38, "step"); slab("brass", 32, 3, 33, "foot trim", { paint: {} });
    // first stage: iron core with flanges
    slab("iron", 34, 112, 25, "stage 1", { paint: { sides: [P.band(4, 2, "pit", "v"), P.band(-6, 2, "pit", "v")] } });
    for (const y of [82, 100, 118, 136]) slab("iron", y, 5, 30, "flange" + y, { paint: { sides: P.rivets({ inset: 1, every: 7 }) } });
    // four buttresses on the diagonals; each ties to its pillar
    [45, 135, 225, 315].forEach((a, i) => {
      const b = "buttress_" + (i + 1); m.bone(b, T, [0, 0, 0], [0, a, 0]);
      m.c(b, "andesite", [0, 31, -21], [12, 20, 13], { name: b + " shoe" });
      m.c(b, "andesite", [0, 86, -19.5], [8, 114, 9], { rot: [4.5, 0, 0], name: b + " strut", paint: { front: P.band(0.5, 2, "iron", "v") } });
      m.c(b, "brass", [0, 104, -23], [6, 6, 15.6], { name: b + " tie" });
    });
    // caps on the pillars
    m.drum(T, "andesite", [0, 150, 0], 35, 9, "y", { name: "gallery", paint: { sides: P.band(0.5, 2, "iron") } });
    m.drum(T, "brass", [0, 145.8, 0], 31, 3, "y", { name: "gallery trim" });
    for (const x of [-31, 31]) for (const z of [-31, 31]) { m.c(T, "andesite", [x, 149.5, z], [17, 11, 17], { name: `cap ${x}${z}` }); m.c(T, "brass", [x, 157, z], [11, 5, 11], { name: `cap trim ${x}${z}` }); }
    // louvres low in front and behind
    for (const z of [-1, 1]) {
      m.c(T, "brass", [0, 57, z * 13.5], [22, 40, 5], { name: "louvre frame" + z, paint: { front: P.pit(3, 3, 16, 34), back: P.pit(3, 3, 16, 34) } });
      for (let i = 0; i < 4; i++) m.c(T, "andesite", [0, 44.5 + i * 8.5, z * 16.6], [16, 7, 1.6], { rot: [z * 35, 0, 0], name: "slat" + z + i });
    }
    // the two ducts
    for (const x of [-1, 1]) {
      m.drum(T, "copper", [x * 17.6, 88, 0], 5.4, 112, "y", { name: "duct" + x });
      for (const y of [48, 91, 127]) m.drum(T, "brass", [x * 17.6, y, 0], 6.3, 5, "y", { name: "duct collar" + x + y });
    }
    // second stage: skirt, collar, coils
    m.drum(T, "andesite", [0, 157, 0], 27, 8, "y", { name: "skirt" }); slab("iron", 156, 84, 20, "stage 2");
    m.bone("collar_1", T, [0, 169, 0]); m.cog("collar_1", "brass", [0, 169, 0], 33, 12, "y", { tooth: 5, name: "collar 1" });
    m.drum(T, "iron", [0, 178, 0], 24, 4, "y", { name: "coil plate a" });
    for (const y of [186, 200, 214]) { m.drum(T, "copper", [0, y, 0], 20, 12, "y", { name: "coil" + y, paint: { sides: P.coil(3) } }); m.drum(T, "iron", [0, y + 7, 0], 24 - (y - 186) / 14, 3, "y", { name: "coil plate" + y }); }
    // third stage
    m.bone("collar_2", T, [0, 229, 0]); m.cog("collar_2", "brass", [0, 229, 0], 26, 10, "y", { tooth: 4, name: "collar 2" });
    m.drum(T, "andesite", [0, 238, 0], 18, 8, "y", { name: "shoulder" }); slab("andesite", 236, 62, 17, "stage 3", { paint: { sides: [P.band(3, 2, "pit", "v"), P.band(-5, 2, "pit", "v")] } });
    for (const y of [248, 260, 272]) slab("iron", y, 4, 22, "rib" + y, { paint: {} });
    m.bone("collar_3", T, [0, 284, 0]); m.cog("collar_3", "brass", [0, 284, 0], 20, 9, "y", { tooth: 3, name: "collar 3" });
    // crown
    m.drum(T, "andesite", [0, 297, 0], 18, 12, "y", { name: "hub" });
    for (let k = 0; k < 6; k++) {
      const a = k * 60, q = a * Math.PI / 180, r = 14, x = -Math.sin(q) * r, z = -Math.cos(q) * r, b = "petal_" + (k + 1);
      m.bone(b, T, [x, 304, z], [-18, a, 0]);
      m.c(b, "iron", [x, 304, z], [11, 6, 6], { name: b + " hinge" });
      m.c(b, "brass", [x, 321, z], [15, 32, 3], { name: b + " blade", paint: { front: [P.seam("v", 0.5), P.rivets({ inset: 2, every: 14 })], back: P.panel(2, 3, 11, 26, "copper", true) } });
      m.c(b, "brass", [x, 346, z + 2.7], [11, 24, 2.6], { rot: [14, 0, 0], name: b + " tip", paint: { back: P.panel(2, 2, 7, 20, "copper", true) } });
      m.c(b, "iron", [x, 315, z - 1.7], [4, 22, 3], { name: b + " spine" });
    }
    m.bone("emitter", T, [0, 330, 0]);
    m.drum("emitter", LIGHT, [0, 330, 0], 10, 24, "y", { name: "emitter", paint: { sides: P.panel(2, 3, 0, 18, LIGHT + ":4") } });
    m.drum("emitter", LIGHT, [0, 330, 0], 6, 36, "y", { name: "emitter ends", paint: { sides: P.fill(LIGHT + ":3") } });
    m.bone("mast", T, [0, 306, 0]);
    m.c("mast", "iron", [0, 308, 0], [14, 12, 14], { name: "seat" });
    m.drum("mast", "brass", [0, 349.5, 0], 8, 5, "y", { name: "emitter cap" });
    m.c("mast", "iron", [0, 367.5, 0], [4, 33, 4], { name: "mast" });
    for (const [y, w] of [[358, 11], [366, 9], [374, 7]]) m.c("mast", "brass", [0, y, 0], [w, 2, w], { name: "mast vane" + y });
  },
  anim: (() => {
    const S = "easeInOutSine", petals = ch => Object.fromEntries([1, 2, 3, 4, 5, 6].map(k => ["petal_" + k, { rot: ch, ease: S }]));
    const turn = (len, a, b, c) => Object.fromEntries([a, b, c].map((n, i) => ["collar_" + (i + 1), { rot: { 0: [0, 0, 0], [len]: [0, 360 * n, 0] } }]));
    return {
      idle: { length: 48, bones: { ...turn(48, 1, -2, 3), emitter: { scale: t => { const s = 1 + 0.06 * Math.sin(t * Math.PI / 2); return [s, 1, s]; }, step: 0.5 } } },
      charge: { length: 4, loop: false, bones: { ...turn(4, 0.25, -0.5, 1), ...petals({ 0: [0, 0, 0], 4: [-13, 0, 0] }), emitter: { scale: { 0: [1, 1, 1], 4: [1.3, 1, 1.3] }, ease: S } } },
      pulse: { length: 4, bones: { ...turn(4, 1, -1, 2), ...petals({ 0: [-13, 0, 0], 2: [-9, 0, 0], 4: [-13, 0, 0] }), emitter: { scale: { 0: [1.3, 1, 1.3], 0.5: [0.8, 1, 0.8], 1: [1.3, 1, 1.3], 2: [1.1, 1, 1.1], 4: [1.3, 1, 1.3] }, ease: S } } },
    };
  })(),
};
