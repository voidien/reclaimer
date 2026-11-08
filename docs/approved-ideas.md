# Approved ideas

The owner answered the ideas page on 2026-11-07 (164 ideas). What is still to build is here, by area, taken out of
`PROGRESS.md`'s "Ideas for the owner"; ideas answered No were dropped. Strike or remove a line when it lands.

## Build it

### Art and Ponder

- (i077) **A Helper Drone in Ponder.** The Charging Pad's scene has no drone, as a Ponder entity needs its own setup; one shared helper would let the pad, the Station Core and the drones' own scene show one.
- (i090) A Ponder-like "what is this" key in the showcase: look at a block and its gallery's holo highlights its name, so a hall of 40 blocks reads without counting from the left.
- (i188) **The art page's builder in the repo (2026-11-07):** move `build.py` and `template.html` into `tools/art/` (say `tools/art/art_page.py`), with a test that each section's command selects exactly its rows. The T14 or a later session can then rebuild the page whenever `assets.csv` changes, and the page can't drift from the list. Today the builder lives only on the Omen, outside the repo.

### Balance, design and lore

- (i028) **Decide what can destroy a shell before PR 10:** today a shell takes melee, drowning and suffocation, while the vision says there are no hazards but time. "Only deliberate actions" or "invulnerable while parked" would be simpler.
- (i044) **The drive half has no core:** a charge lasts about 79 s, about 1.5 km. A core mount on the neck would fix that, against "the saucer has the core".
- (i116) **Seat charge after the seat is gone:** breaking the seat while linked still charges at the seat rate; decide whether it should stop.
- (i140) **The Diversified log still introduces the Backup Core** (`ModLangProvider`, its log text), which now opens at First Dust. A lore rewrite is yours to word; until then it reads out of order.
- (i149) **The sunlight block is the one gate left before Starship.** On paper, the owner's plan plus its rotation opens everything up to the late items, so building it next would make survival reach Starship.

### Debug tools

