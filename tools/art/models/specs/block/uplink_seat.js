// The link seat: open to the front (-Z), its back to +Z. The halo hangs level over the pan, where a head would be, and is open to the front too.
module.exports = {
  about: "a link seat: a stout pedestal, a padded seat pan with a foot plate before it, a tall padded back, two arm rests, and over the pan a level head halo with copper windings and three thin cyan contacts, held from the back. The front is open. Static",
  particle: "andesite", json: { display: { gui: { rotation: [30, 225, 0], translation: [0, -2.6, 0], scale: [0.42, 0.42, 0.42] } } },
  build(m, P) {
    m.mat("pad", { ramp: ["#3B1E14", "#4F2B1E", "#6B3F2A", "#8A5A3C", "#A87450", "#C4946C"], b: 3, metal: 0 });
    // a quilted cushion: soft rolls n texels high, a seam down the middle, a brass button where the seams cross
    const pad = (n, middle) => c => { const k = c.w >> 1; for (let v = 0; v < c.h; v++) for (let u = 0; u < c.w; u++) { const r = v % n, seam = r === n - 1 && v < c.h - 2, i = u === c.w - 1 || v === c.h - 1 ? 2 : r === 0 || u === 0 ? 4 : 3; c.set(u, v, seam ? (middle && (u === k || u === k - 1) ? "brass:4" : 2) : middle && u === k && c.w > 6 ? i - 1 : i); } };
    m.box(null, "iron", [-7, 0, -5], [14, 2, 13], { name: "foot", plain: true, paint: { sides: P.rivets({ every: 5, inset: 0 }) } });
    m.box(null, "iron", [-5, 0.05, -8], [10, 1.4, 3.4], { name: "foot plate", plain: true, paint: { top: P.tread(), front: P.fill("brass:3") } });
    m.box(null, "andesite", [-4.5, 2, -2.5], [9, 4.4, 9], { name: "pedestal", paint: { left: P.grille({ u: 2, v: 1, w: 5, h: 3 }), right: P.grille({ u: 2, v: 1, w: 5, h: 3 }) } });
    // the pan and its cushion
    m.box(null, "andesite", [-7, 6.4, -6.6], [14, 2, 14], { name: "pan", plain: true });
    m.box(null, "pad", [-5.4, 8.1, -7], [10.8, 2.3, 11.2], { name: "cushion", paint: { sides: pad(9), top: pad(6, true) } });
    // the back: a shell and its cushion
    m.box(null, "iron", [-6, 8.4, 5.2], [12, 13.6, 2.2], { name: "back shell", paint: { back: [P.rivets(), P.panel(3, 2, 6, 8, "andesite")] } });
    m.box(null, "pad", [-5, 10, 3.6], [10, 10.6, 2], { name: "back cushion", paint: { sides: pad(12), front: pad(5, true) } });
    m.box(null, "brass", [-6.4, 21.6, 4.9], [12.8, 1.4, 2.8], { name: "back rail", plain: true });
    // arm rests
    for (const z of [-5, 4.6]) m.box(null, "iron", [-7.6, 7.4, z], [1.7, 6, 1.7], { name: "arm post" + z, mirror: true, plain: true });
    m.box(null, "brass", [-8, 13.2, -6.6], [2.5, 1.4, 13.6], { name: "arm rest", mirror: true, plain: true });
    // the halo: level, open to the front, on a neck up from the back
    m.box(null, "iron", [-1.4, 22.6, 5.2], [2.8, 5.1, 2.2], { name: "neck", plain: true });
    const wound = c => { if (c.M.r === "copper") P.coil(2, "v")(c); };
    m.ring(null, [0, 27, 0], 5.6, 2, 1.7, "y", ["copper", "brass", "iron", "brass", "copper", "brass", null, "brass"], { name: "halo", plain: true, paint: { all: wound } });
    m.c(null, "cyan", [0, 26.9, 4.6], [3.4, 0.9, 0.5], { name: "contact back" });
    m.c(null, "cyan", [-4.6, 26.9, 0], [0.5, 0.9, 3.4], { name: "contact side", mirror: true });
    // cable
    m.c(null, "brass", [0, 4.2, 6.9], [4.4, 4, 1], { name: "cable collar", plain: true });
    m.c(null, "iron", [0, 4.2, 7.3], [3, 2.8, 1.2], { name: "cable", plain: true, paint: { back: P.lens(1, 1, 1, "copper") } });
  },
};
