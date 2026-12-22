// How the knight moves. Worked out in the page's units (F of _knight.js turns them into the game's) from a pose at each moment, then keyed.
//   - the feet go first: where each sole is on the ground, at the game's own walking and running speed, and the legs are solved to reach it, so none slides
//   - the body is heavy: it sinks as a foot takes it, and follows late; the head and the hands stop like clockwork, in ticks
//   - the cape hangs, lags, and is pushed out by whatever leg is behind it (`clearCape`)
const F = 0.695, D = Math.PI / 180, TAU = 2 * Math.PI, { turn, mul, put } = require("../../kit/geom.js");
/** A step in the world, in page units a second: vanilla's 4.317 and 5.612 blocks a second. The Mech's size class has no pace of its own. */
const WALK = 4.317 * 16 / F, RUN = 5.612 * 16 / F;
/** The rig's lean is small: it tilts the whole body, feet and all, also on foot (4 degrees at a walk). The flying poses carry the rest of the tilt. */
const LEAN = { pitch: 8, roll: 10, reference_speed: 0.4 };
const POSES = { idle: "idle", idle_long: "idle_long", thrust: "fly", back: "fly_back", strafe_left: "fly_left", strafe_right: "fly_right", walk: "walk", run: "run", seated: "seated" };
const { sin, cos, abs, max, min, hypot, atan2, acos, round, floor } = Math;
const clamp = (v, a, b) => max(a, min(b, v)), mix = (a, b, k) => a + (b - a) * k, ease = q => { q = clamp(q, 0, 1); return q * q * (3 - 2 * q); }, frac = v => v - floor(v);
/** A wave that stops for a moment at each end, as a pendulum on an escapement does. */
const swing = p => { const s = sin(TAU * p); return Math.sign(s) * min(1, abs(s) * 1.18) ** 0.85; };
/** A rush and a stop with a small rebound: 0 to 1 over q 0 to 1. */
const stop = q => q <= 0 ? 0 : q >= 1 ? 1 : q < 0.45 ? ease(q / 0.45) * 1.1 : 1 + 0.1 * cos((q - 0.45) / 0.55 * 1.5 * Math.PI) * (1 - (q - 0.45) / 0.55);
/** Moves in ticks: f read only every dt seconds, each new value taken in the first `rush` seconds of the tick. */
const ticks = (f, dt, rush = 0.22) => t => { const k = floor(t / dt + 1e-9), a = f((k - 1) * dt), b = f(k * dt); return mix(a, b, stop((t - k * dt) / rush)); };
/** Goes through [[t, v], ...] over a loop of L, easing between them and resting on equal neighbours. */
const track = (L, pts) => t => { t = frac(t / L) * L; const p = [...pts, [pts[0][0] + L, pts[0][1]]]; let i = 0; while (i < p.length - 2 && t >= p[i + 1][0]) i++; if (t < p[0][0]) return p[0][1]; return mix(p[i][1], p[i + 1][1], ease((t - p[i][0]) / (p[i + 1][0] - p[i][0]))); };

// ---- the skeleton, as in _knight.js: pivots and parents of what the legs and the cape need
const PIVOT = { pelvis: [0, 18, 0], chest: [0, 20.5, 0], pack: [0, 27.4, 3.4] }, UP = { chest: "pelvis", pack: "chest" };
for (const [n, s] of [["l", -1], ["r", 1]]) {
  Object.assign(PIVOT, { ["thigh_" + n]: [s * 3.6, 17.4, 0], ["shin_" + n]: [s * 3.6, 10.8, 0], ["foot_" + n]: [s * 3.6, 2.8, 0.4], ["bag_" + n]: [s * 5, 20, 4], ["tasset_" + n]: [s * 4, 19.6, 0] });
  Object.assign(UP, { ["thigh_" + n]: "pelvis", ["shin_" + n]: "thigh_" + n, ["foot_" + n]: "shin_" + n, ["bag_" + n]: "pelvis", ["tasset_" + n]: "pelvis" });
}
const CAPE = []; for (const [i, n] of [[-1, "l"], [0, "m"], [1, "r"]]) for (let k = 0; k <= (i ? 2 : 3); k++) { const b = `cape_${n}_${k}`; PIVOT[b] = [i * 3.6, 26.8 - k * 4.4, 6.6 + k * 0.5]; UP[b] = k ? `cape_${n}_${k - 1}` : "pack"; CAPE.push([b, i, k]); }
const matrix = (P, b) => { const q = P[b] || {}, L = turn(PIVOT[b], q.r || [0, 0, 0]); (q.m || [0, 0, 0]).forEach((v, i) => L[i * 4 + 3] += v); return UP[b] ? mul(matrix(P, UP[b]), L) : L; };
const inv = m => { const r = [m[0], m[4], m[8], 0, m[1], m[5], m[9], 0, m[2], m[6], m[10], 0]; for (let i = 0; i < 3; i++) r[i * 4 + 3] = -(r[i * 4] * m[3] + r[i * 4 + 1] * m[7] + r[i * 4 + 2] * m[11]); return r; };
const angles = m => [atan2(m[9], m[10]) / D, Math.asin(clamp(-m[8], -1, 1)) / D, atan2(m[4], m[0]) / D];

