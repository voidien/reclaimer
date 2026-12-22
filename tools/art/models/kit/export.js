// From a built spec to the game's files, in memory: { files: { "path under assets/void_reclaimer/": Buffer }, errors, warnings, info }.
const png = require("./png.js"), G = require("./geom.js"), { FACES, hash } = require("./kit.js");
const r4 = v => { const q = Math.round(v * 1e4) / 1e4; return Object.is(q, -0) ? 0 : q; };
const LIMIT = { module: [[64, 64], [128, 64], [128, 128]], section: [[64, 64], [128, 64], [128, 128]], entity: [[64, 64], [128, 64], [128, 128], [256, 128], [256, 256]], block: [[16, 16], [32, 32], [64, 64]] };
/** Lays rectangles on a sheet with no overlap (skyline, tallest first). Null when they don't fit. */
/** corner: the top left square of so many texels stays free: the game paints a body's casing over a module's or a section's first 16 by 16 (BodyTextures). */
function pack(rects, W, H, corner = 0) {
  const sky = new Int32Array(W).fill(corner, 0, corner); for (const r of rects) { let best = null; if (r.w > W) return null; for (let x = 0; x + r.w <= W; x++) { let y = 0; for (let i = x; i < x + r.w; i++) y = Math.max(y, sky[i]); if (y + r.h <= H && (!best || y < best.y)) best = { x, y }; } if (!best) return null; r.x = best.x; r.y = best.y; for (let i = r.x; i < r.x + r.w; i++) sky[i] = r.y + r.h; } return true;
}
function build(m) {
  const errors = [], warnings = [], kind = m.kind, home = m.spec.home || kind, block = kind === "block", part = kind === "module" || kind === "section", at = G.boneMats(m), S = G.solids(m, at);
  if (home !== kind && !(kind === "entity" && home === "block")) return { files: null, errors: [`home "${home}": only an entity can live elsewhere, and only in "block"`], warnings };
  // ---- what the game can hold
  const lo = [9e9, 9e9, 9e9], hi = [-9e9, -9e9, -9e9]; for (const s of S) for (const side of ["front", "back"]) for (const p of G.corners(s, side)) p.forEach((v, i) => { lo[i] = Math.min(lo[i], v); hi[i] = Math.max(hi[i], v); });
  const size = hi.map((v, i) => v - lo[i]);
  for (const c of m.cubes) {
    if (c.size.some(v => v < 0.1)) errors.push(`${c.name}: a side of ${Math.min(...c.size).toFixed(3)}: at least 0.1, or its two faces flicker through each other`);
    if (block) {
      if (c.rot) { const n = c.rot.filter(v => v).length, v = c.rot.find(v => v); if (n > 1) errors.push(`${c.name}: turned about ${n} axes; a block's JSON holds one`); else if (![22.5, 45].includes(Math.abs(v))) errors.push(`${c.name}: turned by ${v}; a block's JSON holds only -45, -22.5, 22.5, 45 (for a quarter turn swap the sides)`); }
      const a = c.o.map((v, i) => v + (i === 1 ? 0 : 8)), b = a.map((v, i) => v + c.size[i]); if (a.some(v => v < -16) || b.some(v => v > 32)) errors.push(`${c.name}: reaches ${a.map(r4)} to ${b.map(r4)} in the JSON's units; -16 to 32 is all a block holds`);
    } else if (Object.values(c.faces).some(f => f.t.some(t => t && t.a < 255))) errors.push(`${c.name}: see-through paint (clearglass): a body or entity is drawn cut out, solid or not at all. Use "glass"`);
  }
  // ---- one piece, and no flicker
  const report = (g, when) => { for (const q of g.slice(1)) if (!q.every(s => s.c.opt.free)) errors.push(`floats free${when}: ${q.slice(0, 4).map(s => `${s.c.name} at ${s.mid.map(v => v.toFixed(2))}`).join(", ")}${q.length > 4 ? ` and ${q.length - 4} more` : ""}. Join it with a bracket or a stalk, or give each cube free: "why"`); };
  const rest = G.groups(S); report(rest, "");
  if (kind === "module" && !m.spec.worn && !S.some(s => G.corners(s, "bottom").some(p => p[1] <= 0.05) && Math.abs(s.mid[0]) <= 2.5 && Math.abs(s.mid[2]) <= 2.5)) errors.push(`nothing stands on y = 0 near the middle: the foot of a module is its mount`);
  if (kind === "section") {
    if (!S.some(s => G.inside(s, [0, 0, 0], 0.15))) errors.push("nothing at 0 0 0: that is the point where a section is plugged into its body");
    if (Object.keys(m.anim).length) errors.push("a section holds no animation: the game draws it as it is built. Give what the game moves a bone of its own");
    // what the game takes off or draws by itself must hang together alone, and leave the rest whole
    const loose = m.spec.apart || [], under = n => { let b = m.bones.find(q => q.name === n); while (b && !loose.includes(b.name)) b = m.bones.find(q => q.name === b.parent); return b ? b.name : null; };
    for (const l of loose) if (!m.bones.find(b => b.name === l)) errors.push(`apart: no bone ${l}`); else if (!S.some(s => under(s.c.bone) === l)) errors.push(`apart: nothing on ${l}`);
    if (loose.length) for (const l of [null, ...loose]) { const own = S.filter(s => under(s.c.bone) === l); if (own.length) report(G.groups(own), l ? ` with ${l} on its own` : ` with ${loose.join(" and ")} away`); }
  } else if (m.spec.apart) errors.push("apart: only for a section");
  const hid = {}; for (const s of S) for (const f in s.c.faces) if (!s.c.opt.keep && G.buried(S, s, f)) s.c.faces[f].buried = true;
  for (const b of G.flicker(S).slice(0, 12)) errors.push(`flicker: ${b.a} ${b.fa} and ${b.b} ${b.fb} lie in one plane over ${b.area.toFixed(2)} square units. Give one of them grow: 0.05, or move it 0.05`);
  for (const c of m.cubes) if (Object.keys(c.faces).length && Object.values(c.faces).every(f => f.buried)) warnings.push(`${c.name}: wholly inside another cube, never seen: left out`);
  const cubes = m.cubes.filter(c => Object.values(c.faces).some(f => !f.buried));
  // ---- the sheet: faces with the same paint share one patch. Patches are stored as the game lays them, so top and bottom are turned half round.
  const patches = new Map(), texels = cubes.reduce((t, c) => { for (const f in c.faces) { const F = c.faces[f]; if (F.buried) continue; const T = f === "top" || f === "bottom" ? F.t.slice().reverse() : F.t, key = F.w + ":" + T.map(q => q ? q.rgb.join() + (q.a < 255 ? "a" : "") + q.accent + "," + (q.coat || 0) : "-").join(";"); if (!patches.has(key)) { patches.set(key, { w: F.w, h: F.h, T, users: [] }); t += F.w * F.h; } F.patch = patches.get(key); F.patch.users.push(c.name + " " + f); } return t; }, 0);
  const list = [...patches.values()].sort((a, b) => b.h - a.h || b.w - a.w), sheet = LIMIT[kind].find(([w, h]) => w * h >= texels && pack(list, w, h, part ? 16 : 0)), files = {}, info = { cubes: cubes.length, faces: cubes.reduce((n, c) => n + Object.values(c.faces).filter(f => !f.buried).length, 0), size, lo, hi, texels };
  if (!sheet) { const top = list.sort((a, b) => b.w * b.h - a.w * a.h).slice(0, 4).map(p => `${p.users[0]} ${p.w}x${p.h}`); errors.push(`the paint does not fit: ${texels} texels, ${LIMIT[kind].at(-1).join("x")} is the most. Biggest: ${top.join(", ")}. Fewer or smaller faces, the same paint on like faces, or a lower density`); return { files: null, errors, warnings, info }; }
  const [W, H] = sheet, px = new Uint8Array(W * H * 4), acc = new Uint8Array(W * H * 4), coat = new Uint8Array(W * H * 4); info.sheet = sheet; info.fill = texels / (W * H); for (let i = 3; i < acc.length; i += 4) acc[i] = 255;
  if (part) { const cv = new (require("./kit.js").Canvas)(16, 16, m.mats, "andesite", 7, "front"); require("./kit.js").base(cv, 0, false); cv.t.forEach((t, i) => px.set([...[1, 3, 5].map(k => parseInt(require("./kit.js").RAMP[t.r][t.i].substr(k, 2), 16)), 255], (Math.floor(i / 16) * W + i % 16) * 4)); }
  let lit = 0, all = 0, hole = false, clear = false;
  for (const p of list) p.T.forEach((t, i) => { const o = ((p.y + Math.floor(i / p.w)) * W + p.x + i % p.w) * 4; all += p.users.length; if (!t) { hole = true; return; } if (t.a < 255) clear = true; if (t.glow) lit += p.users.length; px.set([...t.rgb, t.a], o); acc[o] = acc[o + 1] = acc[o + 2] = t.accent; if (t.coat) coat.set([t.coat, t.coat, t.coat, 255], o); });
  info.glow = lit / all; if (info.glow > 0.22) warnings.push(`${Math.round(info.glow * 100)}% of the faces glow: a light is an accent, keep it under 20%`);
  const coated = coat.some(v => v); if (coated && kind !== "entity") errors.push("coat: only an entity has a paint layer");
  if (block) { // the block sheet is mipmapped: empty texels take the nearest colour, so nothing dark bleeds in from afar
    const own = new Uint8Array(W * H); for (const p of list) for (let y = 0; y < p.h; y++) own.fill(1, (p.y + y) * W + p.x, (p.y + y) * W + p.x + p.w);
    for (let k = 0; k < 64; k++) { const add = []; for (let i = 0; i < W * H; i++) if (!own[i]) for (const j of [i % W ? i - 1 : -1, i % W < W - 1 ? i + 1 : -1, i - W, i + W]) if (j >= 0 && j < W * H && own[j] && px[j * 4 + 3] === 255) { add.push([i, j]); break; } if (!add.length) break; for (const [i, j] of add) { px.copyWithin(i * 4, j * 4, j * 4 + 4); own[i] = 1; } }
  }
  const json = o => Buffer.from(JSON.stringify(o, null, 2).replace(/\[\s+((?:-?[\d.e-]+,?\s*)+)\]/g, (_, a) => "[" + a.trim().replace(/\s+/g, " ") + "]") + "\n"), id = m.id;
  if (block) {
    const uv = f => [f.patch.x * 16 / W, f.patch.y * 16 / H, (f.patch.x + f.w) * 16 / W, (f.patch.y + f.h) * 16 / H].map(r4), DIR = { front: "north", back: "south", right: "east", left: "west", top: "up", bottom: "down" };
    const model = cs => { const o = { parent: "minecraft:block/block" }; if (clear) o.render_type = "minecraft:translucent"; else if (hole) o.render_type = "minecraft:cutout";
      Object.assign(o, m.spec.json || {}); o.textures = { all: "void_reclaimer:block/" + id, particle: `void_reclaimer:block/${id}_particle` };
      o.elements = cs.map(c => { const a = c.o.map((v, i) => r4(v + (i === 1 ? 0 : 8))), b = c.o.map((v, i) => r4(v + c.size[i] + (i === 1 ? 0 : 8))), e = { name: c.name, from: a, to: b }; if (c.rot) { const k = c.rot.findIndex(v => v); e.rotation = { origin: c.pivot.map((v, i) => r4(v + (i === 1 ? 0 : 8))), axis: "xyz"[k], angle: c.rot[k] }; }
        if (m.mats[c.mat].glow) { e.shade = false; e.neoforge_data = { block_light: 15, sky_light: 15, ambient_occlusion: false }; } e.faces = {};
        for (const f of FACES) if (c.faces[f] && !c.faces[f].buried) { const q = { uv: uv(c.faces[f]), texture: "#all" }; if (!c.rot && c.bone === "root") { const edge = { front: a[2] === 0, back: b[2] === 16, right: b[0] === 16, left: a[0] === 0, top: b[1] === 16, bottom: a[1] === 0 }[f]; if (edge) q.cullface = DIR[f]; } e.faces[DIR[f]] = q; } return e; }); return json(o); };
    for (const b of m.bones) { const cs = cubes.filter(c => c.bone === b.name); if (cs.length) files[`models/block/${id}${b.part ? "_" + b.name : ""}.json`] = model(cs); else if (!b.part) warnings.push("nothing on the root: the plain block model would be empty"); }
    files[`textures/block/${id}.png`] = png.encode(W, H, px);
    // dust thrown when it breaks: a plain tile of the metal most of it is made of
    const by = {}; for (const c of cubes) if (!m.mats[c.mat].glow) by[c.mat] = (by[c.mat] || 0) + c.size[0] * c.size[1] * c.size[2]; const mat = m.spec.particle || Object.keys(by).sort((a, b) => by[b] - by[a])[0] || cubes[0].mat, { Canvas, base, RAMP } = require("./kit.js"), cv = new Canvas(16, 16, m.mats, mat, 77, "front"); base(cv, 0);
    const pp = new Uint8Array(1024); cv.t.forEach((t, i) => pp.set([...[1, 3, 5].map(k => parseInt(RAMP[t.r][t.i].substr(k, 2), 16)), 255], i * 4)); files[`textures/block/${id}_particle.png`] = png.encode(16, 16, pp);
    if (cubes.length > 60) warnings.push(`${cubes.length} elements: many of these in sight will cost; under 40 is good`);
    if (Object.keys(m.anim).length) errors.push("a block's JSON holds no animation: put the moving piece on m.part(name) and say in `about` how it moves");
  } else {
    // the file's axes: x as here, y as here, z the other way (every model of the mod looks to +Z in its file)
    const v3 = v => [r4(v[0]), r4(v[1]), r4(-v[2])], rot = v => [r4(v[0]), r4(-v[1]), r4(-v[2])], DIR = { front: "south", back: "north", right: "west", left: "east", top: "up", bottom: "down" };
    const bones = m.bones.map(b => { const o = { name: b.name }; if (b.parent) o.parent = b.parent; o.pivot = v3(b.pivot); if (b.rot.some(v => v)) o.rotation = rot(b.rot);
      const cs = cubes.filter(c => c.bone === b.name).map(c => { const q = { origin: [r4(c.o[0]), r4(c.o[1]), r4(-c.o[2] - c.size[2])], size: c.size.map(r4) }; if (c.rot) { q.pivot = v3(c.pivot); q.rotation = rot(c.rot); } q.uv = {}; for (const f of FACES) { const F = c.faces[f]; if (F && !F.buried) q.uv[DIR[f]] = { uv: [F.patch.x, F.patch.y], uv_size: [F.w, F.h] }; } return q; }); if (cs.length) o.cubes = cs; return o; });
    const wide = Math.ceil(Math.max(Math.abs(lo[0]), hi[0], Math.abs(lo[2]), hi[2]) / 8 + 1), tall = Math.ceil(size[1] / 16 + 1);
    files[`geo/${home}/${id}.geo.json`] = json({ format_version: "1.12.0", "minecraft:geometry": [{ description: { identifier: `geometry.void_reclaimer.${home}.${id}`, texture_width: W, texture_height: H, visible_bounds_width: Math.max(wide, 4), visible_bounds_height: Math.max(tall, 3), visible_bounds_offset: [0, r4((lo[1] + hi[1]) / 32), 0] }, bones }] });
    const dirT = part ? "textures/entity/body/" : `textures/${home}/`; files[`${dirT}${id}.png`] = png.encode(W, H, px); if (part) files[`${dirT}${id}_accent.png`] = png.encode(W, H, acc);
    if (coated) files[`${dirT}${id}_paint.png`] = png.encode(W, H, coat);
    if (m.spec.rig) { // a body: the file that tells the game how to draw it
      const { file = id, ...r } = typeof m.spec.rig === "function" ? m.spec.rig(m) : m.spec.rig, res = p => "void_reclaimer:" + p; if (kind !== "entity") errors.push("rig: only an entity is a body");
      for (const b of [...Object.values(r.sockets || {}).flat(), ...Object.values(r.socket_parts || {}).flat(), ...Object.values(r.when_empty || {}).flat(), ...Object.values({ ...r.mounts, ...r.section_places }).map(q => q.bone)]) if (!m.bones.find(q => q.name === b)) errors.push(`rig: no bone ${b}`);
      for (const n of [...Object.values(r.poses || {}), ...Object.values(r.layers || {}).flatMap(q => Object.values(q))]) if (!m.anim[n]) errors.push(`rig: no animation ${n}`);
      files[`body_rigs/${file}.json`] = json({ model: res(`geo/${home}/${id}.geo.json`), texture: res(`${dirT}${id}.png`), ...(coated ? { paint: res(`${dirT}${id}_paint.png`) } : {}), animations: res(`animations/${home}/${id}.animation.json`), animation_prefix: `animation.void_reclaimer.${id}.`, ...r });
    }
    const anims = {}; for (const [n, A] of Object.entries(m.anim)) {
      const o = { loop: A.loop !== false, animation_length: A.length, bones: {} }; if (!(A.length > 0)) { errors.push(`animation ${n}: no length`); continue; }
      for (const [b, ch] of Object.entries(A.bones)) {
        if (!m.bones.find(q => q.name === b)) { errors.push(`animation ${n} moves ${b}, which is no bone`); continue; } if (ch.ease && !["linear", "easeInOutSine"].includes(ch.ease)) errors.push(`animation ${n}: ease "${ch.ease}": linear or easeInOutSine`);
        for (const k in ch) if (!["rot", "move", "scale", "ease", "step"].includes(k)) errors.push(`animation ${n} ${b}: "${k}" is not rot, move, scale, ease or step`);
        const out = {}; for (const [k, name, f] of [["rot", "rotation", rot], ["move", "position", v3], ["scale", "scale", v => v.map(r4)]]) if (ch[k]) {
          let src = ch[k]; if (typeof src === "function") { const st = ch.step || 0.25, N = Math.max(1, Math.round(A.length / st)); src = {}; for (let i = 0; i <= N; i++) src[r4(i * A.length / N)] = ch[k](i * A.length / N); }
          const T = Object.keys(src).map(Number).sort((a, b) => a - b), val = t => src[Object.keys(src).find(q => +q === t)]; if (T.at(-1) > A.length + 1e-6) errors.push(`animation ${n} ${b}: a key at ${T.at(-1)} s, past its length ${A.length}`);
          if (A.loop !== false && T.length > 1 && val(T[0]).some((v, i) => { const d = Math.abs(v - val(T.at(-1))[i]); return k === "rot" ? Math.min(d % 360, 360 - d % 360) > 0.01 : d > 0.001; })) errors.push(`animation ${n} ${b}: ${k} ends elsewhere than it began, so the loop jumps`);
          out[name] = {}; for (const t of T) { const s = Number.isInteger(t) ? t.toFixed(1) : String(t), v = f(val(t)); out[name][s] = ch.ease && ch.ease !== "linear" ? { vector: v, easing: ch.ease } : { vector: v }; } }
        o.bones[b] = out;
      }
      anims[`animation.void_reclaimer.${id}.${n}`] = o; for (let i = 1; i < 4; i++) { const g = G.groups(G.solids(m, G.boneMats(m, A, A.length * i / 4))); if (g.length > rest.length) report(g, ` at ${(A.length * i / 4).toFixed(2)} s of ${n}`); }
    }
    if (Object.keys(anims).length) files[`animations/${home}/${id}.animation.json`] = json({ format_version: "1.8.0", animations: anims });
    if (kind === "module") { if (size[1] > 5.5 || size[0] > 6 || size[2] > 7) warnings.push(`${size.map(v => v.toFixed(1)).join(" x ")} units: the game's own modules are about 4 x 4 x 3`); if (Math.max(...size) < 2.5) warnings.push("under 2.5 units each way: it will be lost on a body"); if (cubes.length > 45) warnings.push(`${cubes.length} cubes: the busiest shipped module has 37`); }
  }
  return { files, errors: [...new Set(errors)], warnings, info };
}
module.exports = { build, pack, LIMIT };
