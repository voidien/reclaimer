module.exports = {
  about: "Toxic Air Filter: a small brass respirator: a round slotted filter in front, a cartridge at its side, a green glass on top", tier: 2,
  build(m, P) {
    m.mat("greenglass", { ramp: ["#12281B", "#1B4A26", "#2A6B38", "#3F8F4D", "#7CCB84", "#D5F5D8"], b: 3, metal: 0 });
    const slots = c => { for (let v = 0; v < c.h; v++) for (let u = 0; u < c.w; u++) c.set(u, v, v % 2 ? "metallic:" + (u === 0 ? 3 : 1) : "iron:0"); };
    const glint = c => { c.rect(0, 0, c.w, c.h, 3); c.rect(0, c.h - 1, c.w, 1, 2); c.set(0, 0, 5); c.set(1, 0, 4); c.set(0, 1, 4); };
    m.c(null, "iron", [0, 0.2, 0], [3.0, 0.4, 2.2], { name: "foot" });
    m.c(null, "brass", [0, 1.45, 0.15], [2.4, 2.1, 1.7], { name: "housing", paint: { back: [P.grille({ u: 2, v: 2 })] } });
    m.drum(null, "iron", [0, 1.55, -0.95], 1.1, 0.6, "z", { name: "filter" });
    m.drum(null, "copper", [0, 1.55, -1.24], 0.95, 0.36, "z", { name: "filter rim" });
    m.c(null, "iron", [0, 1.55, -1.48], [1.25, 1.25, 0.24], { name: "slots", plain: true, paint: { front: [slots] } });
    m.c(null, "copper", [-1.4, 1.5, 0.2], [0.7, 0.5, 0.4], { name: "arm" });
    m.drum(null, "andesite", [-1.85, 1.5, 0.2], 0.55, 1.7, "y", { name: "cartridge" });
    m.c(null, "copper", [-1.85, 2.45, 0.2], [0.7, 0.3, 0.7], { name: "cartridge cap" });
    m.drum(null, "iron", [0.35, 2.6, 0.2], 0.7, 0.4, "y", { name: "eye seat" });
    m.c(null, "greenglass", [0.35, 3.0, 0.2], [1.0, 0.6, 1.0], { name: "eye", paint: { sides: [glint], top: [glint] } });
    m.pipe(null, "copper", [[1.0, 1.9, 0.3], [1.55, 1.9, 0.3], [1.55, 0.35, 0.3]], 0.4, { collar: "iron", name: "hose" });
  },
};
