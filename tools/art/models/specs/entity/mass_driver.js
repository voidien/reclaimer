// The launch complex's Mass Driver, 15 blocks across: LaunchComplexRenderer draws it on the pad, its back (the gun's mouth) away from the controller.
// LaunchAnimation turns the bones gun, dish_a, dish_b, crane and crane2 in code: their names and pivots are fixed, and `idle` stays empty.
// LaunchPadTest finds the gun's mouth in the file (the highest cube on the bone "gun" itself): it must stay 160 units up the barrel, or LaunchPad.MUZZLE_* go wrong.
const lattice = (b = 2) => c => { const W = c.w - 2 * b; for (let v = 0; v < c.h; v++) for (let u = b; u < c.w - b; u++) { const k = v % (W + 2), x = u - b; if (v < b || v >= c.h - b || k >= W || Math.abs(x - k) < 1 || Math.abs(W - 1 - x - k) < 1) continue; c.set(u, v, null); } };
module.exports = {
  about: "an electromagnetic launcher on a stepped andesite pad: a long barrel of copper coils between square brass collars, its iron breech in two yokes, lattice towers, cranes, dishes and machine houses round it",
  density: 1,
  build(m, P) {
    const R = "root", glow = "cyan";
    // ---- the pad: two steps and a deck, laid in tiles that share their paint
    const step = (y, w, deep, mat, paint, name) => {
      const n = 4, a = w / n, b = (w - 2 * deep) / n;
      for (let i = 0; i < n; i++) for (const s of [-1, 1]) {
        m.c(R, mat, [-w / 2 + a * (i + 0.5), y + 8, s * (w - deep) / 2], [a, 16, deep], { skip: ["bottom"], name: `${name} z${s}${i}`, paint });
        m.c(R, mat, [s * (w - deep) / 2, y + 8, -w / 2 + deep + b * (i + 0.5)], [deep, 16, b], { skip: ["bottom"], name: `${name} x${s}${i}`, paint });
      }
    };
    const door = c => { if (c.w < 20) return; for (let u = Math.floor(c.w / 4) - 4; u < c.w - 6; u += Math.floor(c.w / 2)) { c.rect(u, 5, 8, 8, "iron:1"); c.rect(u + 1, 6, 6, 3, "amber:2"); c.rect(u + 1, 6, 6, 1, "amber:4"); c.rect(u + 1, 10, 6, 1, "iron:4"); } };
    step(0, 240, 14, "andesite", { sides: [P.band(1, 2, "brass"), P.seam("v", 0.5), P.band(-2, 2, "iron"), door] }, "step 1");
    step(16, 216, 14, "andesite", { sides: [P.band(1, 2, "copper"), P.grille({ u: 6, v: 6, h: 6 }), P.seam("v", 0.5)] }, "step 2");
    for (let i = 0; i < 4; i++) for (let j = 0; j < 4; j++) {
      for (const h of [-12, 12]) m.c(R, "iron", [-72 + 48 * i + h, 36, -72 + 48 * j], [24, 8, 48], { skip: ["bottom"], name: `deck ${i}${j}${h}`, paint: { sides: [P.band(0, 3, "brass"), P.lamps(5, 5, 2, { mat: "amber", every: 12 })], top: [P.tread(), P.seam("h", 0.5), P.seam("v", 0)] } });
    }
    const f6 = 212 / 6; for (let i = 0; i < 6; i++) for (let j = 0; j < 6; j++) m.c(R, "iron", [f6 * (i - 2.5), 1.2, f6 * (j - 2.5)], [f6, 2, f6], { skip: ["top", "front", "back", "left", "right"], name: `floor ${i}${j}`, paint: { bottom: [P.rivets({ inset: 2, every: 10 }), P.panel(7, 7, 21, 21, "iron:2", true)] } });
    for (let j = 0; j < 8; j++) m.c(R, "andesite", [0, 40.1, -83.8 + 23.94 * j], [46, 0.6, 23.9], { skip: ["bottom"], name: "launch way " + j, plain: true, paint: { top: [P.band(0, 3, "brass", "v"), P.band(-3, 3, "brass", "v"), c => { c.rect(20, 6, 6, 12, "amber:2"); }] } });
    // the gate, with the pad's number
    m.c(R, "brass", [0, 18, -121], [40, 20, 4], { skip: ["back"], name: "gate", paint: { front: [P.pit(3, 3, 34, 15), P.band(5, 2, glow), P.pixels(14, 9, ["aaaa.aaaa", "a..a....a", "a..a...a.", "a..a..a..", "a..a..a..", "aaaa..a.."], { a: "amber:3" })] } });
    // corner towers
    for (const x of [-112, 112]) for (const z of [-112, 112]) {
      m.c(R, "iron", [x, 40.3, z], [16, 48, 16], { name: `tower ${x} ${z}`, paint: { sides: lattice() } });
      m.c(R, "brass", [x, 66, z], [20, 4, 20], { name: `tower cap ${x} ${z}` }); m.c(R, "red", [x, 69, z], [4, 3, 4], { name: `tower lamp ${x} ${z}` });
    }
    // railing
    for (const s of [-1, 1]) {
      for (let k = -72; k <= 72; k += 48) { m.c(R, "copper", [k, 50, s * 95], [48, 2, 2], { name: `rail z${s}${k}` }); m.c(R, "copper", [s * 95, 50.05, k * 0.979], [1.9, 2, 47], { name: `rail x${s}${k}` }); }
      for (let i = 0; i <= 8; i++) { m.c(R, "iron", [-94.8 + 23.7 * i, 44.6, s * 94.8], [2, 9.4, 2], { name: `post z${s}${i}` }); if (i % 8) m.c(R, "iron", [s * 94.8, 44.6, -94.8 + 23.7 * i], [2, 9.4, 2], { name: `post x${s}${i}` }); }
    }
    // copper mains round the deck
    for (const x of [-88, 88]) { for (const z of [-63, -21, 21, 63]) m.drum(R, "copper", [x, 43.4, z], 3, 41.7, "z", { name: `main${x}${z}` }); for (const z of [-42, 0, 42]) m.c(R, "brass", [x, 43.2, z], [8, 7, 5], { name: `main collar ${x}${z}` }); }
    for (const x of [-42, 0, 42]) m.c(R, "brass", [x, 43.2, -88], [5, 7, 8], { name: "front collar" + x });
    for (const x of [-63, -21, 21, 63]) m.drum(R, "copper", [x, 43.4, -88], 3, 41.7, "x", { name: "main front" + x });
    // ---- machine houses
    const win = (u, v, w, h) => [P.panel(u - 1, v - 1, w + 2, h + 2, "brass"), P.window(u, v, w, h)];
    const house = (name, mat, [x, y, z], [w, h, d], front, roof) => { m.c(R, mat, [x, y + h / 2, z], [w, h, d], { skip: ["top", "bottom"], name, paint: { sides: [P.band(-3, 3, "iron"), P.rivets({ inset: 1, every: 10 })], front, left: front, back: front, right: front } }); const wide = w > d; for (const s of [-1, 1]) m.c(R, roof, [x + (wide ? s * (w + 2) / 4 : 0), y + h + 0.9, z + (wide ? 0 : s * (d + 2) / 4)], [wide ? w / 2 + 1 : w + 2, 2, wide ? d + 2 : d / 2 + 1], { skip: ["bottom"], name: name + " roof" + s }); };
    house("control house", "andesite", [60.8, 40, -60.8], [48, 24, 32], [...win(5, 6, 8, 7), ...win(-13, 6, 8, 7)], "brass");
    house("control room", "iron", [67.2, 65, -60.8], [24, 11, 20], [P.window(3, 3, 14, 5, "cyan")], "copper");
    house("capacitor house", "andesite", [-64, 40, -9.6], [32, 32, 32], [P.pit(6, 6, 20, 16), P.lamps(9, 9, 5, { mat: glow, every: 3 }), P.lamps(9, 13, 5, { mat: "amber", every: 3, on: 3 })], "brass");
    m.drum(R, "copper", [-64, 77, -9.6], 10, 8, "y", { name: "capacitor coil", paint: { sides: P.coil(3) } }); m.drum(R, "brass", [-64, 82, -9.6], 8, 2.4, "y", { name: "capacitor cap" });
    house("pump house", "andesite", [70.4, 40, -6.4], [40, 14, 24], [P.grille({ u: 6, v: 4, h: 6 })], "copper");
    house("store", "andesite", [-60.8, 40, 60.8], [32, 18, 40], [P.pit(9, 5, 14, 10), P.hazard(4, 1)], "copper");
    // power to the breech
    m.pipe(R, "copper", [[41.6, 43, -43.2], [41.6, 70, -43.2], [30, 70, -43.2], [30, 70, -20]], 5, { collar: "brass", name: "feed" });
    m.drum(R, "copper", [-46, 51, -9.6], 3, 26, "x", { name: "bus" });
    // ---- the gun's yokes and the two lattice props under the barrel
    for (const x of [-40, 40]) {
      m.c(R, "andesite", [x, 66, -16], [15, 52, 24], { name: "yoke" + x, paint: { left: [P.panel(5, 24, 14, 24, "iron", true)], right: [P.panel(5, 24, 14, 24, "iron", true)] } });
      m.c(R, "iron", [x, 44, -16], [20, 8, 34], { skip: ["bottom"], name: "yoke shoe" + x }); m.drum(R, "brass", [x, 88, -16], 13, 16.4, "x", { name: "bearing" + x, paint: { front: P.coil(8, "v"), back: P.coil(8, "v"), ends: P.coil(8, "v") } });
    }
    for (const x of [-15.9, 15.9]) for (const h of [-27.5, 27.5]) m.c(R, "iron", [x, 88 + h, 68.8], [12, 55, 12], { rot: [-29.5, 0, 0], about: [x, 88, 68.8], name: `prop${x}${h}`, paint: { sides: lattice() } });
    m.c(R, "andesite", [0, 44, 96], [56, 8, 20], { skip: ["bottom"], name: "prop foot", paint: { back: P.hazard(2, 3) } });
    // ---- the gun: built standing on its bearing (y 88), tilted 45 degrees by the bone "barrel"
    const G = "barrel", up = t => [0, 88 + t, -16], flat = mat => [P.fill(mat + ":2"), c => c.rect(1, 1, c.w - 2, c.h - 2, mat + ":3")], sq = (mat, t, len, w, name, paint, skip) => m.c(G, mat, up(t), [w, len, w], { name, paint: { sides: paint, ends: flat(mat) }, skip });
    m.bone("gun", R, [0, 88, -16]); m.bone(G, "gun", [0, 88, -16], [45, 0, 0]);
    sq("iron", -24, 56, 48, "breech", [P.rivets({ inset: 2, every: 11 }), P.panel(12, 14, 24, 28, "andesite"), P.pit(18, 20, 12, 16), P.panel(22, 22, 4, 12, glow)], ["bottom", "top"]);
    sq("brass", -46, 8, 52, "breech ring", P.rivets({ inset: 2, every: 11 }), ["top"]); sq("brass", 4, 8, 52, "breech collar", P.rivets({ inset: 2, every: 11 }));
    for (const x of [-36, 36]) m.drum("gun", "brass", [x, 88, -16], 7, 26, "x", { name: "trunnion" + x });
    for (const [i, t] of [10.6, 32.6, 54.6, 76.6, 98.6, 120.6, 134.6].entries()) m.drum(G, "iron", up(t), i % 2 ? 14 : 14.1, 22, "y", { name: "bore " + t });
    for (const [i, t] of [16, 64, 112].entries()) sq("brass", t, 12, 44, "collar " + (i + 1), [P.rivets({ inset: 2, every: 9 }), P.pit(17, 4, 10, 4), P.lamps(19, 5, 3, { mat: glow, every: 3 })]);
    const coil = t => m.drum(G, "copper", up(t), 18, 8, "y", { name: "coil " + t, paint: { sides: P.coil(4), ends: P.fill("copper:2") } });
    for (const t of [40, 88]) { for (const d of [-10, 0, 10]) coil(t + d); }
    coil(126); coil(136);
    for (const t of [40, 88, 131]) for (const s of [-1, 1]) { m.c(G, "andesite", [s * 18, 88 + t, -16], [5, 38, 10], { name: `guide x${s}${t}` }); m.c(G, "andesite", [0, 88 + t, -16 + s * 18], [10, 38, 5], { name: `guide z${s}${t}` }); }
    // the mouth: a square brass frame, open 13 deep to the end of the bore
    const q = Math.SQRT1_2, mouth = t => [88 + t * q, -16 + t * q];
    for (const s of [-1, 1]) {
      m.c("gun", "brass", [s * 19, ...mouth(152)], [10, 16, 48], { rot: [45, 0, 0], paint: { ends: flat("brass") }, name: "mouth x" + s });
      m.c(G, "brass", [0, 88 + 152, -16 + s * 19], [28.4, 15.8, 9.9], { paint: { ends: flat("brass") }, name: "mouth z" + s });
    }
    m.c(G, "iron", up(145), [30, 3, 30], { skip: ["bottom"], name: "mouth floor", paint: { top: [P.fill("iron:1"), P.lens(15, 15, 11, glow, "brass:3"), c => { for (let v = 0; v < 30; v++) for (let u = 0; u < 30; u++) if (Math.hypot(u - 14.5, v - 14.5) < 8.5) c.set(u, v, "iron:0"); }] } });
    // ---- dishes
    for (const [b, x, z, turn, lift] of [["dish_a", 80, 48, 30, 20], ["dish_b", -73.6, -64, -35, 20]]) {
      m.bone(b, R, [x, 40, z]); const D = b + "_head"; m.bone(D, b, [x, 72, z], [lift, turn, 0]);
      m.c(b, "andesite", [x, 44, z], [16, 8, 16], { rot: [0, turn, 0], name: b + " foot" }); m.c(b, "iron", [x, 58, z], [4, 24, 4], { rot: [0, turn, 0], name: b + " mast" });
      m.c(D, "iron", [x, 72, z + 2.6], [10, 10, 4], { name: b + " hub" });
      m.drum(D, "andesite", [x, 72, z], 15.4, 2, "z", { name: b + " plate" }); m.ring(D, [x, 72, z - 1], 16.6, 3.8, 2.4, "z", "brass", { name: b + " rim" });
      m.c(D, "copper", [x, 72, z - 8], [2.4, 2.4, 15], { name: b + " feed" }); m.c(D, "cyan", [x, 72, z - 16], [4, 4, 3], { name: b + " eye" });
    }
    // ---- cranes
    m.bone("crane", R, [-83.2, 40, 83.2]);
    for (const y of [57, 91]) m.c("crane", "iron", [-83.2, y, 83.2], [12, 34, 12], { name: "crane mast" + y, paint: { sides: lattice() } });
    m.c("crane", "copper", [-83.2, 105, 83.2], [16, 14.4, 16], { name: "crane cab", paint: { sides: P.window(3, 3, 10, 5) } });
    m.c("crane", "brass", [-68.2, 116, 83.2], [62, 8, 8], { name: "crane jib", paint: { front: lattice(1), back: lattice(1), top: lattice(1), bottom: lattice(1) } });
    m.c("crane", "andesite", [-101, 112, 83.2], [12, 9, 10], { name: "crane weight" });
    m.c("crane", "iron", [-40, 100, 83.2], [1, 26, 1], { name: "crane cable" }); m.c("crane", "brass", [-40, 86, 83.2], [4, 4, 3], { name: "crane hook" });
    m.bone("crane2", R, [83.2, 40, -83.2]); const t2 = [0, 20, 0], piv = [83.2, 64, -83.2], c2 = (mat, mid, size, name, paint) => m.c("crane2", mat, mid, size, { rot: t2, about: piv, name, paint });
    c2("iron", [83.2, 63, -83.2], [8, 46, 8], "crane2 mast", { sides: lattice(1) }); c2("brass", [70.5, 88.6, -83.2], [40, 6, 6], "crane2 jib", { sides: lattice(1) });
    c2("iron", [54.6, 78, -83.2], [1, 17, 1], "crane2 cable"); c2("brass", [54.6, 68, -83.2], [4, 4, 3], "crane2 hook");
  },
  anim: { idle: { length: 1, bones: {} } },
};
