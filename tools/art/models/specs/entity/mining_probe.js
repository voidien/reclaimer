// The Mining probe, a hologram on the Holo Projector (`entity/mining_probe`): 18 wide, 31 long, 17 high. Its bones, their pivots and its two animations are the ones the first model had.
module.exports = {
  about: "a small mining probe: a riveted andesite hull on four feet, a steel drill in a brass chuck in front, two copper arms with claws, a copper hatch between brass rails on top, two thrusters behind",
  build(m, P) {
    const B = "probe", vents = P.grille({ u: 5, v: 4, w: 7, h: 5 });
    m.bone(B, "root", [0, 0, 0]);
    // hull
    m.box(B, "andesite", [-8, 6, -6], [16, 6, 14], { name: "hull", paint: { left: [P.rivets({ every: 9 })], right: [P.rivets({ every: 9 })], top: [P.rivets({ inset: 1, every: 7 })] } });
    m.box(B, "brass", [-8.15, 8.6, -6.15], [16.3, 0.8, 14.3], { name: "belt" });
    m.box(B, "iron", [-6, 4, -5], [12, 2.1, 12], { name: "keel", paint: { bottom: P.grille({ u: 6, v: 6, w: 12, h: 12 }) } });
    m.box(B, "andesite", [-5, 11.9, -5.5], [10, 3.1, 13], { name: "deck", paint: { front: P.pixels(4, 2, ["bcc", "bcc"], { b: "cyan:1", c: "cyan:3" }), left: vents, right: vents, back: P.grille({ u: 4, v: 2, w: 12, h: 3 }) } });
    // nose: two lamps beside the chuck
    m.box(B, "iron", [-6, 6.1, -8], [12, 5.7, 2.1], { name: "nose", paint: { front: [P.rivets(), P.pixels(1, 4, ["aa", "aa"], { a: "amber:3" }), P.pixels(-3, 4, ["aa", "aa"], { a: "amber:3" })] } });
    m.box(B, "andesite", [-4, 7, -10], [8, 5, 2.1], { name: "gearbox" });
    m.drum(B, "brass", [0, 9.5, -10.9], 2.4, 2, "z", { name: "chuck" });
    [[4, 2, 45, 12.9], [3, 2, 15, 14.7], [2, 1.2, 45, 15.9], [1, 0.9, 20, 16.6]].forEach(([w, l, r, z], i) => m.c(B, "metallic", [0, 9.5, -z], [w, w, l], { rot: [0, 0, r], name: "drill" + i, paint: { sides: P.coil(2, "v") } }));
    // back
    m.box(B, "iron", [-7, 6.1, 7.9], [14, 5.6, 2.1], { name: "stern", paint: { back: P.grille({ u: 12, v: 2, w: 4, h: 8 }) } });
    // feet
    for (const z of [-4, 4]) {
      m.box(B, "iron", [-5.5, 0.9, z - 0.5], [1, 3.3, 1], { mirror: true, name: "leg" + z });
      m.box(B, "brass", [-6, 0, z - 1], [2, 1, 2], { mirror: true, name: "foot" + z });
    }
    // on top
    m.bone("dome", B, [0, 0, 0]);
    m.box("dome", "copper", [-4, 14.9, -3], [8, 1.1, 8], { name: "hatch", paint: { top: [P.panel(2, 2, 12, 12, "copper"), P.pixels(5, 7, ["bbbbbb", "bbbbbb"], { b: "brass:4" })] } });
    m.box("dome", "brass", [-5.5, 14, -4], [1, 1.2, 10], { mirror: true, name: "rail" });
    m.box("dome", "iron", [-5.5, 13, 6.6], [1, 3.6, 1], { mirror: true, rot: [0, 0, 10], name: "aerial" });
    m.box("dome", "red", [-5.75, 16.3, 6.7], [0.6, 0.6, 0.6], { mirror: true, name: "aerial lamp" });
    // copper tanks on the sides
    for (const [b, s] of [["rotor_fl", -1], ["rotor_fr", 1]]) {
      m.bone(b, B, [0, 0, 0]);
      m.c(b, "copper", [s * 8.5, 9.1, 1], [1.1, 4, 8], { name: b + " tank", paint: { left: [P.band(3, 2, "brass", "v"), P.band(-5, 2, "brass", "v")], right: [P.band(3, 2, "brass", "v"), P.band(-5, 2, "brass", "v")] } });
      m.c(b, "brass", [s * 8.5, 11.6, 1], [1.3, 1, 8.2], { name: b + " cap" });
    }
    // thrusters
    for (const [b, s] of [["rotor_bl", -1], ["rotor_br", 1]]) {
      m.bone(b, B, [0, 0, 0]);
      m.c(b, "copper", [s * 4, 9, 11.2], [4, 4, 2.6], { name: b + " housing" });
      m.drum(b, "brass", [s * 4, 9, 12.9], 1.9, 1, "z", { name: b + " bell" });
      m.c(b, "flame", [s * 4, 9, 13.8], [2, 2, 1.3], { name: b + " flame" });
    }
    // arms: "arm_r" is the one at -X, as in the first model
    for (const [a, e, s] of [["arm_r", "elbow_r", -1], ["arm_r_x", "elbow_r_x", 1]]) {
      const sh = [s * 8.5, 8, -3], el = [s * 7.2525, 8, -8.8689], j = [0, s * 12, 0], f = [0, -s * 8, 0];
      m.bone(a, B, sh); m.bone(e, a, el);
      m.c(a, "iron", sh, [2, 2, 2], { rot: j, name: a + " shoulder" });
      m.c(a, "copper", [s * 7.8763, 8, -5.9344], [1, 1, 6], { rot: j, name: a + " upper" });
      m.c(e, "iron", el, [2, 2, 2], { rot: f, name: e + " joint" });
      m.c(e, "brass", [s * 7.2525, 9, -8.8689], [1, 0.7, 1], { rot: f, name: e + " bolt" });
      m.c(e, "copper", [s * 7.5309, 8, -10.8494], [0.9, 0.9, 4], { rot: f, name: e + " fore" });
      m.c(e, "brass", [s * 8.7, 8, -13.5], [0.8, 1, 2.2], { rot: [0, -s * 28, 0], name: e + " claw out" });
      m.c(e, "brass", [s * 7.1, 8, -13.6], [0.8, 1.1, 2.2], { rot: [0, s * 28, 0], name: e + " claw in" });
    }
  },
  anim: (() => {
    const arms = ch => ({ arm_r: { rot: ch }, arm_r_x: { rot: ch } });
    return {
      idle: { length: 4, bones: { probe: { move: { 0: [0, 0, 0], 1: [0, 0.5, 0], 2: [0, 0, 0], 3: [0, -0.5, 0], 4: [0, 0, 0] } }, ...arms({ 0: [0, 0, 0], 2: [4, 0, 0], 4: [0, 0, 0] }) } },
      thrust: { length: 0.8, bones: { probe: { rot: { 0: [-6, 0, 0], 0.4: [-8, 0, 0], 0.8: [-6, 0, 0] } }, ...arms({ 0: [-25, 0, 0], 0.4: [-30, 0, 0], 0.8: [-25, 0, 0] }) } },
    };
  })(),
};
