# Approved ideas

The owner answered the ideas page on 2026-11-07 (164 ideas). What is still to build is here, by area, taken out of
`PROGRESS.md`'s "Ideas for the owner"; ideas answered No were dropped. Strike or remove a line when it lands.

## Build it

### Art and Ponder


### Balance, design and lore


### Debug tools

- (n1115c-debug-held-why) **`debug held` names what holds a body:** a gravity field, the Mag Boots or a ship's spin (today a spin's hold reads as a field's). Your answer (2026-11-15): build it in a session you attend.
- (i036) Art for the globes (from the holo-displays work). The pin half was built on 2026-11-13: CC `pin(x, y, z)`.
- ~~(i072) `/vrphoto screen` working version~~ **Closed (your answer, 2026-11-15, `n1114y-i072-monolith`):** built as `debug screen NAME [pos]` (`debug/DebugMenus`); the Monolith's working screen is the debug village route, and the Backup Core's screen has no menu.

### Drones and machines

- ~~(t14-body-dust, t14-owner-recipes, t14-motor-dust-price, t14-components-fork) **Fabricator and component follow-ups (the T14's; your answers, 2026-11-15):** only the player who placed the Fabricator pays a job's dust from nearby; a computer may also use the Fabricator's milestone recipes once its owner has reached the milestone; a Motor's Metallic drops by what an alloy is worth now; the reprice gives an item one row with two prices, dust only and with components.~~ **Built (2026-11-15):** only the placer pays (`fabricator-placer-dust`, 0228e17fc); a computer uses its placer's learned recipes and milestones (`fabricator-owner-recipes` 5be7415d0, `fabricator-owner-milestones` 1fa5e27ad); the Motor's Metallic fell (`fabricator-motor-price`, 68822a789); one row with two prices (`replicator-two-prices` 50115bc0e, its screen and JEI `replicator-two-prices-ui` 3cc18ce35).
- ~~(n1114a, n1114b, n1114c-fab) **Fabricator storage and computer jobs (the T14's; your answers, 2026-11-14):** the storage pays first, leaving the body's pockets for flying; a cancelled job gives each item back to where it came from; the screen splits the count, "3 (+12 in storage)"; a computer's job is charged to the Fabricator's FE buffer; a computer may pay dust from the storage, and from a body or shell standing near ("If I am near it, it can pull from a body or shell"); with doLimitedCrafting on, a computer uses the recipes the Fabricator's owner has learned; stock orders may fill the queue, and an order's job draws its energy from batteries ("Pull energy from batteries").~~ **Built (2026-11-14/15), checked against the code by the T14:** all of it (`fabricator-computer-energy` 4bc661699, `fabricator-body-dust` cbfb2af44, `fabricator-owner-recipes` 5be7415d0, `fabricator-orders-fill-queue` eafa85599).
- ~~(f1113-link-how, f1113-link-what, f1113-link-ships, f1113-pay-order, f1113-output, f1113-auto-what, f1113-auto-recipes, f1113-auto-dust, f1113-auto-energy, f1113-queue, f1113-screen, f1113-cc, f1113-order) **Fabricator step 3, the storage system (the T14's; your answers on the Fabricator Step 3 page, https://claude.ai/artifact/GeNdvmWwUKyNj151GSu29x, 2026-11-14, given on its first version):** on a ship or station every container aboard links at once, with no cables; in the world, the containers it touches and a Storage Link cable block that carries the link along (today: touching only). What counts is storage, not machines' slots (chests, barrels, vaults, the Station Core's chest; not a furnace's fuel or a Heater's input), and a tag (`#void_reclaimer:not_linked` on that page) leaves others out; your note: "Maybe an option to output directly into a machine inventory though, as long as is connected". The containers aboard and the body's inventory count, and also a docked ship's containers, through the clamp. The storage pays first, then the body, with a toggle on the screen to use only one. Where finished items go is a choice per Fabricator (the storage, or the output slots). Auto-crafting on request: ask for an item and a count, and the whole tree is shown first and queued all or nothing; and also keep a stock (hold N of an item in storage, crafting more as it runs low). Trees use saved patterns only (many, kept on the block, a Patterns tab). Dust for jobs nobody is there for comes from a block, a tank the Fabricator draws from. Every job needs Forge Energy once storage is linked. A tree is one entry in the queue. A Storage tab: every item with its count, a search, take one or a stack by click, put in by shift-click. Computers as planned, by the T14. The order: links, paying, output, the Storage tab, patterns, trees, computers; then components and the reprice.~~ **Built (2026-11-14/15):** the links, paying, output, the Storage tab, patterns, trees, standing orders, the orders screen and computers (build order step 5, `docs/design/plans.md`). Not built, each kept out on purpose and waiting on your call: the Storage Link cable block (your answer for now: touching only), output straight into a machine, and Forge Energy for a player's own job (`f1113-auto-energy`).
- ~~(n1114c-comp, n1114c-components-inputs, n1114e-reprice-where) **Components (the T14's; your answers, 2026-11-14):** our own Motor and Circuit items ("We need our own motors", "We need our own circuits"), not Crafts & Additions' electric motor or TFMG's circuit board; a Motor takes a Create part (a Shaft or Andesite Alloy); every recipe gets a component version from the very start, the dust-only recipe kept beside it and the component one cheaper ("Make dust only recipes, but component recipes would be cheaper from the start").~~ **Built (2026-11-14/15):** the Motor and Circuit, a component version of every recipe beside the dust-only one, and the reprice (4a-4f, with wreck loot). Not built: which recipes before Expansion take components (default none, `PROGRESS.md` "Decisions pending"); Create machines making components; repair costs.

### Earth and endgame


### Saves, code and extension points

- (i144) **One shared helper for "a list of stacks kept as saved"** (the reviewer's idea). Partly done (2026-11-13): `registry/SavedStacks` reads strictly and keeps, writes back and drops kept stacks for the six blocks and the link and railgun reads (`keep-unread-items`, `keep-unread-reads`). The body's own kept list (`BodyData`) and `ModCodecs.keepingUnread` still keep theirs their own way.
- (i112) **One per-player cache helper** cleared on logout and server stop, replacing scattered static maps. Not built for now (2026-11-13): the T14 checked every static per-player map (Wear, CCEventBridge, BackupCores, Collectors, Outboxes, ObjectivesSync, Links, BodyUplink, ShipCrash, Fracture, Speedway, DebugAttractor, DebugStill), and each is cleared on logout or server stop except `Wear.GATHERED`, which is documented as harmless to lose. So the helper would tidy the code, not fix a leak. The owner kept it here, unbuilt, with this finding beside it (Running page, 2026-11-13).

### Ships and stations

- (n1113v) **The CC track (the T14's; your answers, 2026-11-14), what is left:** item 11's programs still unbuilt (the formation follower, the broken scripts, the lore comments and the treasure disks; the drone scheduler's orders half is not ticked), with a registry later if addons need typed metadata; the Wired plate and Conduit pull as well as push (the rate is Running page row `n1115g-wired-pull`). **Built:** the Relay modem, answer (b): the Relay's first type is "modem" with the old functions as extra methods, so a script that finds the relay by its type breaks by design, and `rednet` works over the relay network (2026-11-16, `RelayModems`, `CCRelayModemGameTests`; its five calls are Running page rows `n1116m-*`); the Dust Collecting Turtle and the Salvage Turtle, item 3's last two upgrades (2026-11-16, `DustCollectorTurtleUpgrade`, `SalvageTurtleUpgrade`; Running page rows `n1116d-*` and `n1116s-*`); the Vessel Sensor's Holo Projector contact display and its `listen()` events; `vr` with `vr survey`, `vr vessels` and `vr mine`, and the `mine` program itself; the sky readout's Dyson build percentage; `roll-call` also lists the Uplink Seats and says "unshielded" (2026-11-15; a Relay cannot name its links, so a `getLinks()` is Running page row `n1115g-rollcall-seats`); `dock`'s, the orbit keeper's, `shelter`'s and `roll-call`'s real-computer GameTests, one through a real disk drive and data core, and `mine` on a real turtle (2026-11-15, `CCRealTurtleGameTests`); `the-count`, a turtle that tends a Cloud Siphon, on a real turtle, and `furnaces`, the station's machines board on a Holo Projector, on a real computer (2026-11-15); `ledger`, a book of what a network's chests and other inventories gained and lost, on a real computer beside two real chests (2026-11-15); `bridge`, the Helm board that `square` was to get as a separate program, with the `vr` library it calls (`require "vr"`), on a real computer beside a real Helm and a real projector (2026-11-15); `status` and `vr status`, the Cortex's readings on a pocket computer (2026-11-15); item 14 (orbit telemetry); item 9, the cortex, as a pocket computer upgrade with the Cortex item (2026-11-15, `CortexPocketUpgrade`, `CCRealPocketGameTests`; the Remote Shell answer: a parked shell's pack never ticks, so item 16 cannot use a pocket computer in it); the Wired plate and Conduit are waterloggable; Solar Core Mk IV is in `tier4_cores`.
- (i045) **Mending ship blocks:** the Repair Arm can't, because a ship block has no condition. It would need a record of what a crash broke, near Sable #1636.
- (i066) **Passengers at speed (from the T14):** anything else riding a fast ship stalls as the camera did, since a client won't tick an entity in a chunk it doesn't have yet. The camera fix covers only the pilot.
- (i084) Gravity: send the server's field list to clients in a payload, to settle the view-distance and non-ticking-chunk gaps and ship-pose lag together.
- (i089) Sable spike: frame rates were measured with software rendering only. `scene heavy` and a photo-mode shot (its facts now start with the frame rate) on your own machine would give real numbers in a minute.
- (i100) The Helm doesn't command Create Propulsion's thrusters (they aren't `ThrusterLike`); an adapter would let one Helm fly a mixed ship. **Not built for now (2026-11-13):** the way in is Propulsion's own CC control (`AbstractThrusterBlockEntity.setControlMode(PERIPHERAL)` and `setDigitalInput(0..1)`, MIT, public), but Propulsion saves both `ControlMode` and `DigitalInput` with the block. A Helm that switched a thruster over would leave it firing at its last throttle after a crash or a save mid-flight, until something set it back; doing it safely needs a saved list of the thrusters the Helm took, put back on load, or a mixin into Propulsion's `read`. Your call (Running page row `n1113j-i100-not-built`). **Your answer (2026-11-14, `n1113j-i100-not-built`):** build it later, with our own saved list of the thrusters a Helm takes over, each reset as it loads; it touches only our own save data, so the reviewer and a full CI after. **Planned (2026-11-15), not built:** what Propulsion offers, its units, its late answer and the saved list are in `docs/design/ships-and-stations.md`, "The Helm over Propulsion's thrusters (i100)"; three calls on the Running page (`n1115f-i100-*`).
- (i113) **The sweep's `fast()` counts spin:** a long spinning ship's tips can pass through walls unswept today.
- (i150) **A touch test in place of `STOP_SHARE`** (the reviewer's): after the step, check whether a hull block's box, grown by a little and a tick at its speed now, overlaps the block met. A ship braked to a stop 0.3 short isn't touching. It needs no Sable callbacks and would remove the known limit.

### Tests and CI

- (i021) **Load all test chunks before a batch:** `setChunkForced` loads a chunk inside each test's start, which starves fresh-world runs. Doing it once up front could shorten runs and even out when tests begin. *Measured 2026-11-16, no code (`docs/progress/i021-measured.md`): a batch's tests already ask for their chunks in the same tick, and a fresh world is no slower; only fetching the next batch's chunks early could save time (up to about 40 s of 210), and that waits on the owner.*

### UI and HUD


### Workflow and tools


## Waiting on the owner

Approved, but not built until the owner says more (audit, 2026-11-13).

- (i010) **Printing on a preset Mech runs out of energy (T14's measure):** 3.3 cells a second lasts under a minute, then about 2. A pylon is about 28 minutes on a preset Mech, near two hours for four. A cheaper print, or printing as the Replicator charges, would close the gap with the 13 minutes the docs quote at full power. **The owner chose "print as the Replicator charges, no stop-and-wait" (2026-11-12).** Not built: what to change is unclear, since a print use (`GhostPrint.use`) already runs at the recharge rate once the buffer is empty; the two readings I see (a rate that never refuses, or a queued Replicator job) were a question on the Running Decisions page, and the owner answered "leave it as it is until I say more" (2026-11-13).

## Later

### Art and Ponder

- ~~(i080) **Ponder scenes still missing:** of the machines, only the Airship Propeller, which works as Aeronautics' propellers do (not checked whether Aeronautics has a scene for those). Of the rigs, the assembly and heated mixer ones are scenes now; the press, fan, millstone, crusher and deployer rigs aren't, since Create's own scenes teach those machines and our recipes on them hold no surprise. Monolith Stone is dark on Ponder's dark background; art for it would read better.~~ **Built (2026-11-16, `propeller-ponder`):** the Airship Propeller's scene, "Pushing an Airship with a Propeller", whose every line a test has shown. The same night, from the catalog's "Machines with no scene": the Solar Tracker and its Mk II, the Solar Panel, the Steam Turbine, the Asteroid Tug, the Hull Battery, the Station Anchor, the Gravity Generator, Artificial Mass, the Sliding Hatch and the Iris Hatch (`docs/ponder-catalog.md`); only the Fabricator is left there, the T14's. Not built: art for Monolith Stone, an art-list item.
- ~~(i094) The Electrolyzer's Ponder scene says "Pipes fill it with Water" and "Pipes draw the gases off", but Create's pipes move nothing without a pump; the scene could show the two pumps this exhibit uses.~~ **Built (2026-11-16, `ponder-pumps`):** a Mechanical Pump on each side, each turned by a cogwheel and its own motor, and the words say a pump fills it and a second draws the gases off.
- ~~(i096) The `assembly` rig's belt runs west at the 64 RPM its test starts with, and the test turns it round; a rig whose motor turns the right way at a positive speed would make its Ponder scene and a player's copy simpler.~~ **Built (2026-11-16, `assembly-rig-motor`):** the belt's motor stands south of the belt's start, so 64 RPM runs it east; the test now checks that rather than turning it round, the showcase's assembly line uses the rig's motor as it is, and the Ponder scene's belt runs east too (it ran west).
- ~~(i097) The `assembly` rig makes one step a pass, so its Ponder scene could show the one-pass line this exhibit builds from the recipe.~~ **Built (2026-11-16, `assembly-line-ponder`):** a second scene for the Zero-G Precision Frame, "Making a Part in One Pass", on the line the exhibit builds from its recipe (six machines over an eight-block belt); the rig's scene stays first.
- ~~(i098) The `chemical_thruster` Ponder rig says "pipes fill it with fuel", but a pipe from a tank moves nothing without a pump. Worth a pump in the rig and the scene, or a bucket-fill on the Chemical Thruster itself (right-click with a fuel bucket), which would make a first ship much easier to fuel.~~ **Built (2026-11-16, `ponder-pumps`):** the pump in the rig and the scene, the Bio Engine's scene too (it shares the layout). Not built: a bucket-fill on the Chemical Thruster, the other way named here, which would change play and not only the scene.
- (i181) **Models for the 28 invisible modules (2026-11-07):** 28 fitted modules, the sensors, compressors, plating and cores mk3/mk4 among them, work but draw nothing on the body. The art page's "Missing module models" section runs them all as Blocky Lite drafts for $3.04 (about $14 with Blocky). I would check each in game as it comes in.

### Balance, design and lore

- (i017) **More cores than logs:** with ten logs and a wreck every 2,000 blocks a long game finds more cores than logs. More logs, or some use for a spare core, would fix that.

### Ships and stations

- (i038) **Hazards:** Sable already hurts a living entity a ship strikes at about 13 blocks a second or more, so a player's body and a shell can be hurt today. Whether that stays is part of the hazards discussion; see "Collision damage on Sable" in `docs/design/ships-and-stations.md`.
- (i060) **One ship broke up in flight and it hasn't happened since:** at 100 b/s, about 1,000 blocks out, a test ship split into four and left its pilot behind. Three more flights of 3,000 blocks each didn't repeat it, with the dampener on and off. That one run flew down a line earlier test ships had been left on, and ships are meant to break when they hit each other, so a leftover ship is the likely cause. That is not proven: the run had no logging.

### Tests and CI

- ~~(i093) A Ponder-style "start it" button for exhibits: a lever or a `/void_reclaimer showcase run <exhibit>` that scrolls its motors up and feeds it from its chest, as `FactoryRunGameTests` does, for a quick look without the steps.~~ **Built (2026-11-16, `showcase-run`):** `showcase run <exhibit>` for the factory wing's exhibits, through the same `FactoryRuns.begin` the factory run tests start each run with. No lever.

### UI and HUD

- (i053) **Drifting purple specks in deep space:** blotchy particles drift around a body in deep space, seen in many shots, in front of walls too. They are not weather (calm at the time), not a mob effect (none active), not a worn body (a new one has them) and nothing in our code spawns them. Earth's white ones are Acid Drizzle. They come and go, and they are real particles: with none alive, none show. They didn't appear when `/vrphoto particles` was first run, so what makes them is still unknown. That command names them by class the next time they do.
- (i073) **The GUI kit has one button picture.** A hover or pressed version from RD would read better than shades. An empty version of its progress bar would let the Replicator's queue bars use it.
- ~~(i185) At GUI width 640, Jade's lines run off the right edge.~~ **Fixed already (struck 2026-11-16):** the Station Anchor's long line, the one seen running off, was split in two (2026-11-07; the box then showed whole at all 8 GUI sizes), and a Jade box over half the GUI's width is drawn a GUI-scale step or two smaller (`client/hud/OverlayFit`, deb1972c4, 2026-11-11). Left: at GUI scale 1 nothing shrinks, so a box wider than a 640-pixel window would still run off.

### Workflow and tools

- (i069) A Forgejo Actions runner (`forgejo-runner`, on the Omen or the T14) would run `.github/workflows/build.yml` almost as it is: Forgejo reads `.github/workflows`. Then `tools/ci-local.sh` goes back to being a by-hand tool and CI runs on its own again.

## Build it,Later,No

### Workflow and tools

- (i130) **The decisions mod could warn about a page it won't watch.** It watches a page only if its code uses the `answers` collection and lists its questions in `const SECTIONS=[...]`. The first version of today's page copied the older Fabricator page (`picks`, `GROUPS`), and `/decisions` silently said there were no pages. A line on publish ("this page has `db` but no `answers` collection, so it isn't watched") would catch it.
