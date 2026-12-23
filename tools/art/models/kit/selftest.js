#!/usr/bin/env node
// node selftest.js: the exporters refuse what they must, and pass what they should. Writes nothing.
const K = require("./kit.js"), X = require("./export.js"), V = require("./render.js"), C = require("./check.js"); let bad = 0;
function t(name, kind, want, build, more = {}) {
  let e; try { const m = K.run({ build, ...more }, "t", kind), r = X.build(m); e = r.errors; if (r.files) { const R = V.reader(r.files); R.parts = m.bones.filter(b => b.part).map(b => b.name); e = e.concat(C.same(m, V.load(R, kind, "t"))); } } catch (x) { e = [x.message]; }
  const ok = want ? e.some(x => x.includes(want)) : !e.length; if (!ok) bad++; console.log(`${ok ? "ok  " : "BAD "} ${name}${ok ? "" : ": " + JSON.stringify(e.slice(0, 4))}`);
}
const foot = m => m.c(null, "iron", [0, 0.5, 0], [3, 1, 3]);
t("two tops in one plane", "module", "flicker", m => { foot(m); m.c(null, "brass", [1, 0.5, 0], [2, 1, 2]); });
t("the same, one grown", "module", null, m => { foot(m); m.c(null, "brass", [1, 0.5, 0], [2, 1, 2], { grow: 0.05 }); });
t("in one plane but hidden under a third", "module", null, m => { foot(m); m.c(null, "brass", [0, 0.6, 0], [1, 0.8, 1]); m.c(null, "copper", [0, 1.2, 0], [1.4, 0.6, 1.4]); });
t("a turned pair in one plane", "module", "flicker", m => { foot(m); m.c(null, "brass", [0, 1.4, 0], [2, 1, 2]); m.c(null, "copper", [0, 1.4, 0], [2, 1, 2], { rot: [0, 45, 0] }); });
t("floating", "module", "floats free", m => { foot(m); m.c(null, "brass", [0, 3, 0], [1, 1, 1]); });
t("touching at an edge only", "module", "floats free", m => { foot(m); m.c(null, "brass", [2, 1.5, 0], [1, 1, 1]); });
t("floating on purpose", "module", null, m => { foot(m); m.c(null, "cyan", [0, 3, 0], [1, 1, 1], { free: "a held spark" }); });
t("comes apart while moving", "module", "floats free at", m => { foot(m); m.bone("b", "t_mount", [0, 1, 0]); m.c("b", "brass", [0, 1.5, 0], [1, 1, 1]); }, { anim: { idle: { length: 2, bones: { b: { move: { 0: [0, 0, 0], 1: [0, 3, 0], 2: [0, 0, 0] } } } } } });
t("a loop that jumps", "module", "loop jumps", m => { foot(m); m.bone("b", "t_mount", [0, 1, 0]); m.c("b", "brass", [0, 1.5, 0], [1, 1, 1]); }, { anim: { idle: { length: 2, bones: { b: { rot: { 0: [0, 0, 0], 2: [0, 90, 0] } } } } } });
t("moves a bone that is not there", "module", "is no bone", foot, { anim: { idle: { length: 2, bones: { zz: { rot: { 0: [0, 0, 0] } } } } } });
t("a module with no foot", "module", "foot of a module", m => m.c(null, "iron", [0, 3, 0], [2, 2, 2]));
t("a sheet thinner than 0.1", "module", "at least 0.1", m => { foot(m); m.c(null, "brass", [0, 1.02, 0], [1, 0.04, 1]); });
t("see-through on a module", "module", "see-through", m => { foot(m); m.c(null, "clearglass", [0, 1.5, 0], [1, 1, 1]); });
t("too much paint", "module", "does not fit", m => { m.c(null, "iron", [0, 20, 0], [40, 40, 40]); });
t("unknown material", "module", "no material", m => m.c(null, "gold", [0, 0, 0], [1, 1, 1]));
t("unknown option", "module", "unknown cube option", m => m.c(null, "iron", [0, 0.5, 0], [1, 1, 1], { rotate: [0, 0, 0] }));
t("a block turned by 30", "block", "holds only", m => m.c(null, "iron", [0, 8, 0], [4, 4, 4], { rot: [0, 30, 0] }));
t("a block turned about two axes", "block", "about 2 axes", m => m.c(null, "iron", [0, 8, 0], [4, 4, 4], { rot: [45, 45, 0] }));
t("a block too far out", "block", "-16 to 32", m => m.c(null, "iron", [20, 8, 0], [12, 4, 4]));
t("a block with a bone", "block", "no bones", m => m.bone("a", "root", [0, 0, 0]));
t("a block with an animation", "block", "holds no animation", m => m.c(null, "iron", [0, 8, 0], [4, 4, 4]), { anim: { idle: { length: 1, bones: {} } } });
t("a block with clear glass, holes, light, a cog, rings and drums each way", "block", null, (m, P) => { m.box(null, "iron", [-8, 0, -8], [16, 2, 16], { paint: { top: P.grille({ hole: true }) } }); m.c(null, "clearglass", [0, 6, 0], [6, 8, 6]); m.cog(null, "brass", [0, 10.8, 0], 5, 2, "y", { fine: true }); m.ring(null, [0, 6, -3.2], 3, 1, 1, "z", ["copper", "iron"]); m.drum(null, "copper", [5, 5, 0], 2, 5, "x"); m.c(null, "cyan", [0, 12.7, 0], [2, 2, 2]); m.ring(null, [-3.2, 6, 0], 3.75, 1, 1.5, "x", "brass"); });
t("every way of turning, bones in bones, mirrored", "entity", null, (m, P) => { m.bone("a", "root", [1, 4, 2], [10, 20, 30]); m.bone("b", "a", [3, 5, 1], [-40, 15, 5]); m.c("a", "iron", [0, 4, 0], [6, 5, 4], { rot: [12, -33, 50], paint: { front: P.dial(3, 3, 2), top: P.hazard(0, 3), left: P.lamps(1, 1, 2) } }); m.c("b", "brass", [1, 5, 1], [7, 2, 3], { mirror: true, rot: [5, 25, -15], paint: { right: P.fill("copper:4"), bottom: P.bolt(2, 2) } }); }, { anim: { idle: { length: 1, bones: { b: { rot: t => [0, 5 * Math.sin(t * 2 * Math.PI), 0] } } } } });
t("an entity whose files live with the blocks", "entity", null, m => m.c(null, "iron", [0, 4, 0], [6, 5, 4]), { home: "block" });
t("a module that would live elsewhere", "module", "only an entity can live elsewhere", foot, { home: "block" });
const plate = opt => m => m.c(null, "iron", [0, 4, 0], [6, 5, 4], opt), files = (build, more = {}) => X.build(K.run({ build, ...more }, "t", "entity")).files, is = (name, ok, got) => { if (!ok) bad++; console.log(`${ok ? "ok  " : "BAD "} ${name}${ok || got === undefined ? "" : ": " + JSON.stringify(got)}`); };
const slab = m => m.c(null, "iron", [0, 0, -0.5], [4, 4, 1]), bot = (z, more) => m => { slab(m); m.bone("bot", "t", [0, 0, z]); m.c("bot", "brass", [0, 0, z], [2, 2, 2]); if (more) more(m); };
t("a section with a lit piece that comes off", "section", null, bot(-1.9, m => m.c("bot", "cyan", [0, 0, -3], [1, 1, 0.5])), { apart: ["bot"] });
t("a section off its joint", "section", "nothing at 0 0 0", m => m.c(null, "iron", [0, 4, 0], [4, 4, 4]));
t("a section with an animation", "section", "holds no animation", slab, { anim: { idle: { length: 1, bones: {} } } });
t("a section with a coat", "section", "only an entity has a paint layer", m => m.c(null, "iron", [0, 0, 0], [4, 4, 4], { coat: true }));
t("a piece that comes off in two halves", "section", "with bot on its own", bot(-1.9, m => m.c("bot", "copper", [0, 1.9, -0.4], [1, 1, 1.2])), { apart: ["bot"] });
t("a rest that falls in two when the piece is off", "section", "with bot away", bot(-1.9, m => m.c(null, "copper", [0, 0, -3.4], [1, 1, 1.2])), { apart: ["bot"] });
t("a piece that comes off a piece, in two halves", "section", "with crate on its own", bot(-1.9, m => { m.bone("crate", "bot", [0, 0, -3]); m.c("crate", "tan", [0, 0, -3.4], [1, 1, 1.2]); m.c("crate", "tan", [0, 1.4, -1.9], [1, 1, 1]); }), { apart: ["bot", "crate"] });
t("a piece that comes off on no bone", "section", "apart: no bone ww", slab, { apart: ["ww"] });
t("a module with a piece that comes off", "module", "apart: only for a section", foot, { apart: ["t_mount"] });
{ const F = X.build(K.run({ build: m => m.c(null, "cyan", [0, 0, 0], [4, 4, 4]) }, "t", "section")).files, R = V.reader(F), g = R.json("geo/section/t.geo.json")["minecraft:geometry"][0], acc = R.tex("textures/entity/body/t_accent.png"); let swatch = false, lit = 0; for (const c of g.bones[0].cubes) for (const f of Object.values(c.uv)) if (f.uv[0] < 16 && f.uv[1] < 16) swatch = true; for (let i = 0; i < acc.px.length; i += 4) if (acc.px[i]) lit++;
  is("a section's files: its geometry under geo/section, its root named after it, the casing's corner free, its light on the mask", g.description.identifier === "geometry.void_reclaimer.section.t" && g.bones[0].name === "t" && !swatch && lit > 0); }