// ---- legs: thigh 6.6 long, shin 8.01 with the ankle 0.4 behind the knee
const L1 = 6.6, L2 = hypot(8, 0.4), BACK = atan2(0.4, 8);
/** Bends leg n so that its ankle is at `ankle` and its foot is turned by `foot` degrees in the body's space. Gives back how far it is stretched (1: straight). */
function reach(P, n, ankle, foot) {
  const M = matrix(P, "pelvis"), hip = PIVOT["thigh_" + n], q = put(inv(M), ankle).map((v, i) => v - hip[i]), z = atan2(q[0], -q[1]), h = hypot(q[0], q[1]), full = hypot(h, q[2]), d = min(full, (L1 + L2) * 0.9995), a = atan2(-q[2], h);
  const t = a + acos(clamp((L1 * L1 + d * d - L2 * L2) / (2 * L1 * d), -1, 1)), s = a - acos(clamp((L2 * L2 + d * d - L1 * L1) / (2 * L2 * d), -1, 1)) + BACK - t;
  P["thigh_" + n] = { r: [t / D, 0, z / D] }; P["shin_" + n] = { r: [s / D, 0, 0] };
  P["foot_" + n] = { r: [0, 0, 0] }; const at0 = matrix(P, "shin_" + n), want = turn([0, 0, 0], foot); at0[3] = at0[7] = at0[11] = 0; P["foot_" + n] = { r: angles(mul(inv(at0), want)) };
  return full / (L1 + L2);
}
/** The two feet flat on the ground where they stand, a little apart and turned out. */
const stand = (P, w = 4.1, out = 7) => { for (const [n, s] of [["l", -1], ["r", 1]]) reach(P, n, [s * w, 2.8, 0.4 + s * 0.5], [0, -s * out, 0]); };

/** One foot's way over the ground: on it for `tc` of `C` seconds at `v`, on its heel for `heel`, on its toe for the last `toe`. t = 0: the heel strikes at `z0`. */
function step(G, t) {
  const { C, tc, v, z0, heel, toe, strike, push, lift } = G, SOLE = 0.1;
  const on = t => { // on the ground: the point it stands on goes back at v
    const flat = z0 + v * t; let a = 0, z = flat, y = 2.8;
    if (t < heel) { a = strike * (1 - ease(t / heel)); const c = cos(a * D), s = sin(a * D), dz = 0.4 - 2.7, dy = 2.8 - SOLE; z = flat - dz + dz * c + dy * s; y = SOLE - dz * s + dy * c; }
    else if (t > tc - toe) { a = -push * ((t - tc + toe) / toe) ** 1.6; const c = cos(a * D), s = sin(a * D), dz = 0.4 + 5.9, dy = 2.8 - SOLE; z = flat - dz + dz * c + dy * s; y = SOLE - dz * s + dy * c; }
    return [z, y, a];
  };
  if (t <= tc) return on(t);
  const e = 0.004, T = C - tc, q = (t - tc) / T, A = on(tc), B = on(0), Ad = on(tc - e).map((w, i) => (A[i] - w) / e * T), Bd = on(e).map((w, i) => (w - B[i]) / e * T), h = [2 * q ** 3 - 3 * q * q + 1, q ** 3 - 2 * q * q + q, 3 * q * q - 2 * q ** 3, q ** 3 - q * q];
  const r = [0, 1, 2].map(i => h[0] * A[i] + h[1] * clamp(Ad[i], -G.whip, G.whip) + h[2] * B[i] + h[3] * clamp(Bd[i], -G.whip, G.whip)); r[1] += lift * sin(Math.PI * q) ** 2; r[1] = max(r[1], 3.4 - 0.6 * (q > 0.9 || q < 0.1)); return r;
}

