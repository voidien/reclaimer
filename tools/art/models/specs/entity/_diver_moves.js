// The Diver's moves. A heavy suit on short legs: it waddles, its boots plant and roll, its helmet turns in clockwork stops, its tanks and its air line
// follow late. Written in the page's units (_diver_page.js); degrees are about x (a hanging limb forward, a standing thing back), y (to its left), z.
// Boots are placed, not swung: feet() says where each boot stands on the ground, and the leg is worked out from that, so a planted boot stays planted.
const { turn, mul, put } = require("../../kit/geom.js");
const PI2 = 2 * Math.PI, D = 180 / Math.PI, { sin, cos, abs, min, max, floor, exp, hypot } = Math;
/** Blocks a second the Diver walks and runs: a player's (vanilla's) times the size class's `walk_pace` (`size_class/diver.json`). Change both together. */
const PACE = 0.7, WALK = 4.317 * PACE, RUN = 5.612 * PACE;
const mix = (a, b, k) => a + (b - a) * k, sm = k => { k = min(1, max(0, k)); return k * k * (3 - 2 * k); }, mod1 = v => v - floor(v), r3 = v => Math.round(v * 1e3) / 1e3 + 0;
/** A bump: 0 outside a..d, 1 between b and c. */
const hold = (t, a, b, c, d) => sm((t - a) / (b - a)) * (1 - sm((t - c) / (d - c)));
/** Clockwork: goes from stop to stop, [[time, value], ...]; each move takes `snap` seconds, runs a little past its stop and settles. */
const stops = (list, snap = 0.22) => t => { let v = list[0][1]; for (let i = 1; i < list.length; i++) { const [at, to] = list[i], q = t - at; if (q <= 0) break; const from = v; v = q < snap ? mix(from, to, sm(q / snap) * 1.12) : to + (to - from) * 0.12 * exp(-(q - snap) * 9) * cos((q - snap) * 22); } return v; };

