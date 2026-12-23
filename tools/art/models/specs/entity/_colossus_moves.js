// How the Colossus moves: five times a Mech's size, so slow and heavy where its pace allows. Worked out in the spec's units (colossus.js) from a pose at
// each moment, then keyed. The feet go first: where each sole stands at the game's own pace, and the legs are solved to reach it, so none slides.
const D = Math.PI / 180, TAU = 2 * Math.PI, { turn, mul, put } = require("../../kit/geom.js");
const { sin, cos, max, min, hypot, atan2, acos, floor } = Math;
/** The joints at rest, the right side's: the elbow and the wrist lie along the arm's own angles. */
const AT = { pelvis: [0, 15.2, 0.4], chest: [0, 17, 0.6], backpack: [0, 21, 5.7], cab: [0, 21, -2.4], arm: [6.2, 21.8, -0.7], fore: [6.2, 14.4, -2], hand: [6.2, 9.6, -3.5], cutter: [6.5, 7.7, -4.2], jaw: [-6.2, 9.2, -3.9], thigh: [2.9, 16, 0], shin: [2.9, 11.1, 1.7], foot: [2.9, 4.2, 0.2] };
const [HY, HZ] = [AT.thigh[1] - AT.shin[1], AT.shin[2] - AT.thigh[2]], [SY, SZ] = [AT.shin[1] - AT.foot[1], AT.shin[2] - AT.foot[2]], L1 = hypot(HY, HZ), L2 = hypot(SY, SZ);
AT.rest = { arm: 10, fore: 17, thigh: atan2(HZ, HY), shin: atan2(SZ, SY) };   // degrees, degrees, radians, radians
/** Its step in the world, in these units a second at its scale of 5: vanilla's 4.317 and 5.612 blocks a second times its walk_pace of 1.5 (size_class/colossus.json). */
const PACE = 1.5 * 16 / 5, WALK = 4.317 * PACE, RUN = 5.612 * PACE;
/** Small, as it tips the whole body, its big feet too, also on foot. The flying poses carry the rest. */
const LEAN = { pitch: 4, roll: 6, reference_speed: 0.4 };
const POSES = { idle: "idle", idle_long: "idle_long", thrust: "fly", back: "fly_back", strafe_left: "fly_left", strafe_right: "fly_right", walk: "walk", run: "run" };
const clamp = (v, a, b) => max(a, min(b, v)), mix = (a, b, k) => a + (b - a) * k, ease = q => { q = clamp(q, 0, 1); return q * q * (3 - 2 * q); }, frac = v => v - floor(v);
/** Goes through [[t, v], ...] over a loop of L, easing between them and resting on equal neighbours. */
const track = (L, ...pts) => t => { t = frac(t / L) * L; const p = [...pts, [pts[0][0] + L, pts[0][1]]]; let i = 0; while (i < p.length - 2 && t >= p[i + 1][0]) i++; return mix(p[i][1], p[i + 1][1], ease((t - p[i][0]) / (p[i + 1][0] - p[i][0]))); };
const both = f => { f("l", -1); f("r", 1); };

/** The pelvis's place with its pose, which is all the legs hang on. */
const hips = P => { const q = P.pelvis || {}, M = turn(AT.pelvis, q.r || [0, 0, 0]); (q.m || [0, 0, 0]).forEach((v, i) => M[i * 4 + 3] += v); return M; };
const inv = m => { const r = [m[0], m[4], m[8], 0, m[1], m[5], m[9], 0, m[2], m[6], m[10], 0]; for (let i = 0; i < 3; i++) r[i * 4 + 3] = -(r[i * 4] * m[3] + r[i * 4 + 1] * m[7] + r[i * 4 + 2] * m[11]); return r; };
const angles = m => [atan2(m[9], m[10]) / D, Math.asin(clamp(-m[8], -1, 1)) / D, atan2(m[4], m[0]) / D];
/** Bends leg n, its knee back, so that its ankle is at `ankle` and its foot is turned by `foot` degrees in the body's space. Gives back how far it is stretched (1: straight). */
function reach(P, n, ankle, foot) {
  const s = n === "l" ? -1 : 1, M = hips(P), q = put(inv(M), ankle).map((v, i) => v - AT.thigh[i] * (i ? 1 : s)), z = atan2(q[0], -q[1]), h = hypot(q[0], q[1]), full = hypot(h, q[2]), d = min(full, (L1 + L2) * 0.9995), a = atan2(-q[2], h);
  const t = a - acos(clamp((L1 * L1 + d * d - L2 * L2) / (2 * L1 * d), -1, 1)), u = a + acos(clamp((L2 * L2 + d * d - L1 * L1) / (2 * L2 * d), -1, 1));
  const tr = t + AT.rest.thigh, sr = u - AT.rest.shin - tr; P["thigh_" + n] = { r: [tr / D, 0, z / D] }; P["shin_" + n] = { r: [sr / D, 0, 0] };
  const at0 = mul(mul(M, turn([0, 0, 0], P["thigh_" + n].r)), turn([0, 0, 0], P["shin_" + n].r)); at0[3] = at0[7] = at0[11] = 0; P["foot_" + n] = { r: angles(mul(inv(at0), turn([0, 0, 0], foot))) };
  return full / (L1 + L2);
}
/** Both feet flat where they stand, a little turned out. */
const stand = P => both((n, s) => reach(P, n, [s * 3.1, AT.foot[1], AT.foot[2] + s * 0.4], [0, -s * 5, 0]));