- (i002) **Row widgets named by their title (2026-11-07):** a list row's widget carries no message, so `quick.sh gui` and F6 print it without a name. Giving each row its title as the widget message would make every screen check read by name, and narration would get it too.
- (i003) **`/void_reclaimer systems list|forget|clear` (2026-11-07, from the boot-log review):** the server's log of systems online (`online_systems`) can only be seen in the Journal and changed by fitting parts. Listing it, forgetting one entry and clearing it would make the first-boot rows quick to test again.
- (i019) **A "lookup trap" debug tool:** a test-only mixin that logs who makes the chunk lookup remember Sable's empty chunk, with the caller. In one passing run it found `HelmSeat.follow` and Create Propulsion's raycast, with no failure needed.
- (i030) **`/void_reclaimer link outboxes`:** each outbox's shell, epoch, saved flag and chunk state, so this logic can be seen working.
- (i036) **Pin a readout to a block,** and art for the globes (from the holo-displays work).
- (i048) **Steering feel on screen:** a debug readout of the wanted turn, the real spin and the thrusters' authority per axis would make tuning `maxRate`, `stopSeconds` and `settle` quick once the Helm uses this.
- (i061) **`debug shipspeed` reads as a crash:** `ShipCrash` sees 0 to 100 in one tick as a 100 b/s hit. It broke nothing in empty space, but a ship next to something could lose blocks.
- (i062) **`scene ship` can get stuck on a wreck:** building again goes back to any ship named Test Ship, so a piece with no Helm, or a ship that has flown off, stops a new one being built. It should only go back to one that still has a Helm.
- (i072) **A debug command that opens any of our screens** (`/void_reclaimer debug screen monolith|shell_picker|...`). The Monolith and Shell Picker screens need a raised Monolith or a seat with shells, so tonight they were checked in code only.
- (i111) **Debug readouts:** `core list` (each Backup Core row against what is really there), `debug clamp` (docked positions and whether they are in the station's plot), outboxes in `link status`, a speed-check counter (`/vr flight stats`).
- (i124) **A `/void_reclaimer debug stations` readout** (from the end of the 2026-11-06 stretch): each station heart (Core or Anchor), its name, blocks against its maximum, its Replicator speed and the distance to you. A2 and the "fastest station sets the speed" rule are checked by hand today.
- (i132) **A debug command that prints an item's tooltip as text,** such as `/vrclient tooltip` for the held item. Checking the tank tooltip took a client start, a death in survival, a respawn and a screenshot. A text dump would make tooltip checks one command, and work in the headless client without aiming the mouse.
- (i142) **A `debug body unread` line**, or the count in `debug body`: how many saved parts a body is keeping that can't be read, so a missing addon is easy to spot.
- (i143) **`link census` counting kept entries** (the reviewer's idea): `ItemCensus.add(BodyData)` could count a body's kept-unread entries by id, so the census shows a gone mod's parts instead of quietly leaving them out.
- (i147) **`link census` counting the Replicator's kept entries** (`debug/ItemCensus.java`), as suggested for bodies.
- (i148) **`debug replicator unread`**, or a count in an existing Replicator debug line: how many saved jobs and items a player's Replicator keeps unread, so a missing addon is easy to spot.
- (i151) **A `debug crash [ship]` trace** like `debug sweep`: per tick the change, the gate, and for each contact the closing before and now, the stop, the sweep's cap and what broke. There is no crash tool in `docs/debug-commands.md`.
- (i156) **A `debug layers` command** that lists every GUI layer registered this session, ours, vanilla's and other mods', with whether each is hidden: the ids for `hiddenLayers` without reading code, and a quick way to find which layer draws something odd.
- (i160) **A `debug markers` command** that puts one fake mark of every kind on the HUD (rock, ore, dust cloud, station, the lost body, relic, wreck), some in view and some on the screen's edges, with their labels. UI 2.3's shapes could then be checked in one shot of the HUD sweep; today only the lost body's cross is quick to light (`/kill` and a respawn), and the others need a storm, a scan or a named station.
- (i166) A `debug spires` command listing the towers the server sees (where, sector, at work), as `debug village` does for a Monolith: today the list can only be seen through the grid.
- (i169) **A docking debug tool:** `debug dock` (power or unpower the nearest clamp, and print `getApproach()` for the ship the player sits in), or a docking-approach scene. In the headless client the clamp's lever can't be reached from the Helm's seat, so 5.3b's "docked: the block goes" was never seen.
- (i174) **`debug use <pos> [sneak]` (T14's idea, 2026-11-07):** a command that uses a block as the player would, sneaking or not. In zero-G Shift thrusts, so a scripted sneak-use drifts off the block, and 6.1b had to land without a client check of its sneak-use.
- (i179) A `holo <pos> mode <id> [setting]` debug command, so an addon's mode (or a missing one) can be shown without CC or `/data merge`.
- (i187) **A debug lag for Replicator syncs** (delay the client's handling by N ms) would make these races testable by hand and in client tests. (From the reviewer.)
- (i192) A `fabricator unreadable <pos> [id|component]` debug command like `replicator unreadable`; `link census` counting Fabricators' unread entries; the strict rule for "can't be read" stated beside extensibility rule 9 in `CLAUDE.md`.

### Drones and machines

- (i012) **Pad on a dark base (T14):** a pad's 4,000 FE won't quite fill one drone from 20% to 90%, about 5,600 FE, so an unfed pad gives up partway.
- (i095) Levitite Blend (heated: Pure Silicon Dust and Fine Carbon Powder) can't be made by a hopper or funnel feeding a Basin one item at a time: the dust alone melts into Liquid Silicon first (a heated recipe of one item), and that with the powder makes Silicon-Carbide Slurry. Only both dropped in at once make it. A recipe change, or a note in JEI, would save a player the puzzle.

### Earth and endgame

- (i009) **A Receiver's 16,384 SU is cheap (T14's measure):** a Quantum Receiver reaches it at 125 trusses, 6.25% of the shell, so four pylons on one Receiver need 25%. By then all 16 sectors are healed. Raising `earth.pylonStress` would make the Dyson Sphere matter more at the end.
- (i010) **Printing on a preset Mech runs out of energy (T14's measure):** 3.3 cells a second lasts under a minute, then about 2. A pylon is about 28 minutes on a preset Mech, near two hours for four. A cheaper print, or printing as the Replicator charges, would close the gap with the 13 minutes the docs quote at full power.
- (i011) **Climbing a pylon's shaft while looking up doesn't work (T14):** thrust follows the body's own up, so looking up and pressing Space pushes into the wall. It reads as a bug to anyone in a shaft.
- (i043) **A later milestone for the Bio Engine:** nothing comes after Earthfall yet, so it has only a high price to hold it back.
- (i068) **A log when the first Monolith rises:** nothing marks the moment, though it is the first thing built on healed ground.
- (i092) **A Monolith a datapack can grow:** the village shows three houses because trust starts at five per healed sector. A config or command to set a Monolith's trust would let the showcase show a full eight-house village.

### Saves, code and extension points

- (i034) **An event just before a pulse is paid,** so addons can change or cancel its cost, and a sector that reserves itself when a charge starts, which closes the two-tower gap.
- (i054) **Addons can still fill a tool's hand:** NeoForge's `ItemHandlerHelper.giveItemToPlayer` goes round `Inventory.add`, so it can fill the hand that holds a tool, and locked slots too. Nothing of ours calls it. (T14's review)
- (i055) **`ShipMotion`'s map never shrinks:** an entry for a gone ship keeps its last few poses for the session. Small, and only worth clearing on a world unload, if at all. (T14's review)
- (i056) **`ModuleStats` is one field off the codec's limit of 16:** the next spec on it has to go somewhere else, as the light pattern did, or the record has to be split.
- (i075) **From the reviewer agent:** `MilestoneCriterion` could have a default `children()`, so an addon's own `any_of` criterion is seen by item tracking. Milestones could also warn at load when `milestone_reached` names an unknown milestone, or one ordered after it.
- (i085) Gravity: an `api` gravity-source interface, so an addon block can make a field too (today only the Gravity Generator does).
- (i102) **One client reset point** on logout (relic marks, beacons, Leave Shell confirm, pilot state, holo caches), and a `/vrclient statics` readout of client caches, so leaks across worlds show in the headless client.
- (i104) **A datapack check at server start** (or a command) that resolves every id a datapack entry points to and logs dangling ones once, before a typo crashes a pulse.
- (i109) **One `Ships.worldPos` / `Ships.inOwnPlot` helper** and a GameTest that puts each positional block (Backup Core, Tether Anchor, Relay) on a station: plot-versus-world mix-ups are now the commonest bug class.
- (i110) **Listed blocks re-note themselves in `onLoad`** (Backup Core, Relay, Monolith, Pylon), so assembly, set-down and the portal can't drop or orphan a row.
- (i112) **One per-player cache helper** cleared on logout and server stop, replacing scattered static maps.
- (i117) **`helper/` rule:** any block lookup outside the drone's own cell checks `isLoaded` first.
- (i118) **Probe payloads and drone cargo as raw tags**, as `BodyHost` keeps its items, so a removed mod's item waits instead of vanishing.
- (i122) **Show datapack makers how to make a shell of their chassis:** a Replicator recipe can give a Remote Shell with a `shell_body` component, but nothing documents or tests it. One line in `docs/design/extension-points.md` and one test-pack recipe would.
- (i126) **A test that our own registries never use `byNameCodec()` in data codecs:** it reads a bare id as `minecraft:`, which is how the milestone criterion type broke. `ModCodecs.byName` (landed with `milestone-type-id`) reads a bare id as ours.
- (i144) **One shared helper for "a list of stacks kept as saved"** (the reviewer's idea): the body, a wreck's salvage and the Cargo Crate each keep unreadable stacks their own way; one helper in `ModCodecs` would keep them alike.
- (i146) **Unreadable jobs could wait instead of being given back** (the reviewer's idea): now that the codec keeps a gone result, a job whose results are all from a gone mod could wait at the back of the queue and finish when its mod returns, at the cost of a queue slot. Today it is given back when it reaches the front.
- (i153) **The same guard for `ShipCrashEvent` and `ShipPushedEvent`** (`ship/ShipCrash.java`, `ship/ShipPush.java`), which post outside `ship/motion`: `ShipEvents` would move to `ship/` and go public. Left out to keep this PR to the physics step.
- (i167) CC `setMode(id, subject)` and `getModes()`, so a program can choose an addon's mode the way `setSource` chooses a readout. Left out to keep this PR small.
- (i186) **A per-job id** on `ReplicatorJob` (an int, 0 by default in the codec so saves load) would let a cancel or move name the exact job: no same-recipe limit and no pause. A saved-data change, so its own PR. (From the reviewer.)
- (i189) **Put api types in front of the four leaked ones (2026-11-07).** For example, a `BodyView` interface in `api.body` that `BodyData` implements, used by `BodyChangedEvent`/`BodyStatsEvent`, and likewise for `DustData` and `OnlineSystems.Kind`. Then an addon can handle every api event against the api jar alone. Why: those events are the ones an addon most wants. It's a small refactor, but it touches gameplay classes, so it waits for your yes.

### Ships and stations

- (i006) **Ship blocks, three calls made unattended (2026-11-04):** (1) touching lights share Forge Energy, so one cable lights a row of about twenty; (2) a redstone signal switches a light off, so a lever is a light switch; (3) the plating blocks are named Plate (Hull Plate, Light Alloy Plate, Armored Plate) so they don't read like the body's Hull Plating Mk I to III. Each is a line to change if you'd rather not.
- (i007) **A power line in the hull (idea):** lights far from a battery each need a cable today. A "wired" plate or a thin conduit block that carries Forge Energy through a ship's hull would make lighting a big ship one connection. It would also feed thrusters and Relays.
- (i008) **Coloured lights (idea, with markings and decor):** dye a Hull Lamp for a red, amber or green light, for running lights and airlock signals.
- (i040) **A full burner throws a light balloon to the ceiling (T14 flew one, 2026-11-02):** 422 blocks of mass 120.8 left the ground in under a second, reached 20 blocks a second by 3 s, and went from y 117 to 308 in 11 s, with over 4 times the lift it needs. There is no gentle climb unless the player trims the signal. Balance to decide.
- (i041) **Propellers push little:** thrust 96 at 64 rpm moved that 120.8 mass ship only 0.7 blocks a second. Nobody knows why yet.
- (i042) **Slow spins stop by themselves:** a ship under about 8 to 13 degrees a second stops dead about 2 s after the last torque, even with the RCS lock off, likely Sable putting the body to sleep. So "lock off keeps spinning" isn't true at low speed.
- (i045) **Mending ship blocks:** the Repair Arm can't, because a ship block has no condition. It would need a record of what a crash broke, near Sable #1636.
- (i046) **An Uplink aboard a ship:** a body standing on a moving ship can link and be left behind, where a seat would ride with it. A passenger is refused; a body just standing there is not.
- (i057) **`scene ship` runs dry:** its jets hold 16,000 FE with nothing recharging them, so a long flight tumbles. A small generator on it would make it a better test ship.
- (i066) **Passengers at speed (from the T14):** anything else riding a fast ship stalls as the camera did, since a client won't tick an entity in a chunk it doesn't have yet. The camera fix covers only the pilot.
- (i084) Gravity: send the server's field list to clients in a payload, to settle the view-distance and non-ticking-chunk gaps and ship-pose lag together.
- (i089) Sable spike: frame rates were measured with software rendering only. `scene heavy` and a photo-mode shot (its facts now start with the frame rate) on your own machine would give real numbers in a minute.
- (i099) A ship's RCS jets each need their own power: nothing aboard carries Forge Energy from block to block, as ship lights already do for each other. A jet that passes charge on to a touching jet (or a ship battery block that feeds everything it touches) would make wiring a ship far simpler.
- (i100) The Helm doesn't command Create Propulsion's thrusters (they aren't `ThrusterLike`); an adapter would let one Helm fly a mixed ship.
- (i113) **The sweep's `fast()` counts spin:** a long spinning ship's tips can pass through walls unswept today.
- (i150) **A touch test in place of `STOP_SHARE`** (the reviewer's): after the step, check whether a hull block's box, grown by a little and a tick at its speed now, overlaps the block met. A ship braked to a stop 0.3 short isn't touching. It needs no Sable callbacks and would remove the known limit.
- (i168) **A CC docking autopilot:** a sample Lua program that flies a ship into a clamp from the Helm's `getApproach()` (distance, closing speed, drift, yaw, level, `ready`). The table has everything a program needs; the player would only park near a station and run it.
- (i190) **An api hook to suspend thruster flight (2026-11-07, from the Hypertubes reading).** Hypertubes moves a travelling player with `moveTo` on both sides, and the persistent-data flag `hypertube_travel` marks the trip (`TravelManager.hasHyperTubeData`). Our `ThrusterFlight.isActive` doesn't know about it, so client thrust and drag fight the tube, and `ServerFlightHandler`'s speed check corrects the player at tube speed. Compat can't reach `ThrusterFlight` through the api jar. A small api extension point fixes it: a registered predicate ("this entity's flight is held by something else") or a cancellable event. Hypertubes compat (Phase 5) needs it, and so would any mod that moves the player.

### Tests and CI

- (i014) **GameTests for what Create carries should use a real pipe or funnel, not the capability alone (T14):** that's the only reason the pylon's pipe bug got through. Worth a line in `CLAUDE.md`.
- (i015) **The `raised`-style test helper declares success when its body returns:** an async body proves nothing, and my first pump test passed under both faults because of that.
- (i016) **A second fault-free look at near-ghost clicks:** a lever, door, or the top of a Helm can't be used with the Swarm active near a ghost. A cleaner rule would need to know which blocks do something.
- (i020) **Show the game tick in GameTest failures,** and log when ships are assembled and removed. A flake that depends on two things landing in the same tick is invisible in a CI log today.
- (i021) **Load all test chunks before a batch:** `setChunkForced` loads a chunk inside each test's start, which starves fresh-world runs. Doing it once up front could shorten runs and even out when tests begin.
- (i022) **Plain Mech preset:** it has a tier 1 core with tier 2 hands, which the rules would refuse. It only matters for testing. **Not only testing (2026-11-08):** a built-in Mech Remote Shell unfolds as this preset (`RemoteShellItem.bodyOf`, `Bodies.preset`), and its tier 2 arms come off but won't go back on; which way to fix it waits on a call in `PROGRESS.md`, "Decisions pending".
- (i025) **Raise `tools/gametest.sh`'s 40 s exit limit:** shutting down takes about 33 s, close to it, which likely explains part of the "did not exit" warning.
- (i029) **A repeatable singleplayer crash test:** a `tools/client-test` script doing what was done by hand here (link, `kill -9`, reload), because no GameTest can reach `level.dat`.
- (i031) **`gametest.sh` and a stopped wrapper:** a JVM whose wrapper is stopped keeps running outside the test lock, and one in OutOfMemoryError never ends: it costs 9 cores until someone kills it. A watchdog on the JVM itself would end it.
- (i032) **`land.sh` misreports a merge conflict** as "has no checks, but changes code".
- (i033) **`verify.sh` could say when it is waiting for the lock,** and report exit 134 as "crashed, retry".
- (i047) **From earlier reviews:** a wire-order replay test helper; a Helm cap indicator on the HUD; turn rate on the assembly screen; rams shattering rock is one tag line.
- (i049) **The GameTest retry loops could go the same way:** the two loops in `build.yml` retry a run over the timeout, for the same start-up hang. From `main`'s logs, 12 of 306 GameTest jobs hit one before the fix and 0 of 130 after.
- (i071) **`tools/ci-local.sh` could run the 22 restart tests two at a time** where `tools/test-slots.sh` says there is room. They take about 10 of its 14 minutes.
- (i081) **`aSignalMapperShowsTheSeatAndTheRelays` still depends on order:** run with `tools/gametest.sh main Relay` it fails on `main` ("the seat's reach is not on the map: radius 29261, seat range 1024"); alone and in the full suite it passes. It has its own batch since `signal-map-batch`, so a row another relay test leaves in the level's list reaches it in a filtered run; each relay test removing its rows would close it.
- (i088) Sable spike: run `tools/gametest.sh main bench` weekly, like the old slow-chunks job, so a change that makes ships costly shows up as a number.
- (i106) **`everyBlockThatHoldsItemsDropsThemWhenBroken`:** the twin of `StationGameTests.HOLDERS`, filling and breaking every item-holding block.
- (i115) **A railgun restart pair** for "crate crashed beside a Catcher, Catcher then charged, reload".
- (i119) **`WindDrift` may keep Earth ships from ever sleeping**, so `ShipRestedEvent` may never fire there: a GameTest with a landed ship would settle it.
- (i123) **A `Chassis` codec test for `basic_body`:** the codec refuses a section for an unknown socket and a basic body with nothing in its core socket, but only a GameTest can read item stacks, so that check has no test yet.
- (i127) **A unit test that every enum is listed under "Fixed sets"**, like `DebugCommandsListedTest` for debug tools: 30 enums were found unlisted on 2026-11-06 and listed by hand in `docs/design/extension-points.md`.
- (i128) **Test a neighbour rule by swapping in another block, not by breaking one:** the portal's `updateShape` fault was not caught at first, because breaking a frame block takes every pane whatever the check says. Worth a line in the `gametest` skill.
- (i134) **A GameTest for drone charging at an Anchor.** Unit tests cover the half share (`HelperBatteryTest`, `StationListTest`), and a GameTest covers the seat at an Anchor, but no GameTest flies a drone near an Anchor and reads its battery.
- (i138) **Tests the reviewer asked for:** `admit` dropping a gone waiting core, keeping one aboard an unloaded ship, a line of two admitted in order, and a waiting fourth core in the `StationGameTests` core-in-station test, to prove 40 ticks covers a real Sable assembly and set-down.
- (i139) A test helper that reads `ShipHistory` should never wait longer than `KEPT` ticks: a small `ShipHistory.watch(ship, since)` that copies samples into the test as they come would close this for every future test, instead of each test folding them in by hand.
- (i145) **A test that finds withers by reflection** (the reviewer's idea): every `with*` method of a record that keeps unread lists is called and must pass them on, so a new wither can't drop them. The body, the Replicator and the Fabricator all repeat this.
- (i152) **A crash bench** like `shipSweepTurnedBench`: decks yawed 0/10/30/45 degrees and spinning, at 8 to 30 b/s, logging glass broken.
- (i171) **A GameTest for "no approach while docked":** the Helm's readout gives no approach once its ship is docked, so the HUD block goes. 5.3a's server rule does this, but no test covers it.
- (i180) `tools/client-test/quick.sh start` does not take the heavy lock, so a client can start beside a CI run; a `heavy.sh --hold` (or quick.sh taking the lock until `stop`) would keep the machine from running out of memory.
- (i191) **Keep CC types out of GameTest method signatures (2026-11-07).** Load them by reflection, or move those tests to a class registered only when `computercraft` is loaded. A dev run without CC (an addon's, or testing the "optional" claim) then starts. Small and test-only.

### UI and HUD

- (i001) **Keyboard access for the body details' text buttons (2026-11-07):** [Remove], [Repair], the chips, the swatches and the area filters take only a click, while the socket tree and part places now take the keyboard (UI 4.4e, f). Tab stops on them would finish 4.4 for the Body tab.
- (i004) **A game time per systems-online entry (2026-11-07, from the review):** the Journal's "Online: X" rows sit after the hints in no time order; a saved game time per entry would let them, and the hints, read as one timeline.
- (i005) **Boot only when the synced log grows (2026-11-07, from the review):** today the boot plays at a new frame or sensor in this session, the row at the first time ever, so two sensors fitted at once boot once and log twice, and one fitted and removed within a second boots with no row. Playing the boot only when the synced `online_systems` grows would make boot and row match one for one.
- (i023) **Warn before signal loss:** a Drone's few unlocked rows make "inventory full" normal, so a forced swap hits the edge cases. A short HUD warning would also give the player time to put down a stack.
- (i074) **The body tab's slots sit 17 px apart**, so the kit's 18 px slot doesn't fit. Laying them out 18 apart would let the tab use it, at the cost of a few pixels of room.
- (i078) **Jade sits top-centre by default, where our HUD markers can be** (a WRECK marker sat under it in tonight's checks). A player can move Jade; we could say so in a README line, or leave it.
- (i079) **Jade Sable Compat (MIT, client only)** makes Jade see blocks on Sable ships. Not a dependency; worth a line in any modpack list we publish.
- (i137) **Show a waiting core's place on the core:** "Waiting for a slot (2nd in line)" in the goggles or Jade readout, and `isListed()`/`isWaiting()` on its CC peripheral, so a player with an old save sees why a core is missing from the death screen. (The reviewer agent's idea.)
- (i141) **A Fabricator goggles or Jade line "N kept for a missing mod"**, from `unreadHeld()`, so a player sees why items seem gone before breaking it.
- (i158) **Jade's tooltip** also sits at the top centre by default and is not part of the stack, so it can still cover the sensor's lines. Jade lets a player move it; our own default could move it lower, or the stack could step aside while it shows. Not built.
- (i159) **Reduce flashing could also steady Running Lights:** their patterns come from data, so a datapack pattern could strobe. With the option on, a body's lights could hold their brightest level. Not built: it changes how a part the player chose looks.
- (i161) **One label placer for every marker layer**, so labels of different kinds never overlap (the known issue above): each layer would hand its marks to a shared list drawn last, the way the stacks place their pieces. It fits 2.5b, which moves the markers' labels to once a tick.
- (i162) **Milestone toasts at the top right cover the signal map** for a few seconds; the toast could go under the map, or the map could move down while one shows.
- (i164) A miner's mine radius drawn as a faint sphere around its mine point, so the player sees which rocks it will take.
- (i165) A mark for a low battery while still working ("✓ Working, low"), before the drone turns for home.
- (i172) **Batch a flood of milestone toasts:** a `showcase kit` that grants many milestones at once queues about 20 toasts (a join no longer does: "Fix: reached milestones no longer toast again at every join"). One "N logs recovered" toast, with R opening the Journal, would say the same in a few seconds.
- (i173) The Replicator could take a **Replicate key** (Ctrl+Enter or R on a focused row), so a design can be found, chosen and made with the keyboard alone. Today Tab has to go on to the Replicate button.
- (i184) The "Anchor Hadar" label sits over a distance number.

### Workflow and tools

- (i076) **`quick.sh`'s `e` key closes Ponder and then opens the inventory** (Ponder's close key is E): a retry tonight. Escape closes it cleanly.
- (i120) **A "Helm controls" client-test scene** (sit, item in hand, press Q and E).
- (i129) **The phone mod's `send` reports an error after it has sent.** `~/.claude/mods/phone/hooks/register.ts:474` returns `result: {sent, topic}`, an object, where the tool's result must be a string, a list or nothing. So the message goes out, and then the call fails with "does not match its output shape". Line 453 returns an object too. Dropping `result`, or making it a string, would fix it. Not changed: it is your mod.
- (i131) **A decision-page template in one place,** such as a small skill under `.claude/skills/`. Sessions now copy whichever old page they find first.
- (i133) **`quick.sh start` could put the player somewhere safe.** A copy of the `vrtest` world from another worktree killed the player within seconds of `/gamemode survival`. Starting in creative at the arena, or a `quick.sh safe` step, would stop a check from being lost to the world's state.
- (i135) **Handoffs should take the commit footer from `HANDOFF.md`,** not from the harness's attribution reminder. The handoff for this session copied the model line in, and I followed it.
- (i157) **The HUD sweep could keep the chat fresh:** a `chat` option for `quick.sh hud` that says a few lines just before each size's shot, so every sheet shows where the chat sits at all eight sizes. Today the chat fades (10 s) before the small sizes, which are the ones it crowds.

## Later

### Art and Ponder

- (i059) **What the audit found, not fixed:** the Drone's six removable sections (dome, four rotors, claw) change nothing on its model, because it has one model and no socket bones. The Mech's pelvis stays when taken off: `"pelvis": ["root"]` under `socket_parts` would hide it, since `root` carries the chest. The Titan's drive hull (`root`) stays when the neck comes off, which also matters for saucer separation.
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
- (i101) **`KeyDefaultsTest`:** fails when two of our default keys share one, or one shares a vanilla in-game key; would have caught J and Q/E.

### UI and HUD

- (i053) **Drifting purple specks in deep space:** blotchy particles drift around a body in deep space, seen in many shots, in front of walls too. They are not weather (calm at the time), not a mob effect (none active), not a worn body (a new one has them) and nothing in our code spawns them. Earth's white ones are Acid Drizzle. They come and go, and they are real particles: with none alive, none show. They didn't appear when `/vrphoto particles` was first run, so what makes them is still unknown. That command names them by class the next time they do.
- (i073) **The GUI kit has one button picture.** A hover or pressed version from RD would read better than shades. An empty version of its progress bar would let the Replicator's queue bars use it.
- (i163) A dim "ORBIT" line on the HUD while the orbit camera is on, so a player who forgot it knows why the mouse doesn't turn the body.
- (i175) **Milestone toasts cover a block screen's right side:** seen over the Probe Launcher's Blind and Map buttons, the Fabricator's queue and the Codex Journal's text column (after `showcase kit` they kept coming for over half a minute). Toasts could move left of an open screen, or wait while one is open. Batching them is already an idea above.
- (i185) At GUI width 640, Jade's lines run off the right edge.

### Workflow and tools

- (i069) A Forgejo Actions runner (`forgejo-runner`, on the Omen or the T14) would run `.github/workflows/build.yml` almost as it is: Forgejo reads `.github/workflows`. Then `tools/ci-local.sh` goes back to being a by-hand tool and CI runs on its own again.

## Build it,Later,No

### Workflow and tools

- (i130) **The decisions mod could warn about a page it won't watch.** It watches a page only if its code uses the `answers` collection and lists its questions in `const SECTIONS=[...]`. The first version of today's page copied the older Fabricator page (`picks`, `GROUPS`), and `/decisions` silently said there were no pages. A line on publish ("this page has `db` but no `answers` collection, so it isn't watched") would catch it.