const HIP = s => [s * 3, 8, 0], KNEE = s => [s * 3.7, 5, 0], ANKLE = s => [s * 3.7, 2.6, 0], MID = [0, 9, 0];
const rotOf = M => [Math.atan2(M[9], M[10]) * D, -Math.asin(max(-1, min(1, M[8]))) * D, Math.atan2(M[4], M[0]) * D];
/** The leg that puts the ankle at `at` with the boot turned by `rot` in the world: { thigh, shin, foot } and how far it falls short. */
function leg(B, s, at, rot, yaw = 0) {
  let q = [10, s * 2, -25]; const place = q => { const T = mul(B, turn(HIP(s), [q[0], yaw, q[1]])), S = mul(T, turn(KNEE(s), [q[2], 0, 0])); return { S, p: put(S, ANKLE(s)) }; };
  const miss = q => { const p = place(q).p; return [...p.map((v, i) => v - at[i]), max(0, q[2] + 2) * 0.3]; };
  for (let n = 0; n < 60; n++) { // damped least squares
    const e = miss(q), J = q.map((_, j) => { const p = q.slice(); p[j] += 0.01; return miss(p).map((v, i) => (v - e[i]) / 0.01); }), A = [0, 1, 2].map(i => [0, 1, 2].map(j => J[i].reduce((t, v, k) => t + v * J[j][k], 0) + (i === j ? 1e-6 : 0))), g = J.map(c => -c.reduce((t, v, k) => t + v * e[k], 0));
    const det = M => M[0][0] * (M[1][1] * M[2][2] - M[1][2] * M[2][1]) - M[0][1] * (M[1][0] * M[2][2] - M[1][2] * M[2][0]) + M[0][2] * (M[1][0] * M[2][1] - M[1][1] * M[2][0]), d = det(A); if (abs(d) < 1e-14) break;
    q = q.map((v, j) => v + max(-15, min(15, det(A.map((r, i) => r.map((w, k) => k === j ? g[i] : w))) / d))); q[2] = max(-150, min(0, q[2])); }
  const { S, p } = place(q), R = turn([0, 0, 0], rot), t = [0, 1, 2].map(i => [0, 1, 2].map(j => S[j * 4 + i])), M = [];
  for (let i = 0; i < 3; i++) for (let j = 0; j < 4; j++) M.push(j === 3 ? 0 : t[i][0] * R[j] + t[i][1] * R[4 + j] + t[i][2] * R[8 + j]);
  return { thigh: [q[0], yaw, q[1]], shin: [q[2], 0, 0], foot: rotOf(M), short: hypot(...p.map((v, i) => v - at[i])) };
}
/** Boots standing still, a little apart and turned out. */
const STAND = s => ({ at: [s * 3.9, 2.6, 0], rot: [0, -s * 7, 0] });
/** A pose with its boots set: P = { body: { r, m }, feet: s => ({ at, rot }), bone: { r, m } }. Short: how far a planted boot is from where it must be. */
function stand(P) {
  const b = P.body || {}, B = turn(MID, b.r || [0, 0, 0]); (b.m || [0, 0, 0]).forEach((v, i) => { B[i * 4 + 3] += v; }); P.short = 0;
  for (const [n, s] of [["l", -1], ["r", 1]]) { const f = P.feet(s), g = leg(B, s, f.at, f.rot, f.rot[1] - (b.r ? b.r[1] : 0)); P["thigh_" + n] = { r: g.thigh }; P["shin_" + n] = { r: g.shin }; P["foot_" + n] = { r: g.foot }; if (f.down) P.short = max(P.short, g.short); }
  delete P.feet; return P;
}
// a boot's heel and toe, from its ankle
const HEEL = [0, -2.6, 2.4], TOE = [0, -2.5, -5.2];
const rolled = (z, pitch, on) => { const q = pitch / D; return [on[1] * -1 * cos(q) + on[2] * sin(q) + on[1] + 2.6, z + on[2] - (on[1] * sin(q) + on[2] * cos(q))]; };
/** A gait: T seconds a stride, `down` the share of it a boot is on the ground. The ground goes by at `speed` blocks a second, and a boot on it goes with it. */
function gait({ T, down, speed, heel, toe, lift, back, wide, out }) {
  const v = speed * 16 / 0.62 * T, z0 = -v * down / 2 + back;
  const flat = f => { const s = f / down, z = z0 + v * f; if (s < 0.16) { const p = heel * (1 - s / 0.16), [y, zz] = rolled(z, p, HEEL); return [y, zz, p]; } if (s < 0.46) return [2.6, z, 0]; const p = -toe * Math.pow((s - 0.46) / 0.54, 1.4), [y, zz] = rolled(z, p, TOE); return [y, zz, p]; };
  const A = flat(down), B = flat(0);
  return (p, s) => { const f = mod1(p + (s < 0 ? 0 : 0.5)); let y, z, a; if (f <= down) [y, z, a] = flat(f); else { const k = (f - down) / (1 - down), g = v * (1 - down), h = [2 * k ** 3 - 3 * k * k + 1, k ** 3 - 2 * k * k + k, 3 * k * k - 2 * k ** 3, k ** 3 - k * k]; z = h[0] * A[1] + h[1] * g * 0.7 + h[2] * B[1] + h[3] * g; y = mix(A[0], B[0], sm(k)) + lift * sin(Math.PI * Math.pow(k, 0.8)); a = mix(A[2], B[2], sm(k * 1.25)); }
    return { at: [s * wide, y, z], rot: [a, -s * out, 0], down: f <= down }; };
}
const at = r => ({ r }), at0 = (r, m) => ({ r, m });
/** Arms at rest beside the barrel. The salvaged left hand is a pincer, turned to face the leg. */
const ARMS = tier => ({ arm_l: [0, 0, -22], arm_r: [6, 0, 22], fore_l: [10, 0, 10], fore_r: [16, 0, -10], hand_l: [0, tier === 1 ? 65 : 0, 0], hand_r: [0, 0, 0] });
const arms = (tier, add) => { const o = {}, base = ARMS(tier); for (const k in base) o[k] = at(base[k].map((v, i) => v + (add[k] ? add[k][i] : 0))); return o; };

