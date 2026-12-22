// The Helm: a redo of geo/block/helm.geo.json. The bones and their pivots are the old file's (z turned, as the kit's front is -Z), because
// animation.void_reclaimer.helm.turn_180 keys them; no animation is written here. The pilot looks to -Z, the backrest is at +Z.
module.exports = {
  about: "a pilot's station: a round andesite base with a brass slew ring, a dark iron bucket seat with a winged back and a padded headrest, a flight stick on the left, a throttle in a brass quadrant on the right, two small consoles angled at the pilot, a copper cable loom down the back",
  density: 2, home: "block", // a block entity: HelmRenderer reads geo/block and textures/block
  build(m, P) {
    m.mat("pad", { ramp: ["#2A1E14", "#3E2C1C", "#543C26", "#6E5232", "#8A6740", "#A8835A"], b: 3 });
    const tuft = (n = 3) => c => { for (let v = 0; v < c.h; v++) for (let u = 0; u < c.w; u++) { const k = v % n; if (k === n - 1) c.add(u, v, -1); else if (k === 0) c.add(u, v, 1); } };
    // base: stays still
    m.drum("root", "andesite", [0, 0.9, 0], 7.4, 1.8, "y", { name: "base" });
    m.drum("root", "iron", [0, 2, 0], 6.2, 0.8, "y", { name: "race" });
    for (const [x, z] of [[1, 1], [-1, 1], [1, -1], [-1, -1]]) m.c("root", "brass", [4.9 * x, 1.9, 4.9 * z], [1.2, 0.8, 1.2], { name: "bolt" });
    // everything over it turns
    m.bone("column", "root", [0, 4, 0]);
    m.cog("column", "brass", [0, 2.9, 0], 5.4, 1.1, "y", { fine: true, tooth: 0.8, name: "slew ring" });
    m.drum("column", "iron", [0, 5, 0], 2.6, 4, "y", { name: "column" });
    m.drum("column", "copper", [0, 4.6, 0], 3.1, 1, "y", { name: "collar" });
    // seat: a pan, two bolsters, a foot rest
    m.bone("seat", "column", [0, 7.04, 0]);
    m.box("seat", "iron", [-6, 7, -6], [12, 2, 12.6], { name: "pan", paint: { front: P.band(-1, 1, "brass") } });
    m.box("seat", "andesite", [5, 8.4, -5.6], [1.8, 3.8, 11.8], { mirror: true, name: "bolster" });
    m.box("seat", "brass", [5.2, 12.1, -5], [1.4, 0.5, 6], { mirror: true, name: "bolster trim" });
    m.c("seat", "iron", [2.6, 5.2, -6.5], [1, 4.6, 1], { mirror: true, rot: [14, 0, 0], name: "foot strut" });
    m.c("seat", "andesite", [0, 3.2, -7], [8.4, 0.8, 2], { name: "foot rest", paint: { top: P.tread() } });
    m.bone("cushion", "seat", [0, 8.96, 0]);
    m.box("cushion", "pad", [-5, 9, -6.4], [10, 1.9, 11.4], { name: "cushion", paint: { top: [P.seam("v", 0.3), P.seam("v", 0.7)] } });
    // back: shell, two wings that lean in, a pad, the loom
    const T = [-7, 0, 0], A = [0, 10.944, 6];
    m.bone("backrest", "seat", [0, 10.944, 8]);
    m.box("backrest", "iron", [-5.4, 8.6, 5], [10.8, 16.6, 1.6], { rot: T, about: A, name: "shell", paint: { back: P.rivets({ every: 6 }) } });
    m.box("backrest", "iron", [-3.6, 25, 5.1], [7.2, 1.4, 1.4], { rot: T, about: A, name: "shell top" });
    m.box("backrest", "andesite", [5, 13, 2.6], [1.4, 10.6, 3.8], { mirror: true, rot: T, about: A, name: "wing" });
    m.box("backrest", "brass", [4.9, 13.4, 2.2], [1.6, 9.8, 0.6], { mirror: true, rot: T, about: A, name: "wing edge" });
    m.box("backrest", "pad", [-4.4, 10.6, 3.9], [8.8, 13.6, 1.4], { rot: T, about: A, name: "back pad", paint: { front: tuft(6) } });
    // the loom: five cables of unlike length and thickness out of a box behind the head, gathered by clamps, down under the seat
    m.box("backrest", "andesite", [-3, 20.6, 6.4], [6, 3.4, 1.35], { rot: T, about: A, name: "loom box", paint: { back: [P.lamps(3, 3, 1, { mat: "cyan" }), P.lamps(6, 3, 2, { mat: "amber" })] } });
    for (const [x, t, y, mat] of [[-2.1, 0.8, 8.4, "copper"], [-1, 1.1, 7.2, "copper"], [0.2, 0.8, 8, "iron"], [1.1, 0.9, 7.2, "copper"], [2.1, 0.7, 9.4, "brass"]])
      m.box("backrest", mat, [x - t / 2, y, 6.5], [t, 20.8 - y, t], { rot: T, about: A, name: "cable", plain: true, paint: { sides: P.fill(mat + (mat === "iron" ? ":5" : ":2")) } });
    for (const [y, w] of [[10.6, 5.6], [16, 5.2]]) m.box("backrest", "iron", [-w / 2, y, 6.4], [w, 0.8, 1.3], { rot: T, about: A, name: "loom clamp", paint: { all: P.fill("iron:5") } });
    m.pipe("seat", "copper", [[-1, 7.7, 6.4], [-1, 6.6, 6.4], [-1, 6.6, 2]], 0.9, { name: "loom end" });
    m.pipe("seat", "copper", [[1.1, 7.7, 6.4], [1.1, 6.4, 6.4], [1.1, 6.4, 2]], 0.8, { name: "loom end" });
    m.bone("headrest", "backrest", [0, 25.92, 8.96]);
    m.box("headrest", "andesite", [1.2, 25.6, 5.4], [0.8, 2, 0.8], { mirror: true, rot: T, about: A, name: "post" });
    m.box("headrest", "iron", [-3.6, 26.9, 5], [7.2, 3.2, 1.4], { rot: T, about: A, name: "head shell" });
    m.box("headrest", "pad", [-3, 27.1, 3.9], [6, 2.7, 1.3], { rot: T, about: A, name: "head pad" });
    m.box("headrest", "andesite", [3, 27.2, 3.4], [0.9, 2.4, 2.4], { mirror: true, rot: T, about: A, name: "head wing" });
    // straps: a dark web, a brass buckle
    for (const [n, x] of [["strap_l", -3.04], ["strap_r", 3.04]]) {
      m.bone(n, "backrest", [x, 24, 6.88]);
      m.box(n, "iron", [x - 0.7, 11.4, 3.5], [1.4, 12.4, 0.6], { rot: T, about: A, name: "web", paint: { all: P.fill("iron:5") } });
      m.box(n, "brass", [x - 1, 14.6, 3.2], [2, 1.6, 0.8], { rot: T, about: A, name: "buckle", paint: { front: P.pixels(1, 1, ["dd"], { d: "iron:0" }) } });
    }
    // left arm: rest, console, flight stick
    const glassy = [P.fill("iron:1"), c => { for (let v = 1; v < c.h - 1; v++) for (let u = 1; u < c.w - 1; u++) c.set(u, v, v % 2 ? "cyan:2" : "cyan:0"); }];
    const arm = (b, k) => {
      m.c(b, "iron", [7 * k, 13, 0.4], [1.2, 5, 2.4], { name: "arm post" });
      m.box(b, "andesite", [7 * k - 1, 15, -5], [2, 1, 9], { name: "arm" });
      m.box(b, "pad", [7 * k - 0.9, 15.9, -1], [1.8, 0.8, 4.6], { name: "arm pad" });
    };
    const desk = (b, k) => {
      m.c(b, "iron", [6.5 * k, 15.9, -5.8], [2.9, 1.6, 4], { rot: [20, 0, 0], name: "console" });
      m.c(b, "brass", [6.5 * k, 16.6, -5.75], [2.8, 0.6, 3.4], { rot: [20, 0, 0], name: "console rim" });
      m.c(b, "cyan", [6.5 * k, 16.95, -5.7], [2, 0.3, 2.6], { rot: [20, 0, 0], name: "readout", paint: { top: glassy } });
    };
    m.bone("arm_l", "seat", [-8, 11.008, -1]); arm("arm_l", -1); desk("arm_l", -1);
    m.bone("stick", "arm_l", [-8, 17, -3]);
    m.c("stick", "brass", [-7, 16.3, -2.4], [1.8, 0.8, 1.8], { name: "stick boot" });
    m.c("stick", "iron", [-7, 18, -2.6], [0.8, 3.2, 0.8], { rot: [-8, 0, 0], name: "stick shaft" });
    m.c("stick", "iron", [-7, 20, -2.9], [1.3, 2, 1.5], { rot: [-8, 0, 0], name: "grip", paint: { sides: P.fill("iron:4") } });
    m.c("stick", "amber", [-7, 21.1, -3.1], [0.7, 0.5, 0.7], { rot: [-8, 0, 0], name: "trigger" });
    // right arm: rest, console, throttle in its quadrant
    m.bone("arm_r", "seat", [8, 11.008, -1]); arm("arm_r", 1);
    m.bone("console", "arm_r", [8, 16.992, -3]); desk("console", 1);
    m.drum("console", "brass", [7, 16.3, -2.6], 1.7, 1.5, "x", { name: "quadrant" });
    m.c("console", "iron", [7, 18.4, -3.1], [0.7, 3, 0.7], { rot: [14, 0, 0], name: "throttle lever" });
    m.c("console", "copper", [7, 20, -3.5], [2, 1.1, 1.1], { rot: [14, 0, 0], name: "throttle knob" });
  },
};