t("a coat on an entity's plate", "entity", null, plate({ coat: true }));
t("a coat on a module", "module", "only an entity has a paint layer", m => m.c(null, "iron", [0, 0.5, 0], [3, 1, 3], { coat: true }));
t("a coat on a light", "entity", "a light takes no coat", m => { plate({})(m); m.c(null, "cyan", [0, 7, 0], [2, 2, 2], { coat: true }); });
t("a body with a socket on no bone", "entity", "rig: no bone zz", plate({}), { rig: { sockets: { arm: ["zz"] } } });
t("a body with a hatch on no bone", "entity", "rig: no bone yy", plate({}), { rig: { when_empty: { pack: ["yy"] } } });
t("a body with a section's place on no bone", "entity", "rig: no bone xx", plate({}), { rig: { section_places: { pack: { bone: "xx" } } } });
t("a body with a pose of no animation", "entity", "rig: no animation walk", plate({}), { rig: { poses: { walk: "walk" } } });
{ const F = files(plate({ coat: ["front"] }), { rig: { grounded: true } }), R = V.reader(F), skin = R.tex("textures/entity/t.png"), coat = R.tex("textures/entity/t_paint.png"); let on = 0, grey = true; for (let i = 0; i < coat.px.length; i += 4) if (coat.px[i + 3]) { on++; if (coat.px[i] !== coat.px[i + 1] || coat.px[i] !== coat.px[i + 2]) grey = false; }
  is("a coat on one face paints that face, in greys, on a sheet as big as the texture's", grey && on > 0 && on <= 12 * 10 && skin.w === coat.w && skin.h === coat.h);
  is("a body's file names its paint", R.json("body_rigs/t.json").paint === "void_reclaimer:textures/entity/t_paint.png" && R.json("body_rigs/t.json").grounded === true);
  is("no coat, no paint layer", !files(plate({}))["textures/entity/t_paint.png"]); }