// ---- the air line's shape at rest, and streaming out behind
const LINE = [[3.6, 15.8, 5.2], [4.2, 18.4, 7.6], [5.2, 19, 10.4], [6.4, 17, 12.2], [7.2, 14, 12.2], [7.5, 11, 11.6], [7.4, 8.8, 12.8], [7, 9, 15.2], [6.5, 11.2, 16]];
const UP = LINE.slice(1).map((c, i) => Math.atan2(c[1] - LINE[i][1], c[2] - LINE[i][2]) * D);
/** Turns that lay the line along the wind: k 0 hangs, 1 streams straight back. */
const stream = k => { let last = 0; return UP.map((u, i) => { const a = i ? (u + 22 - i * 2) * 0.92 * k : 0, r = a - last; last = a; return r; }); };
/** What hangs on the body follows it late: each length of the line does what the back did a moment before the one above it. drive(t): { x, z } degrees the back is thrown by. */
function trail(P, t, drive, { k = 0, wave = 2.5, lag = 0.05, L, n = 1 }) {
  const S = stream(k), now = drive(t); let px = now.x, pz = now.z;
  for (let i = 0; i < 8; i++) { const d = drive(t - (i + 1) * lag), w = 1 - i * 0.07, x = d.x * w, z = d.z * w, f = PI2 * n / L; P["line" + i] = at([S[i] + (x - px) + sin(t * f - i * 0.6) * wave, 0, (z - pz) + sin(t * f + 1 - i * 0.5) * wave * 0.7]); px = x; pz = z; }
  const late = drive(t - 0.07); for (const [b, s] of [["tank_l", -1], ["tank_r", 1]]) { const o = P[b] ? P[b].r : [0, 0, 0]; P[b] = at0([o[0] + (late.x - now.x) * 0.45, 0, o[2] + (late.z - now.z) * 0.45 + s * max(0, abs(late.x - now.x) * 0.1)], P[b] && P[b].m); }
  return P;
}

// ---- standing
const breath = t => sin(PI2 * t / 4);
function idlePose(t, tier, L = 8) {
  // the weight goes from one boot to the other and stays there
  const w = stops([[0, -1], [1.2, 1], [5.2, -1]], 0.9)(t), b = breath(t), look = stops([[0, 0], [1.9, 24], [3.6, -16], [4.3, -28], [6.6, 0]])(t);
  const P = { body: { r: [-0.5, 0, -w * 1.6], m: [w * 0.55, -0.35 - b * 0.12, 0.1] }, feet: s => ({ ...STAND(s), down: true }), chest: at([b * 1.3, look * 0.12, w * 0.8]), helm: at([-b * 0.8 + abs(look) * 0.05, look * 0.88, w * 0.6]),
    ...arms(tier, { arm_l: [b * 2.2, 0, -b * 1.6 + w * 1.5], arm_r: [-b * 2.2, 0, b * 1.6 + w * 1.5], fore_l: [b * 1.5, 0, 0], fore_r: [-b * 1.5, 0, 0] }), wheel: at([0, 0, notch(t, L, 8)]) };
  return stand(P);
}
/** The hatch's wheel: n clicks of 45 degrees in L seconds. */
const notch = (t, L, n) => { const T = L / n, i = floor(t / T + 1e-9), q = t - i * T; return 45 * (i + (q < T * 0.5 ? 0 : sm((q - T * 0.5) / 0.12) * 1.15 - 0.15 * sm((q - T * 0.5 - 0.12) / 0.1))); };
const idleDrive = (tier, f = idlePose) => t => { const P = f(((t % 8) + 8) % 8, tier); return { x: P.chest.r[0] * 2, z: P.body.r[2] * 2 + P.chest.r[1] * 0.8 }; };
function idle(tier) { const L = 8; return { L, step: 0.1, pose: t => trail(idlePose(t, tier), t, idleDrive(tier), { L, n: 2, wave: 2.2, lag: 0.09 }) }; }