/** One foot's way over the ground: on it for `tc` of `C` seconds at `v`, on its heel for `heel`, on its toe for the last `toe`. t = 0: the heel strikes. */
function step(G, t) {
  const { C, tc, v, z0, heel, toe, strike, push, lift } = G, [, Y, Z] = AT.foot, HEEL = 3.3, TOE = -4.7;
  const on = t => { // on the ground: the point it stands on goes back at v
    const flat = z0 + v * t; let a = 0, z = flat, y = Y;
    const tip = (q, edge) => { a = q; const c = cos(a * D), s = sin(a * D), dz = Z - edge; z = flat - dz + dz * c + Y * s; y = -dz * s + Y * c; };
    if (t < heel) tip(strike * (1 - ease(t / heel)), HEEL); else if (t > tc - toe) tip(-push * ((t - tc + toe) / toe) ** 1.6, TOE);
    return [z, y, a];
  };
  if (t <= tc) return on(t);
  const e = 0.004, T = C - tc, q = (t - tc) / T, A = on(tc), B = on(0), Ad = on(tc - e).map((w, i) => (A[i] - w) / e * T), Bd = on(e).map((w, i) => (w - B[i]) / e * T), h = [2 * q ** 3 - 3 * q * q + 1, q ** 3 - 2 * q * q + q, 3 * q * q - 2 * q ** 3, q ** 3 - q * q];
  const r = [0, 1, 2].map(i => h[0] * A[i] + h[1] * clamp(Ad[i], -14, 14) + h[2] * B[i] + h[3] * clamp(Bd[i], -14, 14)); r[1] += lift * sin(Math.PI * q) ** 2; return r;
}

const flames = (P, k, t, L) => both((n, s) => { const w = 1 + 0.16 * sin(TAU * L * 6 * t / L + s) + 0.1 * sin(TAU * L * 9 * t / L + s * 2); P["fx_flame_sole_" + n] = { s: k ? [0.9, 0.9 * k * w, 0.9] : [0, 0, 0] }; });
/** The grab's two shells: 0 as built, 1 wide open. */
const jaws = (P, k) => { P.jaw_f = { r: [26 * k, 0, 0] }; P.jaw_b = { r: [-26 * k, 0, 0] }; };

