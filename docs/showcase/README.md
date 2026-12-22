# The showcase world

A world that shows everything the mod has, built by `/void_reclaimer showcase build` (the owner's plan of 2026-11-04). It is built from the mod's own code, so building it again brings it up to date. Every exhibit stands idle: Create's creative motors are stopped at 0 RPM (scroll one up to start its machine), and fuel, Forge Energy and inputs wait in a supply chest under a Holo Projector label that says what to do.

## Commands
- `showcase build [all|hub|<wing>|<exhibit>]` builds it, a little each tick; a big build takes minutes. Building again clears the exhibit's room first.
- `showcase tour [next|prev|hub|<wing>|<exhibit>]` goes there and reads you its label.
- `showcase kit [<body>]` gives every milestone, full dust and energy and a full body (a Mech unless you name one of the bodies `body preset` takes). It is your choice: without it you play as a fresh survival player.
- `showcase run <exhibit>` starts a built factory exhibit all at once, as its label tells you to: its motors scrolled up and its inputs fed (not from its supply chest, which stays full), for a quick look without the steps. `showcase build <exhibit>` puts it back idle.
- `showcase what` names the block you look at in a gallery of the blocks hall (within 32 blocks) and lights its name in yellow on the projector behind it, so a hall of 40 blocks reads without counting along; the last block asked about stays lit.
- `showcase list` says what is built, by which version, and what the builder is doing; `showcase cancel` drops every build.

Build it in a fresh world: wrecks, asteroids and clouds come from the seed, and the Earth wing heals a sector.

## Where things are
- Deep space, from (-48 000, 600, -48 000): one row per wing, 320 blocks apart along z, the hub at the west end of the first row. Slots are 64 blocks along x (`ShowcaseGrid`).
- Earth: its exhibits stand in their sectors; the deep space portal is in the Earth row.

| Wing | Row | Page |
|---|---|---|
| Hub | 0 | [hub.md](hub.md) |
| Blocks | 1 | [blocks.md](blocks.md) |
| Factory | 2 | [factory.md](factory.md) |
| Ships and stations | 3 | [ships.md](ships.md) |
| Bodies and remote control | 4 | [bodies.md](bodies.md) |
| Deep space | 5 | [space.md](space.md) |
| Earth | 6 | [earth.md](earth.md) |

## Adding an exhibit
1. A class in its wing's package under `debug/showcase/` implementing `Exhibit`: an id (unique, `[a-z0-9_]+`), its wing, a free slot (and span), its room (`bounds()`, tight: every chunk in it loads), its label (at most 8 lines), its supplies, and its `plan()`.
2. Add it to the wing's list (`BlocksWing.exhibits()` and so on) and a row to the wing's page. `ExhibitsListedTest` fails without the row.
3. Its GameTest comes for free: `ShowcaseExhibitGameTests` (or `ShowcaseAeroGameTests` for an exhibit with Sable ships) builds it twice and checks its label, its chest, that every motor is stopped, its own `check()`, and that the second build is the same. Run `tools/gametest.sh main ShowcaseExhibit`.

Rules for a plan:
- Reuse the mod's code: Ponder structures (`plan.rig`), the assembly code (`plan.assemble`, `StationAssembly`, `LaunchComplex`, `SpireAssembly`), `BodyHost.shellAt`, `Relics.build`.
- Built idle: no motor turning, no tank or buffer filled unless the exhibit can't be seen otherwise; what it needs goes in `supplies()`.
- Ships are named with `site.shipName(n)` and entities are spawned with `plan.spawn`, so a rebuild removes the old ones.
- Text is plain: no lang keys.