/** Now and then: it knocks twice on its own side window, looks over its shoulder at the hatch, and stamps a boot to hear what it stands on. */
function idleLong(tier) {
  const L = 10, pose = t => {
    const knock = hold(t, 0.5, 1.15, 2.3, 2.9), tap = max(0, 1 - abs(t - 1.5) / 0.13) + max(0, 1 - abs(t - 1.95) / 0.13), over = hold(t, 3.4, 3.9, 5.6, 6.1), stamp = hold(t, 7, 7.25, 7.4, 7.5) + hold(t, 7.75, 8, 8.15, 8.25), lean = hold(t, 6.7, 7, 8.5, 9.1);
    const hit = exp(-max(0, t - 7.5) * 9) * (t > 7.5 && t < 8 ? 1 : 0) + exp(-max(0, t - 8.25) * 9) * (t > 8.25 ? 1 : 0), b = breath(t * 0.8), twist = stops([[0, 0], [3.4, 26], [3.95, 48], [5.6, 0]], 0.3)(t);
    const P = { body: { r: [-hit * 2 + lean * -1, over * 7, -lean * 4.5 + b * 0.2], m: [lean * 1.1, -0.35 - b * 0.1 - hit * 0.4 - lean * 0.5, 0.1] },
      feet: s => s < 0 && stamp > 0 ? { at: [-3.9, 2.6 + 2.6 * stamp, -0.9 * stamp], rot: [12 * stamp, 7, 0], down: true } : { ...STAND(s), down: true },
      chest: at([b + knock * 2 - hit * 2, twist * 0.42, lean * 2]), helm: at([-knock * 2 - lean * 9 - hit * 4, twist * 0.95 + knock * 8, lean * 2 + over * -4 - knock * 5 + tap * 3.5]),
      ...arms(tier, { arm_r: [knock * -8 - b * 2, 0, knock * 50 + over * 8 + b * 1.4], fore_r: [knock * -14, knock * -8, knock * 80 + tap * 22], hand_r: [0, 0, knock * 40], arm_l: [b * 2 - over * 24, 0, -b * 1.4 - lean * 14 - over * 6], fore_l: [lean * 10, 0, 0] }),
      wheel: at([0, 0, notch(t, L, 8)]) };
    return stand(P);
  }, drive = t => { const P = pose(((t % L) + L) % L); return { x: P.chest.r[0] * 2 + P.body.r[0] * 2, z: P.body.r[2] * 2 + P.chest.r[1] * 0.8 }; };
  return { L, step: 0.05, pose: t => trail(pose(t), t, drive, { L, n: 3, wave: 2, lag: 0.08 }) };
}