function idle() {
  const L = 12, slew = track(L, [0, 0], [2, 0], [4, 7], [6, 7], [8.5, -6], [10.5, -6]);
  return { L, at(t) {
    const w = (n, ph = 0) => sin(TAU * (n * t / L + ph)), P = {}, b = w(3), late = w(3, -0.12);
    P.pelvis = { r: [0, 0, 0.4 * w(1)], m: [0.2 * w(1), -0.35 - 0.1 * b, 0] }; stand(P);
    P.chest = { r: [0.4 * late, slew(t), 0] }; P.cab = { r: [-0.8 * late, 0, 0] }; P.backpack = { r: [0, 0, 0] };
    both((n, s) => { P["arm_" + n] = { r: [2 + 1.2 * w(3, -0.2 + s * 0.05), 0, s * 2] }; P["fore_" + n] = { r: [5 + 1.5 * w(3, -0.3 + s * 0.05), 0, 0] }; P["hand_" + n] = { r: [-3 + 1.2 * w(3, -0.4), 0, 0] }; });
    P.cutter = { r: [0, 0, 0] }; jaws(P, 0.12 + 0.08 * late); flames(P, 0, t, L); return P;
  } };
}
/** The long one, now and then: slews to look either way, runs its cutter up and lets it stop, opens and shuts its grab twice, sinks and stands up. */
function idleLong() {
  const L = 20, slew = track(L, [0, 0], [0.8, 0], [3, 24], [6.5, 24], [9.5, -24], [14, -24], [16.5, 0]), nod = track(L, [0, 0], [3, 0], [3.8, 5], [5.6, 5], [6.6, 0], [9.5, 0], [10.3, -5], [12.4, -5], [13.6, 0]);
  const cut = track(L, [0, 0], [3.2, 0], [4, 1], [6, 1], [7, 0]), grab = track(L, [0, 0], [9.6, 0], [10.2, 1], [10.8, 0], [11.4, 0], [12, 1], [12.6, 0]), sink = track(L, [0, 0], [15.6, 0], [16.8, 1], [17.4, 1], [18.8, 0]);
  const spin = track(L, [0, 0], [3.2, 0], [7, 1080]);
  return { L, step: 0.2, at(t) {
    const w = (n, ph = 0) => sin(TAU * (n * t / L + ph)), P = {}, u = cut(t), g = track(L, [0, 0], [9, 0], [10, 1], [12.6, 1], [13.8, 0])(t);
    P.pelvis = { r: [-1.5 * sink(t), 0, 0], m: [0, -0.35 - 0.08 * w(5) - 1.3 * sink(t), 0] }; stand(P);
    P.chest = { r: [1.5 * sink(t), slew(t), 0] }; P.cab = { r: [nod(t), 0, 0] }; P.backpack = { r: [0, 0, 0] };
    both((n, s) => { const q = s > 0 ? u : g; P["arm_" + n] = { r: [2 + 1.2 * w(5, -0.2) + 26 * q, 0, s * (1.5 + 3 * q)] }; P["fore_" + n] = { r: [5 + 1.5 * w(5, -0.3) + 32 * q, 0, 0] }; P["hand_" + n] = { r: [-3 - 12 * q, 0, 0] }; });
    P.cutter = { r: [t < 7 ? spin(t) : 1080, 0, 0] }; jaws(P, 0.12 + 0.88 * grab(t)); flames(P, 0, t, L); return P;
  } };
}
/** On foot: it drops onto each foot and climbs over it, the house swinging against the legs. */
function gait(G) {
  const L = G.C;
  return { L, step: L / 48, at(t) {
    const p = t / L, P = {}, fall = -cos(TAU * (2 * p - G.sink)), late = -cos(TAU * (2 * p - G.sink - 0.16));
    P.pelvis = { r: [-G.tilt, G.twist * cos(TAU * (p - 0.04)), 1.2 * sin(TAU * p)], m: [G.sway * sin(TAU * (p + 0.02)), G.low + G.bob * fall, 0] };
    both((n, s) => { const u = frac(p + (s > 0 ? 0 : 0.5)) * L, [z, y, a] = step(G, u), q = reach(P, n, [s * 2.9, y, z], [a, 0, 0]); if (u <= G.tc) G.stretch = max(G.stretch || 0, q); });
    P.chest = { r: [G.tilt * 0.4 - 1.2 * late, -2.2 * G.twist * cos(TAU * (p - 0.08)), -1.1 * sin(TAU * p)] }; P.cab = { r: [1.4 * late, 0, 0] }; P.backpack = { r: [0.6 * late, 0, 0] };
    both((n, s) => { const a = -s * cos(TAU * (p - 0.05)); P["arm_" + n] = { r: [G.carry + G.arm * a, 0, s * ((s < 0 ? 7 : 4) + 0.8 * late)] }; P["fore_" + n] = { r: [G.elbow + G.arm * 0.5 * -s * cos(TAU * (p - 0.13)), 0, 0] }; P["hand_" + n] = { r: [-G.elbow * 0.4 + 2 * late, 0, 0] }; });
    P.cutter = { r: [0, 0, 0] }; jaws(P, 0.12 + 0.05 * late); flames(P, 0, t, L); return P;
  } };
}
const WALKING = { C: 0.92, tc: 0.5, v: WALK, z0: -4.9, heel: 0.08, toe: 0.17, strike: 7, push: 22, lift: 1.3, low: -1.5, bob: 0.35, sink: 0.12, tilt: 3, twist: 4, sway: 0.5, arm: 11, carry: 3, elbow: 10 };
const RUNNING = { C: 0.78, tc: 0.4, v: RUN, z0: -5, heel: 0.05, toe: 0.16, strike: 7, push: 28, lift: 2, low: -1.7, bob: 0.5, sink: 0.13, tilt: 7, twist: 5, sway: 0.4, arm: 17, carry: 5, elbow: 24 };
/** In flight: how the body is laid and how each limb is held, all breathing a little. arm: [boom, out, stick, hand], leg: [thigh, out, shin, foot], left then right. */
const flying = ({ body, chest, cab, arms, legs, burn, grab }) => {
  const L = 4;
  return { L, step: 0.1, at(t) {
    const w = (n, ph = 0) => sin(TAU * (n * t / L + ph)), P = {}, add = (r, ...q) => r.map((v, i) => v + (q[i] || 0));
    P.pelvis = { r: add(body, 0.8 * w(1), 0, 0.8 * w(1, 0.1)), m: [0, 1.2 + 0.35 * w(1, -0.1), 0] }; P.chest = { r: add(chest, 0.7 * w(1, -0.12), 0.8 * w(1, 0.1)) }; P.cab = { r: add(cab, -0.8 * w(1, -0.15)) }; P.backpack = { r: [0, 0, 0] };
    both((n, s) => { const i = s < 0 ? 0 : 1, [a, o, f, h] = arms[i], [th, lo, sh, ft] = legs[i], q = s * 0.1;
      P["arm_" + n] = { r: [a + 1.5 * w(1, q), 0, s * (o + 0.6 * w(2))] }; P["fore_" + n] = { r: [f + 1.8 * w(1, q - 0.15), 0, 0] }; P["hand_" + n] = { r: [h + 1.5 * w(1, q - 0.25), 0, 0] };
      P["thigh_" + n] = { r: [th + 1.5 * w(1, q), 0, s * lo] }; P["shin_" + n] = { r: [sh + 2 * w(1, q - 0.12), 0, 0] }; P["foot_" + n] = { r: [ft + 2 * w(1, q - 0.2), 0, 0] }; });
    P.cutter = { r: [0, 0, 0] }; jaws(P, grab); flames(P, burn, t, L); return P;
  } };
};
const LEFT = { body: [-5, 0, 9], chest: [2, 6, 2], cab: [3, 4, -4], arms: [[14, 20, 20, -8], [-4, 4, 14, -4]], legs: [[-6, 2, 22, -12], [-10, 9, 14, -14]], burn: 1, grab: 0.3 };
/** The other way: its arms keep their own tools, so only the pose is turned about. */
const mirror = ([a, b]) => [b, a], RIGHT = { ...LEFT, body: [-5, 0, -9], chest: [2, -6, -2], cab: [3, -4, 4], arms: mirror(LEFT.arms), legs: mirror(LEFT.legs), grab: 0.12 };
const MOVES = {
  idle: idle(), idle_long: idleLong(), walk: gait(WALKING), run: gait(RUNNING),
  fly: flying({ body: [-17, 0, 0], chest: [-2, 0, 0], cab: [9, 0, 0], arms: [[-12, 5, 18, -6], [-8, 5, 22, -8]], legs: [[-10, 3, 6, -16], [-3, 3, 20, -20]], burn: 1, grab: 0.05 }),
  fly_back: flying({ body: [9, 0, 0], chest: [-3, 0, 0], cab: [-4, 0, 0], arms: [[22, 7, 26, -10], [18, 7, 32, -12]], legs: [[14, 4, 18, -8], [8, 4, 26, -10]], burn: 0.7, grab: 0.4 }),
  fly_left: flying(LEFT), fly_right: flying(RIGHT),
  /** The tool arm alone, over whatever the body does: drawn back, driven home with the cutter running, ground in, drawn back. */
  swing: (() => { const L = 1, out = track(L, [0, 0], [0.1, -0.1], [0.32, 1.04], [0.42, 1], [0.68, 1], [0.9, 0]); return { L, step: 1 / 32, only: ["arm_r", "fore_r", "hand_r", "cutter"], at(t) { const k = out(t), z = t > 0.3 && t < 0.72 ? sin(t * 88) * ease((t - 0.3) / 0.05) * ease((0.72 - t) / 0.05) : 0;
    return { arm_r: { r: [4 + 44 * k + 0.6 * z, 0, 3 - 2 * k] }, fore_r: { r: [44 - 22 * k + 0.8 * z, 0, 0] }, hand_r: { r: [-8 - 10 * k + z, 0, 0] }, cutter: { r: [720 * t, 0, 0] } }; } }; })(),
};
/** Keys: a channel that never leaves its rest is left out, unless it is what the move is about. */
const ANIM = Object.fromEntries(Object.entries(MOVES).map(([name, { L, step = 0.25, at }]) => {
  const N = Math.max(1, Math.round(L / step)), bones = {}, r3 = v => Math.round(v * 1e3) / 1e3 + 0;
  for (let i = 0; i <= N; i++) { const P = at(i === N && name !== "swing" && name !== "idle_long" ? 0 : L * i / N); for (const b in P) for (const [k, ch] of [["r", "rot"], ["m", "move"], ["s", "scale"]]) if (P[b][k]) { (bones[b] = bones[b] || {})[ch] = bones[b][ch] || {}; bones[b][ch][Math.round(L * i / N * 1e5) / 1e5] = P[b][k].map(r3); } }
  return [name, { length: L, bones }];
}));
module.exports = { AT, ANIM, LEAN, POSES, WALK, RUN, WALKING, RUNNING };
