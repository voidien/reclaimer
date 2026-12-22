module.exports = {
  about: "Seed Vault: a sealed frosted canister, its domed lid clamped down by a wheel, a seedling behind the window", tier: 2,
  build(m, P) {
    m.mat("frost", { ramp: ["#4F6470", "#6F8792", "#93A9B2", "#B5C7CD", "#D3E0E3", "#EEF5F6"], b: 3 });
    // rime hangs from the seal and creeps up from the sump
    const rime = c => { for (let u = 0; u < c.w; u++) { const n = [2, 0, 3, 1, 2][u % 5]; for (let v = 0; v <= n; v++) c.set(u, v, v === n ? 4 : 5); c.set(u, c.h - 1, 5); if (u % 3 === 0) c.set(u, c.h - 2, 4); } };
    m.c(null, "iron", [0, 0.25, 0], [3.4, 0.5, 3.3], { name: "foot" });
    m.drum(null, "iron", [0, 0.75, 0], 1.55, 0.6, "y", { name: "sump" });
    m.drum(null, "frost", [0, 2.0, 0], 1.4, 2.1, "y", { name: "can", paint: { sides: [rime] } });
    m.drum(null, "brass", [0, 3.2, 0], 1.55, 0.35, "y", { name: "seal" });
    m.drum(null, "frost", [0, 3.55, 0], 1.25, 0.5, "y", { name: "lid" });
    m.c(null, "iron", [0, 3.95, 0], [1.3, 0.4, 1.3], { name: "cap" });
    m.bone("seed_vault_wheel", "seed_vault_mount", [0, 4.35, 0]);
    m.c("seed_vault_wheel", "iron", [0, 4.25, 0], [0.4, 0.5, 0.4], { name: "stem" });
    m.c("seed_vault_wheel", "brass", [0, 4.45, 0], [2.0, 0.28, 0.34], { name: "spoke" });
    m.c("seed_vault_wheel", "brass", [0, 4.45, 0], [0.34, 0.22, 2.0], { name: "spoke2" });
    m.c(null, "brass", [0, 2.0, -1.45], [2.0, 2.25, 0.5], { name: "window frame" });
    m.c(null, "glass", [0, 2.0, -1.62], [1.5, 1.75, 0.3], { name: "window", paint: { front: [P.fill("glass:1"), P.pixels(0, 0, [".....m", "GG..LG", "GLgsGG", ".GGsg.", "..gs..", "...s..", "dddddd"], { G: "green:3", L: "green:4", g: "green:2", s: "green:1", d: "tan:2", m: "glass:4" })] } });
    m.pipe(null, "copper", [[0, 0.8, 1.7], [0, 3.55, 1.7], [0, 3.55, 1.1]], 0.45, { name: "cold line" });
  },
};