// ---- the cape
/** Boxes a cape must stay out of: bone, low corner, high corner. The shins' and heels' thrusters count, fitted or not. */
const HARD = []; for (const [n, s] of [["l", -1], ["r", 1]]) { const x = s * 3.6; HARD.push(["thigh_" + n, [x - 2.2, 11.4, -2.6], [x + 2.2, 17.8, 2.3]], ["shin_" + n, [x - 2.6, 2.6, -3], [x + 2.6, 10, 4]], ["shin_" + n, [x - 1.7, 4.5, 3], [x + 1.7, 9, 6.4]], ["foot_" + n, [x - 2.5, 0, -4.4], [x + 2.5, 2.9, 4.6]]); }
HARD.push(["pelvis", [-4.8, 16.6, -2.6], [4.8, 20.9, 3.2]]);
/** How deep the plates of strip i are in a leg: 0 when they are clear. */
function inLegs(P, i) {
  const boxes = HARD.map(([b, lo, hi]) => [inv(matrix(P, b)), lo, hi]); let deep = 0;
  for (const [b, j, k] of CAPE) if (j === i) { const M = matrix(P, b), y = 24.6 - k * 4.4, z = 6.6 + k * 0.5; for (const dx of [-1.7, 0, 1.7]) for (const dy of [-2.1, -1, 0, 1, 2.1]) { const p = put(M, [i * 3.6 + dx, y + dy, z - 0.45]); for (const [I, lo, hi] of boxes) { const q = put(I, p); if (q.every((v, a) => v > lo[a] && v < hi[a])) deep = max(deep, min(...q.flatMap((v, a) => [v - lo[a], hi[a] - v]))); } } }
  return deep;
}
/** Adds to each strip's hinges just the swing that keeps it off the legs, a little before it is needed and easing off after: the legs kick it out. */
function clearCape(poses, loop) {
  const N = poses.length - (loop ? 1 : 0);
  for (const i of [-1, 0, 1]) {
    const need = []; for (let f = 0; f < N; f++) { const P = poses[f], hinge = [0, 1].map(k => P[`cape_${"lmr"[i + 1]}_${k}`]), keep = hinge.map(h => h.r[0]); let e = 0; for (; e < 90; e += 1) { hinge[0].r[0] = keep[0] - e * 0.75; hinge[1].r[0] = keep[1] - e * 0.25; if (!inLegs(P, i)) break; } hinge.forEach((h, k) => h.r[0] = keep[k]); need.push(e); }
    const W = max(1, round(N * 0.06)), at = f => need[(f + N * 4) % N], top = need.map((_, f) => { let m = 0; for (let w = -W; w <= W; w++) m = max(m, at(f + w)); return m; }), soft = top.map((_, f) => { let m = 0; for (let w = -W; w <= W; w++) m += top[(f + w + N * 4) % N]; return m / (2 * W + 1); });
    poses.forEach((P, f) => { const e = max(soft[f % N], need[f % N]) + 2 * min(1, soft[f % N]); if (e > 0.1) { P[`cape_${"lmr"[i + 1]}_0`].r[0] -= e * 0.75; P[`cape_${"lmr"[i + 1]}_1`].r[0] -= e * 0.25; } });
  }
}
/** The cape at rest or in motion: back (degrees it stands off behind), a ripple running down it, `side` leaning it over, `spread` fanning the strips. */
const cape = (P, { back = 2, curl = 0, ripple = 0, wave = 0, side = 0, spread = 0, step = 1.1 }) => { for (const [b, i, k] of CAPE) P[b] = { r: [-(k ? curl : back) - ripple * (k ? 1 : 0.6) * sin(TAU * wave - k * step + i * 0.7), 0, (k ? side * 0.25 : side) + (k ? 0 : i * spread)] }; };

// ---- each move: L seconds, a pose at t
const both = f => { f("l", -1); f("r", 1); };
const flames = (P, back, sole, t, L) => both((n, s) => { const w = (a, b, c) => 1 + 0.16 * sin(TAU * a * t / L + s) + 0.1 * sin(TAU * b * t / L + s * 2 + c), v = (q, c) => q ? [0.92, 0.92, 0.92].map((g, i) => g * (i === c ? q * w(L * 7, L * 11, c) : 1)) : [0, 0, 0]; const pick = q => typeof q === "number" ? q : q[s < 0 ? 0 : 1]; P["fx_flame_back_" + n] = { s: v(pick(back), 2) }; P["fx_flame_sole_" + n] = { s: v(pick(sole), 1) }; });

