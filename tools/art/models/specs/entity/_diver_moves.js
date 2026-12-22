// The Diver's moves. A heavy suit on short legs: it waddles, its boots plant and roll, its helmet turns in clockwork stops, its tanks and its air line
// follow late. Written in the page's units (_diver_page.js); degrees are about x (a hanging limb forward, a standing thing back), y (to its left), z.
// Boots are placed, not swung: feet() says where each boot stands on the ground, and the leg is worked out from that, so a planted boot stays planted.
const { turn, mul, put } = require("../../kit/geom.js");
const PI2 = 2 * Math.PI, D = 180 / Math.PI, { sin, cos, abs, min, max, floor, exp, hypot } = Math;
/** Blocks a second of a player's walk and sprint (vanilla's; the size class sets no pace of its own). A size class with a `walk_pace` must have these times it. */
const WALK = 4.317, RUN = 5.612;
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
  return (p, s) => { const f = mod1(p + (s < 0 ? 0 : 0.5)); let y, z, a; if (f <= down) [y, z, a] = flat(f); else { const k = (f - down) / (1 - down), g = v * (1 - down) * 0.45, h = [2 * k ** 3 - 3 * k * k + 1, k ** 3 - 2 * k * k + k, 3 * k * k - 2 * k ** 3, k ** 3 - k * k]; z = h[0] * A[1] + h[1] * g + h[2] * B[1] + h[3] * g; y = mix(A[0], B[0], sm(k)) + lift * sin(Math.PI * Math.pow(k, 0.8)); a = mix(A[2], B[2], sm(k * 1.25)); }
    return { at: [s * wide, y, z], rot: [a, -s * out, 0], down: f <= down }; };
}
const at = r => ({ r });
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
  const late = drive(t - 0.07); for (const [b, s] of [["tank_l", -1], ["tank_r", 1]]) { const o = P[b] ? P[b].r : [0, 0, 0]; P[b] = at([o[0] + (late.x - now.x) * 0.45, 0, o[2] + (late.z - now.z) * 0.45 + s * max(0, abs(late.x - now.x) * 0.1)]); }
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

/** Now and then: it knocks twice on its own glass, looks over its shoulder at the hatch, and stamps a boot to hear what it stands on. */
function idleLong(tier) {
  const L = 10, pose = t => {
    const knock = hold(t, 0.5, 1.15, 2.3, 2.9), tap = max(0, 1 - abs(t - 1.5) / 0.13) + max(0, 1 - abs(t - 1.95) / 0.13), over = hold(t, 3.4, 3.9, 5.6, 6.1), stamp = hold(t, 7, 7.25, 7.4, 7.5) + hold(t, 7.75, 8, 8.15, 8.25), lean = hold(t, 6.7, 7, 8.5, 9.1);
    const hit = exp(-max(0, t - 7.5) * 9) * (t > 7.5 && t < 8 ? 1 : 0) + exp(-max(0, t - 8.25) * 9) * (t > 8.25 ? 1 : 0), b = breath(t * 0.8), twist = stops([[0, 0], [3.4, 26], [3.95, 48], [5.6, 0]], 0.3)(t);
    const P = { body: { r: [-hit * 2 + lean * -1, over * 7, -lean * 4.5 + b * 0.2], m: [lean * 1.1, -0.35 - b * 0.1 - hit * 0.4 - lean * 0.5, 0.1] },
      feet: s => s < 0 && stamp > 0 ? { at: [-3.9, 2.6 + 2.6 * stamp, -0.9 * stamp], rot: [12 * stamp, 7, 0], down: true } : { ...STAND(s), down: true },
      chest: at([b + knock * 2 - hit * 2, twist * 0.42, lean * 2]), helm: at([-knock * 5 + tap * 3.5 - lean * 9 - hit * 4, twist * 0.95 - knock * 12, lean * 2 + over * -4]),
      ...arms(tier, { arm_r: [knock * 128 - b * 2, 0, knock * -6 + over * 8 + b * 1.4], fore_r: [knock * 52 - tap * 12, knock * 26, knock * 6], hand_r: [knock * 22, 0, 0], arm_l: [b * 2 - over * 24, 0, -b * 1.4 - lean * 14 - over * 6], fore_l: [lean * 10, 0, 0] }),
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
const walk = tier => walking(tier, { T: 0.32, down: 0.34, speed: WALK, heel: 20, toe: 52, lift: 1.6, back: 1.7, wide: 3.5, out: 9 },
  { low: 0.12, lean: -5, chest: 0, nod: 1.6, look: 4, roll: 7, sway: 1.1, yaw: 9, sink: 0.75, bob: 0.4, arm: 24, reach: 4, bend: 14, open: 7, hose: 5, wind: 0.12 }, 4);
const run = tier => walking(tier, { T: 0.32, down: 0.27, speed: RUN, heel: 14, toe: 58, lift: 2.6, back: 2.2, wide: 3.2, out: 6 },
  { low: 0.12, lean: -13, chest: -3, nod: 2.4, look: 13, roll: 6, sway: 0.9, yaw: 13, sink: 0.8, bob: 0.65, arm: 40, reach: 8, bend: 34, open: 9, hose: 8, wind: 0.42 }, 4);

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
const ALL = { idle, idle_long: idleLong, walk, run };
module.exports = { moves: (src, tier, F) => Object.fromEntries(Object.entries(ALL).map(([n, f]) => [n, keys(f(tier), F)])), ALL, WALK, RUN };
