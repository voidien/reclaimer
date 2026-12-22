// A shell that is also a box: it lies along z, the hatch is on top.
const { shell, band } = require("./_shell.js");
const Y = 5.1, W = 9, C = 2.2;
module.exports = {
  about: "a cargo crate shot from the railgun and lost: an iron canister with copper driving bands, brass guards and a hatch with a wheel",
  density: 2,
  build(m, P) {
    /** Heat marks: bare iron in the middle, a thin blued ring, then soot in streaks out to the edge. */
    const burnt = c => { const { hash } = require("../../kit/kit.js"), R = c.w / 2; for (let v = 0; v < c.h; v++) for (let u = 0; u < c.w; u++) { const x = u - (c.w - 1) / 2, y = v - (c.h - 1) / 2, d = Math.max(Math.abs(x), Math.abs(y)) / R + 0.25 * hash(Math.round(Math.atan2(y, x) * 5), 1, 9); c.set(u, v, d < 0.45 ? "iron:4" : d < 0.62 ? "copper:1" : d < 0.85 ? "iron:2" : "iron:3"); } };
    m.bone("crate", "root", [0, 5.6, 0]);
    shell(m, "crate", "iron", [0, Y, 0], W, C, 11, { name: "canister" });
    for (const z of [-2.9, 2.9]) band(m, "crate", [0, Y, z], W, C, 1.6, { name: "driving band" + z });
    // ends: a scorched nose in front, a pusher plate behind
    shell(m, "crate", "iron", [0, Y, -5.9], 6.6, 1.6, 1.4, { name: "nose", paint: { front: burnt } });
    shell(m, "crate", "iron", [0, Y, 5.9], 7, 1.6, 1.2, { name: "pusher", paint: { back: burnt } });
    m.c("crate", "iron", [0, Y, -6.7], [4.2, 4.2, 0.9], { name: "nose tip", paint: { front: [P.fill("iron:4"), P.panel(1, 1, 6, 6, "copper:1", true), P.bolt(3, 3, "iron"), P.rivets({ inset: 0, mat: "andesite" })] } });
    m.c("crate", "pit", [0, Y, 6.5], [3.4, 3.4, 0.3], { name: "pusher dish", paint: { back: [P.fill("copper:3"), P.panel(1, 1, 5, 5, "pit"), (c => { for (let i = 0; i < c.w; i++) c.set(i, 0, "copper:4").set(0, i, "copper:4").set(i, c.h - 1, "copper:1").set(c.w - 1, i, "copper:1"); })] } });
    // brass guards on the eight corners
    for (const z of [-4.9, 4.9]) for (const x of [-1, 1]) for (const y of [-1, 1]) m.c("crate", "brass", [x * 3.55, Y + y * 3.55, z], [3, 0.9, 2], { rot: [0, 0, -45 * x * y], name: `guard ${x}${y}${z}` });
    // andesite plates between the bands: the box in the shell
    m.c("crate", "andesite", [0, Y, 0], [9.7, 4, 3.6], { name: "side plates", paint: { left: P.rivets(), right: P.rivets() } });
    m.c("crate", "andesite", [0, Y - 0.3, 0], [4, 9.2, 3.7], { name: "keel plate" });
    // hatch and its wheel
    m.bone("hatch", "crate", [0, Y + 4.6, 2]);
    m.c("hatch", "andesite", [0, Y + 4.8, 0], [5, 1, 4.2], { name: "hatch" });
    m.bone("wheel", "hatch", [0, Y + 6, 0]);
    m.ring("wheel", [0, Y + 6.1, 0], 1.5, 0.5, 0.5, "y", "brass", { name: "wheel" });
    m.c("wheel", "brass", [0, Y + 6.02, 0], [3, 0.4, 0.5], { name: "spoke" });
    m.c("wheel", "iron", [0, Y + 5.7, 0], [1.3, 1.2, 1.3], { name: "wheel post" });
    m.c("wheel", "cyan", [0, Y + 6.4, 0], [1, 0.6, 1], { name: "locator" });
  },
  anim: {
    idle: { length: 24, bones: { crate: { rot: t => [360 * t / 24, 25 * Math.sin(t * Math.PI / 12), 0], step: 1 } } },
    open: { length: 1, loop: false, bones: { wheel: { rot: { 0: [0, 0, 0], 0.5: [0, 180, 0] } }, hatch: { rot: { 0: [0, 0, 0], 0.5: [0, 0, 0], 1: [70, 0, 0] }, ease: "easeInOutSine" } } },
  },
};