function idle(tier) {
  const L = 10, rust = tier === 1 ? 1.35 : 1;
  const look = ticks(track(L, [[0, 0], [1.5, 0], [2.5, 24], [4.5, 24], [6, -20], [8, -20], [9, 0]]), 0.5), nod = ticks(track(L, [[0, 0], [2.5, 3], [4.5, -2], [6, 4], [9, 0]]), 0.5);
  return { L, at(t) {
    const w = (n, ph = 0) => sin(TAU * (n * t / L + ph)), P = {}, b = w(3), late = w(3, -0.12), later = w(3, -0.22);
    P.pelvis = { r: [0, 0.8 * w(1), 0.7 * w(1)], m: [0.45 * w(1), -0.24 - 0.14 * b, 0] }; stand(P);
    P.chest = { r: [-1 + 1.1 * late, 1.4 * w(1, -0.05), -0.9 * w(1)], m: [0, 0.12 * b, 0] }; P.helm = { r: [1 - 0.8 * late + nod(t), look(t), 0] };
    both((n, s) => {
      P["pauldron_" + n] = { r: [0, 0, s * (1.4 * later - 0.5) * rust] }; P["arm_" + n] = { r: [(s < 0 ? 4 : 2) + 1.6 * later * s, 0, s * (7 + 0.8 * later)] };
      P["fore_" + n] = { r: [(s < 0 ? 16 : 13) + 1.8 * w(3, -0.3), 0, 0] }; P["hand_" + n] = { r: [2 * w(2, s * 0.1), 0, 0] };
      P["tasset_" + n] = { r: [0.8 * w(1, -0.15), 0, s * 1.2 * (1 + later)] }; P["fauld_" + n] = { r: [1 + 0.9 * later, 0, 0] }; P["bag_" + n] = { r: [1.2 * w(3, -0.3), 0, 0] };
    });
    cape(P, { back: 2.5 + 0.9 * later, curl: 0.4, ripple: 1.5 * rust, wave: 2 * t / L, side: 0.9 * w(1, -0.15) }); flames(P, 0, 0, t, L); return P;
  } };
}
/** The long one, played now and then: looks both ways, lifts its hand and turns it over, winds its shoulders up and lets them drop, shifts its weight. */
function idleLong(tier) {
  const L = 20, rust = tier === 1 ? 1.35 : 1, T = (...p) => track(L, p);
  const look = ticks(T([0, 0], [0.6, 0], [1.6, 38], [3, 38], [4.2, -36], [5.6, -36], [6.4, 8], [7, 26], [11, 26], [11.6, 0], [15.5, 0], [16.5, -18], [18, -18], [19, 0]), 0.4), nod = ticks(T([0, 0], [6, 0], [7, -13], [11, -13], [11.8, 0], [13.4, 7], [14.2, -4], [15, 0]), 0.4);
  const lift = T([0, 0], [6, 0], [7.4, 1], [10.6, 1], [11.9, 0]), over = ticks(T([0, 0], [7.4, 0], [8.4, 80], [9.4, 80], [10.4, 0]), 0.25, 0.14), wind = ticks(T([0, 0], [12.2, 0], [13.8, 1], [14, 1], [14.12, 0]), 0.2, 0.12);
  const drop = t => { const q = frac(t / L) * L - 14.05; return q < 0 || q > 2.4 ? 0 : sin(q * 9) * Math.exp(-q * 2.2) * ease(q / 0.1) * ease((2.4 - q) / 0.6); }, weight = T([0, 0], [2, 0.7], [5, -0.5], [7, -0.4], [12, 0], [15.6, 0], [16.8, 1], [18.4, 1], [19.6, 0]);
  return { L, at(t) {
    const w = (n, ph = 0) => sin(TAU * (n * t / L + ph)), P = {}, k = lift(t), u = wind(t), d = drop(t), g = weight(t), gl = weight(t - 0.35);
    P.pelvis = { r: [0, 3 * g, 1.6 * g], m: [1.1 * g, -0.28 - 0.12 * w(6) - 0.45 * abs(g) - 0.55 * d, 0] }; stand(P);
    P.chest = { r: [-1 + 0.9 * w(6, -0.1) - 2.2 * k + 2.5 * u - 2 * d, -4 * k - 2.4 * gl, -2.2 * gl], m: [0, 0.3 * u, 0] }; P.helm = { r: [1 + nod(t), look(t), 0] };
    both((n, s) => {
      const r = s > 0 ? k : 0;
      P["pauldron_" + n] = { r: [4 * r, 0, s * (12 * u - 6 * d - 0.5) * rust], m: [0, 1.3 * u - 0.3 * d, 0] }; P["arm_" + n] = { r: [3 + 1.4 * w(6, -0.2) * s + 20 * r - 5 * u, 0, s * (7 + 4 * u - 3 * d - 5 * r)], m: [0, 0.9 * u - 0.2 * d, 0] };
      P["fore_" + n] = { r: [14 + 1.4 * w(6, -0.3) + 68 * r + 6 * u + 5 * d, 0, -12 * r] }; P["hand_" + n] = { r: [2 * w(4, s * 0.1) + 6 * r, s > 0 ? over(t) : 0, 0] };
      P["tasset_" + n] = { r: [1.5 * gl, 0, s * (1.4 + 3 * abs(d) + 0.8 * w(6, -0.25)) + 1.6 * gl] }; P["fauld_" + n] = { r: [1.4 + 5 * abs(d), 0, 0] }; P["bag_" + n] = { r: [5 * drop(t - 0.1), 0, 2 * gl] };
    });
    cape(P, { back: 3 + 4 * drop(t - 0.12) + 1.5 * u, curl: 0.4 + 2 * drop(t - 0.25), ripple: 1.5 * rust, wave: 4 * t / L, side: 2.4 * gl }); flames(P, 0, 0, t, L); return P;
  } };
}
/** On foot. The body falls onto each foot and is thrown up off its toe; chest and arms turn against the legs. */
function gait(G, tier) {
  const L = G.C, rust = tier === 1 ? 1.3 : 1;
  return { L, step: L / 24, at(t) {
    const p = t / L, P = {}, w = (n, ph = 0) => sin(TAU * (n * p + ph)), fall = -cos(TAU * (2 * p - G.sink)), late = -cos(TAU * (2 * p - G.sink - 0.18)), later = -cos(TAU * (2 * p - G.sink - 0.3));
    // t = 0: the right heel strikes
    P.pelvis = { r: [-G.tilt + 0.8 * late, G.twist * cos(TAU * (p - 0.04)), 1.6 * sin(TAU * (p + 0.02))], m: [G.sway * sin(TAU * (p + 0.02)), G.low + G.bob * fall, 0] };
    G.stretch = max(G.stretch || 0, ...["r", "l"].map((n, i) => { const u = frac(p + i / 2) * L, [z, y, a] = step(G, u), s = i ? -1 : 1, q = reach(P, n, [s * G.wide, y, z], [a, 0, 0]); return u <= G.tc ? q : 0; }));
    P.chest = { r: [-G.chest - 2.2 * later, -2.1 * G.twist * cos(TAU * (p - 0.09)), -1.3 * sin(TAU * p)] }; P.helm = { r: [G.tilt + G.chest - 3 + 1.6 * later, 1.1 * G.twist * cos(TAU * (p - 0.1)), 0] };
    both((n, s) => {
      const a = swing(p + 0.25 - 0.05) * -s; // the left arm goes forward with the right leg
      P["pauldron_" + n] = { r: [G.arm * 0.22 * a, 0, s * (1 + 2.4 * later * rust)] }; P["arm_" + n] = { r: [G.carry + G.arm * a * (s < 0 ? 0.72 : 1), 0, s * (8 + 1.2 * late + 3 * max(0, -a))] };
      P["fore_" + n] = { r: [G.elbow + G.arm * 0.4 * swing(p + 0.25 - 0.13) * -s, 0, 0] }; P["hand_" + n] = { r: [5 * swing(p + 0.25 - 0.2) * -s, 0, 0] };
      const lead = cos(TAU * (p - 0.02)) * s; // this leg is forward
      const knee = P["thigh_" + n].r[0] - 6; P["fauld_" + n] = { r: [G.tilt + 2 + 4 * Math.log(1 + Math.exp(knee / 4)), 0, 0] }; P["tasset_" + n] = { r: [G.kick * lead, 0, s * (3 + 2.2 * later * rust)] }; P["bag_" + n] = { r: [5 * -later + G.tilt, 0, 0] };
    });
    cape(P, { back: G.trail - G.tilt - G.chest + 2.5 * later, curl: G.curl + 2 * cos(TAU * (2 * p - G.sink - 0.45)), ripple: G.ripple, wave: 2 * p, side: 1.6 * w(1, -0.12), spread: 0.6 }); flames(P, 0, 0, t, L); return P;
  } };
}
const WALKING = { C: 0.54, tc: 0.246, v: WALK, z0: -9.6, heel: 0.055, toe: 0.125, strike: 20, push: 46, lift: 1.2, whip: 30, low: -2.1, bob: 0.75, sink: 0.13, tilt: 3, chest: 4, twist: 6, sway: 0.7, wide: 3.5, arm: 24, carry: 4, elbow: 24, kick: 5, trail: 9, curl: 2, ripple: 4 };
const RUNNING = { C: 0.46, tc: 0.186, v: RUN, z0: -8.8, heel: 0.03, toe: 0.105, strike: 12, push: 52, lift: 2, whip: 36, low: -2.5, bob: 1.1, sink: 0.14, tilt: 7, chest: 9, twist: 8, sway: 0.4, wide: 3.3, arm: 36, carry: 2, elbow: 62, kick: 8, trail: 30, curl: 5, ripple: 6 };
/** Flying ahead: laid forward on its thrusters, one knee drawn up, the cape streaming. */
function fly(tier) {
  const L = 4;
  return { L, step: 0.1, at(t) {
    const w = (n, ph = 0) => sin(TAU * (n * t / L + ph)), P = {}, a = w(1), b = w(2, -0.1);
    P.pelvis = { r: [-24 + 1.2 * a, 1.5 * w(1, 0.2), 1.6 * w(1, 0.1)], m: [0, 2 + 0.6 * w(1, -0.1), 0] }; P.chest = { r: [-4 + 1.2 * w(1, -0.12), -1.5 * w(1, 0.12), 0] }; P.helm = { r: [22 - 1.6 * w(1, -0.15), 0, -1.2 * w(1, 0.1)] };
    const pose = { l: [-14, -20, 34, 8, -18, -22], r: [16, 15, 12, 24, -46, -18] };
    both((n, s) => { const [arm, out, fore, th, sh, ft] = pose[n]; P["pauldron_" + n] = { r: [0, 0, s * (5 + 1.2 * b)] }; P["arm_" + n] = { r: [arm + 2 * w(1, s * 0.1), 0, s < 0 ? out - 1.5 * b : out + 1.5 * b] }; P["fore_" + n] = { r: [fore + 2.5 * w(1, -0.2 + s * 0.1), 0, 0] }; P["hand_" + n] = { r: [3 * w(2, s * 0.2), 0, 0] };
      P["thigh_" + n] = { r: [th + 2.5 * w(1, s * 0.15), 0, s * 3] }; P["shin_" + n] = { r: [sh + 3.5 * w(1, s * 0.15 - 0.12), 0, 0] }; P["foot_" + n] = { r: [ft + 3 * w(1, s * 0.15 - 0.2), 0, 0] };
      P["tasset_" + n] = { r: [-7 + 1.5 * w(3, s * 0.1), 0, s * (10 + 2 * w(3, s * 0.2))] }; P["fauld_" + n] = { r: [(n === "r" ? 20 : 8) + 2 * w(3, 0.2), 0, 0] }; P["bag_" + n] = { r: [-10 + 2 * w(3, -0.2), 0, 0] }; });
    cape(P, { back: 19, curl: 7, ripple: 6.5, wave: 5 * t / L, spread: 3, step: 1.35 }); flames(P, 1, 1, t, L); return P;
  } };
}
/** Flying backward: sat back, knees up, arms braced ahead, the cape blown in against its back. */
function flyBack(tier) {
  const L = 4;
  return { L, step: 0.1, at(t) {
    const w = (n, ph = 0) => sin(TAU * (n * t / L + ph)), P = {}, b = w(2, -0.1);
    P.pelvis = { r: [13 + 1.4 * w(1), 0, 1.2 * w(1, 0.2)], m: [0, 2 + 0.6 * w(1, -0.1), 0] }; P.chest = { r: [-9 + 1.4 * w(1, -0.12), 1.5 * w(1, 0.1), 0] }; P.helm = { r: [-3 - 1.4 * w(1, -0.15), ticks(track(L, [[0, 0], [1, 0], [1.6, 14], [2.6, 14], [3.2, 0]]), 0.2, 0.12)(t), 0] };
    const pose = { l: [30, 40, 34, -52, 12], r: [24, 46, 46, -64, 16] };
    both((n, s) => { const [arm, fore, th, sh, ft] = pose[n]; P["pauldron_" + n] = { r: [8, 0, s * (3 + b)] }; P["arm_" + n] = { r: [arm + 2 * w(1, s * 0.1), 0, s * (13 + 1.5 * b)] }; P["fore_" + n] = { r: [fore + 2.5 * w(1, -0.2 + s * 0.1), 0, 0] }; P["hand_" + n] = { r: [-14 + 3 * w(2, s * 0.2), 0, 0] };
      P["thigh_" + n] = { r: [th + 2.5 * w(1, s * 0.15), 0, s * 4] }; P["shin_" + n] = { r: [sh + 3 * w(1, s * 0.15 - 0.12), 0, 0] }; P["foot_" + n] = { r: [ft + 3 * w(1, s * 0.15 - 0.2), 0, 0] };
      P["tasset_" + n] = { r: [18 + 1.5 * w(3, s * 0.1), 0, s * 8] }; P["fauld_" + n] = { r: [th + 6 + 2 * w(3, 0.2), 0, 0] }; P["bag_" + n] = { r: [6 + 2 * w(3, -0.2), 0, 0] }; });
    cape(P, { back: -1.5 + 1.2 * w(3), curl: 0.6, ripple: 2.6, wave: 5 * t / L, spread: 0.5, step: 1.3 }); flames(P, 0.45, 0.8, t, L); return P;
  } };
}
/** Flying to its own left: banked, the left arm out ahead of it, the legs trailing to the right, the cape after them. */
function flyLeft(tier) {
  const L = 4;
  return { L, step: 0.1, at(t) {
    const w = (n, ph = 0) => sin(TAU * (n * t / L + ph)), P = {}, b = w(2, -0.1);
    P.pelvis = { r: [-6 + 1.2 * w(1), 0, 13 + 1.4 * w(1, 0.1)], m: [0, 2 + 0.6 * w(1, -0.1), 0] }; P.chest = { r: [-3 + 1.2 * w(1, -0.12), 5, 4 + 1.2 * w(1)] }; P.helm = { r: [5 - 1.2 * w(1, -0.15), 14 + 2 * w(1, 0.2), -12] };
    P.pauldron_l = { r: [0, 0, -17 - b] }; P.arm_l = { r: [14 + 2 * w(1), 0, -38 - 2 * b] }; P.fore_l = { r: [30 + 2.5 * w(1, -0.2), 0, 0] }; P.hand_l = { r: [3 * w(2), 0, 0] };
    P.pauldron_r = { r: [0, 0, 2 + b] }; P.arm_r = { r: [-8 + 2 * w(1, 0.2), 0, 8 + 1.5 * b] }; P.fore_r = { r: [26 + 2.5 * w(1, -0.1), 0, 0] }; P.hand_r = { r: [3 * w(2, 0.3), 0, 0] };
    P.thigh_l = { r: [20 + 2.5 * w(1, 0.1), 0, 7] }; P.shin_l = { r: [-44 + 3 * w(1), 0, 0] }; P.foot_l = { r: [-14 + 3 * w(1, -0.1), 0, 0] };
    P.thigh_r = { r: [2 + 2.5 * w(1, 0.3), 0, 15 + 1.5 * b] }; P.shin_r = { r: [-14 + 3 * w(1, 0.2), 0, 0] }; P.foot_r = { r: [-24 + 3 * w(1, 0.1), 0, 0] };
    P.tasset_l = { r: [2, 0, -3 + 1.5 * w(3)] }; P.tasset_r = { r: [-2, 0, 20 + 2 * w(3, 0.2)] }; P.fauld_l = { r: [18 + 2 * w(3, 0.2), 0, 2] }; P.fauld_r = { r: [6 + 2 * w(3), 0, 4] }; P.bag_l = { r: [0, 0, 2] }; P.bag_r = { r: [0, 0, 9 + 2 * w(3)] };
    cape(P, { back: 13, curl: 4, ripple: 5, wave: 5 * t / L, side: 9 + 2 * w(1), spread: 1, step: 1.3 }); flames(P, [0.5, 1], [0.7, 1], t, L); return P;
  } };
}
/** The other way: left for right, turned about. */
const mirrored = f => ({ ...f, at(t) { const P = f.at(t), Q = {}, other = b => b.replace(/_(l|r)(?=_|$)/, (_, s) => s === "l" ? "_r" : "_l"); for (const b in P) { const { r, m, s } = P[b]; Q[other(b)] = { ...(r && { r: [r[0], -r[1], -r[2]] }), ...(m && { m: [-m[0], m[1], m[2]] }), ...(s && { s }) }; } return Q; } });
/** The tool arm alone, over whatever the body does: drawn back to the hip, driven home, ground in by three ticks, drawn back. */
function swingArm(tier) {
  const L = 0.8, T = (...p) => track(L, p), out = T([0, 0], [0.06, -0.12], [0.2, 1.06], [0.27, 0.97], [0.52, 1], [0.74, 0]), grind = ticks(T([0, 0], [0.28, 0], [0.5, 1], [0.6, 0.7], [0.74, 0]), 0.08, 0.05), buzz = t => t > 0.18 && t < 0.56 ? sin(t * 95) * ease((t - 0.18) / 0.04) * ease((0.56 - t) / 0.06) : 0;
  return { L, step: 0.8 / 32, only: ["pauldron_r", "arm_r", "fore_r", "hand_r"], at(t) { const k = out(t), g = grind(t), z = buzz(t); return { pauldron_r: { r: [-3 + 17 * k, 0, 1 - 3 * k + 0.6 * z] }, arm_r: { r: [-34 + 82 * k + 5 * g, 0, 9 - 9 * k], m: [0, 0, -0.5 * k - 0.3 * g] }, fore_r: { r: [82 - 62 * k - 3 * g + 0.8 * z, 0, 0] }, hand_r: { r: [-46 - 16 * k + 1.2 * z, 0, 0], m: [0, 0.12 * z, 0] } }; } };
}
/** Seated at a Helm: the body's feet stand at the bottom of the chair's block (HelmSeat), so it sits on the cushion by its own bend. The cape's plates draw up behind it like a blind. */
function seated(tier) {
  const L = 10, look = ticks(track(L, [[0, 0], [2, 0], [3, 16], [4.5, 16], [6, -14], [7.5, -14], [8.5, 0]]), 0.5);
  return { L, at(t) {
    const w = (n, ph = 0) => sin(TAU * (n * t / L + ph)), P = {}, b = w(3, -0.1);
    P.pelvis = { r: [3, 0, 0], m: [0, 0.9, -1.9] }; P.chest = { r: [-1 + 0.9 * b, 0, 0], m: [0, 0.1 * b, 0] }; P.helm = { r: [-2 - 0.7 * b, look(t), 0] };
    both((n, s) => {
      P["pauldron_" + n] = { r: [6, 0, s * (13 + 1.1 * b)] }; P["arm_" + n] = { r: [6 + 0.8 * b, 0, s * 32] }; P["fore_" + n] = { r: [76 + 0.8 * w(3, -0.2), 0, 0] }; P["hand_" + n] = { r: [4 + 2.5 * w(2, s * 0.15), s * 24, 0] };
      P["thigh_" + n] = { r: [78, -s * 3, 0] }; P["shin_" + n] = { r: [-76, 0, 0] }; P["foot_" + n] = { r: [-5, 0, 0] }; P["tasset_" + n] = { r: [30, 0, s * 34] }; P["fauld_" + n] = { r: [72, 0, 0] }; P["bag_" + n] = { r: [0, 0, 0], m: [s * 1.2, 3.4, 0.2] };
    });
    for (const [c, i, k] of CAPE) P[c] = { r: [k ? 0 : 1 + 0.5 * b, 0, 0], m: k ? [0, 3.3, 0.45] : [0, 0.5, -0.1] }; flames(P, 0, 0, t, L); return P;
  } };
}

