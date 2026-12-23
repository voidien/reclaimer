// The Diver's rig, both marks: the page's model (_diver_page.js) with its own colours, texel for texel, at the size of a body of scale 0.68
// (0.41 x 1.22 blocks). Its moves are in _diver_moves.js. Empty slots are drawn empty: the game puts its modules on the mounts.
const { diver, texel } = require("./_diver_page.js"), { moves } = require("./_diver_moves.js");
const SCALE = 0.68, F = 0.62 / SCALE;                                // the size class's scale; what one of the page's units is in the file's
/** Pieces whose faces would share a plane with a neighbour's: grown a hair more. By the page's number. */
const APART = { 3: 0.03, 5: 0.03, 10: 0.12, 43: 0.075, 48: 0.03, 113: -0.03, 114: 0.075, 116: 0.09, 123: -0.03, 126: -0.03, 127: 0.15, 128: -0.03, 129: -0.03, 130: 0.15, 133: 0.075, 136: 0.12, 138: 0.045, 139: 0.15, 144: 0.075, 151: -0.03, 165: 0.03, 168: 0.03, 173: 0.03, 278: 0.03, 283: 0.15, 287: 0.045, 307: -0.03, 309: -0.03, 549: -0.03 };
/** The plates that take the player's paint: barrel, cuffs and shins. Never the helmet's glass and brass, a sleeve, a boot, a joint or the hatch. */
const COATED = { chest: ["andesite", "rusty", "scrap", "primer"], fore_l: ["andesite", "primer"], fore_r: ["andesite", "rusty"], shin_l: ["andesite", "rusty"], shin_r: ["andesite", "primer"] };
/** And the three plates at the back of the helmet, by their numbers on the page (both marks). */
const NAPE = [15, 16, 17, 18, 19, 20];
const isBarrel = c => c.o[1] < 10.2 && c.size[1] === 4.6;
const v3 = v => v.map(q => q * F), r3 = v => Math.round(v * 1e3) / 1e3 + 0, boneOf = n => n === "root" ? "body" : n;
/** What goes on the core's own bone, so it stays when the helmet comes off: the lit cube, its corners and the dark box behind it. */
const isCore = (c, id) => c.bone === "helm" && id < 11;
module.exports = tier => {
  const src = diver();
  return {
    about: "the Diver's body: a deep-sea diving suit for the void", tier, density: 1 / F,
    build(m) {
      for (const b of src.bones) if (b.name !== "tanks") m.bone(boneOf(b.name), b.parent === null ? "root" : b.parent === "tanks" ? "chest" : boneOf(b.parent), v3(b.pivot));
      m.bone("core", "helm", v3([0, 21.2, -3.9]));
      // where a module lies down or hangs: a bone of its own, turned
      m.bone("mount_crown", "helm", v3([0, 22.15, 0]));                // a toothed ring round the top of the helmet, the sensor free above it; gone with it
      m.bone("mount_trim", "chest", v3([0, 9, 0]));                   // the chest's own axes, for trim made to lie on the barrel (module/_brass_trim_diver)
      m.bone("mount_buckle", "body", v3([0, 9.6, -5.7]), [-90, 0, 0]);
      for (const [s, q] of [["l", -1], ["r", 1]]) m.bone("mount_thruster_" + s, "tank_" + s, v3([q * 6.75, module_(src, tier, "tank_" + s, "thruster").p[1], 7.5]), [-90, 0, 0]);
      if (tier === 1) m.bone("mount_pincer", "hand_l", v3([-8.6, 2.9, 1.3]), [-90, 0, 0]);
      // the core's neck: what holds it up with the helmet off
      m.c("core", "iron", v3([0, 17.9, -0.6]), v3([3.4, 1.6, 3.4]), { name: "core neck" });
      src.cubes.forEach((c, id) => {
        if (c.module || c.stray || c.flame || c.tier && c.tier !== tier || c.fit > 0) return;
        let { o, size } = c; if (PLUG[id]) { size = PLUG[id]; o = c.o.map((v, i) => v + (i === 1 ? 0 : (c.size[i] - size[i]) / 2)); }
        const e = (id * 7 % 11) * 0.011 + (APART[id] || 0), paint = {};
        ["front", "back", "left", "right", "top", "bottom"].forEach((n, f) => { paint[n] = cv => { for (let v = 0; v < cv.h; v++) for (let u = 0; u < cv.w; u++) { const t = texel(c.mat, u, cv.h - 1 - v, cv.w, cv.h, id * 6 + f), lit = ["cyan", "hot"].includes(c.mat); cv.t[v * cv.w + u] = { ...t, a: 255, k: lit ? c.mat : t.r }; } }; });
        const coat = NAPE.includes(id) || (COATED[c.bone] || []).includes(c.mat) && (c.bone !== "chest" || isBarrel(c));
        m.box(isCore(c, id) ? "core" : boneOf(c.bone), c.mat, v3(o.map(v => v - e)), v3(size.map(v => v + 2 * e)), { rot: c.rot && [...c.rot], paint, coat, name: `${c.bone} ${c.mat} ${id}` });
      });
    },
    rig: rig(src, tier),
    anim: moves(src, tier, F, SCALE),
  };
};
/** The two plugs that shut an empty sensor socket, cut small enough to go under a sensor's own foot. By the page's number. */
const PLUG = { 53: [1.6, 0.75, 1.6], 57: [1.4, 0.8, 1.4] };
const module_ = (src, tier, bone, kind) => src.modules.find(q => q.bone === bone && q.name.startsWith(kind) && (!q.tier || q.tier === tier));
function rig(src, tier) {
  /** A mount at a point of the page: its bone, the way from that bone's joint (z the other way in the file), a turn and a size. */
  const at = (bone, p, s, yaw = 0, from = bone) => { const b = src.bones.find(q => q.name === (from === "core" ? "helm" : from)), j = b ? b.pivot : p; return { bone, offset: [r3((p[0] - j[0]) * F), r3((p[1] - j[1]) * F), r3(-(p[2] - j[2]) * F)], yaw, scale: r3(s * F) }; };
  const own = (bone, s) => ({ bone, offset: [0, 0, 0], yaw: 0, scale: r3(s * F) }), mounts = {}, sensor = module_(src, tier, "helm", "dust_sensor");
  mounts.mount_core_1 = { bone: "core", offset: [0, r3(-2 * F), 0], yaw: 0, scale: r3(0.95 * F) };       // inside the lit cube, which is the core
  mounts.mount_cosmetic_1 = own("mount_buckle", 0.72);
  mounts.helmet__mount_sensor_1 = at("helm", sensor.p, sensor.s, sensor.rot[1]);
  for (const [side, l] of [["left", "l"], ["right", "r"]]) {
    const st = module_(src, tier, "tank_" + l, "storage"), th = module_(src, tier, "tank_" + l, "thruster");
    mounts[`${side}_tank__mount_storage_1`] = at("tank_" + l, st.p, st.s, 180);
    mounts[`${side}_tank__mount_thruster_1`] = own("mount_thruster_" + l, th.s);
    mounts[`${side}_arm__mount_tool_1`] = tier === 1 && l === "l" ? own("mount_pincer", 1.3) : at("hand_" + l, [l === "l" ? -8.6 : 8.6, 3.2, -3.4], 1.65);
  }
  const V = "void_reclaimer:", trim = "mount_cosmetic_1/" + V;
  mounts[trim + "cogwheel_crown"] = own("mount_crown", 2.5);
  mounts[trim + "brass_trim"] = { ...own("mount_trim", 1 / F), part: "brass_trim_diver" };
  return {
    // The body's own file is named for the body and gives the salvaged look; from a Mk II core on it names the clean one.
    ...(tier === 1 && { file: "diver", looks: [{ min_core_tier: 2, rig: V + "diver_mk2" }] }),
    grounded: true, yaw: 180, first_person: { right: "arm_r", left: "arm_l", scale: 1 },
    sockets: { helmet: ["mount_crown"], left_arm: ["arm_l"], right_arm: ["arm_r"], left_leg: ["thigh_l"], right_leg: ["thigh_r"], left_tank: ["tank_l"], right_tank: ["tank_r"], pack: ["pack"] },
    socket_parts: { helmet: ["helm"] },
    when_empty: { pack: ["wheel", "line0"] },                          // the hatch's wheel and the cut air line, with no pack on
    // A pack is a section with a model of its own. Its origin is the middle of its back plate, on the hatch's face (the page's z 5.8, y 11.8), and it stands
    // out behind, to its own +Z, at the page's own size.
    section_places: { pack: { ...at("pack", [0, 11.8, 5.8], 1, 180), ...(tier === 2 && { look: "_mk2" }) } },   // the clean pack on the clean body
    mounts,
    layers: { tool_arms: { module_work: "swing_tool_arms" } },
    poses: { idle: "idle", idle_long: "idle_long", thrust: "thrust", brake: "brake", low_power: "low_power", back: "back", strafe_left: "strafe_left", strafe_right: "strafe_right", walk: "walk", run: "run", seated: "seated" },
  };
}
module.exports.APART = APART;
