# The model kit

One spec file a model; one command makes the game's files, checks them and draws a still from those files.

    K=tools/art/models/kit        # from the root of a checkout
    node $K/check.js storm_scanner            # or 'module/core_*', 'block/*'; exit 1 if any is refused. Under a second each
    node $K/sheet.js /ABSOLUTE/OUT.png 'module/*' 'shipped:*' [--cols 8] [--cell 185] [--each]   # contact sheet; shipped: = the game's own modules
    node $K/truth/truth.js 'module/core_*'    # loads the files in GeckoLib and Minecraft themselves; once, on a finished batch

Write `tools/art/models/specs/{module,section,block,entity}/ID.js` (the file's name is the id; a name starting with `_` is shared code for a family, `require` it). The files land in `build/model-kit/out/` as under `assets/void_reclaimer/`, the still in `build/model-kit/stills/KIND/ID.png`: **Read it, fix, run again, at least twice.** A refused model leaves no files in `out/`; its still is drawn anyway, marked "refused". When several builders share the kit, none edits `kit/` (report what is missing) and each runs only its own ids. `example` is a throwaway.

A finished model goes into the game with its spec, in one change: copy its files from `build/model-kit/out/` to `src/main/resources/assets/void_reclaimer/`. `node tools/art/models/test_models.js` (in `tools/verify.sh`) then holds the two together: never edit an exported file by hand, change the spec and export again.

**The still:** front, back and right side; beside thruster_mk2 (or in a one-block outline); three sizes as seen in the game, on black, front and back; the texture (and the accent mask); a row of frames for each animation. If the smallest one on black is a blob, the silhouette is wrong: fix the shape before the paint.

## Axes and size
16 units a block. Up +Y, **front -Z**, +X the model's own right (on the left of the front still). It stands on y = 0, middle at x = z = 0.
- **module**: about 4 x 4 x 3 units, 4 texels a unit, foot touching y = 0 near the middle (that is its mount). The working face (lens, drill tip, thruster nozzle, dish) looks to the front, as on the shipped ones. Bones `ID` and `ID_mount` are made for you.
- **section**: a part of a body with a model of its own, such as the Diver's packs: any size, 1 texel a unit as the Diver has. 0 0 0 is the point where the body's rig plugs it in (`section_places`), so something must be there. A pack: the middle of its back plate, on the hatch's face, standing out to the front (-Z here, +Z in the file). One bone `ID` is made for you.
- **block**: x, z from -8 to 8, y 0 to 16 (may reach -16..32 in the JSON's own units: 24 out from the middle, y -16 to 32); 1 texel a unit. A cube turns about ONE axis, by 22.5 or 45 either way. The front is north.
- **entity**: any size, 2 texels a unit (`density: 1` for big ones). Bones `ID` and `root` are made for you. In the file it looks to +Z like the mod's others, so its renderer needs the half turn HelperDroneRenderer has. Use this kind for a multiblock drawn as one model too, with a low density (`0.5`, `0.25`) so its paint fits.

## A module, whole (specs/module/example.js)
```js
// A throwaway: a small pressure pump. It shows most of the kit once; copy the shape of the file, not the pump.
module.exports = {
  about: "a pressure pump: a dial in front, a cog that turns on its right side, a sensing eye on top",
  tier: 2,                                                      // 1 rusted and patched, 2 worn, 3 as 2 (say more with brass and light)
  build(m, P) {
    // foot: stands on y = 0, on the module's mount bone (null)
    m.c(null, "iron", [0, 0.25, 0], [3.2, 0.5, 2.8], { name: "foot" });
    m.c(null, "brass", [0, 0.65, 0], [2.6, 0.3, 2.2], { name: "collar" });
    // body: the dial is painted, the rim round it is real
    m.c(null, "andesite", [0, 1.9, 0], [2.2, 2.2, 1.8], { name: "body", paint: { back: [P.grille({ u: 2, v: 2, h: 5 })], left: [P.seam("h", 0.5), P.rivets()], right: [P.rivets()] } });
    m.ring(null, [0, 1.9, -0.95], 0.8, 0.3, 0.26, "z", "brass", { name: "rim" });
    m.c(null, "iron", [0, 1.9, -0.95], [1.4, 1.4, 0.2], { name: "dial", paint: { front: [P.fill("iron:1"), P.pixels(0, 0, ["..mm..", ".....a", "m...am", "...a..", "..b..."], { m: "metallic:4", a: "amber:3", b: "brass:4" })] } });
    // cap and eye: cyan, because it senses
    m.c(null, "iron", [0, 3.15, 0], [2.5, 0.4, 2.1], { name: "cap" });
    m.drum(null, "brass", [0, 3.5, 0], 0.62, 0.5, "y", { name: "eye seat" });
    m.c(null, "cyan", [0, 3.9, 0], [0.75, 0.6, 0.75], { name: "eye", paint: { top: P.fill("cyan:5") } });
    // a pipe on the left: out of the body, down, into the foot
    m.pipe(null, "copper", [[-1, 2.5, 0.3], [-1.55, 2.5, 0.3], [-1.55, 0.35, 0.3]], 0.42, { collar: "brass", name: "pipe" });
    // the cog has a bone of its own at its axle, so it can turn
    m.bone("example_cog", "example_mount", [1.1, 1.9, 0.1]);
    m.cog("example_cog", "brass", [1.35, 1.9, 0.1], 0.95, 0.3, "x", { name: "cog" });
    m.c("example_cog", "iron", [1.4, 1.9, 0.1], [0.7, 0.36, 0.36], { name: "axle" });
  },
  anim: { idle: { length: 4, yaw: 40, bones: { example_cog: { rot: { 0: [0, 0, 0], 4: [360, 0, 0] } } } } },
};
```
## A block (from specs/block/example.js)
```js
module.exports = {
  about: "a hopper ...", particle: "andesite",                 // particle: the metal of its break dust; json: { display: ... } goes into the file as is
  build(m, P) {
    m.box(null, "iron", [-8, 0, -8], [16, 3, 16], { paint: { sides: P.rivets({ every: 4 }) } });    // box: from its lowest corner
    m.box(null, "andesite", [-6, 3, -6], [12, 8, 12], { paint: { left: P.grille({ u: 3, v: 2, w: 6, h: 4 }) } });
    m.box(null, "brass", [-8, 12, -8], [3, 3, 16], { mirror: true });                                // and its twin at +X
    m.part("fan");                                             // a piece the game turns: its own file, ID_fan.json, same texture. No animation in a block
    m.c("fan", "brass", [0, 7, -6.8], [6, 1.2, 0.3], { rot: [0, 0, 22.5] });
  },
};
```
## An entity (from specs/entity/example.js)
```js
module.exports = {
  about: "a survey buoy ...", density: 2,
  build(m, P) {
    m.bone("hull", "root", [0, 8, 0]);  m.drum("hull", "andesite", [0, 8, 0], 4, 7, "y");
    m.bone("dish", "hull", [0, 12.5, 0]);  m.c("dish", "iron", [0, 12.6, 0], [1.2, 3, 1.2]);         // bone(name, parent, pivot, rot at rest)
  },
  anim: { idle: { length: 6, bones: {                          // seconds. rot degrees and move units are added to the rest pose; scale; all on the bone's pivot
    dish: { rot: t => [0, 40 * Math.sin(t * Math.PI / 3), 0], step: 0.5 },                             // a function, keyed each step seconds
    hull: { move: { 0: [0, 0, 0], 3: [0, 0.8, 0], 6: [0, 0, 0] }, ease: "easeInOutSine" } } } },       // or keys. yaw: 40 on an animation turns its frames in the still
};
```

## A section (from specs/section/runner_pack.js)
```js
module.exports = {
  about: "a pack ...", tier: 1, apart: ["bot", "crate"],        // apart: bones the game hides or draws by themselves: each must hang together alone, and the rest without them
  build(m, P) {
    m.c(null, "iron", [0, 0, -0.5], [6, 6, 1], { name: "back plate" });                              // its back lies on the hatch, at z = 0
    m.bone("bot", "runner_pack", [0, 4, -4.6]);  m.c("bot", "brass", [0, 4, -3.4], [3, 3, 4.8]);
    m.bone("crate", "bot", [0, 4, -7]);  m.c("crate", "tan", [0, 4, -7], [2, 2, 2.6]);
  },
};
```
The game plays no animation of a section, so it holds none (refused): code turns its bones. To see it on its body, `node $K/frames.js diver_mk1 OUTDIR idle --n 1 --cell 460 --views 0,90,148,180 --section pack=runner_pack`, with `--without bot` (the bot is out) or `--only bot`. The body must be exported too, or give `--game`.

**Does it clear the body it is on?** `node $K/clearance.js diver_mk1 waker_pack --game --wear cogwheel_crown` measures a section, or a bone of the body and what hangs on it (`helm`, `foot_l`), against the rest of the body and its modules in every animation: clear and the nearest place, or how deep it goes in, with the two bones and the second. Run it on both marks of a body for every new part. `--max 0.5` makes more than that a failure; `--n 32` looks at more moments. Units are the body's file's: 1 is the size class's scale / 16 of a block (0.0425 on the Diver). What touches at rest (a plate on its hatch) is told once, and in a move only when it goes deeper.

## Calls
- In the spec: `worn: true` lets a module lie on its body with no foot: trim, a bone under the module's own for each body that wears it (`module/brass_trim.js`).
- In the spec: `home: "block"` puts an entity's files (and its geometry's name) under `geo/block`, `textures/block` and `animations/block`: for a block drawn by a GeckoLib block renderer, as the Helm is.
- Two marks of one body, and moves worked out rather than keyed by hand: `specs/entity/_knight.js`, its moves in `_knight_moves.js` (feet solved to stand still on the ground at the game's own pace, a cape pushed clear of the legs, `coat` set texel by texel in a paint helper: `c.t[i].coat`, a grey from 1 to 255). `node tools/art/models/kit/frames.js ID OUTDIR` draws every animation of a body as a contact sheet with its modules on: look at it.
- `m.c(bone, material, middle, size, opt)`, `m.box(bone, material, lowCorner, size, opt)`; bone null = the mount or root.
- `m.ring(bone, middle, r, width, thick, axis, materials, opt)` eight-sided hoop, hole along the axis; a list of materials goes round, null leaves a gap. `m.drum(bone, mat, middle, r, length, axis, opt)` solid. `m.cog(bone, mat, middle, r, width, axis, { fine: 16 teeth })`. `m.pipe(bone, mat, points, thick, { collar: "brass" })`, each step along one axis. All fit blocks too.
- opt: `rot` degrees about x, y, z (about its middle, or `about: [x,y,z]`); `grow` all sides out; `mirror` a twin at -X; `paint`; `plain` no rivets by themselves; `tier: 1` or `[2,3]` only at that tier; `seed` another scatter of wear; `skip: ["back"]` leave a face out; `free: "why"` may float; `coat: true` (or a list of faces) takes the player's paint; `name` for the messages.
- **A paint layer** (entities only): a cube's `coat` writes `textures/entity/ID_paint.png` beside the texture, the same size and layout: see-through where nothing is painted, neutral greys where paint shows, and the game multiplies those by the player's colour. Only the metal's own texels take it, so rust, rivets and lamps on the plate stay bare; a light refuses it. Paint a fifth to a third of what is seen: plates, never joints, cloth or glass.
- **A body** (entities only): `rig: { sockets, socket_parts, when_empty, section_places, mounts, layers, poses, grounded, yaw ... }` in the spec writes `body_rigs/ID.json` (`file: "mech"` in it: `body_rigs/mech.json`, for a body whose model has another name) with the model, texture, paint and animation files filled in. A bone or an animation it names and the model lacks is refused.
- **Materials** (all drawn in stills/kit/paint.png): andesite iron brass copper tan plain pit; rusty scrap primer (Mk I); glass, clearglass (blocks only); dust ice metallic carbon; lights cyan hot flame, and lamps amber red ember green. Your own: `m.mat("sail", { ramp: [six "#RRGGBB", dark to light], b: 3 })`; add `glow: 1` for a light.
- **Paint**: `paint: { front | back | left | right | top | bottom | sides | ends | all: helper or [helpers] }`. Texels from the face's top left as you look at it; negative counts from the right or bottom; top and bottom as seen by one in front. A face is `round(side x density)` texels, so a dial wants a side of 5 texels or more. Colours: `"brass"`, `"brass:5"` (step 0 dark to 5 light), a bare number (a step of the face's own metal), `null` a hole.
  Edge light, wear and corner rivets come by themselves. Helpers: `rivets({inset, every, mat}) bolt(u,v,mat) seam("h"|"v", at) grille({u,v,w,h,step,dir,hole}) pit(u,v,w,h) panel(u,v,w,h,mat,deep) band(at,size,mat,dir) hazard(at,size,dir) coil(step,dir) teeth(step,dir) dial(u,v,r,{turn,rim,face,needle}) lens(u,v,r,mat) window(u,v,w,h) lamps(u,v,n,{every,on,mat,dir}) gauge(u,v,w,h,fill,mat) screen(u,v,w,h,{step,dots}) scorch(edge,depth) rust(share) tread() fill(colour) pixels(u,v,rows,{char: colour})`, or your own `c => { c.set(u,v,col); c.add(u,v,+1); c.rect(...); c.w; c.h }`.
- **Tier**: `tier: 1` rusts andesite, iron and tan and dulls brass; 2 and 3 are clean, so tell 3 and 4 apart by shape: more brass, a bigger light, another ring.

## Lights
Cyan, hot and flame go on a module's or a section's accent mask: in the game they burn at full brightness in the player's accent colour. Amber, red, ember and green don't: they are lit like paint. In a block a light must be a cube of its own of a glowing material (that element shines in the dark; painted lamps don't). An entity has no glow layer yet.

## What is refused, and the way out
- **flicker**: two faces in one plane, overlapping. `grow: 0.05` on one, or sink one 0.05 into the other. Rings, drums, cogs and pipes already avoid it within themselves.
- **floats free**: give it a stalk or bracket; touching along an edge is not enough. Also checked at three moments of each animation.
- sides under 0.1; block turns or reach the JSON can't hold; paint that won't fit the sheet (module and section 64x64, 128 at most; block 64x64; entity 256x256); a loop that ends elsewhere than it began; see-through paint on a module, section or entity; a section with nothing at 0 0 0 or with an animation.
- "look at" lines are advice. Faces buried in another cube of the same bone are left out by themselves.
