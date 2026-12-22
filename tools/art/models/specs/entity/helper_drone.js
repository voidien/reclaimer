// The courier: a squat hull slung between four square fan pods, one small lens in front, a brass cradle with a two-finger claw under the belly.
const POD = 5, DUCT = 4.6;
/** The mouth of a fan duct: a round hole in a square plate, a lit lip on its lower right, a brass bolt in each corner. */
const mouth = c => { const m = (c.w - 1) / 2, r = c.w / 2 - 0.75; for (let v = 0; v < c.h; v++) for (let u = 0; u < c.w; u++) { const d = Math.hypot(u - m, v - m); if (d <= r) c.set(u, v, null); else c.set(u, v, d <= r + 0.95 && u + v > 2 * m ? "andesite:5" : "iron:5"); } for (const u of [0, c.w - 1]) for (const v of [0, c.h - 1]) c.set(u, v, "brass:4"); };
/** A duct's side: a brass lip, then light iron with a dark joint. */
const wall = c => { c.rect(0, 0, c.w, c.h, "iron:5"); for (let u = 0; u < c.w; u++) c.set(u, 0, "brass:" + (u ? 4 : 5)).set(u, 1, "brass:2").set(u, c.h - 1, "iron:3"); c.set(1, 2, "andesite:4").set(c.w - 2, 2, "andesite:3"); };
module.exports = {
  about: "the helper drone: a small courier with four ducted fans, a cargo cradle and a claw. The nose is -Z here, +Z in the file, as mining_probe's",
  density: 2,
  build(m, P) {
    m.bone("hull", "root", [0, 6.4, 0]);
    m.c("hull", "andesite", [0, 6.5, -0.4], [5.2, 4, 9.6], { name: "body", paint: { left: [P.seam("h", 5), P.grille({ u: 12, v: 1, w: 5, h: 4 })], right: [P.seam("h", 5), P.grille({ u: 2, v: 1, w: 5, h: 4 })], back: P.rivets() } });
    m.c("hull", "andesite", [0, 8.8, 0], [3.6, 1, 6.6], { name: "back plate", paint: { top: [P.panel(2, 2, 3, 9, "iron", true)] } });
    m.c("hull", "brass", [0, 5.3, -0.4], [6, 1, 10.4], { name: "bumper" });
    m.c("hull", "iron", [0, 4.35, 0], [5, 0.9, 5.6], { name: "belly" });
    // two beams crossed under the pods
    for (const s of [-1, 1]) m.c("hull", "iron", [0, 7.1 + s * 0.03, 0], [1.2, 1, 14.6], { rot: [0, 45 * s, 0], name: "arm" + s });
    // the eye
    m.bone("lens", "hull", [0, 6.9, -5]);
    m.c("lens", "iron", [0, 7, -5.4], [3, 2.8, 1.4], { name: "eye hood" });
    m.c("lens", "cyan", [0, 7, -6.1], [1.5, 1.5, 0.6], { name: "eye", paint: { front: P.pixels(0, 0, ["hc.", "c..", "..."], { h: "cyan:5", c: "cyan:3" }) } });
    // fans
    for (const [n, x, z] of [["fl", -1, -1], ["fr", 1, -1], ["bl", -1, 1], ["br", 1, 1]]) {
      const p = [x * POD, 8.7, z * POD];
      m.bone("pod_" + n, "hull", [p[0], 7.4, p[2]]);
      m.c("pod_" + n, "iron", p, [DUCT, 2.4, DUCT], { name: "duct " + n, paint: { sides: wall, ends: mouth } });
      m.c("pod_" + n, "iron", [p[0], 8.1, p[2]], [0.8, 1.8, 0.8], { name: "stalk " + n });
      m.bone("blade_" + n, "pod_" + n, [p[0], 9.3, p[2]]);
      for (const a of [0, 1]) m.c("blade_" + n, "copper", [p[0], 9.2 + a * 0.12, p[2]], a ? [1, 0.3, 3.6] : [3.6, 0.3, 1], { name: "blade " + n + a, paint: { ends: P.fill("copper:4") } });
    }
    // the dust and fluid tank across the back
    m.bone("tank", "hull", [0, 7.6, 4.6]);
    m.drum("tank", "andesite", [0, 7.7, 5.6], 1.5, 4.6, "x", { name: "tank" });
    for (const x of [-1.2, 1.2]) m.c("tank", "copper", [x, 7.7, 5.6], [0.8, 3.3, 3.3], { name: "tank band" + x });
    // cradle: a brass rim round the crate's upper half, on four short posts
    for (const z of [-2.5, 2.5]) {
      m.c("hull", "brass", [-2.8, 3.3, z], [0.9, 2.6, 0.9], { name: "cradle post" + z, mirror: true });
      m.c("hull", "brass", [0, 2.1, z], [6.6, 0.8, 1.1], { name: "cradle rim" + z });
    }
    // claw: a finger on each side, closed at rest
    for (const [n, s] of [["claw_l", -1], ["claw_r", 1]]) {
      m.bone(n, "hull", [s * 2.6, 4.2, 0]);
      m.c(n, "iron", [s * 2.8, 2.6, 0], [0.8, 3.8, 2], { name: n + " finger", paint: { sides: P.fill("iron:5") } });
      m.c(n, "copper", [s * 2.1, 0.5, 0], [2.3, 0.9, 2.3], { name: n + " tip" });
    }
    m.bone("cargo", "hull", [0, 2.5, 0]);
    m.c("cargo", "andesite", [0, 2.45, 0], [4.2, 3, 3.8], { name: "crate", paint: { sides: [P.band(0.5, 1, "brass", "v")], ends: [P.band(0.5, 1, "brass", "v")] } });
  },
  anim: (() => {
    const all = ["fl", "fr", "bl", "br"], S = "easeInOutSine";
    const spin = (n, len) => Object.fromEntries(all.map((k, i) => ["blade_" + k, { rot: { 0: [0, 0, 0], [len]: [0, 360 * n * (i % 3 ? -1 : 1), 0] } }]));
    const tilt = x => Object.fromEntries(all.map(k => ["pod_" + k, { rot: { 0: [x, 0, 0], 1: [x - 3, 0, 0], 2: [x, 0, 0] }, ease: S }]));
    return {
      idle: { length: 4, bones: { ...spin(8, 4), hull: { move: { 0: [0, 0, 0], 2: [0, 0.5, 0], 4: [0, 0, 0] }, ease: S }, lens: { rot: { 0: [0, 0, 0], 0.8: [0, 14, 0], 1.8: [0, 14, 0], 2.6: [0, -14, 0], 3.4: [0, -14, 0], 4: [0, 0, 0] }, ease: S } } },
      thrust: { length: 2, bones: { ...spin(8, 2), ...tilt(-16), hull: { rot: { 0: [-7, 0, 0], 1: [-8, 0, 0], 2: [-7, 0, 0] }, ease: S } } },
      claw_open: { length: 0.5, loop: false, bones: { claw_l: { rot: { 0: [0, 0, 0], 0.5: [0, 0, -42] }, ease: S }, claw_r: { rot: { 0: [0, 0, 0], 0.5: [0, 0, 42] }, ease: S } } },
      claw_close: { length: 0.5, loop: false, bones: { claw_l: { rot: { 0: [0, 0, -42], 0.5: [0, 0, 0] }, ease: S }, claw_r: { rot: { 0: [0, 0, 42], 0.5: [0, 0, 0] }, ease: S } } },
      carry: { length: 2, bones: { cargo: { rot: { 0: [0, 0, 1.2], 1: [0, 0, -1.2], 2: [0, 0, 1.2] }, ease: S } } },
    };
  })(),
};
