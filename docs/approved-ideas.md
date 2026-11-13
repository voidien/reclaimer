# Approved ideas

The owner answered the ideas page on 2026-11-07 (164 ideas). What is still to build is here, by area, taken out of
`PROGRESS.md`'s "Ideas for the owner"; ideas answered No were dropped. Strike or remove a line when it lands.

## Build it

### Art and Ponder


### Balance, design and lore


### Debug tools

- (i036) Art for the globes (from the holo-displays work). The pin half was built on 2026-11-13: CC `pin(x, y, z)`.
- (i072) **`/vrphoto screen` working version (the owner chose it, 2026-11-12):** a server command that opens a working screen on made-up data. Today the pictures' buttons do nothing: the client builds a menu with an id the server never hands out, so a click cannot touch a real inventory. `debug use <pos>` already opens a real block's menu. Built (`debug screen NAME [pos]`, `debug/DebugMenus`): the Fabricator, both Gravity Generator pictures, the Artificial Mass, the Probe Launcher, the Station Core and the Station Anchor, each on a real block. Left: the Monolith (a village round it) and the Shell Picker (a seat with shells), which need that scene built; the Backup Core's screen has no menu.

### Drones and machines


### Earth and endgame


### Saves, code and extension points

- (i034) **An event just before a pulse is paid,** so addons can change or cancel its cost. (Its other half, a sector held by one tower from the start of its charge, is built: `Spires.heldByOther`, the "one tower at work per sector" rule in `terraform/SpireBlockEntity`.)
- (i144) **One shared helper for "a list of stacks kept as saved"** (the reviewer's idea). Partly done (2026-11-13): `registry/SavedStacks` reads strictly and keeps, writes back and drops kept stacks for the six blocks and the link and railgun reads (`keep-unread-items`, `keep-unread-reads`). The body's own kept list (`BodyData`) and `ModCodecs.keepingUnread` still keep theirs their own way.
- (i189) **Put an api type in front of the last game type still leaked (2026-11-07; three done 2026-11-12 and 2026-11-13).** `api.body.BodyParts` and `api.dust.DustView` now stand in front of `BodyData` and `DustData` (`API_VERSION` 2), and `OnlineSystems.Kind` moved into the api as `api.body.SystemKind` (`API_VERSION` 3). Left: `BodyStats`, which `BodyStatsEvent` hands out and takes (a record an addon builds to replace the stats, so it moves into the api rather than get an interface; 21 files). Then an addon can handle every api event against the api jar alone.
- (i112) **One per-player cache helper** cleared on logout and server stop, replacing scattered static maps. Not built for now (2026-11-13): the T14 checked every static per-player map (Wear, CCEventBridge, BackupCores, Collectors, Outboxes, ObjectivesSync, Links, BodyUplink, ShipCrash, Fracture, Speedway, DebugAttractor, DebugStill), and each is cleared on logout or server stop except `Wear.GATHERED`, which is documented as harmless to lose. So the helper would tidy the code, not fix a leak. The owner kept it here, unbuilt, with this finding beside it (Running page, 2026-11-13).

### Ships and stations

- (i007) **A power line in the hull (idea):** lights far from a battery each need a cable today. A "wired" plate or a thin conduit block that carries Forge Energy through a ship's hull would make lighting a big ship one connection. It would also feed thrusters and Relays. **The owner (audit, 2026-11-13): both, the wired plate first, then the conduit; the T14's.** C&A's wires already exist; the plate carries FE through a hull.
- (i040) **A full burner throws a light balloon to the ceiling (T14 flew one, 2026-11-02):** 422 blocks of mass 120.8 left the ground in under a second, reached 20 blocks a second by 3 s, and went from y 117 to 308 in 11 s, with over 4 times the lift it needs. There is no gentle climb unless the player trims the signal. Balance to decide. **The owner (audit, 2026-11-13): lower the burner in the pack's config,** not in code: the T14 measures and proposes a number, which goes in `README.md` "Recommended settings" and `docs/pack/defaultconfigs/aeronautics-server.toml`.
- (i041) **Propellers push little:** thrust 96 at 64 rpm moved that 120.8 mass ship only 0.7 blocks a second. Nobody knows why yet.
- (i042) **Slow spins stop by themselves:** a ship under about 8 to 13 degrees a second stops dead about 2 s after the last torque, even with the RCS lock off, likely Sable putting the body to sleep. So "lock off keeps spinning" isn't true at low speed. Likely fixed since by `ship/motion/ShipKeeper`, which keeps a slow ship moving; one GameTest at 0.2 rad/s would close it.
- (i045) **Mending ship blocks:** the Repair Arm can't, because a ship block has no condition. It would need a record of what a crash broke, near Sable #1636.
- (i066) **Passengers at speed (from the T14):** anything else riding a fast ship stalls as the camera did, since a client won't tick an entity in a chunk it doesn't have yet. The camera fix covers only the pilot.
- (i084) Gravity: send the server's field list to clients in a payload, to settle the view-distance and non-ticking-chunk gaps and ship-pose lag together.
- (i089) Sable spike: frame rates were measured with software rendering only. `scene heavy` and a photo-mode shot (its facts now start with the frame rate) on your own machine would give real numbers in a minute.
- (i100) The Helm doesn't command Create Propulsion's thrusters (they aren't `ThrusterLike`); an adapter would let one Helm fly a mixed ship. **Not built for now (2026-11-13):** the way in is Propulsion's own CC control (`AbstractThrusterBlockEntity.setControlMode(PERIPHERAL)` and `setDigitalInput(0..1)`, MIT, public), but Propulsion saves both `ControlMode` and `DigitalInput` with the block. A Helm that switched a thruster over would leave it firing at its last throttle after a crash or a save mid-flight, until something set it back; doing it safely needs a saved list of the thrusters the Helm took, put back on load, or a mixin into Propulsion's `read`. Your call (Running page row `n1113j-i100-not-built`).
- (i113) **The sweep's `fast()` counts spin:** a long spinning ship's tips can pass through walls unswept today.
- (i150) **A touch test in place of `STOP_SHARE`** (the reviewer's): after the step, check whether a hull block's box, grown by a little and a tick at its speed now, overlaps the block met. A ship braked to a stop 0.3 short isn't touching. It needs no Sable callbacks and would remove the known limit.

### Tests and CI

- (i021) **Load all test chunks before a batch:** `setChunkForced` loads a chunk inside each test's start, which starves fresh-world runs. Doing it once up front could shorten runs and even out when tests begin.
- (i088) Sable spike: run `tools/gametest.sh main bench` weekly, like the old slow-chunks job, so a change that makes ships costly shows up as a number. First baseline: 2026-11-13, the T14, `main` at 24147733 (`docs/progress/ship-cost-baseline.md`). **The owner (audit, 2026-11-13): both,** a lane in `tools/ci-local.sh` and a weekly timer on the T14.

### UI and HUD

- (i005) **Boot only when the synced log grows (2026-11-07, from the review):** today the boot plays at a new frame or sensor in this session, the row at the first time ever, so two sensors fitted at once boot once and log twice, and one fitted and removed within a second boots with no row. Playing the boot only when the synced `online_systems` grows would make boot and row match one for one.
- (i078) **Jade sits top-centre by default, where our HUD markers can be** (a WRECK marker sat under it in tonight's checks). A player can move Jade; we could say so in a README line, or leave it.
- (i079) **Jade Sable Compat (MIT, client only)** makes Jade see blocks on Sable ships. Not a dependency; worth a line in any modpack list we publish.

### Workflow and tools


## Waiting on the owner

Approved, but not built until the owner says more (audit, 2026-11-13).

- (i010) **Printing on a preset Mech runs out of energy (T14's measure):** 3.3 cells a second lasts under a minute, then about 2. A pylon is about 28 minutes on a preset Mech, near two hours for four. A cheaper print, or printing as the Replicator charges, would close the gap with the 13 minutes the docs quote at full power. **The owner chose "print as the Replicator charges, no stop-and-wait" (2026-11-12).** Not built: what to change is unclear, since a print use (`GhostPrint.use`) already runs at the recharge rate once the buffer is empty; the two readings I see (a rate that never refuses, or a queued Replicator job) were a question on the Running Decisions page, and the owner answered "leave it as it is until I say more" (2026-11-13).

## Later

### Art and Ponder

- (i080) **Ponder scenes still missing:** of the machines, only the Airship Propeller, which works as Aeronautics' propellers do (not checked whether Aeronautics has a scene for those). Of the rigs, the assembly and heated mixer ones are scenes now; the press, fan, millstone, crusher and deployer rigs aren't, since Create's own scenes teach those machines and our recipes on them hold no surprise. Monolith Stone is dark on Ponder's dark background; art for it would read better.
- (i094) The Electrolyzer's Ponder scene says "Pipes fill it with Water" and "Pipes draw the gases off", but Create's pipes move nothing without a pump; the scene could show the two pumps this exhibit uses.
- (i096) The `assembly` rig's belt runs west at the 64 RPM its test starts with, and the test turns it round; a rig whose motor turns the right way at a positive speed would make its Ponder scene and a player's copy simpler.
- (i097) The `assembly` rig makes one step a pass, so its Ponder scene could show the one-pass line this exhibit builds from the recipe.
- (i098) The `chemical_thruster` Ponder rig says "pipes fill it with fuel", but a pipe from a tank moves nothing without a pump. Worth a pump in the rig and the scene, or a bucket-fill on the Chemical Thruster itself (right-click with a fuel bucket), which would make a first ship much easier to fuel.
- (i181) **Models for the 28 invisible modules (2026-11-07):** 28 fitted modules, the sensors, compressors, plating and cores mk3/mk4 among them, work but draw nothing on the body. The art page's "Missing module models" section runs them all as Blocky Lite drafts for $3.04 (about $14 with Blocky). I would check each in game as it comes in.

### Balance, design and lore

- (i017) **More cores than logs:** with ten logs and a wreck every 2,000 blocks a long game finds more cores than logs. More logs, or some use for a spare core, would fix that.

### Ships and stations

- (i038) **Hazards:** Sable already hurts a living entity a ship strikes at about 13 blocks a second or more, so a player's body and a shell can be hurt today. Whether that stays is part of the hazards discussion; see "Collision damage on Sable" in `docs/design/ships-and-stations.md`.
- (i060) **One ship broke up in flight and it hasn't happened since:** at 100 b/s, about 1,000 blocks out, a test ship split into four and left its pilot behind. Three more flights of 3,000 blocks each didn't repeat it, with the dampener on and off. That one run flew down a line earlier test ships had been left on, and ships are meant to break when they hit each other, so a leftover ship is the likely cause. That is not proven: the run had no logging.

### Tests and CI

- (i093) A Ponder-style "start it" button for exhibits: a lever or a `/void_reclaimer showcase run <exhibit>` that scrolls its motors up and feeds it from its chest, as `FactoryRunGameTests` does, for a quick look without the steps.

### UI and HUD

- (i053) **Drifting purple specks in deep space:** blotchy particles drift around a body in deep space, seen in many shots, in front of walls too. They are not weather (calm at the time), not a mob effect (none active), not a worn body (a new one has them) and nothing in our code spawns them. Earth's white ones are Acid Drizzle. They come and go, and they are real particles: with none alive, none show. They didn't appear when `/vrphoto particles` was first run, so what makes them is still unknown. That command names them by class the next time they do.
- (i073) **The GUI kit has one button picture.** A hover or pressed version from RD would read better than shades. An empty version of its progress bar would let the Replicator's queue bars use it.
- (i185) At GUI width 640, Jade's lines run off the right edge.

### Workflow and tools

- (i069) A Forgejo Actions runner (`forgejo-runner`, on the Omen or the T14) would run `.github/workflows/build.yml` almost as it is: Forgejo reads `.github/workflows`. Then `tools/ci-local.sh` goes back to being a by-hand tool and CI runs on its own again.

## Build it,Later,No

### Workflow and tools

- (i130) **The decisions mod could warn about a page it won't watch.** It watches a page only if its code uses the `answers` collection and lists its questions in `const SECTIONS=[...]`. The first version of today's page copied the older Fabricator page (`picks`, `GROUPS`), and `/decisions` silently said there were no pages. A line on publish ("this page has `db` but no `answers` collection, so it isn't watched") would catch it.