// ---- on its legs
function walking(tier, g, w, strides) {
  const L = g.T * strides, foot = gait(g), mid = g.down / 2;
  const pose = t => {
    const p = t / g.T, side = cos(PI2 * (p - mid)), split = cos(PI2 * (p + 0.07)), late = cos(PI2 * (p - 0.02)), bob = cos(2 * PI2 * (p - w.low)), jolt = cos(2 * PI2 * (p - w.low - 0.07)), slow = sin(PI2 * p / strides);
    const P = { body: { r: [w.lean + bob * w.nod, -split * w.yaw, side * w.roll], m: [-side * w.sway, -w.sink - bob * w.bob, w.z || 0] }, feet: s => foot(p, s),
      chest: at([-jolt * w.nod * 0.8 + w.chest, split * w.yaw * 1.5, side * w.roll * -0.35]), helm: at([w.look + jolt * w.nod * 1.3, -split * w.yaw * 0.5 + slow * 5, side * w.roll * -0.8]),
      ...arms(tier, { arm_l: [-late * w.arm + w.reach, 0, -w.open - max(0, side) * 5], arm_r: [late * w.arm + w.reach, 0, w.open + max(0, -side) * 5], fore_l: [w.bend - late * w.arm * 0.4, 0, 0], fore_r: [w.bend + late * w.arm * 0.4, 0, 0], hand_l: [-late * 8, 0, 0], hand_r: [late * 8, 0, 0] }) };
    P.wheel = at([0, 0, bob * 4]);
    return stand(P);
  };
  const drive = t => { const p = t / g.T; return { x: cos(2 * PI2 * (p - w.low)) * w.hose, z: cos(PI2 * (p - mid)) * w.roll * 1.6 }; };
  return { L, step: g.T / 20, gait: g, foot, pose: t => trail(pose(t), t, drive, { L, k: w.wind, wave: 3, lag: g.T * 0.13, n: 1 }) };
}
const walk = tier => walking(tier, { T: 0.42, down: 0.38, speed: WALK, heel: 20, toe: 48, lift: 1.7, back: 1.7, wide: 3.5, out: 9 },
  { low: 0.12, lean: -4, chest: 0, nod: 1.8, look: 3, roll: 9, sway: 1.4, yaw: 9, sink: 0.75, bob: 0.4, arm: 24, reach: 4, bend: 14, open: 7, hose: 5, wind: 0.12 }, 4);
const run = tier => walking(tier, { T: 0.36, down: 0.33, speed: RUN, heel: 14, toe: 54, lift: 2.4, back: 2.2, wide: 3.2, out: 6 },
  { low: 0.12, lean: -10, chest: -3, nod: 2.4, look: 10, roll: 8, sway: 1.1, yaw: 13, sink: 0.8, bob: 0.65, arm: 40, reach: 8, bend: 34, open: 9, hose: 8, wind: 0.42 }, 4);

// ---- in flight, in a wind from the way it goes
/** A pose in flight, legs hung free: { body, chest, helm, arms, legs: { thigh_l, ... } }. */
const flying = (tier, L, f, wind) => { const pose = t => { const q = f(t), P = { body: q.body, chest: at(q.chest || [0, 0, 0]), helm: { r: q.helm, m: q.fore || [0, 0, 0] }, ...q.arms, wheel: at([0, 0, q.wheel || 0]) }; for (const k in q.legs) P[k] = at(q.legs[k]); for (const k of ["tank_l", "tank_r"]) P[k] = at(q[k] || [0, 0, 0]); return P; };
  return { L, step: wind.step || 0.1, pose: t => trail(pose(t), t, wind.drive, { L, ...wind }) }; };
