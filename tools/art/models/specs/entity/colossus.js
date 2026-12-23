// The Colossus: the Excavator (the owner's pick of 2026-12-23, row n1223d-q-colossus-pick). A cab with a big window on a house that turns on its own
// slewing ring, two stacks behind, legs bent back at the knee, a drum cutter for a right hand and a clamshell grab for a left one.
// Lengths are the game's at a scale of 1 (16 a block; the size class makes it 5 times that): 28.8 high, front -Z, +X its right hand. It is narrower
// than the draft, so that its trunk fits the vanilla box and its arms the boxes of BuiltinBodies.colossusArm. Its moves: _colossus_moves.js.
const moves = require("./_colossus_moves.js"), { AT } = moves, S = [-1, 1], n = s => s < 0 ? "l" : "r";
const D = 180 / Math.PI;
module.exports = {
  about: "the Colossus's body: a walking excavator, a glazed cab on a slewing house, two stacks, a drum cutter and a clamshell grab", tier: 2, density: 1.8,
  build(m, P) {
    let k = 0; const at = (p, s) => [p[0] * s, p[1], p[2]], g = () => 0.02 + (k++ * 7 % 23) * 0.009;
    const c = (b, mat, mid, size, o = {}) => m.c(b, mat, mid, size, { name: `${b} ${mat} ${k}`, grow: g(), ...o });
    const cog = (b, mat, mid, r, w, o) => m.cog(b, mat, mid, r, w, "x", { name: `${b} cog ${k++}`, grow: 0.03, ...o }), drum = (b, mat, mid, r, l, ax) => m.drum(b, mat, mid, r, l, ax, { name: `${b} drum ${k}`, grow: g() });
    const COAT = { coat: true };
    // ---- the undercarriage: what the legs hang from, and the half of the slewing ring that stays with them
    m.bone("pelvis", "root", AT.pelvis);
    drum("pelvis", "iron", [0, 15.9, 0.6], 4.5, 1.7, "y"); c("pelvis", "iron", [0, 14.7, 0.2], [6.6, 1.8, 4.6]); c("pelvis", "brass", [0, 14.7, -2.2], [2.6, 1.2, 0.7]);
    // ---- the house, on the ring's other half: it is the torso, and never comes off
    m.bone("chest", "pelvis", AT.chest);
    m.ring("chest", [0, 17.05, 0.6], 4.75, 1, 1, "y", "brass", { name: "slewing ring", grow: 0.03 });
    c("chest", "iron", [0, 17.9, 1.5], [9, 1.2, 7.8]); c("chest", "andesite", [0, 20.7, 1.5], [9.8, 5.8, 8.4], { ...COAT, paint: { left: P.rivets({ every: 4 }), right: P.rivets({ every: 4 }) } }); c("chest", "brass", [0, 23.8, 1.5], [10.4, 0.8, 9], { paint: { top: P.tread() } });
    for (const s of S) c("chest", "iron", [s * 5.3, 17.9, 3.9], [2.2, 0.6, 3.2]);                       // a step on each side, for the torso's storage
    // ---- the engine: the counterweight, its grille, and the two stacks
    m.bone("backpack", "chest", AT.backpack);
    c("backpack", "andesite", [0, 21.2, 7.2], [8.8, 5, 3.4], { ...COAT, grow: 0.05, paint: { back: [P.rivets({ every: 4 }), P.grille({ u: 3, v: 3, h: 4 })] } }); c("backpack", "iron", [0, 18.4, 8.2], [8.2, 0.7, 3.6]);
    for (const s of S) { drum("backpack", "copper", [s * 3.1, 26, 5.3], 1.05, 4.6, "y"); c("backpack", "iron", [s * 3.1, 28.4, 5.3], [1.9, 0.6, 1.9], { paint: { top: P.pit(1, 1, 1, 1) } }); c("backpack", "brass", [s * 3.1, 24.4, 5.3], [2.4, 0.6, 2.4]); }
    // ---- the cab
    m.bone("cab", "chest", AT.cab);
    c("cab", "iron", [0, 22.4, -4.3], [6.8, 7.3, 4.8], { paint: { left: P.window(3, 3, 5, 5), right: P.window(-8, 3, 5, 5) } }); c("cab", "cyan", [0, 23.1, -6.6], [5.2, 4.3, 0.6]);
    c("cab", "brass", [0, 26.2, -4.5], [7.5, 0.8, 5.6]); c("cab", "brass", [0, 20.2, -6.6], [6.1, 0.9, 0.9], { grow: 0.02 }); c("cab", "brass", [0, 23.1, -6.9], [0.5, 4.4, 0.4]);
    for (const s of S) { c("cab", "brass", [s * 3.15, 22.8, -6.6], [0.8, 6.6, 1], { grow: 0.12 }); c("cab", "amber", [s * 2.7, 27, -5.9], [1.2, 1.1, 1.2]); }
    for (const s of S) {
      const e = n(s), p = q => at(q, s);
      // ---- the arm: a slewing cog and a block at the shoulder, a boom with its ram, a stick
      m.bone("shoulder_" + e, "chest", p(AT.arm)); cog("shoulder_" + e, "brass", p([5, 21.75, -0.7]), 2.45, 1.7); c("shoulder_" + e, "andesite", p([6.2, 22.45, -0.7]), [2.6, 4.3, 4.3], COAT);
      const ra = AT.rest.arm, rf = AT.rest.fore;
      m.bone("arm_" + e, "shoulder_" + e, p(AT.arm)); c("arm_" + e, "andesite", p([6.2, 18.1, -1.35]), [2.4, 7.8, 3], { grow: 0.02, rot: [ra, 0, 0] }); c("arm_" + e, "copper", p([7.5, 18.4, -1.25]), [0.7, 6.6, 1], { rot: [ra, 0, 0] });
      m.bone("fore_" + e, "arm_" + e, p(AT.fore)); cog("fore_" + e, "brass", p(AT.fore), 1.9, 2); c("fore_" + e, "andesite", p([6.2, 11.9, -2.82]), [2.8, 4.8, 3.1], { ...COAT, rot: [rf, 0, 0] });
      const h = "hand_" + e; m.bone(h, "fore_" + e, p(AT.hand)); c(h, "brass", p([6.2, 9.8, -3.5]), [3.3, 1.3, 3.7], { grow: 0.08, rot: [rf, 0, 0] });
      c(h, "iron", p([7.95, 10.1, -3.6]), [0.75, 1.3, 4.6], { grow: 0.02 });                                               // the rack its tools stand on
      if (s > 0) { // the drum cutter, on its axle
        c(h, "iron", p([6.3, 8.5, -4]), [2.2, 2.2, 2], { grow: 0.02 }); m.bone("cutter", h, AT.cutter); c("cutter", "brass", AT.cutter, [3.8, 1.1, 1.1]); drum("cutter", "iron", AT.cutter, 1.95, 3.0, "x");
        for (const x of [-1.35, 0, 1.35]) cog("cutter", "metallic", [AT.cutter[0] + x, AT.cutter[1], AT.cutter[2]], 2.95, 0.75, { tooth: 0.7 });
      } else for (const z of S) { // the clamshell: two shells that swing from the head, each a back with a cheek at either side
        const j = "jaw_" + (z < 0 ? "f" : "b"), x = AT.jaw[0]; m.bone(j, h, [x, AT.jaw[1], AT.jaw[2] + z * 0.8]);
        c(j, "iron", [x, 7.2, AT.jaw[2] + z * 1.75], [3.5, 4.4, 1], { grow: 0.02, rot: [z * -16, 0, 0] }); for (const y of S) c(j, "iron", [x + y * 1.35, 7.3, AT.jaw[2] + z * 0.95], [0.6, 3.8, 1.7], { grow: 0.02 });
        c(j, "brass", [x, 4.9, AT.jaw[2] + z * 1.75], [3.8, 0.9, 1.3], { grow: 0.02, rot: [z * 16, 0, 0] });
      }
      // ---- the leg: knee bent back, a cog in every joint, a ram up the front of the shin, a slab of a foot
      const t = "thigh_" + e, h2 = "shin_" + e, f = "foot_" + e; m.bone(t, "pelvis", p(AT.thigh)); m.bone(h2, t, p(AT.shin)); m.bone(f, h2, p(AT.foot));
      c(t, "andesite", p([2.9, 13.7, 0.8]), [3.1, 5.4, 3.7], { ...COAT, rot: [-AT.rest.thigh * D, 0, 0] }); cog(h2, "brass", p(AT.shin), 2.1, 2.1);
      c(h2, "andesite", p([2.9, 7.7, 0.96]), [2.9, 6, 3.3], { ...COAT, rot: [AT.rest.shin * D, 0, 0] }); c(h2, "copper", p([2.9, 7.4, -1.5]), [1.05, 6.4, 1.05], { rot: [6, 0, 0] }); c(h2, "brass", p([2.9, 9.8, -0.9]), [1.5, 0.9, 2.2]);
      cog(f, "brass", p(AT.foot), 1.75, 1.5); c(f, "brass", p([2.9, 2.3, 0.4]), [2.5, 1.4, 3]); c(f, "iron", p([2.9, 0.98, -0.7]), [4.4, 1.9, 8.2], { grow: 0.02, paint: { top: P.tread() } });
      m.bone("fx_flame_sole_" + e, f, p([2.9, 0.3, -0.4])); c("fx_flame_sole_" + e, "flame", p([2.9, -1.7, -0.4]), [2.4, 4.2, 3.4]);
      // ---- where modules stand out sideways: along the bone's own +Y, their faces to its -Z
      m.bone("mount_shin_" + e, h2, p([2.9, 8.4, 2.75]), [-40, 180, 0]); m.bone("mount_foot_" + e, f, p([2.9, 1.8, 3.1]), [-40, 180, 0]);
      m.bone("mount_fore_" + e, "fore_" + e, p([6.2, 11.8, -4.4]), [-90 + rf, 0, 0]);
      for (const i of [1, 2]) m.bone(`mount_hand_${e}_${i}`, h, p([8.2, 10, i === 1 ? -4.9 : -2.3]), [-90, 0, s * -90]);
    }
    m.bone("mount_belly", "pelvis", [0, 14.7, -2.5], [-90, 0, 0]);
  },
  anim: moves.ANIM,
  rig(m) {
    const at = (b, p, yaw = 0, scale = 1) => { const q = m.bones.find(o => o.name === b).pivot, d = p ? p.map((v, i) => v - q[i]) : [0, 0, 0], r = v => Math.round(v * 1e3) / 1e3 + 0; return { bone: b, offset: [r(d[0]), r(d[1]), r(-d[2])], yaw, scale }; };
    const sockets = { head: ["cab"], back: ["backpack"] };
    const mounts = { mount_core_1: at("chest", [0, 24.1, 1.6]), mount_cosmetic_1: at("cab", [0, 26.6, -5.7], 0, 0.6), pelvis__mount_cosmetic_1: at("mount_belly", null, 0, 0.6), back__mount_thruster_1: at("backpack", [0, 21.4, 8.9], 180, 1) };
    S.forEach((s, i) => { const j = i + 1;
      mounts["mount_storage_" + j] = at("chest", [s * 5.6, 18.2, 3.9], s * -90, 0.8); mounts["mount_utility_" + j] = at("chest", [s * 3.5, 24.1, 1], 0, 0.7);
      mounts["head__mount_sensor_" + j] = at("cab", [s * 2.3, 26.6, -3.4], 0, 0.5); mounts["back__mount_storage_" + j] = at("backpack", [s * 2.9, 18.8, 9.4], 180, 0.7); });
    mounts.head__mount_sensor_3 = at("cab", [0, 26.6, -2.9], 0, 0.5);
    for (const [name, e] of [["left", "l"], ["right", "r"]]) {
      Object.assign(sockets, { [name + "_upper_arm"]: ["shoulder_" + e, "arm_" + e], [name + "_forearm"]: ["fore_" + e], [name + "_hand"]: ["hand_" + e], [name + "_thigh"]: ["thigh_" + e], [name + "_shin"]: ["shin_" + e], [name + "_foot"]: ["foot_" + e] });
      mounts[name + "_forearm__mount_tool_1"] = at("mount_fore_" + e); for (const i of [1, 2]) mounts[`${name}_hand__mount_tool_${i}`] = at(`mount_hand_${e}_${i}`, null, 0, 0.8);
      mounts[name + "_shin__mount_thruster_1"] = at("mount_shin_" + e, null, 0, 0.8); mounts[name + "_foot__mount_thruster_1"] = at("mount_foot_" + e, null, 0, 0.7);
    }
    return { grounded: true, lean: moves.LEAN, yaw: 180, first_person: { right: "arm_r", left: "arm_l", scale: 0.7 }, sockets, socket_parts: { pelvis: ["pelvis"] }, mounts, layers: { tool_arm: { module_work: "swing" } }, poses: moves.POSES };
  },
};