/** Keys of a move for the kit: a pose each `step` seconds, keys left out where a straight line says the same. */
function keyed(f) {
  const st = f.step || 0.125, N = round(f.L / st), T = [...Array(N + 1)].map((_, i) => i * f.L / N), poses = T.map(t => f.at(t === f.L ? 0 : t)); if (!f.only && !f.sits) clearCape(poses, true);
  const bones = {};
  for (const b in poses[0]) { const o = {}; for (const [ch, name, k, tol] of [["r", "rot", 1, 0.06], ["m", "move", F, 0.006], ["s", "scale", 1, 0.02]]) if (poses[0][b][ch]) {
    const V = poses.map(P => P[b][ch].map(v => round(v * k * 1e3) / 1e3 + 0)); V[N] = V[0]; if (!f.keep && V.every(v => v.every((q, i) => abs(q - V[0][i]) < tol / 3)) ) { o[name] = { 0: V[0], [f.L]: V[0] }; continue; }
    const keep = new Set([0, N]), split = (a, z) => { let worst = tol, at = -1; for (let i = a + 1; i < z; i++) for (let c = 0; c < 3; c++) { const e = abs(V[i][c] - mix(V[a][c], V[z][c], (i - a) / (z - a))); if (e > worst) { worst = e; at = i; } } if (at > 0) { keep.add(at); split(a, at); split(at, z); } }; split(0, N);
    o[name] = {}; for (const i of [...keep].sort((a, z) => a - z)) o[name][round(T[i] * 1e4) / 1e4] = V[i];
  } bones[b] = o; }
  return { length: f.L, bones, ...(f.yaw && { yaw: f.yaw }) };
}
const MOVES = { idle, idle_long: idleLong, walk: tier => gait(WALKING, tier), run: tier => gait(RUNNING, tier), fly, fly_back: flyBack, fly_left: flyLeft, fly_right: tier => mirrored(flyLeft(tier)), swing: swingArm, seated: tier => ({ ...seated(tier), sits: 1 }) };
module.exports = tier => Object.fromEntries(Object.entries(MOVES).map(([n, f]) => [n, keyed(f(tier))]));
Object.assign(module.exports, { LEAN, POSES, MOVES, WALKING, RUNNING, WALK, RUN, matrix, inLegs, PIVOT });