/** The page's own flight: tipped forward, one arm out ahead, legs kicking slowly, the air line streaming. */
function thrust(tier) {
  const L = 8, s = (n, ph = 0) => t => sin(PI2 * n * t / L + ph), a = s(1), b = s(2), c = s(2, 0.8), d = s(3);
  return flying(tier, L, t => ({
    body: { r: [-28 + a(t) * 4, 0, 7 + c(t) * 6], m: [0, 6 + b(t) * 0.8, 0] }, helm: [20, a(t) * 8, 0], fore: [0, 0.5, -1.5],
    arms: { arm_l: at([20 + b(t) * 8, 0, -98 + c(t) * 8]), arm_r: at([40 + a(t) * 6, 0, 46]), fore_l: at([16, 0, -14]), fore_r: at([14, 0, -26]), hand_l: at([0, tier === 1 ? 65 : 0, s(2, 0)(t) * 14]), hand_r: at([34, -48, 0]) },
    legs: { thigh_l: [46 + b(t) * 10, 0, -20], thigh_r: [10 - b(t) * 10, 0, 22], shin_l: [-52 + s(2, -0.7)(t) * 9, 0, 0], shin_r: [-24 - s(2, -0.7)(t) * 9, 0, 0], foot_l: [-14, 0, 0], foot_r: [-26, 0, 0] },
    tank_l: [-6 + b(t) * 2.5, 0, -9 - d(t) * 2], tank_r: [-6 + c(t) * 2.5, 0, 9 + d(t) * 2], wheel: 0,
  }), { k: 1, wave: 9, n: 5, lag: 0.1, drive: t => ({ x: a(t) * 4, z: c(t) * 6 }) });
}
/** Backing off: it sits back into its tanks, boots and mitts out in front, looking where it came from. */
function back(tier) {
  const L = 4, s = (n, ph = 0) => t => sin(PI2 * n * t / L + ph), a = s(1), b = s(1, 1.2);
  return flying(tier, L, t => ({
    body: { r: [15 + a(t) * 2.5, 0, b(t) * 3], m: [0, 4 + b(t) * 0.7, 0] }, chest: [3, 0, 0], helm: [-7 - a(t) * 1.5, b(t) * 6, 0], fore: [0, -0.5, 0.4],
    arms: arms(tier, { arm_l: [44 + a(t) * 5, 0, -16 + b(t) * 3], arm_r: [38 - a(t) * 5, 0, 16 + b(t) * 3], fore_l: [18, 0, 0], fore_r: [12, 0, 0] }),
    legs: { thigh_l: [44 + a(t) * 7, 0, -9], thigh_r: [34 - a(t) * 7, 0, 9], shin_l: [-38 - b(t) * 7, 0, 0], shin_r: [-46 + b(t) * 7, 0, 0], foot_l: [14, 0, 0], foot_r: [10, 0, 0] },
    tank_l: [5, 0, -7], tank_r: [5, 0, 7], wheel: 0,
  }), { k: -0.1, wave: 5, n: 2, lag: 0.09, step: 0.1, drive: t => ({ x: -12 + a(t) * 5, z: b(t) * 5 }) });
}
/** Sideways, to = -1 its left, 1 its right: it banks that way, the near mitt out as a feeler, boots and air line left behind. */
function strafe(to) {
  return tier => {
    const L = 4, s = (n, ph = 0) => t => sin(PI2 * n * t / L + ph), a = s(1), b = s(1, 1.1), near = to < 0 ? "l" : "r", far = to < 0 ? "r" : "l";
    return flying(tier, L, t => ({
      body: { r: [-6 + a(t) * 2, -to * 8, -to * (17 + b(t) * 3)], m: [to * 0.8, 4 + a(t) * 0.7, 0] }, chest: [0, -to * 4, -to * 3], helm: [3, -to * (12 + a(t) * 4), to * 10],
      arms: arms(tier, { ["arm_" + near]: [12 + a(t) * 5, 0, to * (42 + b(t) * 6)], ["fore_" + near]: [8, 0, to * 12], ["arm_" + far]: [20 - a(t) * 5, 0, to * 2], ["fore_" + far]: [30, 0, 0] }),
      legs: { ["thigh_" + near]: [18 + a(t) * 7, 0, -to * 4], ["thigh_" + far]: [4 - a(t) * 7, 0, -to * 30], ["shin_" + near]: [-34 - b(t) * 6, 0, 0], ["shin_" + far]: [-20 + b(t) * 6, 0, -to * 4], ["foot_" + near]: [-10, 0, 0], ["foot_" + far]: [-18, 0, -to * 6] },
      tank_l: [-4, 0, -to * 9 - 4], tank_r: [-4, 0, -to * 9 + 4], wheel: 0,
    }), { k: 0.35, wave: 6, n: 2, lag: 0.09, drive: t => ({ x: a(t) * 3, z: to * (-14 + b(t) * 6) }) });
  };
}
/** Stopping, in the void or onto a deck: boots down in front at the height of the ground, knees giving, mitts out, the line whipping past. */
function brake(tier) {
  const L = 1.2, s = (n, ph = 0) => t => sin(PI2 * n * t / L + ph), a = s(1), j = s(4);
  const pose = t => stand({ body: { r: [10 + a(t) * 1.5, 0, 0], m: [0, -1.8 + a(t) * 0.2, 0.9] }, feet: q => ({ at: [q * 4.6, 2.6, -2.4], rot: [0, -q * 12, 0], down: true }), chest: at([-14 - a(t) * 2 + j(t) * 0.5, 0, 0]), helm: at([6 - a(t) * 1.5 - j(t) * 0.8, 0, 0]),
    ...arms(tier, { arm_l: [34 + a(t) * 4, 0, -34 - j(t)], arm_r: [28 + a(t) * 4, 0, 34 + j(t)], fore_l: [22, 0, 4], fore_r: [18, 0, -4], hand_l: [-20, 0, 0], hand_r: [-20, 0, 0] }), tank_l: at([6, 0, -3]), tank_r: at([6, 0, 3]), wheel: at([0, 0, 0]) });
  return { L, step: 0.05, pose: t => trail(pose(t), t, t => ({ x: 4 + a(t) * 6, z: j(t) }), { L, k: 0, wave: 5, n: 1, lag: 0.06 }) };
}
/** Out of power: it hangs in its own suit, chin on the collar; now and then the wheel slips a tooth back. */
function lowPower(tier) {
  const L = 8, a = t => sin(PI2 * t / L), b = t => sin(PI2 * t / L + 1), slip = t => 10 * hold(t, 5, 5.08, 5.1, 7.6);
  const pose = t => stand({ body: { r: [-7 + a(t) * 0.7, 0, 2.5 + b(t) * 0.8], m: [-0.4, -1.5 + a(t) * 0.12, 0.6] }, feet: q => ({ ...STAND(q), down: true }), chest: at([-8 + a(t), 0, 2]), helm: { r: [-9 + b(t) * 1.4, 7, 4 + a(t)], m: [0, -0.7, 0.3] },
    ...arms(tier, { arm_l: [18 + a(t) * 1.5, 0, 8], arm_r: [12 + b(t) * 1.5, 0, -6], fore_l: [tier === 1 ? 34 : -6, 0, -6], fore_r: [-12, 0, 6], hand_l: [6, 0, 0], hand_r: [6, 0, 0] }), wheel: at([0, 0, slip(t)]) });
  return { L, step: 0.1, pose: t => trail(pose(t), t, t => ({ x: a(t) * 2, z: b(t) * 2 }), { L, k: -0.06, wave: 1.2, n: 1, lag: 0.12 }) };
}