// how far apart two solids stand, and what clearance.js tells of a part on a body that moves
{ const G = require("./geom.js"), box = (at, size, rot = [0, 0, 0]) => G.solid(G.turn(at, rot), at.map((v, i) => v - size[i] / 2), size), near = (a, b) => Math.abs(a - b) < 1e-6, cube = box([0, 0, 0], [2, 2, 2]), S = Math.SQRT2;
  is("side by side, a gap of 1", near(G.gap(cube, box([3, 0, 0], [2, 2, 2])), 1));
  is("half a unit in, the short way out", near(G.gap(cube, box([1.5, 0.2, 0], [2, 2, 2])), -0.5));
  is("corner to corner", near(G.gap(cube, box([3, 3, 3], [2, 2, 2])), Math.sqrt(3)));
  is("edge across edge", near(G.gap(box([0, 0, 0], [2, 2, 2], [45, 0, 0]), box([0, 4, 0], [2, 2, 2], [0, 0, 45])), 4 - 2 * S));
  is("an edge in a face", near(G.gap(cube, box([0, 2, 0], [2, 2, 2], [0, 0, 45])), 1 - S));
  // a head that slides 1.5 back over a chest, and a pack on the chest's back: it stands 1 behind the head, and reaches 0.25 into the chest
  const F = files(m => { m.bone("chest", "root", [0, 5, 0]); m.c("chest", "iron", [0, 5, 0], [8, 10, 6]); m.bone("neck", "chest", [0, 10, 0]); m.bone("head", "neck", [0, 13, 0]); m.c("head", "brass", [0, 13, 0], [4, 6, 6]); m.bone("hatch", "chest", [0, 5, 4]); m.c("hatch", "copper", [0, 5, 3.5], [3, 3, 1]); m.bone("knob", "chest", [6, 20, 0]); m.c("knob", "brass", [6, 20, 0], [2, 2, 2], { free: "it stands off the head by a corner" }); },
    { rig: { when_empty: { pack: ["hatch"] }, section_places: { pack: { bone: "chest", offset: [0, 0, -2.75], yaw: 180 } } }, anim: { stand: { length: 1, bones: { head: { move: { 0: [0, 0, 0], 1: [0, 0, 0] } } } }, slide: { length: 2, bones: { head: { move: { 0: [0, 0, 0], 1: [0, 0, 1.5], 2: [0, 0, 0] } } } } } });
  const P = X.build(K.run({ build(m) { m.c(null, "iron", [0, 0, -0.625], [4, 4, 1.25], { name: "plate" }); m.c(null, "brass", [0, 4, -2.25], [4, 6, 2], { name: "mast" }); } }, "pk", "section")); if (P.errors.length) throw new Error(P.errors.join()); Object.assign(F, P.files);
  const R = V.reader(F), b = { id: "t", R, M: R, rig: R.json("body_rigs/t.json"), geo: R.json("geo/entity/t.geo.json")["minecraft:geometry"][0], A: R.json("animations/entity/t.animation.json").animations }, L = require("./clearance.js"), m = L.measure(b, "pk", { n: 8 }), [still, slide] = m.moves, h = L.measure(b, "head", { n: 8 });
  is("a pack: what it touches at rest, its hatch left out", Object.keys(m.rest).join() === "pk|chest" && near(m.rest["pk|chest"], -0.25), m.rest);
  is("a pack beside a still head", !still.into.length && still.near && near(still.near.d, 1) && still.near.pair === "pk|head", still);
  is("a head that slides into the pack, how deep and when", slide.into.length === 1 && near(slide.into[0].d, -0.5) && slide.into[0].t === 1 && slide.into[0].pair === "pk|head", slide);
  is("its report says so in words", L.report(b, "pk", { n: 8 }).lines.at(-1).includes("0.50 in: pk and head at 1.00 s") && near(L.report(b, "pk", { n: 8 }).deep, 0.5), L.report(b, "pk", { n: 8 }).lines);
  const k = L.measure(b, "knob", { n: 8 }).moves[0].near; is("the nearest place is measured across a corner, 3 over and 3 up", k && k.pair === "knob|head" && near(k.d, 3 * S), k);
  is("a bone of the body is not measured against the one it hangs on", h.moves.every(v => !v.near || v.near.pair !== "head|chest") && !Object.keys(h.rest).some(p => p.endsWith("|chest")), h); }
process.exitCode = bad ? 1 : 0; console.log(bad ? bad + " BAD" : "all well");
