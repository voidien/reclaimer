# Approved ideas

The owner answered the ideas page on 2026-11-07 (164 ideas). What is still to build is here, by area, taken out of
`PROGRESS.md`'s "Ideas for the owner"; ideas answered No were dropped. Strike or remove a line when it lands.

## Build it

### Art and Ponder

- (n1112y-ponder-drone-hover) **A Ponder scene for the helper drones themselves (your answer, 2026-11-14):** nothing in Ponder teaches what a drone does yet; a drone that flies in, docks and charges fits there. The Charging Pad's scene keeps its hovering drone.

### Balance, design and lore

- (n1114b-module-room) **Cheap modules soak up G-force like armour (your answer, 2026-11-14):** weight a module's share of the G-force by its mass or recipe against its section's.

### Debug tools

- (n1113t-debug-screen) **`debug screen clear` (the T14's; your answer, 2026-11-14):** removes the last block `debug screen` placed.
- (i036) Art for the globes (from the holo-displays work). The pin half was built on 2026-11-13: CC `pin(x, y, z)`.
- (i072) **`/vrphoto screen` working version (the owner chose it, 2026-11-12):** a server command that opens a working screen on made-up data. Today the pictures' buttons do nothing: the client builds a menu with an id the server never hands out, so a click cannot touch a real inventory. `debug use <pos>` already opens a real block's menu. Built (`debug screen NAME [pos]`, `debug/DebugMenus`): the Fabricator, both Gravity Generator pictures, the Artificial Mass, the Probe Launcher, the Station Core and the Station Anchor, each on a real block. Left: the Monolith (a village round it) and the Shell Picker (a seat with shells), which need that scene built; the Backup Core's screen has no menu.

### Drones and machines

- (n1114a, n1114b, n1114c-fab) **Fabricator storage and computer jobs (the T14's; your answers, 2026-11-14):** the storage pays first, leaving the body's pockets for flying; a cancelled job gives each item back to where it came from; the screen splits the count, "3 (+12 in storage)"; a computer's job is charged to the Fabricator's FE buffer; a computer may pay dust from the storage, and from a body or shell standing near ("If I am near it, it can pull from a body or shell"); with doLimitedCrafting on, a computer uses the recipes the Fabricator's owner has learned; stock orders may fill the queue, and an order's job draws its energy from batteries ("Pull energy from batteries").
- (f1113-link-how, f1113-link-what, f1113-link-ships, f1113-pay-order, f1113-output, f1113-auto-what, f1113-auto-recipes, f1113-auto-dust, f1113-auto-energy, f1113-queue, f1113-screen, f1113-cc, f1113-order) **Fabricator step 3, the storage system (the T14's; your answers on the Fabricator Step 3 page, https://claude.ai/artifact/GeNdvmWwUKyNj151GSu29x, 2026-11-14, given on its first version):** on a ship or station every container aboard links at once, with no cables; in the world, the containers it touches and a Storage Link cable block that carries the link along (today: touching only). What counts is storage, not machines' slots (chests, barrels, vaults, the Station Core's chest; not a furnace's fuel or a Heater's input), and a tag (`#void_reclaimer:not_linked` on that page) leaves others out; your note: "Maybe an option to output directly into a machine inventory though, as long as is connected". The containers aboard and the body's inventory count, and also a docked ship's containers, through the clamp. The storage pays first, then the body, with a toggle on the screen to use only one. Where finished items go is a choice per Fabricator (the storage, or the output slots). Auto-crafting on request: ask for an item and a count, and the whole tree is shown first and queued all or nothing; and also keep a stock (hold N of an item in storage, crafting more as it runs low). Trees use saved patterns only (many, kept on the block, a Patterns tab). Dust for jobs nobody is there for comes from a block, a tank the Fabricator draws from. Every job needs Forge Energy once storage is linked. A tree is one entry in the queue. A Storage tab: every item with its count, a search, take one or a stack by click, put in by shift-click. Computers as planned, by the T14. The order: links, paying, output, the Storage tab, patterns, trees, computers; then components and the reprice.
- (n1114c-comp, n1114c-components-inputs, n1114e-reprice-where) **Components (the T14's; your answers, 2026-11-14):** our own Motor and Circuit items ("We need our own motors", "We need our own circuits"), not Crafts & Additions' electric motor or TFMG's circuit board; a Motor takes a Create part (a Shaft or Andesite Alloy); every recipe gets a component version from the very start, the dust-only recipe kept beside it and the component one cheaper ("Make dust only recipes, but component recipes would be cheaper from the start").
- (n1113v3, n1113v7) **Helper drones (the T14's; your answers, 2026-11-14):** drones follow a vessel faster and route round the hull; drone jobs from a computer follow a per-owner rule.

### Earth and endgame


### Saves, code and extension points

- (i144) **One shared helper for "a list of stacks kept as saved"** (the reviewer's idea). Partly done (2026-11-13): `registry/SavedStacks` reads strictly and keeps, writes back and drops kept stacks for the six blocks and the link and railgun reads (`keep-unread-items`, `keep-unread-reads`). The body's own kept list (`BodyData`) and `ModCodecs.keepingUnread` still keep theirs their own way.
- (i189) **Put an api type in front of the last game type still leaked (2026-11-07; three done 2026-11-12 and 2026-11-13).** `api.body.BodyParts` and `api.dust.DustView` now stand in front of `BodyData` and `DustData` (`API_VERSION` 2), and `OnlineSystems.Kind` moved into the api as `api.body.SystemKind` (`API_VERSION` 3). Left: `BodyStats`, which `BodyStatsEvent` hands out and takes (a record an addon builds to replace the stats, so it moves into the api rather than get an interface; 21 files). Then an addon can handle every api event against the api jar alone.
- (i112) **One per-player cache helper** cleared on logout and server stop, replacing scattered static maps. Not built for now (2026-11-13): the T14 checked every static per-player map (Wear, CCEventBridge, BackupCores, Collectors, Outboxes, ObjectivesSync, Links, BodyUplink, ShipCrash, Fracture, Speedway, DebugAttractor, DebugStill), and each is cleared on logout or server stop except `Wear.GATHERED`, which is documented as harmless to lose. So the helper would tidy the code, not fix a leak. The owner kept it here, unbuilt, with this finding beside it (Running page, 2026-11-13).

### Ships and stations

- (n1113h-i099-share) **A ship battery block (your answer, 2026-11-14):** it feeds Forge Energy to everything it touches, the other half of i099 (touching thrusters already pass charge on, 1cc2ed23). A new block: its CC peripheral in the same PR (the `new-block` skill).
- (n1113h-i046-aboard) **The Uplink links from a parked ship again (your answer, 2026-11-14):** today a body aboard any ship is refused (88068fc6); refuse only on a moving ship.
- (n1114c-bh-idle-falls) **Black holes: an idle body is held against a weak pull (your answer, 2026-11-14):** under a quarter of the body's thrust ("Less than 1/4") it is held; stronger, it falls. This is the weak-pull exception to the 11-13 answer that the dampener does not hold a body against a pull.
- (n1114c-bh-fall-cap) **Black holes: no top-speed cap on a fall (your answer):** near a black hole a body's fall is not capped at its top speed, and the server's speed check widens to match (flight validation: the reviewer).
- (n1114d-bh-no-marker) **Black holes: a death marker at the hole (your answer):** a body gone into a black hole leaves a death marker at the black hole, labelled as such.
- (n1114h-bh-pilot-three-r) **Black holes: each vessel's own point of no return (your answer):** the server sends a vessel's acceleration, and the pilot's row marks that vessel's own point instead of three edge radii for every vessel (a packet change).
- (n1114i-bh-tides-nearest) **Black hole tides: harder blocks hold longer (your answer):** in the inner band, Void Alloy hulls last, instead of nearest first.
- (n1114i-bh-tides-vessels-only) **Black hole tides: rock and bodies too (your answer):** rock in the band breaks too, and a body's modules wear in the band.
- (n1113v) **The CC track (the T14's; your answers, 2026-11-14):** the Drilling Turtle costs fuel; the Prospecting Turtle has a cooldown or a fuel cost; the Survey Scanner costs energy or has a cooldown, and costs more or opens later so the module comes first; the Vessel Sensor gets a docked flag from the clamp and needs power, and later a Holo Projector contact display and a `listen()` event for vessels coming into range; write `vr` first, then `vr survey` and `vr vessels`, and a dead-reckoning mine program; the sky readout adds the Dyson build percentage; item 9 starts with the pocket upgrade, after a GameTest answers the Remote Shell question; item 11's other nine programs, with a registry later if addons need typed metadata; a `roll-call` that also lists links and the ion shield's state; `square` gets a Helm board or a station's machines as separate programs, and a `vr` library it calls; the Relay modem is (b), the Relay's primary type becomes "modem" with the old functions as extra methods (scripts that find the relay by its type break); the real-computer GameTests extend to `dock` and the found scripts, plus one through a real disk drive and data core, and `shelter` and `dock` on a Sky Sensor or Helm; item 14 (orbit telemetry) is a go; the Wired plate and Conduit become waterloggable and pull as well as push; Solar Core Mk IV goes into `tier4_cores`.
- (i041) **Propellers push little:** thrust 96 at 64 rpm moved that 120.8 mass ship only 0.7 blocks a second. **Measured 2026-11-14 (`aPropellerSpeedBench`):** mostly our wind. `earth/WindDrift` moves a ship's speed 2% of the way to the wind's each tick, the same for every mass; a 138-mass hull at 64 rpm peaked at 0.65 b/s and was then blown backwards, and with the wind off it was still gaining at 1.2 b/s after 30 s. A 10-mass hull reaches 4.9 b/s with no wind and 2.7 with it. Earth's drag is the other half: two coasts from 5 b/s with the motor still, at mass 10 and 138, lose the same 9% of their speed a second (drag 0.09 in `dimension_physics/ruined_earth.json`), so the drag grows with the ship's mass while the propeller's push does not. **Your answers (2026-11-14):** the wind's pull on a ship scales by its mass, so a light hull drifts as now and a heavy ship barely (`n1114m-i041-wind-mass`); Earth's drag grows with the air as sectors are restored, like the pressure, so a ruined Earth's thin air holds a ship back less (`n1114n-i041-earth-drag`). The drag half first needs a measure of whether the drag can change while the game runs (measure only, never Sable's source).
- (i045) **Mending ship blocks:** the Repair Arm can't, because a ship block has no condition. It would need a record of what a crash broke, near Sable #1636.
- (i066) **Passengers at speed (from the T14):** anything else riding a fast ship stalls as the camera did, since a client won't tick an entity in a chunk it doesn't have yet. The camera fix covers only the pilot.
- (i084) Gravity: send the server's field list to clients in a payload, to settle the view-distance and non-ticking-chunk gaps and ship-pose lag together.
- (i089) Sable spike: frame rates were measured with software rendering only. `scene heavy` and a photo-mode shot (its facts now start with the frame rate) on your own machine would give real numbers in a minute.
- (i100) The Helm doesn't command Create Propulsion's thrusters (they aren't `ThrusterLike`); an adapter would let one Helm fly a mixed ship. **Not built for now (2026-11-13):** the way in is Propulsion's own CC control (`AbstractThrusterBlockEntity.setControlMode(PERIPHERAL)` and `setDigitalInput(0..1)`, MIT, public), but Propulsion saves both `ControlMode` and `DigitalInput` with the block. A Helm that switched a thruster over would leave it firing at its last throttle after a crash or a save mid-flight, until something set it back; doing it safely needs a saved list of the thrusters the Helm took, put back on load, or a mixin into Propulsion's `read`. Your call (Running page row `n1113j-i100-not-built`). **Your answer (2026-11-14, `n1113j-i100-not-built`):** build it later, with our own saved list of the thrusters a Helm takes over, each reset as it loads; it touches only our own save data, so the reviewer and a full CI after.
- (i113) **The sweep's `fast()` counts spin:** a long spinning ship's tips can pass through walls unswept today.
- (i150) **A touch test in place of `STOP_SHARE`** (the reviewer's): after the step, check whether a hull block's box, grown by a little and a tick at its speed now, overlaps the block met. A ship braked to a stop 0.3 short isn't touching. It needs no Sable callbacks and would remove the known limit.

### Tests and CI

- (i021) **Load all test chunks before a batch:** `setChunkForced` loads a chunk inside each test's start, which starves fresh-world runs. Doing it once up front could shorten runs and even out when tests begin.

### UI and HUD

- (n1113g-i016-click-rule) **Block tags for clicks near a ghost (your answer, 2026-11-14):** one tag marks blocks that are always used, one blocks that always print, so a datapack can fix any block the rule (2c83fc9e) gets wrong; in `docs/design/extension-points.md` with a GameTest.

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