/** Working: the mitts drive forward by turns, slow back and hard out, and shake at the end of the stroke. Only the arms: the body goes on with what it does. */
function swing(tier) {
  const L = 0.8, stroke = q => { q = mod1(q); return q < 0.14 ? sm(q / 0.14) : q < 0.42 ? 1 - 0.07 * exp(-(q - 0.14) * 12) * (1 - cos((q - 0.14) * 90)) : 1 - sm((q - 0.42) / 0.5); };
  const arm = (s, k) => { const up = mix(-14, 74, k), el = mix(96, 8, k), grip = tier === 1 && s < 0; return [[up, 0, s * mix(16, 4, k)], [el, 0, -s * 12], [grip ? 90 - up - el : 4 - up - el, grip ? 65 : 0, 0]]; };
  return { L, step: 0.02, pose: t => { const P = {}; for (const [n, s] of [["l", -1], ["r", 1]]) { const [a, f, h] = arm(s, stroke(t / L + (s < 0 ? 0.5 : 0))); P["arm_" + n] = at(a); P["fore_" + n] = at(f); P["hand_" + n] = at(h); } return P; } };
}

/** Seated, in a Helm's chair or an Uplink Seat: it sits forward on the cushion, where a pack behind it is clear of the backrest, the mitts in its lap between
 *  the armrests and the short legs straight out over the edge. Only the helmet and the breath move: a boot swings now and then. */
const SIT = { up: 6.5, on: -9.2, lean: -8 };
function seated(tier) {
  const L = 8, look = stops([[0, 0], [1.6, 14], [3.4, -12], [5.6, 0]]), kick = t => hold(t, 6, 6.3, 6.5, 7);
  const pose = t => { const b = breath(t), y = look(t);
    return { body: at0([SIT.lean, 0, 0], [0, SIT.up, SIT.on]), chest: at([b * 0.5, 0, 0]), helm: at([-b * 0.4 - SIT.lean, y, 0]),
      ...arms(tier, { arm_l: [50 + b, 0, 52], arm_r: [44 - b, 0, -52], fore_l: [14, 0, -10], fore_r: [8, 0, 10], hand_l: [0, 0, 0], hand_r: [0, 0, 0] }),
      thigh_l: at([88 + kick(t) * 4, 5, 0]), thigh_r: at([88, -5, 0]), shin_l: at([-24 + kick(t) * 14, 0, 0]), shin_r: at([-24, 0, 0]), foot_l: at([6, 0, 0]), foot_r: at([6, 0, 0]),
      tank_l: at0([6, 0, 5], [0, 1.4, 0]), tank_r: at0([6, 0, -5], [0, 1.4, 0]), wheel: at([0, 0, 0]) }; };
  // the end of the air line, which hangs out behind, is turned up in front of the backrest
  const line = P => { P.line6.r[0] -= 80; return P; };
  return { L, step: 0.1, pose: t => line(trail(pose(t), t, t => ({ x: breath(t) * 0.6, z: 0 }), { L, k: 0, wave: 1, n: 1, lag: 0.09 })) };
}

/** Turns a set of poses into keys: sampled, then thinned to what a straight line between two keys cannot say. */
function keys(A, F) {
  const N = Math.round(A.L / A.step), T = [...Array(N + 1)].map((_, i) => i * A.L / N), S = T.map((t, i) => A.pose(i === N && !A.open ? 0 : t)), bones = {}, short = max(...S.map(p => p.short || 0));
  if (short > 0.12) throw new Error(`a planted boot is ${short.toFixed(2)} units off its place: a leg does not reach`);
  for (const b of Object.keys(S[0])) for (const [k, name] of [["r", "rot"], ["m", "move"]]) {
    if (!S[0][b] || typeof S[0][b] !== "object" || !S.some(p => p[b][k])) continue;
    const V = S.map(p => (p[b][k] || [0, 0, 0]).map(v => k === "m" ? v * F : v)); if (k === "r") { for (let i = 1; i <= N; i++) V[i] = V[i].map((v, j) => v - 360 * Math.round((v - V[i - 1][j]) / 360)); if (b === "wheel" && A.turn) V[N][2] = V[N - 1][2] + A.turn; }
    if (V.every(v => v.every(q => abs(q) < 1e-3))) continue; const tol = k === "m" ? 0.012 : 0.14, keep = new Set([0, N]);
    const cut = (a, c) => { let far = 0, at = -1; for (let i = a + 1; i < c; i++) { const q = (i - a) / (c - a), e = max(...V[i].map((v, j) => abs(v - mix(V[a][j], V[c][j], q)))); if (e > far) { far = e; at = i; } } if (far > tol) { keep.add(at); cut(a, at); cut(at, c); } }; cut(0, N);
    const out = {}; for (const i of [...keep].sort((x, y) => x - y)) out[r3(T[i])] = V[i].map(r3); (bones[b === "root" ? "body" : b] = bones[b] || {})[name] = out;
  }
  return { length: r3(A.L), bones };
}
const ALL = { idle, idle_long: idleLong, walk, run, thrust, brake, low_power: lowPower, back, strafe_left: strafe(-1), strafe_right: strafe(1), seated, swing_tool_arms: swing };
module.exports = { moves: (src, tier, F) => Object.fromEntries(Object.entries(ALL).map(([n, f]) => [n, keys(f(tier), F)])), ALL, WALK, RUN };
