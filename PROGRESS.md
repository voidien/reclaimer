# Progress

## Ideas for the owner
Debug tools and recommendations noted during unattended stretches (`CLAUDE.md` rule 10), raised when the stretch ends. Remove an entry once the owner has answered it.
- **Keyboard access for the body details' text buttons (2026-11-07):** [Remove], [Repair], the chips, the swatches and the area filters take only a click, while the socket tree and part places now take the keyboard (UI 4.4e, f). Tab stops on them would finish 4.4 for the Body tab.
- **Row widgets named by their title (2026-11-07):** a list row's widget carries no message, so `quick.sh gui` and F6 print it without a name. Giving each row its title as the widget message would make every screen check read by name, and narration would get it too.
- **`/void_reclaimer systems list|forget|clear` (2026-11-07, from the boot-log review):** the server's log of systems online (`online_systems`) can only be seen in the Journal and changed by fitting parts. Listing it, forgetting one entry and clearing it would make the first-boot rows quick to test again.
- **A game time per systems-online entry (2026-11-07, from the review):** the Journal's "Online: X" rows sit after the hints in no time order; a saved game time per entry would let them, and the hints, read as one timeline.
- **Boot only when the synced log grows (2026-11-07, from the review):** today the boot plays at a new frame or sensor in this session, the row at the first time ever, so two sensors fitted at once boot once and log twice, and one fitted and removed within a second boots with no row. Playing the boot only when the synced `online_systems` grows would make boot and row match one for one.
- **Ship blocks, three calls made unattended (2026-11-04):** (1) touching lights share Forge Energy, so one cable lights a row of about twenty; (2) a redstone signal switches a light off, so a lever is a light switch; (3) the plating blocks are named Plate (Hull Plate, Light Alloy Plate, Armored Plate) so they don't read like the body's Hull Plating Mk I to III. Each is a line to change if you'd rather not.
- **A power line in the hull (idea):** lights far from a battery each need a cable today. A "wired" plate or a thin conduit block that carries Forge Energy through a ship's hull would make lighting a big ship one connection. It would also feed thrusters and Relays.
- **Coloured lights (idea, with markings and decor):** dye a Hull Lamp for a red, amber or green light, for running lights and airlock signals.
- **A Receiver's 16,384 SU is cheap (T14's measure):** a Quantum Receiver reaches it at 125 trusses, 6.25% of the shell, so four pylons on one Receiver need 25%. By then all 16 sectors are healed. Raising `earth.pylonStress` would make the Dyson Sphere matter more at the end.
- **Printing on a preset Mech runs out of energy (T14's measure):** 3.3 cells a second lasts under a minute, then about 2. A pylon is about 28 minutes on a preset Mech, near two hours for four. A cheaper print, or printing as the Replicator charges, would close the gap with the 13 minutes the docs quote at full power.
- **Climbing a pylon's shaft while looking up doesn't work (T14):** thrust follows the body's own up, so looking up and pressing Space pushes into the wall. It reads as a bug to anyone in a shaft.
- **Pad on a dark base (T14):** a pad's 4,000 FE won't quite fill one drone from 20% to 90%, about 5,600 FE, so an unfed pad gives up partway.
- **Run `--chunk-delay 40` on CI weekly or before a release (T14):** new fixed-window tests would show up early. 15 Aero tests already fail it, listed in `docs/progress`/`PROGRESS.md` under "harden-entity-tests".
- **GameTests for what Create carries should use a real pipe or funnel, not the capability alone (T14):** that's the only reason the pylon's pipe bug got through. Worth a line in `CLAUDE.md`.
- **The `raised`-style test helper declares success when its body returns:** an async body proves nothing, and my first pump test passed under both faults because of that.
- **A second fault-free look at near-ghost clicks:** a lever, door, or the top of a Helm can't be used with the Swarm active near a ghost. A cleaner rule would need to know which blocks do something.
- **More cores than logs:** with ten logs and a wreck every 2,000 blocks a long game finds more cores than logs. More logs, or some use for a spare core, would fix that.
- **Tell Sable about the plot lookup bug:** any mod assembling ships on Sable 2.0.6 can lose block contents this way. A fix upstream would let us delete `LevelPlotMixin`.
- **A "lookup trap" debug tool:** a test-only mixin that logs who makes the chunk lookup remember Sable's empty chunk, with the caller. In one passing run it found `HelmSeat.follow` and Create Propulsion's raycast, with no failure needed.
- **Show the game tick in GameTest failures,** and log when ships are assembled and removed. A flake that depends on two things landing in the same tick is invisible in a CI log today.
- **Load all test chunks before a batch:** `setChunkForced` loads a chunk inside each test's start, which starves fresh-world runs. Doing it once up front could shorten runs and even out when tests begin.
- **Plain Mech preset:** it has a tier 1 core with tier 2 hands, which the rules would refuse. It only matters for testing.
- **Warn before signal loss:** a Drone's few unlocked rows make "inventory full" normal, so a forced swap hits the edge cases. A short HUD warning would also give the player time to put down a stack.
- **Don't carry forced chunks between local test runs:** clearing `chunks.dat` at GameTest start would make local runs behave like CI and stop the backlog growing. Or load them all before the first batch: about 35 ticks of backlog is longer than a short test's wait.
- **Raise `tools/gametest.sh`'s 40 s exit limit:** shutting down takes about 33 s, close to it, which likely explains part of the "did not exit" warning.
- **Chunk saves in deep space:** one save costs about 5 ms on the server thread, because vanilla packs all 254 sections, nearly all empty. A player flying fast through deep space pays for that. It may be worth measuring in a real world and, if it shows up, skipping empty sections with a small mixin.
- **A lighter deep space:** each section of an empty chunk costs about 600 bytes, and with 254 of them a chunk costs about 150 KB before anything is in it. Tests pay this, and so does a player: a smaller height for deep space would cut both memory and saves, though it changes the dimension, so it is your call.
- **Decide what can destroy a shell before PR 10:** today a shell takes melee, drowning and suffocation, while the vision says there are no hazards but time. "Only deliberate actions" or "invulnerable while parked" would be simpler.
- **A repeatable singleplayer crash test:** a `tools/client-test` script doing what was done by hand here (link, `kill -9`, reload), because no GameTest can reach `level.dat`.
- **`/void_reclaimer link outboxes`:** each outbox's shell, epoch, saved flag and chunk state, so this logic can be seen working.
- **`gametest.sh` and a stopped wrapper:** a JVM whose wrapper is stopped keeps running outside the test lock, and one in OutOfMemoryError never ends: it costs 9 cores until someone kills it. A watchdog on the JVM itself would end it.
- **`land.sh` misreports a merge conflict** as "has no checks, but changes code".
- **`verify.sh` could say when it is waiting for the lock,** and report exit 134 as "crashed, retry".
- **An event just before a pulse is paid,** so addons can change or cancel its cost, and a sector that reserves itself when a charge starts, which closes the two-tower gap.
- **Events on links:** nothing tells an addon that a link began, ended or was lost, and rule 4 of Extensibility would want one.
- **Pin a readout to a block,** and art for the globes (from the holo-displays work).
- **Tell Sable about the plot lookup bug.**
- **Hazards:** Sable already hurts a living entity a ship strikes at about 13 blocks a second or more, so a player's body and a shell can be hurt today. Whether that stays is part of the hazards discussion; see "Collision damage on Sable" in `docs/design/ships-and-stations.md`.
- **Run memtest.** Five JVM crashes in five minutes on 2026-11-01, in the garbage collector and in compiled code, with a saved key read as `Namg` for `Name`, one flipped bit. It may also explain Claude Code exiting, but that is a guess.

- **A full burner throws a light balloon to the ceiling (T14 flew one, 2026-11-02):** 422 blocks of mass 120.8 left the ground in under a second, reached 20 blocks a second by 3 s, and went from y 117 to 308 in 11 s, with over 4 times the lift it needs. There is no gentle climb unless the player trims the signal. Balance to decide.
- **Propellers push little:** thrust 96 at 64 rpm moved that 120.8 mass ship only 0.7 blocks a second. Nobody knows why yet.
- **Slow spins stop by themselves:** a ship under about 8 to 13 degrees a second stops dead about 2 s after the last torque, even with the RCS lock off, likely Sable putting the body to sleep. So "lock off keeps spinning" isn't true at low speed.
- **A later milestone for the Bio Engine:** nothing comes after Earthfall yet, so it has only a high price to hold it back.
- **The drive half has no core:** a charge lasts about 79 s, about 1.5 km. A core mount on the neck would fix that, against "the saucer has the core".
- **Mending ship blocks:** the Repair Arm can't, because a ship block has no condition. It would need a record of what a crash broke, near Sable #1636.
- **An Uplink aboard a ship:** a body standing on a moving ship can link and be left behind, where a seat would ride with it. A passenger is refused; a body just standing there is not.
- **From earlier reviews:** a wire-order replay test helper; a Helm cap indicator on the HUD; turn rate on the assembly screen; repeated deaths minting starter Drone parts; the death card bypassing the relay network; rams shattering rock is one tag line.
- **Steering feel on screen:** a debug readout of the wanted turn, the real spin and the thrusters' authority per axis would make tuning `maxRate`, `stopSeconds` and `settle` quick once the Helm uses this.
- **The GameTest retry loops could go the same way:** the two loops in `build.yml` retry a run over the timeout, for the same start-up hang. From `main`'s logs, 12 of 306 GameTest jobs hit one before the fix and 0 of 130 after.
- **Drones that go home to charge:** a low drone with a Station Core in reach could fly there, top up and carry on. It would need a new phase in each job, so it is left out for now.
- **Charging pad:** a small block that charges drones in range, far cheaper than a Station Core, for dark bases. `HelperChargeEvent` already allows it.
- **Answer the calls page:** https://claude.ai/artifact/HpVmL1mtRYJ2oTGufppbro has the ending, the climate shield, the Data Monolith, ore veins, the old Mass Driver order, and most of the small ideas from this run. The ideas below are the ones not on it.
- **Drifting purple specks in deep space:** blotchy particles drift around a body in deep space, seen in many shots, in front of walls too. They are not weather (calm at the time), not a mob effect (none active), not a worn body (a new one has them) and nothing in our code spawns them. Earth's white ones are Acid Drizzle. They come and go, and they are real particles: with none alive, none show. They didn't appear when `/vrphoto particles` was first run, so what makes them is still unknown. That command names them by class the next time they do.
- **Addons can still fill a tool's hand:** NeoForge's `ItemHandlerHelper.giveItemToPlayer` goes round `Inventory.add`, so it can fill the hand that holds a tool, and locked slots too. Nothing of ours calls it. (T14's review)
- **`ShipMotion`'s map never shrinks:** an entry for a gone ship keeps its last few poses for the session. Small, and only worth clearing on a world unload, if at all. (T14's review)
- **`ModuleStats` is one field off the codec's limit of 16:** the next spec on it has to go somewhere else, as the light pattern did, or the record has to be split.
- **`scene ship` runs dry:** its jets hold 16,000 FE with nothing recharging them, so a long flight tumbles. A small generator on it would make it a better test ship.
- **Ponder scenes are the one approved polish item nobody has picked up.** They need schematics, so they are bigger than the rest.
- **What the audit found, not fixed:** the Drone's six removable sections (dome, four rotors, claw) change nothing on its model, because it has one model and no socket bones. The Mech's pelvis stays when taken off: `"pelvis": ["root"]` under `socket_parts` would hide it, since `root` carries the chest. The Titan's drive hull (`root`) stays when the neck comes off, which also matters for saucer separation.
- **One ship broke up in flight and it hasn't happened since:** at 100 b/s, about 1,000 blocks out, a test ship split into four and left its pilot behind. Three more flights of 3,000 blocks each didn't repeat it, with the dampener on and off. That one run flew down a line earlier test ships had been left on, and ships are meant to break when they hit each other, so a leftover ship is the likely cause. That is not proven: the run had no logging.
- **`debug shipspeed` reads as a crash:** `ShipCrash` sees 0 to 100 in one tick as a 100 b/s hit. It broke nothing in empty space, but a ship next to something could lose blocks.
- **`scene ship` can get stuck on a wreck:** building again goes back to any ship named Test Ship, so a piece with no Helm, or a ship that has flown off, stops a new one being built. It should only go back to one that still has a Helm.
- **A print mode for ghosts (from the T14):** four pylons by hand are 40 to 75 minutes of aimed clicking. Hold right-click near a ghost and the Swarm fills the next cell by itself. On the Shield's page.
- **The Swarm reaching into the pack (from the T14):** it says "No material" with stone in the inventory, and a pylon is 18 stacks. On the Shield's page.
- **The Helm's hit box (from the T14):** only its one-block base can be clicked, so aiming at what looks like the chair does nothing. On the Shield's page.
- **Passengers at speed (from the T14):** anything else riding a fast ship stalls as the camera did, since a client won't tick an entity in a chunk it doesn't have yet. The camera fix covers only the pilot.
- **Helper drones going home to charge, and a charging pad (from the T14).**
- **A log when the first Monolith rises:** nothing marks the moment, though it is the first thing built on healed ground.
- A Forgejo Actions runner (`forgejo-runner`, on the Omen or the T14) would run `.github/workflows/build.yml` almost as it is: Forgejo reads `.github/workflows`. Then `tools/ci-local.sh` goes back to being a by-hand tool and CI runs on its own again.
- **A Forgejo Actions runner** (`forgejo-runner`, on the Omen or the T14) would run `.github/workflows/build.yml` nearly as it is: Forgejo reads `.github/workflows`. Then `tools/ci-local.sh` is only a by-hand tool again.
- **`tools/ci-local.sh` could run the 22 restart tests two at a time** where `tools/test-slots.sh` says there is room. They take about 10 of its 14 minutes.
- **A debug command that opens any of our screens** (`/void_reclaimer debug screen monolith|shell_picker|...`). The Monolith and Shell Picker screens need a raised Monolith or a seat with shells, so tonight they were checked in code only.
- **The GUI kit has one button picture.** A hover or pressed version from RD would read better than shades. An empty version of its progress bar would let the Replicator's queue bars use it.
- **The body tab's slots sit 17 px apart**, so the kit's 18 px slot doesn't fit. Laying them out 18 apart would let the tab use it, at the cost of a few pixels of room.
- **From the reviewer agent:** `MilestoneCriterion` could have a default `children()`, so an addon's own `any_of` criterion is seen by item tracking. Milestones could also warn at load when `milestone_reached` names an unknown milestone, or one ordered after it.
- **`quick.sh`'s `e` key closes Ponder and then opens the inventory** (Ponder's close key is E): a retry tonight. Escape closes it cleanly.
- **A Helper Drone in Ponder.** The Charging Pad's scene has no drone, as a Ponder entity needs its own setup; one shared helper would let the pad, the Station Core and the drones' own scene show one.
- **Jade sits top-centre by default, where our HUD markers can be** (a WRECK marker sat under it in tonight's checks). A player can move Jade; we could say so in a README line, or leave it.
- **Jade Sable Compat (MIT, client only)** makes Jade see blocks on Sable ships. Not a dependency; worth a line in any modpack list we publish.
- **Ponder scenes still missing:** of the machines, only the Airship Propeller, which works as Aeronautics' propellers do (not checked whether Aeronautics has a scene for those). Of the rigs, the assembly and heated mixer ones are scenes now; the press, fan, millstone, crusher and deployer rigs aren't, since Create's own scenes teach those machines and our recipes on them hold no surprise. Monolith Stone is dark on Ponder's dark background; art for it would read better.
- **`aSignalMapperShowsTheSeatAndTheRelays` still depends on order:** run with `tools/gametest.sh main Relay` it fails on `main` ("the seat's reach is not on the map: radius 29261, seat range 1024"); alone and in the full suite it passes. It has its own batch since `signal-map-batch`, so a row another relay test leaves in the level's list reaches it in a filtered run; each relay test removing its rows would close it.
- **A press eats two key materials:** on a Depot, Carbon Paste doesn't stop at Carbon Composite Plate, it goes on to an Andesite Propeller, and a Refined Metal Nodule goes past Micro-Alloy Sheet to a Steam Vent. The press runs again on whatever it just made, and those two routes were added for Earth flight. Moving the two routes to compacting in a Basin would stop it.
- Gravity: should a Drone resting on a station floor, or held against a wall field, pay hover energy and thruster wear? It does today, as on Earth (`hoverShare` has no ground check).
- Gravity: send the server's field list to clients in a payload, to settle the view-distance and non-ticking-chunk gaps and ship-pose lag together.
- Gravity: an `api` gravity-source interface, so an addon block can make a field too (today only the Gravity Generator does).
- Sable spike: a hybrid rather than a rebuild. Keep Sable for ships' physics, which the spike showed is cheap, and write our own collision only for bodies inside a Gravity Generator's field, worked out in the ship's own frame. That would give walking on walls and on tumbling stations without dropping Aeronautics, Simulated or Propulsion, and it is the part option B would have to build first anyway.
- Sable spike: six-face gravity on Sable alone (floor, walls, ceiling of a station square to the world). It needs grip on a held surface, a body box turned for each face, and carrying with the ship as `ShipFrame` does for flight. It is smaller than the hybrid, but stops at right angles.
- Sable spike: run `tools/gametest.sh main bench` weekly, like the old slow-chunks job, so a change that makes ships costly shows up as a number.
- Sable spike: frame rates were measured with software rendering only. `scene heavy` and a photo-mode shot (its facts now start with the frame rate) on your own machine would give real numbers in a minute.
- A Ponder-like "what is this" key in the showcase: look at a block and its gallery's holo highlights its name, so a hall of 40 blocks reads without counting from the left.
- **Fuel by hand for thrusters:** the Chemical Thruster and the Bio Engine take fuel only through pipes. A right-click with a bucket, as the Spire takes it, would let the showcase's airship (and a player's first ship) be fuelled without a tank and pump.
- **A Monolith a datapack can grow:** the village shows three houses because trust starts at five per healed sector. A config or command to set a Monolith's trust would let the showcase show a full eight-house village.
- A Ponder-style "start it" button for exhibits: a lever or a `/void_reclaimer showcase run <exhibit>` that scrolls its motors up and feeds it from its chest, as `FactoryRunGameTests` does, for a quick look without the steps.
- The Electrolyzer's Ponder scene says "Pipes fill it with Water" and "Pipes draw the gases off", but Create's pipes move nothing without a pump; the scene could show the two pumps this exhibit uses.
- Levitite Blend (heated: Pure Silicon Dust and Fine Carbon Powder) can't be made by a hopper or funnel feeding a Basin one item at a time: the dust alone melts into Liquid Silicon first (a heated recipe of one item), and that with the powder makes Silicon-Carbide Slurry. Only both dropped in at once make it. A recipe change, or a note in JEI, would save a player the puzzle.
- The `assembly` rig's belt runs west at the 64 RPM its test starts with, and the test turns it round; a rig whose motor turns the right way at a positive speed would make its Ponder scene and a player's copy simpler.
- The `assembly` rig makes one step a pass, so its Ponder scene could show the one-pass line this exhibit builds from the recipe.
- The `chemical_thruster` Ponder rig says "pipes fill it with fuel", but a pipe from a tank moves nothing without a pump. Worth a pump in the rig and the scene, or a bucket-fill on the Chemical Thruster itself (right-click with a fuel bucket), which would make a first ship much easier to fuel.
- A ship's RCS jets each need their own power: nothing aboard carries Forge Energy from block to block, as ship lights already do for each other. A jet that passes charge on to a touching jet (or a ship battery block that feeds everything it touches) would make wiring a ship far simpler.
- The Helm doesn't command Create Propulsion's thrusters (they aren't `ThrusterLike`); an adapter would let one Helm fly a mixed ship.
- From the review (2026-11-06), each with why it helps:
  - **`KeyDefaultsTest`:** fails when two of our default keys share one, or one shares a vanilla in-game key; would have caught J and Q/E.
  - **One client reset point** on logout (relic marks, beacons, Leave Shell confirm, pilot state, holo caches), and a `/vrclient statics` readout of client caches, so leaks across worlds show in the headless client.
  - **`ExtensionPointsListedTest`:** compares registries, tags, chunk generators and `api.event` classes with `extension-points.md` (four rows were missing); and a unit test that fails on plain `ResourceLocation.CODEC` in `api/`.
  - **A datapack check at server start** (or a command) that resolves every id a datapack entry points to and logs dangling ones once, before a typo crashes a pulse.
  - **Fragile third-party mixins in their own non-required config**, so an addon update turns a feature off instead of stopping the game.
  - **`everyBlockThatHoldsItemsDropsThemWhenBroken`:** the twin of `StationGameTests.HOLDERS`, filling and breaking every item-holding block.
  - **One rule for dust refunds** (the Fabricator refunds past capacity, the Replicator caps it), in one shared helper.
  - **Mark an unreadable Replicator job** in the queue ("unknown item, cancel to recover").
  - **One `Ships.worldPos` / `Ships.inOwnPlot` helper** and a GameTest that puts each positional block (Backup Core, Tether Anchor, Relay) on a station: plot-versus-world mix-ups are now the commonest bug class.
  - **Listed blocks re-note themselves in `onLoad`** (Backup Core, Relay, Monolith, Pylon), so assembly, set-down and the portal can't drop or orphan a row.
  - **Debug readouts:** `core list` (each Backup Core row against what is really there), `debug clamp` (docked positions and whether they are in the station's plot), outboxes in `link status`, a speed-check counter (`/vr flight stats`).
  - **One per-player cache helper** cleared on logout and server stop, replacing scattered static maps.
  - **The sweep's `fast()` counts spin:** a long spinning ship's tips can pass through walls unswept today.
  - **Reset debug switches** (`ShipSweeper.passes`, `ShipSpeedLimit.measuring`) on server stop.
  - **A railgun restart pair** for "crate crashed beside a Catcher, Catcher then charged, reload".
  - **Seat charge after the seat is gone:** breaking the seat while linked still charges at the seat rate; decide whether it should stop.
  - **`helper/` rule:** any block lookup outside the drone's own cell checks `isLoaded` first.
  - **Probe payloads and drone cargo as raw tags**, as `BodyHost` keeps its items, so a removed mod's item waits instead of vanishing.
  - **`WindDrift` may keep Earth ships from ever sleeping**, so `ShipRestedEvent` may never fire there: a GameTest with a landed ship would settle it.
  - **A "Helm controls" client-test scene** (sit, item in hand, press Q and E).

From the second half of the 2026-11-06 stretch, each with why it helps:
- **A tooltip on a machine item that kept its tanks** ("700 mB Water, 300 mB Oxygen"): a picked-up Electrolyzer looks empty today. Small, client-only.
- **Show datapack makers how to make a shell of their chassis:** a Replicator recipe can give a Remote Shell with a `shell_body` component, but nothing documents or tests it. One line in `docs/design/extension-points.md` and one test-pack recipe would.
- **A `Chassis` codec test for `basic_body`:** the codec refuses a section for an unknown socket and a basic body with nothing in its core socket, but only a GameTest can read item stacks, so that check has no test yet.
- **A `/void_reclaimer debug stations` readout** (from the end of the 2026-11-06 stretch): each station heart (Core or Anchor), its name, blocks against its maximum, its Replicator speed and the distance to you. A2 and the "fastest station sets the speed" rule are checked by hand today.
- **Guard `ShipKeeper`'s event posts** (`ShipKeepMovingEvent`, line ~90; `ShipRestedEvent`, line ~105) the way `ShipSweeper.ask` guards the hit event: an addon listener that throws would stop the keeper's tick for every ship. Skipped on 2026-11-06 because `ship/motion` changes need the fuzz and a review.
- **A test that our own registries never use `byNameCodec()` in data codecs:** it reads a bare id as `minecraft:`, which is how the milestone criterion type broke. `ModCodecs.byName` (landed with `milestone-type-id`) reads a bare id as ours.
- **A unit test that every enum is listed under "Fixed sets"**, like `DebugCommandsListedTest` for debug tools: 30 enums were found unlisted on 2026-11-06 and listed by hand in `docs/design/extension-points.md`.
- **Test a neighbour rule by swapping in another block, not by breaking one:** the portal's `updateShape` fault was not caught at first, because breaking a frame block takes every pane whatever the check says. Worth a line in the `gametest` skill.
- **The phone mod's `send` reports an error after it has sent.** `~/.claude/mods/phone/hooks/register.ts:474` returns `result: {sent, topic}`, an object, where the tool's result must be a string, a list or nothing. So the message goes out, and then the call fails with "does not match its output shape". Line 453 returns an object too. Dropping `result`, or making it a string, would fix it. Not changed: it is your mod.
- **The decisions mod could warn about a page it won't watch.** It watches a page only if its code uses the `answers` collection and lists its questions in `const SECTIONS=[...]`. The first version of today's page copied the older Fabricator page (`picks`, `GROUPS`), and `/decisions` silently said there were no pages. A line on publish ("this page has `db` but no `answers` collection, so it isn't watched") would catch it.
- **A decision-page template in one place,** such as a small skill under `.claude/skills/`. Sessions now copy whichever old page they find first.
- **A debug command that prints an item's tooltip as text,** such as `/vrclient tooltip` for the held item. Checking the tank tooltip took a client start, a death in survival, a respawn and a screenshot. A text dump would make tooltip checks one command, and work in the headless client without aiming the mouse.
- **`quick.sh start` could put the player somewhere safe.** A copy of the `vrtest` world from another worktree killed the player within seconds of `/gamemode survival`. Starting in creative at the arena, or a `quick.sh safe` step, would stop a check from being lost to the world's state.
- **A GameTest for drone charging at an Anchor.** Unit tests cover the half share (`HelperBatteryTest`, `StationListTest`), and a GameTest covers the seat at an Anchor, but no GameTest flies a drone near an Anchor and reads its battery.
- **Handoffs should take the commit footer from `HANDOFF.md`,** not from the harness's attribution reminder. The handoff for this session copied the model line in, and I followed it.
- **A `core list <player>` debug command:** the listed cores, the waiting line, the selected core and any pending admit tick. The line is server-only and can't be seen anywhere today. (The reviewer agent's idea.)
- **Show a waiting core's place on the core:** "Waiting for a slot (2nd in line)" in the goggles or Jade readout, and `isListed()`/`isWaiting()` on its CC peripheral, so a player with an old save sees why a core is missing from the death screen. (The reviewer agent's idea.)
- **Tests the reviewer asked for:** `admit` dropping a gone waiting core, keeping one aboard an unloaded ship, a line of two admitted in order, and a waiting fourth core in the `StationGameTests` core-in-station test, to prove 40 ticks covers a real Sable assembly and set-down.
- A test helper that reads `ShipHistory` should never wait longer than `KEPT` ticks: a small `ShipHistory.watch(ship, since)` that copies samples into the test as they come would close this for every future test, instead of each test folding them in by hand.
- **The Diversified log still introduces the Backup Core** (`ModLangProvider`, its log text), which now opens at First Dust. A lore rewrite is yours to word; until then it reads out of order.
- **A Fabricator goggles or Jade line "N kept for a missing mod"**, from `unreadHeld()`, so a player sees why items seem gone before breaking it.
- **A `debug body unread` line**, or the count in `debug body`: how many saved parts a body is keeping that can't be read, so a missing addon is easy to spot.
- **`link census` counting kept entries** (the reviewer's idea): `ItemCensus.add(BodyData)` could count a body's kept-unread entries by id, so the census shows a gone mod's parts instead of quietly leaving them out.
- **One shared helper for "a list of stacks kept as saved"** (the reviewer's idea): the body, a wreck's salvage and the Cargo Crate each keep unreadable stacks their own way; one helper in `ModCodecs` would keep them alike.
- **A test that finds withers by reflection** (the reviewer's idea): every `with*` method of a record that keeps unread lists is called and must pass them on, so a new wither can't drop them. The body, the Replicator and the Fabricator all repeat this.
- **Unreadable jobs could wait instead of being given back** (the reviewer's idea): now that the codec keeps a gone result, a job whose results are all from a gone mod could wait at the back of the queue and finish when its mod returns, at the cost of a queue slot. Today it is given back when it reaches the front.
- **`link census` counting the Replicator's kept entries** (`debug/ItemCensus.java`), as suggested for bodies.
- **`debug replicator unread`**, or a count in an existing Replicator debug line: how many saved jobs and items a player's Replicator keeps unread, so a missing addon is easy to spot.
- **The sunlight block is the one gate left before Starship.** On paper, the owner's plan plus its rotation opens everything up to the late items, so building it next would make survival reach Starship.
- **A touch test in place of `STOP_SHARE`** (the reviewer's): after the step, check whether a hull block's box, grown by a little and a tick at its speed now, overlaps the block met. A ship braked to a stop 0.3 short isn't touching. It needs no Sable callbacks and would remove the known limit.
- **A `debug crash [ship]` trace** like `debug sweep`: per tick the change, the gate, and for each contact the closing before and now, the stop, the sweep's cap and what broke. There is no crash tool in `docs/debug-commands.md`.
- **A crash bench** like `shipSweepTurnedBench`: decks yawed 0/10/30/45 degrees and spinning, at 8 to 30 b/s, logging glass broken.
- **The same guard for `ShipCrashEvent` and `ShipPushedEvent`** (`ship/ShipCrash.java`, `ship/ShipPush.java`), which post outside `ship/motion`: `ShipEvents` would move to `ship/` and go public. Left out to keep this PR to the physics step.
- A `/void_reclaimer debug stations` command listing the level's stations with "loaded" or "out of sight" for each (the review raised it too) would make this list easy to check in a world.
- **`debug village`**: a Monolith's houses, each one's site, how far built, and which cells it is building round, so a stuck or odd house can be read without the screen.
- **A `debug layers` command** that lists every GUI layer registered this session, ours, vanilla's and other mods', with whether each is hidden: the ids for `hiddenLayers` without reading code, and a quick way to find which layer draws something odd.
- **The HUD sweep could keep the chat fresh:** a `chat` option for `quick.sh hud` that says a few lines just before each size's shot, so every sheet shows where the chat sits at all eight sizes. Today the chat fades (10 s) before the small sizes, which are the ones it crowds.
- **Jade's tooltip** also sits at the top centre by default and is not part of the stack, so it can still cover the sensor's lines. Jade lets a player move it; our own default could move it lower, or the stack could step aside while it shows. Not built.
- **Reduce flashing could also steady Running Lights:** their patterns come from data, so a datapack pattern could strobe. With the option on, a body's lights could hold their brightest level. Not built: it changes how a part the player chose looks.
- **A `debug markers` command** that puts one fake mark of every kind on the HUD (rock, ore, dust cloud, station, the lost body, relic, wreck), some in view and some on the screen's edges, with their labels. UI 2.3's shapes could then be checked in one shot of the HUD sweep; today only the lost body's cross is quick to light (`/kill` and a respawn), and the others need a storm, a scan or a named station.
- **One label placer for every marker layer**, so labels of different kinds never overlap (the known issue above): each layer would hand its marks to a shared list drawn last, the way the stacks place their pieces. It fits 2.5b, which moves the markers' labels to once a tick.
- **Milestone toasts at the top right cover the signal map** for a few seconds; the toast could go under the map, or the map could move down while one shows.
- A dim "ORBIT" line on the HUD while the orbit camera is on, so a player who forgot it knows why the mouse doesn't turn the body.
- A miner's mine radius drawn as a faint sphere around its mine point, so the player sees which rocks it will take.
- A mark for a low battery while still working ("✓ Working, low"), before the drone turns for home.
- A `debug spires` command listing the towers the server sees (where, sector, at work), as `debug village` does for a Monolith: today the list can only be seen through the grid.
- CC `setMode(id, subject)` and `getModes()`, so a program can choose an addon's mode the way `setSource` chooses a readout. Left out to keep this PR small.
- **A CC docking autopilot:** a sample Lua program that flies a ship into a clamp from the Helm's `getApproach()` (distance, closing speed, drift, yaw, level, `ready`). The table has everything a program needs; the player would only park near a station and run it.
- **A docking debug tool:** `debug dock` (power or unpower the nearest clamp, and print `getApproach()` for the ship the player sits in), or a docking-approach scene. In the headless client the clamp's lever can't be reached from the Helm's seat, so 5.3b's "docked: the block goes" was never seen.
- **The hint card above the hotbar covers the docking block** for about 20 seconds (for example "Helm linked" on first sitting). The card could sit higher while the docking block shows, or wait until the ship leaves docking range.
- **A GameTest for "no approach while docked":** the Helm's readout gives no approach once its ship is docked, so the HUD block goes. 5.3a's server rule does this, but no test covers it.
- **Batch a flood of milestone toasts:** a `showcase kit` that grants many milestones at once queues about 20 toasts (a join no longer does: "Fix: reached milestones no longer toast again at every join"). One "N logs recovered" toast, with R opening the Journal, would say the same in a few seconds.
- The Replicator could take a **Replicate key** (Ctrl+Enter or R on a focused row), so a design can be found, chosen and made with the keyboard alone. Today Tab has to go on to the Replicate button.
- **`debug use <pos> [sneak]` (T14's idea, 2026-11-07):** a command that uses a block as the player would, sneaking or not. In zero-G Shift thrusts, so a scripted sneak-use drifts off the block, and 6.1b had to land without a client check of its sneak-use.
- **Milestone toasts cover a block screen's right side:** seen over the Probe Launcher's Blind and Map buttons, the Fabricator's queue and the Codex Journal's text column (after `showcase kit` they kept coming for over half a minute). Toasts could move left of an open screen, or wait while one is open. Batching them is already an idea above.
- **Row widgets in the F6 layout check have no names:** the Replicator's, the Journal's and the Fabricator's rows list as blank widgets in `quick.sh gui`. A debug name ("recipe 3", "log 2") would keep the listing readable.
- A `debug use <pos> [sneak]` command that does a use (or sneak-use) of a block from the server as the calling player: a scripted sneak-use can't work in zero-G, where Shift thrusts down, so any sneak-use check (station hearts, Docking Clamp, Break Down) needs it to be seen in the test client.
- A `debug spires` command listing the towers in Earth's loaded chunks (sector, working or idle) and the marks the grid and globe would show: the checks for 6.4a, b and d needed a built tower or a `/data merge` each time.
- A `holo <pos> mode <id> [setting]` debug command, so an addon's mode (or a missing one) can be shown without CC or `/data merge`.
- `tools/client-test/quick.sh start` does not take the heavy lock, so a client can start beside a CI run; a `heavy.sh --hold` (or quick.sh taking the lock until `stop`) would keep the machine from running out of memory.

## Decisions pending (for the owner)
Choices taken alone during unattended stretches, each the safest reversible default. The section named after each item has the details; the owner can overrule any of them.
- **Hover flight:** controlled landings take no fall damage; a body with no thrust walks on Earth; the Mech engages its thrusters with Space and disengages on landing; `flight.hoverWeightFactor` 0.12 ("Hover flight on Earth" parts 2 and 3, "Hover tuning").
- **Electricity bridge:** the Cloud Siphon's 40 FE per tick and 4000 FE buffer; only the Siphon takes FE; whether the body's energy should charge from FE ("Electricity bridge").
- **RCS block:** runs on Forge Energy; a full cube for now ("7b ships, part 3").
- **Helm:** does nothing without a ship; the seat sits 0.35 blocks up the chair ("Helm, part 1").
- **Earth flight:** the wind's top speed (1.5 blocks/s), swing period (a minute), cell size (96) and coupling (0.02); whether ruined Earth's air pressure should be about 1 at ground level instead of 0.6 ("Earth flight, part 1"); the dust costs and times of the Aeronautics recipes and which parts have Create routes ("Earth flight, part 2").
- **Stations:** the station block limit (50,000), range (8) and Replicator speed (2); the Station Core recipe (80/60/40/100 dust, 2 minutes, Starship milestone) ("Stations, part 1").
- **Docking Clamp:** the 10-degree alignment tolerance and the 5-tick look; the recipe (40/30/10/60 dust) ("Stations, part 2").
- **Ships through the portal:** the 2-block clearance beyond the gate, the 5-second cooldown, half a block of fit slack ("Stations, part 3").
- **Launch complex:** the ring block set (`#void_reclaimer:launch_frame`); the controller on the pad's edge rather than its centre; a one-layer pad with no collision for the gun tower; the self-healing pad; the controller's price (90/65/20/70); the old Mass Driver blocks kept registered but inert ("Launch complex, part 1"); the lean and kick angles and the 192-block view distance ("part 2").
- **Helper drones:** they fly through blocks and cost no energy; the link flow on the item (source then destination; rock sets a mine point; the air sets a collect point); 16 items per trip at 0.35 blocks per tick; the recipe (60/40/10/40, Tools, Expansion); mined rock comes out as the block item, not dust, within an 8-block radius and a 40-tick dig; the owner is the only dust destination with a 50-dust tank, rate 1 and a 96-block range; a collect point outside any cloud gathers nothing forever ("Helper drones" parts 1 to 3).
- **Long run, 2026-11-02 (each PR's `docs/progress` note has the detail):** first landings stay manual, with the Landing Module as the brake; rocks weigh 0.5 so the fastest stops at stone; a storm already on its way runs out in an empty level; `weather.enabled` also stops toxic air; all thrusters at nothing limp at three quarters; a burn doesn't soften a crash; Titan cargo stays with the player on a split; a Titan in a shell can't split; a part in the half's place stops a join; J to separate, U for the Uplink; any shell takes orders, and orders use no energy; a main body at a seat or Uplink takes none; a Gyroscope gives 12 degrees per second squared, half that at 1,000 mass, on 20 FE/t; a held turn key stops at 90 degrees a second on every ship; one unit of body mass counts for 10 of a ship's; the Airship Propeller is 1.5 times an Andesite one; the Bio Engine is twice a Chemical Thruster, at Earthfall; the Wreck Finder comes at Diversified; the Tractor Beam drags ships up to 200 mass.
- **Not decided alone, still open:** the asset list drift, hazards across the game, the Ship and Shuttle scale (see `HANDOFF.md`).
- **Helper steering:** a search looks at up to 2048 cells (`helper.searchNodes`) and a drone with no way looks again every 100 ticks (`helper.blockedRetry`); a block with every face closed counts as out of reach; a drone does not work through a wall ("Helper drones, part 4").
- **Holo-displays:** the refresh every 10 ticks, the caps of 8 lines of 48 characters, last writer wins; lines blanked when text replaces a readout; the price 30/40/10/20 and the Diversified milestone ("Holo-displays, part 1").
- **Holo readouts:** the 8-block source range (`holo.sourceRange`); the nearest block wins, with no way to pin one; `device` checks only the six neighbours; `launch_complex` replaces the plan's `mass_driver`, because the old driver is inert; the lines are English from the server, not translated.
- **Display Link:** a link only writes its own lines and leaves the others, so a projector can show two links at once.
- **CogScript:** the 16-block range, addresses as `"x,y,z"`, and that the inject uses `require = 0` so an addon update costs programs the module, not the game its start.
- **Holo models:** the body shown is the viewer's, not the owner's (each person sees their own); models turn at 1 degree per tick whatever the billboard setting; a model gets its texture by the `textures/<path>.png` rule, or the plain glow; a model plays no animation.
- **Globes:** one dot per satellite up to 200, the lattice shown from tier 3, a caption always on.
- **Lost shell:** a chat line, placeholder text, tells the player. If the crash window after a loss rebuilds the shell from the outbox it comes back as a shell, not a wreck: nothing is lost, only the destruction.
- **Outbox:** it ends after two saves of the shell's level. On pause those can be seconds apart, so "two saves" is not a fixed time.
- **Known gaps, rare, left for the shell list in PR 10:** a stale copy in a chunk that stays unloaded until after its outbox has ended is not recognised, and a shell killed while its owner is offline comes back. A small permanent record of each shell's latest epoch would close both.
- **Wrecks:** anyone can salvage one, not only its owner; it keeps the shell's look with no wreck model; it cannot be hurt, so it never goes away by accident. A shell can still be killed by anything that hurts a living thing.
- **Pulse cost:** 8 buckets of water and 4 of slurry, 20 s of charge at 64 RPM from 32 RPM up, 32 SU per RPM, all placeholders; the cost is paid when the charge ends, so a charge that stops loses nothing but time; tanks are lost when the Spire breaks, catalysts drop ("Spire, part 4").
- **Acid Drizzle:** it falls all the time rather than in spells; 0.003 condition a minute at full strength, a quarter of thrust wear, so about 5.5 hours outdoors takes a new section to 0; it stops at once over restored sectors and thins with every sector elsewhere; only players' bodies wear, not remote shells or helper drones; a ship's hull over a pilot does not count as a roof when Sable has it in its plot, only world blocks do ("Spire, part 5").
- **Planetary Grid:** a map at the right edge while held rather than a screen or a vanilla map in hand; the item stores the sectors, so a Grid in a chest stays stale until someone carries it; the recipe sits behind Earthfall, so the first one is made after landing ("Spire, part 6").
- **Sectors:** a pulse rewrites exactly the sector the tower stands in, wherever in it, rather than a 128-block square around the tower; so the wave is lopsided from an off-centre tower, a pulse lasts the same whatever the reach, and `spireRadius` is gone. Sky and fog blend across the whole planet with the fraction restored, not per place. Ruined at 0, healing from 1 to 15, restored only at 16 ("Spire, part 3").
- **Sector numbers:** row and column from the north-west; the landing area at the origin is the corner of four sectors.
- **Design for Acid Drizzle (Spire, part 5, unbuilt when written):** `earth/EarthAtmosphere` (pure): drizzle strength at a column is 0 in a restored sector, otherwise `1 - fraction restored`, so it fades with every sector and stops outright over healed ground. It always falls (no weather cycle). `earth/AcidDrizzle` (server, once a second per player on Earth, when the sky is open above the head): wear on every section through `Wear.add`, scaled by the strength, default 0.003 condition per minute (a quarter of thrust wear), under the config switch `earth.acidDrizzle`; `Wear` keeps its own switch, creative exemption and the rule that nothing breaks. Client: falling yellow-green drops as a particle of our own, around the player, thinner as the strength falls, and a quiet rain loop behind our own sound event. Remote shells do not wear until remote control asks for it.
- **Design for the Planetary Grid (Spire, part 6, unbuilt when written):** a plain item, one to a stack, Replicator recipe in Tools behind Earthfall. Level attachments only reach clients in that level, so the item carries the map: `inventoryTick` copies `EarthRestoration.map` into a data component when it differs, which works in deep space too with no new packet. Held in either hand, a GUI layer (`GuiGraphics.fill` only) draws the 4 x 4 map at the right edge with north up, restored cells green and the rest ash, the player's own sector outlined when on Earth, and "n of 16" under it; the tooltip gives the count. No CC peripheral: it is an item with no block, and the Spire already reads the planet.
- **Bio-Nutrient Slurry:** the recipe's ingredients (Purified Water, Fine Carbon Powder, Ashen Slag: only nebula and Earth materials exist before the first pulse, so nothing grown), unheated, and 250 mB in and out ("Spire, part 1").
- **Spire tower:** the old block becomes the controller rather than an inert leftover (old Spires face north, so a player may need to rebuild around or re-place one); the 5 x 5 x 9 shape with four pillars and no top ring; the default frame set (the launch frame's); the 256-block view distance ("Spire, part 2").
- **Per-axis dampening costs no extra energy:** the trim comes with a held key, which already pays 2 energy a second against braking's 1, so `ThrusterFlight.isBraking` and the dampener sound stay as they were: nothing is charged or heard for it.
- **Helper battery:** capacity 2400, flight 1 and work 0.5 a tick, sun 1.2 at full light (0.8 in deep space), Core 4 a tick within 32 blocks (its own `helper.coreRange`, not the 8-block `station.range`), fading below 10% to 25% power at empty; a flat drone slows and never stops; a Core's charge is free and works for anyone's drone; drones charge passively and do not seek a Core ("Helper drones, part 5").
- **Ship miniature:** the projector shows its own ship or the nearest within 64 blocks, with no way to pick another; a ship over 4096 blocks shows only the blocks copied first, not a scaled-down whole; Create's moving parts are left out, so a ship made mostly of them looks thin.
- **Map:** the radius of 64 and a new picture every 5 seconds; it shows each column's highest block, so a roof hides what is under it and a far rock above a station hides the station; only what is already loaded is drawn; a map on a ship is its deck plan with no dust or dots; a 17th map in view waits for a free texture; which entities get a dot.
- **Leave Shell is H:** free in vanilla and in this mod. It wakes at once, with no confirmation.
- **Shells have numbers, not names:** "Shell 2, 120 blocks off: 100%". The number is its place on the player's list and does not change.
- **Signal numbers, placeholders:** seat 1024, relay 2048; Dyson tiers +2048, +16,384, +262,144 and +20,000,000 on every node; static in the outer 0.25 of a range, 0.1 at a station; the 1.5 times at a station counts the Dyson bonus too.
- **Shell and seat prices, placeholders:** seat 40/30/20/40 dust and 60 s; Drone 30/30/20/20, 60 s; Mech 60/60/40/40, 120 s; Ship 200/200/100/100, 300 s.
- **A shell holds the basic body,** with the sections of its chassis and few modules; anything more goes on after the first link. There is no shell for the Shuttle or the Titan, and a shell cannot be folded up again.
- **Seat charge numbers, placeholders:** 0.5 energy a second, a third of full sunlight; twice that at a station. "At a station" uses the same range as the Replicator's bonus, 8 blocks of a Station Core, measured from where the main body was left.
- **Where the mirror stands:** on top of the seat, whatever its size, so a big main body overhangs it. A proper seat model can set this later.
- **Seat, before the picker:** right-click links to the newest idle shell on the list. The picker replaces this.
- **A seat is a full block for now:** there is no model yet, so nothing sits in it; the mirror comes next.
- **First Structure's platform:** read as "a Backup Core made, and 10 blocks placed", not a check that the core sits on the blocks. A real "core on a platform" check would need a new criterion and the core's position; say if it should.
- The repository has three remotes: `origin` (the forge over SSH, set up outside the sessions), `forge` (the same repository over HTTPS, from the upload) and `github` (the old home). Remove `forge` and `github`, or keep them? Nothing fetches either.
- The forge holds about 300 branches, old merged ones included, because every local branch was pushed. Prune the merged ones (as GitHub's were on 2026-10-31), or keep them as a record?
- The Heater's open details took safe defaults: its name ("Heater"), a piece of Carbon Flakes burns 800 ticks (40 s; coal in a Blaze Burner is 1,600), superheat costs 40 FE a tick from an 8,000 FE buffer, Forge Energy comes before fuel when both are there, and it opens at First Dust for 20/15/5/20 dust and 45 s. Placeholder textures (four, in the asset list).
- Checked in the client: a cold Heater and one fuelled by hand (the flakes leave the hand, the grille glows orange).
- **New ore veins:** redstone at 5% of large metallic and carbon asteroids, quartz at 5% of any silicate one, platinum at 3% of big metallic ones. Diamonds, lapis and emerald are left out until the owner says.
- **Stone veins:** 2 to 5% of the rock each, by kind: about a fifth of a silicate asteroid is other stone. A vein that sorts first by block id wins a cell, so a stone can shade a few ore cells.
- **Powder Snow:** the Harvester gives a Powder Snow Bucket, with no empty bucket spent, so each is a free bucket's iron.
- **A broken Fabricator** drops a job's items but not its dust, which only a body holds: that dust is lost. It could go back to the job's owner if they're online, or to a saved refund list paid at login.
- **A crash right after queuing** can double a job's payment: the chunk may be saved with the job before the player is saved without what they paid. Vanilla chests share it; a restart test (`aFabricatorJobIsNotDoubledByACrash`) would pin it down before a fix.
- **Events:** a cancellable "job queued" and a "job finished" event in `api.event` would let addons and KubeJS change a cost or block a job.
- **Whose items on a cancel:** a cancel gives the items to whoever cancels, not whoever paid. The screen (part 2) decides who may cancel.
- **Damaged items:** like the recipe book, it never spends a damaged item, so a modded crafting tool that comes back damaged works once. The crafting grid would take it.
- **Events:** the Replicator fires `ReplicatorJobFinishedEvent`; the Fabricator's own queued and finished events come in a later small PR (extensibility rule 4).
- **Energy on a cancel:** a cancel gives the items back but not the 1 energy, as the work had started. Say if it should come back.
- **Done jobs on a break:** a broken Fabricator gives back what a job took, even when that job was finished and only waiting for room in the output.
- Gravity Generator, taken safely while you were away: a fall in a field hurts by the distance times the field's strength (a weak field's jumps are soft); a Mech flying into a field stays on thrusters until it lands, as on Earth. Keep both?
- Sable spike: keep Sable (option A), the hybrid above, or option B? The spike says performance is no reason to leave; walking at any angle is the only reason found.
- **Wood prices:** a log and four planks both cost 8 Carbon, 20 s, so a log turned into planks in the Fabricator comes to the same. Only oak for now; other woods would be more recipes of the same.

Asked at the start of the 2026-11-06 7-hour stretch; the owner had gone, so these are the defaults taken (each easy to change):
- **Order of work:** land `ship-dust-drag`, `ship-crash-fast` and the three written fixes (Backup Core reworked after its review, railgun double catch, Tether Anchor on a ship); then the medium review fixes (ShipCrash, docked set-down, Replicator refund, machine drops, Spire crash, CogScript mixin, Remote Shell, Q/E, J key, held-body drawing); then Station Anchor A1/A2. Low batches and docs only if time is left.
- **A fourth Backup Core** (old saves can hold more than 3): it waits off the list and its owner gets a chat line saying it isn't listed; it joins when a slot frees and it next loads. (Other choices: take the next free slot at once; count physical cores and refuse placing while 3 exist.)
- **`core list <player>` debug command** (the reviewer's idea): built as its own small PR after the Backup Core fix, listed in `docs/debug-commands.md`.
- **Station Anchor:** A1, then A2 with the reviewer agent and the ship-layer fuzz; each lands once verified and reviewed.

From the second half of the 2026-11-06 stretch; each is the default taken alone and easy to change:
- **Outcome enums** (`StationAssembly.Result`, `DockingClampBlockEntity.Status`, `Nanites.Result` and seven more) are one entry under "Fixed sets" in `docs/design/extension-points.md`, rather than a line each.
- **Unreadable Replicator jobs** are given back when they reach the front of the queue (landed). The queue screen's mark for one further back (branch `replicator-unreadable-mark`) waits for a client check, with `helm-qe-drain` and `held-body-drawn`, as asked.
- **A datapack chassis's basic body** (`basic_body`) names its sections as item stacks and, optionally, its core module; every thruster and storage mount gets a Mk I module, as the built-in shells do. A datapack can't choose tools, sensors or better thrusters for it. Enough?
- **A built-in chassis a datapack overrides** with a `basic_body` unfolds into that declared body rather than the one in code: the data wins, as everywhere else.
- **The Electrolyzer's kept fluids** show nowhere on its item: no tooltip line until wanted.
- **The Station Anchor has no chest. This differs from your answer of 2026-11-06** ("a 9-slot chest, plus the hold", under "The owner's answers for the repo review"): A1 landed without one, and the plan is for the Anchor's screen to show its charge in A2. Say if the 9-slot chest should come back; adding it later keeps saves loadable.
- **Every station bonus counts at a Station Anchor:** Helper Drones charge near it and an Uplink Seat gets its range and charge rate, as at a Core. Only the Replicator speed and the size differ ("Station Anchor A1, PR 2").
- **The fastest station in range sets the Replicator's speed** when an Anchor and a Core are both near.
- **An unnamed Anchor's station is called "Outpost"** (a Core's is "Station"), so the two read apart on the HUD.
- **A plain right-click on an Anchor shows a status line**; only sneak-use assembles, as at a Core.
- **`HoloDisplay.Mode` is listed as a fixed set** (text, readout, model, body, globe, ship, map). Each mode needs its own renderer, so a registry would need a client-side renderer hook too. The other choice is a registry so addons can add display modes.
- **The Anchor's quarter Seat bonus includes the static band.** Your answer was "Seat bonus at 1/4". A seat at a station gets three perks: 1.5 times range, a narrower static band (0.1 against 0.25) and double charge. I gave the Anchor a quarter of all three, so its seat has 1.125 times range, a band of 0.2125 and 1.25 times charge (`station.anchorSeatShare`, one number for all three). The other way would be range and charge only, leaving the band as it is away from a station.
- **Moving a core by hand while one waits hands its slot to the waiting core.** A broken core drops a plain item (no id, owner or charges), so breaking a listed core to move it frees its slot for good: two seconds later the waiting core joins, and placing the carried core is then refused because the list is full. Moving a core by building it into a station or setting a station down keeps its slot (the 2-second delay, `BackupCores.ADMIT_DELAY_TICKS`). Default: as built. The other ways: warn in chat on the first hit of a listed core while one waits, or let a just-broken core's place in the list wait for its item for a while.
- **Changing the word pool renames unnamed stations.** The word comes from the id each time and is not saved, so a datapack that adds or removes words moves every unnamed station to another word. The other way would save the first word a station takes (one more saved field per heart). Default: not saved, since no built-in list changes and the player can name a station to fix it.
- **Should the Docking Clamp be crash-proof** (in `#void_reclaimer:crash_proof`)? Left as it was (not), since a broken clamp now lets its ship go. It is on the decisions page with the station hearts.
- **"Can't be read" is strict everywhere** (the review's finding 1): an item with one component whose mod has gone is kept whole as saved, unusable until that mod returns, rather than read at once without the component (which loses it for good). Default taken, as the safe and reversible one; lenient would need every kept list to drop the component on purpose.
- **A broken Fabricator loses what it keeps unread** (a gone mod's items in its jobs and output), with a warning in the log, since they can't drop as items. Default taken. The alternative is to carry them on the dropped Fabricator item (a data component) so they come back when it's placed again; say if that's worth building.
- **Replicator and Fabricator job items** (`ReplicatorJob`, `FabricatorJob`, which use `ModCodecs.eachOnItsOwn` and drop what they can't read) are left for a second PR. A cancelled job's unread items have nowhere to go; the default is a stash on the player's Replicator data, written back like the body's. Say if they should instead go into a wreck or a crate.

- **A part with one unknown data component** (say an addon that added a component to a thruster is gone, but the thruster's own mod is here) is kept whole as unread, so the part is missing from the body until the addon is back. Vanilla instead loads the item without the unknown component. Kept whole by default (nothing is lost, and the component comes back with its addon); say if a partial part is better than a missing one.
- **A dead body's unreadable job items wait in the Replicator's output list, not in its wreck** (a wreck holds stacks; these can't be read as stacks). They come back in the output when their mod does. That list is shared by every body, so these are the one way items travel between bodies. Default taken; easy to move into the wreck's raw contents later.
- **Closing is judged relative to the met block's ship** (default). The alternative, the ship's own speed only, would let a light ship rammed by a heavy one never be "closing", and the heavy one barely slows, so neither would break anything.
- **`STOP_SHARE` (a quarter) is a constant, not config** (default). Should "about zero" be a config number?
- **What villagers may dig away** (default: the tag above, Earth's natural ground). A player's dirt or stone counts as ground and is dug away. Say if they should dig nothing at all (a house on a slope would then wait for a flatter site).
- Survivors from before the tag: left counting for every Monolith in reach (the safe default, nothing changes for them). The other choice is that the nearest Monolith claims them on its next tick.
- **Locked recipes, spoilers (UI plan, 2026-11-06):** the plan page's answer is "Show all, as now" (changed three times there), but in the chat briefing you picked "Next milestone only, the rest folded". I followed the page: step 1.5 keeps every locked row visible with its condition and only adds new-unlock marks. Folding later rows into "N more designs later" is a small change if you meant the chat answer.
- **The orbit camera has its own invert, not vanilla's "Invert Mouse".** Default taken: a separate option, off, so turning one doesn't flip the other. The other way: follow vanilla's. Reversible: `OrbitCamera.onClientTick`.
- **What gives way at the bottom of the screen.** Default taken: the chat rises over the HUD (the HUD keeps its places, so a player's eye finds the bars where they always are), and the energy cells rise over a long health bar rather than the bar getting shorter. The other way: keep the chat where vanilla puts it and move the HUD instead. Reversible: `ChatClearance` and `HudSlots.rightHeightOverHealth`.
- **The pilot's rows stay right-aligned** against the screen's edge, while the flight readout, the tether and the module in the same stack start at its left (5 px right of the hotbar). Default taken: keep each where the player knows it. The other way: all left-aligned, one column. Reversible: `HudPiece.right` in `PilotHudLayer.pieces`.
- **Long lines on the narrowest screens are cut, not moved.** At GUI width 320 (640x480 at 2) there are 62 px right of the hotbar, so "THRUSTERS OFFLINE" and long ship names end in "...". The other place, above the hotbar's right end, is where the hint card, the held item's name and the action bar show. Default: cut. Moving the stack above the energy cells on narrow screens is a small change if you'd rather see whole words there.
- **Very large GUI sizes are not shot.** The plan asked for 1280x720, 1920x1080 and 2560x1080 at scales 1 to 4. The sweep covers every one of those GUI sizes at 360 high or less by an equal smaller window, and 1080p at 2 and 2560x1080 at 2, but not 1920x1080 or 2560x1080 at scale 1 (GUI sizes bigger than the 1280x720 screen). Those spread the HUD out and are the least likely to overlap. Default: leave them out. Covering them would mean a bigger headless screen and moving the game's window to its corner on every start.
- **Which shape each kind of mark gets** (UI 2.3, built unattended): rock dot, ore square, dust cloud plus, station ring, the lost body a cross, relic diamond, wreck triangle. A different pick is one line each in `MarkerShape`.
- **HUD scale (UI 2.2e, not started; needs a design).** The HUD's layout comes from the GUI's width and height (`HudSlots`, vanilla's `leftHeight` and `rightHeight`, the chat's rise), so scaling every layer would break the stacks. The default I'd take: scale only the free-standing corner pieces (the dust meter, the pinned objective, the signal bars and maps at the top right), by 0.5 steps, each placed from its scaled size. The question: is that enough, or should the stacks scale too (which means the slots measure in scaled pixels)?
- **HUD opacity (UI 2.2e, not started; needs a design).** ImmediatelyFast batches the HUD's draws, so a tint set around a layer may not reach them; each draw would route its colour's alpha through one helper, and vanilla's font draws an alpha under 4 fully opaque, so text needs a floor. The default I'd take: one opacity for our backgrounds and bars only, text left solid. The question: backgrounds only, or text too?
- **The rows right of the hotbar at GUI 320 (UI 2.4, measured).** At GUI width 320 (1280x720 at scale 4) the stack right of the hotbar has 62 px of room (`HudSlots.rightOfHotbarRoom`), at 427 (scale 3) 116 px and at 480 142 px. At 320 the long rows are cut: "Dampener ON" is 66 px and "LOW ENERGY 3.0k/16.0k FE" about 140; a short form such as "ENERGY 19%" (about 55) would fit. The default kept: they are cut with "..." at that one size. The choices: keep it; short forms picked when the room is short (supplies as a percentage, "ENERGY 19%"); or, under about 100 px of room, also join the two holds into one row of short marks ("RCS DMP", each lit or dim). Moving the rows elsewhere gains nothing: left of the hotbar has the same 62 px, and over its right half 91. My pick: the short forms and the joined row, as 2.4's word pass.
- **Narrow, not lifted** (made without the owner): beside a tall stack the card narrows to 190 px (often a fourth line) rather than rising above the stack, which at a Helm would put it in the middle of the screen over the view.
- **Section names** (made without the owner): the `ship` section (Helm speed cap) reads "Vessel" and the `ships` section (vessel thrusters and the vessel layer's physics fixes) reads "Vessels", mirroring the old "Ship" and "Ships". Better names could tell them apart ("Helm", "Vessel physics"), but each key is one section's name in both places, so that is a rename for later.
- **What reads Frigate** (made without the owner): every text naming the size class or its pieces, including item names ("Frigate Keel", "Remote Shell: Frigate", "Frigate Core Kit"). The pieces with no "Ship" in their names (Hull Segment, Engine Nacelle, Hardpoint and the rest) keep them.
- **The Starship milestone keeps its name** ("Starship", the milestone that opens the Frigate's drafts); its log now says "a frigate-sized body".
- **The lines** (made without the owner): Helm = pilot, vessel, docked-at, thrusters; Clamp = holding (name, block count) and how it lets go, or why it is empty. Speed, fuel and power stay on the pilot HUD, not the goggles.
- **Thrusters while docked** count the station's too, since the Helm flies the whole station then.
- **"No thrusters"** and the not-on-a-vessel/station lines are gold (a problem); an empty clamp with nothing at its face is grey (normal).
- **The lines** (made without the owner): what it shows and the one thing a player can do to it (sneak-use for the next readout). Not shown: its colour, size, height or whether it turns to the viewer; say if any should be.
- **The lines** (made without the owner): name, assembled and how big against the heart's limit, the Replicator bonus with its range. Not shown: the drone-charge and Uplink Seat shares (the Anchor's half and quarter), the owner, the chest's fill; say if any should be.
- **The block count is up to 10 s old**, so placing blocks on a big station isn't counted at once; counting every second would read every cell of a 50,000-block station's box once a second.
- **"Not a station yet" is grey**, not gold: a heart in the world is a normal first step, not a fault.
- **The Helm hint's words and title** (made without the owner): title "Helm linked", in the AI's voice like the other cards ("Thrusters online", "Tether clipped"). It names the movement keys, roll and Leave Seat, not Free Look, pitch/yaw arrows or the steering toggles, to stay a short card; the Helm's Ponder names Free Look.
- **No `until` for the Helm hint:** it stays its 30 seconds even if the player gets up sooner. A condition "left the seat" could end it early; not added.
- **What counts as a background** (my call): the bars' empty tracks and the boxes behind the map and the planetary grid. These stay solid:
  - the attitude box's rim, a 1 px frame around the instrument;
  - the busy tool module's dimming over its icon, which means "busy";
  - the signal bars' unlit bars, which show how many bars there are;
  - the hint card, a kit card whose layered fills would show through each other;
  - vanilla's chat background, which has its own vanilla option.
- **HUD scale covers the corners only** (your default for the stretch): the dust meter and pinned objective at the top left, the signal bars and map at the top right. The top centre, the stack right of the hotbar and the markers keep the GUI scale. Default taken; say if more should scale.
- **A big corner grows only as far as its quarter of the screen** (my call): the setting is the GUI scale the corners are drawn at, capped at the largest whole scale that keeps the corner within half the screen's width and height, never below the GUI scale. The alternative was to let it overlap on small screens.
- **The option is one number for both corners, named "HUD corner size"** (my call), 0 following the GUI scale, 1 to 6 an absolute GUI scale (not a multiplier), so every size is pixel-sharp.
- **The four wordings** (made without the owner): "The frame is not closed. It needs frame blocks all the way round, standing upright."; "The frame is too small. It needs at least %s by %s blocks inside."; "The frame is too big. It can hold at most %s by %s blocks inside."; "Something is inside the frame. Clear it to light the portal." Say if any should read differently.
- **Action bar, not chat** (made without the owner): the same place the link failures show. Chat would keep it after it fades.
- **Which keys get a context** (made without the owner): only the keys that mean nothing elsewhere. The plan also named Separate, creative thrusters and Recall for the body's context; they stay in-game keys, as none shares a key with the Helm's and moving them would only switch them off at a Helm. The RCS lock and Helm steering toggles stay in-game too, so they can be set before sitting down.
- **The Controls screen's red marks stay** (Q/E and Left Alt): NeoForge marks shared keys whatever their contexts. A mixin could hide marks between the Helm's and the body's keys; not built.
- **How Leave Seat gets up** (made without the owner): it holds vanilla's sneak for up to 10 ticks rather than sending a new packet, so vanilla's dismount and the seat's dismount spot apply unchanged. Default kept; a packet is the other way, if a mod ever cancels the sneak.
- **Leave Seat unbound falls back to Shift** (made without the owner), so a player who clears the key is never stuck in the chair.
- **The HUD line's words**: "BACKSPACE: LEAVE SEAT", short "BACKSPACE: EXIT", dim, at the top of the pilot's rows; the key in capitals, as the falling warning shows the jump key.
- **5.1 split into three PRs**: a, the key, Shift and the HUD line (this); b, key contexts for the Helm and the body; c, a first-time hint.
- **The wording of each result** (made without the owner), in lower case after "The link failed: ": for example "the other half is too far off to join", "your main body could not be read, so you stay in the shell", "the shell's surroundings took too long to load", "something stopped it" (an addon said no) and "something went wrong, and the move was undone". The full list is in `ModLangProvider` after `message.void_reclaimer.uplink.failed`; say if any should read differently.
- **The tree's shape and icons** (made without the owner): the trunk in the order of play, the sky and Earth as two branches from Dense Swarm, Complete Shell and Still Calling challenges, Earthfall and Restoration goals; icons are a fitting item each (Dust Sensor for First Dust, Ship Keel for Starship, Terraforming Spire for Restoration, ...).
- **No toast and no chat line from the tab** (made without the owner): the milestone toast already says what was reached and what to do next.
- **Schematics and logs hidden until found** (made without the owner), so the tab doesn't list every wreck's secrets.
- **The root reads "Void Reclaimer", "Wake in the void, gather its dust, and take Earth back"**, on black concrete (made without the owner).
- **A command grant meets the advancement** (made without the owner): `milestone grant` fires the trigger, so a test world given milestones by command shows them in the tab; a revoke leaves the advancement, as vanilla's advancements outlive what earned them.
- **What shows it is on** (made without the owner): only the action-bar message at each switch. A small HUD line while it is on ("ORBIT: O") could follow; it is in the ideas.
- **First person turns it off** rather than pausing it, so it never comes back on by itself on the next F5.
- **A screen pauses it** (the view eases back, it stays on), so the inventory or the Replicator never opens with the camera swung round.
- **The words** (made without the owner): pushes as FWD BACK LEFT RIGHT UP DOWN; turns as ROLL, PITCH and YAW, each with its two ways as letters (the key names say "Nose Up", the HUD's attitude line already says PIT, so PITCH). Short forms keep codes like the rest ("STR MOUSE", beside "DMP ON", "THR 4"); the turn codes became RL RR PU PD YL YR (was NU ND), to match PITCH.
- **The steering row always shows, in the normal colour** (made without the owner): it is a mode, not an on/off.
- **The prograde marker's look** (made without the owner): a ring with a dot and three fins, as flight instruments draw it, and the retrograde a crossed ring, both cyan like the pilot's rows; off the screen it is pinned to the edge, dim, rather than hidden, so a pilot always knows which way the drift goes. Hidden under 0.1 b/s.
- **Its own layer id `prograde`** (made without the owner), so a player can hide it and keep the attitude box (`pilot`).
- **The vertical speed** (made without the owner): only in `ruined_earth`, always while on a ship there, normal colour (no warning colour for a fast sink yet: there is no ground-distance data to judge it by).
- **The short energy form is "PWR 19%", not the plan's "ENERGY 19%"** (my call): "ENERGY 100%" is 64 px, 2 more than the room on the smallest GUI. "PWR" matches the pilot rows' other three-letter labels (THR, HDG, PIT, ROL) and leaves room for "LOW PWR 24%".
- **A row too wide for its room wraps rather than being cut** (my call), up to three rows, after any short form: a warning keeps its meaning ("FALLING:" over "DMP OFF") at the cost of a row. Lines in other slots are still cut.
- **The joined "RCS DMP" row shows only where the two rows don't fit** (your default for the stretch said one joined row at GUI 320): wider screens keep the two worded rows.
- **Step 2.5 was split into three PRs** (made without the owner, during the 8h stretch): a, the rock scan and dust samples; b, the markers' order and labels through a shared `EdgeMark`; c, the stacks' lines and the pinned objective's. All three use one memo (`PerTick`) that is worked out afresh on a new tick, a new body or a new room, and leaves what shows unchanged. Ticks come from a client tick counter, not the level's game time, so the memo also moves on while paused and after a language or option change. Data that arrives in the middle of a tick (a marker payload, say) shows on the next one, at most 50 ms late.
- **What counts as new** (made without the owner): a frame is new when its size class differs from a tick before; a sensor when it was not fitted before in this play session (since joining the world), not ever: knowing "ever" needs saved per-player data, which the log lines in 3.2b may bring. A sensor taken off and fitted again in one session comes back quietly.
- **The look** (made without the owner): a full-width scan line in the HUD's cyan over half a second, a light veil under it (the HUD below the line looks still dark), the words a third of the way down, in capitals over the part's name; over every layer, the chat too, for that second. Hidden by F1 and by id (`boot`).
- **No sound** for now: the boot waits on the owner's sounds like the other cues.
- **HUD distances are "19 b", screens and tooltips say "19 blocks"** (my call, from the plan's "blocks and b/s everywhere"): the HUD has no room for the word. Speed is "b/s" in both.
- **Health is counted in the bar's points** (my call): the HUD bar already showed "20 / 20", while tooltips and the Body tab showed hearts (10). The alternative was hearts everywhere, the bar included, which halves every number and gives halves.
- **Debug readouts keep m/s** (my call): `HandlingReadout` and the speedway are for building the mod, not play, and their tests read the numbers. A block is a metre, so the numbers are the same.
- **Where the name goes** (made without the owner): a third row over the attitude box, not the pilot stack right of the hotbar, which already has up to 12 rows plus Leave Seat, the tether and the module and at GUI 320 would reach the top centre.
- **While docked the row names the station, not the vessel** ("Docked: Test Station"; "Docked" alone where it doesn't fit): the pilot knows which vessel they sit in, and the station's name is the news. Same colour as the other rows.
- **An unnamed vessel shows "Vessel"** rather than nothing, so the row's place stays the same.
- **Three Lua functions** for the Helm (`getVesselName`, `isDocked`, `getDockedTo`), by the standing rule that a block's state is readable by CC.
- **What reads vessel** (made without the owner): every lang value but the relic and schematic logs (`log.*`: the story's ships stay ships) and the body socket names. The config screen's names and tooltips (40 entries such as "Ship frame range") get their own PR, 7.1c.
- **The Titan saucer's tooltip** says "a body over 60 blocks long" (it said "a ship"): a Titan is a body, not a vessel.
- **Ponder scene ids stay** (`ship_parts` and the rest); only their titles and texts change.
- **A heading row is the height of a page row** (made without the owner), so the list keeps one row height; a shorter heading would fit more pages, at the cost of some scroll math. Could change if the list feels long.
- **Five categories, and their names** (made without the owner): Basics, Making, Self, Vessels and Restoration. "Self" rather than "Body", which is a page; "Restoration" rather than "Earth", which is a page too. Vessels and Restoration have one page each for now; later pages (stations, helper drones, relics) would join them.
- **Categories have no icon** (made without the owner): a heading is text in the accent colour, like the Controls table's headings. An `icon` field can come later without breaking packs.
- **A page with no category, or one no pack has, goes under "Other", last** (made without the owner), rather than being hidden or failing the load.
Made without the owner; look and wording:
- **The glyphs and words** of the marks (above), from the style guide's shapes, so a status reads without its colour.
- **Colours and shapes (reclaimer's ruling as UI owner, 2026-11-07):** green ✓ for Working; caution amber ▲ for Blocked and for going to charge, since both are fixable, not broken (red ■ stays for empty or broken, and 6.2 shows nothing broken); a neutral grey "…" for Waiting, since a drone waiting for work is not a problem, which keeps it apart from Blocked; cyan + for Charging; grey - for Idle.
- **64 blocks:** drones further away show nothing.
- **Placed drones at 45 % opacity**, so the held item's own links stand out.
- **Labels are seen faintly through walls**, like name tags, so a drone behind a station still says what it is doing.
- None left: the owner answered on 2026-11-07. In progress is amber (`Kit.CAUTION`), not cyan; the two lines under the map stay; there is no saved Spire list, so only towers in loaded chunks are marked.
- **Collect keeps its place and the page links move left** (made without the owner), rather than Collect moving on Systems: a button that never moves is easier to find. The links no longer sit under the page's own box.
- **The keys of pages not open yet sit under one "Other keys" heading** (made without the owner), not under their pages' titles: Systems doesn't list those pages, so their titles stay unread too. Our keys that no page lists go under the same heading.
- **The Codex's data shape** (made without the owner): one page per system with `after`, `order`, `icon`, `keys`, `ponder`, `recipes`, `title` and `text`. No categories: the screen (4.2b) will show the pages as one list (Systems) and gather their `keys` into a Controls view.
- **Twelve pages, and when each opens** (made without the owner): each opens at the milestone that opens its system. The texts are mine, in the AI's voice, from the design docs; they are short (two to four sentences).
- **The Replicator's page has no icon** (made without the owner): the Replicator is built in, with no item to draw.
- **Earth's icon is the Portal Frame** (made without the owner): the Atmospheric Portal is a block with no item.
- **The glyph is a `sprite` field on the page** (made without the owner), not a hidden icon item: it stays data, a pack can use it with its own resource pack, and there is no item to hide from JEI and the creative tabs. Could be an item instead if you'd rather the glyph also show in item slots.
- **The tabs stay text-only** (made without the owner): "The Replicator tab's own icon" is read as JEI's category icon (part 2), not an icon on the AI's Replicator tab.
- **Placeholder art** (made without the owner): Retro Diffusion needs your key and paid calls, so none were made unattended; the prompt is in the asset list.
- **Keys are bound alone, without Ctrl, Shift or Alt** (made without the owner); modifier combinations stay in vanilla's Key Binds, which Change Keys still opens.
- **Left and right click don't bind** (made without the owner): left chooses another row and right gives up, so a stray click never binds a key to a mouse button; the middle and side buttons do bind.
- **Labels "Ponder" and "Recipes"** (made without the owner): Create's own word for its scenes, and JEI's for its screen; not in the AI's voice, as buttons are plain.
- **Hidden, not greyed** (made without the owner): a page with no link, or no JEI, shows no button at all. The two keep fixed places.
- **Recipes opens how the item is made, not its uses** (made without the owner).
- **Esc from Ponder closes everything** (Ponder's own behaviour, kept): its back arrow and Backspace return to the Codex.
- **Esc goes straight back to the Codex** (made without the owner), past any scenes opened from the first, rather than one scene back: Backspace already steps back.
- **Three chips: Journal, Systems, Controls** (made without the owner). The Journal is the old Logs view, unchanged, and comes first, so a log toast's key still lands on what it announced.
- **Systems' layout** (made without the owner): the page list 110 px on the left, the page 188 px on the right, its header (icon and title) fixed while the text and keys scroll.
- **Controls: Movement first, under our own names** (made without the owner): "Thrust forward/back/left/right/up/down" for vanilla's movement keys, then each open page's keys under its title. A page with no keys isn't listed.
- **Change Keys opens vanilla's Key Binds screen** (made without the owner), from the primary button's place on Controls; there is no key editing inside the Codex.
- **Collect output hidden on Systems and Controls** (made without the owner): it belongs with the queue, which the Codex doesn't show.
- **Remembered for the session, not saved** (made without the owner): the chip and the chosen page last until the game closes.
- **Key rows' colours** (made without the owner): the action dim, the key in text white, headings in the accent colour.
- **The Codex opens on Systems** (made without the owner) the first time in a session, as the first chip; after that on the last chip chosen, as before.
- **One link for both buttons** (made without the owner): Uses shows the uses of the same `recipes` item, so a page needs no new field.
- **The range is 64 blocks from the hull, a constant** (made without the owner), not a config value: it only decides when the HUD starts showing the way in.
- **Nothing while docked** (made without the owner): the approach is for coming in; a docked vessel has no next clamp to show.
- **The station's spin counts** (made without the owner): the closing speed is against the clamp's face as it moves, not against the station's middle.
- **"Ready" means powered, face clear, and turned and level within 10°** (made without the owner); the landing-cell check stays the clamp's own, so a blocked landing shows only as a refusal once the clamp tries.
- **The block sits under the crosshair, in the centre slot** (made without the owner). Putting it in the stack right of the hotbar would make that stack too tall for the smallest GUI. Under the crosshair, the eye is already on the target.
- **The colours are the kit's green, amber and red for the verdict, with the pilot's cyan for the rest** (made without the owner). This follows the owner's "one red" answer.
- **On the smallest screens the rows are cut** (made without the owner). Under 382 x 287 GUI px (320 x 240, 341 x 256) the edge pushes the attitude rows in beside the block, so its rows get the 136 px between them and the middle. The verdicts were shortened to fit that ("CLAMP NEEDS REDSTONE", "TURNED AWAY: NO ROOM"); the alignment row at its widest is cut there. The other way, moving the block over the crosshair, would meet the top-centre stack.
- **The chat draws over the block** (made without the owner), as it does over the crosshair: at its default width it crosses the screen's middle under 640 GUI px, so the block does not push the chat up (that would lift it over the crosshair). `HudSlotsTest` lets the two meet and nothing else.
- **No drift rows** (made without the owner). The sideways drift is in CC's `getApproach().drift`. The target shows where to steer.
- **Jade moves, not our lines** (made without the owner): with both at the top centre, Jade's box goes under the Dust Sensor's, ore and weather lines, so the HUD never jumps when you look at a block. A player who moved Jade's box elsewhere in Jade's settings is not affected.
- **A mark under a top piece is drawn below it** (made without the owner): a wreck straight behind the dust meter is drawn just under the meter instead of hidden under it, so it is a few pixels off its true place.
- **No new packet** (made without the owner; the answer said "at once, with a new packet on unlock"): a milestone already reaches the client in the Replicator's synced data on the tick it is reached, so JEI now checks that data every tick instead of once a second. A packet of its own would carry the same news a second time. It refreshes as soon as a packet would.
- **Creative shows everything in JEI only** (made without the owner): the Replicator's own list still shows locked designs as "???" in creative.
- **The category's icon is the four dust kinds in a square** (made without the owner). Other choices were the Replicator's tab icon or a drawn "AI core" glyph; the dust square says what the Replicator eats and needs no new art.
- **The JEI tooltip reuses the Replicator's line** "Kind: N held, M needed" (made without the owner), so the two read the same.
- **The JEI icon is the same placeholder glyph** as the Codex page (made without the owner); it changes with the art when Retro Diffusion draws the real one.
- **Locked recipes are hidden, not shown greyed or as "???"** (the plan's wording, approved). Creative mode hides them too, as the Replicator does: unlocks are per body, not per game mode. `/void_reclaimer milestone grant` shows them.
- **Checked once a second** (made without the owner): a milestone reached shows its recipes in JEI within a second, with no new packet or event.
- **A whole Fabricator row answers R and U, not only its icon** (made without the owner), as a click anywhere on the row queues it.
- **"About 1 cloud in N"** (made without the owner) rather than a percentage, rounded to the nearest whole cloud, so Metallic (0.30) and Silicate (0.35) both read "1 in 3".
- **Clouds only** (made without the owner): Salvage and Break Down give dust back too, but every kind alike, so the line names only the clouds.
- **"+" greys out when the Fabricator would refuse** (made without the owner): the server's reason shows over it, and the missing slots show red. The alternative was always allowing "+" and letting the server say no on the action bar.
- **Shift + "+" fills the queue** (made without the owner), as a shift-click on a row does.
- **"+" covers the Fabricator's own recipes too, not only crafting** (made without the owner).
- **The inventory's dust reserves under the hotbar, the body full height** (made without the owner): closing the band left 100 px empty under the hotbar; this fills it and gives the body room.
- **The assembly view's blueprint grid in the AI cyan's mid tone `#1A86A6`** (made without the owner), was a steel blue; the view's dark navy stays.
- **The button shows greyed from the start** (made without the owner), so the goal is in sight before the pylons are charged; the old button showed only when it could act. Its tooltip names the last step only (the pylons), not the healed sectors before them.
- **Once the Shield is up, the row says so** (made without the owner) instead of standing empty.
- **Critical text is a lighter red, `#F27270`** (made without the owner): the status red `#C8363B` reads at 2.7:1 on the plum, too dark for text; it stays for fills and marks.
- **Worse stats in the assembly view are amber, not red** (made without the owner): a worse stat isn't broken, and red is kept for empty or broken.
- **A held Blueprint's wanted sockets are white** (made without the owner), was purple; amber would read as wear, which tints the same markers.
- **The Backup Core's sunlight bar is cyan** (made without the owner), was yellow: the style guide makes energy cyan.
- **The bar in the title row, with no title** (made without the owner): the lit tab names the screen. The alternative was the bar under a title plate, which needed a third row and less room for the recipe list.
- **R from Body or Logs goes to the recipes; R on the recipes closes** (made without the owner), and the same for E on the inventory. Esc always closes.
- **The bar's Replicator tab returns to the last category** (made without the owner), not always to Tools.
- **The subtitle drops "is up."** (made without the owner): "the same subtitle" kept as written would read "Shield Up" over "is up. The storms are over.", which says "up" twice and starts mid-sentence. It is now "The storms are over.". If you meant it word for word, it is one lang line in `ModLangProvider`.
- **The title is split** (made without the owner): "Climate Shield" as the title, "is up. The storms are over." as the subtitle. The whole of "The Climate Shield is up" as a title is 464 px wide, and runs off a 720p screen at GUI 3 (427 wide).
- **Default title times** (made without the owner): vanilla's 0.5 s in, 3.5 s held, 1 s out. Sending longer times would change every later title a player sees (the client keeps them), so none are sent.
- **The raiser's chat line is gone** (made without the owner): the title does its job, and the `climate_shield` milestone's toast and log follow at once.
- **Placeholder sounds** (made without the owner): the Shield is vanilla `block.beacon.activate` at pitch 0.8 on the master channel; low power is `block.beacon.deactivate` at pitch 1.4 on the players channel.
- **The card over the chat** (made without the owner): the card wins while both show (it lasts about 30 seconds; chat stays readable with T), and it hides while the chat is open. It also now draws above the F3 screen.
- **A space glyph for U+00A0 in the game's default font** (made without the owner): any text with a non-breaking space now shows a 4 px space, the width of a normal one, instead of nothing. Only our two hints use it.
- **The opacity option's new key** (made without the owner): a value set under the old key since last night is dropped and starts again at 100.
- **Which red is the one red** (made without the owner): the status red `#C8363B`, the one already in the style guide's palette and the textures. If you meant the lighter `#F27270` for both, it is one constant in `Kit`.
- **The grid's label stays dim** (made without the owner): the answer was about the grid lines; the label was steel blue too before 4.3b, but a text colour comes from the one set.
- **Better stats stay green with no up arrow** (made without the owner): the answer named worse stats only.
- **The pulsing ring is the marker's own colour** (made without the owner), not white, since white was the colour you set aside.
- **The "log line" is a chat line** (made without the owner). The chat keeps it to read again and the narrator reads it. The other choice was a Journal row in the Codex, like the hints' rows, which would need the server to keep it; left out.
- **Frames share one line** (made without the owner): "The Body tab shows its mounts and how much mass it carries." The five size classes could each get their own line (`body.void_reclaimer.size.<path>.online`), worded by you, since what a frame brings is a design and story call.
- **The lines name no keys** (made without the owner): the Relic Scanner's ping key and the Signal Mapper's hide key are in the Codex's Controls and the hint cards. A line that named a key would need the key passed in, which a pack's line can't do.
- **Closing the screen renames the core with what was typed** (made without the owner), as a sign keeps its text on Esc. The other choice was Esc throwing a typed name away, as an anvil does; a name lost by accident seemed worse than one kept by accident, and Rename still works.
- **"Full" is grey, the other reasons amber** (made without the owner): a full core is nothing to fix.
- **Tab leaves the Fabricator's search box** for the rows (made without the owner): before, the box kept Tab while typing. Every other key still goes to the box while it is in use.
- **Shift+Enter fills the queue** (made without the owner), matching shift-click; plain Enter makes one.
- **The open log's text is read out** when its row is chosen or reached (made without the owner): the narrator reads it as the row's hint, after the title and "Entry N of M". The other choice was the title only, which leaves a narrator user no way to hear a log.
- **"Entry N of M"**, not "Log N of M" (made without the owner): the Journal holds the milestones' logs and the hints seen, and "Entry" fits both.
- **The labels are "X east", "Y up", "Z south"** (made without the owner): the letter matches F3 and the word says which way the number grows. The other choices were the old narration words alone ("East", "Height", "South") or bare "X", "Y", "Z".
- **The power reads "80% power"** (made without the owner), with the shaft's speed on the same line, as the Probe's power and rotation both feed a shot.
- **Focus and choice stay apart** (made without the owner): the arrows move the focus, and Enter (or a click) chooses the design that Replicate makes. The other choice was arrows choosing as they go, as vanilla's lists do, which would change the detail box at every key press.
- **Where the row is comes last** in what the narrator reads, so the design's name comes first (made without the owner).
Made by `reclaimer` (the UI owner) without the owner, 2026-11-07:
- **Two steps for a sneak-use** on a station heart, preview then act, 10 seconds apart at most; a failed preview has no second step; CC `assemble()` stays immediate.
- **The outline:** cyan silhouette and bounds, problems amber with a cross, never red, no blinking.
- **The words** (above): plain, no colour names, the player's keys.
Made by this session:
- **Depth-tested lines**, so the outline hides behind blocks like a block outline; the problems are boxed slightly larger so they show at the surface.
- **Direction words** from the way the nearest problem lies most against where the player faces, and up or down against the world.
- **The outline's 10 seconds run on the wall clock**, the arming on game time: after an Esc pause the outline can be gone while the second step still works. It never shows longer than it stays armed, so it stays (`reclaimer`'s review agreed).
- **A hull past 65,536 cells** (only with the config raised past its default of 50,000) shows only its bounds.
- None left: the owner answered on 2026-11-07, the marks in the accent colour (`Kit.ACCENT`), the shapes as `reclaimer` ruled.
- **The way home looks like "‖", labelled "GATE n b"** (`reclaimer`'s shape and words, made without the owner; the colour is the owner's answer of 2026-11-07, the accent colour): the triangle is taken by wrecks, shells and home in deep space.
- **Hidden within 16 blocks of the gate** (made without the owner), as a station is within 24 and a wreck within 8.
- The client-only API types (`HoloModeRenderer`, `HoloPicture`, `RegisterHoloRenderersEvent`) live in `com.voidreclaimer.api` beside the rest of the API, not under `client/`: they are only ever referenced from client code, as NeoForge's own client events are. Default: keep them in `api` (moving them is a rename).
- A second renderer for one mode id is a load error, so no addon can replace a built-in mode's picture (`reclaimer`'s review, nit 2). Default: keep it refused, the safe choice; a replace (last one wins, with a log line) is a small change if the owner wants addons to restyle our modes.
- **Enter on a part place does what its click does** (4.4f, made without the owner): choose a mount, install, queue; Shift+Enter fits a pair as a shift-click does. A wrong Enter on an install can be undone with [Remove].
- **The details' text buttons stay mouse-only for now** (4.4f, made without the owner): [Remove], [Repair], the paint and trail chips, the blueprint chips and the area filters. Making them widgets is the next small step if wanted.
- **Enter opens or closes a socket's details** (4.4e, made without the owner), as a click on the row does; the narrator says "Details shown" on the open one, so a second Enter closing them is not a surprise.
- **The assembly view's Tab order starts at the tree** (4.4e, made without the owner), before Back and Exploded, as the tree is what that screen is for; on the Body tab the rows come after the 3D view button, which sits above them.
- **Enter cancels a focused job** (4.4d, made without the owner): the row's only press on the mouse is its "x", so Enter does the same, and the narrator says "Cancel" first. A cancel refunds the dust and items but loses the running job's progress. The other choice was Delete or Backspace, which the narrator could not name.
- **Shift with Up or Down moves a waiting job one place** (4.4d, made without the owner); plain Up and Down move the focus, as on every list. Nothing in the game says so, as text may not name fixed keys; `docs/design/ui.md` does.
- **What the log holds** (made without the owner, following the briefing's answer "first time ever, no toast"): a frame size class and a sensor each count once ever, so a Drone frame taken again after the Mech logs nothing new. A new world's first look logs its starting frame, so the Journal starts with the frame's row.
- **A Journal row and a boot don't match one for one** (from the review): two sensors fitted at once boot once but are logged as two, and a sensor fitted and taken off within a second boots but may not be logged. Kept as built: the log is about what the body has had, the boot about what the player saw. Another way, if the owner wants them matched: the boot plays only when the synced log grows.
- **Rows with nothing to say** (made without the owner): a sensor with no `.online` line, such as an addon's, gets no row, and nor does a size class or an item that no pack has any more; the log keeps them, so a row comes back with the pack. Another way: a row with the name alone.
- **Where the rows go** (from the briefing's "after the hints' rows"): all of them after the hints, in the order they came online, not mixed in time with the milestones and hints (nothing saves when a log entry came). A game time per entry would allow one list in time order.
- **Only the Dust page has a `uses` of its own** (made without the owner): Metallic Grains, the icon it already shows. The other built-in pages keep Uses on their recipe item. Say if another page should show a different item's uses.
- **The area filter and the tree's scroll come back too** (made without the owner), not only the chosen socket: coming back to the same screen should look as it was left.
- **Which lines name a key** (made without the owner): the five above. The Wreck Finder and Storm Scanner have no key of their own; the Dust Sensor's Cloud Scanner toggle is left out of its line, which already says what the sensor shows.
Made by the T14 on `reclaimer`'s brief, 2026-11-07:
- **Right and up only:** the row leaves out `drift`'s forward part, since the closing row already says how fast the hull nears the face. Other way: all three ("DRIFT F 0.8 R 0.3 U 0.1"), at the cost of a longer row.
- **Words, not signs:** "RIGHT 0.3", "LEFT 0.3" rather than "+0.3" or "-0.3", so the row says which way the vessel is going without a sign convention to learn. Other way: signed numbers, as CC gives them.
- **Its place:** third, under the closing speed, so the two speeds read together. Other way: last, under the verdict.
- **Always cyan:** the clamp doesn't check drift, so the row never turns amber. Other way: amber past some sideways speed (a new number the clamp would then have to enforce too, or the HUD would warn of something that doesn't refuse).
- **"NO SIDEWAYS DRIFT"** under 0.05 b/s both ways, the same dead band as "BACKING OFF", rather than "RIGHT 0.0 UP 0.0".
Made by the T14 on `reclaimer`'s brief, 2026-11-07:
- **Where it lives:** the common config's `ship` section beside `helmSpeedCap`, so it is in the mod's config screen and a server's file, not a per-player client option: the approach is worked out on the server.
- **Its bounds:** 1 to 512 blocks. The search walks only loaded clamps, so a larger range costs little, but past about 512 the clamp is usually in an unloaded chunk anyway.
- **A click elsewhere no longer gives up waiting** (follows from the answer, made without the owner): with the left button bindable, a click anywhere while a row waits becomes its key, as on vanilla's key binds screen, and only Esc keeps the old one. The other choice is to bind only clicks on the waiting row itself.
- **A modifier held before the row was clicked doesn't count** (made without the owner): it has to be pressed while the row waits. One modifier per key, the first pressed, as NeoForge allows.
- **A job's narration names no cancel key** (made without the owner): our text may not name a fixed key (`BoundKeysInTextTest`), so a narrator user is not told that Delete cancels; `docs/design/ui.md` says so. The other choice is an exception in that test for Delete.
- **JEI's Fabricator dust fix waits for your go:** branch `jei-fabricator-dust` (7969eb98, in `reclaimer-w3`) fixes the known issue that the Fabricator's JEI category draws its costs as plain squares with no tooltip. Its landing was stopped by Claude Code when the machine ran low on memory, and Claude Code said not to start it again unasked. Default: it waits; say go and it lands with `tools/ship.sh`.

## Setup (workflow step 1): done
- `CLAUDE.md` with plan, rules, toolchain versions, package layout, and settled decisions.
- ModDevGradle build (`build.gradle`, `settings.gradle`, `gradle.properties`, Gradle 9.2.1 wrapper).
- `neoforge.mods.toml` template: requires NeoForge 21.1.265+, Minecraft 1.21.1, GeckoLib 4.9.3+; JEI optional.
- Sodium, ModernFix, FerriteCore, and ImmediatelyFast added as dev-run-only (`localRuntime`) dependencies; compatibility rules in `CLAUDE.md`.

## Phase 1: Deep Space & Spawn: done
- `deep_space` dimension (datapack JSON): empty void, Y -2032..2031, fixed dim sun (`fixed_time` 12800), no mobs or weather, black fog.
- Sky (`DeepSpaceEffects`): full-sphere starfield and a small sun near the zenith; no clouds or rain.
- Spawn (`SpawnHandler`): new players and anyone stranded in a locked dimension are moved to the deep space spawn (config, default 0 64 0). Respawn always goes there (respects a future deep space respawn point).
- Dimension lock (`DimensionLock`): the Overworld, Nether, and End are blocked for all entities (portals and /tp), with a lore message. Creative and spectator players bypass it. Switching back to survival or adventure in a locked dimension sends you back. Nether portals can't be lit in deep space.
- Zero-G (`ZeroGravity`, `FallingBlockMixin`): gravity attribute is 0 for living entities, NoGravity for items, XP, and projectiles, falling blocks stay put. No fall damage. The vanilla "floating too long" kick doesn't trigger, because gravity is 0.
- Void boundary (`VoidBoundary`): soft push-back within 96 blocks of the build limits, client-side for the local player and server-side for everything else.
- Beds and respawn anchors (`SpawnDeviceBlocker`): use is denied with a lore message, no explosion.
- Energy (`EnergyData` attachment, `EnergyTicker`, `EnergyBarLayer`): replaces hunger (food pinned full). Idle drain, sunlight charging, emergency trickle below the 10% reserve, and low power mode at 0 with recovery at 5%. HUD cells replace the food bar and flash red in low power mode. Synced with NeoForge attachment sync.
- Debug command: `/void_reclaimer energy get|set <player> [amount]` (op).
- Datagen: `en_us.json` via `ModLangProvider` (`./gradlew runData`).
- Verified in a dedicated server (RCON) and a real client (Xvfb, with Sodium, ModernFix, FerriteCore, ImmediatelyFast, and JEI loaded): every behavior above was exercised.

### Placeholder assets
- `assets/void_reclaimer/textures/gui/sprites/hud/energy_empty.png`, `energy_empty_warning.png`, `energy_half.png`, `energy_full.png` (9x9 programmer art).
- The sun reuses vanilla `textures/environment/sun.png`.

## Phase 2: Zero-G Flight: done
- `ThrusterFlight` (shared): view-relative thrust (W/S look vector, A/D strafe, Space/Shift view-up), no drag, inertial dampener braking, hard speed cap. Active in zero-G for survival and adventure, and for creative when toggled.
- `LivingEntityTravelMixin`: replaces vanilla travel (and its air drag) for the local player under thruster flight.
- `ClientFlightController`: captures movement keys as `FlightInput`, clears vanilla walk/jump/crouch/sprint input, and sends changes with `ThrustInputPayload`. Handles the key bindings.
- Key bindings (Controls → Void Reclaimer): Toggle Inertial Dampener (Z), Toggle Thruster Flight (Creative) (V); `ToggleFlightSettingPayload`, with the server owning `FlightSettings` (attachment, synced).
- `ServerFlightHandler`: energy cost for thrust (2/s) and braking (1/s), and a 1-second-window speed check with teleport and `EntityTeleportEvent` resets.
- `FlightStats`: starter drone stats from config (mass 1, thrust 0.03, brake 0.04, top speed 10 m/s).
- `Energy` helper (consume / canPowerSystems / update) shared by energy ticking, flight, and commands.
- `FlightHudLayer`: speed and dampener/offline readout right of the hotbar.
- Verified in a real client (Xvfb, all compat mods loaded):
  - Thrust caps at 10.0 m/s.
  - The dampener stops you; with it off you drift about 10 m/s indefinitely.
  - Space/Shift move up and down.
  - At zero energy thrust does nothing, and the HUD shows THRUSTERS OFFLINE.
  - Energy drains while thrusting.
  - The creative V toggle switches between vanilla flight and thrusters.
  - No speed-check corrections during legitimate flight.

### Placeholder assets
- None new. The flight HUD is text only.

## Test & CI infrastructure: done
- JUnit 5 unit tests (19): `FlightPhysicsTest`, `FlightInputTest`, `EnergySimulationTest`. Pure logic was extracted into `FlightPhysics` and `EnergyRules` (behavior unchanged).
- GameTests (13), all passing, in `SpaceGameTests` and `FlightGameTests`:
  - zero-G entities and blocks; overworld gravity unaffected; void boundary push;
  - survival login, gamemode-switch, and respawn redirection; creative stays put; dimension lock;
  - sunlight charge, darkness drain, thrust cost, low power;
  - legal flight never corrected; speed hack pulled back. This closes the old "correction path untested" issue.
- Mutation-checked: disabling the falling-block mixin or the speed check makes the matching GameTest fail.
- `GameTestServerMixin`: the GameTest server now loads datapack dimensions (test-only effect).
- GitHub Actions `build.yml` runs build, unit tests, GameTests, and a datagen up-to-date check. Dependabot keeps the actions current.

## Phase 3: Cosmic Dust: done
- Sense of motion: `SpaceSpecksRenderer` (specks and speed streaks), `CameraSway` (off by default), `FlightSounds` and `ThrusterSoundInstance` (thruster and dampener loops), `ClientConfig`.
- `DustField` (deterministic cells, clouds, density, nearest-cloud search), `DustCloud`, `DustKind`, `DustFieldSeed` (synced level attachment, derived from the world seed).
- Cloud drag in `FlightPhysics` (`CloudDrag`), applied in `ThrusterFlight` on both sides.
- Dust collection: `DustTicker`, the `DustData` attachment (synced), and `FlightTracker.lastSpeed` from the server flight handler.
- Dust Sensor: the `DustSensorItem` item and creative tab; `DustSensorLayer` with readout, core and edge markers, signal bar, and echo; `DustMeterLayer`; `ClientSensorController` for pulse key B, echo, and hum; `SensorPulse` server logic; `SensorPulsePayload` and `SensorEchoPayload`.
- Commands: `/void_reclaimer dust get|set|locate`.
- Datagen: lang, `sounds.json` (vanilla placeholders), and the sensor item model.
- Tests:
  - 32 unit tests (+13): field determinism, rarity and size, density falloff, sampling, nearest search, echo accuracy and strength, blur bound, gain formula, capacity, drag, and the cloud top speed.
  - 21 GameTests (+8): seed derivation (the world seed doesn't leak), collecting the right kind, scoop beating trickle, no gain outside clouds, the capacity clamp, and pulse sensor, cost, cooldown, low-power refusal, and echo delivery.
  - Mutation-checked: removing scooping or the pulse cooldown fails the matching tests.
  - A unit test found that thrust could hold speed above the cloud's top speed; fixed.
- Verified in a real client:
  - Specks and streaks give clear parallax while thrusting.
  - The dust meter works.
  - The hum signal appears only when facing the cloud.
  - A pulse gives a "strong echo" marker toward a cloud 343 blocks away.
  - Inside an Ice cloud the readout shows 42% density with CORE and EDGE markers.
  - Speed held at 7.6 m/s in the cloud (expected about 7.5).
  - Ice dust collected and persisted across a restart.
  - No errors and no speed-check corrections.

### Placeholder assets
- `textures/item/dust_sensor.png` (16x16 programmer art).
- Sounds: `thruster` → `item.elytra.flying`, `dampener` → `block.beacon.ambient`, `sensor_pulse` → `block.beacon.power_select`, `sensor_echo` → `block.amethyst_block.chime`, `sensor_hum` → `block.note_block.bit` (vanilla events in `sounds.json`).

## Phase 4a: Replicator: done
- Replicator (key R, `ReplicatorScreen`): Tools / Modules / Blocks recipe tabs and a Logs tab. Locked recipes show "???" and a milestone hint. Costs turn red when you can't afford them. The game doesn't pause.
- Timed queue (`ReplicatorLogic`, `Replicator`, `ReplicatorData` attachment, synced):
  - Up to 5 jobs, with dust paid up front and refunded on cancel.
  - Uses 1.5 energy/s while working (config) and pauses in low power mode.
  - Output goes to the inventory. Overflow goes to a 9-slot output buffer, emptied with "Collect output". A finished job waits while the buffer is full.
- Custom recipe type `void_reclaimer:replicator` (`ReplicatorRecipe`: result, `DustCost` per kind, ticks, category, milestone), generated by `ModRecipeProvider`. Kept out of the vanilla recipe book. `ReplicatorActionPayload` carries queue, cancel, and collect.
- Milestones (`Milestone`): Awakening (on first login) and First Dust. Each unlocks recipes and adds an AI log entry, announced by a toast (`MilestoneToast`).
- Recipes:
  - Dust Sensor: M10 S15 C5, 20 s.
  - Scaffold ×8: S8, 5 s.
  - Salvage Tool: M15 S5, 30 s, unlocked by First Dust.
- Scaffold block (`ModBlocks`), tagged `void_reclaimer:salvageable`.
- Salvage Tool (`SalvageToolItem`, `Salvage`): breaks salvageable blocks fast, drops nothing, and refunds 50% (config) of the per-item recipe cost as dust.
- JEI: Replicator category (`VoidReclaimerJeiPlugin`, `ReplicatorJeiCategory`) showing dust cost, time, and the unlocking milestone.
- Tests:
  - 41 unit tests (+9, `ReplicatorLogicTest`).
  - 28 GameTests (+7, `ReplicatorGameTests`): unlocks, timed delivery, low-power pause, cancel refund, buffer and collect, salvage refund without drops.
  - Mutation-checked: ignoring low power, dropping the buffer, or removing the salvage refund each fail the matching test.
- Verified in a real client (all compat mods loaded):
  - The R screen and tabs work.
  - Queued 2 × Scaffold: 16 delivered, and silicate went from 50 to 34.
  - The Logs tab shows both entries.
  - JEI's Replicator category shows the Scaffold recipe. JEI's own R key (show recipe, in GUIs) doesn't conflict with ours (in game only).

### Placeholder assets
- `textures/block/scaffold.png`, `textures/item/salvage_tool.png` (16x16 programmer art).
- Milestone toast reuses vanilla's `toast/advancement` sprite. The Replicator screen is drawn with flat fills.

## Phase 4b: Nanite Swarm, Tether Anchor, Backup Core: done
- **Nanite Swarm** (`nanite/`: `NaniteSwarmItem`, `Nanites`, `NaniteTargeting`; `ClientNaniteController`):
  - Right-click builds the offhand block, or Scaffold from the inventory, in empty space 2–6 blocks ahead. The distance is stored in the item's `nanite_range` component; sneak + scroll changes it.
  - Looking at a block within reach builds against its face instead.
  - A white outline shows where the block will go.
  - Costs 1 energy per block (config) with a 0.5 s cooldown. Offline in low power.
  - Unlocked by First Dust (M20 S10 C10, 40 s).
- **Tether Anchor** (`tether/`: `TetherAnchorBlock`, `Tether`, `TetherData`, `TetherPhysics`; `ClientTetherController`, `TetherHudLayer`):
  - Right-click to clip on or off. While clipped, a leash stops you drifting past 16 blocks (config) and gently pulls you back.
  - Hold G to recall to the last anchor:
    - within 256 blocks, a 1 s hold starts a pull at 2× top speed costing 3 energy/s;
    - farther away, a 3 s hold teleports you for 25 energy, with a 60 s cooldown.
  - Recall works in the same dimension only and not in low power. While the pull runs, the server speed check steps aside.
  - The HUD shows "TETHER 12/16m" (orange when taut), the hold progress, and "RECALLING".
  - Breaking the anchor clears the tether.
  - Unlocked by First Structure (M15 S5, 20 s).
- **Backup Core** (`core/`: `BackupCoreBlock`, `BackupCoreBlockEntity`, `BackupCores`, `BackupCoreList`, `CoreCharging`; `BackupCoreScreen`, `DeathScreenCores`):
  - Up to 3 per player, each holding 0–3 charges.
  - Core UI: rename, charge instantly for Metallic 10 + Silicate 10, and a sunlight progress bar. Sunlight adds one charge per 12,000 lit ticks; deep space's sun gives 2/3 of that rate.
  - The death screen lists charged cores plus "Deep space spawn (free)". The chosen core spends a charge on respawn; if it's gone or empty, you go to the free spawn.
  - Unlocked by Diversified (M30 S20 I10 C10, 60 s).
- **Death marker** (`DeathMarker`, `DeathMarkerLayer`): "DROPS 123m" marker to where you died (when items drop), cleared within 8 blocks.
- **Milestones**:
  - First Structure: place 10 blocks, by hand or with nanites.
  - Diversified: hold 3 dust kinds.
  - Each adds a new AI log.
  - Criteria now take a `MilestoneContext`, and `ReplicatorData` counts placed blocks.
- **Starter nebula** (`StarterNebula`):
  - The `voidReclaimerStarterNebula` game rule (off by default) is read once when deep space first loads, saved on the level, and never re-read.
  - When on, four small pockets, one per dust kind, sit 450 blocks from spawn. The center reaches clients in `DustFieldSeed`.
- **Commands:** `/void_reclaimer milestone grant|revoke <player> <milestone>` and `/void_reclaimer core charge <player>`.
- **Save-data safety:** every saved attachment field has a default. Lists use lenient decoding, so one bad entry resets that field instead of failing the load.
- **Salvage:** Tether Anchor and Backup Core are salvageable.
- **Tests:**
  - 52 unit tests (+11): nanite targeting, leash and winch physics, core charging and core list, nebula placement, new milestones, and lenient decoding.
  - 40 GameTests (+12): nanite build, offhand, material and power; First Structure; clip, leash, winch energy and arrival, teleport and cooldown; core limit, ownership, sunlight, dust charging, rename distance, respawn at a core and fallback; death marker; nebula lock.
  - Mutation-checked: disabling core respawn, nanite energy, or the leash each fails the matching test.
  - The fake test client now acknowledges dimension changes (`hasChangedDimension`), so test players can take damage.
- Verified in a real client (all compat mods loaded):
  - The nanite outline shows, and building in empty space works (Scaffold 16 → 15).
  - Clipping an anchor shows "TETHER 1/16m". Thrusting away with the dampener off stops at 16/16m (orange).
  - Holding G shows "RECALL 60%", then pulls back to 1m with no speed-check corrections.
  - The core UI renames ("Home") and charges (M50/S34 → M40/S24).
  - After /kill, the death screen lists "Home (1)". Choosing it respawns at the core, and "DROPS 9m" points back.
  - Revoking a milestone shows the toast again.
- Bugs found in the client and fixed:
  - Right-clicking an anchor or core while holding a block toggled the block's own action instead of placing against it. Building tools now skip it.
  - A milestone reached while offline was granted before the client's first data sync, so no toast appeared. Milestone checks now wait 2 s after login.

### Placeholder assets
- `textures/item/nanite_swarm.png`, `textures/block/tether_anchor.png`, `textures/block/backup_core.png` (16x16 programmer art). Tether Anchor and Backup Core are plain cubes (`cube_all`).
- Sound: `nanite_build` → `block.amethyst_cluster.place`.
- The core screen and the death screen list are drawn with flat fills and vanilla buttons.

## Fix: stuck tutorial hint
- Vanilla's "Move with WASD" tutorial toast never cleared, because thruster flight replaces walking input. `ClientFlightController` now ends the vanilla tutorial once thruster flight is active.

## Create is now required
- Create 6.0.10 is a required dependency (`neoforge.mods.toml` range `[6.0.10,6.1)`, compiled against the Modrinth release jar).
- Verified: build, all 40 GameTests, and the client with Sodium, ModernFix, FerriteCore, ImmediatelyFast and JEI. A creative motor spins cogwheels in deep space, with no errors.
- `TestPlayers` declares every registered play payload on its fake connection, because Create sends its own packets on login.
- Known: on software OpenGL (the headless test client) Flywheel logs a GLSL 4.60 error and falls back; on real GPUs this shouldn't appear.

## Cloud scanner: done
- `CloudShape` (pure): the true cloud edge on a 16×32 latitude/longitude ray grid, at density 0.05, refined by bisection.
- `CloudScannerRenderer`: with a Dust Sensor, key N toggles a wire mesh with a faint tint in the kind's color for clouds within 512 blocks. Meshes are computed in the background and cached. Drawn unfogged; fog state is restored afterwards.
- Client config `cloudScanner` (default on) is saved when toggled.
- Tests: 54 unit tests (+2, `CloudShapeTest`: no dust beyond the edge, dust at the edge, lumpy, deterministic, closed seam). Mutation-checked: returning the outer bisection bound fails the test.
- Verified in a real client: an Ice cloud seen from inside (grid around you) and from outside (lumpy globe); N turns it off and on, and the setting persists.

## Create Aeronautics spike (superseded: Aeronautics is now required, see Foundations)
- Retested on branch `claude/aeronautics-spike` (never merged; results in `AERONAUTICS_SPIKE.md` there).
- The first spike's "flung away" ships were falling: the zero-G `dimension_physics` file wasn't in effect. With it, platforms rest in `deep_space`, players can ride moving ships, and height and f32 precision were not factors.
- Propellers and balloons need air, so they give no thrust in vacuum. Phase 7b adds our own Space Thruster and a Helm block.
- `sable64bit` (f64 physics) keeps far-out positions exact; recommended, not a dependency.
- Upstream: an intermittent start-up deadlock between Aeronautics/Simulated/Veil and Create render classes in client-dist runs; keep Aeronautics out of CI datagen.

## Phase 5a: Body data: done
- **Body model** (`body/`):
  - `SizeClass` (Drone 0.4, Mech 1.2, Ship 3.0 via `generic.scale`) and `PartKind` (frame, core, thruster, storage, sensor, tool, cosmetic).
  - `PartStats` is a default data component on part items. `BodyData` is the synced, persisted attachment and defaults to the starter drone.
  - `BodyStats` holds the pure stat math; `BodyRules` holds the pure install rules.
- **Stats from parts:**
  - Flight (`FlightStats.of`), energy capacity and solar rate (core), max health, reach and dust intake (frame), inventory rows and dust capacity (storage).
  - Scale, health and reach are applied as transient attribute modifiers on login, respawn and every change.
  - The starter Drone (frame, Core Mk I, Thruster Mk I) has exactly the Phase 2 handling.
- **Soft mass limit:** past the frame's budget, acceleration, braking and top speed fall and thruster energy use rises.
- **Tier gate:** parts need a core of at least their tier; a weaker core is refused while higher-tier parts are installed; frames need the core tier too.
- **Frame swap:** parts move into the new frame's slots in order; parts that don't fit (slot count or size class) and the old frame go to the inventory. Frame and core can only be replaced.
- **Inventory rows** (`InventoryLock`, `InventoryLockMixin`, `SlotLockMixin`):
  - The drone has the hotbar plus 1 row; frame base rows and storage parts unlock up to 36 slots.
  - Locked slots never take new items (pickup, `/give`, menus, shift-click) but can still be emptied, so nothing is trapped.
  - Creative and spectator are exempt. Locked slots are greyed out in container screens.
- **Modules:**
  - The Dust Sensor works only when installed in a sensor slot.
  - The Nanite Swarm and Salvage Tool are tool modules, used with an empty main hand. Nanite: right-click in empty space; sneak + right-click on a block builds against it; sneak + scroll sets the range, stored on the installed module.
  - Carried module items do nothing. The module wheel (hold Left Alt) picks the active tool; the HUD shows it above the flight readout.
- **Body tab** (6th Replicator tab, `BodyPanel`): slots by kind, the stats panel, the selected slot's part with [Remove], installable parts from the inventory (invalid ones dimmed with the reason), casing material, thruster trail and accent swatches.
- **Cosmetics:** casing (Andesite, Brass, Copper), accent tint and thruster trail are stored now; trails are drawn as dust particles while thrusting. Models come in 5b.
- **Content:**
  - Drone, Mech and Ship frames (Ship defined but not craftable until Phase 6); Core Mk I/II; Thruster Mk I/II (Mk II needs a Mech); Storage Pod Mk I/II; Brass Trim and Cogwheel Crown cosmetics.
  - A new **Parts** recipe tab, and the **Expansion** milestone (any dust kind at capacity), which unlocks Mk II parts and the Mech frame.
- **Command:** `/void_reclaimer body get|reset <player>`.
- **Tests:**
  - 60 unit tests (+6, `BodyStatsTest`).
  - 46 GameTests (+6, `BodyGameTests`: starter stats on join, install/remove item movement and rules, Mk II core and Mech frame swap with transfer and scale, locked slots, Nanite module with an empty hand, Expansion). Sensor and salvage tests now install modules.
  - Mutation-checked: disabling the lock or the tier gate fails the matching tests.
- Verified in a real client:
  - Drone body (6 hearts, scale 0.4); the Body tab shows the starter stats.
  - Installed the Dust Sensor (HUD and scanner return) and the Nanite Swarm from the inventory.
  - Empty-hand build in space (Scaffold 15 → 14); module HUD; locked rows greyed in the inventory; module wheel; thruster trail particles; no speed-check corrections.

### Placeholder assets
- Item textures: `drone_frame`, `mech_frame`, `ship_frame`, `core_mk1`, `core_mk2`, `thruster_mk1`, `thruster_mk2`, `storage_mk1`, `storage_mk2`, `brass_trim`, `cogwheel_crown` (16x16 programmer art in Create-like colors).
- The body itself is still the vanilla player model, scaled. Casing, accent and cosmetic parts aren't visible until 5b.
- Thruster trails use vanilla dust particles.

## Extensibility + body sections: done
- **Extensibility** (`api/`):
  - Datapack registries for dust kinds, milestones (with code-registered criterion types), Replicator categories, casings, trails, size classes and chassis.
  - Code registry for tool module types; data components for sections and modules; the `#void_reclaimer:modules/dust_sensor` tag.
  - Events: `DustGainEvent`, `MilestoneReachedEvent`, `ReplicatorJobFinishedEvent`, `BodyStatsEvent`, `BodyChangedEvent`, `ModuleUseEvent`.
  - The full list is in CLAUDE.md under "Extension points". A GameTest-only datapack (`void_reclaimer_test`) and tagged test listeners cover each one.
- **Body sections** (replaces frames and part slots):
  - A core section names a chassis: a tree of sockets, each with accepted socket types, a parent and a pivot. Sections offer module mounts.
  - Only the core is required; missing sections leave their sockets (and children) empty.
  - Built-in: Drone (hull, rotor arms, sensor dome, tool claw) and Mech (torso, pelvis, head, arms, legs; Mk II forearm and shin). The Ship keel is defined but not craftable.
  - Old frame/part saves migrate on load (frames become their chassis's basic sections). Old frame items are aliased to the new core sections. The body is kept on death.
- **Body tab:** socket tree with area filters, the selected socket's section and mounts, candidates from the inventory, condition and repair, per-section paint, and the Blueprint row.
- **Paint:** the body default plus per-section casing and accent overrides.
- **Wear:** sections and modules lose condition with thrust time and tool use (config). Below 50% condition, efficiency falls up to 25%. Repair costs about 20% of the recipe dust. Wear never breaks a part, and there is none in creative.
- **Body Blueprint** item: save the current body, apply it from the inventory, and queue Replicator jobs for missing parts.
- **Replicator recipes with several outputs:** `results` list and optional `title`. A job waits until the output buffer has room for all of its items. Kits: **Drone Kit** (hull, dome, claw, 4 rotor arms) and **Mech Core Kit** (torso, pelvis, head).
  - Salvage prices a part by single-item recipes first, kits only as a fallback. Blueprint queueing picks the cheapest recipe per wanted part.
- **Tests:**
  - 67 unit tests.
  - 63 GameTests (new: `ExtensionGameTests`, `SectionCareGameTests`, kit delivery; `BodyGameTests` rewritten).
  - Mutation-checked: each new test fails with its feature broken.
- Verified in a real client (with the performance mods):
  - Old save migrates; the Body tab shows the socket tree, stats, looks and the Blueprint row (Save, Apply, Queue).
  - Kit rows show "+N" for extra parts. A Drone Kit job took 40/20 dust and delivered all 7 parts. JEI shows kit parts in a row under the text.
  - Fixed during the check: the trail chip, Blueprint chips and locked-recipe "???" overflowed their areas.

### Placeholder assets
- Item textures for all section items (`drone_hull`, `rotor_arm`, `rotor_arm_mk2`, `sensor_dome`, `tool_claw`, `mech_*`, `ship_keel`) and `body_blueprint`. They are 16x16 programmer art.

## Foundations: Aeronautics required, Dyson Sphere counters and sky: done
- Create Aeronautics 1.3.2 and Sable 2.0.6 are required (`neoforge.mods.toml`, `gradle.properties`); runtime and test-runtime only.
- `dimension_physics/deep_space.json`: zero physics gravity, pressure and drag, so Sable sub-levels don't fall.
- `dyson` package: `DysonSphereData` attachment (saved, synced), `DysonTiers` (pure math), `Dyson` (launch entry point), config `dyson.latticeStart` / `dyson.shellTotal` (placeholders, the doc leaves them open).
- Milestone criterion `dyson_tier` and milestones `dyson_tier_1..4` for the AI log; `MilestoneContext` gained `dysonTier`.
- Command `/void_reclaimer dyson get|set satellites|trusses <n>`.
- Sky (`DysonSky`): swarm points, lattice, shell, corona and conduits, sun tint and dimming.
- Tests: unit (`DysonTiersTest`, `DysonTierCriterionTest`), GameTests (`DysonGameTests`, 3), separate Aeronautics GameTests (`AeronauticsGameTests`, 2, `./gradlew runGameTestAeronautics`, own CI job). Mutation-checked: removing the physics file makes both Aeronautics tests fail; removing the milestone check makes two Dyson tests fail.
- CI: `runData` now runs with a timeout and up to 3 attempts because required Aeronautics brings the upstream start-up deadlock into it.
- Merged the unmerged `claude/handoff-notes` commit (`HANDOFF.md`, `tools/client-test/`).

### Placeholder assets and texts
- The Dyson sky uses untextured coloured quads (no texture files).
- Log texts and titles for `dyson_tier_1..4` in lang are placeholders awaiting the user's lore.
- `dyson.latticeStart` = 1 and `dyson.shellTotal` = 1000 are stand-in numbers.

### Not done yet
- Power beams to the Quantum Receiver Dish (needs that block).
- Solar charging is not reduced by the Dyson tier (see `CLAUDE.md`).
- Display strings still say "Ship", not "Starship".

## Audit fixes: done
From an outside audit, each checked against the code first (several claims were stale or wrong).
- **Nanite Swarm against blocks in flight:** thruster flight clears the vanilla sneak flag, so the server's `isShiftKeyDown()` was always false and block-targeted builds never worked in deep space. `BodyActionPayload` now carries the client's sneak key; `Modules.use(player, sneak)` and a new `ToolModuleType.use(..., sneak)` overload (defaults to the old method) use it.
- **Removing a storage module:** room is now counted under the new body's slot limit, so a removal that would leave no room is refused instead of dropping the item into space.
- **Max health on relog:** the body's max health modifier is permanent, so it is saved and vanilla doesn't clamp a bigger body's health on login.
- **Tether recall:** the teleport checks the anchor block still exists (the chunk may have been unloaded when it was removed) and clears a stale anchor. The client's held-key flag resets on disconnect. Not covered by a test: it needs an unloaded chunk.
- **Build:** `exclude('.cache/**')` (the old pattern never matched, so the datagen cache shipped in the jar).
- Tests: three GameTests and a payload codec unit test, mutation-checked (reverting each fix fails its test).
- Not done: shift-click onto a partial stack in a locked slot, Create's nested libraries on the compile classpath (do it with the first code that imports Registrate, Ponder or Flywheel), the GitHub default branch (a repo setting).

## Phase 6: Asteroids: done
- `AsteroidChunkGenerator` (`void_reclaimer:asteroids`, replaces `minecraft:flat` in `deep_space.json`), `AsteroidField` and `AsteroidBody` (pure, unit-tested): sparse clusters on a 1024-block grid, small rock fields, large bodies, rare giants up to about 300 blocks wide, spawn kept clear, kind from the nearest dust cloud.
- Blocks `asteroid_silicate`, `asteroid_ice`, `asteroid_carbon`, `asteroid_metallic`, tag `#void_reclaimer:asteroid_blocks`.
- **Mechanical Drill** (dust refund, no drop) and **Matter Harvester** (block drops whole): tool modules, Replicator recipes in the Tools tab, unlocked by First Dust. Asteroid rock cannot be broken without one, and neither works in low power mode. Config `asteroids.drillEnergy`, `asteroids.drillDustYield`.
- Tests: `AsteroidFieldTest` (8 unit tests) and `AsteroidGameTests` (6 GameTests: real chunk generation, clear spawn, no break without a drill, drill refund, harvester drop, low power). Mutation-checked from a fresh world: the flat generator fails the generation test, a disabled speed gate and a drill that doesn't cancel fail the drill tests. The unit tests also caught a real cache-key collision while writing them.
- Fixed a flaky existing test: `salvageToolDismantlesForDustWithoutDrops` now loads its chunk before waiting (it failed in about half of fresh worlds).
- Generation cost: about 65 ms per chunk column through the middle of a 195-wide giant.
- Worlds made before this phase keep their flat deep space (the generator is saved with the world). Delete `run/world` locally before running GameTests after changing the generator, or the old one is used.

### Placeholder assets
- Block textures `asteroid_silicate.png`, `asteroid_ice.png`, `asteroid_carbon.png`, `asteroid_metallic.png` (noisy 16x16 programmer art) and item textures `mechanical_drill.png`, `matter_harvester.png`.
- Recipe prices for the drill and harvester are guesses.

### Not done yet
- Ship frame unlock (waits on the Starship upgrade order), ore veins inside asteroids, faster interior fill for giants.

## Phase 7, part 1: nebula materials and Create chains: done
- 22 items, six fluids with buckets, a "Raw" Replicator tab (8 dust of a kind to 4 raw items), and 20 Create recipes covering the design doc's Act I chains that need no new machine code: crushing, milling, mixing in basins, pressing, fan washing, fan blasting, deploying and the solar sail's Sequenced Assembly. See the "Machines, part 1" block in `CLAUDE.md` for the full list, the assumptions, and what the doc's open questions still block.
- Config toggles (`materials`): `replicatorRawItems`, `iceChain`, `carbonChain`, `siliconChain`, `metallicChain`, `solarSail`, through the recipe condition `void_reclaimer:config`.
- Phase 6 items (drill, harvester, asteroid blocks) were missing from the creative tab; added.
- Tests: `MaterialsGameTests` (5: every chain recipe loads as its Create type, item results, fluids and buckets, toggles, Replicator raw items) and `ConfigConditionTest`. Mutation-checked: a corrupted recipe type, a wrong result item and a condition that ignores its toggle each fail their test.
- Checked in a real client: the Raw tab lists the four recipes with icons.

### Placeholder assets and numbers
- Item textures for the 22 items and six buckets (small generated programmer art, one silhouette per kind of item); fluids reuse vanilla water textures with a tint.
- Fluid amounts, times and the 8-dust-to-4-items Replicator ratio are placeholders.

### Not done yet (part 2 and later)
- Custom machines: Electrolyzer (water to oxygen and hydrogen), Spinner (graphite to carbon thread), Encased Fan freezing (packed ice), Spout casting onto a Depot (Quartz Wafer). Until then Quartz Wafer, Carbon Thread, Oxygen and Hydrogen can't be made, so the solar cell, the propellant and the solar sail recipes are present but not yet reachable.
- Collector part for raw items out of a cloud (the second source of raw items, besides the Replicator).
- Everything blocked on the doc's open questions (see `CLAUDE.md`).

## Phase 8: Zero-G Frame, payloads and machinery recipes: done
- 6 items + 6 transitional items and 6 Create Sequenced Assembly recipes (frame, swarm payload, truss module, RCS Thruster, Reaction Wheel Gyroscope, Atmospheric Catalyst Core), each with the owner's steps and a config toggle (`frame`, `dysonPayloads`, `rcsThruster`, `reactionWheel`, `catalystCore`). See the Phase 8 block in `CLAUDE.md`.
- The provider's Sequenced Assembly code is now one generic builder; the existing solar sail recipe regenerates byte-identical.
- Dyson sky thresholds default to 50 (lattice) and 2000 (shell complete).
- Tests: `frameAndMachineryAreTheOwnersSequencedAssemblies` (checks base, result, transitional item, loops and the type of every step through Create's own recipe class), `defaultsAreTheOwnersTrussCounts` and the extended toggle test. Mutation-checked: a wrong loop count, a swapped step and a wrong result each fail the GameTest; a reverted tier default fails the unit test.
- Placeholder icons for the 12 new items (generated). Art ids to deliver: `zero_g_precision_frame`, `dyson_swarm_satellite_payload`, `dyson_shell_truss_module`, `rcs_thruster`, `reaction_wheel_gyroscope`, `atmospheric_catalyst_core` and their `incomplete_` twins.
- Not here: the Mass Driver (Phase 9), the Quantum Receiver, the Starship milestone (Phase 10), placeable RCS Thruster and Gyroscope (Phase 7b).

## Phase 9: Kinetic Mass Driver, Quantum Receiver, power beams: done
- Mass Driver (drive base, payload chamber, barrel nozzle), launch rate from 20 s at 64 RPM to 3 s at 256 RPM, hand-off to `Dyson.launchSatellites/launchTrusses`, `MassDriverLaunchEvent`, payload item tags, sky streak, Sub-Light Quantum Receiver (output proportional to trusses, 262,144 SU at the full shell), its Sequenced Assembly recipe, and the sky's power beams. Details and assumptions in the Phase 9 block in `CLAUDE.md`.
- Tests: `MassDriverMathTest` (8) and 7 GameTests in `MassDriverGameTests` (launch sequence and counts, rate by speed, below-minimum never launches, incomplete/switched-off driver, chamber rules, event change, event cancel, tag-driven payloads via the GameTest datapack, receiver output). Mutation-checked: swapping truss and satellite hand-off, and a constant receiver fraction, each fail unit and GameTests.
- Placeholder textures (generated): `kinetic_drive_base`, `quantum_receiver` (side/end), `payload_chamber`, `magnetic_barrel_nozzle`, and the item `incomplete_quantum_receiver`. Sound `mass_driver_launch` uses a vanilla stand-in.
- Not checked in a real client: the streak and beam rendering (no visual test run for this phase); verify in game: fire a payload in deep space and look towards the star, and place a running Receiver.

## Phase 10: Starship milestone and Ship recipes: done
- New milestone criterion `items_made`; milestone `starship` (one item from each nebula chain); Replicator recipes for the 14 Ship sections and a Ship Core Kit behind it. See the Phase 10 block in `CLAUDE.md`.
- Tests: `ItemsMadeCriterionTest` (6 unit tests, including old-save loading) and 3 GameTests in `StarshipGameTests` (needs all four chains, even after giving items away; Ship recipes locked then unlocked; a datapack milestone using `items_made`). Mutation-checked: "any one item" instead of "all items" fails the unit test and two GameTests. `DysonGameTests` now resets the sphere first, because the persistent GameTest world can hold leftovers from an earlier failed run.
- Ship section icons are real art from drop 1; prices are placeholders.

## Phase 5b-1: body rendering, third person: done
- Replaces the vanilla player model with the GeckoLib body (composed Drone and Ship rigs, whole-model Mech from the owner's RD model), casing and accent paint, pose animations, camera distance, body sync to other players, `body preset` and `body remove` debug commands. Rules and file layout in the Phase 5b-1 block in `CLAUDE.md`.
- Tests: `BodyLookTest` (pose, bone names, casing painting, camera), `BodyRigSpecTest` (the Mech spec against its model, animations and chassis), and 5 GameTests in `BodyPresetGameTests`. Mutation-checked: reversed strafe and back directions fail the unit tests, and a preset without the jetpack failed its GameTest.
- Checked in a real client (with the performance mods): the Mech composes and animates, limbs disappear when their sections are removed, the Ship and Drone render and the camera clears the Ship.
- Not done (next 5b PR): first-person view (the vanilla hand still shows) and the 3D assembly view in the Body tab.
- New art in the repo: `geo/entity/mech_suit`, `textures/entity/mech_suit.png`, `animations/entity/mech_suit` (the owner's RD model), `body_rigs/mech.json`. The older `geo/body/mech.geo.json` and the Mech section models are unused while the whole-model spec exists.

## Module models: done (art)
- All 8 missing module models arrived through the owner's PRs #34 and #35 (Retro Diffusion, promoted with the default 4 px fit): `core_mk2`, `storage_mk1`, `storage_mk2`, `mechanical_drill`, `matter_harvester`, `salvage_tool`, `nanite_swarm`, `dust_sensor`. Each has its root and `_mount` bones; the longest side is about 4 px for all (the tools were suggested at 7 to 8 px, so they are small; re-promote with `--fit 7` to enlarge).
- The Mech does not show modules (its whole-model rig has none); the Drone and Ship do. In the real client the Drone shows them, but the art's textures are very dark, so they read as silhouettes. `body preset ... full` puts all of them on a body; `fullPresetsCarryEveryModuleAndAllFit` checks that they all fit.

## Launcher model (art only, not used yet)
- The owner's RD "launch mortar" (a launch complex for the Dyson sphere's Kinetic Mass Driver) promoted as `entity/mass_driver` at native size: a square pad about 15 x 15 blocks with a tall gun tower (14 blocks), two dishes and two cranes (groups `gun`, `dish_a`, `dish_b`, `crane`, `crane2`; 81 boxes; no animations). The current Mass Driver is three 1x1 blocks, so how the model is used (scale, footprint, launch animations) is an open question for the owner.

## Shuttle layout, Drone probe skin: done
- Shuttle: a second Ship-class chassis (11 sockets, 8 tier-3 sections, a core kit, recipes under the Starship milestone) drawn by the owner's RD shuttlecraft through `body_rigs/shuttle.json`; Drone: the owner's RD mining probe as a skin through `body_rigs/drone.json`, with placeholder animations (the model had none). Details in the "Shuttle layout" block in `CLAUDE.md`.
- Tests: `BodyRigSpecTest` now covers four specs; GameTests `shuttlePresetIsComplete`, `shuttleSharesTheShipSizeClassButHasItsOwnLayout`, the tier and full-preset tests include the Shuttle, and the Starship recipe test includes the Shuttle's recipes.
- Placeholders: icons for the 8 Shuttle sections; the probe animations; prices.
- Not checked in a real client yet (see the chat).

## Shuttle, station and mining probe models (art)
- Three more RD models from the owner, promoted with `rd_generate.py --promote-as entity/NAME` at native size: `shuttle` (5.8 x 2.3 x 8.5 blocks; bones body, nose, windshield, dome, ridge, aft, struts, two nacelles with flames; animations `engines_firing` loop, `hatch_open` and `hatch_ramp` once), `station` (a ring station, 14 x 13.5 x 14.6 blocks, 203 boxes in 6 groups st, br, sol, py, py_1, py_2; no animations) and `mining_probe` (1.2 x 1.1 x 2.0 blocks, two arms with elbows; no animations).
- Nothing draws them. Their roles (helper drone, vehicle, station structure) are the owner's decision; see the question in the chat.

## Titan size class, Core Mk III and IV, Mech mounts: done
- Titan: size class (scale 8, about 67 blocks), chassis with 10 sockets, 8 tier-4 section items, Titan Core Kit, whole-model rig spec over the owner's RD ship, Replicator recipes at about ten times the Ship's prices (placeholder, Dyson tier 3 unlock). Core Mk III and Mk IV (new modules) because Ship sections could not be installed with a Mk II core at best. Mech module mounts and a 180 degree turn through the rig spec. Details in the "Titan size class" block in `CLAUDE.md`.
- Tests: `BodyRigSpecTest` now covers the Mech and the Titan (sockets, bones, mounts, animations, mount names) and the new spec fields; GameTests `titanPresetIsComplete`, `titanIsTheBiggestSizeClass`, `shipAndTitanSectionsNeedTheirCores` and `titanAndCoreRecipesWaitForTheirMilestones` (113 pass). Mutation-checked: making Core Mk IV tier 3 fails the tier test.
- Checked in a real client: modules draw on the Mech facing forward; the Titan renders whole from 128 blocks.
- Placeholders: icons for `core_mk3`, `core_mk4` and the 8 Titan sections (generated); prices and Titan unlock.
- Found on the way: the camera factor first multiplied the distance by the scale twice (the whole Titan was one gray square 1000 blocks away); fixed and the test says why.

## Titan ship model (art only, not used yet)
- The owner's RD "blocky starship" (a saucer on a neck with two pylons, nacelles with bussard collectors, a hangar door, flame effects) promoted with `rd_generate.py --promote-as entity/titan` at RD's native size (64 x 43 x 134 px, so 4 x 2.7 x 8.4 blocks at scale 1): `geo/entity/titan.geo.json`, `textures/entity/titan.png`, `animations/entity/titan.animation.json`.
- Animations kept: `warp_cruise` (loop, 4 s) and `bay_open` (once, 1.6 s). The owner's longer export also had `body_rotate` and `bridge_spin`; they were left out as unnecessary.
- Nothing draws it yet. Its role (a "Titan" size class bigger than the Ship, a Ship skin, or a separate vehicle) is the owner's decision; see the open question in the chat. `GeoModelLoadTest` loads the model and animations.

## Art drop 1 imported: done
- From the owner's art repo (`void-reclaimer-art`, branch `art/tier-c-pilot`, supplied as a zip): 49 placeholder textures replaced by real art (the 3 original block textures, the 4 HUD energy sprites, 42 item icons including all Ship sections, an animated 16x64 Nanite Swarm icon with its `.mcmeta`), plus 124 new files: 3 body rigs, 30 section models, 4 module models, 3 first-person pieces, 3 animation files and 80 entity textures (base + accent). No code uses the models, animations or entity textures yet: they are for Phase 5b.
- Checked: its socket ids and relative pivots equal our Drone, Mech and Ship chassis JSON (0 mismatches); PNG sizes and modes are as documented. Not run: its Python generators (we don't need them) and Blockbench (the sources there for non-ship pieces are stubs, per its README).
- **Still our placeholders (for the next art request; all replaced by RD art pass 1 below except three items):**
  - 31 item icons: Mechanical Drill, Matter Harvester; the 6 fluid buckets (purified water, oxygen, hydrogen, nebulite propellant, coolant, liquid silicon); and the nebula materials: advanced sensor unit, carbon composite plate, carbon flakes, carbon paste, carbon thread, coolant frame plate, crushed cryo-ice, doped silicon ingot, fine carbon powder, high-efficiency solar cell, high-output solar sail (and its incomplete form), high-purity graphite, metallic grains, micro-alloy sheet, pure silicon dust, quartz wafer, raw ice shards, refined metal nodule, silicon-carbide coating, silicon-carbide slurry, silicon grit, thermal shielding tile.
  - 8 block textures: the four asteroid rocks (silicate, ice, carbon, metallic), and the Electrolyzer and Spinner (side and end each).
  - The fluids themselves reuse vanilla water textures with a tint.

## Silicon-Carbide Coating and planning decisions: done
- New item Silicon-Carbide Coating and a Create basin-compacting recipe (Silicon-Carbide Slurry + Carbon Composite Plate, makes 2), under the `carbonChain` toggle.
- Interview decisions recorded in `CLAUDE.md` ("Decisions after Phase 7"): ships kept as extras, `ruined_earth` stays, one Spire per sector, and a revised phase plan around the design doc's Acts.
- The extension-point table now lists the drill and harvester tool types, the freezing recipe and fan type, spout casting, the config condition, the asteroid generator and the asteroid tag.

## Phase 7, part 2: custom Create machines: done
- **Electrolyzer** (water to oxygen and hydrogen) and **Spinner** (graphite to carbon thread): SU-driven kinetic blocks with a shaft axis, tanks and inventories that pipes, funnels and belts use, Replicator recipes (Blocks tab).
- **Encased Fan freezing** (powder snow, Water Bucket to Packed Ice and an empty Bucket) and **spout casting** (Liquid Silicon into a Quartz Wafer on an empty Depot).
- These close the gaps from part 1: Quartz Wafer, Carbon Thread, Oxygen and Hydrogen can now be made, so the solar cell, the propellant and the solar sail are reachable.
- Config toggles and values under `machines` (see the "Machines, part 2" block in `CLAUDE.md`).
- `build.gradle` gained `extractCreateLibs` so code can compile against Create's nested Flywheel, Ponder and Registrate.
- Tests: `MachineGameTests` (8: Electrolyzer, Spinner, stress impact, fan type and its registry, spout casting, recipes) and `MachineMathTest` (3). Mutation-checked: no stress registration, a fan that accepts air, casting onto an occupied depot and ignoring the minimum speed each fail a test. A real Create motor drives the machines in a real client (see below).

### Placeholder assets and numbers
- Block textures `electrolyzer_side/end.png`, `spinner_side/end.png` (generated programmer art; the end shows the shaft). Static models: no rotation animation yet.
- Fluid amounts, 60-tick cycles, 16 RPM minimum, 4 and 2 SU per RPM, 2 threads per graphite and the Replicator prices are placeholders.

### Assumption to confirm
- The doc's freezing input is just "Water": it is a Water Bucket here (returning the empty bucket).

### Not done yet
- Goggle tooltips, rotation animation, a JEI category for freezing, Ponder scenes, the collector part for raw items from a cloud, and the items blocked on the doc's open questions (see part 1).

## Test Starship (placeholder entity): done
- A spawnable **Test Starship** for checking RD models and animations in game. It uses the owner's RD "Create style starship" `.bbmodel`, converted with `rd_generate.py --promote-as entity/starship --scale-like body/ship`. That makes it as long as the Ship rig, and it is drawn at the Ship size class's scale (3.0, read from the synced registry), so it is about 12 blocks long.
- `starship.TestStarship` is a plain GeckoLib entity. It has no gravity, no AI and no drops, and breaks with one hit. It drifts round its anchor: a 3-block circle every 60 s, a 1-block bob, one turn every 72 s (`StarshipDrift`, worked out from game time on both sides, so no movement packets). It loops `gear_cycle`, and a right-click plays `ignite_prep` once (48 ticks).
- **Spawning:**
  - the Test Starship item (creative tab, vanilla spawn egg look, no recipe);
  - `/void_reclaimer starship spawn` (12 blocks ahead);
  - `/summon void_reclaimer:test_starship`.
- **Replacing it:** run `--promote-as entity/starship --scale-like body/ship --source NEW.bbmodel`. The files are overwritten in place. The animation names must stay `ignite_prep` and `gear_cycle`, or the entity's names must change too.
- `rd_generate.py --promote-as` now honours `--scale-like`. It was ignored before.
- **Tests:**
  - `StarshipEntityGameTests` (3): drift, turn, anchor and save; right-click ignition ends after 48 ticks and one hit breaks the ship; the spawn command.
  - `StarshipDriftTest` (4).
  - A new case in `test_rd_generate.py`.
  - `GeoModelLoadTest` already loads the model and animations.
  - Mutation-checked: no countdown, no turning, the command spawning at the source, and a doubled radius each fail a test.
- **Checked in a real client** (with the performance mods):
  - the ship renders textured at Ship scale inside its 8.5x5 hitbox;
  - it drifts and turns;
  - a right-click within reach starts `ignite_prep` on both sides.
- The Drone's reach is short, so get within a few blocks of the hitbox to click it.

### Placeholder
- The whole entity is for testing. Its item uses vanilla's spawn egg model (brass and cyan tint). It plays no sounds.

## RD art pass 1: done
- The owner generated and picked art with Retro Diffusion (`tools/art/rd_generate.py`) and promoted it into the mod:
  - 40 item icons (the fluid buckets, the nebula materials and chain intermediates, the Mechanical Drill and Matter Harvester, the Dyson payloads, RCS Thruster, Reaction Wheel Gyroscope, Atmospheric Catalyst Core, ...);
  - 8 block textures (the four asteroid rocks, Electrolyzer and Spinner side and end);
  - the first RD module model, `core_mk1`: `geo/module/core_mk1.geo.json` and `textures/entity/body/core_mk1.png` (the model is not drawn until 5b).
- 48 of the 51 placeholder rows are replaced. The promoted files are listed in `docs/art/promoted.txt`, and `ASSETS.md` and `assets.csv` show them as `RD art (promoted)`.
- Checks: all 48 textures are 16x16; `GeoModelLoadTest` loads `core_mk1` through GeckoLib. **Not yet seen in a real client.**
- The Retro Diffusion tooling around it: a picker page (`art/rd/index.html`: pick variants, keep or redo, notes, and the commands to paste; one self-contained file), `--promote` recording into `promoted.txt`, `--promote-as` honouring `--scale-like`, and the courier-branch workflow in `tools/art/README.md`.

### Still placeholders
- Items: `metallic_grains`, `silicon_carbide_coating`, `micro_alloy_sheet`; the empty accent mask `core_mk1_accent.png` (paint it in Blockbench).
- Everything the Art drop 1 section lists as "still our placeholders" is replaced except these.
- Colour notes for the owner to judge: `asteroid_silicate` is orange (style guide: sand-tan); `carbon_flakes` reads as a dagger; `dyson_shell_truss_module` reads as a hooked tool.

## CI savings: done
- `build.yml`: docs/art-only PRs skip CI; drafts run build + unit tests only; client-only/test/tools/docs/asset PRs skip GameTests, datagen and Aeronautics; PR runs read the Gradle cache and only `main` saves it. Pushes to `main` always run everything. Untested until the PR itself runs. If `main` has required checks, skipped jobs count as passing but a fully skipped workflow (docs-only) does not.
## Config screen: done
- The client and common settings (`ClientConfig`, `Config`) now open from Mods > Void Reclaimer > Config, through NeoForge's `ConfigurationScreen`. Labels and sections use the automatic names and the config comments as tooltips; no custom lang keys yet. Not yet opened in a real client. Recipe toggles still need a restart or `/reload`.
## Body minimum brightness: done
- `BodyLight.atLeast` (pure, `BodyLightTest`) lifts the light the body rig is drawn with to client config `body.minLight` (default 8). Not yet compared in a real client.

## Everything obtainable (test): done
- `ObtainabilityGameTests`: all 61 section and module items are made through the Replicator and installed. It found no missing recipe, unreachable milestone or unaffordable price. Mutation-checked: refusing cosmetic installs fails it and names the two cosmetic modules. Reachability uses a fully satisfied milestone context, not a play-through.

## Cloud Siphon block: done
- `cloud_siphon` block: shaft-driven, in a dense cloud (min density 0.4) it makes the cloud kind's raw item, 0.5 per second at full density and 64 RPM; 9 extract-only output slots; `CollectorPowerEvent` lets an addon supply the power. `dust.RawItems` maps kinds to raw items. Config `machines.siphon*` and the `cloudSiphon` toggle; Replicator Blocks tab.
- Tests: `CloudSiphonMathTest` (4 unit), `CloudSiphonGameTests` (5: output at the expected rate, extract-only, nothing below minimum speed, in empty space or in the thin fringe of a cloud, addon power without rotation, full output pauses). Mutation-checked: dropping the density minimum fails the fringe test, and not posting the event fails the addon test.
- Placeholders: generated block textures `cloud_siphon_side/end.png`. Static model (no rotation animation, like the other machines). Not seen in a real client.
- The module's own raw-item map (`ModItems.CLOUD_COLLECTOR`) and `RawItems` hold the same four pairs; unify them if a third user appears.

## Cloud Collector module: done
- `cloud_collector` module (tool mount) with a data-driven `collector` spec; `dust.Collectors` makes the cloud kind's raw item from dust gathered (yield 1 per dust), uses 1 energy/s, stops in low power, overflows to the output buffer. Config `collector`. Replicator recipe in Modules (Diversified).
- Tests: `CollectorsTest` (5 unit), `CollectorGameTests` (4: yield, no module no items, energy and low power, buffer overflow). Mutation-checked: zero yield and ignoring low power fail them. `ObtainabilityGameTests` covers the new module (62 parts) and now visits chassis in a fixed order (the map order differed between runs, and a Ship-first order hit a legitimate inventory-full refusal).
- Placeholder icon `cloud_collector.png` (generated). Not seen in a real client.
- The block version is the Cloud Siphon (above).

## Fix: energy bar icons: done
- Playtest note "The energy bar icons are not working correctly": the four sprite files are strips of ten battery cells (90x9, as delivered), and `EnergyBarLayer` drew each whole strip into one 9x9 cell, so every cell showed a ten-cell comb. It now draws one cell (the strip's leftmost 9x9) with the sub-region `blitSprite`; the art files are unchanged.
- Checked in a real headless client: at 60% energy the bar shows ten cells (full, half and empty), and the flashing warning cells use the same path. No automated test (pure drawing).

## Fix: punch-break in zero-G: done
- Playtest note "I should be able to just punch and destroy the anchor and scaffold": nothing blocked it, but vanilla's airborne divisor (1/5) applied all the time in zero-G, so a Scaffold took about 6 s and an Anchor about 11 s by hand. `ZeroGMining` undoes the divisor where there is gravity none. Tests: `ZeroGMiningGameTests` (zero-G speed is at least 1.0; airborne where there is gravity still 0.2). Mutation-checked: without the handler the zero-G speed was 0.2 and the test failed.

## Playtest round 1 fixes (2026-10-30): done
- **GameTest filter:** `./gradlew runGameTestServer -PgametestFilter=<terms>` runs only tests whose class or method name matches (`GameTestRegistryMixin`, `GameTestFilter`, test-only). One class takes about 30 s instead of about 3 minutes.
- **Drone bobbing against a floor:** touching a surface fed vanilla's walking view-bob; `ThrusterFlight.calmWalkBob` zeroes it every tick. Cause read from vanilla code, not yet confirmed by eye.
- **Mech animation:** a steady cruise under thrust keeps the thrust pose (`BodyLook.pose` has a `thrusting` input). The owner's re-rigged Mech is imported (flames and tool/watch pieces parented by `--promote-as`, new `idle_ambient` and `idle_impatient`; idle plays `idle_ambient`).
- **Velocity lean:** rig spec `lean` (`BodyLean`); the Mech leans 22 pitch / 16 roll degrees into its motion. Angles are untested by eye.
- **Camera:** bodies above the Mech sit further back in third person (Ship and Shuttle about 40 blocks, Titan about 160). Whether the Ship and Shuttle should also shrink waits until the owner has tried it.
- **Health bar:** one bar replaces the hearts, growing with max health (`HealthBarLayer`, `HealthBarMath`).
- **Art tools:** `rig_check.py` checks an RD model against a rig spec and writes Re-rig text under 250 characters; `--promote-as` re-parents lost `fx_*` groups; `rd_generate.py` writes `rerig.txt` beside each downloaded body-rig model.

## Start of the game: done
- Starter dust (M25 S30 C5) on the first Awakening (`StarterDust`, config `starter`), the Awakening log tells the player to press R for a Dust Sensor, and the directional hum works without a sensor (tone only). Tests: `StarterDustGameTests`. Dust milestones now count dust gathered (`DustLedger`, `dust_collected` attachment), not dust held, so the gift does not unlock First Dust or Diversified. Not seen in game yet: the toast wording and the bare hum's tone.

## Dust HUD: done
- Dust kinds have an optional `icon`; the meter, the Replicator prices and the sensor title draw it (`DustIcons`), the meter dims when idle (`DustMeterFade`), names show while a screen is open, price icons have a hover tooltip. **Placeholder art:** `textures/gui/sprites/hud/dust_{metallic,silicate,ice,carbon}.png` (9x9 programmer art) until the owner's RD icons. Not seen in game yet.

## Replicator screen, part 1: descriptions: done
- A description line per built-in recipe (81), an optional `description` field on Replicator recipes (synced; the sync codec is hand-written because `StreamCodec.composite` stops at six fields), a description box under the list and a hover tooltip on rows; the panel is taller (236). Not seen in game yet.

## Replicator screen, part 3: JEI: done
- JEI gets the screen's bounds and the item under the mouse (`registerGuiHandlers`, `ReplicatorScreen.itemAt`). Checked only that JEI loads the plugin without errors in a headless client; the hover keys are not tried by hand yet.
## Replicator screen, part 2: queue reorder: done
- Drag a waiting job to a new place (`MOVE` action, `ReplicatorLogic.reorder`); the running job stays first. Unit tests and a GameTest. Not seen in game yet.

## Body inventory screen (parts 1 and 2): done
- E opens the body inventory menu and screen (slots only, tab strip to the Replicator, Body and Logs); locked rows darkened. GameTests for the menu, slot rules and shift-click. Part 2 adds the 3D body preview and the dust reserves beside the slots.
## Respawn screen: done
- Card panel for the spawn and charged cores (name, charge pips, distance), plus a placeholder AI line on death. Not seen in game (needs a death in a world with a Backup Core).
## Body inventory screen (part 1): done
- E opens the body inventory menu and screen (slots only, tab strip to the Replicator, Body and Logs); locked rows darkened. GameTests for the menu, slot rules and shift-click. Not seen in game; the body preview and dust display are the next PR.

## Orbit camera: done
- Hold the orbit key (middle mouse) in third person to look round the body, scroll to zoom, release to ease back. Uses `ViewportEvent.ComputeCameraAngles` (no mixin). The feel of the orbit is not tried by hand.

## Photo mode: done
- F8 opens a free camera with the HUD hidden (drag to look, WASD/Space/Shift to move, scroll FOV, Q/E roll, Enter screenshot). `CameraPhotoMixin` is a small client-only mixin. Checked in a headless client (HUD hides and returns, camera moves, no mixin errors); the controls' feel is not tried by hand.

## First person in big ships (5b-2a, first step): done
- Ship, Shuttle and Titan chassis have a `cockpit`: first person has no hand and the camera sits forward of the eyes. The offsets come from the rigs' bridge and windshield pivots; not checked by eye. Still to do: the Drone and Mech first-person pieces (art), and a camera that follows the ship's roll when 6-DOF exists.
## Machine recipe check (GameTest): done
- `CreateRecipeGameTests`: every Create chain, Sequenced Assembly and freezing recipe loads and names real items and fluids (a typo in a recipe fails it). The screenshot tool that opens each recipe in JEI in the headless client is `tools/client-test/jei_shots.py` (1920x1080 client).

## Layered animation poses: done
- Rig specs may have `layers` (up to 3, played by extra GeckoLib controllers over the main one). The Mech swings only its right arm for tool work (`swing_tool_arms`, made with `anim_slice.py`) while the body keeps flying. Unit tests check every layer animation exists. Not seen in game (a swing needs a tool module and a world with cheats).

## Handoff notes, round 2: done
- HANDOFF.md lists what is done, what to try in game and what comes next. `tools/client-test/xt.py` gained `chord ctrl+f`. The JEI recipe screenshot tool is built afterwards (`jei_shots.py`, needs a 1920x1080 client).

## Act III slice, part 1: the ruined_earth dimension: done
- `ruined_earth` (datapack dimension, dimension type and biome; `earth/RuinedEarth` keys): a 1024 x 1024 planet (the 4 x 4 sectors, x and z -512..511) of low hills and craters on a flat landing area at the origin. Normal gravity, so `ZeroGravity.isZeroG` is false there. It is not locked; reach it with `/execute in void_reclaimer:ruined_earth run tp @s 0 100 0` for now (the Atmospheric Portal comes in a later PR).
- `RuinedTerrain` (pure, unit-tested): `surfaceY(seed, x, z)` from value noise plus a jittered crater grid. `RuinedEarthChunkGenerator` (a `FlatLevelSource` subclass like the asteroid one, registered as `void_reclaimer:ruined_earth`) fills stone under 3 layers of **Ashen Slag** (new block) and bedrock at the floor. Everything outside the planet square is void.
- Vanilla 1.21.1 has one world border shared by all dimensions, so the planet edge is void rather than a border. An edge push-back (like `VoidBoundary`) is not built yet.
- The dimension type still uses the vanilla `minecraft:overworld` effects; the three-era sky replaces them in the next PR.
- Tests: `RuinedTerrainTest` (4), `RuinedEarthGameTests` (3: generator wired, terrain on a fresh proto chunk, gravity). The terrain test fills a fresh `ProtoChunk` because the persistent GameTest world returns chunks generated by older runs.

### Placeholder assets
- `textures/block/ashen_slag.png` (16x16 programmer art).

## Act III slice, part 2: the three-era sky: done
- `SkyEra` (ruined, healing, restored) is a saved, synced attachment on the `ruined_earth` level (`ModAttachments.EARTH_SKY_ERA`, like the Dyson counters). `EarthSky.get/set` is the server side; `/void_reclaimer sky era get|set <era>` (op) is the debug command. One era for the whole dimension; blending by restoration percent comes later.
- `SkyLook` (pure, unit-tested) holds each era's colors, fog distance, sun tint and clouds. Ruined: brown smog, 90-block fog, big dim red sun, no clouds. Healing: thinning haze, 220-block fog, pale sun, clouds. Restored: clear blue, 512-block fog, white sun, clouds. All numbers are guesses to tune by eye.
- Client: `RuinedEarthEffects` (a `DimensionSpecialEffects` registered as `void_reclaimer:ruined_earth`, used by the dimension type) draws a gradient dome and a tinted sun through the `renderSky` hook; `RuinedEarthFog` sets fog color and distance from `ViewportEvent`. No chunk rendering is touched (Sodium-safe), no raw Tesselator HUD drawing.
- Tests: `SkyEraTest` (4 unit tests), one GameTest that runs the real command. Mutation-checked.
- **Seen in the headless client (2026-10-30):** all three eras render and look clearly different (brown smog, beige haze, pale blue); the horizon reads flat and the zenith gradient and the sun were not looked at. Every number is still a guess for the owner to tune.

## Act III slice, part 3a: Atmospheric Portal frame and lighting: done
- **Atmospheric Portal Frame** (`portal_frame`) and **Portal Igniter** (`portal_igniter`): Replicator recipes gated by the `starship` milestone (placeholder prices: 8 frames for 40/32/24/16 dust, an igniter for 12/10/8/12).
- `PortalShape` (pure, 7 unit tests): finds the closed flat rectangle of frame blocks around an empty interior, either orientation (width along X or Z). Corners are not needed. Interior 3 x 3 up to 32 x 32, so the Ship (about 12 x 5.6) fits.
- Right-clicking any frame block with the Igniter (`AtmosphericPortals.tryLight`) fills the interior with `atmospheric_portal` panes (thin, no collision, light 11, translucent) and uses the igniter up (not in creative). Breaking any frame block removes the whole portal (`updateShape`, like the Nether portal).
- **Travel is not built yet** (part 3b: entering the pane, the `Portal` interface, the return gate on ruined Earth and the saved link between them). Lit portals are inert for now.
- Tests: `PortalShapeTest` (7), `PortalGameTests` (3: Ship-sized frame lights and breaks together, a gap does not light, the igniter lights and is used up). Mutation-checked.

### Placeholder assets
- `textures/block/portal_frame.png`, `textures/block/atmospheric_portal.png`, `textures/item/portal_igniter.png` (16x16 programmer art, no animation on the pane yet).

## Act III slice, part 3b: portal travel and the return gate: done
- A lit Atmospheric Portal now sends anything that walks or flies into it (it implements vanilla's `Portal`; 5 ticks inside) to **ruined Earth**, and the way back to where the trip began. No screen overlay.
- `PortalTravel`: from any portal outside ruined Earth you arrive at the **return gate**, built on first use on the landing area (centered on x = 0, z = -10, one block above the ground, a level floor under it, at least 12 x 6 so the Ship can always come home; larger if the origin portal is larger). You stand a few blocks off its plane, facing away, on the side you were travelling towards.
- `PortalLinks` (saved on the ruined_earth level, not synced) remembers the gate and the origin portal's floor point and side, so the gate leads back out of the portal the trip began at (any dimension), or to the deep space spawn if none is known. The latest origin wins when several portals are used.
- Note (vanilla): standing inside a portal during its cooldown keeps the cooldown going, so arrivals are placed off the plane.
- Gravity follows the dimension on arrival (checked: on in ruined Earth, off in deep space).
- Tests: `PortalShapeTest` and `PortalLinksTest` (unit), `PortalGameTests.aPlayerTravelsToTheReturnGateAndBack` (a real survival player, a Ship-sized portal, both ways). Mutation-checked: ignoring the saved exit fails it.
- Not built: portal sounds of our own (vanilla's portal sound stands in), flying a body through at speed (only a walking-pace player is tested), a pane animation.

## Act III slice, part 4: the Terraforming Spire and Genesis Pulse: done
- **Terraforming Spire** (`terraforming_spire`, one block for now; the multiblock and its inputs come later): right-click, or a redstone pulse, fires the **Genesis Pulse**, on ruined Earth only (anywhere else it says so). Replicator recipe behind `starship` (placeholder price).
- The pulse is a square wave: rings sweep out from the Spire over `terraform.pulseTicks` (default 300 = 15 s) to `terraform.spireRadius` (default 128, so 16 Spires tile the 4 x 4 sectors). Each ring's columns get their top 5 blocks rewritten as it passes (`Terraforming.swapColumn`), with particles along the ring; when it ends, the whole area's biome is rewritten and its chunks resent the way `/fillbiome` does (`chunkMap.resendBiomesForChunks`), so Sodium rebuilds them from the normal packets. A pulse in progress is saved with the block and continues after a reload.
- Data-driven: the synced-nowhere datapack registry `void_reclaimer:terraform_profile` (`api.terraform.TerraformProfile`: a list of block swaps, each with an optional surface state, and a biome). The Spire uses `void_reclaimer:restored`: Ashen Slag becomes dirt, grass block at the surface, and the area becomes plains. A datapack can replace it.
- Pure logic: `PulseSchedule` (the wave), unit-tested. Tests: `PulseScheduleTest` (3), `SpireGameTests` (3: a real wave on a floating slag platform, caught part way and at the end, blocks and biomes inside and outside the area; refuses in deep space; a running pulse survives a save and load). Mutation-checked both ways (no block rewrite, no biome rewrite). The test resets biomes on its own, not through the code under test, because the GameTest world persists.
- **Not verified by a test:** that the chunk resend packets reach clients (`lastChunksResent` only counts the chunks handed to the resend call). Look at it in game: the grass colour should change when the wave finishes.
- Not built (later Act III phases): the multiblock, Purified Water and Bio-Nutrient Slurry inputs, the Atmospheric Catalyst Core per sector, per-sector restoration tracking, driving the sky era from the restoration percent.

### Placeholder assets
- `textures/block/terraforming_spire.png` (16x16 programmer art; a plain cube, no model).

## Hover flight on Earth, part 1: the physics: done
- `FlightPhysics.step(..., weight)` adds gravity to thruster flight (pure, no caller yet, so no behaviour change): with the dampener on, thrust cancels weight first (`weightSupport`, up to all of it) and only the remainder steers; a body too weak to cover its weight falls at the unsupported weight (partial lift) and does not steer; dampener off or no power means full weight. `hoverShare` is the share of thrust spent on weight, which is what hovering will cost in energy. With weight 0 it is exactly the old step (tested).
- Config `flight.hoverWeightFactor` (default 0.12, see "Hover tuning" below): the weight the thrusters must cancel is the body's gravity times this (vanilla 0.08).
- Tests: 7 new `FlightPhysicsTest` cases; mutation-checked (weight support forced to 0 fails four of them).
- Next: part 2 (always-thruster bodies on Earth: `ThrusterFlight`, server energy, HUD, GameTests), part 3 (Mech walking).

## Hover flight on Earth, part 2: always-thruster bodies on ruined Earth: done
- On ruined Earth every body with thrust now flies on thrusters, like in deep space but with weight (`ThrusterFlight.isActive`, `canHover`, `weight`, and the weight passed into `FlightPhysics.step`). Creative keeps vanilla flight. Zero-G flight is unchanged. The Mech hovers too until part 3 gives it legs.
- Energy (`ServerFlightHandler`): holding altitude costs the usual thrust cost times `hoverShare` (the share of thrust spent on weight) times the body's energy multiplier, on top of braking; thrusting costs the full thrust cost as before. Hovering also wears the thruster sections.
- HUD (`FlightHudLayer`): HOVER, TOO HEAVY: SINKING (thrust below weight) and FALLING: DAMPENER OFF, next to the speed.
- Tests: `HoverGameTests` (3): bodies fly with the right weight and creative does not; the hover cost equals thrust cost x share x energy multiplier (measured against the same minute with the dampener off); controlled landings are safe and free falls hurt. Mutation-checked: no hover charge and no landing rule each fail. The test player is made weightless because the server simulates vanilla gravity on fake players, which would charge braking energy for the fall.
- **Decisions pending (taken unattended 2026-10-30; the owner can overrule):**
  - **Controlled landings take no fall damage.** A body under power with the dampener on lands under control however far it came down (`LivingFallEvent` is cancelled), because vanilla's distance-based damage would hurt every normal hover descent. Free falls (low power, or the dampener off) hurt as in vanilla, which keeps the owner's "vanilla fall damage" for uncontrolled falls.
  - **A body with no thrust walks** like a normal player on Earth (`canHover` is false), instead of being stuck.
  - **The starter numbers:** a test body with the fallback stats (mass 1.0, thrust 0.03) is below the weight 0.048 (0.08 x 0.6) and shows TOO HEAVY; a real Drone's thrust is about 0.075. `flight.hoverWeightFactor` is the knob; look at the real Drone, Mech and Ship before the owner tunes it.
- Not seen in a real client yet (physics runs client-side): hovering, the HUD text, landing.

## Hover flight on Earth, part 3: the Mech walks: done
- `Chassis.walks` (datapack field, optional, default false; `Chassis.withWalks`; the old five-argument constructor stays for addons) marks bodies with legs. Only the built-in Mech has it (`mech.json` gained `"walks": true`). `Bodies.walks(entity)` reads it. It is on `Chassis`, not `BodyStats`, so the `BodyStatsEvent` extension API is untouched.
- On ruined Earth a walking body moves like a normal player (vanilla movement, jump, fall damage) until Space engages its thrusters; then it flies with the same hover model as every other body. Engaging is the new `FlightInput` flag `engaged` (client controller: Space while walking and able to fly; sent with the input payload). It disengages on the ground with no up-thrust held (`FlightInput.shouldDisengage`: after letting go of Space, or on landing). In zero-G a walking body always flies, as before. Drone, Ship and the rest fly all the time.
- Tests: `FlightInputTest` (engaged is a flag and not a key, survives the codec, the disengage rule), `ChassisCockpitTest` (only the Mech walks; the flag round-trips and is omitted when false), `HoverGameTests` (a Mech walks until engaged, Drone and Ship always fly, a Mech always flies in zero-G). Mutation-checked: `walks` forced false fails the Mech test.
- **Not tested by a GameTest, not seen in a client:** the client controller (engaging on Space, disengaging on landing) is client-only, like all input. **Decision pending:** engaging needs Space pressed on the ground, and a Mech hovering still (no keys) stays engaged until it lands; a Mech in creative with thrusters off just walks.

## Hover tuning: the weight factor default, from measured presets: done
- **Found by looking at it in the headless client:** with the first default (0.6, weight 0.048) the HUD showed TOO HEAVY: SINKING for the Drone and the Ship presets. My estimate of a starter body's acceleration (about 0.075) had used the wrong mass. Measured thrust over mass of the presets (`full` = every socket filled): Drone 0.035 / 0.015, Mech 0.035 / 0.023, Ship 0.016 / 0.014, Shuttle 0.015 / 0.014, Titan 0.0044 / 0.0044 blocks/tick². Vanilla gravity is 0.08.
- **Decision taken unattended:** the default is now **0.12** (weight 0.0096): every player body hovers with a little thrust left to steer (the full Drone spends about 63% of its thrust holding up, the Ship about 67%, the Mech about 42%), and the Titan stays too heavy to lift on Earth, which fits a 67-block ship. The owner can change `flight.hoverWeightFactor`; a bigger number means a heavier planet.
- Steering is gentle by design (weight comes first): the full Ship has about 0.0046 blocks/tick² left, so it reaches 10 m/s in about 11 s. If that feels too slow, lower the factor (0.08 gives the Ship twice the spare); if bodies should struggle more, raise it.
- Test: `HoverGameTests.everyPlayerBodyCanHoverAtTheDefaultWeight` ties the real Drone, Mech, Ship and Shuttle presets (empty and full) to the config default, so a future stats change that breaks hovering fails the build.
- Also seen in the real client (headless, with every candidate addon loaded): the hover HUD and `TOO HEAVY: SINKING` text work on ruined Earth; a Mech walks with the vanilla hand until its thrusters engage; a quick tap of Space engages it and it drops straight back to walking, because it is on the ground with no up-thrust held (hold Space to take off).

## Addon compatibility spike: results (2026-10-30)
Done on a never-merged branch (`spike-addon-compat` in a separate worktree; `-PspikeMods=` picked a subset of the candidates as `localRuntime` + `testRuntimeOnly`). **No addon was made required**: the owner decides the required set. Everything below was run against Create 6.0.10, Aeronautics 1.3.2 and Sable 2.0.6 on NeoForge 21.1.265, with Sodium, ModernFix, FerriteCore and ImmediatelyFast.

| Addon (version) | Alone: loads as a mod, our GameTests pass | Notes |
|---|---|---|
| Create Crafts & Additions 1.7.2 (beta) | yes | no log problems |
| Create: New Age 1.2.0 | yes | 25 recipe parse errors in the log (`neoforge:never` condition with an empty body in `pressing/` and `sequenced_assembly/` recipes), not crashes; the recipes are skipped |
| CC: Tweaked 1.120.2 (alpha) | yes | **use the NeoForge file**: Modrinth's maven resolved the Fabric jar for the version *number*, which NeoForge silently ignores (my first CC run "passed" without loading it); pin it by version id `1ewzHZYg` |
| Create: Avionics 0.7.0 (alpha) | yes, with CC: Tweaked | fails without it (`computercraft` >= 1.115 is a hard dependency) |
| Create Propulsion: Simulated 1.1.5 | yes | harmless warnings about fuel overrides for fluids of mods that are not present (tfmg, northstar, mekanism...) |
| Create: Aeroworks 1.5.0 | yes | no log problems |
| Steam 'n' Rails 0.3.0-beta.2 | yes | 276 loot-table parse errors for TerraFirmaCraft track variants (their items do not exist without TFC); harmless |
| Crafts & Additions bridges for Aeronautics and Sable | yes, with Crafts & Additions | no log problems |

- **All nine together:** the whole suite passes (150 GameTests at the time), `runData` succeeds and writes no diff, and the client starts, creates a world, and plays on ruined Earth with no crash and no mixin failure from our mod. Loading everything adds only the noise above. Exit code 124 on the full run is the known GameTest JVM that does not exit, not a failure.
- **Not tested** (so not proven): any actual feature interplay. Nothing here checks that Propulsion thrusters work in deep space under our Sable setup, that Crafts & Additions power can feed our machines, that Avionics sees our blocks, or that Steam 'n' Rails tracks work in the void. Those are the next integration steps, one small PR each, and each needs its own look in a client.
- **Maturity:** Crafts & Additions and Steam 'n' Rails are betas, CC: Tweaked and Avionics are alphas. Required addons should probably be the releases (New Age, plus Propulsion and Aeroworks if the ship track wants them) and Crafts & Additions on the strength of its download count; CC: Tweaked and Avionics are a risk while alpha. This is a recommendation, not a decision.
- **Pitfall for later:** Modrinth maven coordinates resolve by version number across loaders; when an addon has several loaders, use the version id (check the jar for `META-INF/neoforge.mods.toml`).

### Round 2 (2026-10-30): the owner's two CurseForge addons and the themed shortlist
Same method; every Modrinth entry now pinned by version id, the two CurseForge mods through `https://cursemaven.com` (`curse.maven:<slug>-<projectId>:<fileId>`).

| Addon (version, source) | Loads | Notes |
|---|---|---|
| Create: Advanced Electricity / Technology Addon (1.21.1 1.0.0, CurseForge 1743391 file 9362753; mod id `light_bulb_addon_create_crafts_and__addions`) | yes | clean; needs Crafts & Additions; uploaded 2026-10-29, under 900 downloads |
| Create: Advanced Computer Technic (1.21.1 1.0.2, CurseForge 1759784 file 9362807; mod id `advanced_computer_technic`) | yes | clean; needs Crafts & Additions and Advanced Electricity (runs on its 1.0.0 although the page asks for 1.0.5); All Rights Reserved; under 500 downloads |
| Create: The Factory Must Grow 1.2.0 | yes | clean |
| Create Ore Excavation 1.6.8 | yes | clean |
| Create: Power Loader 2.0.5 | yes | clean |
| Create: Hypertubes 0.6.0 | yes | clean |
| Create: Tweaked Controllers 1.2.7 | yes | clean |
| Create: Trading Floor 3.0.16 | yes | clean |
| Create: Numismatics 1.1.0 | yes | clean |
| Create: Electro Energetics 1.1.4 | yes | clean |
| Create: Connected 1.3.3 | yes | 16 loot-table errors for optional Dye Depot blocks; harmless |
| Create: Copycats+ 3.0.9 | yes | Sable ships physics data for `copycats:copycat_catwalk`, which this version does not register; that block would lack ship physics |
| Create Deco 2.1.3 | yes | the placard recipe fails to parse |
| Create: Power Grid 0.6.2 (+ Architectury 13.0.11) | alone yes | native fast solver fails to load (Java fallback); **cannot be installed with TFMG**: its TFMG integration needs TFMG 1.3.x and the newest is 1.2.0, so the game does not start |
| Create: Radars 5.0.3 | **no** | hard-requires Create Big Cannons (weapons), not listed on Modrinth |

- **Everything together** (the first nine plus round 2, without Power Grid and Radars: 22 addons): the game starts and the whole suite passes (151 GameTests on the spike branch); the only log errors are the known harmless ones above (323 lines).
- Still untested: any real feature interplay.


## Electricity bridge: the Cloud Siphon takes Forge Energy: done
- The Cloud Siphon now has a **Forge Energy** input (`Capabilities.EnergyStorage.BLOCK`, receive only; nothing can be taken out). It is the standard NeoForge capability, so Crafts & Additions, Create: New Age and any other energy mod can power it, with no dependency on them.
- Energy **tops up the shaft to full power** while the siphon is actually working (in a cloud at or above the minimum density): `CloudSiphonMath.topUp`. A siphon with no shaft runs on electricity alone at full power for `machines.siphonFePerTick` FE per tick (default 40); a slow shaft only takes the gap; a shaft already at full power or more takes nothing; an idle siphon takes nothing. The buffer is `machines.siphonFeBuffer` (default 4000, 100 ticks of full power) and is saved with the block. `siphonFePerTick = 0` turns the input off. It sits alongside `CollectorPowerEvent`, which stays the hook for addons that want to decide power themselves.
- Power is sampled once a second (as before), so the draw follows a 1-second-old sample.
- Tests: `CloudSiphonEnergyTest` (5 unit tests), three new `CloudSiphonGameTests` (electricity alone makes items and the draw matches the feed, the buffer is bounded and nothing comes back out, a full shaft and an idle siphon draw nothing). Mutation-checked: energy ignored fails the GameTest; draining at full shaft power fails the unit test (the GameTest alone cannot see it, because at exactly power 1.0 the draw is zero either way).
- **Test flake fixed on the way (root cause):** all `CloudSiphonGameTests` had `timeoutTicks = 100`, but `inLoadedArea` waits up to 5 + 100 ticks for the chunk to tick, so any run where the chunk was slow timed out (they failed even on clean `main` when run on their own). They now have 300.
- **Decisions pending (unattended):** the numbers (40 FE per tick, 4000 buffer) are guesses; only the Cloud Siphon takes energy for now; the other machines are Create stress machines, and an electricity answer for them (an electric motor, or Crafts & Additions' own) is a separate step. Whether our body's energy should charge from FE (a charger block) is open.

## Required addons: done
- Five Create addons are now required (owner's choice after the spike): Create Crafts & Additions 1.7.2, Create: Advanced Electricity 1.0.0 and Create: Advanced Computer Technic 1.0.2 (both CurseForge, through `cursemaven.com`), Create Propulsion: Simulated 1.1.5, Create: The Factory Must Grow 1.2.0. Declared like Create and Aeronautics (`gradle.properties`, `localRuntime` + `testRuntimeOnly`, `required` in `neoforge.mods.toml`). See `CLAUDE.md` "Required addons" for the policy, the optional list and the risks.
- The unit-test JVM now gets 2 GB (`maxHeapSize`): with the extra mods it ran out of memory booting the mod at Gradle's default 512 MB.
- Checked: 230 unit tests, 154 GameTests, the Aeronautics GameTests and `runData` (no diff) all pass with the five loaded. Nothing in our code uses them yet.

## CC: Tweaked peripherals, part 1: foundation and factory machines: done
- CC: Tweaked is an optional integration like JEI: `compileOnly` against its API (`maven.squiddev.cc`, 1.120.2), the full mod on `localRuntime`, `optional` in `neoforge.mods.toml`. `compat/cc/CCCompat` registers our generic sources at common setup only when `computercraft` is loaded.
- `MachinePeripheral`: Cloud Siphon (`getDensity`, `getPower`, `getSpeed`, `getEnergy`, `getEnergyCapacity`, `getItems`), Electrolyzer (`getProgress`, `getSpeed`, `getTanks`), Spinner (`getProgress`, `getSpeed`, `getItems`). Read-only. `ElectrolyzerBlockEntity` and `SpinnerBlockEntity` gained `progress()` (share of the cycle, 0 to 1). Lua reference: `docs/CC_PERIPHERALS.md`.
- Standing rule (owner): every new block or item with state or actions gets a peripheral in the same PR (`CLAUDE.md` "CC: Tweaked peripherals").
- Tests: `CCPeripheralGameTests` (2): CC is loaded and our sources registered; CC's own generic peripheral provider (what a computer uses, reached by reflection because it is internal) offers our functions on each machine, and they return the machines' real state. Mutation-checked: removing one `@LuaFunction` fails it.
- Not seen with a real computer in a client yet.

## RD tools, part 1: fixing existing art (`--fix`): done
- `tools/art/rd_edit.py`, used through `rd_generate.py --fix ASSET[=N] --tool ...`: RD canvas edit tools (`palette` onto the style-guide palette, `reduce`, `downscale`, `unbg`, `correct`) and the Pixel Fixer (`pixel`, `pixel-neural`) on the mod's file or a staged variant. The result becomes the next variant, shows on the contact sheet and is promoted as usual. Same spending safety as generation; edit tools run as RD tasks keyed by a `custom_id`, so repeats are free; Pixel Fixer results are remembered in the state file. See `tools/art/README.md` "Fixing existing art".
- Tests: 5 new offline tests in `test_rd_generate.py` against the fake RD server (now with the edit-tool estimate, task and Pixel Fixer routes); 34 pass. Mutation-checked: the wrong palette and forgetting finished fixes each fail.
- Not run against the real RD service yet (needs the owner's key): first real use is `--fix asteroid_silicate --tool palette`.
- Next (agreed): part 2 repaint (`image_edit`, inpainting, outpainting, seam tiling), part 3 restyle placeholders (img2img, tile variation), part 4 low-poly revise and export. Low-poly animate and Blockbench export already exist.

## CC: Tweaked peripherals, part 2: the Dyson launch chain: done
- `DysonPeripheral`: Kinetic Drive Base (`isAssembled`, `getProgress`, `getLaunches`, `getSpeed`, `hasPayload`, `getSphere`), Payload Chamber (`getItems`), Quantum Receiver (`getSpeed`, `getStressCapacity`, `getSphere`); `getSphere` gives the Dyson counters, sky tier, shell progress and sunlight. Lua reference in `docs/CC_PERIPHERALS.md`.
- **Read-only, a change from the plan:** the plan listed a `launch()` function, but the Mass Driver fires on its own once wound up and a player has no way to make it launch, so by the owner's rule (computers do only what players can) there is no control function.
- Tests: `CCPeripheralGameTests.theDysonLaunchChainIsAPeripheral` (CC's own provider offers the functions on a real base, chamber and receiver; values match the blocks and the sphere). Mutation-checked: `hasPayload` forced false fails it.
## Fix: flaky Test Starship spawn GameTest (root cause): done
- `StarshipEntityGameTests.spawnCommandPutsOneShipAheadOfTheSource` failed now and then with "found 2" or "found 0". Two test bugs: old ships were discarded in `prepare()`, before the forced chunks had loaded their entities, so a ship an earlier run left in the persistent GameTest world reappeared and was counted; and the new ship was searched for within 0.5 blocks of its anchor, while a spawned ship sits at its drift position, up to the drift radius away. Old ships are now cleared once the chunks tick entities (in `whenTicking`), and ships are matched by their anchor within the drift radius. The game code was fine.

## CC: Tweaked peripherals, part 3: the Terraforming Spire: done
- `SpirePeripheral`: `isRunning`, `getProgress` (0 to 1), `getPulses`, `getRadius`, and `pulse()`, which goes through the same `SpireBlockEntity.tryStart()` as a right-click or redstone pulse (ruined Earth only, one pulse at a time) and returns `true`, or `false` and `"busy"`, `"wrong_world"` or `"no_profile"`. `SpireBlockEntity` gained `progress()` and `radius()`.
- Tests: `CCPeripheralGameTests.theSpireIsAPeripheralAndPulsesUnderThePlayersRules` (CC offers the functions; `pulse()` is refused in deep space, starts on ruined Earth, and is refused while busy; the block is removed in the same tick so the persistent test world is not terraformed). Mutation-checked: a `pulse()` that skips the player's rules fails it.
## RD tools, part 2: repainting (`--fix --tool edit|inpaint|outpaint|seam`): done
- `rd_edit.py` gains RD's generative edit tools through the same `--fix` command: `edit` (`image_edit`, needs `--prompt`), `inpaint` (`inpainting`, needs `--prompt` and `--mask`), `outpaint` (`--expand L,R,T,B`) and `seam` (`seam_tiling`, `--axes`), with `--seed`. Results are downloaded from RD's URLs and become variants. The mask is checked before anything is paid (size, and not opaque everywhere). See `tools/art/README.md` "Repainting part of an image".
- Tests: 3 new offline tests (37 pass). Mutation-checked: dropping the opaque-mask guard, and not sending the mask, each fail.
- First real uses to try: `carbon_flakes` (reads as a dagger) with `edit` or `inpaint`; `ashen_slag` with `seam`.

## CC: Tweaked peripherals, part 4: spawn and travel blocks: done
- `SpawnTravelPeripherals` (read-only): Backup Core (`getName`, `getOwner`, `getCharges`, `getMaxCharges`, `getSunProgress`; a generic peripheral), Tether Anchor (`getTethered`) and Atmospheric Portal Frame (`getPortal`: nil, or `{lit, width, height, axis}`). The last two have no block entity, so they are `IPeripheral`s on CC's block capability, registered by `CCCompat.registerCapabilities` only when CC is loaded.
- Every existing block with state or actions now has a peripheral (`docs/CC_PERIPHERALS.md`). Item upgrades (turtle, pocket computer) are the next CC step.
- Tests: `CCPeripheralGameTests.theSpawnAndTravelBlocksArePeripherals` (the core through CC's provider, the anchor and frame through CC's capability with their `@LuaFunction`s; a clipped player is listed; a lone frame block, an unlit 3 x 3 frame and a lit one). Mutation-checked: without the frame's capability registration it fails.
## RD tools, part 3: restyling placeholders (`--restyle`): done
- `rd_generate.py --restyle` turns image jobs into image-to-image jobs on the asset's current texture (scaled up to the job size, `--strength`, default 0.6), so programmer art keeps its layout and takes the style; `--tile-variation` sends block textures through `rd_tile__tile_variation`. A restyle always runs (it is new work) and repeating it is not paid twice (the request body, including the image, is in the idempotency key). See `tools/art/README.md` "Restyling placeholders".
- Tests: 4 new offline tests (41 pass). Mutation-checked: skipping a restyle as already generated, and not sending the texture, each fail.
- **Found on the way:** `docs/art/assets.csv` is out of date. It lists `ashen_slag` as missing (its placeholder exists) and does not list the portal frame, portal pane, Portal Igniter or Spire textures at all, so they cannot be restyled until `asset_list.py` knows them. Fixed in a follow-up PR.
## Asset list: the Act III placeholders: done
- `tools/art/asset_list.py` now lists the Act III slice placeholders as ordinary rows, so they show as placeholders and can be generated or restyled: Ashen Slag, the Atmospheric Portal Frame and pane and the Terraforming Spire (Blocks), and the Portal Igniter (Tools & modules). The future rows that remain are the animated portal pane and the Spire multiblock. Only those rows were added to `docs/art/assets.csv` and `ASSETS.md`; the rest of both files is unchanged.
- **Settled 2026-10-31:** a full run of `asset_list.py` renamed module model keys; the owner chose the new names, see "Asset list: the module names".

## RD tools, part 4: revising and exporting low-poly models: done
- `tools/art/rd_model.py`, through `rd_generate.py --model-revise ASSET --prompt "..." [--version N]` (a new version of the asset's RD model; paid, priced from RD's table, asks, idempotent; polled and saved like any model job, so `--promote` works) and `--model-export ASSET --target minecraft|blockbench|obj|atlas|turntable|axis_views|blender|web` (free, into `art/rd/<asset>/export/`). Generate, animate and the Blockbench export already existed. See `tools/art/README.md`.
- Tests: 3 new offline tests (44 pass). Mutation-checked: a revision without an Idempotency-Key, and one that skips the question, each fail.
- **The four RD parts agreed on 2026-10-30 are all done** (fix, repaint, restyle, low-poly). None has run against the real RD service yet: that needs the owner's new key in `$RD_API_KEY`.

## 7b ships, part 1: the Chemical Thruster: done
- **Chemical Thruster** (`chemical_thruster`): built into an Aeronautics ship, it pushes the ship away from its nozzle through vacuum. It needs a shaft at the back (full power at 64 RPM, nothing below `minRpm`; the force is capped at full spin), fuel in its tank (pipes reach it) and redstone: signal strength 0-15 is the throttle. Replicator recipe behind `starship` (placeholder price). Config section `ships`: `chemicalThrust` (400), `thrusterStress`, `thrusterTank`, toggle `chemicalThruster`.
- **Fuel:** the data map `void_reclaimer:thruster_fuel` (`api.ship.ThrusterFuel`: thrust multiplier, burn per tick); Nebulite Propellant is thrust 1, 2 mB per tick. Only listed fluids enter the tank. TFMG fuels come in part 4.
- **How it pushes:** `ChemicalThrusterBlockEntity` is a Sable `BlockEntitySubLevelActor`; its physics tick queues a point force at the block on `ForceGroups.PROPULSION`, in the ship's coordinates, the way Sable's propeller does. The force acts at the block, so anything off the centre of mass turns the ship: even a slightly unbalanced test ship tumbles (seen in the velocity log).
- Sable is now a `compileOnly` dependency; `extractCreateLibs` also unpacks its nested Veil and companion jars.
- `ThrusterPeripheral` (read-only: `getThrottle`, `getForce`, `isFiring`, `getSpeed`, `getTanks`; `docs/CC_PERIPHERALS.md`).
- Tests: `ThrusterMathTest` (5), `ThrusterGameTests` (5: tank rules, burn, no throttle, slow shaft, dry tank), `CCPeripheralGameTests.theChemicalThrusterIsAPeripheral`, and three real-ship `AeronauticsGameTests` (a fuelled, powered, turning thruster moves a ship away from its nozzle; without fuel or without redstone it stays exactly still). Mutation-checked: a reversed push, no Sable force, and no fuel burn each fail.
- **Aeronautics GameTests made reliable:** they were colliding with ships left in the local persistent world (a thruster ship is saved still firing and keeps flying). Each test now names its ship (`vr_test_<x>`) and reads and removes it by name, and the first test of a run removes every loaded ship. Sable facts: "all" is `@e` (not `@a`), a bad selector only prints a message (`remove` now throws on it), and `distance=` did not limit `sable remove`, so do not use it there. To clear strays from a local world, delete `run/world`.
- **Numbers are guesses:** at 16 RPM (quarter spin, force 100) the small test ship reaches about 7.7 blocks per second in 1.5 s, and a real ship is heavier. There is no top speed and no drag in deep space yet. Tune with real ships.
- Not seen in a client: the block's look, its orientation when placed, a ship flown for real.

### Placeholder assets
- `textures/block/chemical_thruster_side.png`, `_nozzle.png`, `_back.png` (16x16 programmer art; not yet in `docs/art/assets.csv`).

## 7b ships, part 2: the Ion Thruster: done
- **Ion Thruster** (`ion_thruster`): pushes a ship on Forge Energy from any energy mod (receive-only capability), with no shaft and no fuel. Force 60 at full throttle against the Chemical Thruster's 400, using 80 FE per tick; redstone is the throttle and sets both the draw and the push; a short buffer gives a proportional push. The nozzle points out of the face it is placed on. Replicator recipe behind `starship` (placeholder price). Config section `ships`: `ionThrust`, `ionFePerTick`, `ionFeBuffer` (8000), toggle `ionThruster`.
- `ThrusterPeripheral` gains the Ion Thruster (`getThrottle`, `getForce`, `isFiring`, `getEnergy`, `getEnergyCapacity`). The thrusters' force code moved to `ship/ThrusterPush`.
- Tests: `ThrusterMathTest` (3 more), `ThrusterGameTests` (3 more: buffer rules, draw and push, empty buffer), two real-ship `AeronauticsGameTests` (a charged thruster moves a ship; an empty one leaves it still), the peripheral test. Mutation-checked: never using energy, and pushing on an empty buffer, each fail.
- The numbers are guesses, and a Chemical Thruster's fuel is not weighed against FE cost yet. Not seen in a client.

### Placeholder assets
- `textures/block/ion_thruster_side.png`, `_nozzle.png`, `_back.png` (16x16 programmer art; not yet in `docs/art/assets.csv`).

## 7b ships, part 3: the RCS block: done
- The **RCS Thruster** can now be placed: `rcs_thruster` stays the same item (same id, same Sequenced Assembly recipe, still a material with its flat icon), now a block item. Placed, it is a small jet: force 40, 20 FE per tick, 2000 FE buffer, redstone throttle (config `rcsThrust`, `rcsFePerTick`, `rcsFeBuffer`, toggle `rcsPush`; the older toggle `rcsThruster` is still the recipe). Placed away from the centre of mass it turns the ship: one jet on the end of a 9-block beam spins it at about 1.3 rad/s within 2 s.
- `ship/ElectricThrusterBlockEntity` is now the base of the Ion and RCS thrusters; `ThrusterPeripheral` works on the base, so the RCS Thruster has the same functions.
- Tests: `ThrusterGameTests` (2 more: it is a weaker electric thruster; the item keeps its id and places the block), two real-ship `AeronauticsGameTests` (it pushes a ship; off-centre it turns one, read from `sable info`'s angular velocity), the peripheral test. Mutation-checked: no push from electric thrusters fails all three ship tests.
- **Decisions pending (taken unattended):** the owner chose "an RCS block" without saying what powers it. It runs on Forge Energy like the Ion Thruster, the simplest choice that fits small jets (no shaft or fuel line to route). It is a full cube for now; a small model can replace it.
- Not seen in a client.

### Placeholder assets
- `textures/block/rcs_thruster_side.png`, `_nozzle.png`, `_back.png` (16x16 programmer art; not yet in `docs/art/assets.csv`).

## 7b ships, part 4: TFMG fuels: done
- The Chemical Thruster also burns The Factory Must Grow's fuels, through the `thruster_fuel` data map: `tfmg:kerosene` (thrust 0.8), `tfmg:lpg` (0.7), `tfmg:gasoline` (0.6), `tfmg:diesel` (0.5), all at 3 mB per tick, against Nebulite Propellant at 1.0 and 2 mB per tick, so our own chain stays the best fuel. The numbers are guesses to tune.
- Test: `ThrusterGameTests.tfmgFuelsBurnAtTheirOwnStrengths` loads each real TFMG fluid, so a wrong id fails it; each goes in the tank and pushes at its own strength. Mutation-checked: a fuel missing from the data map fails it.
- **The four approved 7b PRs are done.** Next, and each needs the owner first: the Helm interview (6-DOF controls and camera), then the Create Propulsion vacuum spike.

## Helm, part 1: the seat and the six axes: done
- **Helm** (`helm`): the pilot's chair, from the owner's low-poly cockpit chair model (`geo/block/helm.geo.json`, GeckoLib; the `turn_180` animation plays on sitting). Right-click to sit (an invisible `HelmSeat` entity; sneak to leave). The chair's facing is the ship's nose. Replicator recipe behind `starship` (placeholder price).
- **Flying:** while seated, W/S, A/D, Space/Shift move the ship and Q/E roll, arrow keys pitch and yaw (new keybinds under Void Reclaimer). The mouse only looks. Each tick the Helm finds its ship (Sable sub-level), lists its thrusters, and `ThrustAllocator` sets a throttle per thruster from the six axes: a thruster opens in proportion to how well its force (for the movement keys) or its torque about the centre of mass (for the rotation keys) serves the request, and stays shut if it works against it. No thruster the right way means no movement that way: the ship you build is the ship you fly. A Helm's throttle beats redstone for that tick and the next.
- `HelmPeripheral` (read-only: on-ship, pilot, thruster count, what the ship can do each way, fuel and energy totals), per the standing rule.
- **Tests:** `ThrustAllocatorTest` (10, pure: every axis, angled thrusters, the centre of mass, coverage, the pilot's right for all four facings, the codec), `CCPeripheralGameTests.theHelmIsAPeripheral`, and two real-ship `AeronauticsGameTests`: a seated pilot pressing W moves the ship ahead through its stern thruster, and the arrow key yaws it through a bow jet while no keys means no movement. Mutation-checked: an allocator that opens nothing and a Helm that never commands each fail both pilot tests.
- **Found on the way:** the pilot's right is `forward x up`, not `up x forward` (Minecraft is left-handed); a wrong sign slipped through the ship tests, which cannot tell left from right on a straight push, and is now pinned by unit tests. In the test harness a cross-dimension teleport can leave a stale `ServerPlayer` reference: compare players by UUID. A `DirectionalKineticBlock` takes its shaft from the face opposite its nozzle, which the test ship's motor placement first got wrong.
- **Decisions pending (taken unattended):** without a ship the Helm does nothing (no "walk the block" mode); the seat sits 0.35 blocks up the chair; leaving is vanilla's sneak-to-dismount, and Shift is heave-down only while another axis is held. (Answered 2026-11-06 on the UI plan page: a Leave Seat key on Backspace, Shift always heave-down; UI step 5.1, built 2026-11-07 in 5.1a.)
- **Not seen in a client:** the chair model, the sit animation, riding a moving ship, the keys. The holds (RCS lock and dampener), the HUD and camera roll are PRs 2 and 3.

### Placeholder assets
- `textures/item/helm.png` (16x16 programmer-art chair icon) and `textures/block/helm_particle.png`. The chair itself is the owner's model.

## Helm, part 2: the holds (RCS lock and dampener): done
- Two holds at the Helm, both on by default and each on its own key: the **inertial dampener** (Z, the body's key) brakes the ship to a stop, the **RCS lock** (X, new) stops its spin and holds its heading. Each works only on the axes the pilot is not using, so a held key always wins. `FlightSettings` gains `rcsLock` (saved; old saves load it as on), toggled with the existing `ToggleFlightSettingPayload`.
- How: each tick the Helm reads the ship's velocity and spin from Sable, turns them into the ship frame, asks `ThrustAllocator` for the opposite (`holdRequest`), and takes the larger of the key throttle and the hold throttle per thruster. A hold is proportional: full throttle at 1 block/s (or 1 rad/s) and easing off below that, stopping inside a 0.05 deadband.
- **Tests:** `ThrustAllocatorTest` (5 more: the dampener's request, a held key owning its axis, the RCS lock and the deadband, holds off, and that a hold request opens the braking thruster), `FlightInputTest` (the settings round-trip, and an old save without the field loads with the lock on), and two real-ship `AeronauticsGameTests`: a ship shoved to 3 blocks/s and spun at 1 rad/s is stopped by the holds within 8 s, and with the holds off it keeps going. Mutation-checked: a Helm that ignores the holds fails the holds-on test.
- **Found on the way:** (1) the allocator scored a thruster by the better of "helps the force" and "helps the torque", so with both holds on it opened a bow jet that braked the sideways drift while feeding the spin, and the spin grew to 5 rad/s; it now scores by the signed sum and such a jet stays shut. (2) Full-throttle holds chattered across the deadband at about one tick's worth of thrust (0.2 rad/s on the test ship); they are proportional below 1 block/s or 1 rad/s now. (3) A tumbling body trades yaw for roll, and a ship with only side jets cannot hold roll, so the test ship carries roll pairs as well; a real ship needs jets on every axis it wants held. (4) The test ship is balanced (a keel block under the Helm) so the thrusters' plane holds the centre of mass; an unbalanced ship's engines also pitch it.
- **Decision pending (unattended):** the hold ramp (1 block/s, 1 rad/s) and deadband (0.05) are constants in `HelmBlockEntity`; the owner may want them in the config or per size class.

## Helm, part 3: the pilot HUD and the camera riding the ship: done
- **HUD** while in the chair, right of the hotbar: speed (or `NOT ON A SHIP` / `NO THRUSTERS`), `Dampener ON/OFF` and `RCS lock ON/OFF`, `FUEL x/y mB` and `ENERGY x/y FE` across the ship's thrusters (only the kinds it carries, red when empty), `THR n` with the twelve axis labels (F B R L U D, RR RL NU ND YL YR) lit where the ship has a thruster for them. Left of the hotbar: an artificial horizon (sky, ground and horizon line roll and slide with the ship, a fixed ship symbol) with `HDG 000 PIT +0 ROL +0` above it. All through `GuiGraphics`.
- **Camera:** the view rolls with the ship so its deck stays level on screen; mouse look, the orbit camera and photo mode keep working (photo mode owns the roll and is left alone). The roll comes from Sable's interpolated render pose, so it is smooth between ticks.
- **Data:** the Helm's readout now carries the ship's velocity and spin in the pilot's terms and its attitude, sent to the pilot each tick; the CC peripheral exposes them too (`getVelocity`, `getSpin`, `getAttitude`).
- **Tests:** `AttitudeTest` (level, headings for all four chairs and a yawed ship, nose up, roll right/left, the readout codec round trip), `ShipCameraMathTest` (no roll on a level ship from any view; roll follows the ship ahead and reverses looking aft; a pitched ship rolls the view across the beam; the degenerate look-along-up keeps the last roll), the Aeronautics GameTest `theHelmReadoutFollowsTheShip` (moving ahead reads as forward speed matching `sable info`, heading north, level) and the Helm peripheral test asks for the three new functions.
- **Found on the way (a real bug from PR 1):** the seat did not ride the ship. It was spawned at the Helm's place in the world and Sable left it there as the ship moved off (Sable carries entities that stand on a ship, not one with no physics), so the Helm lost its pilot within a block or two; the PR 1 and 2 tests passed anyway because a ship coasts in vacuum and the holds test ship barely moved. Tagging the seat `sable:retain_in_sub_level` (Create's seats are) keeps it in the ship's plot, which the GameTests liked but which puts a real pilot's camera in the plot: a black screen (seen in the headless client). The seat now stays in the world and moves itself to the Helm's world position every tick (`HelmSeat.tick`, `worldSpot`). `theHelmReadoutFollowsTheShip` proves it: the Helm only reads its ship while it sees its pilot, and the ship has moved on by then.
- **Found in the headless client:** removing a ship under a seated pilot (`/sable remove`) dragged the player twenty million blocks into the plot and dropped the connection (`Cannot drop chunks in plot`): the Helm's position is in the plots but no ship is there, so the seat's fallback "the Helm's own position" was the raw plot position. `HelmSeat.worldSpot` now returns null for a Helm in the plots without a ship, the seat discards itself, and the pilot is left standing where the ship was (`removingTheShipUnseatsThePilotInTheWorld`). That test checks the end state; in the GameTest server Sable clears the plot in the same tick, so the seat already left by the "no Helm" branch and the test does not catch the raw-position fallback on its own (noted here rather than faked).
- **Found by the ship suite turning red after it had passed five times (same code):** a seat spawned into a chunk that is loaded but not yet *entity-ticking* is kept out of every entity lookup by vanilla until the chunk is (and does not tick), so the Helm's scan for its seat found nothing right after seating and the pilot was "lost"; whether the chunk had been promoted in the sixteen ticks between force-loading and seating was a race the earlier runs won. The Helm now keeps a reference to the seat it spawned (`HelmBlockEntity.seat`, server only), so finding the pilot never waits on the world chunk (the scan is the fallback for a seat restored from a save), and `ship/HelmSeats` drives every live seat's `follow()` once per server tick, because neither the seat's own tick (its chunk may never be entity-ticking) nor the Helm's (Sable drops a removed ship's plot chunk without `setRemoved`) can be relied on. The GameTest assertions now print the chunks' states, which is how both were caught. Also: `Ships.shipAt(Level, pos)` returned a *removed* ship (the plot lingers), which kept a seat transforming through a dead ship's pose; it now returns null like the server overload.
- **Seen in the headless client (deep space, an assembled ship with a Helm, two Ion Thrusters and six RCS jets, unpowered):** sitting works, the pilot sees the world from the chair (first and third person), the HUD column fits beside the hotbar at the 853x480 window (speed, both holds, `ENERGY 0/28k FE` in red, `THR 8`, all twelve axis labels lit) and the attitude box reads `HDG 000 / PIT +0 ROL +0`; `/sable remove` under the pilot leaves them standing in the room. Not seen: motion and roll (the thrusters had no power; there is no command to charge them), so the camera roll and the horizon's direction rest on the unit tests. Also seen: a ship's blocks render unlit inside a lit room (light from the world does not reach a ship's plot; Sable lights ships from their own blocks and the sky), which is Sable's lighting, not ours; ships want their own lamps.
- **For the owner to look at in game:** sit at a Helm on a ship with a roll pair, roll with Q/E and check the horizon in the HUD tilts the opposite way to the view and that the camera roll feels right (if it is backwards, negate `ShipCameraMath.roll`'s result and `PilotHudLayer.attitude`'s rotation; the unit tests pin the current signs). Also that the HUD fits at GUI scale 3 on a small window.

## Tooling: faster GameTest turnarounds: done
- **The GameTest JVM hang, found at the source:** `MinecraftServer.stopServer` ticks the chunk maps `while (hasWork())`, and `hasWork()` includes "has tickets"; Sable keeps tickets on its ships' plot chunks for as long as the ships exist, so a GameTest server with a ship in its world never left that loop (100% CPU on the server thread, the world's `session.lock` held, the next run dying with "already locked"). `mixin/GameTestStopMixin` bounds the loop for the GameTest server only (400 turns, then a warning, save and exit as normal). An Aeronautics run went from 8 to 10 minutes (a timeout and a kill) to 37 seconds, gradle exits cleanly with the test result, and nothing is left behind.
- `tools/gametest.sh [main|aero] [filter]` runs a suite, prints the summary and failures, exits non-zero on a failure and kills a leftover JVM by a pattern that matches only the JVM (a `grep gameTest` in the same shell command matches and kills that shell, which happened twice). `-PgametestFilter` now also works for `runGameTestAeronautics`.
- `tools/pr.sh "title" "body"` pushes and opens the PR against `main` (the repository's default branch is not `main`; a PR against it gets no CI, which cost 40 minutes once).
- `tools/client-test/bootstrap_world.sh` creates the headless client's `vrtest` world through the menus once, so a client check on a fresh machine is a script, not an hour.

## Create Propulsion vacuum spike: done, no bridge needed
- Propulsion's thrusters multiply their thrust by an atmospheric factor from Sable's air pressure: at zero pressure the factor is 1 (full thrust), at sea level 0.2 with the default config (`USE_ATMOSPHERIC_PRESSURE`, `ATMOSPHERIC_PRESSURE_AMOUNT`). Deep space already declares `base_pressure` 0 (`dimension_physics/deep_space.json`), so they push at full strength there with nothing from us.
- **Test:** `aCreatePropulsionThrusterPushesItsShipInVacuum`: a redstone-powered Creative Thruster on a balanced cross moves its ship more than 3 blocks along its axis in 2 s; mutation-checked (no redstone, no push).
- **Not done:** the Helm does not command Propulsion's thrusters (they are not `ThrusterLike`); an adapter is a later, separate step if the owner wants mixed ships.

## Earth flight, part 1: physics and wind: done
- Ruined Earth gets an explicit Sable `dimension_physics` file (gravity 11 down, pressure 1, drag 0.09: Sable's defaults, written down). Thruster ships lift and climb there (a Chemical Thruster is 400 N at full power); Aeronautics propellers push in its air; a free hull drifts with the wind.
- **Wind** (`earth/EarthWind`): a pure horizontal field of sines over position and time, never above `earth.windSpeed` (config, default 1.5 blocks/s, 0 switches it off), swinging round in about a minute, the same on the client and the server (no state, no sync). The flying body is carried toward the air's velocity by `WIND_COUPLING` (0.02) per tick after thrust and braking, so holding a key or the dampener always wins (the starter brake of 0.04 per tick beats the strongest push of 0.0015); with the dampener off the body ends up carried at wind speed. The server's speed check allows the wind on top of top speed. Ships get the same nudge each server tick (`earth/WindDrift`), through the rigid body, because Sable's wind hook is read by nothing.
- **Tests:** `EarthWindTest` (horizontal, capped, zero without a top speed, shifts with place and time, scales), `FlightPhysicsTest` (carried to wind speed unpowered; the dampener holds; no wind is the old step; the drift formula), `RuinedEarthShipGameTests` in the Aeronautics suite (climb, propeller push, hull drift). Deep space is untouched: no wind there, and its platform-stays-put test still runs.
- **Found on the way (with a bytecode-reading agent):** Sable weighs blocks by tag (`#sable:heavy` 2 for stones, `#sable:super_heavy` 4 for storage blocks such as a redstone block, 1 otherwise), so a redstone-block throttle on one side of a thruster puts the centre of mass off the thrust line and the ship tips over and flies sideways; the test hulls are symmetric. A creative motor turns at 16 rpm until scrolled (`ScrollValue` NBT, max 256); our Chemical Thruster reaches its 400 N at 64 rpm, an Aeronautics wooden propeller pushes about its rpm times the air pressure. Sable's air pressure falls with height from the dimension's sea level, and the ruined Earth generator is flat with sea level -63, so at the test height of 200 the pressure is about 0.35 (propellers are weaker up high; thrusters do not care). Nothing in Aeronautics checks for blocks round a propeller's blades.
- **Decisions pending (unattended):** the wind's top speed (1.5 blocks/s), swing period (a minute), cell size (96 blocks) and coupling (0.02) are first guesses; tune in play. Whether ruined Earth's air pressure should be about 1 at ground level (y 64) instead of 0.6 (a `pressure_function` in `dimension_physics/ruined_earth.json`, or a sea level in the generator) is for the owner.
- **Not here:** the Earth-arrival milestone and Aeronautics recipes (part 2); our own airship kit (later, own interview).

## Stations, part 1: the Station Core: done
- **Station Core:** a block with a 27-slot chest (right-click) and a name (rename the item in an anvil, or CC `setName`). Sneak-use assembles everything connected to it into one Sable ship named after it; sneak-use again sets the station down as blocks where it floats, turned to the nearest quarter turn (it must be level within 10 degrees, and the landing blocks must be air or replaceable, else a message says why).
- **Stations list and HUD:** every loaded core is listed once a second in the level's `StationList` (synced): name, id, world position (a core aboard a ship moves with it), assembled or not. The HUD pins the three nearest stations beyond 24 blocks to the screen edge with name and distance.
- **Perks:** the Replicator makes `station.replicatorSpeed` (default 2) ticks of progress per tick within `station.range` (default 8 blocks) of a station; a Backup Core built into a station respawns you where the station has moved to.
- **Tests:** `StationMathTest` (quarter turns, vanilla `yRot` agreement, level check, Sable's block rotation), `StationListTest` (nearest, markers, codec), `ReplicatorLogicTest` (the bonus steps), GameTests `StationCoreGameTests` (a placed core is listed and unlisted; the Replicator bonus near and far), `StationGameTests` in the Aeronautics suite (assemble and name; set down a quarter-turned station and find its arm turned; refuse to set down onto obsidian), and the peripheral in `CCPeripheralGameTests`.
- **Found on the way:** Sable has no disassembly or merge API; Aeronautics' nested "Simulated" jar has both (yaw-only), now compiled against (see `CLAUDE.md`). `BaseContainerBlockEntity`'s custom name is private, so the station keeps its own name field and copies the item's custom name in `applyImplicitComponents`.
- **Decisions pending (unattended):** the station block limit (50,000), range (8) and Replicator speed (2) are config defaults; the Station Core recipe (80/60/40/100 dust, 2 minutes, Starship milestone) is a placeholder.
- **Placeholder art:** `textures/block/station_core_top/side/bottom.png`, `docking_clamp_face/side/back.png` (16x16 programmer art).
## Earth flight, part 2: Earthfall and the Aeronautics parts: done
- **Earthfall** milestone: first setting foot on ruined Earth (new criterion `dimension_visited`; the player's visited dimensions are recorded on every dimension change and login in `ReplicatorData`). Log entry text is a placeholder.
- **Replicator:** every Create Aeronautics block and item has a recipe (`aeronautics_<id>`, Blocks tab; 44 of them, Levitite Blend being a fluid) unlocked by Earthfall, with a short description each; dust costs are placeholders (propellers on carbon, lift parts on ice and metal, levitite on silicon).
- **Create routes, three:** Andesite Propeller (press a Carbon Composite Plate), Steam Vent (press a Micro-Alloy Sheet), Levitite Blend (heated mixing of Pure Silicon Dust and Fine Carbon Powder), each under its chain's config toggle.
- **Tests:** `EarthMilestoneGameTests`: stepping onto ruined Earth reaches Earthfall and it stays reached after leaving; the propeller recipe is LOCKED before and QUEUED after. Mutation-checked.
- **Decisions pending (unattended):** the dust costs and times of the Aeronautics recipes; which parts deserve Create routes (three chosen).

## Stations, part 2: the Docking Clamp: done
- **Docking Clamp:** a block facing any way; while powered it docks the ship whose block sits in the cell in front of its face: the visitor's blocks move into the station's plot (one Sable body; the station's thrusters move both), its name and ship data are remembered. Power off (after docking by power), sneak-use, or CC `release()` assembles the remembered blocks back into their own ship, moving as the station moves, named as before. The visitor must be level and square to the station within 10 degrees (blocks move by quarter turns only) and must not overlap the station; the clamp reports why not (`getStatus`).
- **Tests:** `StationMathTest` (the yaw residual), `StationGameTests.aPoweredClampDocksATouchingShipAndReleasesItWhenUnpowered` in the Aeronautics suite (a three-stone bar slid into the front cell is docked when a redstone block powers the clamp: the visitor ship is gone and its block is part of the station; removing the redstone releases it as a ship named as before with its three stones), the peripheral in `CCPeripheralGameTests`. Mutation-checked (no block move; no re-assembly).
- **Known limits:** a docked ship's Helm seat is given up (the Helm moves plots and the seat finds no Helm); the visitor's own momentum is lost on docking (the station's velocity is kept, as Simulated's glue does); a docked ship that is broken apart while docked comes back as whatever is left.
- **Decisions pending (unattended):** the 10-degree alignment tolerance and the 5-tick look; the recipe (40/30/10/60 dust, Starship milestone).

## Stations, part 3: ships through the Atmospheric Portal: done
- A Sable ship that flies into a lit portal pane is rebuilt on the far side: outward only if its (turned) bounds fit the gate's opening, with the seated pilot and anyone standing on it brought to their spots and the pilot re-seated, keeping its velocity through the matching gate (Earth's gate is made or grown to fit, as for a walking traveller). Too big, or no room beyond the gate, and the ship bumps with a message to its crew and a five-second cooldown. On Earth an arriving ship lands on the ground; flying back out it comes out in deep space still moving.
- How: Sable cannot move a ship between dimensions, so the blocks (with block entity NBT) are copied into the world beyond the far gate, turned to the grid, assembled with Sable's own assembler, then turned to the exact orientation and pushed two ticks later when the new body exists. Panes register themselves in a saved per-level list so ships are only tested against real portals.
- **Tests:** `ShipGateTest` (gate turns, world extents under a pose, the fit check), `ShipPortalGameTests` in the Aeronautics suite: a three-stone ship with a Helm and a seated test pilot crosses to ruined Earth whole with the pilot seated; a ship wider than the gate stays behind; a ship on Earth flying back out keeps its velocity in space. Mutation-checked (no crossing; everything fits).
- **Found on the way:** the new rigid body does not exist until Sable's next physics tick, so velocity must be applied a tick or two after assembly; ruined Earth's chunks take far longer than the void's to load, so tests wait for the chunk rather than a fixed delay. Earth's return gate can predate the pane registry (worlds from before this PR, or a gate built by `ensureGate`), so on Earth the gate from `PortalLinks` counts as a portal too while it is still lit. A ship that spans a plot chunk without a block in it has a chunk holder with no bounding box: `StationAssembly.blocksOf` skips those (it crashed the server before). In the Aeronautics suite the outward crossing writes Earth's exit link, so the return test sets its own link only when it builds its ship, 200 ticks in. CI then showed the main GameTest server passing every test and hanging at "Saving worlds": `GameTestStopMixin` bounded the stop loop by turns (400), but with ship plots in the world each turn ticks the chunk maps' unload work and takes seconds, so the bound was many minutes, past CI's 900 s. The loop is now also bounded by time (15 s), and `tools/gametest.sh` reports when the server does not exit by itself within 40 s of the summary instead of silently killing it.
- **Known limits:** hanging entities and items aboard are not carried; a ship arriving on Earth is set one block above the gate's floor row and drops to the ground; the gate on the way back is the exit's spot with no fit check (nothing to fit through in space).
- **Decisions pending (unattended):** the 2-block clearance beyond the gate, the 5-second cooldown, half a block of fit slack.

## Launch complex, part 1: the controller, the ring and the pad: done
- The three-block Mass Driver is replaced by a **Launch Complex**: a 15 x 15 ring of frame blocks (`#void_reclaimer:launch_frame`: Scaffold, Portal Frame, Create's industrial iron block and andesite casing) with a **Launch Controller** in the middle of one side, facing the pad. Sneak-use the controller to assemble: the ring must be complete and the pad empty; the pad is then filled with invisible solid Launch Pad blocks (walkable, no item, no drop) and the controller is marked assembled. Sneak-use again, or break the controller, to set it down (the pad blocks go). A broken ring sets it down by itself within a second; a pad block someone breaks grows back.
- The controller takes a shaft on its back and payloads from any side (2 slots of 16, payload tags only, nothing out; right-click with a payload to load by hand). Wind-up and firing are the old Mass Driver's (`MassDriverMath`, the `massDriver*` config), only while assembled and with the toggle on; the sound, cloud particles and sky streak come from the muzzle 14.3 blocks above the pad's centre. `MassDriverLaunchEvent` carries the controller's position.
- The old Kinetic Drive Base, Payload Chamber and Magnetic Barrel Nozzle are inert: they stay registered (old worlds load, the blocks can be picked up) but launch nothing and have no Replicator recipe.
- **Tests:** `LaunchPadTest` (ring and interior cells for every facing, centre and muzzle), `LaunchComplexGameTests` (10: a Portal Frame ring assembles and fills the pad, then sets down; a gap, dirt in the ring or a stone on the pad refuses; a broken ring sets the pad down and a missing pad block grows back; breaking the controller sets the pad down and drops the payloads; and the old driver's launch tests moved over: launches into the sphere, speed scaling, unassembled or switched off does nothing, payloads only and nothing out, the launch event's counts and cancel, payload tags), `MassDriverGameTests.theOldMassDriverStackIsInert`. Mutation-checked.
- **Placeholders:** `textures/block/launch_controller_front/side/top.png` (16x16 programmer art); the pad has no visible model yet (PR 2 draws `geo/entity/mass_driver.geo.json` over it).
- **Decisions pending (unattended):** the ring block set; the controller on the pad's edge (so the shaft reaches it) rather than at its centre; one-layer pad with no collision for the gun tower; self-healing pad; the controller's price (90/65/20/70); the old blocks kept registered but inert rather than removed.

## Launch complex, part 2: the renderer: done
- The assembled complex is drawn from its controller with the owner's `entity/mass_driver` model (15 x 14 x 15 blocks: pad, gun tower, two dishes, two cranes), centred on the pad in front of the controller and turned with it. Code animation (`LaunchAnimation`, pure): the gun tower leans back as the wind-up builds and kicks forward on a launch, the dishes turn, the cranes sway. The wind-up and the last launch are synced every 10 ticks; the client eases between updates.
- **Tests:** `LaunchAnimationTest` (the lean follows the wind-up and is clamped, the kick fades over 20 ticks, dishes keep within a turn and turn opposite ways, the cranes sway half a period apart); `LaunchComplexGameTests.aLaunchIsSyncedForTheRenderer` (the client packet carries the wind-up and the launch time). Mutation-checked.
- **Placeholders:** `animations/entity/mass_driver.animation.json` is an empty idle (the owner's animations replace the code posing in `LaunchComplexModel.setCustomAnimations`); the model's orientation relative to the controller (the gun tower towards the far side) is a guess.
- **In-game check (not done, no client here):** assemble a complex and look at it from 100+ blocks and from inside the pad; load payloads and watch the gun lean and kick; check the sky streak starts above the tower.
- **Decisions pending (unattended):** the lean and kick angles, the 192-block view distance, no collision for the tower.

## Launch complex, part 3: the CC peripheral: done
- The Launch Controller is a CC: Tweaked peripheral through `DysonPeripheral`: `isAssembled`, `assemble`, `disassemble` (result names as strings), `getProgress`, `getLaunches`, `getSpeed`, `hasPayload`, `getItems`, `getSphere`. The old Kinetic Drive Base and Payload Chamber keep their read-only functions. Rows in `docs/CC_PERIPHERALS.md`.
- **Tests:** `CCPeripheralGameTests.theLaunchComplexIsAPeripheral` (CC offers all nine functions; assemble without a ring is `ring_incomplete`, with a Scaffold ring `assembled`; payload and sphere readouts; disassemble twice). Mutation-checked.
## Test infrastructure: the GameTest server's memory: done
- CI's main GameTest server ran out of its 4 GB heap (`OutOfMemoryError` while saving chunks) once the suite passed 186 tests. A class histogram at the end of a local run showed 2.4 GB live, almost all loaded chunks: over 860,000 `LevelChunkSection`s, because a deep-space chunk is 254 sections (Y -2032..2031) with light arrays for each, about 1 MB in memory, and every test force-loads its own chunk (which loads the 5 x 5 around it) for the whole run: about 3,000 chunks. Releasing finished tests' chunks during the run was tried and made it worse: every unloaded chunk is saved, and the pending chunk NBT of thousands of 254-section chunks piled up faster than the disk took it (2.2 million `HashMap`s), with later tests timing out while the server caught up. So the chunks stay; the GameTest JVMs get an explicit `-Xmx6G` (the default is a quarter of the machine's RAM: 4 GB on CI's runner, where the suite no longer fits) and `-PgametestHeap=<size>` runs them in another heap.
- Also found and fixed: `TestPlayers` joined players over an `EmbeddedChannel`, which keeps every outbound message until something reads it; the channel now drops outbound packets at the head of its pipeline. `NaniteGameTests.inEntityTickingArea` is `inLoadedArea` without the 100-tick cap on waiting for the chunk to tick entities and with the eight neighbouring chunks forced too (a lone forced chunk never reaches entity ticking), for tests that look up entities (a test that started in a chunk that did not tick entities yet could not see the entities it spawned); block tests keep `inLoadedArea`, whose cap keeps a slow chunk from eating a short test's timeout.
- **Known issue:** the suite's memory grows with the number of tests, about 25 MB per test. A later refactor should let tests of one class share a test area (and clear it) instead of each taking a fresh chunk.
- **Test players' view distance (2026-10-31, later):** every test player loaded the chunks around it like any player, 441 of them at the default view distance of 10, which cost most of the run's time and memory and left chunks next to a player slow to reach entity ticking (entity tests timing out now and then). `TestEventListeners` sets the GameTest server's view and simulation distance to 3 on start: the main suite finishes in 1.3 minutes instead of 2.4, and the entity tests (drones, launch pad drops, the starship) passed three runs in a row.

## Helper drones, part 1: the ferry: done
- **Helper Drone** item and entity (the owner's mining probe model at half size). Sneak-use the item on the inventory to take from, then on the one to bring to, and release it (use on a block or in the air): it flies between them a block above each, carrying up to 16 items of one kind per trip, and waits two seconds when the source is empty or the destination full. Sneak-use the drone with an empty hand to take it back (its links stay on the item; cargo drops). Right-click tells what it is doing. No gravity, flies straight through blocks, no energy cost: placeholder steering and economy.
- Carrying payloads to the Launch Complex is the same job with the Launch Controller as the destination.
- **Tests:** `FerryTest`, `HelperSteeringTest` (unit); `HelperDroneGameTests` (a drone moves 20 stones between two chests in two trips; a half-linked drone idles and takes nothing; sneak-use returns the item with its links and drops the cargo; a drone fills a Launch Controller from a chest). Mutation-checked.
- **Placeholders:** `textures/item/helper_drone.png` (16x16 programmer art); the probe model's `idle`/`thrust` animations stand in for a ferry animation.
- **Decisions pending (unattended):** flying through blocks and no energy cost; the link flow (source then destination on the item); 16 per trip, 0.35 blocks per tick; the recipe (60/40/10/40, Tools, Expansion); one kind of item per trip. Next jobs: mine asteroids (PR 2), collect from dust clouds (PR 3).

## Helper drones, part 2: mining: done
- Sneak-use the Helper Drone item on asteroid rock to set a **mine point** (instead of a source), then on the inventory to bring the rock to, and release it: the drone flies to the nearest asteroid block within 8 blocks of the point, digs it for two seconds (block particles), takes it as its item (as the Matter Harvester lets rock drop; no dust refund), brings it to the destination and goes back for the next; with no rock in reach it waits and looks again every two seconds. Config `helper.mineRadius` (8) and `helper.digTicks` (40).
- **Tests:** `MiningTest` (unit, the phases); `HelperMiningGameTests` (a drone clears three silicate rocks into its chest and leaves a stone alone, then waits; a miner with no rock in reach waits where it is). Mutation-checked.
- **Decisions pending (unattended):** the rock comes out as the block item, not dust; the 8-block search radius and 40-tick dig; no energy cost. Next: collecting from dust clouds (PR 3).

## Helper drones, part 3: collecting dust: done
- Sneak-use the Helper Drone item in the air to set a **collect point** where you stand, then release it: it hovers there gathering the cloud's dust (as a still body would, `helper.collectRate` times) into a tank of `helper.tank` (50), and when full flies to you, if you are online and within `helper.ownerRange` (96) blocks, and hands over what fits your dust storage. Out of reach or full, it waits two seconds and tries again. Right-click shows the phase and the dust held.
- **Tests:** `CollectingTest` (unit, the phases); `HelperCollectGameTests` (with a tiny tank and a fast rate set for the test: a collector at a cloud's centre fills up and hands the dust to its owner three blocks away; a full collector whose owner is 500 blocks away waits and the owner gets nothing). Mutation-checked.
- **Decisions pending (unattended):** the owner as the only destination (no dust-holding block exists yet); the 50-dust tank, rate 1, 96-block owner range; a point outside any cloud gathers nothing forever; no energy cost.

## Photo mode debug layer: done
- G in photo mode turns on hit boxes and chunk borders, a crosshair, an outline on what the camera looks at, and a panel of facts: the camera, the first block or entity along the view (properties, block entity, Create rotation and stress, inventory, tanks, FE, saved data), the place (dimension, light, dust cloud, sky era), the player's body and reserves. Facts come from `debug/DebugReadout` on the integrated server's thread, so they are the real state. Every photo-mode screenshot also saves them in full to `screenshots/<name>.txt`. Leaving photo mode restores the player's hit-box and chunk-border settings.
- **Tests:** `DebugReadoutGameTests` (3: the first block along the view with its contents and not the one behind it; an entity in front of a block; empty space). Mutation-checked (entities ignored; inventory not counted). Seen in the headless client.
- **Not covered:** a ship's blocks live in Sable's plot, so the look ray reads the world and not a ship; the ship overlay comes later.

## Photo mode by command: done
- `/vrphoto` (client command, `client/camera/PhotoScript`) puts the camera at exact spots, orbits a focus, and takes named shots: `sheet` takes four views of the focus with the facts beside each, and `tools/client-test/quick.sh photo NAME [distance]` joins them into one picture and prints the facts, in about 5 s. T in photo mode opens chat without leaving it.
- **Tests:** `PhotoStateTest` (the orbit stands at its distance looking at the focus; place and field of view limits; the sheet's four views). Seen in the headless client on the Drone, Mech and Ship. It is client-only input, so there is no GameTest.
- **Found with it on the first day:** bodies were drawn at scale squared and their parts at scale cubed, see the fix below.

## Fix: bodies drawn at scale squared, parts at scale cubed: done
- **Found with the photo sheet (2026-10-31):** the render matrix read 9 for a scale 3 body and 27 for its parts. GeckoLib's `GeoReplacedEntityRenderer.actuallyRender` applies the entity's scale on every pass, on top of our `withScale`, and on every re-render too, along with the body's turn. So since 5b-1 the Drone drew at 0.16, the Mech at 1.44, the Ship and Shuttle at 9 and the Titan at 64, with parts at the cube and spinning about their mounts as the body turned.
- **This explains:** the dark-blue slabs and black mass round the Ship (its sections, at 27, around the camera), and very likely the owner's playtest note that Ship, Shuttle and Titan were too large in F5. The third-person camera factor and the Ship and Shuttle scale question both came from looking at the bug.
- **Fix:** no `withScale`; during a re-render `applyRotations` undoes the scale and skips the turn. The lean pivot is now in model units. The inventory preview and photo sheets fit by `BodyBounds` (half the diagonal of the rig's box) instead of a guess from the hit box.
- **Checked in the headless client:** Drone, Mech, Ship, Shuttle and Titan in photo sheets, third person and the inventory preview; the debug panel reads 0.40, 1.20, 3.00, 3.00, 8.00 for body and parts alike (it read 9 and 27 before). Client rendering, so no GameTest; the panel's two numbers are the check.
- **Owner to look at:** the `generic.scale` values did not change, but every body now looks its true size for the first time: Ship 12 blocks long, Shuttle 26, Titan 67. So the open question about shrinking the Ship and Shuttle, and the third-person camera distance (the Ship reads small at 40 blocks; the Titan frames well at 160), are worth judging afresh.

## Fix: the Ship's far side was not mirrored: done
- Once the Ship drew at its true size, one wing was seen to run through the hull: both wings use one model that reaches one way. Measured over every Ship section: the wing, the hardpoint and the hull segment are lopsided, the rest are centred. `Socket` gains an optional `mirror` (old chassis files and the old constructor are unchanged), set on `wing_starboard`, `hull_2/4/6` and `hardpoint_2/4/6`, and `BodyPartsLayer` flips those sections. Tests in `ChassisCockpitTest`. Seen in the headless client.

## Fix: exact dust checks raced another test's Dyson tier change: done
- `HelperCollectGameTests.aFullCollectorWithItsOwnerFarAwayWaits` failed once on CI: its owner had dust. `Dyson.set` checks every online player's milestones when the tier changes, so a test player who had not reached Awakening got the starter dust at a moment set by whichever test changed the tier. Any test asserting an exact dust amount was exposed. Test players now start past Awakening (`TestPlayers.join`); tests about the first moments call `notYetAwake`. Test: `StarterDustGameTests.aTestPlayersDustIsNotChangedByAnotherTestsMilestoneCheck`. Mutation-checked. The game itself is unaffected: a real player reaches Awakening within seconds of joining.
## Photo mode: attachment labels: done
- L in photo mode (`/vrphoto labels true`) names every socket and mount on the body, read from the real render matrices (`client/render/body/BoneProbe`), and the shot's text file lists them in blocks from the feet along the body's own axes. Sheets now start from the way the body really faces (`BodyRenderer.facing`): an upright Mech's body lags its view. Tests: `BoneProbeTest`. Seen on the fully fitted Mech.
- The first read gave the Mech's mount positions for the attachment review the owner asked for; that review comes after the debug tools.
## GUI layout debug: done
- F6 on any screen outlines its buttons and click regions, marks overlaps in red and shows the mouse's GUI position; `debug/gui.txt` holds the same list as text (`tools/client-test/quick.sh gui` prints it). Tests: `GuiLayoutTest`, including the real overlap of the assembly view's button and the Inventory button. Seen on the Replicator and the Body tab.
- **Found while using it:** on an overloaded body the red warning ran into the Casing chip; the chips now move down a line. It is text over a button, which the overlap check cannot see.

## Test scenes: done
- `/void_reclaimer scene arena|launch|drones|station` builds a ready setup in deep space, in seconds, through the real assembly code, and moves you to a view of it. `launch` is a complete complex on a creative motor with 16 payloads; `drones` a ferry and a miner at work; `station` an assembled station with a Helm; `arena` a pale lit floor and two walls with a line every 16 blocks. Each can be built again over itself. Tests: `TestScenesGameTests` (3), `StationGameTests` (1). Seen in the client.
- This answers the owner's question about an easier test dimension: a copy of deep space would be a second thing to keep in step, and the arena gives the light, contrast and room inside the real one.
- **Seen with the arena:** the Ship's section art renders almost pure black even on a lit floor, unlike the Mech, Shuttle and Titan. Not investigated yet.

## Photo mode: time controls: done
- In photo mode P freezes the world, period steps one tick, comma runs it at quarter speed, and `/vrphoto time freeze|step|slow|normal` does the same by command (`debug/DebugTime`, the server's tick manager). A shot's facts show the state. Leaving photo mode restores normal time, only if photo mode changed it. Tests: `DebugTimeGameTests`, mutation-checked. Seen in the client: `/tick query` reads normal after leaving.

## Photo mode: ship overlay: done
- O in photo mode (`/vrphoto overlay true`) draws every ship within 256 blocks: its box, centre of mass, velocity, and an arrow per thruster (grey for what it could push, orange for what it pushes now), and adds a line per ship to a shot's text file. Read from Sable on the integrated server. `ThrusterLike` gains `force()`. Tests: `DebugShapesTest` (4), `StationGameTests.theShipOverlayReadsAShipsBoxAndMassFromSable`. Seen in the client.
- **Found with it:** `Ships.blocksOf` lists only block entities despite its name; its comment now says so.

## Photo mode: logistics overlay: done
- The same overlay (O) also draws each helper drone's route, heading, job, phase and cargo, and the rotation of Create machines in the chunks around the camera, red when overstressed; stopped and overstressed machines go in a shot's text file. Tests: `DebugReadoutGameTests`. Seen on the drone and launch scenes.

## Fix: attachment points on the Mech and Titan: done
- The owner saw two things on the Mech: attachments not following the model, and the shoulder pieces too close to the head. The first was the scale bug (parts turned twice), fixed above: two sheets 90 degrees of heading apart now match. The second was real: the sensors sat 3 px from the middle, so the module's 3.9 px width cut 1.6 px into the head. They now sit at 5.2 px on the `chest` bone, on the shoulders, and no longer swing with the head. Their socket is still the head, so removing the head still removes them.
- **The same audit, over every rig, found:** the Mech's back storage overlapping its back thruster (spacing 2.3 px, now 3.6); the Titan's core and storage floating 3 px over the hull, which is 1.5 blocks at scale 8 (now on the surface); the Titan's two sensors overlapping and hanging up inside the hull (now apart, under it).
- **Test:** `BodyRigMountsTest` reads the rig and model files for all four whole-model rigs: every mount touches the model, neighbours leave room for their modules, left and right mirror, and the Mech's shoulder pieces clear its head. All four failures show on the old rigs.

## Fix: composed body parts were painted black: done
- Found with the arena: the Ship stayed almost pure black on a lit floor, though its art is no darker than the Mech's. Every part is drawn twice, the art and then an accent mask, and the masks are opaque black with white accents. Drawn as a normal translucent layer, the mask painted the whole part black at full brightness. It is now drawn additively (`RenderType.eyes`), so black adds nothing and only the accents glow. This is what the old note "the art's textures are near-black" was describing, since 5b-1.
- **Affects:** every section on the Ship, and every module on any body. The Ship shows its copper and casing for the first time. Client rendering, so no GameTest; seen in arena sheets.

## Asset list: the module names: done
- The drift the owner was asked about is settled: `asset_list.py` was run in full and the new names stand, such as `core_mk2_module`, matching the folder the models live in. The art tool's tests and examples use them. `python3 tools/art/test_rd_generate.py` passes.
## Shuttle size and a camera that fits: done
- The owner chose scale 2.0 for the Shuttle now that bodies draw at their true size, so it gets its own size class at the Ship's rank: parts and unlocks treat the two alike. It is about 17 blocks long. The third-person camera for big bodies now stands 3 model radii back, measured from the real model (`BodyBounds`, cached per model), so each fills about the same share of the screen: Ship about 20 blocks away, Shuttle about 30, Titan about 115. Drone and Mech keep vanilla's distance. Tests: `BodyLookTest`, `BodyPresetGameTests`. Seen in the client.

## Fix: a Helm seat could follow a new ship into its old plot: done
- Two Helm GameTests failed on a slow machine: a pilot could not sit, and a pilot was carried off. Sable gives a removed ship's plot to the next ship, so an identical ship has its Helm at the same plot position, and a seat knowing only that position followed the new ship, taking its pilot along. This could happen in play. A seat now remembers its ship's id (saved with it) and leaves when the ship at that position is a different one. Test: `AeronauticsGameTests.aSeatDoesNotFollowANewShipIntoItsOldPlot`, which fails without the fix.
## Assembly view, part 1: the screen, the camera and markers: done
- A full-window view from the Body tab's 3D view button or an optional key: the model on a blueprint grid that reads its size in blocks, the socket tree on the left and the details on the right. Drag turns it, scroll zooms it. Sockets show as markers and a selected socket adds its mounts; a socket with no point of its own shows its mounts straight away, which is how the Drone works; a marker on the far side hides until you turn the model. Clicking one selects it, the tree follows and the view eases to it. The Exploded button spreads sections along their joints, with the markers following, and the body holds still while spread. Tests: `AssemblyCameraTest`, `AssemblyMarkersTest`, `BoneProbeTest`. Client screen, so no GameTest. Seen on the Mech and Ship.

## Assembly view, part 2: hover previews: done
- Hovering a part that fits draws it on the model as a translucent ghost and lists what it would change, green for better and red for worse, without installing it. A whole-model rig's section shows its limb, not tinted, since it has no separate model. `Bodies.withSection`/`withModule` build the body it would become; `body/assembly/StatDelta` (pure) compares two bodies. An addon's `BodyStatsEvent` changes are not in the preview, as there is no entity to pass it. Tests: `StatDeltaTest` (4), `BodyGameTests.aPreviewMatchesWhatInstallingReallyDoes`. Seen on the Mech.

## Assembly view, part 3: helpers: done
- **Matched pairs:** shift-click fits both sides of a pair; pairs come from the layout (`body/assembly/BodyPairs`), so a datapack chassis has them too. It works on the Body tab as well.
- **Queue missing parts:** with nothing to fit, the panel lists unlocked Replicator recipes for parts that would, one click to queue.
- **Wear:** sections tint from white through amber to red, and on whole-model rigs the socket marker does. `/void_reclaimer wear <player> <condition>` sets it to look at.
- **Blueprints:** a held Blueprint marks in purple the sockets it wants changed; save, apply and queue already come with the panel.
- **Tests:** `BodyPairsTest` (3), `StatDeltaTest`, `BodyGameTests.aBlueprintKnowsWhichSocketsDifferFromTheBody`. Pairs, queueing and wear seen in the client; the purple marker colour was not seen, its logic is tested.
- **Noticed:** the plain Mech preset has a tier 1 core with tier 2 hands, which the rules would refuse to install; it only matters for testing.

## Fix: a new ship could lose the contents of its blocks: done
- **The bug:** a ship assembled at the wrong moment kept its blocks but lost what was in them: thrusters with an empty tank or no charge, and a barrel's items gone for good. `ServerChunkCache.getChunk` remembers the last four chunks it found, and Sable changes a plot's chunks without telling it. So the lookup could answer with a removed ship's dead chunk, or with Sable's shared empty chunk for a plot chunk someone had looked at before it existed. `SubLevelAssemblyHelper.moveBlocks` writes a block into the real chunk, then asks the level for its block entity: with the wrong answer the saved data went to the dead chunk or nowhere, and the old block entity had been emptied already.
- **The fix:** `LevelPlotMixin` empties that lookup memory whenever a plot gains a chunk or is removed, whoever did the looking (`ServerChunkCacheInvoker` reaches the private method). It is also why a removed ship's blocks are gone at once now, not at the next tick.
- **How narrow it was:** the assembly had to come in the same tick as the removal or the look; a 1-tick gap after a removal and a 3-tick gap after a look were both fine.
- Tests: `aShipTakingAPlotFreedThisTickKeepsItsFuel` and `aShipKeepsItsContentsWhenItsPlotWasLookedAtFirst`, each in a batch of its own. Mutation-checked: without the hook on a new chunk the second fails, without the hook on removal the first fails.
- **Not proven:** that this is what made `aChemicalThrusterPushesItsShip`, `anOffCentreRcsThrusterTurnsItsShip` and `anIonThrusterPushesItsShip` fail now and then with a ship that never moved. It fits (no push, the block entity's data missing, every thruster kind), and a full suite run shows ships assembled and removed within a few ticks of each other and `HelmSeat.follow` looking at a plot's centre right after its ship is removed, but no failing run was caught with this in its log. See Known issues.

## Fix: gathering dust could cut a reserve down: done
- **The bug:** taking off a storage module leaves a reserve above the new capacity, which is fine until the next dust arrives: `DustData.add` capped the total, so a tick in a cloud, a drilled block or a refund cut the reserve straight down to capacity. A helper drone made it worse: its delivery counted the cut as dust moved backwards, so the lost dust went into its tank and the ledger recorded a negative gain.
- **The fix:** gaining dust never lowers a reserve. A negative amount (an addon's `DustGainEvent` can send one) still takes dust away.
- Tests: `gainingDustNeverLowersAReserveAboveCapacity` (unit), `gatheringLeavesAReserveAboveCapacityAlone` (GameTest). Mutation-checked: without the fix the unit test fails and the GameTest reads 300 falling to 200.

## Fix: a Docking Clamp could pull in a ship from far away: done
- **The bug:** a clamp asks every ship what sits in its front cell, in that ship's own coordinates, and never checked that the answer lay in that ship's plot. From far away those coordinates run on into another ship's plot, so a far ship could count as a visitor because of a block that was not its own, and be merged into the station. Found by reading the code while chasing the plot lookup bug, then reproduced.
- **The fix:** `dock()` only counts a block in the ship's own plot, which also stops the clamp looking up plot chunks that do not exist.
- Test: `aClampIgnoresAFarShipWhoseCoordinatesLandInAnotherShip`, which places a station exactly where a far ship's coordinates land on a third ship's block and fails if the setup misses. Mutation-checked: without the fix it reads "the clamp pulled in a ship from far away".

## Fix: a Backup Core aboard an unloaded station was forgotten: done
- **The bug:** a core aboard a station is listed by the ship's own coordinates. While the ship was unloaded nothing could be read there, so the next refresh of the list (the Backup Core screen, the death screen) took it for gone and dropped it for good, however many charges it held.
- **The fix:** a listed core whose coordinates belong to no loaded ship stays as listed, and works again when the ship comes back. While the ship is away, picking it gives the "unavailable" message and the free spawn.
- **Limit:** the code cannot tell an unloaded ship from one that is gone, so a core on a ship that was deleted while its owner was offline stays listed and takes one of the three slots.
- Test: `aBackupCoreStaysListedWhileItsShipIsUnloaded` (Aeronautics suite) really unloads the ship, then brings it back and respawns at the core. Mutation-checked: without the fix it reads "the core was forgotten while its ship was unloaded".

## Fix: a Helm could lose its pilot after a relog: done
- **The bug:** a pilot who logs back in comes back on a seat restored from the save, which the Helm did not spawn, so it had to find it with an entity lookup. Those cannot see an entity while its chunk's entities are not ready, and that is just when a relog happens. Until the chunk caught up the Helm had no pilot: no keys, no holds, no HUD.
- **The fix:** `HelmSeats`, which already knew every live seat for its own reasons, answers instead (`HelmSeats.of`), whether lookups can see the seat or not.
- **Correction to the plan:** it said the lookup failed because it searched at the Helm's position in the plot. It does not: Sable's `entity_aabb_lookup` mixin carries a box from the plot to where the ship is in the world. The first test passed on the old code for that reason, then failed in 2 runs of 16, and a probe showed the seat's chunk had `entityTicking false`, `entitiesLoaded false`.
- Tests: `aHelmKnowsItsPilotOnASeatRestoredFromASave` (the seat through its NBT and into the level) and `aHelmKnowsItsPilotBeforeEntityLookupsSeeTheSeat` (the same seat kept out of the level, which is what makes the failure happen every time). Mutation-checked: on the old code the second fails 3 runs of 3; breaking the seat's saved Helm position or ship id fails the first.

## Remote control, part 1: the body host: done
- `link/BodyHost`, a `LivingEntity` holding a body nobody is in, with roles shell, wreck and mirror (`HostRole`). The body is the same `BODY` attachment a player has, so `Bodies` reads it unchanged; the hit box is a player's, scaled by the body. A host floats and never leaves its dimension. It keeps its contents as the list `Inventory.save` writes, so one bad item cannot lose the rest, and a link epoch for later. A mirror is never saved. An unknown saved role reads as a shell.
- `/void_reclaimer link spawn <drone|mech|ship|shuttle|titan> [full]` puts a shell ahead of the player. It is invisible until the next PR (a `NoopRenderer`, so spawning one cannot crash a client), and it cannot be linked to yet. Nothing in survival reaches any of this. Until the destroyed path exists, a shell that dies loses what it holds; only this debug command can make one.
- Tests: `LinkGameTests` (save and load, size per body, a new body on a live host, what is saved, staying in its dimension, the debug shell, the command), `HostRoleTest`. Mutation-checked: no scale after load, no resize on a new body, a saved mirror, unsaved contents and a shell that can use portals each fail a test.

## Fix: thrust kept charging after a dimension change: done
- **The bug:** a dimension change leaves the client with no attachments, so its copy of the held keys starts empty, and it only reports a change. Keys let go during the load were never reported, so the server went on charging energy and wear for them until the next key press.
- **The fix:** the server's copy starts empty too. Keys still held differ from the client's empty copy, so they are sent again. `PilotInput` does not have this flaw: the client keeps its last value in a static field.
- Test: `aDimensionChangeForgetsTheKeysHeldBeforeIt`. Mutation-checked: without the fix it reads "the server still thinks keys are held".

## Remote control, part 2: drawing the body host: done
- `client/render/body/BodyHostRenderer` draws a host with the same `BodyRenderer` as a player, so a shell looks just as its wearer did, modules, paint and wear included. `BodyRenderer` and `BodyAnimatable` now take any `LivingEntity`. A shell or wreck plays `low_power` (a rig without that animation falls back to idle); a mirror does not, because it shows a main body whose mind is only away (`HostRole.dormant`).
- A host shows no name: GeckoLib labels every living entity, and on a host the label came out doubled. Why it is drawn twice was not found; a named shell will need its own label.
- `/void_reclaimer link spawn` now puts the shell further off the bigger its body, because long bodies reach far past their hit box.
- Seen in the client on the arena with a Mech, Drone, Ship and Shuttle, each spawned and then removed with `/kill`, with no errors. Tests: `HostRoleTest.onlyAMirrorIsAwake`, `aDebugShellAppearsAheadOfThePlayerAndIsTheirs`. Not seen: a shell's `low_power` animation on a rig that has one, and a Titan shell.

## Remote control, part 3: holding a ship loaded: done
- A seat on a ship needs that ship to stay loaded with nobody near it. `ship/ShipTickets` wraps Sable's force-load tickets: `hold` and `release`, by the id of whatever needs the ship.
- **What the spike proved:** a held ship stayed loaded and readable for 200 ticks with its chunk released, then unloaded 25 ticks after the ticket went. Over a real server restart a held ship loaded itself, with nothing near it. So the plan's "assume nothing until the spike" is answered: it works.
- **The trap it found:** Sable looks a ticket's type up by name when it loads its tickets, and a type made only when first used does not exist yet. It then logs `Unknown sub-level loading ticket type` and drops the ticket, and the ship stays unloaded: a seat's ship would have gone missing after every restart. `ShipTickets.init` makes the type when the mod is constructed.
- Test: `aHeldShipStaysLoadedWithNothingNearIt`. Mutation-checked: without `init` it reads "the ticket type was not made when the mod started". A GameTest cannot restart the server, so the restart was checked by hand with a temporary two-run test, both ways.

## Remote control, part 4: the body snapshot: done
- `link/BodySnapshot` is all that belongs to a body and not to the mind: the body, energy, tether, items, selected slot, health and effects. `take` reads a player, `of` reads a `BodyHost`, `applyTo` puts it on either, and it saves to NBT. Items and effects stay as the game saves them, so one bad item costs that item and not the rest.
- **The order matters:** the body sets the health limit, so it goes on before health is set, or a big body is cut down to a small one's.
- **What the review changed** (independent, as the plan asks for PRs 8 to 10; no duplication found):
  - A stack on the cursor could be lost: closing a screen with no room drops it, and a Drone's locked rows make that common. At a seat in a chunk a ticket keeps loaded, it would despawn with nobody near. `take` now puts it away itself, in the body's pending items if it has to.
  - A winch in mid-pull carried over, and would have run with nothing to stop it, so a snapshot's tether is always at rest.
  - A body that could not be read was silently replaced by a starter body, which may be hours of work gone for good. `save` now fails loudly and `load` returns empty, so the caller keeps the tag.
  - A body is fitted to its layout when it goes on, because a datapack may have changed it while the body lay in storage.
  - `take` is named for what it does: it closes the player's screen, so it is not a way to look. `applyTo` refuses an open screen before changing anything.
- `BodyHost` now also saves its selected slot and its effects, kept as saved: a body nobody is in does not wear them down.
- Test tools: `gametest/ItemCensus` counts everything a body carries, cursor, sections, modules and pending items included, so a test can say nothing appeared or vanished. `TestPlayers.rejoin` logs a player out and in through the real player file; it is a clean logout, not a crash.
- Nothing calls any of this yet: the link itself is the next PR. Tests: `LinkGameTests`. Mutation-checked, each failing a test: health before the body, energy or health not restored, a screen not closed, effects not saved, the slot not restored or a bad one used, a host's health before its body, old effects staying on, the tether not moved either way, a running winch, a stack with no room, a body not fitted, a damaged snapshot loading, and no guard on an open screen.

## Fix: forced chunks that never ticked (root cause): done
- **Symptom:** in local runs a chunk a test had forced stayed not entity-ticking with no entities loaded, and a test using `inEntityTickingArea` timed out at 300 ticks; nothing was wrong with the test.
- **Cause:** a normal server waits between ticks and works through chunk tasks while it waits. `GameTestServer.waitUntilNextTick` only runs what is queued at that moment. The chunk queue (`ChunkTaskPriorityQueueSorter`) hands the main thread one chunk at a time from another thread, so the queue looks empty right after each task, and the server starts the next tick. Result: **exactly one chunk finished per tick** (measured: full chunks 412, 512, 612 at ticks 901, 1001, 1101). A chunk ticks entities only once its 5 x 5 is at full status, and everything in the world queues together.
- **Why only local runs:** a local world keeps `chunks.dat`, so a start-up restores every forced chunk of earlier runs: 213 of them meant about 2,000 chunks to finish at one per tick, against test timeouts of 60 to 300 ticks. A test's `setChunkForced` on a chunk already saved as forced does nothing, so it only waits. A `setChunkForced` on a *new* chunk blocks in `getChunk`, which works the queue at full speed, so whether a run failed depended on whether some test in the batch happened to load a new chunk first. That is why a run looked normal and the failure looked random. This also explains the old "a lone forced chunk never reaches entity ticking": it does, its 24 neighbours just took 8 to 25 ticks.
- **Reproduced:** on a copy of the persisted main world, a test that forces nothing and loads nothing saw 16 of 213 chunks ticking after 1,100 ticks, in all 6 runs; a test on the saved 3 x 3 at (70000, 80, 0) failed 3 of 3. With the fix all 213 tick within 33 to 40 ticks (3 of 3) and that test passes.
- **Fix:** `mixin/GameTestChunkTasksMixin` (test server only): after `waitUntilNextTick`, keep polling each level's chunk tasks while the queue has work, for at most one normal tick (50 ms). Normal servers are untouched.
- **Test:** `ChunkTaskGameTests.chunkTasksAreNotLimitedToOnePerTick` queues 40 tasks through the real chunk mailbox and expects all of them in 5 ticks. Mutation-checked: without the mixin it reports "5 of 40 chunk tasks ran in 5 ticks".
- **CI:** starts from a fresh world, so it has no restored forced chunks. It runs at the same one-per-tick rate, though, so the mixin applies there too; the suite passes in a fresh world with it.
- **Not proven:** that this explains every timeout seen. The two original failing runs were not captured with these probes; the Remote Control test's run was reproduced by position and setup, not by rerunning that branch.

## Tool: tests that span a restart: done
- Some things can only be tested by restarting: ship tickets, and soon the link's crash safety. `tools/restart-test.sh main|aero <name>` runs `<name>BeforeRestart` in one server and `<name>AfterRestart` in the next, on the same world. The first ends normally, so the server saves, or calls `RestartTests.crash()`, which ends the JVM on the spot with nothing saved. `GameTestFilter.registers` keeps these tests out of every other run, even a filter on their class, because they mean nothing out of order.
- `aCrashKeepsOnlyWhatWasSaved` keeps `crash()` honest: it saves a diamond block, swaps it for gold and crashes, and the next server must find diamond. `aHeldShipLoadsItself` makes the hand-run restart check of the ship tickets permanent. CI runs both.
- Tests: those two, and `GameTestFilterTest`. Mutation-checked: with no crash the first finds gold; without `ShipTickets.init` the second reads "the ship never came back".
## Tool: the item census command: done
- `/void_reclaimer link census <player>` counts everything a body carries (armor, offhand, the cursor, sections, modules, pending items) and the items lying within 32 blocks, and says what changed since that player's last count, so "nothing appeared or vanished" can be checked in a real client too. `ItemCensus` moved from test code to `debug/`. Its command result is the total.
- Tests: `ItemCensusTest`, `theCensusCountsCursorAndBodyParts`. Dropped items are only seen in a ticking chunk, as with any entity lookup.
## Tool: a chunk readout and a thread dump for CI: done
- `/void_reclaimer debug chunks [x z]` shows one chunk's ticket level, status and entity state, plus how many chunks are held, finished and waiting, and the state of the queue (`debug/ChunkReadout`). It took temporary code to get these numbers while finding why forced chunks seemed never to tick.
- When a `runData` on CI is about to be cut off, the step prints a thread dump of it. The start-up deadlock is an upstream one, and the classes in it are what a workaround needs. It fired on its own first run, and showed the cycle: see "Fix: the start-up deadlock".
- Tests: `theChunkReadoutTellsATickingChunkFromAnUnloadedOne`, `ChunkReadoutTest`.

## Remote control, part 5: the saved link state: done
- `link/LinkState`, in the player file: the shell the player is in with its epoch, the main body and where it was left, and an outbox for a shell put back in the world. Bodies are held as raw tags: an attachment that fails to read is dropped with a log line, and with it a main body, while a tag always reads and `BodySnapshot.load` then says whether it is whole.
- Nothing uses it yet. Tests: `LinkStateTest`. Note on `.gitattributes`: `PROGRESS.md merge=union` works for local rebases, but GitHub's merge check ignores it, so a PR can still show a conflict until it is rebased. It saves the hand fixing, not the CI rerun.

## Checked: a pilot leaving a Helm on a ship stays at the ship: no bug
- A review suspected `HelmSeat.getDismountLocationForPassenger` of throwing a pilot to the Helm's raw plot position, millions of blocks away. It does not: Sable maps a position inside a ship's plot to the world. `aPilotLeavingAHelmStaysAtTheShip` keeps it so. Mutation-checked: a position outside the plot reads "the pilot was thrown to" raw plot coordinates.
## Remote control, part 6: the move between bodies: done
- `link/Links` moves a mind: `link` puts the player in a shell, keeping the main body in the player file, and `wake` brings them back and puts the shell back in the world with the same id. It is a swap, not a remote camera, because flight, tools and the HUD all need the player to be the body.
- **Each move is one transaction, and at every step each body is somewhere that survives.** Everything that can refuse is asked first, the dimension lock included, so a refusal touches nothing: not even the screen. The main body is on record before the player's copy is overwritten, a shell is in the outbox before it is put back, and a failure part way, which an addon's listener can cause, undoes the move. It ends by saving the player file.
- Moves run between ticks (`Links.onServerTick`). A request holds ids, not objects: a player who logged out or died before it ran is refused. Dust, the Replicator, milestones and logs stay with the mind. A held recall, a fall and the speed check start fresh; held keys stay, because the client only reports a change.
- **A body arrives at rest,** and a shell stops where it is left: flight runs on the client, so the server has no speed to hand over. The plan said velocity swaps.
- **What the review changed** (independent, as the plan asks): the queue held live objects, so a logout that tick could lose a shell's body; the main body lived only in a local variable during the swap; a refused move had already closed the screen and could lose a cursor stack; `restore` ignored a refusal from the level; the outbox had one slot, now one per shell. Its suspicion about a pilot leaving a Helm was checked and is not a bug.
- **Not yet:** no seat, signal or wake chain; the player wakes where they linked from. A stale copy of a shell after a crash is not handled, and nothing reads the outbox yet: both come next, before survival can reach this. Only `/void_reclaimer link status|force|wake` can.
- Tests: `LinkSwapGameTests`, `aLinkOutlivesACrash` (a real crash, in CI). Mutation-checked, each failing a test: the shell left in the world or not put back, the epoch not raised, no check before or after a teleport either way, an unreadable main body, the speed check not reset, a second link, a corpse linking, the queue trusting whoever is online, a failed link or wake not undone, a stale outbox, a dying shell, a stack with no room, a refused shell reported as restored, a stale copy in the way, and no save after a link.
## Fix: the start-up deadlock: done
- **The bug:** the game could hang for good while starting, about one start in six on CI, and any player's game could too. It was recorded as an upstream deadlock of unknown shape until the CI thread dump caught one. Mods are constructed in parallel: Create, through Registrate's `addLayer`, starts initializing `RenderStateShard`, which needs its nested `OutputStateShard`; Veil, in `VeilRenderSystem`, starts initializing `OutputStateShard`, which needs its parent. If both start at once, each waits for the other for good.
- **The fix:** `RenderClassesFirstMixin` initializes the render classes on the main thread before mods are constructed, so there is nothing to race for. Nothing in them needs a GL context: the deadlocked threads had none either. A client-side mixin, so no GameTest reaches it.
- **Evidence:** the dump shows the cycle, and the fix removes it by construction. 30 data starts on 4 cores each way on a quiet machine, with a thread dump of any timeout: with the fix 29 fine and none deadlocked, without it 28 fine and 1 deadlocked on the same classes. One start each way ended in some other way, not examined. One in 30 is too few to prove the rate: the proof is the cycle being gone, and CI will show if a hang returns.

## Dev audit finished
- `DEV_AUDIT.md` has the final status of all 16 findings and the post-fix baseline. Full CI went from 7.8 to 3.5 minutes. F7 was dropped as no longer needed, and F14 is open because it needs a JDK installed.

## Tool: GameTest times
- `GameTestTimeMixin` logs each test's milliseconds and ticks, and `tools/gametest.sh` prints the five slowest. A batch lasts as long as its slowest test.
- `aDroneMinesTheRocksNearItsMinePointIntoItsChest` no longer sits out a fixed 600 ticks: it goes on when the rocks are in, then waits long enough for a drone that wrongly wanted the stone to take it. Mutation-checked. Its batch went from 35 s to 22 s.

## Tool: GameTests write no chunks
- Stack samples showed the server thread packing chunks for saving: about 10,700 deep space saves in 74 s of tests, each of 254 sections. GameTest runs now write no chunk (`GameTestChunkSaveMixin`) and end after the summary (`GameTestQuickExitMixin`), with the same exit code a stop gives.
- **First try, dropped:** keeping every chunk in memory passed locally and ran out of memory on CI's fresh world. Local runs read an old world; a fresh one generates a ring of half-made chunks round each test area, about 27,000 chunks by the third batch. Run on a fresh world before trusting a memory change: `rm -rf run/world`.
- **What it needs:** a fresh world passes 246 and 37 tests three times each at 6 GB; 4 GB stalls. CI's fast runs get 10 GB of its 16.
- **Where the checks moved:** real chunk saves, reloads and a real stop now run on every push to `main` (`-PgametestChunkSaves`) and in the restart tests, not on PRs or local runs.
- `darknessDrainsAndThrustCostsEnergy` built its box in a chunk with no ticket, and only survived an unload through the save. It forces the chunk now. Any test must hold a ticket on a chunk it needs.

## Tool: restart tests in their own CI job
- The two restart tests that took 80 s of the build job run beside it now. The same steps run on the same events.

## Tool: assets reach the running game
- `tools/client-test/quick.sh reload` (`/vrphoto reload`) runs `processResources` and reloads the resource packs, in about 15 s against about 50 s for a restart. Tested with a GeckoLib model: every cube of the probe grown fourfold showed up on the body, and restoring the file brought it back. `quick.sh` used to say assets needed a restart.
- **Still needs a restart:** mixins, registry additions, and new methods or fields. Data files need `/reload` in chat.

## Tool: CLAUDE.md is short again
- `CLAUDE.md` went from 139 KB to 23 KB, under Claude Code's advice for a file loaded into every session. The design decisions, extension points, art notes and package tree moved word for word into `docs/design/`, with an index in `CLAUDE.md` saying which file to read before touching which area. A line-by-line check found only the five old headings missing.
- Parked worktrees still edit the old `CLAUDE.md`: their notes go in the matching `docs/design/` file when they land.

## Remote control: the dust cap
- While linked, dust capacity reads the main body: the AI streams its dust through the network, so a shell reaches the same reserve, and its own storage parts neither add to it nor cut it down. Everything already read capacity through `DustData.capacity`, the HUD included, so a small synced value (`HOME_DUST_CAPACITY`, set by `Links`) is all it took. Flavour only: dust still never gives energy.
- Test: `aShellReadsTheMainBodysDustStorage`, including through a relog and back at home.

## Tool: unit tests without booting the game
- `./gradlew fastTest` runs 336 of the 369 unit tests, in 62 of 67 classes, without the FML launcher. `test` is unchanged, in `build` and on CI; five classes that need the game are excluded from `fastTest` only.

## GameTest servers end on running out of memory
- `-XX:+ExitOnOutOfMemoryError` on both GameTest runs. A server out of memory used to stay alive in full collections: one held 9 of 16 threads and 7 GB for six hours after its wrapper was stopped. Now it exits and the run fails at once. Checked with `-PgametestHeap=300m`: see the PR.

## Helper drones, part 4: steering round blocks: done
- Drones no longer fly through blocks. Each tick a drone looks only at the cells its next step enters; when one is solid, a bounded search gives it a way round, straightened into a few waypoints. A long way that does not fit one search is walked in stages, each ending closer to the target. With no way, the drone holds still, its status says "Blocked" and it looks again every 100 ticks; opening a way sets it going, with its cargo and phase intact.
- A drone hovers on a block's first free side (top, four sides, under), so a chest under a roof or the underside of a rock is reachable. A drone only counts as there with a clear line to that spot. Miners choose only rock with an open face. A drone with a block set on it leaves straight towards its target.
- Photo mode's overlay draws the detour and says "blocked".
- Nothing new is saved: the route is worked out again after a load, so a drone from an older save loads as it was.
- **Tests:** `HelperSteeringTest` (unit, 20); `HelperSteeringGameTests` (6: round a wall, no way then a way opens, a block set on a drone, a chest under a roof, solid cells and unloaded chunks, a buried rock skipped).
- **Known limits:** drones do not see Sable ships, whose blocks live in their plots; a drone is a point to the steering, so its model can graze a corner (not seen in a client); a wall much wider than a search's reach with the target right behind it counts as no way (raise `helper.searchNodes`).

### Not seen in a client yet
Drones flying a detour, and the overlay's detour lines.

## Holo Projector: the cloud readout on Earth: fixed
The `cloud` readout read the dust field without checking that there is one, and there is only one in deep space, so a projector showing it on ruined Earth threw on the server thread at every refresh, which stops the server. `everyReadoutKindReadsOnRuinedEarth` now runs every kind there.

## Holo-displays, part 1: the projector and its text: done
The block, its saved content, the readout refresh, the CC peripheral and the drawing of text; plan in `docs/HOLO_DISPLAYS_PLAN.md`, facts in `docs/design/plans.md` "Holo-displays". `HoloTextTest`, `HoloContentTest`, `ReadoutsTest`, `HoloRenderMathTest`; `HoloGameTests`; `theHoloProjectorIsAPeripheral`.

**Placeholders:** `textures/block/holo_projector_top/side/bottom.png`, `textures/holo/panel.png` (white scanlines), `textures/holo/glow.png`, the cyan and flicker constants in `HoloStyle`, the price 30/40/10/20 dust.

## Holo-displays, part 2: the readouts: done
Twelve new readout kinds on the registry from part 1: the helm, thrusters, the siphon, electrolyzer and spinner, the launch complex, the Dyson Sphere, the Spire, the Backup Core, the nearest body, the dust cloud and any tank or energy store beside the projector. `ReadoutsTest` checks the lines and that the biggest numbers still fit 48 characters; `HoloGameTests` checks finding the nearest source, moving on when it is removed, and the kinds that need no block.

## Holo-displays, part 3: the Create Display Link: done
A Display Link can write to a Holo Projector. `HoloGameTests`: `aCreateDisplayLinkDeliversText` (a Nixie Tube through a real link) and `aDirectAcceptTextKeepsOtherLines`.

## Holo-displays, part 4: CogScript: done
CogScript programs get a `holo` module that writes to projectors within 16 blocks, through a small mixin into Advanced Electricity's `ComputerOS`; the patch and how to find it again are in `docs/ADVANCED_COMPUTER_TECHNIC_PATCH.md`. Tests: `cogScriptWritesToTheProjector`, `theCogScriptMixinInstallsTheModule`, `aProgramOnItsOwnThreadReachesTheProjector` (a program on its own thread, through the `onMainCall` hop). **Not seen in a client:** no program was typed into a computer's screen.

## Holo-displays, part 5: models and the body: done
A projector can show any GeckoLib model by id or the viewer's own body, turning slowly, from CC (`setModel`, `setBody`), CogScript (`holo.model`, `holo.body`) and `/void_reclaimer holo <pos> model|body|billboard`. Seen in the client with the mining probe, the Drone body and a missing id. Text, the billboard and the fixed picture (north and east) were checked by eye in the same session; a billboard on a turning ship has not been.

**Placeholders:** the tint and strength of the cyan wash (`HoloStyle.MODEL_TINT`, `MODEL_ALPHA`, `WASH_ALPHA`).

## Holo-displays, part 6: the Dyson and Earth globes: done
`/void_reclaimer holo <pos> globe dyson|earth`, CC `setGlobe`, CogScript `holo.globe`. The globes show live progress, through `HoloGlobes.Progress` in the block's packet. Tests: `GlobeTest`, `HoloGlobesTest`, `aGlobeFollowsTheSphereAndOnlyResyncsOnAChange`.

**The test that "never finished":** it was not the test. `aGlobeFollowsTheSphereAndOnlyResyncsOnAChange` takes 484 ms and 5 ticks alone on a fresh world and passes in the full suite. The stuck JVM was a full run out of heap on a fresh world, the known ring of half-made chunks (a live histogram: 14.5 million `PalettedContainer`s, about 28,500 deep space chunks, 5.3 of the 6 GB), and a checkout with no globe code ran out the same way after 74 tests. So the suite stopped before reaching the test.

**Seen in a client:** both globes on the arena scene, with 150 satellites, 900 trusses and 7 of 16 sectors: the star, the shell and lattice, the green and ruined sectors and the captions, which moved up after the first look showed the Earth's air over them.

**Placeholders:** the globe colours in `GlobeLook`, with no `globe_*.png` textures: the sphere is plain coloured scanlines.

## Remote control: death in a shell
- A player whose shell dies around them wakes in the main body with nothing lost: no items fall, no death marker, no Backup Core charge, and the shell is left as a wreck. Test: `dyingInAShellWakesYouAtHomeAndLeavesAWreck`, mutation-checked.

## Remote control: stale shells, the outbox reader, and a link that survives singleplayer
- After a crash, a copy of a shell left from before the link removes itself, and a shell that never reached the disk is rebuilt from the player file. See "Remote control" in `docs/design/plans.md`.
- **Found in review, and worse than anything here:** singleplayer loads the player from `level.dat`, which `saveAll` does not write, so a link was only as safe as the last autosave and a crash could lose a whole shell. Every move now writes `level.dat` too. Checked in a real client with `kill -9`: the link survives with the fix, and the world comes back "In the main body" without it. No player could reach this yet.
- The review also led to: one look per session (no duplicate of a moved shell, no destroyed shell coming back, no chunks reloading every few seconds), a killed shell clearing its outbox, an old copy giving way only to a body that can be read, and a rebuild that throws no longer taking the server down.
- Tests: `LinkOutboxGameTests` (8), two restart tests that really crash, each behaviour mutation-checked.

## Remote control: wrecks
- A shell that dies leaves a wreck holding everything it carried and was built from. Right-click takes out what fits. See "Remote control" in `docs/design/plans.md`.
- Tests: `LinkWreckGameTests` (4).

## Tool: a checklist skill for new blocks
- `.claude/skills/new-block/` lists every file a real block touched, so a CC peripheral, a lang line or a loot table is not found missing by CI.

## Spire, part 4: what a pulse costs: done
- Right-click, redstone or CC `pulse()` checks the cost and starts a charge; `Start.STARTED` now means charging. The charge counts ticks at 64 RPM (`MachineMath.progressPerTick`), waits while the shaft is below `minRpm`, and ends a fallen tower's charge. When it ends the cost is taken, all or nothing, and the wave leaves.
- Cost (config group `terraform`): `catalysts` 1 from `#void_reclaimer:spire/catalysts`, `water` 8000 mB from the fluid tag `spire/water`, `slurry` 4000 mB from `spire/slurry`; two tanks of `tank` 16000 mB; `chargeTicks` 400 (20 s at 64 RPM); `minRpm` 32; `stress` 32 SU per RPM.
- Automation only puts things in; a right-click with a catalyst or a fluid container loads it by hand. Catalysts drop when the Spire breaks; the tanks are lost. The new `ModFluidTagsProvider` writes the fluid tags.
- CC: `isCharging`, `getCharge`, `getCost`, `getStock`; `pulse()` can answer `"no_catalyst"`, `"no_water"`, `"no_slurry"`, `"no_rotation"`.
- Tests: `SpireCostGameTests` (8: every part of the cost, the charge and when it pays, a fallen tower, automation, the tags through the GameTest pack, hand loading, a reload and the stress value, drops), the CC test. Mutation-checked: a charge that ignores the shaft, a charge that outlives its tower, automation that can take out, no drop, an unpaid tank, tanks that take anything and no rotation check each fail a test.

### Not seen in a client yet
The charge's sparks at the top of the tower, loading the Spire by hand.

## Spire, part 5: Acid Drizzle: done
- `earth/EarthAtmosphere` (pure) and `earth/AcidDrizzle`: once a second, a body under the open sky on ruined Earth outside a restored sector wears every section through `Wear.add`, scaled by what is left of the planet. Config `earth.acidDrizzle` (on) and `earth.acidWearPerMinute` (0.003). Smog came with part 3: it is the sky's fog.
- Client: `client/render/AcidDrizzleClient` and `AcidDropParticle`, a yellow-green falling drop (`registry/ModParticles`, `particles/acid_drop.json` over vanilla's splash sprites), thinner with strength and with the game's particle setting; sound event `acid_drizzle`, vanilla rain as a stand-in.
- Tests: `EarthAtmosphereTest`, `AcidDrizzleGameTests` (5: every section wears and none breaks, a roof, restored ground, the config, deep space). Mutation-checked: dropping the sky, config or dimension check, drizzle over restored ground and wearing only one section each fail a test.

### Placeholder assets
- The `acid_drop` particle uses vanilla's splash sprites, tinted. The `acid_drizzle` sound is vanilla rain.

### Not seen in a client yet
The drops, their density, the sound.

## Spire, part 6: the Planetary Grid: done
- `earth/PlanetaryGridItem`, component `planet_sectors`, `client/hud/PlanetaryGridLayer` and `PlanetaryGridLayout` (pure). The item keeps its own copy of the planet's map, so it reads the same from deep space.
- Replicator recipe `planetary_grid`: Tools tab, Earthfall, 10/15/5/10 dust (placeholder).
- No CC peripheral: it is an item with no block, and the Spire's `getSectors` already reads the planet from any dimension.
- Tests: `PlanetaryGridLayoutTest`, `PlanetaryGridGameTests` (2), and `RecipeDescriptionTest` for the line in the Replicator. Mutation-checked: a refresh every tick and a component that is not saved each fail a test.

### Placeholder assets
- `textures/item/planetary_grid.png`: a small drawn grid. The map itself is plain `GuiGraphics.fill`; the `gui/planetary_grid.png` row in the asset list stays future.

### Not seen in a client yet
The map's place on screen, beside the rest of the HUD at small GUI scales.

## Spire, part 3: sectors and the sky: done
- `earth/Sectors`, `earth/SectorMap` (saved, synced attachment `earth_sectors` on the Earth level), `earth/EarthRestoration` (the one writer; moves the sky era on and posts the new `SectorRestoredEvent`).
- A tower's pulse sweeps out from the tower, stays inside the sector holding the tower's centre, and marks it when it ends, so the pulse covers the whole sector exactly wherever in it the tower stands. `Sectors.reach` sets the radius; the config `spireRadius` is gone. The biome rewrite takes a square now. `tryStart` refuses with `OFF_PLANET` and `SECTOR_RESTORED`. A pulse from `start(radius, duration)`, as an old save's, names no sector: not clipped, restores nothing.
- `SkyLook.in(level)` is what the client draws: `blend(fraction)`, a straight line through ruined (0), healing (0.5), restored (1), so every sector moves the sky and thins the fog. Clouds appear halfway to healing. An era set by the debug command differs from `SkyEra.forSectors(count)`, so it shows as it is until the next restored sector.
- `/void_reclaimer sky sectors [count]`; the debug readout shows the count.
- CC: `getSector`, `getSectors`, `getRestoredCount`; `getRadius` is now the reach to the far edge; `pulse()` can answer `"off_planet"` and `"sector_restored"`.
- Tests: `SectorsTest`, `SectorMapTest`, `SkyLookBlendTest`, `SectorGameTests` (5). Mutation-checked: no clip of the wave, no clip of the biome, no check for a restored sector, no check for the planet, no restoring at the end, an era that does not follow, a sky that ignores the blend each fail a test.

### Not seen in a client yet
The in-between skies and fog.

## Spire, part 1: Bio-Nutrient Slurry: done
- `ModFluids.BIO_NUTRIENT_SLURRY` (`bio_nutrient_slurry`, tint `#6FA83A`, thick, no glow), with its bucket. Create basin recipe `create/terraform/bio_nutrient_slurry`, unheated: 250 mB Purified Water, 1 Fine Carbon Powder and 1 Ashen Slag give 250 mB of slurry, under the new toggle `bioSlurry`.
- Tests: `theBasinMixesBioNutrientSlurry` (the loaded recipe's inputs, heat and result), `theSlurryRecipeIsGatedByItsToggle` (the file's condition names the toggle), plus the recipe in `everyChainRecipeLoadsAsItsCreateType` and the walk of `CreateRecipeGameTests`. Mutation-checked: a recipe with dirt in place of slag fails the first, a recipe under another toggle fails the second.

### Placeholder assets
- `textures/item/bio_nutrient_slurry_bucket.png`: the Purified Water bucket recoloured green. The fluid uses tinted water like the others.

## Spire, part 2: the tower: done
- **The old block grew up, it was not replaced.** `terraforming_spire` keeps its id, item, recipe, block entity id and CC type, and is now the tower's controller: `SpireBlock` is a `HorizontalKineticBlock` that faces its tower, with a shaft on its back. A world with an old Spire loses nothing: the block loads facing north with no tower, keeps its pulse count, and a pulse caught mid-sweep runs out from the block itself (`pulseCentre` is absent in the old save, so it stays the block). It only stops firing until a tower stands around it.
- `SpireTower` (pure): a 5 x 5 base in front of the Spire, which sits in the middle of the near edge; the frame is the base's outer row without the Spire plus four corner pillars 9 tall, 47 blocks; the column is the 3 x 3 inside, 9 tall. Cells are (across, forward, up).
- `SpireAssembly`, like `LaunchComplex`: sneak-use (or CC `assemble()`) needs every frame cell in the new tag `#void_reclaimer:spire_frame` (by default everything in `#void_reclaimer:launch_frame`) and a free column, fills the column with invisible solid `spire_column` blocks (no item, no drop); setting down removes them. Every 20 ticks a broken frame sets the tower down and a missing column block grows back. A pulse already running finishes whatever happens to the tower.
- The pulse now sweeps out from the tower's centre; `tryStart` refuses with `NOT_ASSEMBLED`.
- `client/render/SpireTowerRenderer`: a global GeckoLib block entity renderer, drawn while assembled, seen up to 256 blocks away. A wrench does nothing to an assembled Spire: the frame is found from its facing.
- CC: `isAssembled`, `assemble`, `disassemble`, `getSpeed`; `pulse()` gained `"not_assembled"`.
- Tests: `SpireTowerTest` (3), `SpireTowerGameTests` (11: assembling, gaps and obstacles, the tag from the GameTest pack, a broken frame, breaking the Spire, sneak-use, the wrench, the client packet and save, refusing without a tower, an old save with a pulse mid-sweep), `aTowersPulseSweepsOutFromItsCentre`, `theSpireIsAPeripheralAndPulsesUnderThePlayersRules`. Mutation-checked: a frame check that takes any block, a column that does not grow back and a wrench that ignores the tower each fail a test.

### Placeholder assets
- `geo/entity/spire_tower.geo.json`, `textures/entity/spire_tower.png`, `animations/entity/spire_tower.animation.json` (empty): stacked boxes about 24 blocks tall, flat colours. Replace with `--promote-as entity/spire_tower`.
- The Spire block still wears `textures/block/terraforming_spire.png` on all faces, so its shaft face does not show.

### Not seen in a client yet
The tower model's place and height over the frame.

## Remote control and tooling, the last stretch before the move
- Merged: dying in a shell (#215), helper drones steering (#216), globes (#217), and `-XX:+ExitOnOutOfMemoryError` on GameTest servers (#218). Built and pushed, not merged: the stack listed in `HANDOFF.md`. `main` is now protected by a GitHub ruleset: pull requests only, no force pushes, no deletion.

## Known issues
- **Two towers in one sector** can each spend a full pulse cost: the second pays and restores nothing new (from the Spire work).
- **GameTests that wait for fresh chunks can run out of ticks next to other runs:** a GameTest tick does not wait, so 200 ticks can pass before chunks are ready on a loaded machine. This shows as "Didn't succeed or fail", not as a failure. The new link tests have 900 ticks; older tests still have 200.
- **A fresh world does not fit in 6 GB with ParallelGC:** it fills the heap and stalls in full collections. Local runs are not on a fresh world, so this only shows on a fresh `run/`.

- **A ship that hits crops or leaves can hang the server, from Sable itself:** issue #1603 is open, and `FragileBlockCallback` in our 2.0.6 still breaks the block from inside the physics step. It needs a block state with no cached collider, so it may be rare, and it has not been seen here. It could reach airships on Earth. The `sable-rapier-deadlock-fix` mod patches it; not tried here.

## Tool: one test server at a time
- `tools/gametest.sh` takes a machine-wide lock, so checkouts wait for each other instead of running 6 GB JVMs side by side. `tools/verify.sh` refuses a second run in one checkout, which is how two overlapping runs garbled a log and let a wrong unit test reach CI, and says when a failure was a JVM crash.

## Tool: one command before a push
- `tools/verify.sh` picks the build, GameTests, datagen and tool tests from what the branch changed, by the same rules as CI's `changes` job, one suite at a time, one line per check. `tools/verify.sh all` runs everything. The `verify` skill (`.claude/skills/verify/`) replaces Claude Code's bundled one.
- **Where the check moved:** a client, test, tool or docs branch skips GameTests before the push. CI already skipped them on such PRs, so they run on `main` after the merge.

## Tool: hot swap in your own window
- `tools/client-test/quick.sh window [world]` starts the client in a real window, joined to the world, with the debug port open. `quick.sh swap`, from any terminal or from Claude Code, then replaces changed method bodies in it in about 3 s. In the window, `./gradlew processResources` then F3+T brings in assets.

## Afterburner
- The Afterburner is a utility module for Core Mk II and up. Checked on a real client: a Mech holds 21 m/s in a burn against 14 without, and the server never corrected it. Hold sprint while thrusting for +50% top speed, up to 5 s, at 16 energy a second, so a full burn costs 80. Top speed fades back over a second after a burn, so a body isn't stopped dead. The server runs the clock and the client only says the key is held; the new `afterburner` spec on `ModuleStats` lets a datapack module do the same.
- **Decided alone:** it uses the sprint key rather than a new one, since sprint does nothing in flight, and it goes in a utility mount. A burn heats it and rest cools it, so a short burn needs a short rest; one held to the end locks it until it is cold (20 s). Two don't add up; the strongest counts. It raises only top speed, not thrust. The stats and the price (50/30/20/30 for 90 s at Expansion) are placeholders to tune.
- **Not done:** no flame or sound yet, and the icon is a placeholder.
- A burn raises how fast a body flies, not how hard it is: a crash goes by the body's own top speed (`aBurnDoesNotSoftenAHit`), so a head-on hit in a burn is worse, not softer.

## Mouse steering's maths
- `ship/AimController`, pure and not wired to the Helm yet: `Direct` (Space Engineers' rate steering, the owner's default) and `Aimed` (the nose swings to the look, with inertia) behind one interface, so both can be compared. Both give a torque for `ThrustAllocator`, limited by what the ship can stop at 20 ticks a second. `Authority.of` reads the thrusters and the inverse inertia.
- Tests: `AimControllerTest`, including a ship in free space where a request acts a tick late, so the aim is checked for overshoot across strengths from 0.2 to 400 radians per second squared.

## Toxic Air Filter
- The Toxic Air Filter is a utility module that keeps Earth's toxic air off a body completely while it has Filter Cartridges to burn from the inventory. One lasts 10 minutes in the open, and it burns only while the air reaches the body, so a roof saves it. With none left the air gets in, and the action bar says so. A new `air_filter` spec names the kinds it stops, and `#void_reclaimer:air_filters` is what it burns, so a datapack can add both.
- **Decided alone:** it fits a Drone (tier 1), at the Starship milestone like the portal. The prices (40/30/30/20 for 90 s, and 6/2/2/6 for 4 cartridges in 20 s) and the 10 minutes are placeholders to tune. The icons are placeholders.

## Airship kit, part 1: envelope and hull
- The Airship Envelope and Gondola Hull, from the Replicator at Earthfall. The envelope is one block rather than sixteen colours, and it holds Aeronautics' gas and weighs next to nothing through its tag; the hull is half weight through Sable's.
- A burner under a shell of the cloth makes a real Aeronautics balloon (`aBurnerFillsOurEnvelope`). **Not done:** no flight on a client yet, so nobody has seen one lift, or how it looks. Prices and textures are placeholders.

## Airship kit, part 2: the propeller
- The Airship Propeller, from the Replicator at Earthfall: Aeronautics' own propeller code with our numbers, 1.5 times an Andesite Propeller's push and airflow, so it follows whatever a player sets theirs to. It needs air and a turning shaft, and it is flown as theirs are, with no Helm. It has a CC peripheral.
- **Placeholder:** it borrows the Andesite Propeller's model and blades.
- It first landed with no blades on any normal client: Aeronautics' renderer draws nothing while Flywheel can, and it had no Flywheel visual. The T14 caught that. `AirshipPropellerVisual` fixes it.

## Airship kit, part 3: the Bio Engine
- A stronger Earth-only engine: twice a Chemical Thruster's push, on Purified Water at 0.6 or Bio-Nutrient Slurry at full, through the new data map `bio_engine_fuel`. It takes a shaft and a throttle as a Chemical Thruster does, and it only fires on ruined Earth. CC reads it as one.
- **Decided alone:** it is unlocked at Earthfall with a high price, since no milestone comes later yet and its fuels already need the Spire's chain. It is a thruster, so a Helm can drive it: the owner's "no Helm adapter" was about propellers and lift. Numbers and textures are placeholders.

## Fix: the 3D view cut off parts of the body
- The panel behind the body wrote depth at z 0, so anything over 50 GUI units behind the focus failed the depth test: a flat slice that grew with zoom. `AssemblyScreen` now clears depth before it draws the body, and draws the Explode button again after it. Seen in a client on the full Ship, before and after.

## A picked-up item leaves the tool's hand alone
- A tool module works only with an empty hand, and the first free slot is often the selected one, so the first item a Tractor Beam drew in landed in the hand and switched the Beam off. Found on its first use in a real client. A new item now passes over that slot while a tool is active, and takes it only when nothing else is free, so nothing is ever refused for this. The Harvester and anything else that drops items into the inventory gain the same.
- `whatABeamDrawsInLeavesTheHandEmpty` covers all three cases. The older Beam tests called `TractorBeam.draw` directly, past the check on the hand, which is how this got through.
- First uses in a real client: the Mining Laser broke rock at 8 blocks, the Tractor Beam drew items from 14, the Repair Arm mended three sections for dust and energy.

## A body's size is what's drawn
- `BodyBounds` measured a composed rig to each section's pivot plus a block, ignored turned cubes, and counted exhaust flames. It now follows `BodyPartsLayer`: each fitted section's model at its bone, cubes turned as GeckoLib turns them, and no `fx_` bones. A Ship reads 21.4 long instead of 15.4, and a Titan 61.6 instead of 67.1, which match the fit test. So lengths a second in `/vrphoto handling` change, and views that fit a body sit a little further back from a Ship. Test: `BodyBoundsTest`.
- `docs/design/hit-boxes.md` and `plans.md` now hold the old PC's notes for later: merging the Ship's tiny boxes if collision costs too much, the Titan hull's boxes for separation, and the crash order for main-body wrecks.

## Bodies crash
- A body flying into something loses the speed that went into it, whatever stopped it, and the client says how much (`BodyCrashPayload`). The server takes that up to 1.5 times top speed. Under 5 blocks a second nothing happens. Above it the body is hurt, growing with the square of the speed over 5, and a head-on hit at top speed destroys it and leaves a wreck, as the owner chose. It uses vanilla's `flyIntoWall` damage.
- A big body also breaks the world's blocks it hit, weakest first, by speed and the square root of its mass, up to 32 a hit. A Ship at top speed breaks iron blocks and not obsidian. Blocks drop as usual. The `void_reclaimer:crash_proof` tag keeps a block out of it, and `BodyCrashEvent` lets a part soften a hit.
- **Decided alone:** a small body breaks nothing, as the page only asked about big ones. A ship's blocks aren't broken here: they go with ship crashes, because removing a block with a constraint can hang the server. Rock is in the `crash_proof` tag, because breaking it needs a drill (`CLAUDE.md` core design 6), and so are portal frames, Spire columns and launch pads. The owner may want rams to shatter rock: that is one tag line.
- From the T14's review: a crash waits for the end of the client's tick, so the move that reached the wall gets to the server first; a fast body broke nothing without that. A winch pulling a long body into its anchor doesn't count, a cobweb or soul sand isn't a crash, and a free fall that vanilla charges for isn't charged twice. A body that can barely move goes by the safe speed, so it isn't destroyed at 6 blocks a second.

## Bodies and ships push each other
- A big body that runs into a ship shoves it: the client says what speed the body lost, the server finds the ship by its own boxes, and it passes the speed on as a hit that doesn't bounce, so a ship is never thrown faster than the body that hit it. Holding thrust against a hull keeps pushing, like a tug. A ship that moves into a still big body shoves it out of the way, up to 5 blocks a second: faster than that it still goes through, and a parked shell isn't moved at all. `ShipPushedEvent` lets an addon stop a push.
- A body stopped by a moving ship keeps the hull's speed along the contact, so what it lost is the speed the two closed at, for the push and for the crash alike. Holding thrust against a hull presses at thrust level and tugs it, instead of the body stopping dead at each touch and hitting harder each time. The T14 caught that one on a client, along with a shove that gave up for good.
- The client's own reading of a hull's speed is noisy, because its poses are smoothed: the T14 saw it read 0.0037 for a hull doing 0.47, which threw a ship and hurt a Titan. So the client now says how fast the body was going that way, and the server takes off the hull's real speed at the contact, for the push and the crash. The client's reading only costs a small stutter in the body's own speed.
- **Decided alone:** one unit of body mass counts for 10 of a ship's (`bodyPushMass`), so a Titan of about 70 is a ship of 700, and 0 turns pushing off. A ship that hits a body moves on as it was: nothing pushes back on a ship. Small bodies are Sable's own collision, as they were.
- A body against a hull keeps the hull's speed as measured over the last five ticks (`body/ShipMotion`), since one tick's change on a client is noisy, and a body that took it at its word dropped off the hull in pulses.

## Debug tool: body remove takes modules too
- `/void_reclaimer body remove <player> <socket>` has existed since Phase 5b but was on no list. It now tab-completes sockets and can take one module off (`<kind> <index>`), and it is in the debug tools list. Test: `theRemoveCommandTakesOffASectionOrOneModule`.
- `docs/design/plans.md` holds the owner's answers from the build plans page.
- `docs/debug-commands.md` lists every debug command, photo key, test scene and script, read from the real command tree. Before this, `dust locate`, `asteroid locate`, `core charge`, `link wake`, `link force`, `sky sectors` and all of `holo` were on no list a session reads. `DebugCommandsListedTest` fails if a new one is missing.

## A small body model beside the Body tab
- The owner asked for a smaller 3D model alongside the full-screen editor. There is no room inside the panel, so it stands in the margin beside it, and only when that margin is at least 96 GUI pixels wide: seen at smaller GUI scales and hidden otherwise (`SidePreview`). Drag to turn it and scroll to zoom, as in the editor, whose drawing it shares (`BodyStage`). Tests: `SidePreviewTest`. Seen in a client at both sizes.

## Colour for whole-model bodies
- Only the composed Ship painted its casing and accent, while the Drone, Mech, Shuttle and Titan showed the same buttons and ignored them. The owner's choice: those four take one colour over the whole model (`Cosmetics.tint`, white is none, saved, older saves read as none). The Body tab shows a Colour row for them, with the casing chip and per-section paint hidden, because neither does anything there. Materials need a mask per body: art, for later.

## Fix: text that ran off its panel
- "Over the mass budget: slower and hungrier." was cut off at the panel's edge, and the Trail row leaves no room for a second line. It now reads "Too heavy: slower, hungrier". The mass line above it is already red.
- A locked recipe's hint ran across the queue and off the screen. It now wraps to two lines in its row, and in full in the box under the list.

## Docs: the calls page answers
- `docs/design/plans.md` now holds the owner's answers on the Titan's tool mounts, the Titan shell, hit boxes, the Titan Core Kit and the Drone.

## The chair stays turned for a client that arrives late: done
- Found in the first real-client crossing: a pilot who came through a portal seated had the back of the chair filling the screen, until they stood up and sat down again. The turn was a one-off animation sent when the pilot sat, which a client not yet holding that Helm never got. The same held for a relog in the chair.
- The Helm now sends whether the chair is turned with its block entity data, and the animation follows that. Nothing is added to the save: the turn is worked out from who sits there, every tick.
- **Tests:** `theChairsTurnGoesOutWithTheHelm`, fault-checked. **Seen in a client:** a seated Drone through the gate and back, and a relog in the chair: a clear view each time.

## CI runs on main, not on pull requests
- The owner's rule: a PR merges once `tools/verify.sh` passes, with no wait. CI runs the full set after the merge, on a clean machine with real saves. `tools/land.sh` merges at once. The `changes` job and the draft and partial runs have gone with the pull request trigger. `gh workflow run build.yml --ref <branch>` still runs it by hand on a risky branch.

## CI: GameTests run once
- The owner chose this on the calls page. 12 of 306 GameTest jobs hung before #180 and 0 of 130 since, so a hang now fails the run, after a thread dump (`tools/timed.sh`), rather than running again.

## Restart tests side by side on CI
- The five restart tests in `build.yml` each run on their own machine, so one no longer waits for the others. They took 4m24 in a row, the longest job of a pull request. Coverage is the same. A failure in one does not cancel the rest.

## CI: `runData` runs once
- The retry loop round `runData` is gone: `RenderClassesFirstMixin` ended the deadlock it was there for, with 20 of 118 `main` runs failed or hung before it and 0 of 30 after. CI keeps the 5-minute `timeout` and the thread dump, so a hang now fails the build with its classes in the log, and a re-run no longer hides it (rule 8).

## Test: every core can be bought in a smaller body
- Dust is paid in full when a job starts, so a body can only buy what it can hold. `everyCoreCanBeBoughtInASmallerBody` checks each size class's core against the biggest smaller body: the Titan's core section costs 1,200 and a smaller body holds 1,400.
- **Known issue:** the Titan Core Kit costs 1,650, so it can't be bought until you own a Titan, while its three parts bought one at a time cost 1,840. The test covers single parts; it can cover kits once the price is decided.

## Design: the level of danger
- The owner replaced "no hazards except time" with environmental danger on 2026-11-01: `docs/design/plans.md`, "Danger". Docs only; nothing is built.
- This answers two entries under "Ideas for the owner", what can destroy a shell and hazards, and the open hazards question under "Decisions pending".

## Wake in a shell from the death screen
- The death screen has a card for each of your shells beside the spawn and the charged Backup Cores, as the owner chose. A shell card respawns you at the free spawn in a new Drone and links you to the shell at once, so that Drone is the body you come back to. If the link fails you stay in the Drone and are told why. Test: `aPlayerWakesInTheShellTheyChose`.
- Cards that don't fit the screen are left out: at GUI scale 3 that is about four. On a narrow window the Respawn and Title Screen buttons move right of the cards.
- **Known issues:** a card can offer a shell whose copy on disk turned out old after a crash; picking it says so and leaves you in the Drone. A marker whose wreck goes while its owner is offline stays, which only a dedicated server can reach.

## The debris belt around Earth
- A band of rocks over Earth from y 180 up, thinning with each sector restored and gone on a healed planet. A body now comes out of the portal on the far side of the planet at y 300, as the owner chose, and fights its way down, with a message telling it to keep its thrusters powered, since fall damage applies without power, and that the way back is the gate in the middle. Ships and items still arrive at the gate.
- **Decided alone:** it isn't weather, because it is always there, so it is its own small class on the same rocks. A Drone's safe descent is its own hover: there is no landing module yet.

## Debug tool: a body's handling in numbers
- `/vrphoto handling [all]` prints a body's mass, top speed, lengths a second, acceleration, braking, time to top speed and stopping distance, for yours or every built-in body (`debug/HandlingReadout`). From the flight research. It is a client command, not `/void_reclaimer debug handling` as first named, because a body's length is only known to the model. Test: `HandlingReadoutTest`.
- Fixed the Shuttle's comment in `BuiltinBodies`, which said scale 3.

## A debug command to set a ship moving
- `debug shipspeed <x> <y> <z>` sets the speed of the ship nearest you, in blocks a second along the world's axes, to try a ship in motion with nothing on it to drive it. `0 0 0` stops it. It would have saved a throwaway class in the review of bodies pushing ships.

## The owner settled the pending decisions (2026-11-01)
- All 43 items under "Decisions pending" were answered on one page: https://claude.ai/artifact/5vvSYR3vyTo3S6q7fHUbXn. Every default stands except three, all built: a ship's hull is a roof, Leave Shell takes two presses, toxic air wears a body and cannot kill. The next fold can empty that section of what came before this date.
- A list of decisions goes on a page like that from now on, with multiple-choice examples on each item (the owner's preference). The module options are on one too: https://claude.ai/artifact/PXMVuZsNbJqhSc9pRAHA83.

## Deflector
- The Deflector is a utility module for a Mech or larger, on Core Mk II and up. A debris rock that reaches the body costs 6 energy instead of health, with a spark and a clang, until there isn't enough energy to pay for the next one. A new `deflector` spec on `ModuleStats` lets a datapack module do the same.
- **Decided alone:** it only stops rocks. It is called from `DebrisRock` rather than a `BodyCrashEvent` listener, because that event can't tell a rock from a crash. The cost and the price (60/40/30/40 for 120 s at Expansion) are placeholders to tune, and the icon is a placeholder.

## Docs: the Danger and ideas page answers
- `docs/design/plans.md` now holds the owner's answers on the body wreck, crashes, toxic air, storms, landing without a module, Titan tool mounts, Shuttle and Titan shells, the Titan hit box and braking. Nothing is built.

## A full basic Drone flies at full speed
- The Drone Hull's mass budget goes from 1.6 to 2.2. A Drone with every basic part weighed 2.1, which cut its top speed from 10 to 7.6 m/s. The owner chose this on the calls page. Test: `aBasicBodyFitsItsMassBudget`.

## Fix: a Drone's parts come off its model
- All six removable Drone sections changed nothing on the model, which was one piece. A placeholder split of the Mining Probe now gives them parts: the side pods and rear nozzles for the rotors, the top plate and antennas for the dome, and the arms for the claw. The owner chose this on the build plans page, with new art later. A starter Drone looks the same, because it has every section.

## Helper drones keep out of big bodies
- A drone looks for big bodies every 10 ticks and counts their boxes as solid, so a body parked across its route is flown round like a wall, and a body parked on its target leaves it waiting. Test: `aDroneKeepsOutOfABigBody`.

## Dust Compressor
- Three utility modules that hold more of every dust kind with no inventory rows: Mk I +600, Mk II +1200, Mk III +2400. A Ship with its storage mounts full holds 1400, so with a Mk I it can now pay a Titan Core Kit's 1650 metallic.
- **Defaults chosen (safest, reversible):** the owner gave the +600. The higher tiers double it, each needs the matching core (Mk II, III, IV), and they unlock at Expansion, the Starship milestone and the Titan's unlock. Prices (60/60/40/40, 140/140/90/90, 320/320/200/200) and masses are placeholders. The bonus for one chosen kind is its own PR, because a body's dust capacity is one number for every kind today.
- Placeholder art: `textures/item/dust_compressor_mk1.png` to `mk3.png`. There are no module models, so they don't show on a body yet.

## Per-axis dampening
- With the dampener on, a held thrust key now also brakes whatever drift is off the thrust's direction, at the dampener's rate, and leaves the axis being thrust along to the thrust. Velocity follows the nose through a turn, as in Space Engineers. With no key held it brakes everything, as before; with the dampener off or no power nothing changes.
- A pair of keys counts as one direction, the diagonal between them, so there is no view frame in the rule: `FlightPhysics.trimDrift` works from the thrust alone. On ruined Earth a fall counts as drift while a key is held.
- Tests: six in `FlightPhysicsTest`, `aHeldKeyBrakesTheDriftOffTheNose` in `FlightGameTests`.

## Fracturing asteroids
- 48 blocks drilled within a 32-block cube split the rock: a slab of up to 48 blocks comes away as a real ship and drifts straight out at 1 to 3 blocks a second, with a crack of sound. At most 12 loose pieces are loaded at once, so ships stay few, and past that rocks stop splitting. The count is lost on a restart, which only means a rock holds out a little longer. Numbers are in config.
- From the T14's review: the first version cut a ball around the hole and pushed it into the rock, so a piece from a pit stayed wedged. It now cuts a slab that has a clear way out, and the test checks that it leaves. If there is no way out the count stands. `RockFractureEvent` lets an addon stop it. The Harvester doesn't count: it takes blocks whole.

## GameTest runs start clean of entities
- `tools/gametest.sh` removes the world's entities and forced chunks before a run, so a wreck or shell left by a failed run can't decide the next one. That was behind the `respawnAtChosenCoreSpendsACharge` flake (#342) and a test that looked slow and was really stopping behind its own leftovers. Blocks stay, and a restart test's second half keeps everything.

## GameTests let go of chunks between batches
- Every forced test area kept about 625 half-made chunks in memory for the whole run, and the remote control tests took a fresh world past 10 GB (66,000 chunks, about 17 million sections). `GameTestBatchChunkMixin` releases all forced chunks as each batch starts, when every test before it has finished. An earlier try made things worse because each unloading chunk was written and the data filled the heap. So no test run writes half-made chunks now (`GameTestChunkSaveMixin`): no test touches them and the generator makes them again the same way. Restart tests keep their chunks. `main`'s GameTests now get the 10 GB heap too (they were overriding it).
- It also ends forced chunks carrying over between local runs, an entry under "Ideas for the owner".

## Gyro Stabiliser
- A utility module, tier 3, Ship and up, at Starship. It adds 0.2 to a body's turn rate with no thrust lost, and the wear of the section holding it fades that: a Ship goes from 45 to about 75 degrees a second, a Shuttle from 123 to about 176, and a Titan from 15 to about 27. Any module can carry a `stabiliser` spec.
- **Decided alone:** the size of the bonus and the price are first guesses, and the icon is a placeholder.

## Reaction Wheel Gyroscope
- The spike is done: `RigidBodyHandle.applyTorqueImpulse` turns a ship with no push, and it works in the ship's own frame, unlike the velocities Sable reports. The Gyroscope is now a block as well as a material. A Helm tells it the turn it wants, and it turns the ship on any axis for Forge Energy, wherever it sits, so a ship with no thrusters at all can steer. Off-centre thrust stays as it was: a Gyroscope adds to it, and the Helm counts it in its authority. It has a CC peripheral.
- It gives a turn rate, not a torque: 12 degrees per second squared on a very light ship, half that at 1,000 mass (`gyroTurn`, `gyroTurnMass`), out of the ship's own inertia, so one feels alike whatever the ship's shape, and a big ship wants several. A fixed torque flung a small ship about and did nothing to a big one.
- It keeps enough energy to stop what it started, because nothing else slows a ship in space, and it will always brake. The reserve goes by all the energy on the ship at one wheel's rate, since stopping costs the same however many wheels share it, and below it a wheel does nothing but brake: the T14's probe found a turn across the spin and an uneven pair of wheels both spending it. The Helm runs a wheel directly, so it never acts on last tick's order. A held turn key at the Helm now stops speeding up at 90 degrees a second (`helmKeyRate`), as the mouse already did. That goes for thrusters too.
- **Decided alone:** 20 FE/t from an 8,000 FE buffer, 20 seconds of turning. All first guesses in config. Only a Helm drives it, so no redstone control. The block texture is a placeholder.

## Handoff for the new PC
- `HANDOFF.md` now describes this PC and where the stack stands. A run on `main` is no longer cancelled by the next merge, so each merge gets its answer.

## The Mech's dust sensors sit on its head, small
- The owner's choice: both sensors move from the shoulders to the top of the head at half size, and turn with it. A body rig's mount can now say `scale` (`BodyRigSpec.Mount`, default 1), for art and for datapacks. A second sensor still does nothing until a module gives that mount a purpose.

## Helm speed cap: a taper and a held key
- A key's push now fades out over the last few blocks a second under the cap, so a ship eases up to it rather than hitting it, and `aHeldKeyStopsAtTheSpeedCap` holds the throttle down against it. The cap tests restore the config after their batch, so one that fails can't leave every later ship in the run capped at 1.

## Debug tool: what the Helm's steering is doing
- `/void_reclaimer debug helm [player]` (`debug/HelmTrace`, pure) prints the last two seconds of steering: the mouse, the wanted turn, the real spin, the thrusters' authority and the lag from asking to turning. Suggested by the Helm review, asked for by the owner. It settles whether mouse packets stutter and whether thrusters lag more than the controller assumes. Tests: `HelmTraceTest`, `theHelmDebugReadoutSaysWhatHappened`.

## Fix: the Helm's pitch and roll keys were reversed
- `ThrustAllocator` asked for the opposite torque on two axes, so arrow up lowered the nose and Q and E were swapped; yaw was right. The test accepted either direction. The HUD's coverage and spin readout carried the same flip, and both are fixed. Tests name the jets that must open, `pitchAndRollOpenTheJetsThatTurnTheShipThatWay` and `theHudSaysTheTurnsTheShipCanReallyMake`.

## Helm ships have a speed cap
- 100 blocks a second by default, in config (`ship.helmSpeedCap`). At the cap the keys stop adding speed and can still steer, and a ship over it is held down by its own thrusters, dampener on or off (`ThrustAllocator.underCap`, `overCap`). A ship on redstone has no cap, and a ship with no thrusters to slow it stays over it. Test: `aHelmHoldsItsShipToTheSpeedCap`.

## Helm steering: the mouse turns the ship
- The owner's choice: direct mouse steering by default, with the aim-style controller as a second mode to compare. `ship/AimController` (pure) turns the pilot's keys, mouse and look into a torque. The client sends raw mouse movement (`PilotMouse`). In direct steering the mouse no longer turns the view, which follows the nose every frame (`ShipCamera`); Free Look (Left Alt, held) gives it back, and at the Helm that key does not open the module wheel. A new key, unbound by default, switches modes.
- Keys beat the steering on their axis. The steering also stops a spin, so it replaces the RCS hold's torque. Force and turn go through the allocator together, so a ship that steers with its main engines still turns under full thrust. One empty Helm tick repeats the last mouse movement, because client and server ticks do not line up.

## Helper drones, part 5: the battery: done
- Drones carry a small battery. Flying, digging and gathering spend it; sunlight and a Station Core within 32 blocks fill it. Below 10% a drone's speed and work fade smoothly, down to a quarter at empty. It never stops: a flat drone in the dark crawls on, because time is the only hazard.
- The numbers keep the open sky close to the old behaviour. Flying costs 1 a tick and deep space's sun gives 0.8, so a drone flying non-stop in the open takes about 10 minutes to run low and then settles at about 80% speed. In the dark, a full battery lasts about 2 minutes of flight.
- Right-click and photo mode's overlay show the battery; so does the item's tooltip. Taking a drone back keeps its charge. A full drone's item has no battery component, so full drones stack.
- A drone saved before this loads full and works; its whole-number dig count still reads.
- `HelperChargeEvent` lets an addon add a way to charge. The Station Core's peripheral gains `getDronesCharging()`.
- A drone reads the same sun as a body (`EnergyTicker.sunExposure`), so a ship's hull shades it too, and so does anything high above it: sky light falls straight down the whole column.
- **Tests:** `HelperBatteryTest` (unit, 8); `HelperBatteryGameTests` (8: flat and full speed, flight spends and sun fills, dark then a Core, a flat miner, an old save, the item, the event, the status line); `aFlatCollectorGathersSlowly`; the drone under a hull in `aShipsHullShadesABodyFromTheSun` (Aeronautics suite); the peripheral's method list. Each was fault-checked and fails with its own message.
- **Known limits:** a drone does not go to a Core by itself, it only charges in range; the range is measured to the Core, not the station's hull; a Core is checked on the station list, which refreshes once a second.
- **Seen in a client:** the overlay's battery, the item's tooltip, and a flat drone crawling and carrying on. The `drones` test scene sits under something between y 700 and 1400 (sky light 0 there, 15 a few chunks away), so its drones get no sun and show what a dark base does.

## Blocks stop a big body, as pure logic
- `BodyBoxes.resolve(body, blocks, velocity)` returns the part of a move a body can have among blocks, and flight does not call it yet. The body slides along what it hits, and the move is never longer than asked. With nothing in the way it returns the same velocity, so free flight isn't rounded.
- A box that starts a tick inside something can go no deeper into anything than it started. That's per box, so a body too big for a tunnel can still go along it. `BodyBoxesResolveTest` covers this, the joins of a wall, a thin block, a stop 29,999,000 blocks out and a Titan at a wall.
- Known limits: a body with buried boxes thin on all three axes can stick, and until the heading step, turning into a wall gives a box that much room (`docs/design/hit-boxes.md`).

## Big bodies stop at other bodies
- Step 5 of `docs/design/hit-boxes.md`. A big body now hits other players' bodies and shells, a big one by its own boxes and anything smaller by its vanilla box. `BodyCollisionEvent` fires when a body's move is cut short, which crash damage will use. Bodies pushing ships and helper drones steering round big bodies are still to come. Test: `aBigBodyStopsAtOtherBodies`.
- From the T14's review: another body is found by how far the longest chassis reaches, then judged by its real boxes, because a Shuttle used to fly 30 blocks into a Titan's saucer before its vanilla box was in range (`aShuttleStopsAtATitansNoseFarFromItsVanillaBox`). A Drone or Mech now stops at a big body too (`aDroneStopsAtATitansNose`): the design says bodies hit other bodies, and this was the safest reading while the owner was away. One crash is one `BodyCollisionEvent` with the whole speed lost, not two halves over two ticks, which crash damage needs. Ship blocks far from every box are dropped before the box tests, and a ship's scale is read.
- **Known issues:** a moving ship still passes through a body until it meets the body's vanilla box, since the check runs only when the body itself moves. That goes with bodies pushing ships. Pushes under about 3e-4 blocks are dropped by `Entity.move`, and a big body with no thrusters has its pushes rolled back by the speed check until step 8.

## Hit box data
- `Socket.boxes` is optional data: a list of `at` and `size` at scale 1, so a section that comes off takes its boxes with it. The Ship has 29, the Titan 19 and the Shuttle 14, and the Drone and Mech stay their vanilla box.
- `body/BodyBoxes` is pure: where a body's boxes are for its feet, yaw, pitch and scale, a common copy of the model's turn (a test keeps the two the same), and a box-against-box test that gives the shortest way out. Nothing reads any of it yet, so nothing changes in play.

## Boxes match the model
- `BodyBoxFitTest` reads the boxes from the chassis and the model from its `.geo.json`, placed as GeckoLib draws it, turned cubes included. Every box sits on its own section, every cube is near a box, and the boxes have the model's outline. New art or a moved box fails it. It covers all three big bodies. The Ship is read part by part, as `BodyPartsLayer` draws it, because `BodyBounds` stops at each section's pivot and reads it 6 blocks short.

## Big bodies stop at walls
- Step 3 of `docs/design/hit-boxes.md`: flight now uses a big body's hit boxes against blocks (`body/BoxCollision`, `BodyBoxes.resolve`), so a Ship, Shuttle or Titan stops where its model meets a wall and slides along it. Small bodies keep their vanilla box. Ships and other bodies don't collide yet. The overlay shows how many blocks the last check read and how long it took. Test: `aBigBodyStopsAtAWallItsVanillaBoxWouldMiss`.
- **Known issue until steps 6 and 7:** the view turns a big body at once, so turning can still swing its nose into rock.

## Hit boxes: the server hears a body's heading
- The flying client sends where a big body points while it lags its view, and a last word when it catches up (`BodyHeadingPayload`). The server holds that to 1.5 times the body's rate, with no more than 20 ticks counted, and syncs it to everyone but the flyer (`ModAttachments.BODY_HEARD`), so other clients draw it, other bodies stop at it and the box overlay shows it. Test: `theServerHoldsAHeardHeadingToTheBodysRate`.
- The server looks at a big body's boxes every 10 ticks: 0.5 blocks or more into something for 2 seconds sends it back to where it was last clear (`aBodyHeldDeepInAWallGoesBack`), and a body that has never been clear there is left alone, so a chassis fitted in a tunnel isn't punished. Creative bodies are exempt, as from the speed check. The speed check now allows for a turn's pushes, so a thrusterless body turning off a wall is not rolled back.
- From the T14's review: the first word of a turn starts from where the body pointed, not the view, which has already moved by then. That had a quick flick pull a Titan back from a wall it never touched. The client repeats itself once a second while lagging, ships don't count in the overlap check because one can move into a body by itself, and only one step counts per tick.
- **Known issues:** a block placed inside your own boxes, by the Nanite Swarm or a falling Earthfall rock, can cost one pull-back of up to two seconds of flight. Other players see a turning body step at 20 Hz, with no smoothing.

## A body's heading and the turn test, as pure logic
- `BodyHeading` steps toward the view at `turnRate / mass × 2400` degrees a second, held between 6 and 120, and eases in over the last few degrees. A basic Ship turns at 64, a Shuttle at 62 and a Titan at 24. The Drone and Mech follow the view exactly. Flight and the renderer don't use it yet.
- `BodyBoxes.turnPush` and `BodyHeading.turn` decide whether a turn fits: no push, a push of up to 0.25 blocks a tick, part of the turn, or none. A body already in something can turn out of it, and can't turn deeper. `BodyHeadingTest` covers these, a wedged body, a corner, the seam at 180 degrees and random turns.
- The numbers are a starting guess for the owner to feel. Known limit: a turn starts at full rate, with no spin-up.

## Docs: the plan for big-body hit boxes
- `docs/design/hit-boxes.md` holds the old PC's research: where collision runs, how Sable collides entities, the box lists for each body, and the PR order. Nothing is built.

## Big bodies stop at ships
- Step 4 of `docs/design/hit-boxes.md`. A big body now hits ships as well as blocks, level or turned: each body box is carried into the ship's own coordinates to find its blocks, and each comes back as a box turned with the ship (`BoxCollision.ships`). The ship doesn't move yet when hit. Test: `aBigBodyStopsAtAShip`.

## Spike: the client can read a turned ship
- The riskiest part of the hit box plan works: the client finds a ship through Sable's public API and reads its blocks through its pose, level or tilted, at about 0.2 µs a point. The results are in `docs/design/hit-boxes.md`, and the code was thrown away as planned.
- **Known issue:** `/vrphoto handling` reads a Ship as 15.4 long when it is about 21, because `BodyBounds` measures a composed rig to each section's pivot.

## Big bodies turn with weight
- Steps 6 and 7 of `docs/design/hit-boxes.md`. The view turns at once and a Ship, Shuttle or Titan follows as fast as its parts and mass let it (`body/BodyTurning`), thrust goes where the nose points, and a turn into something pushes the body away, then stops. The model and cockpit follow the heading, and a small marker on the HUD shows where the nose is while it catches up. The numbers are a first guess, in the `bodyTurning` config: half a turn takes a Ship about 2.8 s and a Titan about 7.4 s. Test: `aBigBodyTurnsWithWeightAndThrustFollowsTheNose`.
- Half turns are the owner's numbers: Shuttle 1.5 s, Ship 4 s, Titan 12 s, and a heavier load takes longer. `theBuiltInBodiesTakeTheOwnersTimeToTurn` holds them to that; the easing at the end of a turn adds a little more. `/vrphoto handling` shows degrees a second and the time for a half turn.
- From the T14's review: a body moved more than 16 blocks in a tick starts again at its view, and screens that pose a body draw it as they say, not at its heading.
- **Known issues:** the heading lives on the client that flies, so other players and the overlay see the view until step 8. A Helm pilot's ship is unchanged. The model turns about its feet while the cockpit camera starts at the eyes, so at steep pitch the camera leaves the cockpit, about 13 blocks on a Titan at 60 degrees; the view did this before heading too.

## Debug tool: see a big body's hit boxes
- Photo mode's overlay (O, `/vrphoto overlay true`) now draws each big body's boxes, green when free and red inside a block, with a line for where it points, and says how many touch in a shot's text. Step 2 of `docs/design/hit-boxes.md`. Nothing stops a player yet, and it doesn't see ships yet. Tests: `theBoxOverlayShowsABigBodyAndWhatItTouches`, `aBoxHasItsEightCornersWhereItsSidesAre`.

## Holo-displays, part 7: the ship miniature: done
`/void_reclaimer holo <pos> ship`, CC `setShip`, CogScript `holo.ship`. Tests: `HoloMeshTest`, `HoloShipsTest`, `aShipMiniatureIsSavedAndTheLastWriterWins`, and the mode in `theHoloProjectorIsAPeripheral` and `cogScriptWritesToTheProjector`.

**Seen in a client:** a projector next to the `station` test scene showed the ship turning in cyan, 47 blocks as 488 vertices, with the core standing on its deck, and looked at every 2 seconds without meshing again. That look is what found the only bug here: a first check that overflowed a `long` and never ran, which no test on the server could catch. **Not seen:** a ship that changes while it is shown, a ship in flight, a ship over 4096 blocks, a projector standing on the ship it shows.

## Holo-displays, part 8: the map: done
All faults caught: `holo.map`, `setMap`, re-sending an unchanged picture and the picture going into the save, in GameTests; 7 more in unit tests.

`/void_reclaimer holo <pos> map`, CC `setMap`, CogScript `holo.map`. With this every part of the plan is built. Tests: `HoloMapImageTest`, `HoloMapsTest`, `aMapShowsTheBlocksAroundItAndOnlyResyncsOnAChange`, `theMapGoesWithTheBlocksUpdateNotItsSave`, and the mode in `theHoloProjectorIsAPeripheral` and `cogScriptWritesToTheProjector`.

**Seen in a client:** a map of the arena scene: north up, east right, a red bar in the right corner, and one white dot and two cyan ones for the player and the two Remote Shells there. **Not seen:** the dust tint in a real cloud, a ship's amber dot, a map on a ship, more than 16 maps at once, a map on ruined Earth.

**Placeholders:** the dot colours and size, the plain map colours with no cyan wash.

## Hull Plating
- Hull Plating Mk I to III are utility modules: +2, +6 and +20 hearts at 0.5, 2 and 6 mass, at tiers 1, 3 and 4, so a Drone can wear a Mk I. A new `plating` spec on `ModuleStats` carries the health, so a datapack module can do the same, and it fades with the wear of the section holding it.
- **Decided alone:** three tiers, like the Dust Compressor, because one number can't suit a Drone and a Titan. The stats and prices are placeholders to tune: 40/20/10/0 for 60 s at Diversified, 120/60/30/20 for 150 s at Starship, 300/160/80/60 for 300 s at Titan unlock.
- **Known issue:** plating does not soften a crash, because `BodyCrash` takes a share of max health, so more health means a bigger hit by the same share. It only helps against flat damage.
- **Not done:** bulking the body up on its model. Item icons are placeholders.

## A ship's hull keeps the drizzle off
- The owner's answer on the decisions page. Acid Drizzle now looks straight up as well as at the heightmap, because a ship's blocks are in its plot and no heightmap sees them. Toxic air stays non-lethal, also the owner's answer: it wears a body's parts and never takes health, as Acid Drizzle does today. Test: `aShipsHullKeepsTheDrizzleOff`.

## Ion Drive
- A thruster module for the Ship, Shuttle and Titan, plain data: 0.02 thrust and 32 blocks a second. A body goes as fast as its best thruster, so one among stronger engines lifts their top speed to what the size class allows, 40 blocks a second on a Ship against 30 on Mk I engines, and the drive adds almost no push. The numbers, price and icon are first guesses.

## The Ion Shield Upgrade, for Relays and Seats
- An item used on a Relay or an Uplink Seat, at Expansion. A link from a shielded seat through nothing but shielded relays doesn't feel an ion storm; one relay without on the chain lets the storm in, as the owner chose. The block keeps the item and drops it when it breaks, the readout and CC say so (`isShielded`), and the relay list keeps it for relays that aren't loaded. Any item in `#void_reclaimer:ion_shield_upgrades` works.
- **Decided alone:** the best chain wins, so a storm thins a bare chain and the shielded one, if there is one, carries on at full strength. A seat tells the link once a second, and one that has unloaded stays as it last said. An Uplink Module's seat counts as bare: it is on a body, and the body module does that job. The price is a placeholder, and so is the icon.

## Ion Shielding, the body module
- A utility module, tier 2, at Expansion, when ion storms begin: on the body at the far end of a link it keeps the storm off the signal, so a weak link holds and the signal reads as under a clear sky. A broken section stops it. The Relay and Seat upgrade is the next PR. Any datapack module can carry an `ion_shield` spec, with a `share` of the loss it stops.
- **Decided alone:** it covers a link in use, the one the once-a-second check reads. A seat picking a parked shell in a storm reads it unshielded, because the list can't see what is fitted to a shell that isn't loaded, so a weak shell can be refused and still hold once linked. It keeps the link up and leaves sensors and the HUD to the storm. The price is a placeholder, and so is the icon.

## The Replicator shows what a recipe takes
- The box under the recipe list shows each item a recipe takes and how many you hold, red when short, and Replicate stays off until you have them. JEI shows them too. Test: `heldCountsEverySlot`.
- From the old PC's review: the Output label shows `+N` when a cancel pushes the output past its nine slots, and `link census` counts queued items and the output, so a queue doesn't read as items vanishing.

## Replicator recipes can take items
- A recipe's optional `inputs` are taken from the inventory when the job is queued, with the dust, by item or tag. A job saves the exact items it took (`ReplicatorJob.items`), so a cancel gives back the same ones, wear and names included, and what doesn't fit waits in the output. Nothing is taken unless the whole recipe can be paid (`RecipeInputs`). Jobs saved before this load with no items.
- The screen and JEI don't show inputs yet, and no built-in recipe uses them. Tests: `RecipeInputsTest`, `aRecipeTakesItemsAndACancelGivesTheSameOnesBack`.
- From the old PC's review: an unreadable item no longer wipes the queue. `ModCodecs.eachOnItsOwn` (moved from `LinkState`) keeps every job and output item it can read, and logs the rest. `tools/verify.sh` now fails on stale `src/generated` rather than printing a note, because that would turn `main` red. A blueprint never takes items.

## A JEI category for fan freezing
- JEI now lists `void_reclaimer:freezing` recipes, with the input, an arrow, the results and how it is done, so a datapack's freezing recipes show up too. The Encased Fan and the Powder Snow Bucket are its catalysts, so a lookup on either finds it.

## Key directions pinned
- `KeyRotationTest` works out which way each rotation key really moves a ship, for all four Helm facings: the jets a key opens give a torque, the torque a spin, and the spin moves the nose or the right wing. It takes no sign from the code it checks, so the reversed pitch and roll keys cannot come back. One test covers the allocator alone, another the steering the Helm uses.

## Tools: landing checks the commit being merged
- Right after a push GitHub's API can still give the PR's old head, so `tools/land.sh` checked a commit that had passed and merged one that had not, which is how #327 landed on a failed verify. It now reads the head from git and tells GitHub to merge only that commit. Main passed 445 of 445 twice after it, so nothing was broken.
- `respawnAtChosenCoreSpendsACharge` failed once under load because the core wasn't placed, and it didn't check. It now says why if that happens again.

## Tools: landing keeps worktrees
- `tools/land.sh` deletes the merged branch itself. `gh pr merge --delete-branch` also removed any clean worktree on that branch, which took a whole checkout with its worlds and build.

## `land.sh` asks whether a branch passed
- CI no longer gates a merge, so `tools/verify.sh` records each commit that passes on a clean tree and `tools/land.sh` refuses a code PR with work that has not passed, here or on a stack above it (`tools/verified.sh`, tested by `tools/test_verified.sh`). Docs-only PRs need nothing.

## Landing Module
- The Landing Module is a utility module: always on, with no power needed. It stops fall damage and, wherever there is gravity, eases a fall from the body's top speed at 24 blocks up to 3 blocks a second at the ground, so a landing is no crash. A new `lander` spec on `ModuleStats` lets a datapack module do the same. A body without one is warned while the portal draws it in, and the arrival message says which it is.
- **Decided alone:** it fits a Drone's one utility mount (tier 1), at the Starship milestone like the Portal Frame, for 40/30/20/20 and 60 s, all to tune. A section worn right out takes its module with it. The brake reads the ground straight under the body's middle, so a big body over an edge can still clip it.
- Checked on a real client: a Drone holding full down-thrust from y 120 landed on 12 of 12 health, and so did one falling with its dampener off. Without the module the same landing left it on nothing. A trip through a real portal gave the warning and the arrival message.
- **Not done:** the icon is a placeholder, and there's no sound or flame for the brake.

## Leaving a shell takes two presses
- The owner's answer on the decisions page. The first press of Leave Shell asks, the second within 3 seconds leaves, and the key does nothing out of a shell. Tests: `LeaveConfirmTest`. Not seen in a client.

## A lighter deep space
- `space/BarrenChunkGenerator`, under both of our generators, gives each section its one biome outright and skips the decoration pass when there is nothing to place. Vanilla started every section from plains, grew its palette to write the real biome, and read all 254 sections back. A dimension with lakes, features or structures still gets vanilla's pass.
- Ruined Earth's terrain writes straight into sections, as vanilla's noise generator does, and updates its heightmaps once a column.
- A profile of a GameTest run put these at about 50% of the sampled CPU. Sharing the main suite between three servers was tried and dropped: 57 s against 55 s on one, because each server starts cold and they use up the CPU. Compiling with C1 only (92 s) and ParallelGC (55 s against 51 s) were slower too.

## Remote control: link events
- `ShellLinkEvent.Pre` (cancellable, before anything changes), `.Started` and `.Ended` with a `Reason` (left, signal lost, body lost). An end cannot be stopped, and a listener that throws cannot stop or undo a move. Tests: `LinkEventGameTests` (4), and the reason in `aShellOutOfRangeLosesItsSignal`, mutation-checked.

## Remote control: leaving a shell, and static
- The Leave Shell key (H) wakes the player, and static draws over the view as a link nears the edge of its signal. Test: `theLeaveKeyWakesYou`, mutation-checked. The static is client code and has not been seen in a real client.

## Remote control: the shell list
- The player file now keeps one entry per shell for good (`LinkState.KnownShell`: newest link number, last place, wreck, gone). It closes two gaps the review found: a stale copy that turns up after its outbox has ended now removes itself, and a shell or an emptied wreck destroyed for good cannot come back. `/void_reclaimer link shells <player>` prints the list. Tests: `LinkLedgerGameTests` (10) and four in `LinkStateTest`, all mutation-checked.
- Review fixes: two copies of a shell can load together after a crash, and the level keeps the first and refuses the second, which then vanishes at the next save. If the older came first, it removed itself as stale and the newer was gone with it: a whole body lost. `Links.onEntityJoin` now settles the clash as the second copy arrives, the newer stays, with or without the owner, and an old copy removes itself only when the newer body is proven or the shell is gone (`Links.replaced`) (`aNewerShellWinsAClash`, a restart test, on CI; two more in `LinkLedgerGameTests`). Also: an old copy dying changes nothing on record, a link cannot lower the list's number, a wreck that is gone cannot be salvaged again, one bad entry costs only that entry (with a log line), emptying a wreck saves to `level.dat` too, and a throw while putting a shell back no longer stops a wake.
- Saves from before this have no entries; an outbox still running hands over to the list when it ends.

## Known issues
- **A clash with a copy in a chunk that is unloading** cannot be seen, so the level refuses the newer copy and it is lost. It needs a crash and that exact moment. The older copy then stays as a rollback: it no longer removes itself on the list's word alone. It also takes no link, so getting that body back would need a command (none yet).
- **An old copy can stay visible:** in another dimension, or until the newer copy's chunk loads, an old copy stands in the world and refuses links.
- **A shell destroyed with its owner offline** can still come back from a running outbox: the list is in the player file, so it cannot hear of it. Only a dedicated server can reach this.

## Remote control: the picker
- Right-clicking a seat opens a list of the player's shells, with how far off each is and how strong the signal is there. One out of range or wrecked is shown and cannot be picked. This replaces the stand-in that took the newest idle shell. Tests: `thePickerListsWhatIsLeftAndSaysWhatCanBeReached`, `aPickRunsTheSeatsOwnChecks`, mutation-checked. The screen is client code and has not been seen in a real client.

## Remote control: reaching a far shell
- `link/ShellReach`: a link by id finds the shell from the player's list, loads the 3 x 3 chunks round it with a ticket that ends by itself, and moves the player when the shell turns up. Nothing changes before that. New results: `NOT_FOUND`, `TIMED_OUT` (10 seconds), `WAITING` (one wait per player). `/void_reclaimer link reach <player> <id>` asks for it by hand. Tests: `LinkReachGameTests` (7), mutation-checked.

## Remote control: signal in play
- A seat refuses a shell its signal does not reach, and a link from a seat ends when it goes out of range: the player wakes and the shell stays, ready to link again. The strength reaches the client for the HUD (`LINK_SIGNAL`), and CC gets `getRange`. Tests: `LinkSignalGameTests` (6), mutation-checked.
- There are no relays or bridges yet, so a seat's reach is its own. A debug link has no signal rules.

## Remote control: signal range
- `link/SignalMath` and `link/RelayGraph`, pure, not used yet: how far a seat or relay reaches at a Dyson tier, what a seat at a station gains (the owner's 1.5 times range and later static), the strength at a distance, and the best chain through relays and portal bridges. Tests: `SignalMathTest`, `RelayGraphTest`, `theSignalRulesReadTheConfig`, mutation-checked below.

## Client sweep of what nobody had seen
- Went through the features nobody had seen in a real client. It found four faults that no headless test could: the Tractor Beam switching itself off at its first item, a pilot's camera falling behind their ship at speed, the Helm's chair blocking the pilot's view, and the launch scene being unable to fire. The sky eras, hover, the Helm's HUD, cockpit views, the launch complex, helper drones, a real CC computer and propeller blades all worked. Docking and ships through the portal are still unseen.

## Goggle tooltips on the machines
- With Create's goggles, the Electrolyzer shows its progress and three tanks, the Spinner its progress and what it holds, and the Cloud Siphon the cloud's density, its energy and what it holds, under what the goggles already say of speed and stress. They tell clients twice a second, which they had no reason to before.
- **Decided alone:** the Mass Driver Base is left out, because nothing moves its `progress` or `launches` yet. The Quantum Receiver is left out too: Create's own generator lines say what it does.

## The machines turn
- The Electrolyzer, Spinner, Cloud Siphon, Kinetic Drive Base and Quantum Receiver now show a cross-shaped shaft on both end faces, turning at the block's speed and the right way. The blocks themselves stay plain cubes, so nothing else about them changes. A plain block entity renderer draws it, whether Flywheel is on or not. It looks like what it is, a placeholder until the owner's art, and uses Create's axis texture.

## A destroyed main body stays as a wreck
- A main body that dies stays where it died as a wreck, with its inventory, armor, offhand, sections, modules and what it paid into the Replicator queue, and the player goes on in a new starter Drone with full energy (`Links.leaveWreck`). The body is in the outbox before it leaves the player, so a crash at any point leaves it in one place: `aMainBodyWreckOutlivesACrash` proves that with a real crash. Nothing falls on the floor. With the keepInventory game rule nothing is left behind, and a body that cannot be saved falls apart as before.
- A wreck that was one when last seen comes back from its outbox as a wreck, for shells too: before, a lost shell came back whole after a crash.
- `MainBodyWreckedEvent` fires once it is done.
- From the T14's review: a body lost in Earth's void leaves its wreck at the bottom of the world, and the void can't kill a wreck or a parked shell, or everything in it was gone for good. A crafting grid open at death goes in the wreck, unless the inventory is full, when it falls. An item from a removed mod stays in a wreck when salvaged.
- **Known issues:** the HUD marker still clears on arrival, and the wreck doesn't drift yet; both come next, with the shell cards on the death screen.

## Fix: the Mech's thruster pods stayed when an arm came off
- The pods hang off the chest in the model and were listed under no socket, so nothing hid them. Each now goes with its upper arm, by the owner's choice. The old flame trail still starts at a fixed spot behind the body; tying it to installed thrusters is a separate idea.

## Docs: the old PC's RAM is faulty
- MemTest86 found one bit stuck on around 23 GB in, which explains the JVM crashes and the corrupted `Namg` key. `HANDOFF.md` records it.

## Mining Laser
- A tool module, tier 2, Mech and up. It grinds asteroid rock to dust as the drill does, from 16 blocks off (`laserReach`), at half the drill's speed and three times its energy a block (`laserEnergy`). The reach goes with the tool: on while it is active, off the moment it isn't. It counts as a drill for fractures, so long-range mining still cracks a rock.
- **Decided alone:** the reach is for any block while it is the active tool, since a block interaction range has no way to name one kind. It is a tool, so it only works with an empty hand. The price and icon are placeholders, and it draws no beam yet.

## Fix: mirrored parts lost their accent glow
- A mirrored part is drawn with a negative scale, which turns its faces inside out, and the accent pass culls: so one wing, and every even hull and hardpoint, had no glow. `BodyRenderer` now reverses the corners of a mirrored part's faces. The wings keep their accent edge, on both sides, by the owner's choice.

## The utility mount
- A new mount kind for always-on modules: `ModuleKind.UTILITY`, last in the list because the network sends a kind by its place. Nothing goes in it yet; the first modules come next.
- **Default chosen (safest, reversible):** the owner gave no number, so each body's core section offers 1 on the Drone and Mech, 2 on the Ship and Shuttle and 3 on the Titan. Core sections, because a body always has one. Saved bodies get the mounts with no migration: a section's stats are a default component in code, not in the save.

## Design: the new modules
- The owner's picks for 22 module decisions are in `docs/design/plans.md`, "New modules". Docs only; nothing is built. Decision pages use checkboxes from now on, so an item can take several options (the owner's preference).

## Test: every rig faces where it looks
- `BodyRigNoseTest` reads the front and back of all five rigs from the models themselves and checks the nose against `BodyLook.turn`, so a rig built backwards fails here rather than in flight. From the flight research; the owner chose to add it. Caught flipping the Titan's yaw.

## Fix: the orbit camera spun near 180 degrees
- While the middle button was held, a yaw that wrapped from +179 to -179 left the previous yaw on the far side, so the blend between ticks spun nearly a whole circle. The held branch now keeps both on one side, as the release branch did. Test: `holdingTheCameraPastHalfWayRoundDoesNotSpinTheBlend`, which failed before the fix.

## Debug tool: base only and accent only in photo mode
- K in photo mode (`/vrphoto paint all|base|accent`) draws a body's parts with one of their two passes, to see which one a fault in the paint comes from. A whole-model rig's own body has no accent mask, so there it changes only the modules. From the bug tracing.

## Fix: Drone, Shuttle and Titan pitched backwards
- A rig built facing +Z was turned by its 180 degree yaw after the pitch, not before, so looking down pointed its nose up. The composed Ship faces the other way and was right. `BodyLook.turn` applies the rig's yaw first. Test: `BodyLookTurnTest`, which fails on the old order.

## The last sector ends the planet's story
- Restoring the last sector now reaches a new milestone, `restoration`, with a toast and a log entry for every player wherever they are, through a new criterion `sectors_restored`, and fires `PlanetRestoredEvent` once, for an addon that wants its own ending. A datapack can use the criterion at any count.
- **Decided alone:** this is the safest reading of "the 100% victory state": it adds no screen, no credits and no change to the world, and the log text is a placeholder. A real ending is the owner's to write.
- **Not built:** the climate shield. Phase 14 names it, and nothing anywhere says what it is.

## Plating soaks up harm
- A crash or a flare takes a share of a body's health under its plating, not of all of it, so plating is real protection and doesn't just make the same share bigger. A head-on hit at top speed that would destroy a body leaves it its plating. Debris rocks follow when they land.

## Ponder scenes for the Spinner, Cloud Siphon and Chemical Thruster
- Hold W over any of the three. `tools/ponder_structures.py` writes every scene's structure, so a layout is plain data that can be read and changed without a game.

## Ponder scenes
- Hold W over the Electrolyzer to watch how it is used. Its motor, shaft, pipes and tanks come in one at a time with a line for each, and the words give no amounts, since those are config values. Client-only, so there is no GameTest; it was watched through in a real client.

## Big bodies stay in orbit
- The owner's call on the hit box page. A Ship or Titan body can't go down to Earth, and the portal says to take a Shuttle. A size class's `stays_in_orbit` sets it, so a datapack can change it. It only stops the way down, so nobody is stranded. It has to land before hit boxes collide with blocks, or those bodies would just hit the frame. Ship blocks crossing a gate are a separate thing and don't change. Test: `bigBodiesStayInOrbitAndAShuttleGoesDown`.

## Items can't travel through the Replicator queue
- The owner's call. A job that took items remembers which body paid (`ReplicatorJob.paidBy`), and only that body can cancel it, so queueing in a shell and cancelling at home no longer moves items for free. If the paying shell has gone or is a wreck, any body can cancel, so a job can't be stuck for good. Jobs with no items cancel anywhere. Finished results and the output still follow the mind. Tests: `onlyTheBodyThatPaidCanCancelAJobThatTookItems`, `aCancelFromAnotherBodyIsRefused`.

## Queued items don't escape death
- A queued job's items used to survive a death with the mind. Now a body's jobs that took items end when it dies, and the dust comes back. The main body's items drop with its inventory, unless `keepInventory` is on. A shell that dies while you're in it keeps them in its wreck. The owner's yes, from the old PC's review.
- From the old PC's review of this: moving items between a player file and a chunk can lose them in a crash, because the two save apart. So they go in the shell's snapshot before the job ends, and the outbox holds them. A shell scrapped or killed by a command leaves the job alone, and any body can cancel it. `onDrops` runs last, so a mod that cancels the drops leaves the job alone.
- Tests: `aDyingBodyDropsWhatItsJobsTook`, `aWreckKeepsWhatItsShellsJobsTook`, `aLostBodyTakesOnlyItsOwnJobsThatTookItems`, and the restart test `aShellsQueuedItemsOutliveACrash`, which CI runs.

## RCS Jets
- A thruster module, tier 2, at Expansion, for the side of flying a thruster slot was missing. With thrust held and the dampener on, drift off the nose goes much faster, so velocity swings onto the nose. The side and vertical keys push harder, by how much of what is held is off the nose. The jets add little on the nose itself. Both are data on the thruster spec, `side_brake` and `side_thrust`, and wear fades them.
- **Decided alone:** any size can carry them. The numbers and the price are first guesses, and the icon is a placeholder. They do nothing for a ship at a Helm: the RCS Thruster block is for that.

## Test: a recovery with no seat is checked at once
- `recoveryAsksForASeatInReachAndNoOutbox` waited 30 ticks for a note that any level save may refresh, so another test's save could fail it. A request is queued in the tick it is made, so it now asks `ShellRecovery.waiting` straight away.

## Signal bars on the HUD
- While the mind is in a shell, four bars in the top right corner show how strong the link is, red at the last one (`client/hud/SignalBarsLayer`). A link made by a debug command has no signal rules, so it shows all four.

## Relay block, part 1
- The Relay is a block now: it runs on Forge Energy at 20 FE/t from a 2000 FE buffer and goes dark without it, and a level keeps a saved list of its relays. Right-click reads it, and it has a CC peripheral. It does not carry a signal yet: that is the next PR, then keeping its ship loaded, then the holo network map and HUD signal bars. Recipe: 60/45/30/60 dust, 90 s, Starship milestone. `docs/design/plans.md` has the rules.
- **Defaults chosen (safest, reversible):** a dark relay needs a second of energy (400 FE) to restart, so a short supply cycles instead of flipping the block every tick. A row goes only when a loaded chunk shows the relay is not there, so an unloaded relay stays listed as last seen. The readout is on the action bar. The list is not synced to clients: nothing on the client reads it yet.
- **Found by a test:** a ship removed with a relay aboard left its row behind for good, because no block breaks when a ship is removed. Rows now name their ship, and a Sable observer drops them on `REMOVED`, not on `UNLOADED`: `aRelayGoesWithItsShip` and `aShipThatUnloadsKeepsItsRelays`. The restart test's list includes a row aboard a real ship.
- **Fault checks:** 21 faults, all caught. The first pass missed two, which is why `aShipThatUnloadsKeepsItsRelays` exists and `aRelayGoesWithItsShip` ticks the old plot by hand: the restart test cannot see an unload, because the list is saved first, and a removed ship's plot had stopped ticking by itself.
- **Known issues:** `/clone` copies a relay's id, and two blocks with one id share a row. An unloaded relay keeps its last state, so one that lost its power with its chunk still reads lit. Placeholder art: `textures/block/relay.png` and `relay_lit.png`.

## The network on a Holo Projector
- A Holo Projector can show a map of its dimension's relays: lit and dark ones, the projector itself, and what the lit ones reach, zoomed out to show them all (`setNetworkMap()`, `/void_reclaimer holo <pos> network`). It uses the map mode the projector already has, so saved projectors stay readable and the renderer did not change.
- **Defaults chosen (safest, reversible):** the map shows every relay in the dimension, whoever built it, because relays have no owner. It shows reach as plain range, so it doesn't yet say which relays a seat can really get to; the owner's Signal Mapper module is the place for that.

## Relay block, part 3: it keeps its ship loaded
- A lit Relay aboard a ship holds that ship loaded, so a relay ship stays on the network with nobody near it. It lets go when it goes dark, when it is broken and when it moves to another ship. Test: `aLitRelayHoldsItsShip`.
- **Default chosen (safest, reversible):** a dark relay does not hold its ship, so a ship whose power has run out unloads like any other, and its relay stays listed as dark. It cannot wake itself: something has to come back to it.

## Relay block, part 2: it carries the signal
- A lit Relay now passes an Uplink Seat's signal on, through `RelayGraph`, which until now was given no relays. It reaches `link.relayRange` plus the Dyson bonus, in its own dimension. The picker, the out-of-range refusal and the once-a-second link check all read it. The readout and the CC peripheral (`getRange()`) show the reach. Test: `aLitRelayCarriesTheSignal`.
- **Default chosen (safest, reversible):** an unloaded relay carries the signal as it was last seen, so a network does not fall apart when the player leaves a base. It uses no energy while unloaded, which is free reach for as long as its chunk is unloaded.

## Remote control: the Remote Shell
- Three items, Drone, Mech and Ship, that unfold into the basic body of their chassis, and the Replicator recipes for them and the Uplink Seat. Remote control can now be reached in survival. Tests: `aRemoteShellUnfoldsIntoItsBody`, `theSeatAndTheShellsCanBeMade`, mutation-checked.
- Placeholders: the shells use the Body Blueprint's icon.

## Repair Arm
- A tool module, tier 2: it mends the most worn section of a shell of yours you point it at within 16 blocks (`repairArmReach`), or else of your own body, one section a use, a second apart, for the Body tab's dust and 20 energy (`repairArmEnergy`). A shell is the one body the Body tab can't reach.
- **Not built, and why:** helper drones have no health and ship blocks no condition, so there is nothing yet for it to repair on either. Mending a ship's broken blocks would need a record of what a crash broke, which is a decision for the owner, along with how that goes near Sable #1636.
- **Decided alone:** the price and icon are placeholders.

## The Replicator looks in the offhand and armor
- A part held in the offhand read as missing, although milestones already counted it. A recipe's items now come from the main inventory, then the offhand, then armor, on the screen too. Test: `aRecipeLooksInTheOffhandAndArmorLast`.

## Fresh worlds for restart tests
- `tools/restart-test.sh` deletes the suite's world before it starts, so what a failed run leaves behind cannot decide the next one. Two of the four failed runs of `aNewerShellWinsAClash` came from that.
- Workflow: a stack of branches gets one full `tools/verify.sh all` on its top branch, and CI checks each branch as it lands (`HANDOFF.md`).

## Rig audit
- `BodyRigBonesTest` checks every whole-model rig both ways: a bone with cubes is hidden by some socket or is one of the core's, and a section that can come off has something to hide. A bone in neither fails, and so does a known gap that has been fixed but not taken off the test's list.

## Fix: the Mech pelvis and Titan drive hull come off the model
- Both stayed on the model after their section was removed, as the rig audit found. Their `root` bones are now listed under `socket_parts`. Seen on a Mech with no pelvis.
- `socket_parts` promised to hide a bone without its children, but GeckoLib's `setHidden` hides them too, so `root` would have taken the whole body with it. `BodyLook.hideAlone` makes it true. This also fixes a Titan with no neck, which lost its saucer. Test: `aBoneHiddenAloneKeepsItsChildren`.

## Running Lights
- A cosmetic module at Diversified. Fitted, it sets the body's whole accent glow blinking, and it draws a small strip of lamps at its mount. Used in the hand it goes through Pulse, Double flash, Beacon and Steady. The pattern is a `light_pattern` data component, so a recipe or an addon can give any other.
- **Decided alone:** the pattern is chosen in the hand and not in the Body tab, so there is no new screen. It lives in its own component, not on `ModuleStats`, because that record is close to the codec's limit of 16 fields. A whole-model rig (Drone, Mech, Shuttle, Titan) has no accent mask of its own, so there only the lamps and other modules blink; only the Ship blinks all over. Those rigs had no cosmetic mount, so each gets one for the lamps. Brass Trim and the Cogwheel Crown still don't draw there: they are modelled for the composed body, a variant per chassis, and would all show at once. The model and textures are placeholders. Wear doesn't touch them: they are looks only.
- **Known issue:** on a client the lamps showed on the Drone, Mech and Titan, and the Ship's whole accent glow followed the pulse. The Shuttle's lamps didn't show in the one shot taken of them, though by the model's numbers the mount sits on the hull, so they want a look on a client. The rig offsets are first guesses for the owner to place.

## A pilot stays with a ship at a Helm's top speed
- At 100 blocks a second, the default cap, a ship could reach a chunk that wasn't ticking yet, and a seat in one doesn't tick. Its pilot stopped there, and the pilot's tickets with them, so the chunks ahead never got ready, the ship flew on alone and was unloaded, and the seat went with it, leaving the pilot in empty space. It happened after about 100 s of flight on a client. The seat now carries its pilot and their tickets from the same server tick that moves it (`aPilotGoesWithTheirShipIntoAChunkThatIsNotTicking`).

## A pilot stays with their ship at speed
- The first real flight from a Helm found the pilot's camera falling behind the ship: 3 to 12 blocks at 13 to 20 blocks a second, enough to lose sight of the hull. The server only sends a seat's position once a second, and the client drew the seat from that while drawing the hull from its own copy of the ship. The client now keeps the seat at the Helm itself, and ignores the server's old position while on a ship. The seat was always right on the server, so no GameTest could see this.
- The same flight found the chair blocking the view: `turn_180` ended and the chair dropped back to its rest pose, which puts the backrest in front of the pilot. It now holds the turn while someone sits, and turns back when they leave.

## Orders for a shell
- The picker has three buttons on each shell in signal: hold, follow and come back. A shell told to follow keeps 24 blocks off (`link.followDistance`), and one told to come back stops close enough to join (three quarters of `link.rejoinRange`) and holds. It flies as its body can, by its own hit boxes, holds its own chunks while it moves, and stops if its owner leaves the level. An order lasts until a link: a shell that has been flown holds.
- **Decided alone:** any shell takes orders, not only a half, since a half is an ordinary shell. An order uses no energy, so it never strands a shell. A main body parked at a seat or Uplink is a mirror and takes none. The buttons give no sign of the current order yet. An order needs the player out of a link, like the picker.
- Fixes from the T14's review: a moving shell tells the list where it is every quarter of a second, so a link or the next order can find it, and it holds its chunks further ahead, which a Shuttle at 40 blocks a second needs. The list can get a moment ahead of the chunk on disk in a crash, but the two are saved together, so that window is small: a shell lost that way shows as not found rather than being lost.

## Remote Shell prices are a config choice
- The owner's request: shells cost well under the parts inside, and scrapping one gives those parts back. `link.shellPrices` in the mods menu picks CHEAP (the first prices), REDUCED, PARTS (the default) or PREMIUM. Each has its own recipes, kept or dropped by a new recipe condition, so the Replicator, JEI and salvage follow by themselves. A change needs a restart or `/reload`.

## Recovering an old shell copy
- The owner's rule: the picker offers it. An old copy that stands refused tells its owner's list where it is. Once a link has looked where the list said and found nothing, the picker shows "old copy, recover?" with a second click to confirm, so a healthy shell stays pickable. `ShellRecovery` loads the newer copy's chunks first: a shell that is still there is left alone. Otherwise the old copy takes a number above the list's and is the shell; a lost copy that turns up later gives way to it. Tests: `anOldCopyComesBackWhenTheNewerOneIsLost`, `recoveryLeavesAHealthyShellAlone`, `recoveryOfACopyThatHasGoneChangesNothing`, `recoveryAsksForASeatInReachAndNoOutbox`, `aLinkDuringTheWaitEndsRecovery`, the restart test `anOldCopyIsRecovered` with two real saved states, and the list through a save.

## Known issues
- **A newer copy that moved from where the list says** cannot be found by recovery. If it loads later it loses to the recovered copy and is gone. That is the owner's choice, and the confirmation warns of it.

## Parked shells take no harm
- The owner's rule: a parked shell cannot be hurt. Only a command that ignores invulnerability reaches one, and it leaves a wreck. Sneak-use scraps your own idle shell into a wreck to loot; a stranger cannot, and a plain use does nothing. Tests: `aParkedShellTakesNoHarmButACommandReachesIt`, `sneakUseScrapsYourOwnShellAndNoOneElses`, both mutation-checked.

## Test: the rig audit covers the Ship
- `theComposedShipHasABoneAndACapForEverySocket` checks that every Ship socket has a bone to draw its section and a cap for when it is empty, and that no other cubes exist. The Ship had nothing to fix. The owner chose to add it.

## Ships crash
- A ship that loses more than 5 blocks a second along its way in one tick has hit something: the hull blocks that met the world's blocks, and those world blocks, break weakest first by the same rule as a body's crash, using the ship's mass, up to 32 a hit. The Helm and Station Core can go at high enough speed. The `crash_proof` tag and `ShipCrashEvent` keep a block.
- It reads a ship's speed each tick (`ship/ShipCrash`) and looks for what it hit only on an impact, so it costs next to nothing, and nothing touches Sable's collision callbacks.
- **From the T14's review:** the first version gave every block Sable's callback. That let ships pass through solid blocks, because Sable's fragile callback drops the contact for anything that isn't fragile, and it turned off collider culling. Tests now check that a crashing ship stops at the wall.
- **Known issues:** a block on a ship holding a constraint is not treated specially (Sable #1636): list such blocks in `crash_proof`.

## A ship hitting a ship
- A crash now breaks blocks on another ship as it does in the world: the weakest first, by speed and mass, on both hulls. A ship counts as crashing whenever its speed changes that hard in a tick, so a light ship rammed by a heavy one breaks too, not only the one that stopped.

## Ships through the portal keep what they hold: done
- Found in the first real-client crossing: a ship came out with no fuel, no charge and empty chests. The copy of each block entity never loaded, because the saved data had no id for `BlockEntity.loadStatic` to read, and every one was skipped with a line in the log. The arriving block now loads the data itself, as `/clone` does.
- A ship with something docked stays behind and the crew is told to release it. A clamp keeps its visitor's blocks by where they lie in the ship's plot, which means nothing on the far side, and could have pulled a piece off an unrelated ship.
- A ship does keep its speed. It looks stopped on Earth because the gate stands on the ground: gravity sets it down within a second or so, and it stops there.
- **Tests:** the crossing test carries a chest of diamonds and reads the speed as the ship comes out; `aShipWithSomethingDockedStaysBehind`. Fault-checked.
- **Seen in a client:** a seated Drone through the gate and back on the `ship` scene: fuel and charge kept both ways, the motor and engine still joined, the pilot seated throughout.

## Test: the picker's request from a seat on a ship
- A review suspected `PickShellPayload` would refuse a seat on a ship, because its block position is in the ship's plot. `aSeatAboardAShipHoldsItAndWakesYouByIt` now links through that payload, and it passes, so the server side is fine. The picker screen's own distance check was not tried on a ship in a client.

## A Ship holds enough to buy a Titan Core Kit
- The Ship Keel gets one storage mount, on the underside. With Mk II pods a Ship now holds 1,700 of each dust, up from 1,400, which covers the kit's 1,650. The owner chose to raise what a Ship holds on the calls page. Other bodies don't change. `everyCoreCanBeBoughtInASmallerBody` now covers kits too.

## A body keeps track of a ship before it touches it
- The pulses when a body pushes a ship were still there after #364, smaller: on a client, W on a 918-mass ship gave 8 stops over 1 b/s and 17 pushes in 24 s, with `kept` reading 0 on some ticks against a hull doing 3.8 b/s. A ship's history was only written while one of a body's boxes was already at the hull, so a body that dropped off for more than five ticks came back with none, fell back on the one-tick change, which a client's smoothing can leave at nothing, and stopped dead on a moving hull. It then fell behind and did the same again.
- A flying body now notes every ship within 64 blocks every tick (`ShipMotion.watch`, from `BoxCollision.move`), so a ship always has its five ticks by the time they touch.
- `aBodyKeepsTrackOfAShipBeforeTouchingIt` and `aShipWatchedFromAfarKeepsItsSpeedAtTheFirstTouch`.

## The Shuttle shell
- `Remote Shell: Shuttle` unfolds into a basic Shuttle, at the Starship milestone like the Ship's. The owner chose it on the ideas page. Prices follow `link.shellPrices`: 490 metallic, 365 silicate, 200 ice and 280 carbon at the default, which is what its parts cost. Item art is the shared placeholder.
- **Known issue:** a Titan shell at parts price would cost 4,172 metallic, and no body holds more than 1,400, so it could not be bought. Its price is the owner's call.

## A lost signal counts down
- The owner's rule: a link that loses its signal stands for 5 seconds (`link.signalGrace`), with full static and a flashing count on the HUD, and a signal back in time keeps it. Tests: `aLostSignalGivesYouTimeToComeBack`, `aLostSignalCountsDownThenEnds`.

## Signal Mapper
- A sensor module at Starship, when relays arrive. A small map on the HUD, under the signal bars, shows coverage round the body: your relays, lit or dark, what the lit ones reach, and the seat you are linked from, at a seat's reach. It is the picture a Holo Projector's network map draws, sent every two seconds. An ion storm blinds it, as it does any sensor.
- **Decided alone:** the map is on the HUD and not on a projector, because a module goes where the body goes, and a projector already has a network map. It stays up for as long as the module is fitted. The price is a placeholder, and so is the icon.

## Bigger bodies are faster
- Every preset topped out at 10 m/s, so big bodies looked slow. A size class now multiplies the best thruster's top speed (`speed_factor`) up to a limit (`max_speed`, default 40). With Mk I thrusters that gives the owner's numbers: Drone 10, Mech 14, Titan 20, Ship 30, Shuttle 40. A body over its mass budget still loses speed. The limit stays at 40 until chunk loading has been measured at speed.

## Solar Core
- Solar Core Mk I to IV are a core variant per tier: twice the plain core's solar charge on 60% of its energy store, at the same tier and mass. A new `dyson_solar` field on the `core` spec adds 25% of that for each Dyson tier, so a datapack core can do the same.
- **Decided alone:** the price is about 1.5 times the plain core's, and each comes at the same step as its plain core except the Mk I, at Diversified. The prices and the 25% are placeholders to tune. The icons are placeholders.

## Debug tool: the speedway test scene
- `/void_reclaimer scene speedway` builds nine lit gates down +z: a straight for top speed, a slalom for handling and a straight to stop in. The first gate starts the clock, and each gate says its split and speed in chat (`debug/GateTimer`, `debug/Speedway`). Going round a gate ends the run; the first gate restarts it. Nothing is saved. From the flight research. Tests: `GateTimerTest`, `aFlightThroughTheSpeedwayIsTimed`.

## Fix: the start-up race in dev runs
- CI on #286 failed with `Found unused register callbacks`: a start-up race in Registrate that the retry loop used to hide, until #267 removed it. Mods are constructed in parallel, and an addon's callback that arrives between two steps of Create registering the same entry is orphaned. Dev runs throw on that; production only logs it. `runData` and `runClient` now start with one thread (`oneStartThread` in `build.gradle`), so nothing races.
- **Known issue:** on a player's game the orphaned callback is dropped silently, so an addon's hook on one Create entry could rarely go missing. We can't set that for players without changing load order for every mod.

## Storm Scanner
- The Storm Scanner is a sensor module for Core Mk II and up. On the HUD it adds a "Weather forming" countdown for the last five minutes before the next storm is picked, the strength of a storm on its line, and a small mark towards each debris rock nearby, on the screen's edge when it's out of view. An ion storm blinds it like the Dust Sensor. The tag `void_reclaimer:modules/storm_scanner` says what counts, so a datapack can add one.
- A second sensor of the same kind is now refused at install, as the plans say, since each is a different job. Bodies built before this keep what they have.
- **Decided alone:** "earlier warning" is the five minutes before a kind is picked, so it can't say which kind. The price (30/30/20/40 for 90 s at Expansion) is a placeholder to tune, and so is the icon.

## Fix: a ship's hull now shades a body from the sun
- Sunlight read sky light, which cannot see a ship, so a body inside a ship charged as if in the open. A ray now finds a solid hull overhead (`Ships.hullOverhead`), and the body gets no sun there; glass lets it through. Test: `aShipsHullShadesABodyFromTheSun`.

## Tools: GameTests get 8 GB
- The Aeronautics suite peaks at 5.6 GB, and the T14 ran out of memory at the old 6 GB default.
- `aDyingBodyDropsWhatItsJobsTook` clears the area first: an entity can be saved in the test world, so it counted an earlier run's drops as well as its own.

## Tools: GameTest servers side by side on the Omen
- `tools/test-slots.sh` says how many servers a machine runs at once: four on the Omen, one anywhere else, as the owner asked. `tools/gametest.sh` waits for a slot, and each world has its own lock, so `tools/restart-test.sh` no longer needs the shared one.
- `tools/verify.sh` runs the two suites at the same time where there is more than one slot.

## Earth's air thickens as sectors heal
- The owner's Round two answer, never built until now. Air over a ruined planet has half its full pressure and gains the rest as sectors are restored, so a balloon or a propeller works better the more of the planet is healed.
- Every reader in Sable, Aeronautics, Simulated and Create Propulsion goes through `DimensionPhysicsData.getAirPressure` and nothing reads the data behind it (checked in the jars), so one mixin there does it, with nothing to send to a client and nothing to repair after a datapack reload. The readout (G in photo mode) shows the air on Earth.
- **Decided alone:** `earth.thinAir` 0.5 is a first guess. Create Propulsion thrusters gain from thin air, since they push harder at lower pressure; that is its own rule and is left as it is.

## Fix: the thruster trail came from thin air
- The trail started at a fixed spot behind the body. It now comes from each installed thruster, read from where the model really draws it (`ThrusterExhaust`), so a removed part takes its trail with it and a body with no thruster makes none. In first person and behind a screen the mounts are not known, so it falls back on the old spot. From the owner's playtest notes. Test: `ThrusterExhaustTest`.

## Titan separation, part 1: two bodies in one
- A chassis can now be a part of a bigger body (`half_of`, the rig it is drawn with). `titan_drive` is the neck and all that hangs from it, and `BodySplit` parts a body in two and puts it back, keeping every part. The saucer gets two thruster mounts of its own, since all of a Titan's engines were on the drive half. There is no way to split in the game yet: that is the next PR.

## Titan separation, part 2: apart and together
- The separation key (J, `Links.separate`) takes a whole Titan apart where it stands: the player stays in the saucer with the cargo and the drive half is an ordinary Remote Shell on the spot, with no item. Pressed with the half within 32 blocks (`link.rejoinRange`), from either side, it joins them: what the half carried waits among the body's parts. Health and energy are shared out by size, so joining gives back what there was and a split heals nothing.
- A crash at any point leaves each half in one place: the half reaches the outbox before it leaves the player, and the shell is marked gone in the same write that puts its parts back (`aSeparatedHalfOutlivesACrash`).
- `BodySeparationEvent` lets an addon stop either. `body separate <player>` presses the key from a command.
- **Decided alone:** the cargo stays with the player, since a half holds no items until it is flown. A Titan in a shell can't come apart, only a main body. A part fitted in the half's place stops the join rather than being lost. The half starts with the energy it can hold, taken from the player. J is the key.
- Fixes from the T14's review: vanilla zeroes any speed under 0.003 a tick before travel, so a heavy body under thrusters could not start from rest, and the half never moved; `LivingEntityTravelMixin` now lifts that in thruster flight, for every body. The half had a third of its thrust through overload, so 15 of the saucer's budget moved to the neck: the whole Titan is the same, and each half is within its budget. The key checks everything before it wakes the player.
- **Decided alone:** the half has no core, as the design says, so it runs on the no-core store of 100, about a minute of thrust. A neck alone can come apart as a half and can't fly, and nothing is lost.

## The Titan shell
- `Remote Shell: Titan` unfolds into a basic Titan at the Dyson tier 3 milestone, like the Titan itself. The owner chose this on the build plans page: it takes a real Saucer, Neck and Bridge as items, plus a dust fee, because its parts cost 4,172 metallic and no body holds more than 1,400. The fee follows `link.shellPrices`: 1,400 metallic, 1,030 silicate, 670 ice and 900 carbon at the default. The premium setting can't go higher, so it takes longer instead. Item art is the shared placeholder. Test: `theTitanShellTakesTheCoreSectionsAndAFeeABodyCanHold`.

## A Titan holds the most by a large margin
- The owner's call: the same pods hold more on a bigger body. A size class's `storage_factor` multiplies what its pods hold, and the Titan's is 4, so it holds 5,000 of each dust with Mk II pods, against a Ship's 1,700. Other sizes stay at 1. Test: `theTitanHoldsTheMostByALargeMargin`.
- `docs/design/plans.md` holds the owner's answers from the hit box page.

## Four tool mounts on the Titan
- Two under the saucer and two under the drive hull, so each half keeps tools after separation. The owner chose this on the calls page. The Shuttle stays without.

## Fixes to weather, belt and toxic air
- Fixes from the T14's review: a worn-out section still carries its load and gathers dust at three quarters (health, reach, stability and turn still go), and thrusters at nothing in an old save limp at three quarters instead of stranding the body; a storm already on its way runs out in an empty level, so a link lost to one can be made again; rocks weigh 0.5, so the fastest stops at stone; a wall covers a body right behind it; a rock can't start inside a block; the blocks in `CrashRules.HOLDS_A_CONSTRAINT` are in `crash_proof`, which also protects them from ships; a rock's hit goes by the health under plating.
- Decided alone: the first landing stays manual. The owner's rule is a landing module for the automatic brake (`docs/design/plans.md`), so holding down to the ground at top speed is a crash, and the arrival message now says so. The T14 builds the landing module next.

## Toxic air and Acid Drizzle are one hazard
- As the owner decided, the drizzle is now one kind in the shared weather system, `toxic_air`, which never stops. It wears every section under the open sky, thinner with each sector restored, and a roof or a ship's hull keeps it off, at 0.01 condition a minute, so 100 minutes outdoors on a fresh body. It never takes health, and `SpaceWeatherEvent.Exposed` is where a filter will stop it. The config `earth.acidWearPerMinute` has gone: the rate is in the file. Weather kinds can now be `always`.
- A section worn right out gives nothing until it is repaired, as the owner chose. **Decided alone:** only the environment can do that, and flying and tools stop at 1%. The last section that can still move a body stops at 1% too, whatever is wearing it: with no thrust in deep space there is no way home and no dust to repair it.
- The research's "likely bug", a body inside a ship on Earth counting as outdoors, isn't one: `AcidDrizzle.underOpenSky` also clips upward, and Sable carries that onto ships.

## Tractor Beam
- A tool module, tier 2. While it is the active tool it draws in loose items within 16 blocks (`tractorReach`), for 2 energy a second while there are any (`tractorEnergy`), and leaves one just dropped. Used on a ship, it tugs the ship toward the body, half a block a second each use, up to 5 blocks a second, for 2 energy a tug, on ships up to 200 mass (`tractorMostMass`).
- **Decided alone:** those numbers are first guesses, and the price and icon are placeholders. The spike the owner asked for came down to the impulse `ship/ShipPush` needed, and that route is tested on a turned ship. A tug goes on the ship's middle, so it never spins a ship.

## Remote control: the seat's charge
- While the mind is away the main body gains energy from its seat, faster at a station. It is worked out at the wake from the time the link took, because the main body is not in the world to tick. Config: `link.seatCharge`, `link.stationCharge`. Tests: `aSeatChargesTheMainBody`, `aSeatAtAStationChargesFaster`, `aLinkWithNoSeatChargesNothing`, `SeatChargeTest` (5), mutation-checked.

## Remote control: the mirror
- While someone is linked from a seat it shows their main body: a `BodyHost` with the role MIRROR, built from the link's copy, never saved, unhurt by anything short of a command, and rebuilt within a second if it goes. A wake or a broken seat removes it. Tests: `aSeatShowsTheMainBodyWhileLinked`, `aBrokenSeatTakesItsMirrorAndLeavesTheLink`, mutation-checked.

## Uplink Module
- A seat a body carries, for the Ship, Shuttle and Titan, in a utility mount: the Uplink key (U) opens the picker, and the link runs from where the body stands at a seat's range, with a seat's signal and charge. The body stays there as a mirror, rebuilt when its chunk is loaded and never saved, as at a seat. The price is a placeholder, and so is the icon.
- What makes a module an Uplink is the tag `void_reclaimer:uplink_modules`, so a datapack can add one.
- **Decided alone:** the Uplink is a key rather than a module-wheel action, the parked body is as safe as a body in a seat (a mirror takes no weather), and U is the key.

## Remote control: the Uplink Seat, part 1
- The block, its CC peripheral (`getSeatId`, `isOccupied`, `getOccupant`), and a link that remembers its seat (`Link.seat`). Right-click takes the player to the newest shell on their list that stands ready. Tests: `UplinkSeatGameTests` (4), `theUplinkSeatIsAPeripheral`, two in `LinkStateTest`, mutation-checked.
- Placeholders: the seat uses the Station Core's textures. It has no recipe on purpose: remote control stays out of survival until the Remote Shell (PR 14).

## Remote control: the wake chain
- A wake goes to where the main body was left, else to a listed Backup Core with no charge spent, else to the deep space spawn. A seat aboard a ship holds the ship loaded while it is in use and keeps the link's record of the main body's place current, so a wake lands by the ship. Tests: `LinkWakeGameTests` (3) and `aSeatAboardAShipHoldsItAndWakesYouByIt`, mutation-checked.
- `aRefusedWakeChangesNothingHoweverOftenItIsAsked` now refuses by an unreadable main body: a locked dimension no longer refuses a wake, it starts the chain. What it checks is the same.

## Space weather: the shared system
- One datapack registry, `void_reclaimer:space_weather`, with two code registries for what shelters a body and what weather does, so a hazard is one file and at most one small effect. A level's clock runs only while someone is there, 2 to 3 hours between storms by default, then a warning and the storm, shown on the HUD. `SpaceWeatherEvent` says when each step happens and lets a part reduce or stop what reaches a body. `/void_reclaimer weather status|start|stop`.
- No kind of weather ships yet: the hazards come next, each in its own PR. Test pack: `test_storm`, `test_cover`.
- Rock or a hull between a body and the sun counts as cover (`sun_line`), through `level.clip`, which Sable carries onto ships. Deep space's sun for this is where the sky draws it (`space/DeepSpaceSun`), near the zenith.
- From the T14's review: starting a storm over another ends that one first and honours a listener's no, a kind with no warning says it has started, turning weather off clears it, and a file naming an effect that doesn't exist is logged once.

## Debris storms
- Rocks fly at a body from 32 to 48 blocks off, at most 24 around one body, for a minute or two. They are unsaved entities, never real blocks, on the hit box code: a rock takes 4% of a body's health and breaks a block only if it is weak enough by the crash rule, so glass goes and stone stands. `BodyCrashEvent` covers it, which is where a Deflector will stop one. A parked shell takes no harm, and rocks come only near a player. Placeholder look: a cobblestone item.

## Solar flares and ion storms
- The first two kinds of weather, as data files on the shared system, both after the Expansion milestone. A solar flare warns for 45 seconds, then hurts a body in a clear line to the sun, by up to 5% of health and 2% of energy a second. Rock or a hull is cover. An ion storm, in deep space and on Earth, takes up to 60% of a remote link's signal, so a strong link gets through thinner and a weak one is lost after the 5-second warning. The HUD shows static and the Dust Sensor goes quiet.
- **Decided alone:** a storm goes by the weather at the far end of a link, where the shell is. Numbers are first guesses, in the files.

## Wreck Finder
- A sensor module, tier 1: a dot on or at the edge of the screen for each of your wrecks and shells in this level, amber and cyan, with how far off the nearest four are. The list says where each was last seen, and one that is loaded says for itself, so a drifting wreck is marked where it has got to. An ion storm blinds it, as it does the Storm Scanner.
- **Decided alone:** it comes at Diversified, the milestone before Expansion, since a player can lose a body long before Core Mk II. The price is a placeholder, and so is the icon. Derelict relics wait until they exist.

## A wreck drifts, and its marker stays
- A main body's wreck drifts in space at 0.3 blocks a second in a random direction, only while it is loaded, and stops against a block. The HUD marker follows it and stays until the wreck has been emptied, as the Danger page asked; a marker with no wreck still clears on arrival. Only the newest wreck has a marker: older ones wait for the Wreck Finder.
- Test: `aWreckDriftsAndItsMarkerStaysUntilItIsEmptied`.

## A salvaged wreck isn't doubled by a crash
- A wreck salvaged in part and then lost to a crash came back with what the player had taken still in it: 14 diamonds from 7, at any age of wreck, since the items leave in a player file saved at once and the wreck's chunk isn't. A salvage now makes a new generation of the wreck, so any older copy gives way, and the outbox holds what's left with the real body, marked as made so its parts aren't counted twice. A Titan's wreck comes back the size it was. Three restart tests cover a wreck never saved, saved once and saved twice, in CI.
- With its owner offline a wreck can't be salvaged: their list isn't in memory to be told, and it could come back full when they log in. That only happens on a server.

## Flying relative to a moving ship: done
- Found flying a ship in a real client: leave a moving ship and the body kept the ship's speed for good. It read 4.7 blocks a second, unchanged, with the HUD at 0.1 m/s; the dampener, thrust and a teleport did nothing, and only a relog ended it. Sable holds that speed apart from the body's own and fades it only at the end of vanilla travel, which thruster flight replaces. The speed now goes into the body's momentum as thruster flight starts.
- The owner asked for more: "I want the dampener to be able to do it relative to a moving body so if you do leave your seat while flying you could theoretically fly outside of it and back in." A body now flies relative to the ship it was last on (`flight/ShipFrame`), in a seat or on a deck, while it stays within `flight.shipFrameRange` blocks (48): the dampener stops it at the ship's speed, and top speed is measured from the ship, so this works however fast the ship goes. Further off the ship no longer counts, and the body's speed is plain momentum for the dampener to stop.
- **Which ship, the safest choice:** only the one the body was on, never the nearest. A ship passing at 100 b/s must not grab a body. So a body that drifts out of range gets the ship back by touching down on it.
- The HUD reads the speed from the ship and names it, "0.2 m/s to Test Ship". The server's speed check, the dampener's energy and its sound all go by that speed too.
- A body flying with a ship reports its speed in the world when it touches the hull, and the server's hull has moved on from where the client drew it. With no ship ahead that read as a crash at the ship's whole speed, and it killed a Drone leaving a ship at 12 b/s. It now closes against its own ship unless real rock is in the way.
- A client's ship jumps by a whole server tick's travel now and then, 3 blocks at 60 b/s. Over five ticks that read as 12 b/s either way and the body crept off for good, so a body flying with a ship goes by the ship's speed over a second (`ShipMotion.speedAt`). At 60 b/s the gap now wanders by a few blocks with no trend; it holds at any speed the ship keeps, and takes about a second to catch a change.
- The server's speed check takes the ship's speed off, but a client's moves come in bunches, and at 30 b/s that read as speeding and pulled the body back with no speed at all, so the ship left it behind. It now allows a quarter of the ship's speed on top, and a body pulled back keeps the ship's speed.
- Holding still beside a ship costs nothing: the dampener's energy goes by the body's speed from the ship over a second, not by one bunched move.
- **Known limits:** in the wind on Earth the air's push is worked out from the ship's speed rather than the ground's; a small error, and only beside a moving airship. A ship flying faster than a body can stop at the edge of the range leaves it behind with a jolt, as the top speed is a hard cap.
- **Seen in a client:** with nothing protecting the body, a Drone left a ship doing 12 b/s, flew round it east, south and west, and right-clicked back into the chair on the moving ship. The same at 30 b/s on the final code, with the same lap. It left at 60 b/s with no damage and held there for 25 s.
- **Tests:** `theDampenerStopsABodyAtTheSpeedOfTheShipItLeft`, `keepingUpWithAShipIsNoCrash`, `theSpeedCheckGoesByTheShipABodyFliesWith`, `aShipsSpeedBecomesMomentumTheDampenerCanStop`, `ShipFrameTest`. Fault-checked.

## A pilot's camera stays on the hull
- At the Helm's 100 blocks a second cap the T14 measured brief gaps between camera and Helm, 22 over 2 blocks in 225 s, the widest 9.1 blocks. A client doesn't tick an entity in a chunk it hasn't got yet, so the seat can stop for a moment while the ship goes on. The camera now goes by the hull as drawn each frame, so a stalled seat can't drag it off. With no stall the correction is nothing.
- This machine never showed the gap: it stayed under 0.05 blocks over a 3,000-block flight, so the fix needs the T14's machine to prove it.

## A Create drill gets half the ore: done
- A Mechanical Drill breaking asteroid ore gets half the raw ore on average (`asteroids.machineOreShare`, 0.5), as the owner chose: it is the slow, automatic way, and the Mining Laser gets all of it. Plain rock is unchanged, and a crash keeps its full drops.
- Create breaks blocks with no player, so no `BreakEvent` fires. Its `BlockDropsEvent` does fire, but with an empty list, and the real drops go straight to the machine, so no event can change them: it takes a mixin on `BlockHelper.destroyBlockAs`, which also covers drills on contraptions.
- **Tests:** `aCreateDrillGetsAShareOfTheOre` with a real drill on a motor, `MachineDropsTest`.

## The debug panel shows the client's ship: done
- At 30 b/s a client draws a ship about 7 ticks behind the server, 10 blocks. The facts panel gave only the server's ship with the client's body, so a body lined up on its numbers was nowhere near the chair. Each ship near the camera now has a "Client sees" line with its place on this client, the gap to the server's, and its offset from the body (`debug/ShipGap`).
- **Tests:** `ShipGapTest`.

## A debug command for villages
- `/void_reclaimer debug village` reads the Data Monolith of the sector you're in. `raise`, `power` and `hurry` fill its shape, fill its buffer and make the next house and tribute due now, in place of editing the config for a look.

## A pilot stays seated through docking: done
- Found in the first real-client docking: the clamp moved the Helm into the station's plot and the seat, left pointing at the old one, threw the pilot out. Docking and release now take the seat along (`HelmSeat.moveTo`), and while docked the pilot's Helm flies the whole station.
- **Tests:** `aPilotStaysInTheChairThroughDockingAndRelease`, fault-checked both ways.
- **Seen in a client:** a seated Drone flew the scene ship onto a powered clamp on a station, stayed in the chair with the Helm HUD up, stayed in it when the clamp's power was cut, and flew the released ship off with its own jets.

## No monsters on Earth
- Healed ground is vanilla plains, which has monsters on its spawn list, so they could come at night in dark spots, against the rule that the game has no enemies. Earth now turns them away, and villagers are safe from them. Animals can still come.
- A bed on Earth now refuses as a bed in deep space does, with a line of its own, in place of the rule added with the villagers.

## A test left a launcher firing
- `theSignalFadesTowardsTheEdge` failed the moment new tests moved it to the batch after `theLaunchSceneIsAssembledAndLoadedEvenBuiltTwice`. That test built the launch scene, which fires since it runs at 64 RPM, and left it running, so satellites went on reaching the sphere every test shares. The signal test read a seat's range at tier 1, then the next launch test reset the sphere, and the player stood out of range.
- The scene test now takes its complex down. The signal test's message prints the link, both ranges and the position, which is what found this.

## `asteroid locate` stays in the world
- The command could name a body below the bottom of the world, where no block is ever built, and a `/tp` to one kills you: it did. It now skips those.

## Data Monolith, part 1: the block
- The Data Monolith stands only on healed ground, one to a sector, as the owner chose. It runs on Forge Energy like a Relay, and nine slots hold tributes that a Create funnel can empty.
- **Decided alone:** 40 FE/t and a buffer of 8000; the recipe at Earthfall, 600/450/300/400 dust, 4 Void Alloy and 8 Micro-Alloy Sheet, 5 minutes, a placeholder price.
- For now a placed Monolith stands alone as one block, with a right-click readout. The print, the screen and the villagers come next.
- **Placeholders:** `block/data_monolith.png` and `block/data_monolith_lit.png`.

## Data Monolith, part 4: houses
- A lit, raised Monolith builds its village, as the owner chose: a block at a time while someone is within 96 blocks, and all at once while nobody is. Three houses at first, up to eight as trust grows. A house that loses a block goes back to being built.
- Three designs to start with: a hut, a cottage and a lean-to, as text data files a pack can add to.
- **Decided alone:** a block every 12 ticks, so a house takes a few minutes to watch; 5 minutes from one house to the next; rings of sites round the Monolith, 16 blocks out and then 13 more each ring. Those numbers are in config.
- Nobody lives in them yet. Villagers come next.
- **Seen in a real client:** from 125 blocks off a village caught up on its own, and seven houses stood in a ring round the Monolith at trust 80, with the gap shortened in config to see it quickly. Watching one go up a block at a time is tested, but wasn't seen.

## Data Monolith, part 5: villagers
- One vanilla villager comes to each finished house, as the owner chose, and they don't trade. Another comes a Minecraft day after one dies. Drizzle kills one who wanders past healed ground under the open sky, a point a second, and a roof keeps it off.
- A bed on Earth can't be used. Beds don't work there, and vanilla's answer is to blow up the one you try, which would have taken a house with it.
- **Decided alone:** one villager to a house, and the wording of "They have nothing to trade with a machine".

## Data Monolith, part 7: rocks
- Rocks from the debris belt fall on villages, as the owner chose, about one every four Minecraft days. A rock breaks a little of a house, and the villagers rebuild it. Nothing happens where entities don't tick.
- **Decided alone:** the rate, and that this doesn't thin as sectors heal, so a healed planet still has a reason for the Shield.
- **For the Climate Shield:** the belt that hits bodies, `EarthAtmosphere.beltRocks`, already falls to nothing at 16 of 16 sectors, but the Shield only starts then, and the owner said it ends the belt. That needs a floor until the Shield stands.

## Data Monolith: what the T14's review found
- A typo in a pack's shape would have raised a Monolith for free: an unknown block reads as air, so every empty cell counted as filled. It now reads as Monolith Stone.
- `Monoliths.left` no longer loads a chunk to look at a cell, which matters only for a shape wider than the built-in one.
- **Decided:** a raised Monolith stays raised even if its stones are mined away, as the T14 advised.

## Data Monolith, part 2: raising it
- Set a Monolith down and a ghost shows what is left to fill. Fill every cell with Monolith Stone, and it rises and starts to run, as the owner chose. The shape is 5 by 5 by 24 and tapers, 455 blocks, in a data file.
- You need 6 logs in the Logs tab to set one, and none are used up.
- **Decided alone:** "it also needs other resources" means Monolith Stone: 16 for 30/20/10/20 dust and a Micro-Alloy Sheet, 15 s, so about 29 sheets a Monolith, a placeholder price. Nothing forces the Swarm: a hand can place the stone too. A raised Monolith stays raised if a stone is taken out.
- **Known limit:** on a ship a Monolith has no sector, so it frees its sector and calls nobody until set down. `/setblock` can put a second one in a sector.
- **Placeholder:** `block/monolith_stone.png`.
- **Seen in a real client:** the ghost tapers as it should, the next layer is the brightest, and it vanished when the last block went in and the Monolith rose. Filling it with the Swarm block by block wasn't tried: `/fill` did it.

## Data Monolith, part 6: tributes
- Once a Minecraft day each village leaves food and farm goods in its Monolith's slots, as the owner chose. A wary village gives little and a trusting one six times as much. Void Alloy comes only once trust reaches 60, a 1 in 4 chance a day.
- Farm goods can go straight into Bio-Nutrient Slurry: a Basin takes purified water and two of them, with no carbon or slag.
- **Decided alone:** the tables, the shares, the chance and the trust needed, all data or config; a village makes up at most a week it was unseen; what doesn't fit the slots stays in the village.

## Data Monolith, part 3: trust and the screen
- A raised Monolith opens a screen with its power, the villagers' trust, the village, and its tribute slots. Trust is a line on that screen, as the owner chose, with a word for it: wary, watchful, warming or grateful.
- Trust rises with each sector healed and each day the Monolith has stood. It sets how many houses a village may hold, from 3 to 8.
- The Monolith's block ends up buried in the middle of its base, which only a real client showed, so every stone of the shape now stands in for it: right-clicks, funnels and cables all reach it through any stone.
- **Decided alone:** 5 trust a sector and 1 a day, so 16 sectors alone reach 80, and the four words. Those numbers are in config.
- **Seen in a real client:** a right-click on a stone opens the screen, and it shows the power, trust, village and tributes.

## Ore Prospector, part 2: the marker and the ping
- Each ore is a dot on the HUD in its map colour, and the nearest eight carry a name and distance. A ping follows the nearest and quickens from every 3 seconds to every 0.4 as you close in.
- **Decided alone:** dots for every ore and labels for the nearest eight, the ping's speed and pitch, and a client config to turn it off, since a rich field would otherwise ping all the time.
- **Placeholder:** the ping is a vanilla note block behind our own sound event, `prospector_ping`.
- **Seen in a real client,** with Sodium and the other performance mods: at a silicate giant it marked rich rock, gold, zinc and copper, and Void Alloy at 103 m through the rock, each in its own colour, with the "Prospector ping" subtitle. Taking the sensor out cleared the marks and the ping at once.

## Ore Prospector, part 1: the scan
- The Ore Prospector is a sensor that finds the nearest block of each ore within 128 blocks, through any rock, once a second, and sends it to the client. The HUD and the ping come next.
- **Decided alone, against the letter of the owner's answer:** one mark for each ore, not one nearest vein in all. Void Alloy lies deep in rock whose surface is full of common ore, so the nearest of all could never be it.
- **Decided alone:** Expansion milestone and 40/30/20/30 dust for 90 s, a placeholder price; `asteroids.prospectorRange` 128; no power cost, and nothing in low power. Rich rock counts as a vein.
- **Limit:** it reads loaded chunks of the level, so a loose piece of rock that has become a ship isn't marked.
- `/void_reclaimer debug prospect` shows the marks and the time a scan took.
- **Placeholder:** `item/ore_prospector.png`.
- **Measured in a client:** about 3 ms a scan, once a second, at the centre of a giant 237 blocks wide, with `debug prospect`; about 8 ms the first time, before the code warms up.

## A test shared a plot
- `aRelayGoesWithItsShip` failed once: it goes on ticking the block a removed ship left behind, and another test's ship had taken over that plot, so the block wrote its row for that ship. The test now has a batch to itself. It can't happen in play, where the old block has gone by then.

## A light ship gives way
- A crash into a ship now costs what the body really loses: of the speed the two closed at, about the ship's share of the two masses (`ShipPushMath.bodyLoses`). A light ship gives way and hurts little, and a heavy one is still like hitting a wall.
- An off-centre hit turns a ship less: `ships.bodyPushSpin`, 0.25, is the share that acts where the hit lands, and the rest goes through the middle. One hit had spun a light ship at 422 degrees a second.
- One hit gives a ship at most `ships.bodyPushMost`, 0.25, of the speed the two closed at. Only light ships reach that limit, so a hard landing no longer throws a balloon, and pushing a heavy ship is unchanged.
- **Decided alone:** both numbers are first guesses, in config.

## Ore veins, part 1: the rock
- Thirteen new asteroid blocks and Void Alloy, with nothing generating them yet. `void_reclaimer:asteroid_vein` is a new datapack registry: each vein names its block, the rock kinds it runs through, the smallest asteroid it appears in, how much rock it fills, how wide its lumps are and how deep it starts.
- **The owner's calls:** every ore in different asteroid types and sizes. Iron is in metallic rock of any size, copper in silicate, coal in carbon, zinc in large silicate, lead in large carbon, lithium in large ice, nickel in big metallic and gold in the biggest metallic or silicate. Void Alloy lies deep inside giants only, and every kind of rock has its own rich vein.
- **Decided alone:** those pairings, sizes and amounts are first guesses, and all of them are data. The textures are placeholders: the rock with flecks of the ore's colour.

## Ore veins, part 2: the veins generate
- New chunks of deep space now have veins. `AsteroidVeins` works out from the body alone which vein a block belongs to, so the Prospector will be able to find one without loading a chunk.
- A vein's `share` is a measured amount of the rock: noise bunches round the middle, so the threshold comes from a table measured for this noise.
- Chunks already generated keep their plain rock.

## Ore veins, part 3: mining them
- Only the Mining Laser takes ore whole, as the owner chose: it drops the raw ore. The Drill and the Harvester grind ore to dust. `ToolModuleType.takesOreWhole` says so, so an addon's tool can do it too.
- Rich rock gives 5 times the dust when ground (`asteroids.richRockDust`).
- A mining Helper Drone leaves ore alone. It took blocks as items, so it would have carried ore off whole and let a Laser take raw ore from a placed block. It still takes rich rock whole, as the Harvester does.
- A block a pack tags `asteroid_ores` breaks with no drop under any other tool even if it isn't our rock, and gives no dust.
- **Decided alone:** ground ore gives the same dust as plain rock, a block taken whole doesn't count toward a fracture, as the Harvester's never has, and a crash can still knock raw ore loose.
- **Open, the owner's call:** Create's Mechanical Drill passes no player, so it fires no break event and takes ore whole.

## Surface veins reach the surface
- A real client showed giants with bare skins: `AsteroidVeins.at` kept every vein inside the smooth shape, and surface noise pushes rock out past it, so veins stopped short of every bulge. A vein with no depth now goes all the way out. New chunks only: rock generated since #393 keeps what it has.
- Seen in a real client: a silicate giant now shows its veins plainly. A metallic giant still looks nearly bare from 30 blocks, because the iron and nickel flecks in the placeholder textures are thin and as bright as the rock around them.

## Ore veins, part 5: what Void Alloy is for
- Mk IV cores and every Titan section now take Void Alloy, as the owner chose: 2 for the Mk IV Core, 3 for the Solar Core, 8 for the saucer, 3 for the bridge, 2 or 1 for the rest, and 13 for the Titan Core Kit. The Climate Shield takes it when it is built.
- **Decided alone:** the amounts, which are first guesses in recipes a pack can change, and that the Titan shell takes none of its own, since the three sections it needs already did.
- **A cost of this:** a blueprint never takes a player's items, so it can't queue these parts. They are queued by hand.

## `/vrphoto face`: done
- Turns your own view by yaw and pitch without a teleport, for client tests. Added for the real flight round a moving ship: a `/tp ~ ~ ~` to turn moved the body many blocks each time.

## Wreck Finder: home, the death marker and low power: done
- While you fly a shell, the Finder marks your home body too, in pale green, at the place you left it.
- The wreck the death marker points at no longer gets a second dot from the Finder on top of it.
- In low power it marks nothing, like the other sensors that need power.
- **Tests:** `aFinderMarksShellsWhereTheyAreAndNotTheGone`.

## Cosmetics are for a Ship: done
- The Drone, Mech, Shuttle and Titan are drawn as one whole model, so Brass Trim and the Cogwheel Crown had nowhere to show. They now refuse both at install, and the Body tab says why on hover. A Ship takes them.
- It is data: the tag `#void_reclaimer:modules/trim` and the chassis field `"trim": false`, so a pack's chassis takes trim unless it says otherwise. Running Lights are not trim and work on every body.
- A body that wore one before this keeps it until a section changes, when it goes back to the inventory.
- **Tests:** `onlyAShipWearsTrim`, fault-checked. **Seen in a client:** on a Drone's cosmetic mount Brass Trim is greyed out and says why, and Running Lights still say "Click to install".

## Earth's sky is drawn at last
- The dome on ruined Earth has never been drawn, since the Act III slice: its quads faced away from the camera and were culled, so all three sky eras showed the plain fog colour. It's drawn now, and each era has the gradient it was given: rust brown, grey-blue with clouds, and a deep blue.
- The sun was drawn over the sky as a black square, because its texture is black where it isn't sun. It now adds light, as vanilla's does. Nobody had seen this because of where the sun was at the times anyone looked.
- Found by accident, while the Climate Shield's shimmer would not show. `SkyLook`'s colours are as they were written, and they haven't been judged by eye until now.

## The Helm warns before a ship runs dry: done
- RCS Jets stay as they are, as the owner chose: a ship needs a power source. The Helm's ENERGY and FUEL rows now turn amber and say LOW under a quarter full (`helmLowSupply` in the client config), and red at empty as before.
- **Tests:** `PilotHudLayerTest`. **Seen in a client:** at a `helmLowSupply` of 1.0 the rows read LOW FUEL and LOW ENERGY 8.6k/12k FE in amber.

## One way to find a ship's Helm: done
- Crossing a portal and docking each had their own search for the Helm nearest a place. The portal now uses `Ships.helmNearest` too, which reads the plot's block entities and does not walk every block of the ship.
- A Helm more than 8 chunks from the plot's centre is now out of the search, as it already was for docking and thrusters: its pilot still crosses, standing where the seat was, not seated.
- **Tests:** the Aeronautics suite's portal tests.

## The HUD says when a body is falling: done
- Past 8 blocks a second down, the flight HUD says FALLING in red, not HOVER. A Mech that walks off a ledge has its thrusters off and had no line at all: it now says FALLING: SPACE FOR THRUSTERS.
- **Tests:** `FlightPhysicsTest.onlyAFastDescentIsAFall`. **Seen in a client:** a Mech dropped on Ruined Earth: the line sits centred above the hotbar, and Space fired the thrusters.

## R on your own item shows its recipes: done
- On the Inventory tab, R over an item now reaches JEI, which shows how that item is made. Anywhere else on the tab it still opens the Replicator. The screen took the key first, so JEI never saw it.
- **Seen in a client:** R over Brass Trim opened its Replicator recipe in JEI.

## A key picks the ore the ping follows: done
- K walks the Ore Prospector's ping through the ores in reach, nearest first, and back to the nearest of any kind, which is where it starts. The HUD says "Ping follows ..." while one is picked, and a picked ore with none in reach makes the ping wait for one.
- **Tests:** `OreProspectorLayerTest`. **Seen in a client:** with iron and copper ore in reach, K said "Ping follows Iron Asteroid Ore" on the HUD. The test client has no sound, and `OreProspectorLayerTest` covers only the order K walks, so the ping keeping to the picked ore is unheard: read in the code only.

## Climate Shield, part 3: charging
- A raised pylon takes 64 Shield Cells, then a shaft charges it, and when the fourth is full the Shield goes up by itself.
- **Taken from the first options on the Shield's page, unanswered when this was built:** Shield Cells stack to one and each pylon needs 64, so an airship is the quick way; one Minecraft day of turning shaft, waiting if it stops, all four at once; it finishes by itself.
- **Decided alone:** a Shield Cell's recipe, two for 120/90/60/90 dust and a Void Alloy, which is how the Shield takes Void Alloy: 128 for the planet. The stress, 16,384 SU at 128 RPM, is what makes a Quantum Receiver the way to turn one. Nothing checks where the shaft comes from.
- **Placeholder:** `item/shield_cell.png`.

## Climate Shield, part 4: the sky and the villagers
- While the Shield stands, faint bands of pale green drift high in the sky, the lasting mark the owner asked for. For half a Minecraft day after it goes up, villagers walk out to their Monolith.
- **Taken from the first option on the Shield's page, unanswered when this was built:** they gather at the Monolith, and no more than that.

## Climate Shield, part 2: the pylons
- Four Shield Pylons, one in each corner sector, once every sector is healed and a Data Monolith stands, as the owner chose. Each is raised like a Monolith, from a ghost, with Pylon Stone.
- **Taken from the first options on the Shield's page, unanswered when this was built:** built like the Monolith, 7 by 7 by 40, anywhere in a corner sector.
- A shaft needs to reach the pylon's block, buried in the base, so a shape can now leave cells open: there is a tunnel in from each side.
- **Decided alone:** a placeholder price at the Restoration milestone, 800/600/400/500 dust, 8 Void Alloy and 16 Micro-Alloy Sheet, and Pylon Stone at 16 for 40/30/20/30 dust and a sheet.
- **Placeholders:** `block/pylon_stone.png`, `block/shield_pylon.png`.

## Climate Shield, part 1: what it ends
- The Shield's state: it can start with 16 sectors healed and a raised Monolith, and up, it ends storms and the debris belt over Earth, as the owner chose. Nothing builds it yet: `/void_reclaimer debug shield up` puts it up.
- The belt used to fade to nothing at 16 sectors, before the Shield could start. It now keeps 15% (`earth.beltLeft`) until the Shield stands, so the Shield ends something you can feel.
- The milestone `climate_shield` and a log that points onward are the hook for the next act. **Decided alone:** the log's words, in `ModLangProvider`, for the owner to change.

## An unnamed ship in the facts panel: done
- The "Client sees" line of a debug photo said "null" for a ship with no name. It now says "a ship".
- **Tests:** `ShipGapTest`.

## A key hides the Signal Mapper's map: done
- M hides or shows the map on the HUD, and the choice stays over a restart (`signalMap` in the client config). The key does nothing without a Mapper fitted.
- **Seen in a client:** M hid the map with "Signal map off" and brought it back.

## GameTests at a held tick rate: done
- `tools/gametest.sh --tick-rate N main|aero [filter]` (or `-PgametestTickRate=N`, or `VR_TICK_RATE=N`, which reaches `tools/restart-test.sh`) holds a GameTest run at N ticks a second. A GameTest server otherwise never waits between ticks, about 4 ms each when idle, and a test's timeout is in ticks. A run that doesn't ask goes exactly as fast as before.
- It shows tests that only pass because the server is fast. It can't show a test racing background work, as the relay test was: a slower tick gives that work more time, not less.
- **Tests:** `GameTestFilterTest`. **Seen:** one test took 1,988 ms held at 20 and 317 ms plain, for the same 37 or so ticks.

## Print mode for ghosts
- With a ghost in reach, holding right-click with the Swarm fills its next cells by itself, as the owner chose: no aiming and no strays, fed from the offhand and then the pack. The T14 found that placing by aim would make four pylons 40 to 75 minutes of clicking, and that a click on stone fell through to placing by hand.
- When the offhand runs out, the Swarm refills it from the pack, for any block.
- The ghost looks at what's left five times a second rather than every frame, and above the layer being filled it draws only the skin, for a pylon's 2,571 cells.
- A click on a block with a block entity still uses it, so the Monolith's screen and a chest open as ever beside a ghost, and sneak still builds by aim.
- From the T14's review in a real client: printing no longer seals in a body standing in the footprint, a block in a ghost's way is named instead of giving wrong advice, a print that places nothing wears no tool, and the Swarm takes the nearest ghost. `debug village` lists the cells in the way.
- **Known issues:** near a ghost, a click on a block with no block entity or menu, such as a lever, a door or the top of a Helm, prints instead: change tool. One pylon's prints wear a section down to its 1% floor. Only vanilla's own checks can refuse a printed block, since `BlockItem.place` fires no `EntityPlaceEvent`, the same as the Swarm's other building.
- **Decided alone:** 2 cells a use, about 3.3 blocks a second measured and 13 minutes a pylon; a reach of 16; a wrong block in a cell stays until the player clears it. All config but the last.

## The whole chair answers a click: done
- A right-click anywhere on the Helm's chair now sits you in it, not only on its base. The chair is nearly two blocks tall, and a look only reaches the blocks it passes through, so the block above holds an invisible top with no collision, no item and no drops (`ship/HelmTopBlock`).
- Bodies still only meet the old base, a seated pilot's look goes through the chair, and mining the top mines the chair. A Helm grows its top within a second wherever the block above is air, so chairs in old saves get one, and any block can take its place.
- No CC peripheral: the top has no state or actions.
- **Tests:** `HelmChairGameTests`, fault-checked. **Seen in a client:** on the test ship, a click on the back of the chair seated a Drone. Seated, three seconds of mining left the chair whole. A Drone and a Mech flew through the top with no change of speed or line, and the old base still stops a body at Helm height.

## A flaky relay test: done
- `aRelayListOutlivesARestartBeforeRestart` failed once on CI with "the relay never reached the list". The test charged a relay with 75 ticks of energy, then waited for a ship to assemble, and only then looked for the relay's lit row. A normal run gets there at 33 ticks. A slow one spent the 75 on the ship's plot starting to tick, so the relay had gone dark and no wait could pass. An extra 50 ticks there gave the same failure every time. The game was right; the test now charges the relay last.
- **Tests:** the same delay passes after the change, and `tools/restart-test.sh main aRelayListOutlivesARestart` passes without it.

## The Climate Shield, to the owner's answers
- Pylons are 9 by 9 by 60, 2,571 blocks. Pylon Stone now comes 64 to a batch, so a pylon takes about 40 batches rather than 160.
- A pylon also takes 32,000 mB of Bio-Nutrient Slurry, through a pipe on any stone, before it can charge.
- The Shield no longer rises by itself. Once all four are full, a right-click on any pylon, or the button on any Monolith's screen, raises it.
- Villagers leave a log in their words, the milestone `shield_thanks`.
- **Decided alone:** the slurry amount and the batch size, in config and recipe. Void Alloy goes in through the Shield Cell's recipe, not as a third supply of its own. The log's words are for the owner to change.

## A Charging Pad for dark bases: done
- `charging_pad`: a half block that charges Helper Drones nearby on Forge Energy, for a base the sun can't reach. It costs a fraction of a Station Core and reaches 8 blocks, against the Core's 32. It pays 10 FE a tick for each drone it charges, so an idle pad costs nothing, and two pads in reach of one drone charge it once. A pad on a moving station works, since the pad looks for the drones. Right-click reads it, and it has a CC peripheral.
- **Placeholders:** `block/charging_pad_top.png`, `block/charging_pad_side.png`, listed in `docs/art/ASSETS.md`.
- **Prices are placeholders:** 45 dust and 30 s at the Expansion milestone, with the Helper Drone.
- **Seen in a client:** the half block and its art, and the right-click line. Not seen: a real drone charging at one in a client; the GameTest covers that.
- **Tests:** `aChargingPadChargesADroneAndPaysForIt`, `theChargingPadIsAPeripheral`, four faults caught, each by its own line.

## Low drones fly off to charge: done
- Below 20% a Helper Drone leaves its job for the nearest Station Core or Charging Pad with power within 128 blocks, stops inside its reach and goes back at 90%. The job keeps its phase and cargo and takes up where it left off.
- It isn't a new phase in each job, as the plan had it: a trip sits on top of the job, so `Ferry`, `Mining` and `Collecting` don't change, and nothing new is saved. A drone that loads low just sets off again.
- If the pad runs dry, unloads or is broken, the drone goes back to work. With nowhere to charge it works on as before, slowing down.
- **Tests:** `aLowDroneGoesToAPadAndBackToItsJob`, `aLowDroneWithNowhereToGoKeepsWorking`, `aLowDroneStopsAtAStationCore`, `HomeTripTest`, five faults caught.
- **Not seen in a client:** the tests fly a real drone on a real server, but nobody has watched one.

## GameTests with slow chunks: done
- `tools/gametest.sh --chunk-delay N main|aero [filter]` (or `-PgametestChunkDelay=N`, or `VR_CHUNK_DELAY=N`, which reaches `tools/restart-test.sh`) makes chunks slow to finish, so a test that needs one within so many ticks fails every time, and not one run in fifty. A chunk's main-thread tasks wait for every Nth tick, and all that are queued run then. Sable makes a ship's plot chunks itself, so they never pass that door: those don't tick for their first N ticks. A run that doesn't ask is unchanged.
- **Seen:** with the relay test's old race put back, a delay of 80 failed it both times, with the same message and the same 301 ticks as CI. Without a plot delay it passed at any setting, which is how plot chunks turned out to be separate. The fixed test passes at 80.
- **At a delay of 40:** 3 of 582 main tests and 15 of 87 Aeronautics tests fail. `chunkTasksAreNotLimitedToOnePerTick` has to, since it tests what the delay holds back. The rest are listed in the PR: tests that look for an entity or measure a ship after a fixed wait.
- **Tests:** `GameTestFilterTest`.

## Blocked ghost cells show red
- A cell with something in the way now draws in red just outside the block, as the owner chose, where the ghost box used to sit hidden inside it. Every layer shows them, not just the one being filled, since a block on a high layer stops the structure rising just the same. Seen in a client on every side of two blocks. They draw before the ghost, because `debugFilledBox` writes depth and the ghost's skin would hide them.

## Two tests stop relying on quick chunks: done
- `breakingTheSpireDropsItsCatalysts` and `aBodyLostInTheVoidLeavesAWreckTheVoidCannotTake` looked up an entity after a fixed short wait, in a chunk that may not tick entities yet, so an entity there isn't found. Both could fail on CI. `inEntityTickingArea` now takes a level, the wreck test uses it, and every test in `SpireCostGameTests` waits for its chunk the same way.
- **A correction to `relay-test-race` in `PROGRESS.md`:** it says a slow run spent the relay's 75 ticks "on the ship's plot starting to tick". That is more than was seen. What is known is that the ship step ran late. A plot chunk comes up at once normally, and Sable makes it itself, so the late step on CI may have had another cause. Charging the relay last removes the race either way.
- **Still fail at `--chunk-delay 40`, left for now:** 15 Aeronautics tests that measure a ship over a fixed window, so a ship whose blocks start late looks like a ship that didn't move. `aChemicalThrusterPushesItsShip`, `anIonThrusterPushesItsShip`, `anRcsThrusterPushesItsShip`, `anOffCentreRcsThrusterTurnsItsShip`, `aThrusterShipClimbsAgainstEarthGravity`, `aBioEngineClimbsOnSlurry`, `aPropellerPushesHarderInThickerAir`, `aGyroscopeTurnsAShipWithNoThrusters`, `aGyroscopeTurnsATiltedShipAboutItsOwnAxis`, `aSeatedPilotPressingForwardMovesTheShipAhead`, `theRollKeyRollsTheShipThatWay`, `theHelmReadoutFollowsTheShip`, `theChairsTurnGoesOutWithTheHelm`, `theShipSceneIsReadyToFly`, `aPoweredClampDocksATouchingShipAndReleasesItWhenUnpowered`. `chunkTasksAreNotLimitedToOnePerTick` fails there too, as it must: it tests what the delay holds back.

## The Logs tab scrolls
- It showed the first five logs and could not scroll, so anything after the fifth milestone could not be read. It now scrolls with the wheel, shows where you are, and opens on the newest.

## A pipe reaches a pylon down a tunnel
- From the T14's end-to-end run on a real Receiver: a pipe on a Pylon Stone shows connected and delivers nothing, because Create's pump only looks for a fluid handler at a block entity. Slurry now goes down a tunnel into the pylon's own block, which the T14 measured at 32,000 mB in under 16 s. The stone no longer offers a fluid handler, so it can't look as if it works. Funnels on a stone are fine: items have no such check.
- Only two of a pylon's tunnels take its shaft, depending on which way it was placed. With no shaft turning it, the readout says which.
- The readout is shorter, since it ran off both edges of the screen.
- `/void_reclaimer debug pylon`, the T14's idea: everything a right-click leaves out, with the live speed, since the saved one stays at 128 while overstressed.
- **Seen by the T14 on a real Receiver:** the shaft down a tunnel at exactly 16,384 SU, 64 Cells by funnel from a chest with the other 17 left waiting, and the sky bands. The GameTest here runs a real pump.

## Relics: the archive
- A raised Monolith has an archive slot. A Data Core, or four Data Shards of a kind, decodes into one log in about five minutes, on the world's clock, so you can leave with the chunk unloaded. While it is loaded, a dark Monolith pushes the finish back, so power matters. Any raised Monolith will do.
- From the T14's review: a shift-click on a dark Monolith changed a slot's stack without marking the block entity, so a chunk unload could lose shards or duplicate a stack. Tribute slots have had this since they were built. Both kinds now write back through their handler. A broken Sealed Core now leaves its shard however it broke, a Create drill or a blast included, and the screen's log count can't read past the total if a pack removes a log.
- A log is a milestone with a new `log_decoded` criterion, so it comes with a toast and joins the Logs tab, and a pack adds one with a data file.
- All ten drafted logs are in, by kind and in story order: seven from ship wrecks, two from AI wrecks. "What We Tell the Children" can't be in a wreck, so it is a `village` log, from shards a trusted village now and then leaves in a tribute.
- **Written for the owner to change:** the last log, "Still Calling", once every other is decoded: a signal on the band the ships used, still asking whether it is safe to come back. It is a hook, and nothing in the game follows it yet.
- A core of a kind with nothing left stays in the slot, and the screen says so. With ten logs and a wreck every 2,000 blocks, a long game will find more cores than logs.
- **Decided alone:** a 1 in 4 chance of a shard in each trusted tribute, and that logs are the world's and not a player's.

## Relics: artifacts
- Parts from wrecks with a tier and rolled traits, as the owner asked. Any tool, thruster, core, storage, sensor or body section but a frame can be one.
- Five tiers: Worn, Sound, Fine, Exceptional and Ancient, which only huge wrecks give. A tier sets how many buffs it has and how strong they are, and debuffs come by chance, as the owner chose. Ten buffs and ten debuffs ship, as data, and the owner asked for more than the five of each on the page.
- A part's stats live on its stack, so an artifact's are simply rolled into them, and every rule of the body picks them up. An artifact carries its numbers as rolled.
- **Decided alone:** the numbers, the odds of each tier by wreck size, 45% for a debuff twice over, the five extra buffs (Mighty, Swift, Capacious, Sturdy, Sunlit) and debuffs (Leaky, Sluggish, Cramped, Frail, Shaded), Ancient as the top tier's name, and that frames and cosmetics can't be artifacts.
- Tool traits work, traits show once a part has been fitted, and using one in the hand twice within three seconds breaks it down for half its recipe's dust, plus Void Alloy from Exceptional up, as the owner chose. A close look at an unfitted part's stat lines can still guess its traits.
- **Decided alone:** a second use to confirm, since sneak isn't there in flight; 1 Void Alloy for Exceptional and 3 for Ancient; an unstable tool misfires 5% of uses and costs nothing when it does.

## Relics: beacons
- A wreck blinks a dim amber point every five seconds, in its real direction, from up to 2,500 blocks off, far past the render distance, so with a wreck in every 2,000-block square there are usually a few to pick from.
- It goes dark when its core is out, or for a wreck with no core, when a locker is opened. `relic near` says which are dark.
- **Decided alone:** the amber colour and how often it blinks, and that a wreck stops blinking once you are within 40 blocks.

## Relics: the blocks and items
- The blocks a wreck is made of: Old Hull Plate, Old Seat, Old Casing, Dead Array, Old Locker and the Sealed Core, and the items Data Core, Data Shard and Scrap. None is made in the Replicator: they come only from wrecks. Nothing places them yet.
- The locker is a plain 18-slot container filled from a loot table on first look, and takes Create funnels and CC's inventory peripheral through the item capability. No peripheral of its own, and none for the Sealed Core, since saying what it holds would spoil finding out.
- **Placeholders:** the textures of all six blocks and all three items.
- **Decided alone:** the names, and that any block in a wreck drops itself except the Sealed Core.

## Relics: crashed on Earth
- Ships that never got off: a skiff or a transport lying half in the ground, more damaged than those in space. About four on the planet, since it is only 1,024 blocks across, each in its own 512-block square and clear of the arrival ground.
- Beacons, the Relic Scanner and `relic near` work on Earth with no change, and a design now says where it lies in `dimension`, which defaults to deep space.
- **Decided alone:** only ship wrecks lie on Earth, at 50% damage, and two designs.

## Relics: wrecks in deep space
- One wreck in every 2,000-block square, worked out from the world seed alone (`relic/RelicField`), so nothing is saved and a chunk needs to ask only about its own region. They lie within 160 blocks of spawn's height and never within 400 blocks of spawn.
- Designs are a datapack registry, `void_reclaimer:relic`, and two shapes ship with it: a hollow ship with a deck, bulkheads, seats, engines and fins, and an AI's shell with arms ending in sensor dishes. A design's palette says what each part is made of, so a small wreck has no core by leaving it out, and the two "unclear" designs put an AI's parts on a ship's frame and the reverse.
- Random damage tears holes through a wreck and scatters the rest, and never touches lockers or a core. At the built-in 35%, about 55% of a ship is left.
- Wrecks are written after the rock, so one can lie inside an asteroid.
- Debug: `/void_reclaimer relic near` and `relic build <design>`.
- **Seen in a client:** a transport, an ark and an overseer, built by command. A wreck in a generated chunk is tested headless, and not yet flown to.
- **Decided alone:** the ten designs and their sizes, medium from 2,500 blocks out, large from 6,000, huge from 12,000, and two "unclear" designs. The lockers hold only scrap and metal for now.

## Relics: the old parts
- All six the owner picked, each taught only by a schematic and made in the Replicator with Void Alloy: Runaway Thruster, Ark Cell, Cargo Hold, Cutting Torch, Mind's Eye and Seed Vault. `docs/design/relics.md` has what each does.
- **Placeholders:** all six textures, and every price.
- **Decided alone:** the numbers past the owner's page; a Mind's Eye works as a Prospector at twice its range and sends a scanner's marks every 5 seconds; a Seed Vault means twice as fast; and which wrecks teach which.

## Relics: salvage and loot
- The Salvage Tool cuts a Sealed Core out whole as a Data Core, keeping its kind. Anything else breaks it and leaves one Data Shard.
- It breaks a wreck's other blocks for dust, from a new data map, `void_reclaimer:salvage_value`, since they have no recipe to refund. Scrap has a value in the same map, and using it breaks down as many as fit whole, so none of it is wasted.
- One locker of each wreck holds its prize, so the owner's "1 to 3 Void Alloy, up to 8 in the biggest" is what a whole wreck gives, however many lockers it has. A design says its prize in `prize`.
- **Decided alone:** a small wreck's prize is 1 or 2 shards of its kind and a 1 in 4 chance of one Void Alloy; large wrecks give 2 to 5 alloy. Every dust value is a placeholder: a hull plate is worth 3 dust, so a 450-block transport is worth about 1,300.

## Relics: the Relic Scanner
- A sensor that pings up to 12,000 blocks on its own key (J), and marks the nearest wreck of each size on the HUD, which a beacon can't tell you: a beacon says where, and this says how big.
- Expensive, as the owner asked: 4 Void Alloy to make, then 40 energy a ping and a minute between pings.
- **Placeholders:** its texture, and it borrows the Ore Prospector's ping sound.
- **Decided alone:** all the numbers, that the ping is on a key since it costs so much, and that it comes at the Expansion milestone with the Ore Prospector.

## Relics: schematics and paints
- One medium wreck in three holds a schematic, and every large or huge one, as the owner chose. Used once, it teaches for good. It comes up as something you don't know yet, and once you know all that wreck could teach, as Void Alloy.
- What it teaches is a milestone with a new `taught` criterion that nothing else can reach, so a recipe or a look asking for it comes only from wrecks, and a pack adds one with a data file.
- The four hull paints the owner picked: Fugitive Rust from ship wrecks, Ark White from the very biggest, Mind Black from AI wrecks, and Hazard Stripes from any.
- **Placeholders:** the schematic's texture and all four paints.
- **Decided alone:** a schematic stacks to one, and a funnel at a locker picks from everything, since nobody is looking.

## A rider keeps up with a fast ship: done
- A client doesn't tick an entity in a chunk it hasn't got yet, and only a vehicle's tick moves its rider, so a ship that outran its chunks left its seat behind and the pilot with it. The camera already went by the hull, but the body, its reach and what it hit did not. `client/RiderTicks` now ticks by hand whatever the local player rides, if the world skipped it.
- **Seen in a client, on the T14, flying a real seat with a probe:** 100 blocks a second, the Helm's cap, was clean before and after. At 150 the pilot fell up to 26 blocks behind the Helm and the client slowed to about half its ticks. With this the gap stays at the seat's own 0.36, but for a 7.6 once as the ship set off, and the client's ticks hold. At 300 the server itself can't keep up, and that isn't this.
- **Not covered:** only the local player's vehicle. A body on a deck has no vehicle, and I have no good test of one in a chunk that hasn't arrived yet. Other riders on a client still wait for their chunk.
- **Tests:** `RiderTicksTest`.

## The search for a ship's block entities has no limit
- `Ships.blocksOf` stopped 8 chunks from the plot's centre, so on a very long ship a Helm out there lost its seat at a portal and a thruster went dark. It now walks the ship's own loaded chunks, as `StationAssembly.blocksOf` does, as the owner chose. Thrusters, docking and Helm seats all go through it.

## Aeronautics tests wait for a ship's blocks
- **`AeronauticsGameTests.whenAboardTicks`:** runs what comes next a set number of ticks after every chunk of a ship with block entities in it is ticking. Sable makes those chunks itself and they can start late, so a test that measured from assembly read a late start as a ship that didn't move. It asks the same `LevelChunk.isTicking` a block entity's ticker does, through `mixin/LevelChunkInvoker`, so `tools/gametest.sh --chunk-delay` holds it back too.
- **The 15 fixed-window tests and 2 more now use it:** the 15 listed under "harden-entity-tests", and `aSeatedPilotYawsWithTheArrowKeysAndNothingHappensWithoutKeys` and `theMouseStillTurnsAShipUnderFullThrust`, which only showed at a delay of 80. A pilot's keys and a shove now start once the ship runs (`holdShip`).
- **A late ship over Earth starts from where it was built** (`RuinedEarthShipGameTests.whenAboardTicksAsBuilt`). Gravity doesn't wait for its blocks and the air thickens on the way down: at a delay of 40 `aPropellerPushesHarderInThickerAir` measured 27.6 blocks in thin air against 18.7 on time, and put back at its height 17.6.
- **Checked:** `--chunk-delay 40` and `--chunk-delay 80` on the Aeronautics suite, and a plain run. The wait is real: `theRollKeyRollsTheShipThatWay` takes 176 ticks plain and 216 at a delay of 40. Each of the 15 failed at 40 before this change, which is the fault check.
- **Known issue:** the "Run `--chunk-delay 40`" idea at the top of `PROGRESS.md` still says 15 Aeronautics tests fail it; that line is out of date from here on.

## Art drop checker
- `tools/art/inspect_drop.py FILE...` checks every file of an art drop. For a Blockbench model: its facts, whether it converts, whether the mod already has it (the same boxes at some scale, and which animations match), a rig check against the body rigs whose bones it mostly has, and a preview. For an image: its pixel grid and true size, any pink 9-slice guides, every sprite cut out at true size, and each guided panel written without its guides. The whole 2026-11-03 drop goes through in about 5 s and gives the same answers as the check by hand. Test: `tools/art/test_inspect_drop.py` (in CI), with each of its four checks broken once to see the test fail.
- `bbgeo.preview_png` at zoom 1 drew nothing and failed (`zoom // 2` was 0); it now draws the views at their own size.
- `docs/design/art.md` records the owner's picks for the 2026-11-03 drop.

## The mod logo as a one-line banner
- The owner asked for a bigger logo. NeoForge's mod list fits the logo into a box 50 GUI px tall and as wide as the info panel (`ModListScreen.InfoPanel`, `blitInscribed`), so a square logo can't be more than 50x50.
- `logo.png` is now a 500x100 banner. "VOID" and "RECLAIMER" are lifted from the owner's square logo and set side by side on its own starfield. The letters' outline colours never appear in the sky, so the sky around each word is cleared by a fill from the word's edge. In the client at GUI scale 2 it shows at 250x50 GUI px, five times the old area, at one screen pixel per art pixel. It is pixel-exact again at GUI scale 4, the default on a 1080p screen, and slightly uneven at scale 3. The square original stays in the owner's art for a Modrinth icon.

## Art drop of 2026-11-03: the mod logo
- The owner's "VOID RECLAIMER" pixel logo is the mod list logo: `src/main/resources/logo.png`, cut from the 1024 px original at its 4x pixel grid to 256x256, with `logoFile` and `logoBlur = false` in `neoforge.mods.toml`, so the mod list draws it sharp (checked in the client, NeoForge 21.1.265).
- `tools/art/asset_list.py` takes a row path from the repo root (`src/...`) and has an "owner art" status for art the owner hands over directly; the `mod_logo` row now reads it.
- The rest of the drop (three GUI kits and fifteen Blockbench models) waits on the owner's picks. The Mech model in the drop is the one already in the mod: the same 64 boxes, bones and 9 animations at the mod's scale of 0.39.

## Art: the Solar Core's model on the body
- The owner's "solar cell module" (art drop of 2026-11-03) is the model of every Solar Core, Mk I to IV, which drew nothing on the body before: `geo/module/solar_core_mk1..4.geo.json`, converted by `bbgeo` into the module skeleton and fitted to 4 px like the other cores, with RD's texture and an empty accent mask to paint. The panel's bone is turned a quarter turn so its cells face out from the mount; RD built the panel tilted on two struts, so it stands off the chest at an angle. Checked in the client on a Mech with a Mk II (the Mech takes no Mk I): `body preset Dev mech`, `body fit Dev void_reclaimer:solar_core_mk2`, `/vrphoto sheet`.
- The four tiers share one model for now; a tier can get its own look later without code.

## Breaking an artifact down: three faults from the T14's review
- The Void Alloy could vanish. Breaking a part down freed its hand slot, the alloy landed there, and vanilla then cleared the hand because the part's stack was empty. It lost every alloy with slot 1 in hand and nothing else carried, and with a full pack.
- One long press could break a part: a held button repeats every 4 ticks and each repeat counted as the second use. Uses within 8 ticks are now one press, so a hold never confirms.
- The ask carried to the next part in the hand. It's now about that part alone, and it is no longer saved.
- `TestPlayers.use` runs vanilla's whole `useItem`: the old test called `Item.use` and couldn't see the first fault.

## Debug tools for artifacts
- **`debug artifact <item> <tier> [traits]`:** gives you an artifact, with the traits you name or rolled ones, and says what it made. `Artifacts.make` is the part of `roll` that builds the stack from chosen traits.
- **`ItemCensus` keys on components:** a kind is the item with its components, so `link census` shows an artifact swapped for a plain part. A stack that isn't plain shows with a mark after its id. A section that wears between two counts now shows as a change too.

## Artifacts in recipes and Blueprints: two faults from the T14's review
- The Replicator took an artifact as an ingredient, even with a plain part further along the pack. It now never spends one, and only `titan_neck` and `titan_bridge` were exposed so far.
- A Blueprint said it had an artifact in the pack and then reported it missing, because it counted by item and looked by exact match. Used sections had the same split. It now looks by item: a plain part first, then a used one, then an artifact.

## A found part follows its item
- The T14's idea. An artifact copied its full stats onto the stack, mounts and rows included, so a balance change missed every part already found. It now keeps only its multipliers, and they go on the item's own stats as they are read, in `Parts`.
- A part rolled before this keeps the finished stats it carries, and its multipliers aren't counted again.

## Artifact traits do what they say: faults from the T14's review
- Traits landed where they did nothing, so `Artifacts.applies` now checks the part: `reaching` and `sturdy` or `frail` need a section with some reach or health, and `ToolModuleType.takes` says which stats a tool can use (a Repair Arm, Tractor Beam and Nanite Swarm break no blocks, and a Salvage Tool spends no energy).
- `brittle` did nothing on the 36 of 41 sections with no wear resistance, because it scaled a share of nothing. `Wear.add` now reads the multiplier as it runs. A section rolled before this keeps its baked resistance as well as the multiplier, so `enduring` counts twice on the few found since #458.
- `unstable` never fired on the five tools that only mine. A mining tool now fails a break now and then, at no cost, which is what the owner's pick says.
- A leak now stops at the reserve like the idle drain. It used to beat the emergency trickle, so a body in full dark never left Low Power.
- A pack's trait can't take a stat below 0.05, and a tier out of range reads as the nearest one, which also stops the crash in the item's name.

## Progression step 1c: Basin routes
- The Andesite Propeller and Steam Vent routes are compacting in a Basin, not pressing: a press on a Depot ran again on what it had just made, so Carbon Paste went on past Carbon Composite Plate, and a Refined Metal Nodule past Micro-Alloy Sheet.
- New Basin compacting recipes, the owner's answers of 2026-11-02: 4 Raw Ice Shards make Packed Ice, and a Micro-Alloy Sheet with 4 Ashen Slag makes 16 Pylon Stone. The amounts are placeholders.
- `BasinRigGameTests.everyCompactingRecipeRuns` runs every compacting recipe on a real Basin, so it covers all four with no new test.

## A Break Down button
- The T14's idea. Breaking an artifact down was two uses in the hand, which caused all three faults its review found, and a body in flight couldn't always reach it. Now you pick it up on the cursor in the Inventory tab and press Break Down, then again to confirm within three seconds.
- **Decided alone:** a click in the hand no longer does anything to an artifact, and the button's second press is the confirm.

## The Cargo Crate
- A crate out in the world, ready for the railgun's shot and hazard, which are what will make one. It holds up to 27 stacks, never despawns and can't be destroyed, drifts in space and falls on Earth, and a right-click gives what fits.
- **Placeholder:** it is drawn as a small Railgun Catcher.
- **Not used yet:** breaking a railgun's end still drops what it held on the floor. The next PR can put that in a crate.

## Slow chunks on CI
- The T14's idea. Both suites are clean at `--chunk-delay 40`: the Aero suite since #468, and the main suite now that `villagersGatherWhenItGoesUp` waits for its chunk and the chunk-speed test stands aside. The workflow `Slow chunks` runs them.
- **Decided alone:** weekly and by hand, not on every push. It takes longer than the build, a red `main` stops everything, and it finds a kind of fault that doesn't arrive with each merge.

## Local CI reads its tool tests from the workflow
- `tools/ci-local.sh` runs the commands of `build.yml`'s "Tool tests" step, read from the file, the way it already read the restart tests. So a tool test added to the workflow runs locally too (the art drop checker adds one).

## Client commands without typing
- The T14's first tip. `quick.sh cmd` now leaves a command in `debug/commands.txt` and the dev client runs it, with no typing, so no letter is dropped and any screen can be open. Typing lost a `;` from a command here today, and the T14 lost letters often.
- It also prints what came back in chat, so `data get` or a debug readout is an answer a script can read.
- Dev runs only: `client/debug/CommandFile` does nothing in a shipped game.

## runData can't skip a file a checkout changed
- Datagen skips a file when what it would write has the hash its cache remembers. After a checkout, stash or merge put an older `en_us.json` on disk, the cache still held the newer hash, so `runData` wrote nothing ("written: 0"). The old file stayed, and `tools/verify.sh`'s data check passed with it (2026-11-04: new goggle and Ponder lines missing in the game). `tools/datagen_cache.py` drops each cache line whose file on disk no longer matches. Lines that match stay, so datagen still removes files no provider writes. `tools/verify.sh` runs it before `runData`, and `tools/ship.sh` before a merge's `runData` (where it removed the one `en_us.json` line by hand before). `tools/test_datagen_cache.py` tests it and was mutation-checked.

## Finding crates
- Once a crate lands nothing listed it, and one in an unloaded chunk couldn't be found. `debug crates` lists every crate in a level from `railgun/CrateList`, a saved row each with where it was last seen. Asked for by the review of the railgun's shot.
- `debug railguns` now shows each flight's stage, down to how long until its row is safe to drop.

## `tools/fault.py` reads unit runs right
- A `unit` run said "proved nothing: no test ran" for a fault its test caught, and would have said the same for one it missed: Gradle's `-q` prints no test names, and fault.py read only the output. It now reads the run's JUnit XML (`unit_results`), so a caught fault exits 0 with its message and a missed one exits 1. Found checking `MachineGogglesTest`. `tools/test_fault.py`, run by `tools/verify.sh` when fault.py changes.

## First Structure: a first base
- The owner's answer: "Build a first base: a Backup Core on a platform", and the Backup Core opens earlier. First Structure is now an `all_of`: a Backup Core made (`items_made`) and 10 blocks placed for its platform (`blocks_placed`), both criteria that already existed, so it is data only. The Backup Core's recipe moves from Diversified to First Dust. The core costs all four dusts, so First Structure comes once they are gathered, later than before, as the answer said. Tether Anchor and Brass Trim still open with it.
- Tests: `NaniteGameTests.aBackupCoreOnTenBlocksReachesFirstStructure` (ten blocks alone are not a base) and `ReplicatorLogicTest.milestonesAndUnlockDiff`.

## Landing and CI without GitHub
- GitHub suspended the owner's account on 2026-11-03, so the code moved to the owner's Forgejo (`origin`, https://forge.van-buri.ts.net/voidien/reclaimer). All 1,420 commits and 303 branches were pushed and compared one by one; `main` was #500.
- `tools/land.sh BRANCH ["title" [body.md]]` replaces the GitHub PR merge. It makes the merge commit without a checkout (`git merge-tree`), pushes it to `main` with no force, deletes the pushed branch and moves the primary checkout. It still refuses a branch that hasn't passed `tools/verify.sh`. Every fetch and push is checked: the old one printed success when its last fetch failed. The title and body go in the merge commit, the record a PR used to keep. `tools/test_land.sh` tests it against a local bare repository (code not checked, docs only, a checked branch, a conflict, a refused push, no origin) and was mutation-checked; `tools/verify.sh` runs it when the landing tools change.
- `tools/ship.sh` lands through it and opens no PR. `tools/pr.sh`, which only wrapped `gh pr create`, is gone.
- `tools/ci-local.sh [--no-restart] [COMMIT]` runs what CI ran on `main`, in the `reclaimer-ci` worktree with no run folders: build, tool tests, both suites with real chunk saves, datagen up to date, the Aeronautics restart test and every restart test listed in `.github/workflows/build.yml`.
- `CLAUDE.md` rule 8 and the CI note, `HANDOFF.md` and `docs/debug-commands.md` say so. `HANDOFF.md` also no longer says Xvfb is missing.

## Global packs: a docs line and one test
- The owner's answer for Open Loader and Paxi was no dependency, a docs line and one test. `docs/design/extension-points.md` now says a global pack needs nothing from us, and `ExtensionGameTests.aGlobalPackAddsAMilestoneAndARecipe` checks that the GameTest pack, which stands for one, comes from outside the world and that its milestone and recipe load. `datapackMilestoneUnlocksDatapackRecipe` already shows them working.

## Create's goggles on the Relay and the Backup Core
- With goggles on, a Relay shows whether it is online, its power and use, its reach and its ion shield. A Backup Core shows its name, charges and the sunlight gathered towards the next. The Relay sends the client its power once a second when it changed; the Backup Core already sent what its screen needs. The count of relays in the level is left out: the client can't know it. `GogglesGameTests.theGogglesReadTheRelayAndTheBackupCore`.
- Checked in the client with goggles on: the Relay showed dark, power and its reach (sent by the server: the first try read 0 blocks, as a client has no server to ask).

## Create's goggles on the Shield Pylon, Quantum Receiver and Probe Launcher
- With goggles on, a Shield Pylon shows the blocks left to fill, then its Shield Cells, slurry and charge, and says when nothing turns it or when what turns it is not a Quantum Receiver. A Quantum Receiver shows how many Shell Truss Modules of the Dyson shell are up, or that none is and it makes nothing. A Probe Launcher shows whether it is ready or what it lacks, in its screen's words, then its power, range and coils, and where it aims or that it fires blind.
- What only the server knows goes to the client with the block: the pylon's blocks left and whether a Receiver drives it (a client knows no network's sources), the shell's trusses (a client has no sphere), and why a launcher can't fire (only the server knows where a ship took it). Each sends when its lines change, twice a second at most, as the Spinner does. `MachineGoggles.say` and `add` are public for machines outside `machine/`.
- The Receiver's own speed and capacity now come from the trusses the server sent when asked on a client, where there is no sphere: before, Create's goggles said nothing of its capacity on a client, and the first try here read 0 su. With 40 of 2,000 trusses it reads 5,242.88 su, 40/2,000 of 262,144. When Create has nothing to say of a machine, its name heads our lines (`MachineGoggles.title`).
- Checked in the client with goggles on: the launcher read "Needs a payload", power and range; the Receiver its name and "No Shell Truss Module", then the shell and its capacity once trusses were set.
- Tests: `ClimateShieldGameTests.onlyAReceiverChargesAPylon` reads the pylon's and the Receiver's lines and update tags; `GogglesGameTests.theGogglesReadTheProbeLauncher`.

## Goggles on the Launch Controller and the railgun
- With goggles on, or in Jade, the Launch Controller says whether its complex is assembled, then what it is doing (waiting for a payload, a shaft too slow, winding up) and how many payloads wait and have launched. A Cargo Railgun says whether it is ready or why not (empty, not linked, out of range, power, reloading), a Catcher whether it can catch (power, room), and both how full their crate is and their power.
- The railgun ends send a client only what the goggles show: a word, a count and their power. Never the crate, the link or the save, and a client loads nothing else from it (`handleUpdateTag`, `onDataPacket`). They had no tick; `RailgunBlock` now gives them one, which only does this once a second. Nothing in the crate's crash-safe rows changed.
- `GogglesGameTests.theGogglesReadTheLaunchControllerAndRailgun`, fault-checked on both syncs.
- Checked in the client: a railgun read "Empty" and its power, and a creative energy block beside it showed 50000 FE on the client within a second; a Launch Controller read "Not assembled".

## Goggles on the ship machines
- With goggles on, or in Jade, the Ion and RCS Thrusters, the Gyroscope, the Chemical Thruster and the Bio Engine say whether they are firing (and at what throttle) or turning the ship, or why not: no power, no fuel, a shaft too slow, switched off in the settings, or, for a Bio Engine, not on Earth. Then their power or fuel.
- A Helm's throttle and a Gyroscope's turn are the server's alone, so each sends its lines' state when they change: once a second for the block entities that aren't kinetic, twice a second at most for the Chemical Thruster.
- `GogglesGameTests.theGogglesReadTheShipMachines`, off a ship. The Gyroscope's turn is only sent on a ship, which this test doesn't build.
- Checked in the client: an RCS Thruster read "No power", then "Firing at 100% throttle" on a redstone block and a creative energy block; a Bio Engine in deep space read "It only fires on Earth".

## Goggles on the Terraforming Spire
- With goggles on, or in Jade, a Spire says what it is doing (a Genesis Pulse sweeping out, or charging, with how far along), that it is ready, or why it can't start, in a short line of its own for each reason; then its catalysts, Purified Water and Bio-Nutrient Slurry against what a pulse costs. A client is told those amounts, never the slot or tanks themselves.
- `tryStart`'s checks moved into `blocked()`, which starts nothing, so the goggles and a start share one set of rules. The 24 Spire tests pass unchanged.
- Four goggle lines from earlier PRs are shorter: a line over about 52 characters runs off a 720p window at GUI scale 3, as the Spire's first try did with its chat messages.
- `GogglesGameTests.theGogglesReadTheSpire`, fault-checked on the sync. Checked in the client.

## Create's goggles on the Heater and the Charging Pad
- Step 4 of the build order ("Block info", the owner's answer of 2026-11-02): wearing Create's goggles, looking at a Heater shows its heat, its fuel and its power, and at a Charging Pad its power and the drones it is charging within its reach. Both send the client what the goggles show, checked once a second and only when it changed (the update tag, Create's own pattern for its machines). `HeaterGameTests.theGogglesReadTheHeaterAndThePad` checks the lines and the update tags. The Jade plugin is still to come: it needs Jade as a dependency.
- Checked in the client with goggles on: the Heater showed its heat, fuel waiting and seconds left, and power.

## GUI kit 2 sprites
- The owner's kit 2 (red and blue circuits, art drop of 2026-11-03) is cut into GUI sprites in `textures/gui/sprites/kit/`: the nine-slice `panel` (72x72, border 24), the `button` bar (its three pieces joined, 70x20, nine-slice), and the `slot` and lit `slot_lit` (18x18). They were cut at the kit's true size with `tools/art/inspect_drop.py`, so no pixel is redrawn. Two guide specks on the panel's edge took their neighbour's colour.
- The asset list's two missing "Replicator panel" and "tab" rows are now these four, marked owner art. Nothing draws them yet: the Replicator and body screens use them next.

## GUI kit on the assembly view
- The assembly view fills the screen with a 6 px gutter, so the kit's frame and its 24 px border have no room. It takes kit buttons (`.build(KitButton::new)`), the kit's plum behind everything and a steel edge round the blueprint view. The view and its grid are unchanged.
- Checked in the client: the view, its kit buttons and the steel edge.

## The body tab in the kit's colours
- The Replicator's Body tab (`BodyPanel`) packs its 16 px slots 17 px apart, so the kit's 18 px slot picture doesn't fit without moving everything. It takes the kit's colours instead: plum insides, steel edges and the kit's row colours, with cyan where something is active. Positions, sizes and click regions are unchanged.

## GUI kit frame round the Probe chart
- The Probe Launcher's chart sits in the kit's frame. The frame is drawn first and the chart over it, so its rim and circuit band show round the square and nothing is drawn on the map.
- Checked in the client: the chart, its ring, grid and labels inside the frame.

## GUI kit on the Backup Core and the Shell Picker
- Both screens draw the kit's frame and kit buttons. `KitButton` takes vanilla's builder (`.build(KitButton::new)`), tooltips and all, so a screen built with `Button.builder` changes one word per button. The Backup Core's charge pips and sunlight bar use the kit's colours. The Shell Picker's title sits on a plate, because a full page of eight shells is 228 tall and leaves the frame little room on a 720p screen.
- Checked in the client: the Backup Core screen. The Shell Picker was not opened in the client: it needs an Uplink Seat with shells. It uses the same frame and buttons.

## GUI kit colours on the death screen's cards
- The "Restore at" cards on the death screen (`DeathScreenCores`) take the kit's colours: plum at rest, the kit's row colours when hovered or chosen, steel edges and cyan for the chosen one. They sit on vanilla's death screen, so they get no frame.
- Checked in the client: the chosen card lit with a cyan edge, the others plum with steel edges.

## GUI kit on the Probe Launcher and the Monolith
- Both screens draw the kit's frame, kit buttons and kit slots. A locked slot on the Monolith is a kit slot under a dark veil. The Monolith's "Raise the Shield" button sits beside the panel, now past the frame.
- `Kit.Framed` is how a container screen in the kit says where its frame ends: one generic JEI handler (`VoidReclaimerJeiPlugin`) reads it for every container screen, the inventory included, so JEI keeps clear of the whole frame.
- Checked in the client: the Probe Launcher screen (frame, kit slots, kit buttons, JEI clear of the frame). The Monolith screen was not opened in the client: it needs a raised Monolith on Earth. It is the same pattern as the Probe screen.

## GUI kit 2 on the Replicator and the inventory
- `client/screen/Kit` holds the kit's sprites, colours and helpers: the frame, steel-edged insets, the 18 px slots and text on a dark plate. `KitButton` draws the kit's button bar. The kit has one button picture, so the open tab and a hovered button are the full bar with white text, a button at rest is darker with grey text, and a disabled one darker still. Cyan text was tried for the open tab first and was lost on the bar's cyan studs.
- The frame reaches out round the panel as far as the screen has room, up to 18 px (`Kit.margin`, unit-tested), so with room the content starts on the frame's plain middle. A 720p window at GUI scale 3 is 240 tall and the panel 236, so there the frame overlaps the content's edges. The title and page counters sit on plates, and every text area sits in an inset, so nothing is drawn straight onto the circuit band. Checked in the client at both scales.
- The Replicator and the inventory (E) draw the frame, kit buttons for every tab and button, insets for their boxes and kit slots under every item. The queue bars use the kit's cyan. JEI keeps clear of the frame: the Replicator's bounds include it, and the inventory reports it through a JEI container handler.

## The Gyroscope's turn is tested on its way to the client
- `ThrusterGameTests.aGyroscopeTurnsOnlyWhenAskedAndForEnergy` now checks a turning Gyroscope's goggles and that its update tag carries the turn, which only the server knows. The goggles PR tested it only off a ship, where it never turns. Fault-checked.

## A tool no longer gets in the way of a wreck or a crate
- With a tool module active, an empty-hand right-click always fired the tool, and only blocks were spared. So a Cargo Crate could never be opened, and a wreck couldn't be salvaged, or a shell scrapped, without something in the hand. Seen in a real client: the Nanite Swarm said "No material" with the crosshair on a crate.
- An entity now says it wants a hand with `api.body.HandUsable`. A crate always does, a wreck too, and a shell only with sneak held. Tools still fire at everything else.

## Progression step 2: the Heater
- The owner's answer of 2026-11-02, "our own heater block that Create treats as a Burner. Heated runs on Carbon Flakes, superheated on Forge Energy". It carries Create's `BlazeBurnerBlock.HEAT_LEVEL`, which a Basin reads straight off the block below it (checked in Create 6.0.10's `BasinBlockEntity.getHeatLevelOf`), so no Create code is touched. `HeaterRules` is the pure tick (unit-tested). Fuel by hand, funnel or hopper (`#void_reclaimer:heater_fuel`); power through any FE cable; a right-click readout; CC `HeaterPeripheral`.
- Tests: `HeaterGameTests.aBasinReadsTheHeaterAsABurner` (Create's own heat check sees it cold, heated and superheated; only fuel goes in, one piece burns at a time, and power superheats while the fuel waits). In `BasinRigGameTests`, `everyHeatedMixingRecipeRunsOnAHeater` and `everySuperheatedMixingRecipeRunsOnAHeater` run every heated and superheated mixing recipe we ship on a real Mixer and Basin, with the Heater where the Blaze Burner was.

## The Helm's words
- The Helm's Replicator description now says the mouse turns the ship, and that Left Alt looks around; it only named the keys. `docs/design/ships-and-stations.md` said the Helm doesn't use `AimController` yet, but it has since "Helm steering: the mouse turns the ship". Found writing the Ponder scenes.

## An optional Jade plugin
- Jade 15.10.6+neoforge is an optional dependency: compiled against and in every dev run and GameTest, never bundled (its licence is CC BY-NC-SA), `optional` in `neoforge.mods.toml`. `compat/jade/VoidReclaimerJadePlugin`, found by Jade through `@WailaPlugin`.
- Our ten machines show their goggle lines in Jade under the block's name, less energy, tanks and items, which Jade draws from the block's capabilities (`MachineGoggles.forJade`, `MachineGogglesTest`). A wreck's Old Locker shows nothing of what it holds.
- Jade Sable Compat is left to players: Jade doesn't see blocks on a Sable ship by itself (`docs/design/ships-and-stations.md`).
- Checked in the client: the Probe Launcher read "Needs a payload" and its range over Jade's own FE bar; an Old Locker with three diamonds showed only its name, and a chest beside it showed "3x Diamond". No GameTest: Jade's client side doesn't run on a GameTest server.
- Fixes a missing full stop in `docs/debug-commands.md`'s `tools/fault.py` row.

## No goggle updates from a lingering plot, for kinetic machines on ships
- The Chemical Thruster (and so the Bio Engine) and the Probe Launcher can ride a ship, and their goggle updates go through Create's `sendData`, a block update in the end: from a removed ship's lingering plot Sable refuses one. They now check `Ships.lingering` first, as the Relay, electric thrusters, Gyroscope and railgun ends do since the relay count.

## One readout for goggles and Jade
- `MachineGoggles.Readout`: the ten machines with goggle lines (Electrolyzer, Spinner, Cloud Siphon, Shield Pylon, Quantum Receiver, Probe Launcher, Heater, Charging Pad, Relay, Backup Core) give their lines plain, with no title and no indent, so an optional Jade plugin can show the same lines. `MachineGoggles.goggles` sets them in under Create's, with the block's name on top when Create said nothing. Nothing on screen changes. `MachineGogglesTest` (unit).
- A Backup Core's readout keeps a name its owner gave it, and leaves out the block's name, which Jade already shows.

## Progression step 1b: recipes that move milestone
- The owner's answers of 2026-11-02: the Launch Controller opens at Starship (was Diversified); the portal frame and igniter at Dyson tier 2, 51 satellites (were Starship); the Cargo Railgun, its catcher and Solar Core Mk III at Dyson tier 2 (were Starship). `docs/progression.md` gains a Dyson tier 2 row in the order of play.
- Not done: the "Monolith log gate", which the owner said to remove. Nothing in the code or the docs says what it is (the only mentions are the table row itself), so it waits for the owner to say which gate.

## Progression step 1a: the milestone rules
- The owner's answers of 2026-11-02, now in the game: **Diversified** at two kinds of dust (was three), **Expansion** at 200 gathered of one kind (was one kind full to capacity), and **Starship** needs Expansion first (so the Mech comes before the Ship).
- Two new criterion types, so a datapack can do the same: `milestone_reached` (another milestone first) and `all_of` (several criteria at once). `dust_collected` takes `of_one_kind`. `MilestoneContext` carries the milestones already reached, and the check rebuilds it after each one, so a milestone that follows another comes in the same check. `MilestoneCriteria.parts` looks inside `all_of`, so Starship's items are still tracked and blocks still counted.
- Tests: unit tests for the three rules and for `parts`; `gatheringOneKindReachesExpansion` (it was `fillingStorageReachesExpansion`), `starshipWaitsForExpansion` (both in one check) and `datapackMilestonesCanFollowOthers` (the GameTest pack's `follower` milestone uses all three new pieces). The two older Starship tests grant Expansion first, as their subject is the four chains.
- The reviewer agent read the diff before it landed and found the generated milestone files not yet regenerated, the obtainability test unable to see a milestone that follows another (it now reaches milestones one after another, as a check does), two unit tests on the old rules, two design docs and the Expansion and Diversified logs still telling the old rules. All fixed. Its warning, that `log_decoded` and `taught` must stay at the top of a milestone, is in `docs/design/extension-points.md`.
- Mutation-checked with `tools/fault.py`: `milestone_reached` always true, `of_one_kind` ignored, and no same-check follow-on. Each was caught.

## `/void_reclaimer milestone why <player> <milestone>`
- A debug command the reviewer agent suggested: it prints each part of a milestone and how far the player has come, as the next check would see it. For example "dust gathered, the most of one kind: 143/200", "items made: 3/4, missing [...]" or "milestone void_reclaimer:expansion not reached yet", with `all_of` parts indented. `replicator/MilestoneWhy` is pure and unit-tested. `Replicator.context(player, data)` is now the one place that builds what a check sees, and the command and the check share it.
- Checked in the client: `milestone why @s void_reclaimer:starship` printed the all-of line, Expansion met and the four plates missing.

## Playtest checklist, round 3
- `docs/PLAYTEST.md` gains "9c. Round 3": goggles on the machines, Jade, the new Ponder scenes, the first base and the Heater, with skips. Stage 4 now has First Structure as a Backup Core and ten blocks, and the known gaps no longer list the Quantum Receiver's tooltip.

## The assembly rig as a Ponder scene
- The first rig turned into a scene, as step 5 of the build order asks: "Making Parts by Sequenced Assembly", on the `assembly` rig that `AssemblyRigGameTests` runs every Sequenced Assembly recipe of ours on, for the five parts it makes (Zero-G Precision Frame, Atmospheric Catalyst Core, Shell Truss Module, Swarm Satellite Payload, High-Output Solar Sail). Three lines: what is made this way, the three machines and their order, and the loops, with JEI for each part's steps. No item rides the belt: Create's own scenes teach the machines.
- Checked in the client with `quick.sh ponder zero_g_precision_frame`.

## Ponder catalog
- `docs/ponder-catalog.md` lists every scene, every rig a GameTest runs, and every machine with neither, with why a scene would help. `PonderCatalogTest` fails when one is missing.

## Ponder scenes for the Backup Core and the Uplink Seat
- `/ponder void_reclaimer:backup_core`: "Coming Back with a Backup Core". Four lines: a respawn point, up to three; the death screen and a charge spent; right-click to name and charge it with dust, and sunlight; goggles.
- `/ponder void_reclaimer:uplink_seat`: "Running a Remote Shell from an Uplink Seat". Four lines: leaving the body and running a shell; right-click to pick one by distance and signal; the body staying and charging; range, with a lit Relay and a line to it.
- Checked in the client with `quick.sh ponder`: every line shows, in order.

## A Ponder scene for the Heater
- Step 5 of the build order (Ponders): hold W over a Heater. The scene stands on the `mixer_heated` rig with the Heater where the Blaze Burner was. The Heater warms the Basin, Carbon Flakes heat it, heated mixing runs above it, and Forge Energy superheats it while the fuel waits. The structure is `heater` in `tools/ponder_structures.py`, the words are in the lang provider, and the scene is in the catalog.
- Checked in the client with `/ponder void_reclaimer:heater`: the Heater lit, heated, then superheated with the Mixer turning above it, and every line of text in English.

## A Ponder scene for the Helm
- `/ponder void_reclaimer:helm`: "Flying a Ship from the Helm". A small ship: a deck, the Helm facing its nose, two Ion Thrusters at the stern and a Gyroscope in the deck. Four lines: facing the nose, sitting and the mouse and keys, flying through thrusters, Gyroscopes and off-centre jets, and Left Alt to look around. Written after the Helm's words were fixed to match its code.
- Checked in the client with `quick.sh ponder`: every line in order.

## Ponder scenes for the Holo Projector and the Bio Engine
- `/ponder void_reclaimer:holo_projector`: "Showing Words with a Holo Projector". The projector shows real words in the scene: a line, then the readout of an Electrolyzer beside it after a sneak-use. Three lines: eight lines of text, the built-in readouts, and computers and Display Links. A display that turns to the camera turns to the player's, which in a scene is not the one looking, so the scene's display faces the way the projector does.
- `/ponder void_reclaimer:bio_engine`: "Flying on Earth with a Bio Engine", on the Chemical Thruster scene's layout. Four lines: twice the push, its two fuels, the shaft and throttle, and ruined Earth only.
- Checked in the client with `quick.sh ponder`: every line in order, and the projected words readable.

## A Ponder scene for the Launch Controller
- `/ponder void_reclaimer:launch_controller`: "Launching to the Dyson Sphere". The full 15 x 15 ring of Scaffold goes up a side at a time round the controller, which is sneak-used to assemble; a motor at its back winds it up, and a line shows a payload leaving for the sphere. Five lines.
- `tools/ponder_structures.py` makes a base plate as big as a structure needs (5 x 5 still for the rest, which come out byte for byte the same).
- Checked in the client with `quick.sh ponder`: the plate is 16 square for the motor's row, and line 2 points at the far side, clear of Ponder's buttons.

## A Ponder scene for the Probe Launcher
- `/ponder void_reclaimer:probe_launcher`, or W over the item: "Firing a Probe Launcher". A launcher facing east, turned by a motor down a shaft from the west. Six lines: what it fires, the shaft and Forge Energy, loading a payload and casings (by hand or funnel), aiming from its screen, blind fire the way it faces (with a green line showing it), and Launcher Coils. No numbers, as they are config values.
- It doesn't say a bearing can turn a blind launcher: that reading is still an open question for the owner in `docs/progression.md` and has not been seen in a client.
- Checked in the client: the words read in order and the line points east, out of the launcher's front.

## The heated mixer rig as a Ponder scene
- "Mixing Parts in a Basin", on the Heater's structure (the `mixer_heated` rig with our Heater for the Blaze Burner), for Carbon Paste, Silicon-Carbide Slurry and Doped Silicon Ingot. Three lines: what is mixed, heat and superheat from a Heater, and our fluids mixed the same way, with JEI for each recipe's heat.
- The press rig is left without a scene: since the press routes that ate their own output moved to compacting, pressing our plates is just Create's press, which Create's own scene teaches.
- Checked in the client with `quick.sh ponder carbon_paste`.

## A Ponder scene for the Data Monolith
- `/ponder void_reclaimer:data_monolith`: "Raising a Data Monolith". The block alone, then its tower going up from the bottom as print mode builds it: the real built-in shape, 455 stones and 24 high (`ponder_structures.raised`, laid out as `MonolithShape.cells()` does). Five lines: healed ground and one to a sector, the ghost and printing it, rising and Forge Energy through any stone, the village and villagers, and its screen and tributes.
- Shown small and lowered so the whole tower fits. Monolith Stone is dark on Ponder's dark background; the owner's art for it would read better.
- Checked in the client with `quick.sh ponder`: three tries to fit the tower in view.

## A Ponder scene for the Shield Pylon
- `/ponder void_reclaimer:shield_pylon`: "Charging a Shield Pylon". The pylon, then the base of its shape (8 of its 60 layers, 9 wide, with the four tunnels of `MonolithShape.open`), a Quantum Receiver's shaft in the west tunnel and a slurry tank's pipe in the north one, the two sides the camera sees. Five lines: where and when it stands, the ghost and its height, the shaft and why only a Receiver's, slurry and Shield Cells, and raising the Shield. The pylon's own ghost renderer draws the rest of the shape, unfilled, over the scene.
- Checked in the client with `quick.sh ponder`: the first layout put the shaft and pipe in the far tunnels, out of sight, and 16 layers ran off the screen.

## A Ponder scene for the railgun
- `/ponder void_reclaimer:cargo_railgun`, or W over either end: "Sending Cargo by Railgun". A railgun with a lever, and its Catcher across the plate. Seven lines: what it fires and where, the Sensor Card on the Catcher and then the railgun, filling the crate and its power and reload, a redstone signal firing it (with a line to the Catcher), the Catcher's power and room and a crate landing beside it, and emptying the Catcher. One scene for both items.
- Checked in the client with `quick.sh ponder`: every line in order, the card shown in each hand.

## A Ponder scene for the Quantum Receiver
- `/ponder void_reclaimer:quantum_receiver`, or W over the item: "Drawing Power from the Dyson Sphere". A Receiver turns an Encased Fan down a shaft, the fan facing the camera so its blades show the turning. Five lines: what it is, nothing without a truss in orbit, capacity growing with each truss a Mass Driver launches, goggles showing the shell, and that it alone charges a Shield Pylon. No numbers, as they are config values.
- Checked in the client: the words read in order, and the fan turns once the Receiver does. The first layout had the fan facing away, so its blades never showed.

## Ponder scenes for the Relay and the Charging Pad
- `/ponder void_reclaimer:relay`: "Carrying a Signal with Relays". An Uplink Seat and a dark Relay; the Relay lights and a line joins them. Four lines: the seat's link, relay to relay on Forge Energy, reach growing with the Dyson Sphere and going dark without power, and reading it by right-click or goggles.
- `/ponder void_reclaimer:charging_pad`: "Charging Helper Drones". One pad, three lines: drones in reach for a base the sun can't reach, Forge Energy and the Station Core comparison, and reading it. No drone is shown: a Ponder entity would need its own setup.
- Checked in the client: both read in order; the Relay lights and the line shows.

## A Ponder scene for the ship parts on Forge Energy
- One scene for the Ion Thruster, the RCS Thruster and the Reaction Wheel Gyroscope, "Flying a Ship on Forge Energy", as what tells them apart is the point: only on a ship; the Ion Thruster's push, weaker than a Chemical Thruster's with no fuel or shaft; the RCS Thruster turning the ship off its centre of mass; the Gyroscope turning it with no thrust; redstone and the Helm; goggles.
- `quick.sh ponder` takes an item, as `/ponder` does, and its docs now say so: a scene's name only works where it is also the item's.
- Checked in the client with `quick.sh ponder ion_thruster`: every line in order.

## A Ponder scene for the Terraforming Spire
- `/ponder void_reclaimer:terraforming_spire`: "Healing Earth with a Terraforming Spire". The Spire, then its tower's frame as `SpireTower` lays it out (the ring in front of it and four corner pillars, nine high). Six lines: what it heals, the tower and assembling it, a pulse's cost, starting it and the charge, the Genesis Pulse over the sector, and goggles.
- Checked in the client with `quick.sh ponder`: shown smaller and lowered so the pillars' tops are in view, and line 2 points at the base, as it was off screen at the top of a pillar.

## A Ponder scene for the Station Core and Docking Clamp
- One scene for both, "Building a Station and Docking at It": a Station Core in a ring of casing, sneak-used into a station; its chest, the faster Replicator near it and a Backup Core aboard; then a Docking Clamp facing out, a small ship sliding in to touch its face, docking on a lever and leaving when it goes off.
- Checked in the client with `quick.sh ponder station_core`: every line in order, and the ship moves in and out.

## Aiming a Probe Launcher by hand
- Its screen takes typed coordinates and has Aim and Fire buttons, with a line saying what's short or how long the shot will take. Fire aims at what the boxes say first.
- A shot from the screen gets its shell for whoever pressed Fire.

## Firing a Probe Launcher blind
- A launcher set to Blind ignores its target and fires as far as it can the way it faces, turned with whatever carries it. The screen shows its heading and never where the shot lands.
- **Decided alone:** "turning the block with Create rotation" means a launcher on a Swivel Bearing, which is a real turn in the world and takes no barrel logic of its own. A launcher on the ground has its four placed directions.
- **Not seen:** a launcher on a real Swivel Bearing in a client. The ship test turns the ship with a teleport.

## The launcher's crash claim made true
- The review of the railgun found `getDataStorage().save()` only queues a write, so "on the disk as it fires" wasn't quite so. `Links.saveLevelDataNow` waits for it, at a shot and when a shell comes out.
- A landing waits for its chunk's entities, so it can see a shell of its id that is already on the disk.
- A shell or item a listener refuses waits in its flight and is no longer lost.
- `place()` now uses `Ships.worldCentre`, as the railgun does.
- **Checked, no change:** a shell's outbox goes to the player file, which is written at once, so it doesn't share the queued write. It goes after two saves of its level.
- **Known gap:** a landed Relay is in its chunk while its flight's end is in level data. A crash can double one, and in a window of seconds around a save could lose one.

## The Probe Launcher: the block
- The block, its slots and its numbers, with the owner's answers recorded in `docs/design/plans.md`. It takes a shaft, Forge Energy, a payload, casings and up to 12 Launcher Coils, and it can be aimed by a computer. It doesn't fire yet.
- The owner wants travel to stay the main way around, so as built it reaches 250 blocks, at 30 seconds a thousand, and each coil adds 500 and a little speed, to 6,250 at 10 seconds a thousand. A wreck lies every 2,000 blocks or so, so it takes four or more coils to reach one, and a coil takes a Void Alloy.
- **Placeholders:** the block's and both items' textures, and every price.
- **Decided alone:** all the numbers, that it needs at least 64 RPM, and that it unlocks at Starship.

## A Probe Launcher's map
- The Map button opens a top-down map over the screen: its reach as a ring, with lit and dark Relays, your shells and any beacon you could see from the launcher. A click inside the ring aims there and closes the map.
- **Decided alone:** the map only shows what you already know of, so it doesn't replace a scan or a trip, and the height stays what's in the box, or the launcher's own.

## The Probe Launcher fires
- A launcher now fires, for now from a computer (`canFire`, `fire`): the screen's aim and fire come in the next PR. A shot takes one casing, Forge Energy and at least 64 RPM, and its flight is saved on the level, so it needs nothing loaded and survives a restart.
- At its target a probe loads its own chunk and comes down on the first free place, a capsule opens over 3 seconds, and the chunk stays for a minute. A shell comes out for whoever fired it, and a Relay as a block.
- `debug probes` and `debug probes hurry` are new, and so are `ProbeFiredEvent` and `ProbeLandedEvent`.
- **Placeholders:** the capsule's texture and its four stage models.
- **Decided alone:** a landed block gets its Forge Energy full from the capsule's battery, because a Relay out there has no power, and that buys it 100 seconds; a shot from a computer gets its shell for whoever placed the launcher; 3 seconds to open; aimed into rock it climbs to the first free place.
- **Crashes (the T14's review):** a shot reaches the disk as soon as it is fired, so a crash can't lose it, though it can leave the payload in the launcher as well. A landed shell has a fixed id and a copy in its owner's outbox, so a crash neither doubles nor loses it.
- **Known gaps:** a landed Relay can be doubled by a crash, which is cheap. A capsule can come down inside a ship's hull, because landing doesn't look at ships. A shell needs its owner online as it lands to get its outbox copy.
- **Not tested:** the capsule's last resort of breaking a block, which takes a column solid to the build limit.

## The owner's second round on progression
- `docs/progression.md` holds the answers: the Fabricator, its first power, the heater's fuel, the sunlight block and the rest. The solver gains scenarios for the plan: running crafting recipes opens 245 Create items, and a list of 19 machines only 121.

## Open questions in the progression record
- `docs/progression.md` now holds the proposed build order and Omen's open questions on the launcher, railgun and tug.

## Progression tracker
- `docs/progression.md` is the record of what unlocks what, the gates that aren't recipes and every owner decision with its status. `tools/progression.py` writes `docs/recipes.md`, which `tools/verify.sh` and CI check, and `tools/reachability.py` writes `docs/reachability.md`.
- The Progression Map page is built from the same tool, from `tools/progression_page.html`.

## Progression step 1d: a pylon charges only from a Quantum Receiver
- A Shield Pylon charges only when a source in `#void_reclaimer:pylon_drivers` drives its Create network. That's the Quantum Receiver, the owner's answer of 2026-11-02, so the Shield runs on the Dyson Sphere's power. Another generator still turns it, but it charges nothing, and the readout says no Quantum Receiver drives it. A pack can add other sources to the tag. CC: `isReceiverDriven()`.
- `ClimateShieldGameTests.onlyAReceiverChargesAPylon` is a real network in the test world. A Creative Motor turns a supplied pylon for a second and charges nothing. Then a Quantum Receiver in the same tunnel charges it, with the Sphere's trusses set for the test and put back after.
- The test runs the Creative Motor at 128 RPM. At its own 16 RPM it is below `earth.pylonMinRpm` (64), so it would charge nothing either way and the test would prove nothing: the first fault check caught exactly that. It gives the Receiver a whole shell, because with one truss a pylon overstresses it to 0 RPM. Mutation-checked: a pylon charging from any shaft, and the tag check always passing, were both caught.

## `quick.sh look`
- Turns the view by real mouse motion, in degrees, because Helm and body steering can only be checked with a real mouse. It works out degrees a pixel from the game's sensitivity, 0.15 at the default, and in a client turns land within about 3%.

## `quick.sh ponder` stops on an item with no scene
- `/ponder` with an item that has no scene only logs "Could not find ponder scenes for item", so the tool shot an empty sheet for 45 s. It now reads the log after sending and stops at once with a message. Tried both ways.

## `quick.sh ponder NAME`: a Ponder scene on one sheet
- Opens a scene, takes a shot every few seconds, closes it and joins the shots on one sheet, each labelled with its second. Checking tonight's scenes, two lines fell between single shots and needed a replay each.

## `quick.sh scale N`: the GUI scale in the running game
- `/vrphoto scale <0-6>` sets the GUI scale until the game closes, without writing `options.txt`, and `quick.sh scale N` sends it. Checking a screen at two scales took a restart and an edit to `options.txt` before. Tried at 2 and back to 3; `options.txt` kept its `guiScale`.

## Cargo Railgun: the two ends and the card
- **Cargo Railgun, Railgun Catcher, Sensor Card** (`railgun/`): both ends have 27 slots and a Forge Energy buffer, with a screen on a right-click. Funnels and pipes load a railgun and empty a Catcher, and can't put anything into a Catcher. The card reads a Catcher and gives it to a railgun, in that order, and keeps it for the next railgun. No firing yet.
- **Range, decided alone:** `railgun.rangeShare` (0.9) of what a relay reaches at the same Dyson tier. A Helper Drone has no range rule, so this comes from what does reach a drone. It is a proposal the owner hasn't answered, and no real drone range is in this PR.
- **The shot and the hazard:** not built; the plan for them is in `docs/design/ships-and-stations.md`.
- **`Ships.worldCentre`:** where a block is in the world, on a ship or not. The Charging Pad now uses it too.
- **CC:** `RailgunPeripheral`, with `getLoad`, `getEnergy`, `getEnergyCapacity`, and `getRange` and `getTarget` on a railgun.
- **Placeholders:** textures `block/cargo_railgun`, `block/railgun_catcher`, `item/sensor_card`; prices and the Starship milestone.
- **Known issue:** breaking an end drops what it held on the floor, like the Probe Launcher, where it can despawn. The crate that drifts, in a later PR, is the place to fix that.

## A storm can knock a crate off course
- Once a second in the air, a storm has a chance of knocking a crate: 1% a second at full strength, so about one in six on an 18-second shot through a full storm. It becomes a Cargo Crate where it was hit, drifting on along its way, and whoever linked the railgun is told where.
- **Decided alone:** the chance, and how fast it drifts: 1 block a second onward and a little aside, slow enough to catch up with.

## The Cargo Railgun fires
- A redstone signal or a computer fires all a railgun holds, for 20,000 FE with a minute's wait, at 100 blocks a second. A Catcher with 10,000 FE and room takes the lot.
- With no Catcher, no power or too little room, the crate comes down whole over the Catcher as a Cargo Crate, and whoever linked the railgun is told where.
- Taking an end away now leaves what it held in a crate, not on the floor.
- `debug railguns` and `debug railguns hurry` are new, and so are `RailgunFiredEvent` and `RailgunArrivedEvent`.
- **Decided alone:** all the numbers; a crash loses nothing, which T14 flagged for the owner.
- **The review's findings, fixed here:** breaking an end now goes through a flight, a flight stays until it is safe, a Catcher remembers what it caught, a refused crate waits in its flight, an arrival waits for its chunk's entities, a creative body with a full pack no longer eats a crate, and a gun placed on a signal waits for the next one.
- **Known gaps:** a crash before a fired gun's chunk saves gives the gun back full with its flight still going, which doubles the crate. A crate that came down and was emptied by hand can come again if a crash follows inside about five minutes. A Catcher on a ship is found where the card read it, so a ship that has moved far is not found. `/kill` removes a crate.

## Every Replicator recipe is made in a test
- `RecipeSweepGameTests.everyReplicatorRecipeDelivers` makes every loaded recipe the way a survival player does, and checks it took the dust and items and delivered what it says. Before this only sections and modules were made, by `ObtainabilityGameTests`.
- `everyReplicatorRecipeFileIsValid` reads every file, including the shell prices a config setting keeps unloaded, for a milestone, a tab and a price a body can hold.
- It hands over what a recipe costs, so it says nothing about whether a player can reach one.

## Tracker: vanilla recipe types count as rig tests
- `tools/progression.py` read only Create recipe types, so the nodule recipe the fan rig runs showed as having no rig.

## The Relay's goggles count the relays
- With goggles on, or in Jade, a Relay now says how many relays are in its dimension, as its right-click does. The server sends the count with the rest when it changes; before, the goggles left it out because a client can't know it. Fault-checked in `GogglesGameTests.theGogglesReadTheRelayAndTheBackupCore`, and checked in the client: "Relays in this dimension: 3".
- The new count exposed a crash: `RelayGameTests.aRelayGoesWithItsShip` ticks a Relay left in a removed ship's plot, the count changed as the ship's row left, and the update it sent made Sable throw "Cannot change blocks in nonexistent plot holder". `Ships.lingering` now says when a block is in such a plot, and the Relay, the electric thrusters, the Gyroscope and the railgun ends send no update from one. The Relay already skipped writing its row there.

## Adding a design leaves wrecks where they are
- From the T14: which design lay at a spot came from a roll down a list, so any new design changed what lay at most spots, and a wreck half generated when a pack was added would finish as something else. Each design now draws its own lot from the spot and its own name, and the best wins, tilted by weight (`relic/RelicPick`). A new design takes only its fair share.

## Wrecks from structure templates: done
- A design's shape can now be a structure template, an ordinary `.nbt` from a Structure Block, as well as a shape built from parts. Designs from before read as they did: `src/generated` didn't change but for the three new ones.
- It doesn't use `placeInWorld`. A template turns into the same list of blocks a built shape does, so damage, clipping to a chunk and the prize work the same way, from one list worked out from the wreck's seed, and no two chunks can disagree.
- Three drawn by hand: the escape pod, the comms buoy and the cargo section. They are text in `tools/relic_templates/`, and `python3 tools/relic_templates.py` writes the files. `tools/verify.sh` checks they are up to date.
- **Tests:** `aFreshChunkHoldsItsTemplateWreck`, `aTemplateIsTurnedAndWritten`, `damageGoesOverATemplate`, `RelicShapeCodecTest`, six faults caught.
- **Seen in a client:** all three from `relic build`, damaged, and they read as what they are. The fresh chunk case is the GameTest's; `relic build` only ever makes them unturned.
- **Left out:** a template's entities.

## Two relic tests shared a wreck
- CI went red at #462: `breakingACorePutsItsWreckOut` wrote and cleared a block near the wreck that `aFreshChunkHoldsItsWreck` reads block for block. The new design pick put an ark there, with a block in that cell, and on CI's timing the two met. A test that writes near its wreck now has a row of regions of its own. No game code changed.

## Sequenced Assembly on a real line
- Rig `assembly`, a belt under a Deployer, a Press and a Spout, runs every Sequenced Assembly recipe in deep space with real machines. All 8 work.
- **Found by it: the RCS Thruster and the Sub-Light Quantum Receiver could never be made.** Each shared its input and first step with another recipe (the Dyson Swarm Satellite Payload and the High Output Solar Sail), and Create takes the first it finds, so the line turned into the other recipe's incomplete item. Both now start differently, with the same parts in a different order. `noTwoAssembliesStartTheSame` keeps it that way.
- **Decided alone:** which steps to swap. The RCS Thruster now starts with the Precision Mechanism, and the Quantum Receiver with the Composite Plate.
- A belt sets itself up when it is placed, so a rig needs no block entity data for one.

## Basin rigs
- `BasinRigGameTests` runs every mixing and compacting recipe on a real Basin in deep space, at the heat it asks for: `mixer`, `mixer_heated` on a Blaze Burner, and `compactor`. Coal doesn't pass for superheat, and a stopped motor or an empty burner fails every recipe on that rig.
- Two things a Ponder scene or a layout has to get right: a Mixer has no shaft and meshes like a cogwheel, so one stands beside it, and a burner's default state is the empty one, with no block entity.

## Grind rigs
- `GrindRigGameTests` runs the milling and crushing recipes on a real Millstone and real Crushing Wheels in deep space, with the wheels fed from above and handing on to a Depot, so crushing works in zero-G. Stopping the Millstone, or turning both wheels the same way, fails them.

## Rigs, and the press rig
- `gametest/Rigs` places a Ponder structure in deep space and drives it with a real creative motor, so one file serves a test and a scene. `Rigs.runAll` runs every recipe of a kind on it and reports every failure at once.
- `PressRigGameTests`: all 7 pressing recipes run on a real Mechanical Press over a Depot. Stopping the motor fails all 7.

## ship.sh can't run a stale copy of itself
- The banner branch was cut before the forge landing tools, so it carried the old `ship.sh`. Merging main rewrote the script while bash was running it, and bash went on down the old path: it called GitHub (one refused call, nothing landed). `ship.sh` is now one function, so bash has read all of it before the merge, and when the merge brings a newer `ship.sh` it runs that one instead. `tools/test_ship.sh` checks both cases with stand-ins for Gradle, verify and land, and fails when the hand-over is taken out.

## Fault checks and landing as tools
- `tools/fault.py` and `tools/ship.sh` are the scripts used by hand for the last forty PRs, moved out of a session's scratch folder so every session has them. `tools/fault.py` also says when a run proved nothing because the fault didn't compile, which a bare "BUILD FAILED" hid twice.
- `tools/ship.sh` runs `fastTest` first, the T14's second tip, because a filtered GameTest run doesn't compile the unit tests.

## A race between two relay tests and the rest
- `aSignalMapperShowsTheSeatAndTheRelays` reads every relay in deep space, because a map zooms out to fit them, so a row from a relay test running beside it failed it with `radius 29591`. It failed twice in a row here and had passed on CI, because it depends on timing.
- It now has its own batch, as the Holo network test that reads the same list already did.
- `theMapShowsWhatIsInReach` now removes the two rows it writes, which name no real block, so nothing would ever have cleared them.

## verify.sh checks datagen output on any server change
- `tools/verify.sh` ran `runData` only when `datagen/`, `registry/` or `src/generated` changed. Datagen also reads built-in maps elsewhere (`Milestones.BUILTIN`, `DustKinds.BUILTIN`, `Pylons.BUILT_IN` and more), so a change to one of those alone left the data files stale and would get through. The reviewer agent found this on the milestone rules. Now any change that reaches the server runs the data check, about ten seconds.

## Redstone, Nether Quartz and platinum in the asteroids
- Three asteroid ores, from the list the owner confirmed on 2026-11-04: Redstone (metallic rock; veins in large metallic and carbon asteroids), Quartz (silicate rock; any silicate asteroid) and Platinum (metallic; big metallic asteroids, Create Propulsion's `raw_platinum`). Only the Mining Laser takes them whole, as every ore: redstone gives four or five, as vanilla's does. Redstone and quartz go into Electron Tubes, so neither is rare.
- Placeholder textures, recoloured from the gold ore's specks, in `docs/art/ASSETS.md`.
- `MiningLaserGameTests.aLaserTakesRedstoneQuartzAndPlatinumWhole`, fault-checked on the redstone count.

## Stones, ice and snow in the asteroids
- 21 asteroid blocks, from the owner's list of 2026-11-04 and their pick of "asteroid versions": granite, diorite, andesite, tuff, calcite and deepslate; Create's asurine, veridium, limestone, crimsite, ochrum, scoria and scorchia; TFMG's bauxite, galena, lignite and sulfur; and clear ice, Packed Ice, snow and Powder Snow. One table, `ModBlocks.STONE_TYPES`, drives the blocks, items, models, loot, tags, names and veins.
- Each is drawn with the real block's texture, so there is no new art. It follows asteroid rules: only a drill, laser or the Harvester breaks it; a drill grinds it to its kind's dust; the Harvester takes it out as the real block, and Powder Snow as a Powder Snow Bucket. The vanilla ice is "Asteroid Clear Ice", as `asteroid_ice` is the ice rock itself.
- Veins are blobs in the rock of their kind, 2 to 5% each. Datagen vouches for Create's and TFMG's textures, which its file check can't see in their jars.
- `AsteroidGameTests.eachAsteroidStoneDropsTheRealBlock` (kind, rules, drop and vein for every row), fault-checked on the rules tag. Checked in the client: all 21 draw, none missing its texture.

## A broken Fabricator gives its dust back
- A broken Fabricator now gives each job's dust back to whoever paid it, as dust never drops: at once if they're online, or at their next login through a ledger saved with the overworld (`fabricator/DustOwed`, the `dust_owed` attachment). The same for a job whose result can't be read back. In full, past the body's capacity, with a message. (The owner left this to "your best calls", 2026-11-04.)
- Test: `FabricatorGameTests.aBrokenFabricatorGivesItsDustBack`, an online owner and one away; fault-checked on the break and on the login.

## The Fabricator's own recipes
- A new recipe type, `void_reclaimer:fabricating` (`fabricator.FabricatingRecipe`, the owner's answer of 2026-11-04: items, dust and energy): `result` or `results`, `inputs` with counts, a dust `cost`, body `energy` (default 5, more than a crafting job's 1), `ticks` (default 100) and an optional `milestone`. It never matches a crafting grid and stays out of the recipe book; the Fabricator queues it by id. In `docs/design/extension-points.md`.
- Paid in full when queued, checked in order: the milestone (the refusal names it), room in the queue, the energy, the dust, the items. As for crafting, nothing worn, enchanted, named or damaged is spent, and the narrowest inputs are matched first, so a tag never takes the one item another input needs. The job keeps the dust it took (saved; older jobs read as none), so a cancel gives back the items and the dust, in full even past a reserve that filled meanwhile, and only for who queued it. A computer's cancel refuses a job that took dust.
- A recipe file with both `result` and `results`, with neither, with no inputs and no cost, or with results too big for the nine output slots, is refused at load. A job whose result can't be read back logs the dust it loses.
- Tests: `FabricatorGameTests.ourOwnRecipeTakesItemsDustAndEnergy` and `ourOwnRecipesFollowTheFabricatorsRules`, with three test-pack recipes; each rule fault-checked.
- Reviewed by the reviewer agent: nothing duplicated dust or items in play; old saves load; a bad datapack can't give dust away. Its findings on spent items, refunds, who cancels, greedy matching and bad files are fixed here.
- **Not yet:** the screen's list and JEI don't show these recipes (the next PR), and none ship yet (Crushing Wheels and Electron Tubes come after).

## The Fabricator's own recipes in its screen and JEI
- The Fabricator's list now holds its own recipes (`void_reclaimer:fabricating`) beside crafting ones, each once its milestone is reached. What the body can afford counts the dust and the items; a row's tooltip gives each input with what the body carries, the dust against the body's reserve, and the recipe's own energy and time. The list counts again when the dust changes too.
- JEI: a "Fabricator" category for these recipes (dust, energy and time, the milestone, inputs and results), the block as its catalyst. `FabricatingRecipe.getIngredients()` gives the inputs, for recipe viewers and tools.
- Test: `FabricatorGameTests.theListKnowsOurOwnRecipes`, fault-checked on the dust check.
- **Not checked in the client yet:** no recipe of this type ships until the next PR (Crushing Wheels, Electron Tubes), which checks the screen and JEI with real ones.

## Fabricator, part 1: the block, its queue and payment
- A new block, the **Fabricator** (`fabricator/`), at First Dust from the Replicator for 30 Metallic and 20 Silicate (placeholder price). It runs vanilla crafting recipes from what the body carries: a job takes its items and 1 body energy when it's queued, works for 2 s, and puts what it made, with what the recipe leaves (a cake's empty buckets), into nine output slots. A done job waits while the output is full; pipes, funnels and hoppers take from the output and can't put anything in.
- Vanilla's recipe book picks which item fills which ingredient, then the laid-out grid must really match the recipe. Worn, enchanted and named items and artifacts are never spent; special recipes are refused; `doLimitedCrafting` is respected. A cancel gives the items back; a broken Fabricator drops its output and its jobs' items.
- Right-click reads it; Create's goggles and Jade show the job in front, the queue and what waits to be taken. A CC peripheral: `getJobs`, `getQueueLimit`, `getOutput`, `isWaitingForRoom`, and `cancel`, which puts the items into the output. The Lua functions still to come (queuing from storage, doors, airlocks, door groups) are planned in `docs/design/ships-and-stations.md`, "Planned peripherals", with the ship blocks' plan.
- The crafting stat and triggers come when a job puts its item out, for its owner, so queue-and-cancel can't farm them. `Clearable`, so a Sable ship lifting it or setting it down doesn't drop its items as well as carry them. A job whose item can't be read back gives back what it took.
- Config `fabricator`: `craftTicks` 40, `energyPerCraft` 1, `queueSize` 8.
- Tests: `FabricatorRulesTest`; `FabricatorGameTests` (sticks and a shaped bucket with the crafting stat, a cake's buckets, every refusal with armour and named, enchanted, damaged and artifact items kept, `doLimitedCrafting`, the recipe book's picker, a full output, cancel and pipes, breaking, the saved queue and owner, an unreadable job); `CCPeripheralGameTests.theFabricatorIsAPeripheral`; in the Aeronautics suite, `StationGameTests.aFabricatorAboardAStationKeepsItsItemsOnce`. Each was fault-checked.
- Reviewed by the reviewer agent (the ThinkPad and old PC were offline). Its finding that Sable duplicates a block's drops also holds on `main` for the Payload Chamber, Monolith and Probe Launcher: the next PR.
- Placeholder art: `block/fabricator_side.png`, `block/fabricator_top.png`.
- **Not yet:** there's no screen, so nothing in the game queues a job yet. The screen and its payload are part 2.

## Fabricator, part 2: its screen
- Right-click opens the Fabricator's screen, in the GUI kit, to the owner's defaults: a searchable list of every crafting recipe it runs, what the body can afford first and the rest greyed, each row's tooltip saying what it takes and what the body carries. Click queues one, shift-click fills the queue. The queue is a 3 x 3 grid with the job in front's progress bar; clicking a job cancels it, for anyone at the Fabricator. The output slots only give, and shift-click sends what was made to the inventory.
- `FabricatorMenu` (the output and the inventory, with the job in front's progress every tick) and `FabricatorActionPayload` (queue with a count, cancel), which acts only for a player, not a spectator, whose open menu is that Fabricator's, on that very block and in reach, by `Player.canInteractWithBlock`, so it works on a ship. A cancel names the job's recipe, so a double-click or a job that just finished cancels nothing rather than the job behind it. A batch says once what it queued. A spectator can't open it; the block entity writes its own place for the client, so any way of opening it works. A finished job tells clients at once.
- JEI lists the Fabricator as a crafting catalyst. `fabricator.queueSize` is at most 9, the cells the screen shows. The right-click readout is gone: the screen, the goggles and Jade say it all.
- Tests: `FabricatorGameTests.theScreenActsOnlyForItsOwnOpenMenu`, `aSpectatorNeitherOpensNorQueues`, `aNewFabricatorIsNotTheOneOnScreen`, `theScreensOutputOnlyGives`, `aShiftClickMakesRoomForAWaitingJob`, `theScreensListKnowsWhatTheBodyCanMake`; each fault-checked. Checked in the client at 720p, GUI scale 3: labels on plates, the list, the tooltip, a queued job's bar, the output.
- Reviewed by the reviewer agent: nothing let a player cheat, dupe or lose items. Its spectator crash, stale cancel, same-block check, batch message and list cost are fixed here.

## Known issues
- The Probe Launcher's and Data Monolith's screens check reach with the block's plot coordinates, so on a ship they may close at once; the Fabricator uses Sable's check. And a spectator right-clicking either crashes the client: the menu opens without the block's place. Small fixes, for the owner to say.
- The list can show a recipe the Fabricator then can't lay out (a mod's own shaped type), and, in a world with `doLimitedCrafting`, recipes not yet learned; JEI shows the Fabricator on special recipes too. The server refuses them, with a message.
- A cancel gives back the items, not the energy, and doesn't say so.

## A Fabricator job's payment through a crash
- Pinned down with a restart pair, `RestartGameTests.aFabricatorJobSurvivesACrashLikeAChest`: queue a job, save the chunk but not the player (as when the player flies off and the chunk unloads), crash. Both copies come back, 2 planks carried and 2 in the job, and a vanilla chest beside it given its planks the same way does exactly the same.
- The call (the owner: "your best calls", 2026-11-04): keep vanilla's window. A fix would need a crash-safe ledger covering every container, not the Fabricator alone. The test guards what matters: a payment is never lost, and the Fabricator never comes back worse than a chest. In CI's restart list; fault-checked (a Fabricator that didn't save its jobs comes back unlike the chest).

## Fabricator events
- `api.event.FabricatorJobQueuedEvent`: fired when a player queues a Fabricator job, every check passed and nothing paid yet. Cancel it and nothing is taken (the player hears "Something stopped that job"); change what the job makes, as long as it fits the nine output slots. `FabricatorJobFinishedEvent`: fired as a job puts its items out, read-only, with its owner. Both in `docs/design/extension-points.md` (extension rule 4; the owner left it to "your best calls", 2026-11-04).
- Test: `FabricatorGameTests.addonsHearAndShapeFabricatorJobs`, with test listeners on tagged players; fault-checked.

## The Fabricator on Forge Energy
- The Fabricator takes Forge Energy from any side into an 8,000 FE buffer. Each tick it works with 50 FE stored, it works 4 times as fast (the owner's answer of 2026-11-04: 4x at 50 FE/t), so a 2 s job takes half a second. Idle it spends nothing; body energy still pays for each job. Config `fabricator`: `fePerTick`, `feBuffer`, `feSpeed`.
- The screen says "4x faster" while it is; the goggles and Jade show the buffer and the speed-up. A row's tooltip now says what a job costs and how long it takes, which freed the column for the status.
- CC: `getEnergy`, `getEnergyCapacity`, `isPowered`.
- Tests: `FabricatorRulesTest.powerMakesWorkFasterAndNeedsATicksWorth`, `FabricatorGameTests.forgeEnergyMakesItFaster` (a 40-tick job takes 10 powered ticks and 500 FE, none idle), and the CC test's new rows. Fault-checked on the speed-up and on idle spending. Checked in the client.

## The Fabricator's Grid: patterns of ghost items
- A Grid tab in the list's place (the owner's answers of 2026-11-04: a tab over the list, the pattern saved on the block, ghosts paid from the inventory). Click a cell with an item on the cursor to lay its ghost (one, nothing taken); an empty cursor or a right-click clears it, Clear clears all. The crafting recipe the pattern lays out shows beside it, with the row tooltip; Make queues it (shift fills the queue), paid from the body like any job, and the ghosts stay.
- The pattern lives on the block entity: saved, synced, copied by Sable with the block, never dropped, spent or exposed to pipes. `FabricatorPatternPayload` sets a cell or clears all, only for a player, not a spectator, with that very Fabricator's screen open. CC: `getPattern`, `getPatternRecipe`.
- Where several recipes fit a pattern, the first the recipe manager finds wins, as at a crafting table (a test-pack recipe of any plank and an oak plank also fits two stacked oak planks).
- Test: `FabricatorGameTests.aPatternPicksARecipeAndIsKept`, fault-checked on the open-screen check, a ghost of one, and the save. Checked in the client: two ghost planks lay out sticks, the tooltip, Make queues from the inventory; no overlaps (F6).

## Dried Kelp from the Fabricator
- `void_reclaimer:fabricator/dried_kelp`: 4 Dried Kelp from 4 Carbon and 2 Ice dust, 2 energy, 2 s; no items. Space has no kelp (`docs/progression.md`, "Create machines": the Fabricator), and belts and the Spout need it: it was the last gap the reachability solver found in today's game. Placeholder price.
- The solver now reads today's game as opening everything: 4 of 4 Starship items, 3 of 3 payloads and the Catalyst, 437 Create items.
- Test: `FabricatorGameTests.theFabricatorMakesTubesAndWheels` makes a batch too.

## The Fabricator's first recipes: Electron Tubes and Crushing Wheels
- `void_reclaimer:fabricator/electron_tube`: an iron ingot, 2 redstone and a quartz, 4 Metallic and 4 Silicate, 8 energy, 5 s, for 2 Electron Tubes. `fabricator/crushing_wheel`: 4 andesite alloy and 4 andesite, 12 Metallic and 8 Silicate, 20 energy, 15 s, for 2 Crushing Wheels. Open from the start; placeholder prices. They break Create's loop, where Tubes need crushing and Wheels need Tubes (`docs/progression.md`, "Electron Tubes").
- `tools/reachability.py` knows the Fabricator: it runs crafting recipes and its own (`void_reclaimer:fabricating`), and it comes from the Replicator at First Dust. `docs/reachability.md` is written again.
- Test: `FabricatorGameTests.theFabricatorMakesTubesAndWheels`. Checked in the client: searching "tube" lists ours first and Create's own greyed; the tooltip gives the iron, redstone and quartz against what's carried, the dust against the reserve, and 8 energy, 5 s; a job took the dust and delivered two Tubes; JEI's Fabricator category draws the dust, energy, time, inputs and results, and the Fabricator shows as a crafting catalyst.
- The screen's search box lets go of the keyboard when the player clicks anywhere else, so JEI's keys and the inventory key work again after a search (found in the client check: a typed "e" closed the screen, an "r" went into the box).

## Known issues
- The solver's "today's game" (`SOURCES`) predates the asteroid stones and ores and the Heater, so its first row reads low; its scenarios add them. Bringing it up to date is a small change of its own.

## Gravity Generator, PR A: the block
- **Done:** `station/GravityGeneratorBlock` and `GravityGeneratorBlockEntity`: a block on any face (`FACING` points away from what it is fixed to), lit while it runs on Forge Energy (`RelayPower`'s rules: a dark one waits for 20 ticks of energy), switched off by a redstone signal (`POWERED`).
  - Settings: a `GravityMode` (point or plane, a new fixed set), a radius (1 to `shipBlocks.gravityMaxRadius`, 64) and a strength (0 to 1 of normal gravity). They are kept with the block and sent to clients, which will move their own player by them.
  - Changing them: right-click reads it; a sneak-click with an empty hand steps the radius (4, 8, 16, 24, 32, 48, 64, then 96 and 128 if the config allows); Create's wrench swaps the mode.
  - Power: `space/GravityField.fePerTick`, a base plus more with the radius squared and the strength (config `gravityFeBase` 5, `gravityFePerRadiusSquared` 0.1, `gravityFeBuffer` 20,000).
  - The pull itself is pure math in `space/GravityField` (point and plane pulls, overlapping fields capped at normal gravity, the 30° rule for standing), unit-tested (`GravityFieldTest`). **Nothing pulls yet:** that is PR B.
- **Peripheral:** `GravityGeneratorPeripheral`: `isOnline`, `isPowered`, `get/setMode`, `get/setRadius`, `getMaxRadius`, `get/setStrength`, energy (`docs/CC_PERIPHERALS.md`).
- **Recipe:** Replicator, Blocks, Starship milestone, 90 / 60 / 30 / 60 dust and 120 s (placeholder price).
- **Tests:** `GravityGameTests` (power and running out, the redstone switch, placing on a face, the sneak-click, the wrench and the cost, settings through a save and to the client, an unknown saved mode) and `CCPeripheralGameTests.theGravityGeneratorIsAPeripheral`.
- **Placeholders:** textures `block/gravity_generator_face`, `_face_lit`, `_side` and `_back` (programmer art, listed in `docs/art/ASSETS.md`).

## Gravity Generator, PR B: the pull
- **Done:** `space/GravityFields`: the generators loaded on each side (added and removed with their block entities, in deep space only) and their fields, worked out once a tick per level; one on a ship is turned into the world through the ship's pose, so the field turns with a station (tested in PR C).
- `ZeroGravity.isZeroG` now means "no world-down gravity here": false inside a field one can stand under (within `shipBlocks.gravityStandAngle`, 30°, of straight down). Everything in deep space still starts weightless; `ZeroGravity.update` (each entity tick, both sides) then:
  - sets a living thing's gravity to a standing pull's strength, or back to zero, and clears its fall distance where it can't stand;
  - adds any other pull to a mob's velocity on the server, and to what `#void_reclaimer:pulled_by_gravity_fields` holds (items, XP, falling blocks; a new extension point) on both sides;
  - adds any pull to a parked shell's or wreck's velocity (`BodyHost` has vanilla gravity off), and leaves a mirror alone.
- Every question about a body is asked at the middle of its box (`ZeroGravity.pullOn`, `isZeroG(Entity)`).
- Falls: none where nothing stands; under a standing pull, the distance times the field's strength, so a fall hurts as the height reaching the same speed at normal gravity.
- Flight: a body hovers in a standing field as on Earth (`ThrusterFlight.canHover`), and Mechs walk; its weight is the pull times `hover.weightFactor` along the pull (`ThrusterFlight.weight`, `down`; `FlightPhysics.step` takes a `down` vector). A Landing Module brakes only a fall under a standing pull. A walker flying in zero-G counts as engaged, and stays so into a field until it lands (`FlightInput.engagedNext`).
- `ProbeFlights.landingSpot` uses the heightmap only on a planet.
- **Review (independent reviewer agent, the old PC and T14 being offline):** nine findings, all taken except the server-sent field list (known limit below). Its four serious ones, each now with a test: fall distance from zero-G charged on landing in a field; a Mech dropping out of thruster flight into a field; falling blocks floating; weak-field jumps hurting.
- **Tests:** `GravityGameTests.aFloorFieldBringsThingsDownAndLetsGoWhenOff` (a pig, an item, sand and a shell come down; half strength, half gravity and weight; the deck below untouched; redstone ends it), `aWallFieldHoldsThingsToTheWall`, `aPointFieldPullsItemsAndXpInward`, `aFallFromZeroGIsNotChargedInAField`, `aWeakFieldsFallsAreSoft`, `anEntityTypeInTheTagIsPulled` (the GameTest pack adds snowballs), `FlightPhysicsTest.aFieldsWeightPullsWhicheverWayItPoints`, `FlightInputTest.aWalkerFlyingIntoAFieldStaysEngagedUntilItLands`. Twelve faults checked in seven runs, each caught by the test meant for it.
- **Known limits:** standing is world-upright (Sable), so a wall or ceiling field holds you to it rather than letting you walk on it (the spike's second half). The client works the fields out from its own loaded blocks: a field larger than the client's view distance, or a generator in a loaded chunk that isn't ticking (lit, using no power), can differ from the server's; a server-sent field list would settle both. The HUD's "falling fast" warning reads only straight down.

## Gravity Generator, PR C: on ships, and the overlay
- **Done:** a field on a ship moves and turns with it, through the ship's pose (`GravityFields`, from PR B); `GravityGameTests.aFieldTurnsWithItsShip` assembles a deck with a generator, turns it on its side (the pull goes sideways and nothing stands) and upright again about the vertical (it stands things again), in a batch of its own.
- **Debug:** `debug/GravityOverlay`, in photo mode's overlay (O, `/vrphoto overlay true`): each running field's sphere as three violet rings, its pull in pink (a plane's onto its surface, a point's inward from six sides), a label with mode, radius and strength, and a white arrow for the pull on you, with "stands" or "holds to a surface" in the facts and the shot's text file.
- **Fault-checked:** the field's facing not turned with the ship, its middle not moved with the ship, and the overlay's rings, each caught.

## Fix: the gravity tests' pigs no longer wander
- **Red main, 7739f253:** `GravityGameTests.aFloorFieldBringsThingsDownAndLetsGoWhenOff` failed in `tools/ci-local.sh`: the pig had walked onto the generator, a block above the floor, and in a second local run it was mid-jump when the test looked.
- **Root cause:** the tests' pigs kept their goals, so they wandered and jumped after landing. The test helper now removes a mob's goals: it still falls and is pushed, but stays where the pull puts it (NoAI would stop it moving at all, which the Sable spike's bench showed). The strict check stays.
- **Checked:** the gravity suite passed three runs in a row, and the floor test still catches gravity left off (the pig floats three blocks up).

## Ship blocks, PR 1: hull plating
- Three grades of plating, each a block, slab and stairs (`hull/HullGrade`, `ModBlocks.HULL`), the first of the ship and station blocks (the owner's answers of 2026-11-04): **Light Alloy Plating** (mass 0.3, hardness 0.8), **Hull Plating** (0.6, 1.2) and **Armored Plating** (0.9, 8). All lighter than stone on a Sable ship (stone is 1.0).
- Recipes: 8 Hull Plating from the Replicator at First Structure (6 Metallic, 2 Silicate, 20 s; placeholder price), or by Create compacting from an iron sheet and andesite alloy (toggle `shipBlockRecipes`). The Fabricator at Expansion makes 4 Light Alloy from 4 plates and an aluminum ingot (4 Metallic), and 4 Armored from 4 plates and two iron (6 Metallic, 2 Carbon). Slabs and stairs by crafting and the stonecutter.
- Sable masses in `data/void_reclaimer/physics_block_properties/` at priority 1100: Sable's own default to 1000 and the last applied wins, so a lower number loses to `#sable:light`, which holds every slab and stair. Packs can override at a higher priority. `DebrisRock.FASTEST` and `MASS` are now public constants.
- No CC peripheral: plating has no state or actions.
- Tests: `HullGameTests.hullGradesWeighAndBreakAsDesigned` (masses against stone, slab half, double slab and stairs whole, hardness against fast debris and a heavy crash, none crash-proof) and `hullPlatingRecipesOpenAsPlanned`. Fault-checked on a low priority, a soft armored grade and the Replicator milestone.
- Placeholder textures: `light_alloy_plating`, `hull_plating`, `armored_plating` (in `docs/art/ASSETS.md`).

## Ship blocks, PR 8: the Iris Hatch
- Iris segments on any face; touching ones across the same axis are one iris, 1 x 1 up to 16 x 16 (the owner's answers of 2026-11-04: "up to a 16x16 if that's possible so we can move shuttles through them"). A round opening grows from the middle (an oval in a rectangle); fully open it reaches the corners, so every segment is clear and a shuttle fits.
- Animated: eight blades turn 60 degrees as they draw back, drawn for the whole iris by one segment's block entity renderer (`IrisHatchRenderer`), from the pure `IrisShape` (ring sectors cut to the square).
- A segment lets things through only once the opening covers all of it. Partway and speed from a computer, redstone and hands as for the Sliding Hatch. `IrisHatchPeripheral`, sharing `MovingDoorPeripheral` with the Sliding Hatch; `hull/MovingDoor` is the door both share for `HullDoors`.
- Replicator at Expansion: 4 for 6 Metallic, 2 Silicate, 2 Carbon, 30 s (placeholder). Crafting: four Hull Plates around an andesite alloy make 4. Mass 0.25.
- Known: segments placed by command, not by hand, draw as 1 x 1 irises until the iris first moves. `getSize()` measures a door as it stands, for both kinds, so it is right even then (the full suite caught the Sliding Hatch's and the iris's reading what the segments last heard).
- Tests: `IrisShapeTest`, `HullGameTests.aSixteenBySixteenIrisClearsForAShuttle` (256 segments), `CCPeripheralGameTests.theIrisHatchIsAPeripheral`. Fault-checked on two drawers, clearing too early, ignoring redstone and an unregistered peripheral. Seen in the client: 6 x 6, eight frames each way at a quarter of its speed.
- No reviewer: the saved data is the iris's place in its motion and each segment's place in the square, which a fresh motion works out again.
- Placeholder textures: `iris_hatch`, `iris_blade`.

## Keeping items out of the Fabricator
- A new item tag, `#void_reclaimer:not_fabricated` (the owner's yes, 2026-11-04): a crafting recipe whose result is in it is neither listed in the Fabricator's screen nor run, so a pack (or the progression) can keep late items from showing early. Empty by default; listed in `docs/design/extension-points.md`.
- Test: `FabricatorGameTests.aTaggedItemIsNotFabricated`, with the test pack putting the flower pot in the tag.
- The reachability solver doesn't read the tag yet; with it empty, nothing changes.

## Objectives, part 1: what's next, and its numbers
- `replicator/MilestoneProgress` and `replicator/Objectives` (pure, unit-tested in `ObjectivesTest`): the next three milestones (not reached, prerequisites reached, no discoveries), each with a share from 0 to 1 and a line with the real numbers, an "all of" averaged with its first unfinished part shown. Lines for every built-in criterion type; others read "Keep going".
- The server sends them (`ObjectivesPayload`) after each milestone check when they change, and afresh after a login (`ObjectivesSync`); the client keeps them in `ClientObjectives`. The Logs tab's panel comes in part 2.
- Dimension names: Deep Space, Ruined Earth.
- Tests: `ObjectivesTest`; `ReplicatorGameTests.theObjectivesAreTheNextMilestones` (First Dust first, then First Structure; the payload survives the wire). Fault-checked.

## Objectives, part 2: the panel
- The Replicator's Logs tab opens on the Objectives (the owner's answers of 2026-11-04): the next three milestones, each with its title and percent, the numbers ("Dyson Sphere tier 1 of 4"), its hint cut to a line (whole in a tooltip) and a bar. The logs list moved to the lower box, and the chosen log's text to the right column, where the recipe tabs show the queue; the Logs tab no longer reacts to clicks where the queue would be.
- Checked in the client at 720p, GUI scale 3: the panel, its tooltip, the logs below and the log text; no overlaps (F6).

## Blocks that hold items keep them once aboard a ship
- Sable lifts a block into a ship (or sets it down) by copying its block entity and then setting the old place to air, which runs the block's `onRemove`. The Payload Chamber, Launch Controller, Terraforming Spire (its catalyst), Data Monolith and Probe Launcher dropped their items there, and both Railgun ends spilled their crate as a flight, so a station assembled or set down around one made its items twice. Each is now `Clearable`, which Sable empties after copying, as the Fabricator already is. Found by the Fabricator's review.
- `StationGameTests.everyBlockThatHoldsItemsKeepsThemOnceAboardAStation` (Aeronautics suite) builds a station with every block of ours that holds items, the Station Core's chest and a Relic Locker included, lifts it and sets it down, and checks that nothing drops, or flies off as a railgun spill, and each keeps its items. A new block that holds items goes in its `HOLDERS` list. It forgets nugget flights left by an earlier run first, as the world keeps them. Fault-checked: without the fix the five dropped 25 nuggets, 5 each, and the two railgun ends spilled 10.
- A ship through the Atmospheric Portal can't do the same: Sable removes a ship by unloading its plot's chunks (`ServerLevel.unload`), never by setting its blocks to air, so no `onRemove` runs (read in Sable 2.0.6's `ServerLevelPlot`).

## Known issues (for the owner)
- **Side effects of a lift:** the Launch Controller and Terraforming Spire take their assembly apart in `onRemove`, and the Data Monolith forgets its record there, so lifting one into a station undoes that as well. Items are safe now; the rest is a rare case.
- **Lost on a break:** the Heater holds fuel but drops nothing when broken, so its fuel goes with the block.

## Sable spike: ship cost, and bodies held to a turned deck (2026-11-05)
The owner asked for the spike before deciding between keeping Sable (option A) and our own physics (B or C). Both halves ran headless on the GameTest server, and the first also in the client.

**Ship cost** (`ShipCostBench`, three runs; `debug shipcost`): Sable's physics step against the 50 ms tick.
| Case | Tick, mean ms | Physics, mean ms | Physics, slowest ms |
|---|---|---|---|
| Nothing | 0.18–0.19 | 0.07–0.09 | 0.24–1.81 |
| Station, 5,736 blocks | 0.26–0.44 | 0.08–0.10 | 0.92–1.38 |
| 40 rocks drifting into each other | 0.61–0.84 | 0.39–0.44 | 0.85–3.71 |
| Shuttle through a 16 x 16 frame | 0.27–0.46 | 0.09–0.13 | 0.15–1.51 |
| 16 fans running aboard | 0.45–0.69 | 0.12–0.17 | 1.08–3.31 |
| All of them, 43 ships | 1.41–1.46 | 0.65–0.69 | 3.52–9.09 |
- Ship count: 10, 20, 40, 80, 160 rocks took 0.28, 0.26, 0.39, 0.62, 0.92 ms: about 5 µs a ship over a fixed 0.1–0.2 ms (ten physics steps a tick even with no ships).
- Block count: stations of 1,704, 5,736 and 20,712 blocks took 0.08, 0.08, 0.11 ms: a ship at rest costs about the same whatever its size.
- In the client (integrated server, software rendering under Xvfb, so frame rates only compare cases): tick 2.5–5.1 ms mean, physics 0.3–1.4 ms; frames 116 with nothing in view, 75 looking at the station, 113 at the rocks, 119 at the shuttle and the machines.
- Two slow ticks of 22 and 28 ms in the first run were outside physics and did not come back in two more runs (JIT or GC).
- **Verdict:** Sable is not a performance problem on the server: under 1.5% of the tick budget with every worst case at once.

**Bodies held to a turned deck** (`StationFrameBench`, two identical runs): a 9 x 9 deck turned 0° to 180°, a pig (a 0.9 cube) and an armor stand (a player's thin tall box) pulled onto it at normal gravity, pushed along it at 0.2 blocks a tick, then the deck spun.
- Square to the world (0°, 90°, 180°) both rest exactly on the deck, with no jitter, and move the full 8 blocks.
- At any other angle the world-upright box rests on its corner: off the deck by exactly what its half-sizes along the deck's normal give (the pig 0.55 to 0.64 instead of 0.45). Sable's collision of a box with a turned ship is exact, but the box never turns.
- Two of eighteen cases went through the deck: the stand at 30° (2.6 below it) and the pig at 135° (17 below). The same every run.
- Off a floor nothing gives friction (vanilla's ground only counts below), so on a wall or a slope a body slides as on ice.
- A spinning deck carries no mob (Sable tracked none): they slide off its edge.
- On a wall the player's box lies along the wall (0.25 off it), never standing out from it (0.99).
- **Verdict:** on Sable, gravity onto the six faces of a station square to the world could be made to work with our own code (friction, a turned box for the six directions, carrying with the ship as `ShipFrame` does for flight). Any other angle, or a tumbling station, needs our own collision of bodies in the ship's frame: the strongest reason found for option B. Performance is not a reason to leave Sable.

## The Probe Launcher's and Data Monolith's screens: spectators and ships
- A spectator right-clicking either crashed the client: vanilla opens a spectator's menu without the block's own code, so the client's menu had no place to read. Each block entity now writes its own place for every way of opening it, and gives a spectator no menu (vanilla's "can't open"); the launcher's aim payload refuses a spectator too.
- On a ship, both screens measured reach from the block's plot coordinates, about 20 million blocks from where the ship shows it, so they closed at once. They now use `Player.canInteractWithBlock`, which Sable patches, as the Fabricator does; the Monolith keeps its 40 blocks past arm's reach, as it opens from any stone of its shape.
- A menu keeps the block entity it was opened on, and closes if a new one takes its place.
- Tests: `ProbeLauncherGameTests.aSpectatorOpensNoLauncherOrMonolith` (spectators, the place written for the client, a new launcher in the same place) and, in the Aeronautics suite, `StationGameTests.ourScreensStayOpenAboardAStation`, which opens every screen of ours it finds aboard a station. Fault-checked: with the old reach, the launcher's and Monolith's screens would close aboard.
- The rule for a new block's screen, and for items aboard a ship, is in the `new-block` skill and `docs/design/ships-and-stations.md`.

## Ship cost readout and benchmark (the Sable spike's tools)
- **Done:** `debug/ShipCost` and `/void_reclaimer debug shipcost`: the server tick against Sable's physics step over the last 200 ticks (mean and slowest of each, the share, steps a tick), timed between Sable's own `ForgeSablePrePhysicsTickEvent` and `ForgeSablePostPhysicsTickEvent` (public API, no mixin), and every loaded ship with its blocks and position, biggest first. It prints to chat and the log.
- **Heavy ships:** `debug/HeavyShips`, the worst cases built with the real assembly code: a hollow station (48 across, 5,736 blocks), a field of 27-block rock pieces drifting into each other, a shuttle flying to and fro through a 16 x 16 frame, and a deck with a creative motor driving 16 Encased Fans. Test scene `heavy` builds all four.
- **Benchmark:** `gametest/ShipCostBench` times nothing, each case, all at once, rock fields of 10 to 160 and stations 24 to 96 across, each in its own batch, logged as `BENCH <case>:` lines. `GameTestFilter` runs a method ending `Bench` only when named or when a term is `bench` (`tools/gametest.sh main bench`), never in a full run or CI.
- **Photo facts:** every photo-mode shot's facts now start with the client's frame rate and the chunk sections it drew.
- **Results:** see the spike report (`docs/progress/sable-spike.md` and the published page). In short, Sable's physics takes under 1 ms a tick in every case, about 5 µs more per ship, and almost nothing more per block.
- **Tests:** `ShipCostTest`, `ShipCostGameTests.theShipCostReadoutTimesSablesPhysics` (fault-checked: steps not counted), `GameTestFilterTest.aBenchmarkRunsOnlyWhenNamedOrAskedFor`.
- **Known limits:** it times the physics step only; Sable's work on the server thread outside it (plot chunks, entities against ships) is in the rest of the tick. Client frame rates in the headless client come from llvmpipe (software rendering) and only compare cases with each other. Ships beyond the client's view distance unload into Sable's storage and stop costing anything, so the in-client numbers only count what is near.

## Ship blocks, PR 6: doors and hatches
- **Hull Door**: a steel door two blocks tall with a window, on our `BlockSetType` (`void_reclaimer:hull`: opens by hand, iron's sounds, no wind charge or arrow).
- **Hull Hatch**: our own block, mounting on any face (the owner's answer of 2026-11-04: floor and ceiling, or a wall). `side` is where the shut panel lies, `hinge` where the open one stands. Placed, it lies across the player's look on the near side, so it sits flush, and hinges on the block it went against. Instant, like vanilla.
- Both open by hand and by redstone. CC: `DoorPeripheral` (`isOpen`, `open`, `close`, `toggle`, `isPowered`), a capability peripheral; a script never moves one against a redstone signal (`HullDoors.setOpen`).
- Replicator at First Structure: a door for 4 Metallic and 1 Silicate, 2 hatches for 3 Metallic (placeholder prices). Crafting: six plates make 3 doors or 2 hatches. Masses 0.3 and 0.2.
- The hatch is not in `#minecraft:trapdoors`: vanilla reads a trapdoor's `facing` from that tag's blocks.
- The owner asked during this PR for sliding hatches, iris hatches up to 16 x 16, and hatches on any face, animated, with sliding hatches joining into one door; those are the next PRs.
- Tests: `HullGameTests.hullDoorsOpenByHandRedstoneAndScript` (hand, script, redstone, a wall hatch's shapes, placement on a floor and a wall) and `CCPeripheralGameTests.theHullDoorIsAPeripheral`. Fault-checked on a script that overrides redstone, an open shape that stays shut, placement on the far side and an unregistered peripheral. Seen in the client from above: every panel lies against the face it should.
- Found on the way: a test that turns a player must set `setYHeadRot` too; placement reads the head (`LivingEntity.getViewYRot`).
- Placeholder textures: `hull_door_bottom`, `hull_door_top`, `hull_hatch`, item `hull_door`.

## Ship blocks, PR 4: frames and trusses
- **Hull Frame**: a steel beam placed along any axis, mass 0.35 and hardness 2, lighter and harder than a Hull Plate. **Hull Truss**: an open see-through lattice, 0.15, hardness 1.
- Recipes: the Replicator makes 4 frames (4 Metallic, 1 Silicate) or 8 trusses (3 Metallic) at First Structure, 20 s each (placeholder prices). Crafting: three Hull Plates in a column give 6 frames; five frames in an X give 8 trusses. Create: a Mechanical Saw cuts a frame into 2 trusses (toggle `shipBlockRecipes`).
- No CC peripheral: no state.
- Tests: `HullGameTests.framesAreStrongAndTrussesLight`, more rows in `hullPlatingRecipesOpenAsPlanned`. Fault-checked on a heavy frame, a soft frame and a broken saw recipe. (A config condition with an unknown key still loads its recipe, on purpose, so turning a toggle's name into nonsense is no fault check.) Seen in the client.
- Placeholder textures: `hull_frame`, `hull_frame_end`, `hull_truss`.

## Ship blocks, PR 3: powered lights
- **Hull Lamp** and **Light Strip** (a thin panel on any face): they shine only on Forge Energy (the owner's answer of 2026-11-04), 1 FE/t, from a 4,000 FE buffer, light level 15. `hull/ShipLightBlock`, `LightStripBlock`, `ShipLightBlockEntity`, pure `LightPower`.
- Touching lights share their power, half of the difference each step, so one cable lights a row of about twenty; a gap breaks the row. Decided unattended: the owner said powered, not how power reaches each light. A redstone signal holds a light off for free (a lever is a light switch), also unattended.
- Lights step every 10 ticks, at offsets by position, and send the client an update only when their state or a quarter of the buffer changes.
- Replicator at Diversified: 4 lamps for 2 Metallic, 3 Silicate, 1 Carbon, 20 s (placeholder). Crafting: a Hull Plate, a Viewport and redstone give 2 lamps; 3 lamps give 6 strips. Masses 0.4 and 0.1.
- CC: `ShipLightPeripheral` (`isLit`, `isOn`, `setOn`, `isHeldByRedstone`, `getEnergy`, `getEnergyCapacity`, `getEnergyUse`). Goggles, Jade and a right-click readout say why a light is dark.
- Config `shipBlocks`: `lightFePerTick`, `lightFeBuffer`.
- Tests: `LightPowerTest`, `HullGameTests.aShipLightShinesOnlyOnPower` and `lightsShareTheirPowerAlongARow`, `CCPeripheralGameTests.theShipLightIsAPeripheral`. Fault-checked on no sharing, redstone ignored, free light and an unwired `setOn`. Seen in the client.
- Found on the way: `GameTestHelper.onEachTick` called from a scheduled task (any `inLoadedArea` body) adds hundreds of entries to the map `GameTestInfo` is walking, which rehashes it, and the running task runs again; feed per tick with a task that reschedules itself (`HullGameTests.feed`). Noted in `CLAUDE.md`.
- Placeholder textures: `hull_lamp`, `hull_lamp_on`, `light_strip`, `light_strip_on`.

## Ship blocks, PR 5: paints and hazard stripes
- Hull Plate in four tones from the GUI kit's palette, **Plum**, **Cyan**, **Pale** and **Dark**, and a **Hazard Plate** in yellow and black stripes, each a block, slab and stairs (the owner's answer: "a few tones"). 15 blocks; the family is now 32.
- Paint only: each weighs (0.6) and breaks (1.2) as a Hull Plate does. Their masses are two files on the tags `void_reclaimer:hull/painted` and `hull/painted_slab`, so a new paint needs no file of its own.
- Recipes: eight Hull Plates around a dye make eight (purple, cyan, white, black, yellow). The Replicator also makes 8 Hazard Plates at First Structure (6 Metallic, 2 Silicate, 1 Carbon; placeholder), to mark a dock before there are dyes. Slabs and stairs as for the grades.
- `HullGrade.PAINTS` and `EVERY`: one table still drives every plate block.
- No CC peripheral: no state.
- Test: `HullGameTests.paintedPlatesAreHullPlatesInColour`. Placeholder textures: the four tones are the Hull Plate recoloured; `hazard_plating` is stripes.

## Ship blocks, PR 2: viewports and deck grating
- **Viewport** (steel-framed glass, mass 0.4, hardness 1: sturdier than glass), **Viewport Pane** (joins like a glass pane, 0.15), **Deck Grating** (an open floor, 0.2) and **Deck Grating Slab** (a catwalk, 0.1, double 0.2). See-through, cut out, nothing spawns on them.
- Recipes: the Replicator makes 4 viewports (2 Metallic, 4 Silicate) or 8 gratings (4 Metallic) at First Structure, 20 s each (placeholder prices). Crafting: a Hull Plate and four glass give 4 viewports, 6 viewports give 16 panes, 3 gratings give 6 slabs (or the stonecutter, 1 for 2). Create: a Mechanical Saw cuts a Hull Plate into 2 gratings (toggle `shipBlockRecipes`).
- The plating blocks are now named Plate (Light Alloy Plate, Hull Plate, Armored Plate, their slabs and stairs), so they don't read like the body's Hull Plating Mk I to III modules; ids unchanged.
- No CC peripheral: no state or actions.
- Tests: `HullGameTests.viewportsAndGratingAreLightAndSeeThrough` and more rows in `hullPlatingRecipesOpenAsPlanned`. Fault-checked on an occluding block, a double slab at half weight and a viewport heavier than a plate. Seen in the client.
- Placeholder textures: `viewport`, `viewport_pane_top`, `deck_grating`.

## Showcase, blocks: a hall of every block, item and fluid
- The blocks wing of the showcase (`debug/showcase/blocks/`, `docs/showcase/blocks.md`): seven galleries of blocks, an archive of every item and a row of fluid tanks, slots 0 to 8.
- **Sorting:** `BlockCategories.of(path)` puts each block of `ModBlocks.BLOCKS` in a gallery by its id (hull, asteroid rock, ores, machines, Earth, relic), and anything no rule names in the catch-all gallery, so a block added later always shows. Blocks without an item are technical and left out. Unit tested (`BlockCategoriesTest`).
- **Layout (`Pedestals`):** pale plates every 3 blocks in rows of 12, a Holo Projector behind every three naming them left to right in plain English (the items' own names), and a room as deep as its rows. Stairs are turned to show their steps, a pillar stands on each axis, the hull door is placed as a player would, sliding and iris hatches are doors of four, a viewport pane is two joined.
- **Blocks that change the world when placed** hang in glow item frames: Data Monolith and Shield Pylon (each notes itself in its level's list and draws a ghost), Station Core (joins the station list, which speeds the Replicator near it) and Relay (writes its relay row). Every other block was checked for `onPlace`, `setPlacedBy` and `onLoad`: Backup Core registers only when a real player places it, the Helm grows its top, the rest only set an owner or read a signal.
- **Items archive:** chests of one of every item of ours, the creative tab's order first and anything it leaves out after; each chest's holo names its first and last item.
- **Fluids:** a filled Create fluid tank per fluid, apart so they don't join, each named on a holo.
- **Checks:** every gallery's GameTest confirms each piece it means to show is there (a door's two halves, a pillar's axis, a frame holding its item, a chest's items, a tank's fluid), and that each projector shows names, not lang keys.

## Showcase, bodies and remote control
- The bodies wing (`debug/showcase/bodies/`, `docs/showcase/bodies.md`), thirteen exhibits on row 4: a full preset shell of each chassis (`shell_drone`, `shell_mech`, `shell_ship`, `shell_shuttle`, and `shell_titan` over two slots, side on), `uplink` (the seat rig and a line of Relays), `relay_network` (the relay rig and a Holo Projector on the network map), `wreck` (an ownerless wreck with a few parts and metal), `parts_locker` (one of every section and module item, found by their data components), `backup_core`, `tether`, `helper_drones` (pad rig, two parked drones with no job, chests and asteroid rock) and `probe_launcher` (rig, motor stopped). Each label says what to do; supplies hold the shell items, creative energy, the Salvage Tool, the Body Blueprint, a Backup Core, a Tether Anchor, Helper Drones, and the launcher's casings, coils and payloads.
- Paints: the Ship (composed) is brass with copper, Ark White, Mind Black, Hazard Stripes and Fugitive Rust sections and two accents; the whole-model Drone, Mech and Shuttle wear tints; the Titan keeps the owner's colours.
- Shells belong to whoever ran the build, so the seat links to them. A rebuild stands one of each: any loaded host of the exhibit's id is discarded (a shell woken from comes back untagged, wherever the player woke), the fresh one takes a link number above the owner's list, and the list and outbox are told (`bodies/Shells`). A shell the owner is linked into is left alone. The wreck has no owner, so anyone salvages it and its emptying leaves no "gone" mark that would remove the next build's wreck.
- `link/BodyHost.spawnWithId`: a public way to spawn a host with a lasting id (for the wreck); the private method was already there.
- `LinkSignalGameTests.aSignalMapperShowsTheSeatAndTheRelays` sets the level's other relays aside while it reads the map and puts them back after: the map zooms out to every relay of the level, and the showcase GameTests' Relays (left at x 400 000 and beyond) made it zoom out past the seat.
- `StationGameTests.theShipOverlayReadsAShipsBoxAndMassFromSable` now removes any "Test Station" before it builds the scene. It read a station built by `theStationSceneAssemblesOnceEvenBuiltTwice` when that test ran in an earlier batch, and that station counted 48 blocks, not 47. Adding a GameTest class changed the aero suite's batches and brought this out every time; on main the two tests had shared a batch.
- Tests: the generated `showcase_<id>` GameTests for all thirteen; `ShowcaseShellGameTests.aShowcaseShellTakesALinkAfterARebuild` (link, wake a few blocks off, rebuild: one shell, back at its spot, a number above the link's, the list told, linkable again); `BodiesWingTest` (every label fits a projector, the locker's chests stand apart). Fault-checked in one run on every exhibit family (wrong body on all five shells, an empty wreck, no module chests, the anchor a block up, a drone with a job, no relay line, a plain map instead of the network): all 11 tests caught it; and the rebuild test on the number bump, the list rewrite and the discard.
- Known issues: a rebuild resets a shell, so anything left in a showcase shell's inventory goes with it. The rig's Backup Core has no owner (only a placed one is registered), so the label points to the one in the chest. A shell flown into an unloaded chunk is not found by the rebuild; when it loads, the higher-numbered rebuilt shell wins.

## Showcase, PR 0c: the command, the hub, the tour and the kit
- `/void_reclaimer showcase build|tour|list|kit|cancel` (`command/ShowcaseCommand`): exhibit and wing names are arguments, so a new exhibit adds no command word. Messages are plain text.
- `Showcase`: the catalog, hub first then each wing by slot, from each wing's own list (`BlocksWing`, `FactoryWing`, `ShipsWing`, `BodiesWing`, `SpaceWing`, `EarthGates`, `EarthVillage`; empty for now), checking ids are unique and no two exhibits share a slot.
- `HubExhibit`: a lit plate west of every row with how to get about and a directory of every wing's exhibits, made from the catalog as it is built.
- `Tour`: next and prev from the exhibit nearest the player, across dimensions; reads the label in chat; refuses while linked to a shell.
- `ShowcaseKit` (the owner's answer: the player's choice): a full body, Mech unless named, every milestone at once, dust and energy filled. It writes no world data.
- `Exhibit.slotAnchor(grid)`, so the hub and Earth's exhibits stand where they should; labels are drawn 1.5 times as big.
- Every exhibit gets a GameTest without anyone writing one: `ShowcaseExhibitGameTests` (and `ShowcaseAeroGameTests` for Sable exhibits) builds it twice through the real queue and checks its label, its chest, that every creative motor is stopped, its own `check()`, and that the second build is the same, with no second ship or entity (`ShowcaseChecks`).
- Docs: `docs/showcase/README.md` (commands, where things are, how to add an exhibit), a page per wing that `ExhibitsListedTest` checks, the commands in `docs/debug-commands.md`, a line in `CLAUDE.md`.
- Tests: `showcase_hub` (generated), `ShowcaseBuilderGameTests.theKitUnlocksEverything`, `ExhibitsListedTest`. Fault-checked on a kit that unlocks nothing and missing labels. Seen in the client: the hub built and toured to.

## Showcase: the whole world in one look
- `tools/showcase.sh [--fresh] [all|<wing>|<exhibit>]`: starts the headless client on `vrshowcase` (a new world with `--fresh` or the first time), runs `showcase build`, waits for the builder, tours every exhibit and photographs it. Writes `build/showcase/<id>.png` and `.txt`, `index.png` (every exhibit on one sheet) and `report.txt` (the build's messages and every label). It holds the heavy-job lock for the whole run, as a client is a heavy job.
- `tools/client-test/fresh_world.py NAME [--from vrtest] [--seed N] [--creative]`: a new world from another's settings without clicking the menus. A small NBT reader and writer that writes level.dat back byte for byte; it names the world, takes out the old player (you arrive as a new player), sets survival unless `--creative`, keeps Allow Commands, and copies `serverconfig`. Checked: vrtest's level.dat reads and writes back identical.
- Listed in `docs/debug-commands.md`.
- `tools/test_fresh_world.py` (in CI's tool tests): the NBT writes back byte for byte, and the new world is named, survival, commands on, without the old player.
- `showcase list` adds each exhibit's view (`view x y z yaw pitch`), and the script photographs from there with the photo camera, so the player's own body is out of the picture; `Tour.site(server, exhibit, owner)`.
- Tried on the hub in a fresh world: built in 13 ticks, toured and photographed.

## Showcase, Earth wing part 1: the portals and the Spire
- `debug/showcase/earth/`: three exhibits in `EarthGates`.
  - `earth_gate` (deep space, slot 0): an Atmospheric Portal frame, 12 by 6 inside as `PortalGameTests` builds it, on a pale floor and left unlit, with two Portal Igniters in its chest. Its build calls `PortalTravel.ensureGate` so Earth's return gate stands, and points `PortalLinks`' way back at this frame, as a trip through it would.
  - `earth_return_gate` (Earth): a label beside the game's own return gate, on a strip of levelled ground south of it, so nothing is built over the gate.
  - `earth_spire` (Earth): a Terraforming Spire facing south with a Scaffold tower, assembled by `SpireAssembly.assemble`, its creative motor stopped; the cost of one pulse in its chest (sized from the config) with goggles. It stands in the middle of sector 9, or of the first ruined sector once 9 is healed, and a rebuild that moves it says so.
- `EarthGround`: the showcase clears an exhibit's whole room, ground and all, so an Earth exhibit puts the generator's ground back a chunk a step (stone under three layers of slag, healed as a Spire heals where its sector is restored), levelled under a tower or a label. Views stand on the ground.
- Tests: `ShowcaseEarthGameTests` (batch `showcase_earth`): `showcaseEarthGates` builds both gate exhibits twice and puts the portal links back; `showcaseEarthSpire` keeps sector 9 ruined, builds the Spire twice and puts the bit back. Both use `ShowcaseChecks.problems` and `census`. `EarthExhibitsTest` (unit): the Spire's sector, and the ground's layers.
- Besides the new GameTest class and the wing's page, one change outside the package (below).
- Outside the package: `StationGameTests.theShipOverlayReadsAShipsBoxAndMassFromSable` also accepts 48 blocks. It counted 47, but a station another test built a batch earlier has grown its Helm's top by then; a new test class moved it into the later batch and it failed every run.

## Showcase, Earth wing part 2: the village and the airship
- Two exhibits in `EarthVillage` (`debug/showcase/earth/`):
  - `earth_village`: sector 10 healed a chunk a step with `Terraforming.swapColumn` and `rewriteBiomes` (the Spire's own profile), then `EarthRestoration.restore`; a Data Monolith set in its middle and raised with `VillageReadout.raise`, powered and hurried until its villagers have built every house trust allows (three with one sector healed) and one has come to each, then left dark: its buffer emptied, the creative energy block in its chest. The survivors are tagged so a rebuild sends them away, wherever in the sector they wandered. A rebuild skips the heal once the sector is healed. One healed sector moves the planet's sky to "healing", as it should.
  - `earth_airship`: in sector 10, north of the village, an airship of our kit assembled by Sable a block above a slag cradle, onto which it settles: an Airship Envelope balloon over an Aeronautics Hot Air Burner (its lever off), a Gondola Hull deck, two Airship Propellers and a Bio Engine on stopped creative motors, and a Helm. The engine is dry; slurry buckets, a fluid tank, a pump, pipes and a motor are in the chest.
- `EarthGround.levelled` takes several boxes, for the Monolith's pad and the label's.
- Tests: `ShowcaseEarthGameTests.showcaseEarthVillage` (batch `showcase_earth_village`, as its build is long): with `Site.SKIP_HEAL` and the sector marked healed by the test, the Monolith is raised and on the level's list, a house is finished, a villager came, and it is dark; the village, its Monolith and the sector's bit are put back afterwards. `ShowcaseEarthAeroGameTests.showcaseEarthAirship` (Aeronautics suite): built twice, one ship with its parts, idle, resting by its cradle, then removed. Fault-checked on a Monolith left powered and a lever left on (which also showed the lever lights the burner).
- Known: the Bio Engine is fuelled by piping, as in survival (it takes no bucket by hand), so its fuel line comes in the chest rather than built. Neither the airship's flight nor its lift has been tried in a client.

## Showcase, factory wing (2026-11-04)
- **What:** the factory row of the showcase world (`debug/showcase/factory/`, `docs/showcase/factory.md`): 17 exhibits, every machine and Create chain of ours, built idle with their creative motors at 0 RPM and what they need in a supply chest: the Electrolyzer, Spinner, Cloud Siphon, Heater, Quantum Receiver, Fabricator, Cargo Railgun, Holo Projector, and Create's Press, Fan, Mixer, heated Mixer, Compactor, Millstone, Crushing Wheels, Deployer and a Sequenced Assembly line. Each label says which motor to scroll to what speed and where the inputs go.
- **From the Ponder rigs** (`RigParts`, `RigExhibit`), each layout put down in one tick in its own order as a structure block would (a belt breaks if the queue's chunk by chunk order lays a segment beside one not yet there, and every slot's anchor is on a chunk's edge), with what a visitor needs added: a hopper under a chest feeds a Basin, a Millstone or the wheels, since items don't fall in deep space; the Electrolyzer's two pipes are pumps on a motor of their own, so water reaches it from its tank and the gas leaves for the other (Create's pipes move nothing without a pump); the railgun's Catcher stands 38 blocks from the gun; projectors read the Cloud Siphon and the Dyson Sphere.
- **The assembly line** is made from the Zero-G Precision Frame's recipe: a belt under one Deployer or Press per step of each loop, in order, so a frame is made in one pass, with the `assembly` rig's blocks. The rig itself needs a visitor to carry the item back to the start for each step.
- **The Cloud Siphon** stands at the densest spot of the nearest dense cloud within 3000 blocks of its slot (`DenseSpot`, pure, unit tested), worked out from the field alone, so every build of one world puts it in the same place. It keeps 48 blocks from any cloud's middle, where the deep space wing's `dust_cloud` exhibit stands, and out of the showcase's rows, so its room clears no other exhibit. With none in reach it stands in its slot, its projector says the siphon has no cloud, and its check fails.
- **Supplies** are the inputs of our own recipes of each machine's type, four runs of each, read from the recipe manager as `gametest/Rigs.recipes` does (`RecipeSupplies`): datapack recipes are included and a recipe a config turns off is not.
- **Tests:** the generated `showcase_<id>` test of each exhibit checks every block of its layout is in place (and the Fabricator idle, the Holo Projectors set, the siphon in a dense cloud). `FactoryRunGameTests` (`tools/gametest.sh main FactoryRun`) builds each exhibit that a test can run alone, scrolls its motors to 64 RPM and feeds it where its label says, and waits for what it makes. Unit tests: `DenseSpotTest`, `FactoryLabelsTest` (labels fit a projector unwrapped; slots don't overlap).
- **Known issues:** not seen in the client yet (labels' wording against what a visitor sees, the globe's size beside its neighbours). The run tests leave out the Quantum Receiver (it would change the world's Dyson Sphere), the railgun (it needs a player to link the card) and the Holo Projector (nothing to run). **`showcaseEarthVillage` (the Earth wing's test) failed in a full main suite on this branch**, though nothing here touches Earth: a level with no player and no forced chunk stops ticking block entities 300 ticks after its last forced chunk goes (`ServerLevel.tick`; the batch mixin releases them all as each batch starts, and the build queue's region tickets don't count), so the Monolith stopped after its first house. It passed on `main` only by the order of the tests before it. Fixed in the test: it holds the Monolith's chunk forced while it runs (`ShowcaseEarthGameTests`). **The same holds for a real build:** an Earth exhibit built while nobody is on Earth (a player building from deep space) gets 15 seconds of block entity ticks, so the village would stall there too; the builder's chunk holding (`LevelWorld.hold`) would need a ticket NeoForge counts as forced (a `TicketController`) to fix it. The heater exhibit's Levitite Blend inputs make Silicon-Carbide Slurry through the hopper (see the idea below).

## Showcase: the tour frames what an exhibit built
- `showcase tour` takes you to a view framed round what an exhibit actually built (`Tour.frame`: its blocks above its floor, not the label and chest at its front, its tagged entities and its ships, from Sable), from the north and a little east, looking down at its middle, near enough to fill the view (`Tour.framed`). An exhibit that chose its own view (the shells, Earth's) keeps it. The first photo run showed the default view stood 50 blocks back behind the label, so most exhibits looked tiny.
- The tour logs the view (`Showcase view <id>: x y z yaw pitch`), and `tools/showcase.sh` photographs from it; `--no-build` photographs the world as it stands.
- Test: `TourTest` (the framed view looks straight at the middle; bigger exhibits are seen from further, never closer than 8). Tried on all 55 exhibits.

## Showcase, PR 0a: Ponder structures for everyone, and one heavy job at a time
- `debug/PonderStructures`: `place(level, corner, name)` (moved from the GameTest-only `gametest/Rigs`, which now calls it), `load(level, name)` (a structure's blocks, air left out, for a builder that places them a few at a time) and `size(name)`. The first step of the showcase world (the owner's ask of 2026-11-04): its exhibits reuse the 29 Ponder structures.
- `tools/heavy.sh COMMAND`: runs a heavy job only when no other is running on this machine, in any checkout or session, through one lock (`/tmp/void-reclaimer-heavy.lock`), and waits for the Android build. The showcase's wing agents work in parallel and queue their builds through it. Listed in `docs/debug-commands.md`; `HANDOFF.md`'s heavy-job rule points at it.
- No behaviour change: the rig GameTests place their structures as before.
- Test: `PonderStructuresGameTests.aStructureLoadsAsItPlaces` (the press rig, block for block). Fault-checked on a palette read wrong.

## Showcase, PR 0b: the build queue
- The core of the showcase world (the owner's plan of 2026-11-04): `debug/showcase/`.
  - `Exhibit`: what an exhibit is: id, wing, slot, room, label, supplies, its build plan, its view.
  - `Wing`: hub, blocks, factory, ships, bodies, space, earth, one row each.
  - `ShowcaseGrid` (pure): 64-block slots on 320-apart rows from (-48 000, 600, -48 000), far from the scenes and the GameTests and above every wreck. `Footprint`: an exhibit's room.
  - `BuildQueue` (pure): jobs one after another, a budget of 4,096 block operations or 15 ms a tick, chunks held again every 20 ticks, steps that end their tick so two ships are never assembled together.
  - `Plan`: blocks, fills, the pale floor, Ponder rigs with every creative motor stopped at 0 RPM (the owner's answer: built idle), items placed as a player would, actions, Sable assembly, spawns, waits and `until`.
  - `ShowcaseBuilder`: around every exhibit, holds its chunks, removes its old ships and tagged entities, clears its room (containers emptied, not spilled), then labels it, fills its chest and records it in `ShowcaseState` (a deep space level attachment).
  - `Labels` (a Holo Projector and chests on pale plinths), `Supplies` (items by id, buckets, the creative motor and energy).
- `TestScenes.panel` is public, for the floors.
- Tests: `BuildQueueTest` (chunks and settling, the budget by ops and by time, actions alone in their tick, holds again, failure and cancel), `ShowcaseGridTest`, `ShowcaseBuilderGameTests.anExhibitBuildsIdleAndTheSameTwice`. Fault-checked on no clearing, running motors, old entities kept and a spilled chest.
- No command yet: that, the hub, the tour and the kit are PR 0c.

## Showcase, ships and stations wing
Six exhibits in `debug/showcase/ships/` (`ShipsWing`, page `docs/showcase/ships.md`), all built idle, each with a `check()`:
- `ship_helm` (slot 0): the ship scene's layout assembled as a ship, empty, uncharged and its motor at 0 RPM. A Chemical Thruster has no tank a bucket fills and a Create pipe moves nothing without a pump, so the ship also carries a Create Fluid Tank and a Mechanical Pump that the motor turns through a cogwheel, piped into the thruster. The RCS jets meet round two empty sockets (four at the bow, three at the stern, whose top is left open to reach in), so one Creative Energy block in each charges them all.
- `ship_ion` (slot 1): the `helm` Ponder rig as a ship, uncharged; the cell between its Ion Thrusters touches both and the Gyroscope.
- `chemical_thruster` (slot 2): the `chemical_thruster` rig on a bench, with its pipe swapped for a pump on a second motor and a cogwheel.
- `station` (slots 3-4): the `station` rig assembled through `StationAssembly`, named `site.shipName(0)` so a rebuild removes it; the visitor is the `helm` rig turned west, assembled a tick later as `site.shipName(1)` with its bow in the clamp's front cell and set back 0.1 blocks so the two ships don't press together. The lever docks it; docked, its Helm flies the station.
- `hatches` (slot 5): a hull room of world blocks, `HatchRoom` (pure, `HatchRoomTest`): a 4 x 3 Sliding Hatch door, a Hull Door and a 3 x 3 Iris Hatch in the wall you face, Hull Hatches in the floor, ceiling and east wall, and a dark row of Light Strips between two Hull Lamps. The builder calls each multi-block door's `setPlacedBy` once its blocks are down, as a hand would, so the doors know their size (a placed-by-command iris otherwise draws as 1 x 1 irises).
- `propulsion` (slot 6): a deck with a Create Propulsion Creative Thruster at each end and a lever on the keel beside each. Their exhaust leaves opposite their `facing`, so each faces inward.

Tested: the generated `showcase_<id>` GameTests (aero for the four ship exhibits, main for the bench and the room), and fault checks that each `check()` catches its fault (a motor left running, a ship misnamed, the station unnamed, a lever on, the doors unsized, the pump missing). Probes as a player would play them, run through `tools/fault.py` (each must break the idle check): the ship's pump fills its thruster from the tank and the sockets charge all seven jets; the ion ship's socket charges both thrusters and the Gyroscope; the station's lever docks the visitor; one Propulsion lever sends its ship off (out of the held chunks within 60 ticks: Creative Thrusters are strong); the bench pump fills the bench thruster (3680 mB in 120 ticks); one Creative Energy block against a lamp lights the row a light about every 10 ticks (8 of 11 after 80 ticks).

Known issues: a showcase ship flown out of its loaded chunks goes into Sable storage, and a rebuild's `ShowcaseBuilder.removeShips` sees only loaded ships, so a rebuild then leaves the old one out there, and it comes back if its chunks load (a framework matter, not this wing's). No placeholders.

## Showcase, deep space wing
- 21 exhibits in `debug/showcase/space/` (`SpaceWing`), listed in `docs/showcase/space.md`: `asteroids` (span 2), `dust_cloud`, one `relic_<design>` for each of today's 15 wreck designs (the two Earth crash designs shown whole in space; `great_ark` and `great_mind` span 3, `overseer` 2), `dyson` (span 2), `weather` and `test_starship`.
- `asteroids`: a small rock of each dust kind and a large metallic one cut in half, written block by block with the generator's own choices (`AsteroidChunkGenerator.blockFor`, `AsteroidVeins.of/at` over this world's vein registry), so the cut face shows ore, stone and rich rock. A screen names each rock.
- `dust_cloud`: stands at the middle of the nearest dust cloud within 4,000 blocks of its slot whose middle is in the build height and not among the showcase's rows (`DustCloudExhibit.choose`, pure), or at its slot if none. A lamp marks the middle and a screen gives the kind, radius, peak and the density there from `DustField.sample`.
- `relic_<design>`: `Relics.build` from a seed fixed for each design, moved behind a walkway, and written with `Relics.write` a chunk a tick, so its lockers get their loot tables, the prize locker is the same and the core its kind. A deep wreck is centred on its anchor; `great_ark` lies along x. Sizes in `RelicExhibit.DESIGNS` are what each seed builds; the label gives the locker count and whether it has a core, and the check holds the wreck to both.
- `dyson`: the launch scene's complex, idle: controller, Scaffold ring, the creative motor stopped, then `LaunchComplex.assemble`. Payloads and truss modules in the chest; the label gives the config's minimum RPM.
- `weather`: a screen per kind in the weather registry, from its file (`WeatherLines`, pure): name, id for `weather start`, where, how long and after what warning, what shelters you, what it does, and its signal loss and static.
- `test_starship`: `TestStarship.spawn`, tagged through `plan.spawn`.
- Fix: a Relic Locker cleared as `/setblock`, `/fill` or a showcase rebuild clears it (`Clearable.tryClear`) now drops its loot table too (`RelicLockerBlockEntity.clearContent`). Before, removing it right after rolled the loot and spilled it, and counted as the locker being opened.
- Tests: the generated `showcase_<id>` GameTests, each exhibit's own `check()` (every rock block as the generator would choose it, ore and rich rock on the cut; the lamp at a cloud's middle, or no cloud in reach of the slot; every wreck block in its room and as built, each locker with a loot table, the core's kind, the label's counts, no loose items; the complex assembled with its pad full and nothing loaded; a screen per weather kind; one starship round its spot), `ShowcaseSpaceGameTests.aClearedLockerSpillsNoLoot`, and the unit tests `SpaceWingTest` (labels fit a projector, rooms stay in their slots, a wreck exhibit per design, the cloud choice) and `WeatherLinesTest`.
- Known issues: a design a datapack adds has no exhibit (the wing's list has no registry access). The Relic Scanner and Wreck Finder lead to the world's own wrecks, not the showcase's. Taking a showcase wreck's core, or opening a coreless showcase wreck's locker, can mark a real wreck dark if one lies within 190 blocks across (`RelicBeacons.wreckAt` ignores height). The `dust_cloud` room may stand inside an asteroid; it clears its own room.

## Ship blocks, PR 7: the Sliding Hatch
- A steel panel across the middle of its block that slides aside into the wall, on any face (the owner's answers of 2026-11-04). Touching hatches across the same axis that slide the same way join into one door of up to 256 blocks (16 x 16), wide enough for a shuttle, and move as one. Open, a block is empty, so a ship passes.
- Animated: every panel slides the door's whole width, eased, in 10 to 40 ticks by width. Drawn by a plain block entity renderer from the block's own baked model, rather than GeckoLib as the owner's option said; it looks the same with less to keep in step.
- A computer can send a door partway and set its speed, 0.25 to 4 times (the owner's ask during this PR). Partway, the blocks the panels have wholly cleared let things through, from the side away from the wall. `SlidingHatchPeripheral`: `isOpen`, `open`, `close`, `toggle`, `isPowered`, `getOpenness`, `setOpenness`, `isMoving`, `getSpeed`, `setSpeed`, `getSize`.
- Redstone at any block holds the door fully open; a hand toggles it. A hatch placed beside a door takes its slide; placing or breaking one works the door out again.
- Replicator at Diversified: 2 for 4 Metallic, 1 Silicate, 1 Carbon (placeholder). Crafting: two Hull Plates and an andesite alloy make 2. Mass 0.25.
- Tests: `DoorGroupsTest`, `HullGameTests.slidingHatchesJoinIntoOneDoor`, `CCPeripheralGameTests.theSlidingHatchIsAPeripheral`. Fault-checked on no settle on removal, the wrong half clearing, an unclamped speed, joining any slide and a script against redstone. Seen in the client: shut, mid-slide and open, at quarter speed.
- No reviewer: the saved data is the panel's place in its slide, which a wrong value only draws wrong for a moment.
- Placeholder texture: `sliding_hatch`.

## The reachability solver sees today's game
- `tools/reachability.py` reads what asteroid rock gives from its generated loot tables (stones, ice and snow by the Harvester, ore drops), so its "today's game" can't fall behind the rock. It gives the Heater's heat once a Heater and Carbon Flakes can be made (superheat with a Crafts & Additions alternator turning), and checks heat as the solve goes: it used to drop every heated recipe before the solve began.
- It knows a placed log stripped with an axe, a right-click no recipe file holds; without it no Andesite Casing, so no press, mixer or depot.
- Today's game now reads 3 of 4 Starship items and 424 Create items (it read 0 and 3). The one gap left is Dried Kelp, for belts and the Spout: the plan's "kelp from the Fabricator".

## Test: the ship overlay counts the station's blocks exactly again
- `StationGameTests.theShipOverlayReadsAShipsBoxAndMassFromSable` expects 47 blocks again. The Earth showcase accepted 48 too, because a station that an earlier batch's test built was read; the bodies showcase fixed the cause (the test removes any old "Test Station" and builds a fresh one), so the tolerance hid nothing and is gone.

## No crafting table, and wood from the Replicator
- The vanilla crafting table's recipe is gone (the owner's answers of 2026-11-04): datagen writes `minecraft:crafting_table` over with the same recipe behind the new `materials.craftingTableRecipe` toggle, off by default. The Fabricator crafts instead; a table found in a wreck still works, and a pack or player who wants the recipe back turns the toggle on.
- The Replicator makes oak logs, and oak planks four at a time, from 8 Carbon each at First Dust (placeholder prices): space has no trees, and planks feed most early Fabricator recipes.
- Test: `FabricatorGameTests.noCraftingTableButWoodFromTheReplicator`.

## Fix: a burning air filter was lost on death
- **Found** going over the repository (the owner's ask of 2026-11-06). `ModAttachments.AIR_FILTER_SECONDS`, the seconds left in the filter a body is burning, was not kept on death, though the body is (`docs/design/body.md`): a filter part half used was gone at the respawn.
- **Fix:** `.copyOnDeath()`.
- **Test:** `WeatherModuleGameTests.aBurningFilterOutlivesADeath`.
- **Fault checked:** without `copyOnDeath`: caught (37 seconds before, 0 after the respawn).

## Fix: a Backup Core built into a station fell off its owner's list
- **Found** going over the repository (the owner's ask of 2026-11-06), checked by hand. A core's block moves into the ship when a station is assembled around it, and is a new block there: the old place was unlisted (`BackupCoreBlock.onRemove`) and nothing listed the new one, except a sunlight charge. A full core never charges, so it was gone from the death screen for good. The same for a core set down again, or carried through the portal. And the owner's reach to rename or charge a core aboard a station was measured against the ship's plot, thousands of blocks away, so it always failed.
- **Fix:** each core has its own id (saved; one made before this gets one when it loads). Each block entity, once its owner is online, makes sure the owner's list has it where it is now (`BackupCores.relist`): `BackupCoreList.with` replaces the same core by its id or its place. A core missing from a full list stays off it, its owner is told in chat (`message.void_reclaimer.core.not_listed`), and it is tried again when it next loads; a sun charge or a rename never adds it to a full list either (`onCoreChanged`). `BackupCoreList.Entry` gains an optional `core` id (saved and synced; a list saved before reads as before). The owner's reach to rename or charge a core, and the core screen's, is `canInteractWithBlock` (`BackupCores.REACH`, 4 past their own reach), which Sable makes work aboard a ship.
- **The id's key:** the block entity first saved its id under "id", which a chunk's save (`saveWithFullMetadata`) overwrites with the block entity's type, so every load made a new id; the first GameTest run caught it ("the core aboard is not the one placed"). It is saved as `core_id`. The Station Core has the same clash (its own fix).
- **Tests:** `CoreChargingTest.aCoreThatMovedReplacesWhereItWasAndTheChoiceFollowsIt` and `aListSavedBeforeCoresHadAnIdStillReadsAndAnIdIsKept` (unit); `BackupCoreGameTests.aCoreKeepsItsIdThroughASave`; `StationGameTests.aBackupCoreBuiltIntoAStationStaysListed` (aero): a full core assembled into a ship is listed once, at its place aboard, and its owner beside it renames it.
- **Faults checked:** the id saved under "id": caught (the type came back in its place). No relist from the block entity: caught (an empty list). `usable` measuring as before (`Vec3.distanceTo` from the plot place): caught (could not rename). Measuring with `player.distanceToSqr(pos.getCenter())` instead was NOT caught: Sable corrects `Entity.distanceToSqr(Vec3)` for a point in a plot, though not `Vec3.distanceTo`, so the core screen's old check (`distanceToSqr`) probably did stay open aboard; it uses `canInteractWithBlock` now, the documented rule.
- **Known issues:** a core whose ship is removed while unloaded stays listed as "aboard an unloaded ship" (the list can't tell an unloaded ship from one gone without reading Sable's storage). The choice for the next respawn does not follow a core through assembly or set-down: Sable sets the old place to air, `onRemove` unlists it and clears the choice, and the copy lists itself again with none. It follows only through the portal. The choice lives only between a death-screen click and the respawn, when nothing is assembling, so this was left. The death screen measured a station core's distance from its plot (millions of blocks); fixed since, see "Death screen: a ship's core shows its real distance".

### Reviewer's findings (2026-11-06), and what was done
1. The GameTest's choice assertion and the claim that the choice follows the core through assembly: dropped (see Known issues).
2. Rename and charge aboard a station failed (`usable`, `Vec3.distanceTo`: confirmed by a fault). The screen closing at once: probably not, since Sable corrects `Entity.distanceToSqr`; both use `canInteractWithBlock` now.
3. `onCoreChanged` had no full-list check: it has now.
4. A core declined by a full list: its owner is told; it is tried again when it next loads (the default taken, under Decisions pending).
5. Death-screen distances from the plot: left, in the ideas.
6. `/clone` or Ctrl+pick-block gives two blocks one id: creative only, left.
7. Tests: an old list without `core` now has a unit test; a block entity without `id` takes a new one (`loadAdditional`), not tested alone; no portal case with a core aboard yet.

### Ideas for the owner (from the review)
- A debug command `core list <player>`: each entry's id, stored place, place in the world, whether its ship is unloaded or gone, and owned cores in loaded chunks missing from the list.
- Decide what a fourth core means (old saves can have more than 3): tell the player when one can't be listed, or count physical cores instead of list entries.
- Store each core's last known place in the world in its entry at `refresh`, so the death screen shows real distances for station cores. (Done: "Death screen: a ship's core shows its real distance".)

## Bare ids in body data read as ours
- **Why:** a rule break the repository review found (extensibility rule 9: ids default to our namespace when bare, `ModCodecs.ID`). A socket's `accepts`, a section's `socket_type` and the `shell_body` component used `ResourceLocation.CODEC`, so a datapack writing `"rotor_arm"` got `minecraft:rotor_arm`, which nothing fits.
- **Done:** all three read with `ModCodecs.ID`. A full id reads as before, and they are written in full as before, so saves and synced data are unchanged.
- **Test:** `BareIdsTest` (unit): a socket's bare `accepts` and a section's bare `socket_type` read as `void_reclaimer:`, and a section writes its id in full.
- **Fault checked:** both codecs back to `ResourceLocation.CODEC`: caught by both tests ("but was: <minecraft:rotor_arm>").

## Fix: a CogScript update could stop the game starting
- **Found** going over the repository (the owner's ask of 2026-11-06), checked by hand. `CogScriptHoloMixin`'s inject had `require = 0`, but it shadows the addon's `computer` field and `onMainCall` method, and it sat in our required mixin config: an addon update renaming either would fail the whole config and the game would not start.
- **Fix:** the mixin moves to its own config, `void_reclaimer.compat.mixins.json`, `required: false` (listed in `neoforge.mods.toml`): such an update costs programs the `holo` module, as `docs/ADVANCED_COMPUTER_TECHNIC_PATCH.md` already said it should.
- **Test:** `HoloGameTests.theCogScriptMixinInstallsTheModule` still passes from the new config.
- **Fault checked:** the compat config with no mixins in it: caught ("holo is not defined"), so the test sees the config doing the work. The log shows `void_reclaimer.compat.mixins.json` found and selected. What an addon update renaming a shadowed field does to a non-required config was not simulated.

## Lighter session starts, nothing lost (the owner's rule on where text goes)
- **Why:** the brief from the claude_mods session, 2026-11-06 (`~/Projects/claude_mods/briefs/reclaimer-context.md`). A fresh session's first request was about 55k tokens: `CLAUDE.md` 11.9k and the memory index 3.6k of it. Its startup reading took it to about 93k, leaving about 25k for work before the automatic handoff at 120k. The owner said yes to the plan, asked that the layout be kept in future sessions, and asked for a size guard.
- **Done:**
  - `CLAUDE.md`, 30,389 characters to 16,023. It keeps the rules and the map word for word: vision, core design, technical constraints, workflow rules, branches, extensibility and its fixed sets, conventions, and the design docs index (now a list).
    - The startup line now reads only `HANDOFF.md`'s "Where things stand" and the standing rules, and names the rest with when to read it.
    - A new owner's rule, "Where text goes", says where each kind of text belongs.
  - Testing's harness detail went to the `gametest` skill; unit tests, `fastTest` and CI went to `docs/testing.md`.
  - The debug tools' explanations went to `docs/debug-commands.md`, "How the tools work". The read-first rule and the fast-client line stay.
  - Toolchain and performance-mod compatibility went to `docs/toolchain.md`, with pointers left behind.
  - `HANDOFF.md`, 34,526 characters to 13,455: where things stand, the start and the standing rules.
    - "This machine" and the Aeronautics spike went to `docs/machine.md`.
    - Commands and GameTests went to the `gametest` skill.
    - Client checks, helper commands, photo mode and JEI screenshots went to `client-test`.
    - Placeholder art and the art workflow went to `art`.
  - Area `CLAUDE.md` files, each under 3,000 characters, loaded only when work is there: `ship/motion` (Sable's API only, the layer's order, the stop rules' fuzz, test traps), `link` (save order), `railgun` (save order, #478 and #484), `space/hold` (held bodies' frame).
  - `ContextSizeTest` (in `fastTest`):
    - `CLAUDE.md` and `HANDOFF.md` stay under 17,000 characters each, and the test names the biggest sections when they don't;
    - area `CLAUDE.md` files stay under 3,000;
    - every skill has its folder's name and a description that says when to use it.
  - Pointers that named moved sections now name their new homes: the `verify` skill, `tools/verify.sh`, `tools/heavy.sh`, and the client-test scripts.
  - The memory index (outside the repo) went from 9,404 bytes to 4,994: one short line each, with page-and-answers pairs on one line. Three memories were deleted because the start already loads their facts: "check debug commands first", "moved machines", and the done "next stages" queue. Their one extra trick, printing the true command list, is now in `docs/debug-commands.md`.
- **Checked:**
  - Three distinctive facts per moved section were found in each new home, 45 of 45, none still in `CLAUDE.md` or `HANDOFF.md` (the table is in the merge's text).
  - Every line of the old two files is found verbatim in the new set, except the lines rewritten on purpose:
    - the startup line;
    - the unit-test bullet, split into its rule and its detail;
    - the client-checks and debug intro lines;
    - the design docs table, now a list;
    - `HANDOFF.md`'s intro;
    - headings that became skill sections.
  - Fault: the guard's limit lowered under the file's size, caught ("CLAUDE.md is 16023 characters, over 15000", with its sections).
- **Known:**
  - `CLAUDE.md` is about 16,000 characters, about 6.3k tokens at the 2.55 characters a token measured. The sections kept word for word alone are about 13,100 (about 5.1k), so the brief's 5k can't be met without moving something on its keep list. The fixed sets list and workflow rule 8's CI details are the biggest candidates, and need the owner's say.
  - The guard sits at 17,000, not the 16,000 first said, leaving room for about one new rule.
  - A fresh session's context after its startup reading, and `/fit`'s memory figure, can only be measured in a new session.

## Lighter session starts, part 2: a smaller CLAUDE.md, a current HANDOFF.md, a PROGRESS.md warning
- **Why:** the owner ran `/fit suggest` on 2026-11-06 and asked for its points 6 to 10. Measured, the sections it named come to about 1,850 characters, not the 3k tokens it said, so the owner chose from three versions on 2026-11-06 (fixed sets out, one-line pointers, Branches dropped). Reading `HANDOFF.md` for the trim showed the bigger problem: its "Where things stand", the first thing every session reads, was dated 2026-11-02 and named the asteroid tug as next, and "Start here" (2026-10-31) pointed at `CLAUDE.md` sections that no longer exist.
- **Done:**
  - `CLAUDE.md`, 16,023 characters to 13,737 (about 900 tokens less at 2.55 characters a token):
    - the fixed sets list moved word for word to the end of `docs/design/extension-points.md`, as "Fixed sets (enums by design)". Extensibility rule 2 now points there, and the design docs index says every enum goes there;
    - Vision & lore keeps its first two sentences (no enemies, no combat, the danger is the environment and your own flying). The whole paragraph moved word for word to the top of `docs/design/plans.md`;
    - Toolchain and Performance-mod compatibility became one section. Where versions live, the generated `neoforge.mods.toml` and the Gradle commands moved to `docs/toolchain.md`; the performance mods' rule stays word for word;
    - Debug tools keeps the owner's read-first rule word for word. The fast-client line went, being already in the `client-test` skill, and so did the "How the tools work" pointer, which `docs/debug-commands.md` gives itself;
    - Branches went: it repeated workflow rule 7 and the standing rules, and its "(or pair of small phases)" was overtaken by the small-PR rule.
  - `HANDOFF.md`, 13,455 characters to 7,612:
    - "Where things stand" rewritten for 2026-11-06: the ship layer as the current track, what is on `main`, and the owner's order (the rest of the ship events, the Station Anchor with its power answers, debug readouts, the extras, then the build order in `docs/design/plans.md`);
    - the old "Where things stand" (2026-11-02) and "Start here" (2026-10-31) moved word for word to a new `docs/history.md`. Their still-current parts went to their homes: the machines line to `docs/machine.md`, the fault-check lesson to `docs/testing.md`, and "Waiting on the owner" and the Retro Diffusion key rule into the standing rules. The Sable facts were already in `docs/design/ships-and-stations.md` and `ship/motion/CLAUDE.md`;
    - **the owner's new rule (2026-11-06): more than 3 questions go on a decisions page**, and 3 or fewer through AskUserQuestion. It replaces the "interview with AskUserQuestion" line in the standing rules;
    - the intro no longer says to read `PROGRESS.md`, which contradicted `CLAUDE.md`'s "never whole", and the CC peripheral rule points at `docs/design/ships-and-stations.md` and the `new-block` skill instead of a `CLAUDE.md` section that moved.
  - Two hookify rules (the owner installed hookify the same day and chose a warning, not a block). They warn when `PROGRESS.md` is written outside `tools/progress_fold.py`:
    - `.claude/hookify.warn-progress-md-edit.local.md` for Edit and Write;
    - `.claude/hookify.warn-progress-md-shell.local.md` for `sed -i`, `perl -i`, `>`, `>>`, `tee`, and a Python `write_text` or `open(..., 'w')`.

    They are committed so every checkout has them. Hookify reads them from the session's working directory, so they take effect once the primary checkout is on this commit.
- **Checked:**
  - Every line of the old `CLAUDE.md` and `HANDOFF.md` is found word for word in the new set (both files, `docs/`, the skills and the area `CLAUDE.md` files), except the lines rewritten on purpose: the toolchain line, the debug tools' second paragraph, Branches, the extension-points index line, Extensibility rules 2 and 8 and the table line, `HANDOFF.md`'s intro, date and heading, the new-features rule and the CC peripheral pointer.
  - The hookify rules, run through hookify's own `pretooluse.py`: they warn on `sed -i`, `>>`, `tee -a`, a Python `write_text` and an Edit of `PROGRESS.md`, and stay quiet on `sed -n`, `grep ... > /tmp/x`, `git diff`, `git show`, `tools/progress_fold.py` (with a following `git add PROGRESS.md` too), an Edit of a `docs/progress/` file and of `PROGRESS.md.bak`.
- **Known:**
  - `HANDOFF.md`'s "Where things stand" points at `.claude/handoffs/` for the branch names. Those files are on this machine only and are not committed, so the T14 and the old PC don't see them.
  - The hooks only see the tools' input: a script that writes `PROGRESS.md` by a path it builds itself is not caught.

## Datapack shell bodies
- **Why:** the owner's yes of 2026-11-06 to an idea from the repository review. A Remote Shell naming a datapack's chassis stayed folded (`docs/progress/remote-shell-chassis.md`), because only the built-in chassis had a basic body, in code.
- **Done:** a chassis may declare `basic_body` (`api.body.Chassis.BasicBody`): `sections`, socket id to item stack (`id`, `components`; a datapack's section is an item with a section component), and an optional `core` module (a Mk I core if none). The codec refuses a section for an unknown socket, and a basic body with nothing in the core socket. `Bodies.basic(chassis)` builds it with a Mk I thruster and storage pod on every mount that takes one, sharing `withModules` with `Bodies.preset`. `Chassis.withWalks` now keeps `half_of`, `trim` and the basic body (it dropped the first two; only the Mech used it, before `withoutTrim`, so nothing changed). `RemoteShellItem.bodyOf(stack, access)` uses a declared basic body first, then the built-in one; a probe delivers the same. Row in `docs/design/extension-points.md`; the test pack's tripod declares one.
- **Tests:** `RemoteShellGameTests.aShellOfADatapackChassisUnfoldsIntoItsBasicBody` (the tripod's core section and two of its legs, a Mk I core, two thrusters); `aShellOfAChassisWithNoBasicBodyStaysFolded` now names an unknown chassis, and checks that `Bodies.basic` of the tripod without its basic body is null.
- **Fault checked:** `bodyOf` ignoring a declared basic body: caught ("it unfolded into 0 shells").

## A broken Electrolyzer keeps its fluids
- **Why:** the owner's yes of 2026-11-06 to an idea from the repository review: the Spinner and the Cloud Siphon drop their items when broken (`docs/progress/machine-drops.md`), but the Electrolyzer's water and gases were lost.
- **Done:** data component `void_reclaimer:tanks` (a list of fluid stacks, `ModDataComponents.TANKS`, in `docs/design/extension-points.md`). `ElectrolyzerBlockEntity` puts its three tanks in it (`collectImplicitComponents`) when any holds something, and fills them from it when placed (`applyImplicitComponents`); its loot table copies the component from the block entity. No tooltip on the item yet.
- **Test:** `MachineGameTests.aBrokenElectrolyzerKeepsItsFluids`: 700 water and 300 oxygen, broken, the item holds them, placed again from it, the tanks do.
- **Fault checked:** the loot table copying another component instead of the tanks: caught ("the dropped Electrolyzer's tanks: null"); placing it no longer pouring the tanks back: caught ("placed again it holds 0 water and 0 oxygen").

## The frames scene keeps its Gravity Generators powered
- **Found:** the "client feels no Gravity Generator pull on a ship" reading in Phase 2.1's client check was not a client bug. New photo-facts lines show that the client loads all 8 of the scene's generators and feels their pull ("Client: 8 Gravity Generators loaded, 8 running", each field's centre and radius). But the scene filled each buffer once. At 6.6 FE a tick (radius 4), or 11.4 (radius 8), 20,000 FE lasts 1.5 to 2.5 minutes, then the fields go dark.
- **Fix:** `debug/FrameScenes` puts Crafts & Additions' Creative Energy block behind each generator, in the floor, wall or deck it stands on, so the fields stay on.
- **Debug:** photo facts list the Gravity Generators the client has loaded and running, and each field near the camera, with its centre, radius, mode and whether it is on a ship.
- **Test:** `TestScenesGameTests.theFramesSceneHoldsItsPigs` also checks that all 8 buffers stay within a tick's spend of full after 100 ticks. Fault checked: without the source the buffers read 19300 and 18800.

## Fix: local GameTest runs start without the last run's saved level data
- **Found:** four railgun tests failed on a reused local world (`run/world`), and never on CI's fresh one: `breakingAnEndGivesBackWhatItHeld` (two crates), `aCatcherCatchesACrate`, `aCatcherCatchesOnlyOnce` and `withNoPowerACrateComesDown` ("it holds 2").
- **Cause:** railgun shots in flight are a level attachment, written to the disk the moment they leave (`RailgunFlights.launch` saves level data at once). A run that ended before a shot landed left it saved. The world's saved attachments held a spill bound for (213200, 80, 0) carrying 7 diamonds, the very test's spot and load. It came down once a long run's clock reached its time. Short, filtered runs never got that far.
- **Fix:** `tools/gametest.sh` deletes each level's `neoforge_data_attachments.dat` at the start of a run, beside entities and `chunks.dat`, so a local run starts with the level data a fresh world has. A restart test's second half (`VR_KEEP_WORLD`) keeps it, as before.
- **Checked:** the full main suite on the reused world that had failed twice passed, 876 of 876, and the stray flight was gone. `CLAUDE.md`'s line on what `tools/gametest.sh` clears now says so.

## The PROGRESS.md warning moves into reclaimer-guard, and the project's plugins are committed
- **Why:** hookify's "warn" only sends a `systemMessage`, which the owner sees and Claude never does (`core/rule_engine.py`), so the hookify rules from `docs/progress/context-trim.md` couldn't stop Claude editing `PROGRESS.md`. The owner chose to move the warning into their `reclaimer-guard` mod, and to commit the plugins they enabled.
- **Done:**
  - The two `.claude/hookify.*.local.md` rules are gone. hookify stays enabled, with no rules.
  - `reclaimer-guard` (outside this repo: `~/.claude/mods/reclaimer-guard`, copied to `~/Projects/claude_mods/mods/reclaimer-guard`) lets the write run and then adds a note to the tool's result, the `context` a `tool.call` hook may give: the model reads it and the person doesn't. It fires on:
    - an Edit or Write of a worktree's own `PROGRESS.md`;
    - a shell `sed -i`, `perl -i`, `>`, `>>` or `tee` into it;
    - a Python `write_text` or `open(..., 'w')` of it.

    The note says where the text goes instead (`docs/progress/<slug>.md`, its two list headings) and to take the change back out unless this is the fold or the owner asked. `$.ui.log` leaves a dim line for the owner. `/guard off` pauses it, as it does the refusals, and `/guard` lists it.
  - `.claude/settings.json` gains `enabledPlugins`: jdtls-lsp, pyright-lsp and hookify, which the owner installed on 2026-11-06.
  - `docs/machine.md` gains a line on what the guard does.
- **Checked:**
  - The guard's tests (`claude plugin test`) pass 19 of 19, with three new ones: Edit and Write warn and still run; shell writes warn while reads, `git diff`, `git show`, the fold and a heredoc note do not; quiet outside the project and while paused.
  - Faults, each caught: the note dropped (3 tests fail); any project file counted as `PROGRESS.md` (1); the Python write rule removed (1).
  - A fourth fault, removing the fold's exemption, went uncaught. The fold writes `PROGRESS.md` from inside its script, so its command never matches a write pattern, and the exemption was removed as dead code.
- **Known:**
  - The note arrives after the write, not before it. A `tool.call` hook can only refuse before, and the owner asked for a warning, not a block.
  - The patterns read the command, not what it runs: a script that writes `PROGRESS.md` by a path it builds itself is not caught.

## Held bodies, Phase 1.8: the client carries and draws held bodies
- **Done:**
  - `network/HeldStatePayload` (server to client): a body's frame (ship, up, pull, feet and speed in the ship's coordinates) when its hold starts, every 4 ticks while it lasts and when a player starts seeing it; a let-go when it ends.
  - The client keeps its own copy of each hold (`Holds.applySync`). Each tick it moves the body on among the ship's blocks with a tick of the frame's pull, as the server does, and places it by its own copy of the ship's pose (`Holds.placeOnClient`). A body on a moving ship's wall stays on the wall between the server's position updates (every 3 ticks for a pig, 20 for an item).
  - `client/hold/HeldClient` draws a held body where the ship is drawn this frame (`renderPose`), turned so its up is the frame's.
  - A held body's light is read at its eyes along the frame's up (`HeldEntityMixin`, `Holds.eyes`).
  - Photo facts: a "Client: holds" line for each body the client holds.
  - Test tool: `TestPlayers.record(player, types...)` keeps the payloads of those types sent to a test player; everything else is still dropped.
- **Checked in the client** (`scene frames`): pigs stand square to the 45° deck, the spinner and the cube's floor and south wall.
- **Found and fixed:**
  - The client marked every held body "falling": it swept with the synced speed only, which is zero at rest. It now adds a tick of the pull, as the server does.
  - The pig on the cube's wall was drawn black. Its light was read at its world-upright eye height, which runs along the wall and fell exactly on the wall's face, inside the wall block.
- **Tests:**
  - `HeldSyncGameTests.whoSeesAHeldBodyIsToldItsFrame`: a player beside a held pig is told its frame at least 4 times in 20 ticks, with the right ship, up and feet, and told when it is let go.
  - `HeldSyncGameTests.aHeldBodysLightIsReadAtItsEyesOffTheWall`.
  - `HeldStatePayloadTest`: the codec round trip for every up, and a let-go.
  - Faults checked, each caught: no periodic sync, no let-go sync, a codec that drops `grounded`, no light-probe inject.
- **Known issues:**
  - A held body's hit box (outline, picking, pushing) is still vanilla's world-upright one (Phase 2.5).
  - Photo facts' block line read a ship's block in plot coordinates: fixed in the next PR ("Readout: a ship's block is read where the ship is").

## Held bodies, Phase 1.11: debug tools, and two bugs they found
- **Done:**
  - `scene frames` (`debug/FrameScenes`): a hollow cube station with a Gravity Generator on each inner face's middle, a deck at 45° and a deck at 30° that keeps spinning, each with pigs. It needs `debug holdbodies on`, and says so.
  - `/void_reclaimer debug hold <targets> [up]` and `... release`: hold bodies in the nearest ship's frame by hand.
  - `debug holdbodies on|off`: config `gravity.holdBodies` while the game runs.
  - `debug shipspin <x> <y> <z>`: degrees a second, `debug/ShipSpeed.spin`.
  - Photo-mode facts: a "held in ship ..., up ..., standing, pull ... g, feet ..." line.
- **Found by the scene, fixed:**
  - The hold rule sampled a field at vanilla's world-upright box, which for a body standing on a ceiling sits in the ceiling, behind the field's plane. It kept letting the body go. It now samples at the body's real middle (`Holds.centre`).
  - Equal pulls where two faces' fields meet were decided by hash order, so a corner went a different way each run. They now go by direction order (`HoldRule`).
- **Not a bug:** a body on a ship's ceiling can't suffocate, because vanilla's check looks at world blocks and a ship's are in its plot. A guard written for it was dropped: it can't be tested and isn't needed until frames on world blocks (Phase 3), which bring it back with a test.
- **Tests:**
  - `TestScenesGameTests.theFramesSceneHoldsItsPigs` (three ships; all six pigs held, standing and unhurt);
  - `HeldRuleGameTests.aPigStandsOnACeilingUnhurt` (a deck turned over);
  - `HoldRuleTest.equalPullsGoTheSameWayInAnyOrder`.
  - Faults checked: sampling at vanilla's box (two tests caught it), and no tie-break.
  - Found on the way: an entity in a chunk the test didn't keep entity-ticking never ticks, so the scene test keeps all three parts ticking.

## Held bodies spike: our own physics for bodies in a ship's frame (2026-11-05)
The owner approved the hybrid plan: Sable keeps the ships, and bodies held in a ship's frame are moved by us. This is its spike, landed inert: nothing is held in play, only tests hold. **Verdict: go.**

- **Done:**
  - `space/hold/FrameSweep` (pure): a body's box swept one axis at a time among a ship's blocks in the ship's own coordinates, up first, with vanilla's step-up along up.
  - `Hold`: transient state, never saved.
  - `Holds`:
    - `hold`, `release`, `walk`, `push`;
    - `travel`: the pull, grip on the ground, a walk;
    - `move`: anything else that moves a held body;
    - placing through the ship's pose with `setPos`;
    - a snap at the end of the server tick;
    - drift, Sable-tracking and cost diagnostics.
  - `mixin/HeldEntityMixin`: a hold field on every entity, and `move` HEAD to `Holds.move` when held.
  - `LivingEntityTravelMixin`: a held body travels in its frame, behind vanilla's own `isControlledByLocalInstance` gate.
  - `ServerGamePacketListenerImplAccessor`, with `TestPlayers.acceptTeleports` and `pulledBack`, so tests send real move packets.
- **Results, against the plan's thresholds** (`HeldFrameGameTests`, `HeldFrameBench`):
  - **Rest:** a pig and an armor stand dropped from 2.5 and 6 blocks onto decks at 0, 15, 30, 45, 60, 75, 90, 135 and 180° and a compound turn rest exactly flush (0.0000), with no jitter, never into the deck. Under Sable's own collision the spike before found corner rests up to 0.64 and 2 of 18 falling through.
  - **Steps and walk** at 45° and 90°: walked 8.000 of 8; climbed a slab 0.5000; stopped at a full block's face exactly.
  - **Grip** on a wall and a ceiling: crept 0.00000 in 100 ticks.
  - **Carry:** a deck turned 30° and 40°, spun 43° while drifting. The pig slipped 0.0000 and never left the deck. Sable tracked it 0 ticks and gave it no inherited speed; nothing but the frame moved it (mode A, nothing of Sable's touched). Space Engineers closed exactly this, sliding on a rotating grid, as Won't Fix.
  - **Cost:** 20 pigs walking: 7 to 9 µs a body mean, 17 to 36 µs at the 99th percentile, 0.15 to 0.18 ms a tick for all twenty, the same on a 9- and a 25-block deck (one 3.5 ms first call, the JIT).
  - **The server:** a held player's 40 real move packets along a 45° deck are all taken, to the exact spot. A step into the deck can't go where the frame's sweep can't, so the next tick puts the player back on the deck.
  - **Leaving:** walking off a spinning deck's edge keeps the world speed exactly (0.0000 off) with no jump. Let go while standing on a turned deck, a body is kicked (0.29 a tick against 0.02), because its world-upright box is in the deck.
- **Found, and changed from the plan:**
  - Sable's physics runs before entities tick, so placing a body by the pose in its own tick is exact (drift after the level and the server: 0.000).
  - The server's re-check of a player's move needs no wraps: vanilla re-checks against world blocks only, and a ship's blocks are in its plot; Sable also turns off "moved wrongly" near ships. A plain player's walk was taken too. So the frame, not that check, is what keeps a held player out of a deck. `HeldMoveCheckMixin` was written and dropped. Phase 2.4's local-coordinates payload and check still stand.
  - Hand-offs (Phase 1.5) must lift a standing body clear along up before letting it go.
- **Tests:**
  - `FrameSweepTest` (six cases, every up direction);
  - `HeldFrameGameTests`: rest at 45° and 135°, Sable leaving a held body alone on a spinning deck, a held player's moves taken and the frame keeping it out of the deck, nothing held unless asked;
  - `HeldFrameBench` (bench rule).
  - Faults checked in three runs: no `move` redirect and no travel gate (four tests caught), no snap (the moves test), the step's sign (`FrameSweepTest`).
- **Review:** the plan named the reviewer for networking and `Entity.move`. The networking mixin was dropped, and what is left is inert (one field read), so the review moves to Phase 1, where holds become live.
- **Known limits:**
  - world blocks and other ships near a held body are not in its sweep yet (Phase 1);
  - no client side yet (Phase 1.8);
  - fall distance is reset while held.

## Held bodies, Phase 1.3–1.6: falls, steps, knocks, hand-offs
- **Falls:** a fall builds up along the frame's down while a held body is off the ground. On landing it hurts as the height that reaches the same speed at normal gravity (distance times the pull's share), through `causeFallDamage`. `ZeroGravity.onLivingFall` leaves held bodies alone.
- **Steps:** a walking held body makes step sounds from the block under its feet in the frame. Collision flags (`horizontalCollision`, `verticalCollision`, `verticalCollisionBelow`) follow the sweep.
- **Knocks:** any change to a held body's world speed since the frame last set it (a knock, a push, an explosion; under 0.005 is vanilla's rounding) goes into its speed in the frame.
- **No world jumps:** `HeldLivingEntityMixin` cancels vanilla's world-up jump for held bodies. On a wall that jump runs along the wall; the player's jump along the frame's up comes with Phase 2.
- **Hand-offs:** letting go lifts a standing body along its up until its world-upright box is clear of the ship, tested with `BodyBoxes.push` against each block turned with the ship (`BoxCollision.onShip`, now public). The spike's kick is gone: lifted 0.24 at 30°, then 0.002 off its speed. Moving to another face doesn't lift.
- Riding, sleeping, fluids and the field going all let go (Phase 1.2's rule). Riding is tested.
- **Fixed on the way:** the end-of-tick snap was taking a knock for the frame's own speed.
- **Tests:** `HeldHandoffGameTests`:
  - a ten-block fall along a wall hurts at full pull and not at a tenth;
  - a standing pig let go on a spinning deck is lifted clear, not kicked;
  - a knock slides a pig along a wall and a held pig's jump does nothing;
  - a pig that rides is let go.
- **Faults checked:** five, each caught: no pull scaling, no lift, knocks ignored, riding not let go, and the jump guard. The jump test first passed with its fault in; fixed to drive the mob's jump control and measure any movement.
- **Not built yet:** pistons and entity pushing go through the `move` hook from the spike but have no test of their own.

## Held bodies, Phase 1.7 and 1.10: items, XP and shells
- **Done:**
  - The hold rule now takes loose items and XP orbs, and parked shells and wrecks (`BodyHost`), as well as mobs.
  - A linked player's own body (a mirror) is never held: it stays where the player left it.
  - `Holds.tickLoose` moves a held item or orb in the frame at the start of its tick: the pull, grip on the ground, knocks, the sweep. Its own move that tick is then skipped (`Hold.movedThisTick`), so it moves once.
  - Held mobs keep their goals but go nowhere, since the frame ignores their walking and jumping (the plan's default: held mobs idle).
- **Tests:** `HeldRuleGameTests.itemsXpAndShellsAreHeldButNotAMirror` (on a 45° deck with a generator aboard, an item, an orb and a drone shell come to rest on the deck held; a mirror is not). Two faults checked: no frame tick for items, and mirrors not kept out.
- **Not yet:** falling blocks stay out, since they would place their block in the world rather than on the ship.

## Held bodies, Phase 1.1–1.2: the hold rule
- **Done:**
  - **1.1:** `GravityFields.Field` now records its ship (`ship`), its generator's facing in the ship's own coordinates (`facing`) and its middle there (`localCentre`).
  - **1.2:** `space/hold/HoldRule` (pure): every field on a ship pulling a body offers that ship's frame.
    - Fields of one ship pulling the same way add up, to normal gravity.
    - The strongest wins, and a held body keeps its frame until another pulls 10% harder (`SWITCH_MARGIN`).
    - A point field stands a body on the ship's face nearest to "away from the pull", until Phase 3 lets up turn.
  - `Holds.decide` (each tick, on the server, from `ZeroGravity`'s tick, before its own pull) applies the rule:
    - it holds living bodies other than players (Phase 2) and shells (1.10);
    - not `#void_reclaimer:never_held`, not riding, sleeping, or in water or lava;
    - it lets go when no ship field reaches a body, and moves it to another face or ship when one pulls clearly harder;
    - it only lets go of holds it took itself, so tests' holds are their own.
  - `ZeroGravity.update` leaves a held body alone.
  - Config `gravity.holdBodies`, off by default until the player can walk in a frame (end of Phase 2).
- **Extension points:**
  - tag `#void_reclaimer:never_held`, empty;
  - event `api.event.BodyHoldEvent`: `Enter` is cancellable, `Leave` is not.
- **Tests:**
  - `HoldRuleTest` (5);
  - `HeldRuleGameTests.aShipsFieldHoldsWhatItReachesAndLetsGoWhenOff`: on a 45° deck with a generator aboard, a pig is held and rests flush; a cow tagged by the GameTest pack and a pig refused by a test listener are not; the field switched off lets the pig go;
  - `HeldRuleGameTests.nothingIsHeldWithTheSwitchOff`.
  - Four faults checked, each caught: the tag ignored, the refusal ignored, not letting go, no switching margin.
- **A flake seen once:** the full suite's `showcase_blocks_machines` built a second time with one block more (833, then 834). It passed in two runs of every exhibit since. `ShowcaseChecks` now names the places where two builds differ, so the next one says which block it was.
- **Known limits:** moving to another face re-holds the body as it is, so a body at a corner can start overlapping the new face's blocks. Handled with the hand-offs (1.5).

## Held bodies, Phase 2.1: a player walks in a ship's frame
- **Done:**
  - The hold rule takes players whose body walks: legs and not engaged, or no thrust at all (`Holds.walksInFrame`). A Drone or an engaged Mech flies in a frame as anywhere, and keeps feeling the field.
  - `space/hold/HeldWalk` (pure): walking, sliding and jumping in a frame with vanilla's numbers.
    - The way on is the look laid flat on the floor. With the view upright on the floor this is exactly vanilla's way at any pitch, the way the head turns. An upright view on a wall walks by the look laid flat until the view follows the frame (2.2).
  - The client moves its own held player (`Holds.walkPlayer`) and sends its feet and speed in the ship's coordinates each tick (`network/HeldMovePayload`).
  - The server takes the move through its own sweep (`Holds.acceptMove`):
    - a claim into a wall stops at it;
    - a claim for another frame, or longer than 5 blocks, is refused;
    - standing, falls and step sounds are worked out on the server;
    - a move taken short is sent back.
  - Vanilla's move packets no longer move a held player: a world move carries the ship's motion as the client saw it, which would count twice.
  - A held player's fall hurts by the frame's pull (`ServerFlightHandler.fallHurts`). A held player is never on thrusters (`ThrusterFlight.isActive`). A held player jumps along the frame's up (`HeldLivingEntityMixin`).
  - A teleport (a command, an ender pearl, chorus fruit) lets a held body go, and the hold rule takes it again where it lands.
  - Photo facts: the "Client: holds" line adds the feet and the speed in the ship's coordinates, and lists your own player while it walks.
- **Review (reviewer agent), all fixed:**
  - A held Mech could never engage: Space now engages it, as in gravity (`ThrusterFlight.canEngage`, `ClientFlightController`). The server lets it go, and it flies.
  - Teleports that post no event (a tether's recall, linking into a shell, `scene`) left the hold, and the player was put back. Every teleport on purpose now lets go: `HeldTeleportMixin` on `ServerPlayer`'s `teleportTo` and `changeDimension`, and `HeldEntityMixin` on `Entity`'s. Vanilla pulling a player's move back goes straight to the connection and leaves the hold alone.
  - A new hold counted the speed a body already had twice: a recorded speed of zero made the first tick read the whole speed as a knock. A new hold now records the body's speed, and takes it relative to the ship (`ShipMotion.speedAt`). A let-go says whether to lift the body clear (`HeldStatePayload.lift`), so a hand-off to another face doesn't lift the player.
  - The server walked every real held player itself each tick: a player's server counts as the side that moves it. `LivingEntityTravelMixin` now leaves a held player on the server to its client's moves.
  - Friction went by standing after the move. Vanilla picks it before the move, so `HeldWalk.step` now does the whole tick in vanilla's order.
  - Moving is banked (`Holds.MOST_BANKED`), and the claimed speed is capped.
  - A held jump posts `LivingJumpEvent` and reads the jump factor from the frame's floor.
  - The cost figures count the server only.
  - A body's real speed is measured once a tick, from one tick's first placing to the next's.
- **Checked in the client** (`scene frames`, a Mech):
  - On the cube's floor, W walks to the east wall and stops flush, and the server has the player where the client does.
  - On the south wall the player is held with up north, stands still without drifting, and strafes along the wall to the west wall.
  - Found there and fixed: `/tp` did not move a held player (the hold put it back), and a view looking straight out from a wall had no way to walk.
  - In survival, Space takes a held Mech off the floor on its thrusters. In creative, with creative thrusters off, it jumps instead, as a creative player does.
- **Tests:**
  - `HeldPlayerGameTests`:
    - `aBodyThatWalksIsHeldAndOneThatFliesIsNot`;
    - `aHeldPlayerWalksAndJumpsOnAWallAsOnTheGround` (0.2159 a tick, vanilla 0.2158; jumps 1.252, vanilla 1.2522; lands flush);
    - `theServerTakesAHeldPlayersMovesThroughItsOwnSweep`;
    - `aHeldPlayersFallHurtsWhenTheServerTakesItsLanding`;
    - `aTeleportTakesAHeldBodyOutOfItsFrame` (by `/tp`, by `teleportTo` as the tether and links do it, and a pig);
  - `aHeldPlayersMovingIsBanked`;
  - `HeldHandoffGameTests.aBodyTakenIntoAFrameKeepsItsSpeedOnce`.
  - The move test runs the player's own ticks between moves, as the game does.
  - `HeldWalkTest`: pace on stone and ice along four ups, vanilla's way at every yaw and pitch, the jump, and the slide to a stop.
  - `HeldMovePayloadTest`.
  - The spike's `aHeldPlayersMovesAreTakenAndTheFrameKeepsItOutOfTheDeck` is gone: it tested the old route, where vanilla's move packets were swept in the frame.
  - Faults checked, each caught by its own test:
    - a claim taken without the sweep; flyers held; the fall rule left as it was; no jump;
    - vanilla's move packets swept again; the walk's push without the block's friction;
    - the server walking a real player; the speed counted twice; no release on a teleport, and on `ServerPlayer`'s alone; no bank;
    - friction by standing after the move.
- **Known issues:**
  - The camera stays world-upright (2.2 and 2.3), so on a wall the view is rolled, and W leads where the look lies flat.
  - A held body that starts inside a block (teleported into one) can't sweep out of it. The push out of blocks in the frame comes with the eye and box (2.5).
  - Holding stays off by default (`gravity.holdBodies`) until the end of Phase 2.
  - The client check read "Client: pull 0.000, zero-G" on the cube's floor. That was not a client bug: the scene's generators had run their buffers dry, which a radius-4 field does in about 2.5 minutes. The next PR gives them an endless source. Inside the cube, where three faces' fields meet, the pull points into the corner and reads as zero-G by the world-down rule, so a walker counts as engaged there.
  - A Mech that takes off from a wall can't land back on it until settling upright (2.11): a wall's pull reads as zero-G, where a walker counts as engaged.
  - The server checks a held player's claims and banks them. A walk-speed window against the body's stats, like the flight check's, would be stronger, and is left for later.

## Fix: a Helm has its top as soon as it is placed (red main after Phase 2.1)
- **Red main:** CI on e085ddd9 failed `showcase_blocks_machines`: "built again is not the same", 833 blocks then 834, the difference being `void_reclaimer:helm_top` over the gallery's Helm. This is the flake seen once before. It never came from Phase 2.1.
- **Cause:** a Helm grew its top only in its block entity's tick, once every 20 game ticks. So whether a freshly built Helm had its top when the showcase counted its blocks was a matter of timing.
- **Fix:** `HelmBlock.onPlace` grows the top when the chair is placed, by any means (a player, a command, the showcase). The tick still grows one for a chair from an old save, or for one whose roof was taken away.
- **Also:** `StationGameTests.theShipOverlayReadsAShipsBoxAndMassFromSable` now counts 48 blocks, not 47. The station scene's Helm has its top when the ship is assembled, which before came only if the tick happened to grow it first.
- **Test:** `HelmChairGameTests.aPlacedChairHasItsTopAtOnce`. Fault checked: without the place-time growth it reads "the chair had no top right after it was placed".

## Fix: a Spinner or Cloud Siphon broken lost what it held
- **Found** going over the repository (the owner's ask of 2026-11-06), checked by hand. `MachineBlock` had no `onRemove`, so a Spinner's graphite and thread, or a Cloud Siphon's catch, vanished when it was broken. The Payload Chamber already drops its items.
- **Fix:** `machine/HoldsItems`, a machine block entity's items: `MachineBlock.onRemove` drops them, and it is `Clearable`, so a block Sable copies into a ship and clears drops nothing as well. The Spinner and the Cloud Siphon are `HoldsItems`. The Electrolyzer holds only fluids, which are still lost when it is broken (as a Create tank's are not, but that is a bigger change: an owner's call if wanted).
- **Tests:** `MachineGameTests.machinesThatHoldItemsDropThemWhenBroken`; both machines join `StationGameTests.HOLDERS`, so `everyBlockThatHoldsItemsKeepsThemOnceAboardAStation` checks they keep their items once through assembly and set-down.
- **Faults checked:** no drops on break: caught (the Spinner dropped 0 of 5). `HoldsItems.clearContent` clearing nothing: caught (lifting the station dropped 10 nuggets, the two machines' items, which were aboard as well). `onRemove` is public, as Create's kinetic block has it.

## The Nanite Swarm's inventory blocks are a tag
- **Why:** a rule break the repository review found (extensibility rule 3: game logic asks a tag, not a specific item). `Nanites.source` looked for Scaffold by item.
- **Done:** item tag `#void_reclaimer:nanite_fill` (`ModTags.NANITE_FILL`, Scaffold by datagen); with an empty offhand the swarm builds with the first block item in it from the inventory. Rows in `docs/design/extension-points.md` and `docs/design/replicator-and-tools.md`.
- **Test:** `NaniteGameTests.theSwarmBuildsWithAnyBlockInItsFillTag`: the GameTest pack adds Sponge to the tag, and the swarm builds Sponge from the inventory.
- **Fault checked:** `Nanites.source` back to Scaffold by item: caught ("it did not build with a block from its tag").

## Fix: a crate that came down could be caught again after a save
- **Found** going over the repository (the owner's ask of 2026-11-06), checked by hand. A flight's row keeps it for 20 s after it arrives, and is saved without `doneAt`, so a flight read back from the disk arrives again. `CargoCrate.make` already returns the crate of the flight's id when it is there, but `arrive` asked the Catcher first. A crate that came down beside a Catcher with no power or no room, then a Catcher powered or emptied and a save-and-quit within those 20 s: on loading, the Catcher took the crate's stacks too, and both were there.
- **Fix:** `RailgunFlights.arrive` treats a crate of the flight's id in the level as delivered, before any Catcher. The rule is in `railgun/CLAUDE.md`.
- **Test:** restart pair `aCrateThatCameDownIsNotCaughtAgain` (in CI's restart list): a crate comes down with no Catcher, then a powered Catcher is placed, everything is saved and the server crashes; after the restart the flight arrives again, and there is still one crate and nothing in the Catcher.
- **Run:** the restart pair passes (before: the server crashes on purpose after the save; after: one crate, nothing in the Catcher). **Fault checked:** without the check for the crate first: caught ("the Catcher took it as well: 9 diamonds").

## Readout: a ship's block is read where the ship is
- **Fixed:** photo facts looking at a ship's block said "(28933739.6 away)". `DebugReadout.target` measured from the eye to the hit in the ship's plot, which Sable keeps millions of blocks from the world. So the entity search along the view spanned from the world to the plot, which Sable refused and logged ("Aborting entity get for abnormally large AABB"), and an entity in front of a ship was never found. The hit is now placed in the world by the ship's pose, and the block line names the ship ("on ship Frames cube").
- **Test:** `DebugReadoutGameTests.aShipsBlockIsReadWhereTheShipIs`: the deck 4 below the eye reads 4.0 away and names its ship, and an armour stand between the eye and the deck is what the readout sees.

## Fix: a Remote Shell of a datapack chassis unfolded as a Drone
- **Found** going over the repository (the owner's ask of 2026-11-06), checked by hand. `RemoteShellItem.bodyOf` built the body with `Bodies.preset`, which knows only the built-in chassis and falls back to the Drone: a shell item naming a datapack's chassis (through its `shell_body` component) unfolded as a Drone, silently.
- **Fix:** `bodyOf` gives null for a chassis with no basic body of its own; a datapack chassis takes its layout from its core section, which a shell does not carry. Such a shell doesn't unfold and stays in the hand, with a line (`message.void_reclaimer.shell.unknown_chassis`), and a probe carrying one lands it as its item. Building a datapack chassis's shell (a basic body declared in the chassis's data, say) would be a new extension point: an owner's call if wanted.
- **Test:** `RemoteShellGameTests.aShellOfAChassisWithNoBasicBodyStaysFolded` (the test pack's `tripod`).
- **Fault checked:** `bodyOf` back to `Bodies.preset` for any chassis: caught (the shell unfolded).

## Fix: a Replicator job that can't be read back gives back what it took
- **Found** going over the repository (the owner's ask of 2026-11-06), checked by hand. A job's results are read back one by one (`ModCodecs.eachOnItsOwn`), so a result whose item's mod has gone is dropped. A job left with no result ran on, finished and made nothing: its dust and the items it took were gone.
- **Fix:** `ReplicatorJob.unreadable()` (no results). `ReplicatorLogic.tick` spends no work on one, and when it comes to the front the Replicator gives it back as a cancel does (dust within the body's capacity, items to the inventory or the output), once the body that paid can take it, with a chat line (`message.void_reclaimer.replicator.unreadable`). The owner's design call "mark unreadable jobs in the queue" is the screen's part, still to come (a client change).
- **Tests:** `ReplicatorLogicTest.anUnreadableJobMakesNothingAndSpendsNoWork`; `ReplicatorGameTests.anUnreadableJobGivesBackWhatItTook`.
- **Faults checked:** the old behaviour (no give-back, and the job worked on): caught, the job still queued after the tick. `ReplicatorLogic.tick` working on an unreadable job: caught by the unit test.

## The owner's answers for the repo review (2026-11-06, start of a 7-hour stretch)
- **Scope:** review the whole repository (six read-only reviewers by area), check each finding by hand, fix the confirmed bugs in small PRs, then carry on in the project's order.
- **The four finished ship branches** (per-ship speed limit, ship history read, dust drag on ships, fast crashes): land all four, the never-run fast-crash branch after its tests and faults.
- **The Station Anchor:** a small tier of the Station Core's own code (name, id, owner, HUD list, sneak-use assembly) with its numbers: 2,000 blocks, Replicator 1.5, a 9-slot chest, plus the hold. Later tiers are more rows.
- **Design calls the review raised:** build the clear ones (such as data recipe types for the Spinner and Electrolyzer), record the rest.
- **Keys:** J was both Separate and Relic Scan; **Separate moves** to a free key, Relic Scan keeps J. **Q and E keep rolling at a Helm**, and vanilla's Drop and Inventory clicks are swallowed while piloting.
- **Big bodies through the portal on a ship:** **allowed**: riding a Sable ship through the Atmospheric Portal is a way down to Earth for a Ship- or Titan-class body, though flying in alone it stays in orbit.

## A test that no block entity saves under a reserved key, and the reach rule in the new-block skill
- **Why:** the owner's yes of 2026-11-06 to two ideas from the repository review. The Backup Core and the Station Core both saved their own id under "id", which a chunk's save writes the block entity's type over, so their ids changed at every load. And a fault check found that Sable corrects `Entity.distanceToSqr(Vec3)` for a block on a ship, but not `Vec3.distanceTo`.
- **Done:** `registry/ReservedTagKeysTest` (unit): every block entity's own save (`saveAdditional`, or Create's `write`) is scanned for a `put` under "id", "x", "y", "z", "components", "NeoForgeData" or "neoforge:attachments". The `new-block` skill gains "Reach" (`canInteractWithBlock` for any check, not only a menu's) and "Saved data" (the reserved keys), and names `machine/HoldsItems` for a Create machine's items.
- **Faults checked:** the Station Core's id back under "id": caught. A Spinner saving its inventory under "components" (Create's `write`): caught.

## Fix: Separate and Relic Scan were both on J
- **Found** going over the repository (the owner's ask of 2026-11-06). Both key mappings defaulted to J, so a Titan pilot pinging for wrecks also came apart. The owner's answer of 2026-11-06: Separate moves to a free key; Relic Scan keeps J.
- **Fix:** Separate defaults to Y, which nothing in the dev pack binds (vanilla, Create, JEI, TFMG and ours, read from the dev client's `options.txt`; JEI has Ctrl+O, TFMG I). A player who had already bound it keeps their own key.
- **Client check (2026-11-06, headless client, Separate reset to its default):** as a Titan, J did nothing to the body and Y separated it ("Separated. The drive half holds here until it is linked.").

## The ship layer: fast crashes break more, and a bounce no more (`ship/ShipCrash`)
- **Why:** the owner's answer on the ship events page (https://claude.ai/artifact/HK55u3RAKwCh82XKJuYDrp), "Crashes at 200": keep (faster means more broken), and "a hit over 150 breaks more than 32 blocks". And the reviewer's idea from the hit event's review: go by how fast a ship closed, so a bounce, a bigger change of speed, breaks no more than a dead stop.
- **Done:** `CrashRules.mostForShip`: `crash.mostBlocks` up to `crash.morePast` (new, 150), then in step with the speed (42 at 200, 85 at 400). `ShipSweeper` keeps the fastest each ship closed in a stop this tick (`closedThisTick`), and `ShipCrash` goes by the lesser of that and the change of speed. A ship the sweep stopped looks further for what it hit, as far as a tick at its speed now: one that bounced has gone on, up to 10 blocks at 200, and found nothing in its 1.5-block reach (the first run broke 0 glass on a bounce). Bodies' crashes are unchanged: the owner's answer was about ships.
- **Tests:** `CrashRulesTest.aShipHitPast150BreaksMoreInStepWithItsSpeed`; `ShipCrashGameTests`: a 9 by 9 deck into a 9 by 9 glass plate at 200, dead and with a full bounce: at 200 the dead stop broke 42 of 81 and the bounce 42.
- **Faults checked:** the old cap (`most` = `crash.mostBlocks`): caught, 32 broke at 200. No closing rule (the change of speed alone): caught, the bounce broke 81. Without the longer reach the bounce broke 0 (the first run).

## Fix: ShipCrash's tick is safe while hulls break, and reads no old speed
- **Found** going over the repository (the owner's ask of 2026-11-06), checked by hand. `ShipCrash.onServerTick` walked Sable's own list of ships while breaking their blocks, and read the container without a null check. `solidAt` took any block at a point mapped into another ship's coordinates, which past the edge of that ship's plot can be a third ship's block far away. And with crashes switched off the speeds kept from before stayed, so switching them on again read a ship that had stopped meanwhile as a hit.
- **Fix:** a copy of the list, removed ships skipped, a missing container skipped; `solidAt` takes only that ship's own block (`Ships.shipAt`); the kept speeds are cleared while crashes are off.
- **Test:** `ShipCrashGameTests.aSpeedFromBeforeCrashesWentOffIsNotAHit`: a deck flies at 60, crashes go off, it stops beside a glass wall, crashes come back on, and no glass breaks.
- **Results:** no glass broke with the fix; the fault (the kept speeds not cleared while off): caught, 9 of 9 broke. The list copy, the container check and `solidAt` taking only a ship's own block are defensive and have no test of their own: a hull that splits mid-tick, or a point mapped past a plot's edge into another plot, was not built.

## The ship layer: dust clouds slow ships (`ship/motion/ShipDustDrag`)
- **Why:** the owner's answer on the ship events page (https://claude.ai/artifact/HK55u3RAKwCh82XKJuYDrp), "Fragments": keep drifting forever, and "Dust clouds slow ships and fragments, as they slow you". The answers are in `docs/progress/ship-hit-event.md`.
- **Done:** a step of `ShipLayer` after the keeper: a ship whose centre of mass is in a cloud keeps `ShipDustDrag.keep(dust.drag × ships.cloudDrag, density, step)` of its speed and spin, as a body keeps of its speed (`FlightPhysics`). Config `ships.cloudDrag` (1, the body's; 0 off). The overlay's motion line shows the density and what a ship keeps a tick.
- **Tests:** `ShipDustDragTest` (a tick's worth in two half steps, half the density half the drag, no cloud no drag). `ShipDustDragGameTests.aDustCloudSlowsAShipAsItSlowsABody`: a deck at a dense cloud's centre and one in open space, both at 4 b/s and 30 degrees a second for two seconds: at density 0.66 the one in the cloud went 1.468 b/s and 11.01 degrees a second (a body there keeps about as much), the one outside 4.000 and 30.00.
- **Fault checked:** the drag step removed from `ShipLayer`: caught (4.000 b/s in the cloud).
- **Known:** the density at the centre of mass stands for the whole ship; a long ship with its nose in a cloud isn't slowed until its middle is. The speed penalty a body has in a cloud (a lower top speed) has no ship counterpart: ships have the speed limit and the Helm's cap.

## The ship layer, part 5d: a public read of each ship's motion (`api.ship.ShipMotion`)
- **Why:** the owner's answers on the ship events page (https://claude.ai/artifact/HK55u3RAKwCh82XKJuYDrp): "A public read of a ship's exact recent positions and speeds, instead of a moved event". The answers are in `docs/progress/ship-hit-event.md`.
- **Done:** `api.ship.ShipMotion` reads `ShipHistory` by level and Sable's id: `latest`, `ago`, `history` (oldest first), `pointVelocity`, `acceleration`, `KEPT`. The sample record moved into the API as `api.ship.ShipSample`, its turn read-only (`Quaterniondc`); `ShipHistory` keeps it and gained reads by id.
- **Tests:** `ShipHistoryGameTests.theHistoryHasAShipsExactMotion` also reads the deck through the API: the same ticks, oldest first, the same samples, point speed and acceleration, and nothing for an unknown id.
- **Fault checked:** the API read one tick off (`ago` + 1): caught, its latest was tick 69 of 70.

## The ship layer, part 1: each ship's exact motion (`ship/motion/ShipHistory`)
- **Why:** the owner's go on 2026-11-05 for a ship layer of our own on Sable's public API. Its first need is each ship's exact motion.
- **Done:**
  - `ShipHistory` records every ship's place, turn, centre of mass and speeds (linear and angular, as Sable gives them) once a tick on the server, after the tick's physics, for the last 40 ticks. It also gives a point's speed and the ship's acceleration.
  - `ShipKinematics` (pure) holds a point's speed on a turning ship, and the rounding step Sable's single-precision physics has at a place.
  - The overlay's ship facts end with a "motion" line: distance from the origin, the rounding step there, speed, spin, acceleration, and "asleep".
- **Tests:**
  - `ShipHistoryGameTests.theHistoryHasAShipsExactMotion`: a deck drifting at 1 b/s and turning at 0.5 rad/s, near the origin. The history has both, a corner's speed matches how far it went, and a coasting ship doesn't accelerate.
  - `ShipKinematicsTest`.
  - Faults checked: the turning's cross product flipped, and the record skipped. Each was caught.
- **Owner's answers** (https://claude.ai/artifact/7EMjX846M2VSoVVyy3GgV8):
  - Speed limit: 200 b/s, lower by 50 each time if it tunnels.
  - Station Anchor: assembles a small station, holds it exactly still, has a switch to drift, tiers later; up to 2,000 blocks, Replicator 1.5; placeholders.
  - Every slow ship, asteroid fragments too, keeps its speed.
  - The extras listed in `docs/design/ships-and-stations.md`, "The ship layer".

## The ship layer, part 5a: a ship's hit for addons (`api.event.ShipHitEvent`)
- **Why:** the owner's go on 2026-11-05 ("Build 1-7") for ship events, and their answers on the ship events page (https://claude.ai/artifact/HK55u3RAKwCh82XKJuYDrp, answered the same day):
  - **Events:** a hit; came to rest; a per-ship speed limit; a public read of a ship's exact recent positions and speeds (instead of a moved event); anchored and let go, with the Station Anchor. Not chosen: woke, moved every tick.
  - **What a hit event may change:** a bounce from 0 (a dead stop, as now) to 1, and how the stop is shared between two ships. Not chosen: only told, cancel.
  - **Crashes at 200:** keep (faster means more broken), and a hit over 150 breaks more than 32 blocks.
  - **Fragments:** keep drifting forever, and dust clouds slow ships and fragments as they slow a body.
  - **An anchored station rammed:** "It can hold up to a certain amount of energy is used trying to nullify the crash": it gives way past a big enough hit, then holds again where it ends up; and it gives way with its switch going to drift.
  - **An anchored station over 2,000 blocks:** "it starts using up the energy reserves more and more the more it's over the limit".
- **Done:**
  - `ShipHitEvent` (`api.event`, not cancellable): posted by `ShipSweeper` at each stop, a fast ship touching what it hit and still closing, before any speed is taken off. It gives the ship and the other (null for the world), where they touch, the way in, the closing speed and both masses (infinite for the world).
  - `setBounce` (0 to 1) makes the stop take off the closing speed times one plus the bounce. `setShare` (between two ships, default the other's mass over both) says which ship loses it. Whatever the share, the two stop closing; against the world the share stays 1.
  - The ship overlay's label for a stop adds the bounce when there is one, and the trace's stop and push show what was really taken.
- **Tests:** `ShipEventGameTests` (new, for the ship events), with test listeners on ships named `vr_test_bounce` and `vr_test_unstoppable`:
  - `anAddonCanMakeAShipBounceOffAWall`: a deck at 200 into a stone plate comes back at -200.0. The event says the world, at the plate (y 212.005), closing 200.0.
  - `anAddonCanChangeHowAHitIsShared`: a deck at 200 that loses nothing rams an equal still one, and both go on at 200.00. The event names the other deck.
  - Faults checked in one run, each caught by its own test: the bounce ignored (the deck stopped dead: slowest -0.0) and the share ignored (the ram split 100.00 and 100.00).
- **Review (the reviewer agent), all fixed in the same PR:**
  - With a bounce or a share, a ship pushing another into a wall did not settle in the sweep's 8 passes (in the reviewer's model, up to 3,600 b/s left unswept). The same was already on `main` with masses far apart: a 13-square deck pushing a 5-square one into a plate ran out of passes 2 to 3 times a push, and Sable threw both back 3 to 8 blocks. **Fix:** a ship stopped against the world, or against a held ship, is held for the rest of the step and counts as the world: what hits it takes the whole stop (`stop`). Now 0 times out of passes.
  - A bounce sent a ship back along a path never gathered. **Fix:** after any stop every fast ship gathers again along its speed as it now is; other ships are looked for as far as the fastest one goes; the rest of the pass goes by the new speed.
  - The javadoc promised too much: which ship is `getShip` depends on sweep order (the test listener now treats the armoured ram on both sides, as an addon must), "stop closing" holds along the way in, "once a meeting" only usually, `getInto` is not always along an axis. A scrape slower than `LEAST_CLOSING` (1 b/s) stops without an event, so a ship sliding along a wall doesn't post one every step. "Call only this event's setters"; a handler that throws is logged once and the hit stays a dead stop.
  - Tests that could not fail: added two ships bouncing, the default share by mass with unequal decks (196 and 100: both go on at 132.4), an armoured ram into a wall, a bounce swept on its way back, an exact count of the ram's hits, a share tried on a world hit (refused), and `ShipHitEventTest` for the clamps.
- **Second review (the same reviewer, on the fixes), all fixed:**
  - **A bounce gained energy through the hold:** a ship that bounced off the wall still counted as the wall, so the ship behind it hit a wall coming at it (the model: a ram flung back at up to 1,000 b/s, energy up to 29 times). **Fix:** a held ship counts as the wall only to a ship pressing it toward that wall (`ShipSweep.pressing`: the meeting within 60 degrees of the wall's way, and the ship going that way), and squeezed so, it first loses any speed away from its wall (`ShipSweep.leaving`). In the game, unsqueezed, the ram set out at 992.94 for a step.
  - **A held ship launched what it drove into, and counted as the wall from every side:** fixed by the same directional rule; side-on it is shared by mass.
  - **A handler's `Error` escaped, and the log was keyed on the message:** `ask` also catches `LinkageError` and `StackOverflowError`, and logs once per exception class and the frame it was thrown at.
  - **Gathering again cost every fast ship in the level:** now only the ships a stop changed, and the ships that had gathered them.
  - A ship that bounced off the wall is held too: a single block between a heavy ram and a wall, let bounce, rattled between them until the passes ran out (3 to 7 times a push); held, it is squeezed still and the ram bounces back.
- **Third review, and the stop rules made pure (`ShipStops`):** the reviewer's model found two more holes in the directional hold, both at angles my axis-aligned tests never built: a held ship sliding along its wall still acted as a paddle when met on a turned face (energy gained, a ship sent at 447 b/s), and a ram held against the floor pushing a ship into a side wall fell back to mass and rattled until the passes ran out. Instead of a fourth patch, the rules moved into a pure class, `ShipStops`, which the sweep calls, with a fuzz test (`ShipStopsTest`) running the sweep's passes over random chains of two or three ships between one to three walls at random angles, every stop a random bounce, checking energy never grows and nothing fast is left closing. Run a million cases each on fresh seeds before landing; 20,000 each in `fastTest`. What the fuzz found, each fixed in turn:
  - a stop leaving 1e-14 closing looked like a new stop every pass (`NOT_CLOSING`);
  - a ship bounced off one wall into a ship resting on another ping-ponged forever (a ship presses a held one only going toward its wall; a wall or ship met again in a step is a dead stop);
  - a light ship between two heavy ones closing on it rattled until the passes ran out, even with dead stops (ships stopped dead against each other a second time move together, as one body at their common speed);
  - joined ships kept different speeds across their contact, and a wall's stop of one moved the other (energy gained: joining gives the group one speed);
  - a ship wedged in a V between two walls crept in by half each pass (a group never goes back into a wall it met: projected along the crease or stopped in a corner);
  - a wall-only stop that found nothing along the wall dropped a contact still closing at 88.7 (falls through to a shared stop, and a still-closing contact is looked at again);
  - a single graze glued two ships, swinging one into its wall (joining only when squeezed: a second dead meeting, or between two walls);
  - a stop nudging a slow ship just over the sweep's fast line left it unswept (a ship a stop makes fast asks for another pass).
  If the passes ever ran out, the ships still changing are held where they are for that step, their speed given back after: never reached in the fuzz.
- **Fourth review (the rules hold: no energy gain and no tunnel on any path that settles), all fixed:**
  - The hold when passes run out missed ships a stop changed in the last pass without sweeping them, and held every fast ship in the level. Now it holds exactly the ships the last pass changed, their speed or their share of the step (the forced test first showed a deck 0.30 into the plate from a ram only slowed in the last pass).
  - The give-back after a held step dropped the whole held speed when anything (a Helm's dampener, say) changed it by over 1 b/s against it; now it drops no more than the change took. Not covered by a test.
  - The fuzz was kinder than the game: now what each body sees is shuffled every round, a pair sometimes touches twice at turned angles, and a third fuzz gives every shareable stop a random addon share, checking it settles (energy may grow by the addon's choice). It found one more hole: a squeeze with nothing left closing didn't confine, so a ship between two walls and a sandwich crept (confined after every stop now). Three million cases then passed.
  - `stop()` copied every ship in the level per stop; now only the two groups.
  - `debug sweep passes <count>` (the reviewer's idea) caps the passes, and `ShipSpeedLimitGameTests.aPushThatRunsOutOfPassesIsHeldInPlace` runs a push into a plate at two passes: it runs out, nothing goes through or faster than the limit, and the push still reaches the plate. At one pass a ship slowed for what it meets is held every step and never reaches it.
  - Fault: the hold leaving out ships only slowed, caught by the count of held steps (at two passes no deck went in deeper; at one pass the same fault let one 0.30 into the plate).
- **Debug:** the trace and readout count steps whose passes ran out with something still changing (`RAN OUT` in `debug sweep`, `Sweeps.ranOut`), and each step's speed once the sweep is done ("set out at", `Step.after`), both the reviewer's ideas. The push tests check passes never ran out and no deck went further in a tick than the limit's 10 blocks (from `ShipHistory`: a test's own self-rescheduling tasks skip ticks, which first showed as 20 to 95 block jumps).
- **Third round's faults, each caught:** in `ShipStopsTest`: no squeeze (2 failed), joining never (2), a second meeting bouncing again (2), no confining (1), held from every side (1, after its unit test was given a drift toward the wall: without one, the speed condition alone ruled it out). In the game, no squeeze: the ram set out at 992.94.
- **Second round's faults, each caught:** the hold made non-directional (`aShipHeldAgainstAWallIsShovedAlongIt`: the held deck went 0.003 up instead of 100), bounced ships not held (`aHeavyBouncingPushIntoAWallGainsNoSpeed`: passes ran out 3 to 7 times, the block 0.26 into the plate), no squeeze (`aShipSqueezedBetweenARamAndAWallLosesItsBounce`: the ram set out at 992.94). The squeeze fault was first not caught by the push test: there the ram never touched the block at the moment it bounced, so the squeeze test sets that up directly. Not covered by a test: gathering again for the ships that had gathered a changed ship (a margin: the changed ship's own sweep already meets them).
- **More faults, caught:** the held rule removed (both push tests: passes ran out), gathering again removed (the deck went through the bottom plate, its top down to 108), the other ship's push without the bounce (100 instead of 200), the default share swapped (67.6 instead of 132.4). The share swap was run alone, since with it a heavy push settles without the held rule.
- **Known:**
  - A handler runs just before a physics step, so it must only call the setters.
  - A box already in something may go as deep into anything else (so a ship can slide across the seams of a wall). A ship bouncing between two walls two blocks apart sinks about 0.02 deeper into them at each bounce (`aBounceIsSweptOnItsWayBack`). A per-obstacle depth would need another answer for seams.
  - A bounce counts as a bigger change of speed for crashes (`ShipCrash`), so a bouncier hull breaks more; the crash PR should go by how fast they closed (the reviewer's idea).

## The ship layer, part 3: keeping slow ships moving (`ship/motion/ShipKeeper`)
- **Why:** Sable puts a ship slower than about 0.1 blocks or radians a second to sleep after two seconds, and it stops dead: a gently spinning ring or a drifting rock stops. The owner's answer (2026-11-05): every slow ship keeps its speed, asteroid fragments too.
- **Done:**
  - `ShipLayer`, the layer's one subscriber to Sable's post-physics step, runs the precision corrector and then the keeper for each ship, over a copy of Sable's ship list.
  - The keeper gives a ship its speeds back when it goes exactly still after going steadily (speeds changed under 0.1% a step for 60 steps, 1.5 s; Sable waits 2 s) and slowly (under 0.25 blocks or radians a second). A ship that slowed to a stop, was stopped from fast or soon after starting, stays stopped. After a keep its steadiness starts again. Speeds under 0.005 blocks and 0.001 radians a second rest.
  - It also turns and moves the ship by the step Sable lost putting it to sleep, and moves the corrector's true place with it. Sable turns a ship about its centre of mass, so only the drift moves it.
  - `ShipKeeper.letRest(ship, drift, spin)` for code that stops a ship on purpose: the Helm every tick while its holds have nothing to do, and the debug speed and spin commands.
  - `ShipKeepMovingEvent` (`api.event`, cancellable, `setLinear`/`setAngular`): an addon can let a ship rest or change what it gets back. Row in `extension-points.md`.
  - Config `ships.keepMoving`, on by default. The overlay's motion line adds the keeper's state: steady steps, a rest asked, times kept.
- **Fixed, from part 2:** a seated pilot with the dampener on, drifting under the holds' dead band (0.05 blocks a second), drifted on for good. The holds don't push there, and Sable's sleep used to stop the rest, but the corrector's moves keep a drifting ship awake. Inside the dead band on every axis, the Helm now takes the drift off, as far as the ship's working thrusters against it could in a tick (`ThrustAllocator.stoppable`). An axis with no jets, or dry ones, keeps its drift, so a propeller airship's slow start and the wind still move a ship with a seated pilot.
- **Review** (the reviewer agent; the ThinkPad and old PC were offline). Fixed:
  - the snap was a free brake on every axis;
  - the keeper could set a ship going every step against something that stopped it exactly (now steadiness restarts at each keep, with tighter thresholds);
  - the event fired while Sable's list was walked;
  - the spin test couldn't see a wrong turn order (now a tilted, lopsided deck with the corrector off);
  - the event couldn't change speeds.
  Left: the turn hold rests a slow spin on axes the ship has no jets for, as Sable's sleep did before (no regression).
- **Tests:**
  - `ShipKeeperGameTests` (main suite):
    - a 0.05 radian a second spin goes 0.5000 of 0.5000 radians in ten seconds, kept four times; Sable alone stops it at 0.1;
    - a tilted, lopsided deck's kept spin ends 0.00039 radians off the expected turn, its centre of mass unmoved;
    - with the corrector off, near the origin, a 0.08 block a second drift goes 0.7965 of 0.8000 (Sable's own rounding); alone it stops at 0.1593;
    - with both on, a drift goes 1.0000 of 1.0000 and is never put to sleep;
    - a slow drift into a stone wall stops at it (east edge 3902.9996 against 3903.0), never kept;
    - a ship braked to 0.043 a second and then stopped stays stopped;
    - a spin stopped exactly with `letRest` stays stopped;
    - another mod's lock right after a keep, one second into a slow spin, or on a 0.3 radian a second spin: never kept;
    - an addon cancelling the event lets a spin rest (0.1000 radians);
    - an addon halving the spin given back: 0.1946 radians.
  - `AeronauticsGameTests`:
    - `aHelmHoldingItsShipStillLetsItRest`: a seated pilot with the holds on, drifting at 0.03 and turning at 0.03, comes to a dead stop, never kept;
    - `aHelmWithDryThrustersCannotStopADrift`: the same drift with dry thrusters stays 0.03.
  - `ThrustAllocatorTest.aDriftIsTakenOffOnlyAsFarAsTheJetsAgainstItCould`.
- **Faults checked:** each was caught.

  | Fault | Caught by |
  |---|---|
  | keeper off | the spin and the corrector-off drift |
  | no catch-up step | the spin (0.4950) |
  | the catch-up's turn the wrong way round | the tilted spin (0.0026 radians off) |
  | no steadiness rule | the brake (set going again at 0.043) |
  | steadiness not restarted at a keep | the lock (kept 40 times in two seconds) |
  | 20 steady steps, or 0.5 radians a second, as before the review | the two locks |
  | `letRest` ignored | the stop |
  | the event's cancel, or its setter, ignored | the two addon tests |
  | the Helm's snap with no thruster limit | the dry thrusters (0.03 became 0.0) |
  | no Helm snap, or no Helm turn hold | `aHelmHoldingItsShipStillLetsItRest` |
- **Known:**
  - Sable gives no way to ask whether a ship sleeps. The keeper reads "exactly still after 1.5 s steady and slow" as asleep, so our code that stops a ship dead calls `letRest`.
  - The Helm's dead-band snap spends no fuel: at most 0.05 blocks a second's worth.
  - An empty ship has no dampener, so its slow drift goes on. The owner's chosen extra, a Helm switch for dampeners on empty ships, comes later.
  - Asteroid fragments that drift slowly now drift for good (the owner's answer), so they never sleep. A cost and clutter question for the owner.

## The ship layer, part 2: the precision corrector (`ship/motion/ShipPrecision`)
- **Why:** Sable keeps a ship's place in single precision in the world's coordinates. Far out, a physics step's move is rounded to a coarse grid, about 18 float steps at the ship's coordinates, so 315,000 blocks out nothing under 8 blocks a second moved. Sable's speeds are exact.
- **Done:**
  - After each physics step, on the server thread (`ForgeSablePostPhysicsTickEvent`), each ship's centre of mass is carried on in double precision from the speed Sable gives it, as Sable's integrator does. The ship is teleported there, its turn kept, through Sable's public API only.
  - Contacts and pushes reach Sable's speed, so they are kept.
  - A gap bigger than 32 rounding steps and 0.01 blocks is a move of its own (a teleport, a command, a split), so the true place starts again from there.
  - Config `ships.precisionCorrection`, on by default.
  - The overlay's motion line adds how often the ship was corrected, its last gap and its restarts.
- **Tests** (`ShipCorrectorGameTests`, all 315,000 blocks out):
  - a 0.5 b/s ship goes 2.5000 of 2.5000 blocks in steps of exactly 0.025;
  - a ship stops against a stone wall, at 315207.95 against a face at 315208.0;
  - a ship speeding up goes 12.8750 of 12.8750;
  - a drifting, spinning ship keeps both: 5.0000 of 5.0000 blocks, 2.5000 of 2.5000 radians;
  - a ship teleported 20 blocks stays there and drifts on.
- **Faults checked:**
  - The corrector off fails all five: stock Sable moved none of them.
  - Without the restart, the teleported ship is pulled back.
  - Changing the config's default did nothing in the test world, whose config file already says true. A config default is no fault check once its file exists.
- **Also run:** the Aeronautics suite with the corrector on, 97 of 97. The cost bench's heaviest case (43 ships about 298,000 blocks out): a tick went from 1.38 to 1.58 ms, about 5 µs a ship.
- **Known:** the step right after a ship is moved elsewhere goes uncorrected while the true place starts again: under one physics step of drift.

## Sable precision, measured (`shipPrecisionBench`)
- **Why:** the owner asked for it before asteroids drift as ships. SpaceSimulation's notes claimed slow motion is lost to single precision.
- **Measured:** a small ship drifting at 0.1 to 8 blocks a second, at 1,000 to 315,000 blocks from the origin, and spinning far out. Each run builds the ship, lets it rest 20 ticks, pushes it through the centre of mass (as `debug shipspeed` does), and runs for 100 ticks.

  | Out from the origin | 0.1 b/s | 0.5 b/s | 1 b/s | 4 b/s | 8 b/s |
  |---|---|---|---|---|---|
  | 1,000 | asleep (35%) | 97% | 101% | 100% | 91%, then left the loaded area |
  | 5,000 | 0% | 70% (fixed steps of 0.0176) | 105% | 97% | 91%, then left the loaded area |
  | 50,000 | 0% | 0% | 0% | 70% | 105% |
  | 315,000 | 0% | 0% | 0% | 0% | 0% |

  - Spins far out: 0.2 and 0.5 radians a second are exact (steps within 0.2%). 0.05 falls asleep at tick 41.
- **What it means:**
  - **The claim holds, for moving in a line.** A ship's step is rounded to a size that grows with its distance from the origin; turning is not affected.
  - **Sleep:** a ship slower than about 0.1 blocks or 0.1 radians a second stops after two seconds.
  - **Drifting asteroids:** they must stay near the origin, or move faster than the step at their distance. Slow docking far out sticks for the same reason.
  - **Tests:** GameTests that move a ship in a line must run within a few thousand blocks of the origin. The held-bodies spike's "drifting" decks, 300,000 blocks out, only ever turned. Its carry results hold for spin, not drift.
- **Also found:** `addLinearAndAngularVelocity`, as Fracture uses it, and an impulse both set a ship's speed. The far-out failures came from the rounding, not from the call.
- **Docs:** `docs/design/plans.md` takes the owner's answers on the Space Engineers ideas, components, wear and G-force, the three follow-ups, and the reviewed build order. `docs/design/ships-and-stations.md` gets a "Sable precision" note, and `docs/debug-commands.md` the bench.

## The ship layer, part 5b: a ship came to rest (`api.event.ShipRestedEvent`)
- **Why:** the owner's answers on the ship events page (https://claude.ai/artifact/HK55u3RAKwCh82XKJuYDrp): "Came to rest: Sable put a ship to sleep and nothing set it going again". The answers themselves are in `docs/progress/ship-hit-event.md`.
- **Done:** `ShipKeeper` posts `ShipRestedEvent` when a ship that moved the step before is exactly still and isn't kept moving: Sable slept it after it slowed or was let rest (a Helm's holds, an addon cancelling `ShipKeepMovingEvent`), or something stopped it dead. Once each time, with its speeds the step before. The keeper now follows ships with `ships.keepMoving` off too, so a ship still comes to rest then.
- **Tests:** `ShipKeeperGameTests.aShipLetRestIsToldItCameToRest` (a 0.05 rad/s spin let rest: told once, spin 0.0500) and `aShipKeptMovingNeverComesToRest` (kept 4 times, told 0 times).
- **Faults checked, each in its own run:** told on every still step (the first test saw 320) and told before the keeper keeps it (the second saw 4). Both caught.

## The ship layer, part 5c: each ship its own speed limit (`api.event.ShipSpeedLimitEvent`)
- **Why:** the owner's answers on the ship events page (https://claude.ai/artifact/HK55u3RAKwCh82XKJuYDrp): "Speed limit: an addon gives one ship its own limit (a racer, a heavy hauler)". The answers are in `docs/progress/ship-hit-event.md`.
- **Done:** `ShipSpeedLimit.limit(level, ship)` asks `ShipSpeedLimitEvent` when a ship's limit is first needed and then every `ASK_TICKS` (20), and keeps the answer; with the sweep off it stays under Sable's safe speed. Each physics step cuts a ship back to its own limit. `known(ship)` reads it without asking, for the overlay's motion line.
- **Tests:** `ShipSpeedLimitGameTests.anAddonCanGiveAShipItsOwnLimit`: decks named `vr_test_limit_50` and `vr_test_limit_300`, sent at 150 and 280, go 50.000 and 280.000; the two were asked 4 times in 40 ticks.
- **Faults checked, each in its own run (both hit the same test):** the answer ignored (150.000 and 200.000) and asked every step (the count blew up). Both caught.
- **Known:** a limit above the config's is swept like any other, but the sweep looks further for each, so it costs more. The sweep's reach for other ships goes by the fastest ship in the step (the hit event's PR), so a racer is still seen in time.

## The ship layer, part 4: the speed limit (`ship/motion/ShipSpeedLimit`)
- **Why:** the owner asked for 200 blocks a second, lower by 50 at a time if that caused trouble. It did.
  - Sable checks for contacts once a physics step. A one-block ship flown flat into a one-block plate (`shipSpeedLimitBench`, four step positions each) passed straight through:
    - at Sable's default two steps a tick: 200 b/s 3 of 4, 150 2 of 4, 100 2 of 4, 75 2 of 4, 50 0 of 4;
    - at five steps: 200 and 150 1 of 4 each; 100 and under none;
    - at six steps: 200 2 of 4; 150 and under none;
    - at ten steps: none at any speed.
  - Overlapping isn't enough: once the ship is more than halfway into the wall when a step lands, the push out sends it out the far side. A step must stay under about a block.
- **The owner's choice (2026-11-05):** our own sweep of fast ships' paths, then 200 with Sable back at two steps, since that is cheapest per tick. Until then, 100 at six steps.
- **Done:**
  - `ShipSpeedLimit`: a ship over the limit is cut back after each physics step, its direction and spin kept, flown or not.
  - The limit is the lower of config `ships.speedLimit` (100) and `SAFE_STEP`, 5/6 of a block a step: 16.7 b/s for each step a tick.
  - `ShipLayer.stepsPerTick` counts Sable's real steps from its post-physics events, so the limit follows whatever Sable's config says. The log warns once a level when the steps hold the limit under the config's, and names the line to set.
  - Gradle `sablePhysicsSteps` writes `sub_level_substeps_per_tick = 6` into `run/config` and `run-aero/config` before runs, so dev runs and CI play at six steps.
  - The keeper now counts its steadiness in seconds, not steps, so its 1.5 seconds hold at any number of steps.
  - The overlay's motion line shows the limit, Sable's steps a tick and how often the ship was held to it.
- **Cost of six steps,** on the heaviest test scene (`everyHeavyCaseBench`, 43 ships, 7,165 blocks):

  | Steps a tick | Tick (Sable's share) |
  |---|---|
  | 2 | 1.65 ms (0.85) |
  | 5 | 2.82 ms (1.88) |
  | 6 | 2.93 ms (2.02) |
  | 10 | 4.25 ms (3.25) |
- **Tests** (`ShipSpeedLimitGameTests`):
  - `aShipAtTheSpeedLimitNeverPassesThroughAThinWall`: at the limit, the configured limit set to 200 so the steps decide it. At six steps that is 100: 0 of 4 got through.
  - `aShipIsHeldToTheSpeedLimit`: sent at 150, it goes 100.0000 one step later, straight on, its spin as it was.
  - Both suites run at six steps.
- **Faults checked:** each was caught.

  | Fault | Caught by |
  |---|---|
  | the limit ignores Sable's steps | the wall test (2 of 4 through at 200) |
  | no limit | the hold test (150) |
  | the keeper counts steps as if there were two a tick | the lock test (kept one second in) |
- **For the owner:** your own game needs `sub_level_substeps_per_tick = 6` in `config/sable-server.toml`. Without it ships are held to 33 b/s, and the log says why.
- **Known:** a fast-spinning long ship's tips can move more than a block a step while its middle is under the limit. Only the sweep will cover that.

## The ship layer: the maths of sweeping fast ships (`ship/motion/ShipShape`, `ShipSweep`)
- **Why:** the owner's choice (2026-11-05): our own sweep of fast ships' paths, so no ship passes through a wall at any speed, then the speed limit at 200 with Sable at two steps. Sable checks for contacts once a physics step.
- **Probe:** a throwaway GameTest at two steps, 200 b/s, a one-block deck flown at a one-block plate. Before the step that would cross the plate, the deck was put:
  - 0.02 into it: stopped 4 of 4, the plate broken where it hit;
  - exactly touching: stopped 4 of 4;
  - 0.02 short: passed through 4 of 4.

  So a fast ship put touching what it would meet, keeping its speed, is stopped by Sable's own contact, a real impact. It must not stop even 0.02 short.
- **Done, pure and unit tested** (the next PR puts it to work):
  - `ShipShape.boxes`: a ship's whole blocks merged into the largest boxes that fit, other parts as they are. A 5×5×5 hollow hull of 98 blocks is filled exactly by at most 10 boxes.
  - `ShipSweep.firstHit`: the earliest moment in a step that a ship's boxes, turned with it, meet any obstacle, each going its own move.
  - `BodyBoxes.firstContact`: a public way into the big-body hit boxes' existing swept test of turned boxes.
  - `VR_SABLE_STEPS` sets Sable's steps for a run (`sablePhysicsSteps`).
- **Tests:**
  - `ShipShapeTest`: a deck is one box; a hollow hull is filled exactly; an L is two boxes and a slab stays as it is.
  - `ShipSweepTest`: a thin deck going 5 meets a plate 3 ahead at 0.6; nothing is met beside the path, short of it, or already inside; a deck tilted 30 degrees meets it sooner; two ships head-on meet at 0.3; the first of two is taken.
- **Faults checked:** each was caught.

  | Fault | Caught by |
  |---|---|
  | the other's move ignored | the head-on test (0.6, not 0.3) |
  | the latest meeting taken, not the first | the first-of-two test |
  | no merging across rows and layers | the hull test (34 boxes) and the L |

## The ship layer: the sweep in the ship overlay
- **Why:** a debug tool raised after the sweep landed (debug tools have a standing yes). The trace (`debug sweep`) says what each step met in numbers; this shows where.
- **Done:** `ShipSweeper` keeps each ship's last 4 meetings that changed something, for 5 seconds (`Sight`: the box that met where it set out and where it met, the box it met moved as far as it had gone, the point and the way in, and a label). `ShipOverlay` draws them (O in photo mode, or `/vrphoto overlay true`): the ship's box dim yellow where it set out and yellow where it met, joined by a line, what it met in red, a white cross at the meeting with a red arrow the way in, and a label; each is a facts line too.
- **Tests:** `aFastShipRammingAStillOneSharesItsSpeed` now asks the overlay for both of the rammer's meetings (met the other deck, then stopped against it) and their drawn boxes.

## The ship layer: the sweep's trace (`debug sweep`)
- **Why:** a debug tool raised after the sweep landed (debug tools have a standing yes). The overlay only counted a ship's meetings; judging the sweep, or a report of a ship going through something, needs what each step did.
- **Done:**
  - `debug/SweepTrace` (pure) keeps a ship's last 40 physics steps in the sweep, two seconds at Sable's two steps: tick and step, speed, boxes of the world and of ships near its path, each meeting that changed something (slowed to end the step touching, with where in the step and the share it goes; stopped against something it touched and closed on, with the closing speed and what it lost; pushed by a fast ship that stopped against it), meetings that changed nothing, passes, µs, and after the step what was held back, given back and what a contact took.
  - `ShipSweeper` records it; a slow ship gets a step only when a fast one pushes it. `ShipSweeper.name` labels a ship by name and the start of its id, since test decks share a name.
  - `/void_reclaimer debug sweep [ship]`: the nearest ship, or one by label, name or id start (tab completes), in chat and the log. A run of steps that met nothing is one line.
  - The overlay's "fast steps" now counts once a step, not once a pass.
- **Tests:** `SweepTraceTest` (4: keeps 40, the lines, a pushed slow ship, empty); `aFastShipRammingAStillOneSharesItsSpeed` now asks that the rammer's trace has its stop against the other and the other's the push. Fault checks: dropping the stop record and dropping the push record each failed it.
- **Seen in the ram test's log:** the rammer met the other deck 0.20 through a step and went 0.202 of it, got its 159.6 back after, then stopped against it next step, closing at 200 and losing 100; the other was pushed 100 and swept itself in the second pass.

## The ship layer: sweeping fast ships, and 200 blocks a second (`ship/motion/ShipSweeper`)
- **Why:** the owner's choice (2026-11-05): our own sweep of fast ships' paths rather than more Sable steps, since it is cheapest per tick, then the speed limit at 200 with Sable at its default two steps. Sable checks for contacts once a physics step, so a fast ship can pass straight through a thin wall.
- **Done:**
  - `ShipSweeper`, a step of `ShipLayer` before each physics step (`ForgeSablePrePhysicsTickEvent`). A ship whose speed would carry it more than 5/6 of a block in a step is swept along its move against the world's blocks and other ships, each going its own move.
    - The shapes: its own plot's blocks merged into boxes (`ShipShape`), read again each second or when its mass changes. The world's blocks along each box's own path, leaving out Sable's plots, and other ships' blocks from their own plots, merged the same way.
    - The meeting: `ShipSweep`, over the hit boxes' swept test, which now also gives the way in and lets a box stay as deep as it already is.
  - **A meeting partway through a step:** the ship is slowed for that step so it ends it just touching, 0.01 in (or twice Sable's rounding far out). It goes no further along the way in than the other goes, slowed or not. It gets its speed back after the step, once the precision corrector has had it, less any part a contact in the step took off.
  - **A meeting at once** (touching or a little in, and closing where they touch, a point inside both, both ships' spins counted): the closing speed is taken off, shared by mass, never more than they close in a straight line. That is a crash with no bounce.
  - Every fast ship is swept again, up to 8 times a step, while anything changed. A slowing smaller than a millionth doesn't count. No ship is moved, so every ship stays at the same moment of the step. What a ship could meet is gathered once a step at full speed.
  - Config `ships.sweepFastShips` (on), and `ships.speedLimit` now 200. A config file written before keeps the 100 it has; with the sweep on that is safe. With the sweep off, the limit falls back to Sable's steps, as in part 4.
  - The `sablePhysicsSteps` Gradle task writes Sable's default two again; `VR_SABLE_STEPS` picks another number for a bench.
  - `debug shipcost` times Sable alone (its handlers run last before the step and first after) and shows the ship layer's own time.
  - The overlay shows each ship's fast steps and meetings.
  - The fallback mass is `ShipCrash`'s.
- **How it got here:**
  1. **First version.** It put a ship at the wall and left the stop to Sable. A flat deck stopped. A deck tilted 30 degrees met the plate on an edge: Sable slowed it from 200 to 110 and spun it at 51 radians a second, and it carried on through. So the sweep makes the stop itself.
  2. **The review found:**
     - any contact switched the sweep off for that ship;
     - per-block obstacles over the whole path's box cost too much;
     - the shape went stale when blocks broke;
     - a ship brought to a meeting was moved unchecked;
     - the stop's gate used centre speeds;
     - tests: one couldn't fail, two read the config, and crash breaking could hide a pass-through;
     - plots weren't kept apart;
     - two fallback masses.

     All are fixed.
  3. **Moving a ship to its meeting put it later in the step than the ships round it.** A deck pushing another into a plate was moved through the deck it pushed. Now no ship is moved, only slowed.
  4. **The second review found:**
     - the closing speed was measured at the middle of a merged obstacle, maybe twenty blocks off;
     - a ship behind one that was slowed wasn't slowed with it (pushed decks went up to 0.52 into the plate; now 0.02);
     - a ship slowed under the gate wasn't swept again;
     - rounding kept every pass going, each gathering again;
     - the give-back undid what a contact did;
     - tilted ships under the gate weren't measured.

     All are fixed or measured. Left: one allowed depth per box serves every obstacle, as for the hit boxes.
- **Measured, at Sable's two steps, 200 blocks a second, four step positions each** (crash breaking off, a deck above the plate counts as through):

  | Case | Without the sweep | With it |
  |---|---|---|
  | a one-block deck flat into a one-block plate | 3 of 4 through | 0 of 4 |
  | a hollow 5×5×5 hull with one-block walls | | 0 of 4 |
  | a deck tilted 30° | 4 of 4 | 0 of 4 |
  | a deck sliding 0.01 into a wall, towards a fin across it | 4 of 4 | 0 of 4 |
  | two decks head-on, 400 closing | through each other | they meet |
  | a deck pushing another into a plate, four distances | | neither through; the one pushed at most 0.02 in |
  | two decks flush, together at 100 | | 0.000 into the plate and each other |
  | a deck tumbling at 3 radians a second into a plate 48 wide | | stopped short of it, going 1.83 back |

  - A deck ramming an equal still one: both go on at exactly 100.00.
  - The tilted bench: 0 of 4 at every speed from 20 to 200, at two steps (and 50 to 200 at six). Raw it was up to 4 of 4, 2 of 4 at 50, 1 of 4 at 40 (above the gate), and none at 30 or 20 (under it).
- **Cost** (`shipSweepCostBench`, warm):
  - a sweep of a 25-block deck: 6 µs in open space, 30 µs beside a wall;
  - eight decks at 200 beside walls: 0.5 ms a tick;
  - the whole ship layer on the heaviest scene (43 slow ships): 0.08 ms a tick, against Sable's 0.84.
- **Tests** (`ShipSpeedLimitGameTests`), each batch at 200 with crash breaking off and restored after:
  - `aShipAtTheSpeedLimitNeverPassesThroughAThinWall`;
  - `aHollowShipAtTheLimitStopsAtAThinWall`;
  - `aTurnedShipAtTheLimitStopsAtAThinWall`;
  - `aShipSlidingAlongAWallStopsAtAFin`;
  - `twoShipsHeadOnAtTheLimitMeet`;
  - `aShipPushingAnotherIntoAWallStopsWithIt`;
  - `aShipDrivenIntoAWallIsStoppedThere` (0.3 in, and the sweep must have stopped it);
  - `aFastShipRammingAStillOneSharesItsSpeed`;
  - `aTouchingPairStopsTogetherAtAWall`;
  - `aTumblingShipMeetsAWideWallWhereItTouches`;
  - `ShipSweepTest`: the way in, going deeper, sliding, seams, a fin ahead, skips, and where a ship touches a wide wall.
  - The tests watch a deck every tick, so one that goes through and then breaks up counts as through.
- **Faults checked.** Caught:

  | Fault | Caught by |
  |---|---|
  | sweep off | all six wall and ship tests |
  | no stop at a meeting at once | the tilted deck (4 of 4 through) |
  | no allowed depth | the inside test and the slide |
  | the stop not shared by mass | the ram (0 and 0) |
  | other ships' moves ignored | head-on |
  | no speed given back after the step | the ram (20.2 and 20.2) |
  | a ship behind a slowed one judged by full speeds | the push (0.51 into the plate) |
  | the touching point at the obstacle's middle | `ShipSweepTest` (20.0, not 0.0) |
  | the other's move ignored in the maths, the latest meeting taken, no merging | `ShipSweepTest` and `ShipShapeTest` |

  Not caught, and why:
  - **A ship that ends a step 0.02 short of a wall** is still fast, so the next step's sweep catches it. The overlap only saves a step.
  - **One pass instead of eight:** Sable's own contact stops a flat chain once everything starts the step touching. The extra passes matter for a chain meeting on an edge, and no test builds one.
  - **A slowed ship judged fast by its slowed speed:** this matters only when another ship's stop pushes it mid-step, and no test builds that.
  - **The touching point in the tumble GameTest:** there the tumbling corner meets the plate during the slowed step, and Sable's contact with the give-back's rule stops it first. The unit test covers the point.
- **Known:**
  - The sweep follows a ship along its speed, not its spin. A long ship spinning fast has its turn unswept.
  - A ship slowed for a step reaches its meeting up to one step (0.025 s) late.
  - The stop acts at the centre of mass, so it adds no spin, where a real edge hit would.
  - The shape is read again each second or when the ship's mass changes.
  - Beside walls a sweep costs about 30 µs. Keeping the world's boxes from one step to the next would cut it.
  - One allowed depth per ship box serves every obstacle, as for big bodies' hit boxes. A box 0.3 into one thing may go 0.3 into another; the sweep's own 0.01 keeps that small.
  - A collision shape that changes without a change of mass (a door opening on a ship) is seen within a second.

## Fix: a terraform profile naming a missing biome crashed the server
- **Found** going over the repository (the owner's ask of 2026-11-06), checked by hand. `SpireBlockEntity.finish` looked the profile's biome up with `getHolderOrThrow`: a datapack naming a biome the world lacks (a mod removed, a typo) crashed the server when a pulse ended, and again at every load, since the pulse is saved as running.
- **Fix:** the Spire uses the restored profile only when its biome is in the world (`SpireBlockEntity.knowsBiome`, logged once per biome): a tower says "no profile" and a running pulse stops. `finish` reads the biome with `getHolder` as well.
- **Test:** `SpireGameTests.aProfileWithABiomeTheWorldLacksIsNotUsed`.
- **Fault checked:** `knowsBiome` taking any biome: caught. The test checks the guard; the pulse path itself has no test with a missing biome, since the profile comes from a datapack registry the test pack would have to replace for every Spire test.

## Fix: a Station Core's id is kept through a save
- **Found** while fixing the Backup Core's id (`docs/progress/backup-core-ships.md`): `StationCoreBlockEntity` saved its id under "id", the key a chunk's save (`saveWithFullMetadata`) writes the block entity's type to, so the type overwrote it and every load made a new id. The id is meant to be stable for the station list and the HUD, and the Station Anchor builds on it.
- **Fix:** saved as `station_id`; an "id" that is a UUID (where one ever survived) is still read.
- **Test:** `StationCoreGameTests.aCoreKeepsItsStationIdThroughASave`: a core saved as a chunk saves it and loaded again has the same id.
- **Fault checked:** the id saved under "id" again: caught (the type came back in its place).

## Fix: a station set down with a ship docked, or past the top of the world
- **Found** going over the repository (the owner's ask of 2026-11-06), checked by hand. `StationAssembly.disassemble` set a station down with a ship docked to its clamp: the clamp keeps its visitor's blocks by where they lie in the station's plot, which the world cannot honour, so its release would read blocks that are no longer there. The portal already refuses this. And a station past the top or bottom of the world set down: every block there reads as air, so nothing looked in the way, and the blocks set there were lost.
- **Fix:** two new results, refused before anything moves: `DOCKED` ("Release what is docked before setting the station down.") and `OUTSIDE_WORLD`. CC `disassemble()` returns `docked` and `outside_world` (`docs/CC_PERIPHERALS.md`).
- **Tests:** `StationGameTests.aPoweredClampDocksATouchingShipAndReleasesItWhenUnpowered` now tries to set the station down while docked; `aStationWillNotSetDownOntoBlocks` moves the station past the top of the world and tries again.
- **Faults checked:** without the docked check: caught (the docked station was set down). Without the height check: caught (set down past the top of the world).

## Fix: the stand-in addon's test listeners ran in every game
- **Found** going over the repository (the owner's ask of 2026-11-06). `gametest/TestEventListeners` subscribed itself with `@EventBusSubscriber`, and the GameTest package ships in the jar, so its listeners ran in every player's game. Many key on a height, a position, a count or a ship's name rather than a tag: a Cargo Crate arriving at y 403 or a remote shell joining at y 405 was refused (lost), a railgun shot of exactly 13 stacks was refused, a probe launched 77 blocks straight up was refused, a probe landing at y 313 threw and one at y 317 launched another, a Mass Driver at one x got 5 trusses, and every crate caught, probe landed, collision, wreck, link and weather event stayed in a static list for as long as the game ran. Ships named `vr_test_*` bounced, rammed or got their own speed limits.
- **Fix:** `TestEventListeners` no longer subscribes itself; `GameTestPack.onCommonSetup` registers it on the game bus on the GameTest server only, as the pack's other handlers already check.
- **Test:** `TestHooksStayInTestsTest` (unit): no class in `gametest/` but `GameTestPack` subscribes itself, and every `GameTestPack` handler checks for the GameTest server first. Faults, both caught: the annotation put back on `TestEventListeners`, fully qualified (the first test, which once looked for the literal `@EventBusSubscriber` and missed it, now looks for the bare name); and the GameTest-server check taken out of `onCommonSetup` (the second test).

## Fix: a Tether Anchor built into a ship pulled toward the ship's plot
- **Found** going over the repository (the owner's ask of 2026-11-06), checked by hand. A block aboard a Sable ship has its place in the ship's own coordinates, far off in its plot. `Tether.anchorPoint` used that place as it was, so the leash (`ThrusterFlight`), the winch, the HUD and the recall teleport all aimed at the plot, thousands of blocks away; the teleport put the player in the plot.
- **Fix:** `Tether.anchorPoint` goes through the ship's pose (`Ships.worldCentre`, now on either side, so the client's leash and HUD do too), null while the ship is unloaded; the recall teleport's free spot is carried to the world the same way (`Ships.inWorld`).
- **Test:** `ShipTetherGameTests.aTetherAnchorAboardAShipRecallsToTheShip` (aero): an anchor placed aboard a ship; its point is where the ship has it, and a far recall teleports the player beside it.
- **Faults checked:** `anchorPoint` back to the plot place: caught (the point 20 million blocks off, in the plot). The teleport's spot not carried to the world: caught (the player put in the plot, 28 million blocks from the anchor). The line in `docs/design/replicator-and-tools.md` (Tether Anchor) is in.

## The Body Blueprint is a tag
- **Why:** a rule break the repository review found (extensibility rule 3: game logic asks a tag, not a specific item). `BodyActionPayload` and the Body tab (`BodyPanel`) looked for the Body Blueprint by item.
- **Done:** item tag `#void_reclaimer:body_blueprints` (`ModTags.BODY_BLUEPRINTS`, the Body Blueprint by datagen), asked through `Blueprints.isBlueprint`. The payload's server half is public as `BodyActionPayload.applyBlueprint`, as other payloads' `apply` are, so a GameTest can call it. Rows in `docs/design/extension-points.md` and `docs/design/body.md`.
- **Test:** `BodyGameTests.anyItemInTheBlueprintTagHoldsADesign`: the GameTest pack adds Paper to the tag; Save writes a design onto Paper and not onto a Stick.
- **Fault checked:** `Blueprints.isBlueprint` back to the Body Blueprint by item: caught ("Paper is in the tag but held no design").

## Docs: the last unlisted enums are fixed sets
- **Why:** the repository review of 2026-11-06 found enums missing from "Fixed sets" in `docs/design/extension-points.md` (`CLAUDE.md`, "Extensibility", rule 2). The outcome enums were listed earlier that day; this lists the rest.
- **Done:** four more outcomes on the outcomes line (`ShellRecovery.Result`, `BodyRules.Check`, `ReplicatorLogic.QueueResult`, `SpireBlockEntity.Start`), and lines for the screens' requests to the server (four payload enums), the helper drone jobs' steps (six), `SensorPulse.Strength` and `AsteroidBody.Size`, `SkyEra`, `HoloDisplay.Mode` (a decision pending) and the two Jade provider singletons.

## Frozen results come in whole stacks
- **Why:** a low finding of the repository review. `FreezingFanType.process` gave one stack per result of its count times the items frozen, so a datapack recipe making 2 Snowballs of each of 64 items gave one stack of 128, over the Snowball's 16. The built-in recipe never showed it, as Water Buckets come one at a time.
- **Done:** each result is split into stacks no bigger than its own stack size. Line in `docs/design/machines-and-materials.md`.
- **Test:** `MachineGameTests.frozenResultsComeInWholeStacks`: the GameTest pack's recipe `void_reclaimer_test:freezing/snowballs_from_clay` freezes 64 Clay Balls to 8 stacks of 16 Snowballs.
- **Fault checked:** no split (`most = Integer.MAX_VALUE`): caught ("a result is over its stack size: [128 minecraft:snowball]").

## A held player's move claim must be finite
- **Why:** a low finding of the repository review. `Holds.acceptMove` checked a claim's length against 5 blocks and the bank with "longer than", which NaN always passes: a claim with NaN in it was taken, left the bank NaN, and every later claim then passed the bank's check. An infinite speed became a NaN speed through `normalize`.
- **Done:** a claim whose feet or speed is not finite is not taken and is corrected, as one for another frame is. The rule is in `space/hold/CLAUDE.md`.
- **Test:** `HeldPlayerGameTests.aHeldPlayersClaimThatIsNotFiniteIsRefused`: a NaN claim and an infinite speed leave the body and its speed as they were, and the bank still runs dry after 4 claims of 4.9 blocks in one tick.
- **Fault checked:** the guard off (`if (false)`): caught ("a claim that is not finite moved the body: feet (NaN, ...)").

## A milestone criterion's bare type is ours
- **Why:** a rule break the repository review found (extensibility rule 9: ids default to our namespace when bare). `MilestoneCriterion.CODEC` read its `type` with the registry's own codec, so a datapack milestone with `"type": "dust_collected"` looked for `minecraft:dust_collected` and failed to load.
- **Done:** `ModCodecs.byName(registry)`, a code registry's entry read by id with `ModCodecs.ID` and written with its full id; `MilestoneCriterion.CODEC` dispatches on it. Full ids read as before, and generated milestones are unchanged. Row in `docs/design/extension-points.md`.
- **Test:** `ExtensionGameTests.aBareCriterionTypeIsOurs`: `dust_collected` reads, is written back as `void_reclaimer:dust_collected`, and an unknown type is refused.
- **Fault checked:** `MilestoneCriterion.CODEC` back on the registry's own `byNameCodec()`: caught ("a bare type was refused: Unknown registry key ... minecraft:dust_collected").

## The Atmospheric Portal's frame is a tag
- **Why:** a rule break the repository review found (extensibility rule 3: game logic asks a tag, not a specific block). The portal's frame search, its panes' check of their neighbours and the Portal Igniter looked for the Portal Frame by block.
- **Done:** block tag `#void_reclaimer:portal_frame` (`ModBlocks.PORTAL_FRAMES`, the Portal Frame by datagen), asked by `AtmosphericPortals.findFrame` and `rectAround`, `AtmosphericPortalBlock.updateShape` and `PortalIgniterItem`. The frame the return gate builds on Earth (`PortalTravel`) is still the Portal Frame. Row in `docs/design/extension-points.md`.
- **Test:** `PortalGameTests.anyBlockInThePortalFrameTagMakesAFrame`: the GameTest pack adds Obsidian and Crying Obsidian to the tag; an Obsidian frame lights, swapping one of its blocks for Crying Obsidian keeps it lit, and breaking one block takes every pane.
- **Fault checked, each caught:** the frame search (`findFrame`) back to the Portal Frame by block ("a frame of a block in the tag did not light"); the panes' neighbour check (`updateShape`) back to the Portal Frame by block ("swapping a frame block for another in the tag put the portal out"). Before the swap step, the second fault passed: breaking a block takes every pane whatever that check says.

## Station Anchor A1, PR 2: the Station Anchor block
- **What:** `station/StationAnchorBlock` and `StationAnchorBlockEntity`, a second station heart (`StationHeart`, PR 1): the small starter station core of First Structure (the owner's answers of 2026-11-05 and 2026-11-06). Sneak-use assembles the blocks connected to it into a station, or sets the station down, through `StationAssembly`, as at a Station Core. A plain right-click says its name, whether it is assembled and the most blocks it takes. It is listed and marked on the HUD like any station, with its own Replicator speed nearby.
- **Config (placeholders):** `station.anchorMaxBlocks` 2,000 and `station.anchorReplicatorSpeed` 1.5.
- **Recipe:** Replicator at First Structure, `DustCost.of(30, 20, 10, 20)`, 60 s (the Station Core is `DustCost.of(80, 60, 40, 100)`, 120 s). Placeholder price.
- **CC:** `compat/cc/StationAnchorPeripheral` (getName, setName, isAssembled, assemble, disassemble, getMaxBlocks, getPosition), rows in `docs/CC_PERIPHERALS.md`.
- **Art:** placeholder textures `station_anchor_side/top/bottom`: the Station Core's with red and blue swapped, toward brass (`docs/art/ASSETS.md`).
- **Saved:** `station_id`, `owner`, `station_name` (no reserved key).
- **Not in this PR (A2):** holding the station exactly still on Forge Energy, the reserve that meets hits, the drift switch, the warnings, and the anchored and let-go events. A2 goes to the reviewer agent and gets the ship-layer fuzz.
- **Tests:** `StationAnchorGameTests.anAnchorIsAStationWithItsOwnReplicatorSpeed` and `anAnchorKeepsItsStationThroughASave` (main); `CCPeripheralGameTests.theStationAnchorIsAPeripheral` (main); `StationGameTests.aStationAnchorAssemblesItsPlatformUpToItsSize` (aero).
- **Fault checked (`tools/fault.py`), each caught:** the Anchor's speed back to 1.0 ("listed with speed 1.0"); `station_id` not saved ("the anchor did not come back from its save"); the Anchor sized as a Station Core ("4 blocks past a limit of 3: ASSEMBLED"); its peripheral left out of `CCCompat` ("CC offers no peripheral for the Station Anchor").

### Decisions pending (for the owner)
Defaults taken alone during the 2026-11-06 stretch; each is easy to change:
- **No chest on the Anchor.** The Station Core's 27-slot chest stays the Core's; the Anchor's screen will be its charge (A2).
- **Every station bonus counts at an Anchor:** Helper Drones charge near it and an Uplink Seat gets its station range and charge rate, as at a Core (they read the station list). Only the Replicator speed and the size differ.
- **The fastest station in range sets the Replicator's speed** when an Anchor and a Core are both near.
- **An unnamed Anchor's station is called "Outpost"** (a Core's is "Station"), so the two read apart on the HUD.
- **Plain right-click shows a status line**; only sneak-use assembles, as at a Core.

## Station hearts: any block can make a hull a station (before the Station Anchor)
- **Why:** the Station Anchor (the owner's answers of 2026-11-05 and 2026-11-06) is a second, smaller station core: up to 2,000 blocks and a Replicator speed of 1.5 near it. Assembly, the station list, the HUD markers and the Replicator's bonus only knew the Station Core and an integer speed.
- **Change:** `station/StationHeart`, an interface the Station Core implements: id, name, `maxBlocks` and `replicatorSpeed`, with `ship()` and `worldSpot()` shared. `StationAssembly` and `Stations` take any heart. `StationList.Entry` gains `replicatorSpeed` (synced, never saved: the list is rebuilt on load). `StationList.fastest` gives the fastest station within range, and `StationMath.stepsAt(speed, gameTime)` spreads a fraction over ticks, so 1.5 makes 1, 2, 1, 2.
- **No change for the Station Core:** its `station.replicatorSpeed` (2) and `station.maxBlocks` (50,000) read as before.
- **Tests:** `StationMathTest.aFractionalReplicatorSpeedIsSpreadOverTicks` and `StationListTest.theFastestStationWithinRangeSetsTheReplicatorSpeed` (unit). `StationCoreGameTests` still checks the bonus at a Station Core.
- **Faults checked:** whole steps rounded from the speed (2, 2, 2, 2): caught. The slowest station in range instead of the fastest: caught.

## Docs: the stretch's decisions on one page; fold the last two fixes
- **Done:** the 12 decisions pending from the 2026-11-06 stretches (the Station Anchor's chest and bonuses, `HoloDisplay.Mode`, `basic_body`, the fourth Backup Core and the rest) are on the decisions page "Anchor and Datapack Calls", https://claude.ai/artifact/KhE3W9rsgJfqwopuTSvWNK, with options to tick for each. `python3 tools/progress_fold.py` folds the notes of `monolith-power-percent` and `siphon-full-no-drain`.
- **Full CI** (`tools/ci-local.sh`) was green on 3da2a8c1, the `main` with both fixes, in 976 s.

## The owner's answers: Anchor and Datapack Calls (2026-11-06)
The 12 decisions pending from the 2026-11-06 stretches, answered on https://claude.ai/artifact/KhE3W9rsgJfqwopuTSvWNK. They settle those 12 entries in "Decisions pending".
- **As built, kept:** a datapack chassis's `basic_body` is enough; a datapack's override body wins over the code's; the outcome enums share one "Fixed sets" entry; with an Anchor and a Core in range the faster sets the Replicator speed; an unreadable Replicator job is refunded at the front of the queue.
- **Station bonuses at an Anchor:** all of them, scaled: the Replicator and Helper Drone charging at half a Core's bonus (the Replicator's 1.5 against 2 already is), the Uplink Seat's range and charge bonus at a quarter. To build.
- **Unnamed stations:** an Anchor's station is "Anchor" with a random word before or after it, and an unnamed Core's station changes to match. To build.
- **The Anchor's chest comes with A2.** Its storage starts small (1 to 5 slots) and grows with the station's size, up to about 128 slots. The Station Core gets storage too, starting bigger and with a bigger cap. Hoppers and Helper Drones can use both.
- **Right-click:** shows status as built, and opens the Anchor's screen once A2 adds one.
- **`HoloDisplay.Mode` becomes a registry** with a client renderer hook, so addons can add display modes. To build; it leaves "Fixed sets".
- **The Electrolyzer's item gets a tooltip line per kept fluid.** To build.
- **A fourth Backup Core:** the owner ticked both "it waits off the list" and "it takes the next free slot at once". Read as: it waits off the list, and joins the moment a slot frees, not at its next load. To build; confirm the reading.

## Fix: a Data Monolith with a big buffer shows the right power
- **Found** by the repository review of 2026-11-05 (its low batch for machines). The Monolith screen's power reading was `stored * 100 / capacity` in int maths, and `machine.monolithFeBuffer` allows 100,000,000 FE: above about 21,474,836 FE stored, the product passed an int and the screen showed a negative percent.
- **Fix:** `MachineMath.percent(long stored, long capacity)`, in long maths and clamped to 0..100, used by `MonolithBlockEntity`'s menu data. The Probe Launcher and the Cargo Railgun do the same sum in int maths, but their buffers stop at 10,000,000 FE, which fits, so they are unchanged.
- **Test:** `MachineMathTest.percentHoldsForTheLargestBuffers` (unit): half of 100,000,000 FE reads 50. The Monolith's screen reading at the default buffer stays covered by `MonolithGameTests.theScreenTakesTributesAndShowsTrust`.

## Fix: a full Cloud Siphon draws no Forge Energy
- **Found** by the repository review of 2026-11-05 (its low batch for machines). A Cloud Siphon whose nine output slots were full still took Forge Energy from its buffer every tick to run, then could place nothing: a full siphon on electricity emptied its buffer for no items.
- **Fix:** `CloudSiphonBlockEntity.tick` draws energy only when one more of its item fits in the output (`hasRoom`), as the design already said a full output pauses it. A shaft-driven siphon is unchanged. Line in `docs/design/world-and-dust.md`.
- **Test:** `CloudSiphonGameTests.aFullSiphonDrawsNoEnergy`: a full siphon at 0 RPM with 1,000 FE keeps all of it for 100 ticks, and draws again once ten items are taken out.

## Station Anchor: a share of a Station Core's other perks
- **Done:** the owner's answer of 2026-11-06 ("All bonuses. Half replicator and drone charging. Seat bonus at 1/4"). A station heart now gives a share, 0 to 1, of a Station Core's other perks: `StationHeart.droneChargeShare()` and `seatShare()`, both 1 by default, carried in each `StationList` entry as `shares` (saved as `{drone_charge, seat}`; a list saved before reads as a Core's until the next refresh a second later). The Station Anchor gives half a Core's Helper Drone charging (`station.anchorDroneChargeShare`, 0.5) and a quarter of the Uplink Seat's range, static band and charge bonus (`station.anchorSeatShare`, 0.25). A share scales what a perk adds (`StationMath.scaled`): a quarter of 1.5 times range is 1.125 times, a quarter of the doubled charge is 1.25 times. Where stations overlap, the largest share wins, as the fastest sets the Replicator speed. The Replicator's half was already built (1.5 against 2).
- `HelperBattery.gain` takes the station share in place of a yes or no, and `SignalMath.seatRange` and `staticBand` take the seat share; `Links.atStation` became `Links.stationShare`.
- Tests: `StationListTest` (largest share in range, none with no station, shares clamped, an old save reads full, the codec round trip), `StationMathTest.aShareOfAPerkScalesWhatItAddsNotTheWhole`, `HelperBatteryTest`, `SignalMathTest.anAnchorsQuarterShareGivesAQuarterOfEachSeatPerk`, and the GameTest `UplinkSeatGameTests.aSeatAtAnAnchorGetsItsShareOfTheBonus`.

## Docs: the end of the 2026-11-06 stretch
- **Done:** two of the owner's answers built and landed: the Station Anchor's scaled bonuses (`anchor-bonus-shares`) and the tank tooltip (`tanks-tooltip`). `python3 tools/progress_fold.py` folds their notes.
- **Commit footer slip:** the docs fold fe32211c carries a `Co-Authored-By` line naming the model, against `HANDOFF.md`'s "No model names in commits". The handoff for this session listed it as the commit footer. It can't be rewritten without a force push; later commits carry only the `Claude-Session` link.

## A machine's item shows the fluids it kept
- **Done:** the owner's answer of 2026-11-06: an item with the `void_reclaimer:tanks` component (a broken Electrolyzer today) shows a tooltip line per fluid it holds, such as "700 mB Water", in the machine's own order, with empty tanks left out. `machine/TankLines` makes the lines from the component, so an addon machine that keeps its tanks the same way gets them too; `client/TankTooltips` adds them under the item's name (`ItemTooltipEvent`). Lang key `tooltip.void_reclaimer.tank`.
- **Test:** `MachineGameTests.keptTanksShowOnTheItem`: nothing kept shows no lines; water 700, an empty tank and oxygen 300 show two lines, in order, with their amounts and fluid names.

## A fourth Backup Core joins the moment a slot frees
- **Done:** the owner's answer of 2026-11-06, confirmed at the briefing of the same day: a core that finds its owner's list full (an old save can hold more than three) waits off the list and joins the moment a slot frees, not at its next load. `BackupCoreList` gains `waiting`, a line of entries in the order they were turned away, saved with the list (`waiting`, optional, so an old save reads none) and not sent to the client (the stream codec is unchanged). `BackupCores.relist` puts a turned-away core in line. When a listed core's block goes, `onCoreRemoved` schedules `admit` for `ADMIT_DELAY_TICKS` (40) later, so a core that only moved (built into a station, set down: its old block goes and a new one with its id lists itself on its first tick) keeps its slot; `refresh` (login, death) calls `admit` at once. `admit` takes waiting cores first come first while there is room: one still there and still the owner's joins at once (its chunk is loaded if it must be) with a chat line, "Backup Core %s joined your list."; one aboard an unloaded ship keeps its place; one that is gone leaves the line. Joining the list, or being removed, takes a core out of line. The "not on your list" message now says it waits and joins the moment one is gone.
- **Tests:** `BackupCoreWaitingTest` (unit: a core waits once and keeps its place, a listed core is not put in line, joining leaves the line and removing leaves both, the line survives a codec round trip and an old list has none) and `BackupCoreGameTests.aFourthCoreWaitsAndJoinsWhenASlotFrees` (three placed cores, a fourth given the player as owner as an old save would; it waits, a listed core that only moves keeps its slot through the delay, and breaking another lists the fourth).
- Docs: `replicator-and-tools.md` (the Backup Core list line).

## The owner's answers at the 2026-11-06 briefing
- **A fourth Backup Core:** the reading is confirmed: it waits off the list and joins the moment a slot frees (built here).
- **Words for unnamed stations:** a mix of star names and Greek letters (built as `station-names`, 77f84e68).
- **The Anchor's quarter Seat bonus:** keeps all three, range, static band and charge, as built. This settles the pending "The Anchor's quarter Seat bonus includes the static band".
- **Order for the hour:** names first, then the Backup Core.

## Known issues
- A never-seen fifth core (an old save) whose chunk loads inside the 2-second window after a listed core goes takes the free slot ahead of the cores already in line. `relist` can't tell it from a core that only moved, which must retake its slot. Rare: it needs an old save with five cores.
- A listed core riding a Create contraption keeps its old place in the list (Create removes its block entity first, so `onRemove` doesn't fire). If its owner dies or logs in mid-ride, the refresh drops it as gone and a waiting core takes the slot; the carried core then waits in line. Before, it rejoined because nothing competed for the slot.
- Found by the reviewer agent, also fixed here: a second core going inside the window pushes the admit back (`merge`, not `putIfAbsent`), and a waiting core that gains a sun charge no longer jumps into a free slot.

## Unnamed stations take a word
- **Done:** the owner's answers of 2026-11-06 ("Anchor" with a random word before or after it, and an unnamed Core's station changes to match; the words a mix of star names and Greek letters). An unnamed station is now called after a word from a new server-only datapack registry, `void_reclaimer:station_name_words` (`api.station.StationNameWords`, `{"words": [...]}`). Every list is pooled in id order, and `station/StationNames.pick` takes one word and its side from the station's id (SplitMix64 of the UUID), so the name stays put without being saved: "Vega Anchor", "Anchor Theta", "Station Rigel", "Kappa Station". Built in: `stars` (40 bright stars) and `greek_letters` (24). The text is lang (`station.void_reclaimer.name.<anchor|station>.<before|after>`), so a translation can put the word where its language wants it. An empty pool, or a client without the registry, falls back to the old "Outpost" and "Station".
- A name given by the player (anvil, CC `setName`) always wins, and a generated name never sticks to the item when the heart is broken: only a player's name does. The Station Core's chest title uses the same name.
- **Tests:** `StationNamesTest` (unit: a station keeps its word and side, 400 stations reach every word and both sides, neighbouring ids spread, no words no pick) and `StationAnchorGameTests.anUnnamedStationTakesAWordFromThePool` (the test pack's list joins the pool with its blank word dropped, an unnamed Anchor and Core read their words round "Anchor" and "Station", a name beats the word). Fault checks: skipping the pool gave "an unnamed anchor is called Outpost"; always putting the word first gave "words go before and after ==> expected: <[true, false]> but was: <[true]>".
- Docs: `extension-points.md` (new row), `ships-and-stations.md` (Station Core line).

## Test: the Backup Core waiting line joins in order, and a gone core leaves it
- **Done:** one of the tests the reviewer agent asked for after "A fourth Backup Core joins the moment a slot frees". `BackupCoreGameTests.theLineJoinsInOrderAndAGoneCoreLeavesIt`: a full list and a line of three set as an old save can leave it (a core that is gone, then "First" and "Second", both placed with the player as owner). Breaking one listed core lets "First" in, "Second" keeps waiting, and the gone core leaves the line.
- **Fault checks:** keeping a gone core in line gave "the gone core is still in line"; taking the line from the back gave "the first in line did not join".
- **Not covered yet:** a waiting core aboard an unloaded ship keeping its place (it needs a real Sable ship, so the Aeronautics suite), and a waiting fourth core in the `StationGameTests` core-in-station test to prove the 2-second wait covers a real assembly and set-down.

## Debug: `core list <player>` shows a player's Backup Core list
- **Done:** the reviewer agent's idea, taken as a default at the start of the 2026-11-06 7-hour stretch ("built as its own small PR after the Backup Core fix") and landed on the owner's word of the same day. `/void_reclaimer core list <player>` prints the list as the server keeps it: each listed core (name, position, dimension, charges and id, the selected one marked), the waiting line in order, and, when one is pending, the ticks until waiting cores are next offered a free slot (`BackupCores.ticksToAdmit`). The waiting line is server-only, so this is the one place it can be seen. Listed in `docs/debug-commands.md`.
- **Test:** `BackupCoreGameTests.aFourthCoreWaitsAndJoinsWhenASlotFrees` runs the command once the fourth core waits and reads its lines: three listed cores, and "Spare" first in line.

## Docs: the end of the 2026-11-06 briefing stretch
- **The owner's word of 2026-11-06, after the stretch's report: "Go ahead and land everything, and then solo for 45 mins".** Read as: land the branches that waited for a client check (`helm-qe-drain`, `held-body-drawn`, `replicator-unreadable-mark`) without one, and the unbuilt `core list` command. All four landed (65381ebe, 8663ba00, 1dc3af38, d96e473d), then the reviewer agent's waiting-line test (251ea377). `client-check-combined` (a local merge in `reclaimer-w3` for trying the three together) is no longer needed.
- `replicator-unreadable-mark` had never committed its generated lang line (`replicator.void_reclaimer.unreadable`): `verify.sh` caught it ("runData changed src/generated") and it landed with the line.

## Known issues
- **Three fixes landed without a look in the game client,** by the owner's word: rolling at the Helm with Q/E no longer drops the held item or opens the inventory (`helm-qe-drain`); a held player or shell is drawn in its ship's frame (`held-body-drawn`); the Replicator's queue marks an unreadable job with a red "?" (`replicator-unreadable-mark`, `/void_reclaimer replicator unreadable <player>` queues one). Each still wants a client check (the `client-test` skill); a wrong one gets a follow-up PR.

## Fix: a held player or shell was not drawn in its ship's frame
- **Found** going over the repository (the owner's ask of 2026-11-06). `HeldClient` moves a body held on a ship to its place as the ship is drawn, in `RenderLivingEvent.Pre`/`Post`. Our bodies are drawn by `BodyRenderer`, which no such event surrounds: a player's render is cancelled in `RenderPlayerEvent.Pre` (`BodyRenderEvents`) before the living event, and a shell's `BodyHostRenderer` is not a living renderer. So a held player or shell was drawn at its own position, a tick behind the ship and unturned.
- **Fix:** `HeldClient.push(entity, partial, pose)`, the move itself, is called around `BodyRenderer.render` in both places (popped in a `finally`); the living events still do it for other entities.
- **Client check:** not run (the `client-test` skill: a body held on a turning deck, drawn on it). Landed without one on the owner's word of 2026-11-06 ("land everything").

## Fix: rolling at the Helm dropped the held item or opened the inventory
- **Found** going over the repository (the owner's ask of 2026-11-06). Q and E roll at the Helm, and are also vanilla's drop and inventory keys, so rolling dropped what the pilot held or opened the inventory. The owner's answer of 2026-11-06: Q/E keep rolling; drain the vanilla clicks while piloting.
- **Fix:** `ClientPilotController.onClientTick` (`ClientTickEvent.Pre`, before vanilla reads its keys): while piloting with no screen open, the clicks of `keyDrop` and `keyInventory` are drained when they share a key with a roll key. A player who moved roll elsewhere keeps Q and E as they were.
- **Client check:** not run. Landed without one on the owner's word of 2026-11-06 ("land everything").

## The Replicator's queue marks a job that can't be read back
- **Why:** the owner's design call of 2026-11-06, "mark unreadable Replicator jobs in the queue". The server gives such a job back when it reaches the front (`docs/progress/replicator-unreadable-refund.md`); until then it sat in the queue as an empty slot with a progress bar.
- **Done:** a red "?" in its slot and "Unreadable: given back" where its bar would be (`ReplicatorScreen`, lang `replicator.void_reclaimer.unreadable`).
- **Debug:** `/void_reclaimer replicator unreadable <player>` queues such a job (taking nothing) behind what is queued, to see the mark and the give-back (`docs/debug-commands.md`).
- **Client check:** not run. Landed without one on the owner's word of 2026-11-06 ("land everything").

## Fix: a Body Blueprint says which parts the body refused
- The mod review (2026-11-06) found that applying a Body Blueprint ignored each install's answer (`Blueprints.install` dropped the `BodyRules.Check`): a part in the pack that the body refused, such as a section above the core's tier, was neither fitted nor reported, and chat still said "Blueprint built: nothing missing." Only the last refusal flashed on the action bar. The review's other half, that the core went last, was already fixed: the core goes first.
- `Blueprints.build(player, blueprint)` returns a `Built` record, `missing` and `refused`, each part with how many. Chat says built only when both are empty; otherwise it lists the missing parts and, on a line of its own, the refused ones (new lang key `message.void_reclaimer.blueprint.refused`). `Blueprints.apply` still returns the missing parts for its callers.
- GameTest `SectionCareGameTests.aBlueprintSaysWhatTheBodyRefused`: a design whose rotor arm socket names a thruster leaves the thruster in the pack, reports it refused and nothing missing, and the saved design still builds after. Fault-checked: an install's refusal ignored again fails the test.

## Fix: the ship push tests read the ship history at every watch
- `ShipEventGameTests.aBouncingPushIntoAWallGainsNoSpeed` failed once in a verify (2026-11-06): "the pushed deck's top reached 214.01", with the plate at 224. The pushed deck's own sweep trace shows it did reach the plate (tick 11480.1, "met the world 0.36 through, goes 0.362 of its step", from 222.2). The test was wrong, not the sweep.
- The cause: `ShipSpeedLimitGameTests.pushIntoPlate` read the ship history (`ShipHistory`, which keeps `KEPT` = 40 ticks) once, when its 20 watches ended. Under load the 20 watches took about 42 game ticks (the ram's trace ran to tick 11521, the push was at 11479), so the peak right after the push had dropped out of the history, and the highest left was on the way back down. The 10.0 case of the same run read 219.00 for the same reason and passed only by its margin.
- Now `highestTop` and `furthestInATick` are folded in at every watch of either deck (a `watch` overload with an `each` step), so a sample is read well inside its 40 ticks. This covers all six `pushIntoPlate` tests (`aShipPushingAnotherIntoAWallStopsWithIt`, `aHeavyShipPushingALightOneIntoAWallStopsWithIt`, `aPushThatRunsOutOfPassesIsHeldInPlace`, `anArmouredRamPushingIntoAWallStillStops`, and the two bouncing ones), which share the helper. The "furthest in a tick" check had the same blind spot: a too-fast step early in the push could also drop out before it was read.

## Fix: breaking a docked Docking Clamp lets its ship go
- The full mod review (2026-11-06) found that `DockingClampBlock` had no `onRemove`: a clamp broken while it held a ship, by hand or by a crash (the clamp isn't crash-proof), took its list of the visitor's blocks with it, and the visitor stayed fused into the station for good, with nothing left to let it go.
- `DockingClampBlock.onRemove` (not when moved by a piston or swapped for its own block) calls `DockingClampBlockEntity.releaseAsItGoes`, which lets the ship go on the next server tick (a `TickTask`), so no ship is made in the middle of whatever broke the clamp. The release itself is the same as `release()`, now a static method both share: the visitor gets its name and data back and its pilot keeps the chair.
- Test (aero suite): `StationGameTests.breakingAClampLetsItsShipGo`: dock a named ship, break the clamp, and the ship is its own again by its name. Fault check: with `DockingClampBlock.onRemove` not calling `releaseAsItGoes`, it fails with "breaking the clamp left its ship part of the station". `aPilotStaysInTheChair` still passes on the shared release.

## Docs: the area design docs match the code again (review step 5, part 2)
- The full mod review (2026-11-06) found the area docs behind the code. Each line below was checked against the code before it was rewritten.
- `docs/design/world-and-dust.md`: respawn names the "Restore at" cards and the wreck; charge is sunlight times the body's solar rate, raised by a Solar Core with each Dyson tier, with no batteries or chargers yet; top speed comes from the body and the Afterburner, with RCS Jets for side braking; the Dust Sensor works only in a sensor slot.
- `docs/design/plans.md`: "Danger" and "Remote control" no longer say nothing is built; signal math is used by `link/Signal`.
- `docs/design/replicator-and-tools.md`: milestones are the `void_reclaimer:milestone` datapack registry, not an enum; nothing drops at death, the body stays as a wreck.
- `docs/design/body.md`: the Ship and Shuttle open at Starship, the Titan at Dyson tier 3.
- `docs/design/machines-and-materials.md`: the phase sections are marked with what came later: the Launch Complex replaced the Mass Driver (its three blocks have no recipe), power beams are drawn, veins exist, the Data Monolith, the Cloud Collector and the Starship milestone are built; pointers to the Launch Complex and Cargo Railgun sections.
- `docs/design/earth.md`: a ship can cross the portal whole (`earth/ShipPortalTravel`).
- `docs/design/ships-and-stations.md`: a "Done, Station Anchor A1" entry; "To come" names A2, the hold, only.
- `docs/progression.md`: the Fabricator's screen, recipes and grid are in (storage links and auto-crafting next); the Objectives panel is done.
- `replicator/Milestones`: Diversified's javadoc says what it opens (Solar Core, Electrolyzer, Spinner, Cloud Siphon), not the Backup Core.
- `docs/progress/ship-event-guards.md`: the fault "the guard catches nothing", re-run alone, crashed the test server inside the physics step, so it is caught.
- `extension-points.md`, `structure.md`, `toolchain.md` and the skills are a third PR.

## Docs: CLAUDE.md and HANDOFF.md match the code again (review step 5, part 1)
- The full mod review (2026-11-06) found `CLAUDE.md` and `HANDOFF.md` behind the code.
- `CLAUDE.md`: the dependency list adds the required Create Crafts & Additions, Create Propulsion, TFMG and two small Create addons, and the optional CC: Tweaked and Jade, and points to the generated `neoforge.mods.toml` as the true list; `PROGRESS.md` is 670 KB and has several "Known issues" sections; core design 5 names the five size classes (Drone, Mech, Ship, Shuttle, Titan); core design 8 says Terraforming Spires restore Earth one 256-block sector at a time, one Spire per sector (the owner's answer of 2026-11-06).
- `HANDOFF.md`, "Where things stand": the ship layer as landed (parts 5b to 7 and the fixes since), Station Anchor A1 as landed, and the review's progress and what is left; the Anchor's power answers move into "Next" with A2. "Small PRs" no longer says "never stacked", which contradicted "Stacks of branches": a branch is stacked only when it needs one that hasn't landed.
- The area docs' sync is a second PR.

## Docs: extension points, structure, toolchain and the skills match the code (review step 5, part 3)
- The full mod review (2026-11-06) found these behind the code; each item was checked against it.
- `docs/design/extension-points.md`: rows for the `void_reclaimer:terraform_profile` registry (only `restored` is read), the 8 unlisted data components (`condition`, `nanite_range`, `shell_body`, `artifact`, `schematic`, `relic_kind`, `helper_links`, `helper_battery`), `#void_reclaimer:hull_plating` and the 18 generated `hull/<grade>` tags that set Sable's mass by grade; the Dyson payload tags are launched by the Launch Complex now. "Fixed sets" lists the 12 client and debug enums (`BoneProbe.Kind`, `BodyLook.Pose`, `ReplicatorScreen.Start`, `PhotoDebug.Paint`/`.Time`, `GateTimer.Kind`, `TestScenes.Scene`, `HeavyShips.Case`, `Wing`, `BlockCategories.Gallery`, `Pedestals.Kind`, `EarthGround.Layer`), and `HoloDisplay.Mode` carries the owner's answer (a registry with a client renderer hook, not built yet).
- `docs/design/structure.md`: `ClientConfig`, the `api` subpackages, `dyson/`, `launch/`, `client/camera`, `client/sound`, `client/ponder`, `client/debug`, `client/render/body` and `holo`, `compat/jade`.
- `docs/toolchain.md`: a CC: Tweaked 1.120.2 row.
- `gametest` skill: the server's default heap is 8G (`build.gradle`), not 6G.
- `client-test` skill: screen coordinates are read with `quick.sh gui` (or F6), since the Replicator's remembered numbers predate its tab strip. The review also named an "F8 note"; F8 still opens photo mode (`ModKeyMappings.PHOTO_MODE`) and G its debug layer, so that line is left as it was.

## Tooling: ExtensionPointsListedTest
- The full mod review (2026-11-06) found a registry, eight data components and twelve enums missing from `docs/design/extension-points.md`; `docs-sync-infra` listed them. This unit test keeps it so, reading the source as `DebugCommandsListedTest` does:
  - every registry key in `api/VoidReclaimerRegistries` (21), every data component in `registry/ModDataComponents` (14) and every event in `api/event` (38) appears in the doc as a whole word;
  - every `enum` in `src/main/java` (51) is under "Fixed sets", by its name, its file's class (`Archives.State`) or as `.Action` after a sibling from the same file. A new one must become a registry or be listed with why it is fixed (rule 2).
- `build.gradle` declares `docs/design/extension-points.md` a test input, so a change to it alone runs the test again.
- Fault checks (`tools/fault.py`, unit): an enum, a registry, a data component and an event each renamed in the doc: all 4 caught, each naming the missing one.

## Tooling: a `tools/fault.py` fault never outlives the run
- The full mod review (2026-11-06) found that `fault.py` put the code back only in a `finally`, which a SIGKILL skips, and that a Bash timeout's signal killed it without one; `tools/ship.sh` runs `git add -A`, so a fault left in would have been committed.
- Now the files go into `.fault-backup.json` (ignored by git) before the fault goes in. A SIGTERM, SIGINT or SIGHUP puts them back, stops the run it started (its whole process group, so Gradle under `tools/gametest.sh` too) and exits 128 + the signal. After a SIGKILL, `tools/fault.py --restore` puts them back; it leaves alone a file changed since the fault went in, and keeps the backup for it. A second fault refuses to go in over a backup.
- `tools/ship.sh` and `tools/verify.sh` refuse to run while the backup is there.
- Tests: `tools/test_fault.py` (the backup, `--restore`, a changed file left alone, a SIGTERM mid-run with the code put back and the run under a shell stopped) and a case in `tools/test_ship.sh`. Each was seen to fail with its feature broken: no SIGTERM handler, a kill of the shell alone instead of its group, no refusal in `ship.sh`.
- HANDOFF's test rule now names `fault.py` instead of "back the file up, break, restore".

## Fix: a held body faces where its player looks, and previews stay posed
- The client check of `held-body-drawn` (landed earlier on 2026-11-06 without one), on the `scene ship` ship turned to heading 051 with `debug holdbodies on` and `debug hold @s`:
  - **Third person:** the held body was drawn turned by the ship's yaw. `Holds.drawnTurn` took the ship's whole orientation and the renderer then turned the body to the player's own yaw, which is the world's. It now takes only the tilt, the least turn from the world's up to the frame's (`HoldRule.drawnTilt`, unit tested in `HoldRuleTest`). After the fix, held and let-go shots face the same way, and the pigs of `scene frames` still stand on the 45° deck.
  - **The inventory and Body tab previews** were drawn turned too: `HeldClient.push` ran inside them. It does nothing while a screen poses the body now (`BodyRenderer.posed()`).
  - **Another mod cancelling a render:** `HeldClient.beforeRender` runs at `LOWEST` priority and so never for a cancelled render, which has no `Post` to pop the pose it pushed.
- `helm-qe-drain` (also landed without a check) checked out: at the Helm with 16 stone in hand, Q and E dropped nothing and opened no screen.

## Known issues
- **The `scene ship` ship cannot roll.** Holding E at its Helm asks for roll 1.00 (`debug helm`), but its roll authority is 0 and it does not spin, while the pilot HUD lists RR and RL. Either the scene's thrusters sit where they give no roll torque, or the authority misses it. Not looked into yet.

## Fix: the Fabricator keeps the items it can't read (review step 6b, part 2)
- Extensibility rule 9: a Fabricator job's paid item or result from a mod that has gone was dropped at load (`ModCodecs.eachOnItsOwn`), and so was a whole job that couldn't be read; an output slot's item was dropped by `ItemStackHandler`. Now all of them are kept as saved and written back.
- `fabricator/FabricatorJob` gains `unreadResults` and `unreadPaid` (raw tags, through `ModCodecs.keepingUnread`), and `unreadDelivers()`, the unreadable half of `delivers()`: a job that can't make anything readable gives back what it took, readable or not. A 7-argument constructor keeps new jobs as before.
- `FabricatorBlockEntity` keeps `unreadJobs` (written back after the rest of `jobs`) and `unreadOutput`, saved as `unread_output`: the output's own unreadable stacks (read from its saved `Items`, which `ItemStackHandler` skips), and what a cancel (a body's, `Fabricator.cancel`, or a computer's, `cancelIntoOutput`) or a finish hands on. One that can be read again goes back into the output on a server tick when there is room (`bringBackReadable`, after a load and whenever the output changes), or waits. Sable's `clearContent` empties them with the rest, after the copy.
- A broken Fabricator can't drop them as items: it logs how many it loses (`unreadHeld()`).
- Test: `FabricatorGameTests.aGoneModsItemsWaitInTheFabricator`: the parse, the write-back of jobs and a whole unreadable job, the output's unreadable stack, a kept item coming back on the next tick and not in the load, a vanilla item with a gone component kept whole (in the output and in `unread_output`, not read stripped), the client's update tag carrying nothing unread, both cancels, work ticks and a finish.
- Fault checks (`tools/fault.py`), all 8 caught, each by its own assertion but the last: a job's unread paid items dropped at read; the hand-on dropped from a body's cancel, a computer's cancel and a finish; whole unreadable jobs not written back; the output's own unreadable stacks not read; a kept item that can be read again never coming back; `advanced` dropping a job's unread lists (caught by the finish check).
- Not tested: `clearContent` emptying the lists (Sable's copy; the old block goes anyway, so it only stops a false break warning), and the break warning.

## Review fixes (reviewer agent, 2026-11-06)
- **One rule for "can't be read": strict.** `keepingUnread` was strict while the output scan and the `unread_output` comeback used the lenient `ItemStack.parse`, so an item with only a gone *component* was read stripped of it and the component lost for good. Now every read is whole or not at all (`readWhole`, `ItemStack.CODEC` without partial results), and an output stack kept raw is also taken out of its slot, where `ItemStackHandler` had read it stripped, so it isn't counted twice. The Replicator (`keep-unread-jobs`) was strict already. One consequence, as before for an unknown id: a job whose only result has a gone component gives back what it took.
- **The comeback is server-only, and retried.** It ran in `loadAdditional`, which the client runs at every update (ghost stacks in the client's output and goggles), and once only, so an entry that found the output full stayed raw until the next load. Now a flag set at load and on every output change makes the server's next tick look again.
- **The client is sent nothing unread** (`getUpdateTag` drops `unread_output`, and sends the jobs through `withoutUnread()`, without unread jobs), so it no longer logs a warning per entry at every update.

## Known issues
- (Low, from the review) a readable output entry with a bad or duplicate `Slot` is lost; a whole unread job that comes back can overflow the queue (unreachable today); a whole unread job's dust and readable paid items are never owed on a break (older); `advanced()` copies the unread lists every tick (cheap while they're empty, which is almost always).

## Ideas for the owner (from the review)
- A `fabricator unreadable <pos> [id|component]` debug command like `replicator unreadable`; `link census` counting Fabricators' unread entries; the strict rule for "can't be read" stated beside extensibility rule 9 in `CLAUDE.md`.

## Fix: a body keeps the parts it can't read
- The full mod review (2026-11-06) found that a body's saved part from a mod that has gone was dropped on load: a section's or module's item read leniently as empty, so the socket emptied and the part was gone for good at the next save, and an item waiting to be handed back that failed lost the whole waiting list. Extensibility rule 9 says unknown ids are kept, not dropped.
- `ModCodecs.keepingUnread(entry, what)`: a list read entry by entry, where an entry that can't be read is kept as its saved tag (`ModCodecs.Kept`) and written back after the rest. The log says "cannot be read and is kept as saved".
- `BodyData` keeps them in `Unread` (sections, modules, pending), which every `withX`, `BodyRules` and `BodySplit` pass on (`join` takes both halves'). A section's and module's item is now strict, so a bad item keeps its whole entry. `STREAM_CODEC` doesn't carry them: the client never saves.
- When the mod comes back, a part whose place another part took meanwhile is handed back (pending), never written over: `decode` keeps the first entry for a socket or mount and hands back the rest.
- Tests: `KeepingUnreadTest` (unit, JSON and NBT) and the GameTest `BodyGameTests.aGoneModsPartsAreKeptAsSaved`: a gone section on a filled socket, a gone thruster on a free mount and a gone item waiting are kept, written back exactly as saved, kept through a change of tool, `normalize` and `join`; with the mod back, the thruster returns to its mount and the other two are handed back.
- Fault checks (`tools/fault.py`): a section's item lenient again, a returning part written over its socket, and unread entries not written back each fail the tests.
- Review fixes (reviewer agent, 2026-11-06): **a wreck keeps them.** `Wrecks.make` put only the read parts into a wreck's loot, so a dead shell's or main body's gone parts were lost when the wreck was emptied. Now each kept section's and module's item and each kept waiting item go into the loot as saved (salvage already leaves what it can't read), and the wreck's look-only body lets them go (`BodyData.withUnread`), so they are never two once the mod is back. GameTest `LinkWreckGameTests.aWreckKeepsAGoneModsParts`.
- The body test now also checks handing out what waits (`withPending(List.of())`, every tick a player has something waiting), fitting a core again (`BodyRules.installSection`'s core path), `BodySplit.split` (the body the player stays in keeps them, the half that leaves gets none) and a link's `BodySnapshot` save and load. Fault checks, each caught with its own message: the wreck taking none of them, the wreck's body keeping them too, `withPending` dropping them, the split's half taking them, the split's rest dropping them, and the core path of `installSection` dropping them. The snapshot check shares the codec already faulted above, so it has no fault of its own.

## Fix: the Replicator keeps the items it can't read (review step 6b, part 1)
- Extensibility rule 9: a Replicator job's paid item or result from a mod that has gone was dropped at load (`ModCodecs.eachOnItsOwn`), and so was a whole job that couldn't be read and an output item. Now all of them are kept as saved and written back, through `ModCodecs.keepingUnread`.
- `replicator/ReplicatorJob` gains `unreadResults` and `unreadItems` (raw tags), written back after the rest; a 7-argument constructor keeps new jobs and the client's copy as before.
- `replicator/ReplicatorData` gains `unreadJobs` (whole jobs that can't be read) and `unreadItems` (the output's unread list), saved after the rest of `jobs` and `buffer`, never synced (the client never saves); every wither carries them; `withUnreadItems` appends.
- `ReplicatorLogic`: a cancel sends the job's unread items to the output's unread list; a finish (on the tick it's done, or later once there's room) sends its unread results there, and its unread paid items are used up, as the readable ones are; a body gone sends the ended jobs' unread items there, in the same save as the jobs' end. A job whose results are all unreadable stays cancellable for its refund, as before (`anUnreadableJobGivesBackWhatItTook`).
- Test: `ReplicatorGameTests.aGoneModsItemsWaitInTheReplicator`: the parse, the exact re-encode, the withers, a tick of work, a cancel, both finish paths, `loseBody` and a save round trip.
- Fault checks (`tools/fault.py`), all 7 caught, each by its own assertion: the job's unread items dropped at read; `withUnreadItems` dropped from the cancel, from each finish path and from `loseBody`; `withBuffer` passing `List.of()`; `advanced` dropping a job's unread lists.
- Review fixes (reviewer agent, 2026-11-06): **a job that took only items that can't be read still took items** (`ReplicatorJob.tookItems`): only its body cancels it, and that body's loss ends it and gives its dust back (`ReplicatorLogic.Lost.ended`, which `Replicator.settle` now reads, as nothing goes into `items` then). **A job saved before multi-output recipes keeps a gone single `result`** (read as `Codec.either(ItemStack, CompoundTag)`). The test now runs every wither. Faults: `canCancel` and `loseBody` looking only at readable items, the old result dropped, and `withItemMade` dropping the lists: all 4 caught, each by its own assertion.
- The design doc (`replicator-and-tools.md`) says unreadable job items are the one way items travel between bodies (the shared output list).
- **One rule for "can't be read": strict.** Every read here goes through `keepingUnread` (and the legacy `result` through `Codec.either` with a raw tag), so an item whose one component's mod has gone is kept whole as saved, never read stripped of the component (the old `eachOnItsOwn` read such an item stripped, and lost the component for good). The Fabricator's own reads were lenient; part 2 makes them strict too.
- The Fabricator is part 2 (`keep-unread-fabricator`).

## Known issues
- **A kept job that comes back can overflow the queue** (the reviewer's finding, client-only): kept jobs don't count towards the 5, so with 5 queued and one kept, the mod's return gives 6, and `ReplicatorScreen` draws the sixth row below the queue panel until a job ends. Needs a client check; the buffer already shows a "hidden" count, the queue could do the same.
- **(Older) `Links.wake` stores the Replicator data from before the shell's arrival** (`Links.java:508` then `:536`): a dimension change in between (`noteDimension`) is written over, so a set-foot milestone waits for the next login. The kept lists aren't touched. Fix: `settle` applies only the job removal to the current data.

## Tooling: tools/land.sh moves the local main forward
- `tools/land.sh` moved the primary checkout to the new `main` but left the local `main` branch where it was: by 2026-11-06 it was 513 commits behind, a trap for anyone who branches from `main` instead of `origin/main`. Now, after the merge and the move, it runs `git branch -f main origin/main` when the local `main` is an ancestor of the forge's. It leaves it, with a note, when it has commits the forge lacks or a worktree has it checked out (git refuses that). Neither changes the exit status.
- `tools/test_land.sh` checks the local `main` equals the forge's after a land; with the move taken out, it fails ("FAIL the local main moved forward to the new main").
- `docs/debug-commands.md`'s row for `tools/land.sh` says so.

## Fix: a ship turned back at the portal leaves Earth's way home alone
- The mod review (2026-11-06) found that a ship crossing to Earth wrote Earth's way home (`PortalLinks.exit`, where the next crossing back comes out) before its last checks: a ship then turned back with something docked, or with its landing blocked, still moved everyone's way home to its portal. `ShipPortalTravel` now holds the new exit and writes it only once the ship is sure to cross, just before it is taken apart.
- Earth's gate (`PortalTravel.ensureGate`) is still made before those checks, since the landing check needs it. It is the same gate a walker would make, so a ship turned back leaves only that.
- GameTest: `ShipPortalGameTests.aShipWithSomethingDockedStaysBehind` (Aeronautics suite) now also checks that Earth's exit isn't at its frame afterwards. Fault-checked: writing the exit before the checks again fails it.

## Tooling: the recipe page lists Dyson Tier 2, and the solver counts only rotation that works in space
- The full mod review (2026-11-06) found that `tools/progression.py`'s ORDER had no `dyson_tier_2`, and its loop skipped any milestone ORDER didn't list, so the five recipes it opens (Portal Frame, Portal Igniter, Cargo Railgun, Railgun Catcher, Solar Core Mk III, the only way to the endgame) were missing from `docs/recipes.md` and the Progression Map. ORDER now has it after Starship, and the tool fails (`--check` too, so `tools/verify.sh`) on a recipe whose milestone ORDER doesn't list. Seen to fail with `dyson_tier_2` taken out again.
- `tools/reachability.py` counted a Hand Crank, water wheels, a windmill, a Steam Engine and an Electric Motor as rotation once their items could be made, so it said every scenario reached Starship while `docs/progression.md` ("Where survival stops: At Expansion", the owner's truth) said none did. Now a steam engine turns only with a fluid tank, water and a block from Create's `passive_boiler_heaters` (our Heater isn't one, and a Blaze Burner needs a blaze), and none of the others count: no hand stays on a crank, space has no flowing water or wind, and the only Forge Energy, an alternator, needs rotation first. Every scenario now stops before Starship, as the owner's table says.
- A new scenario, "Owner's plan and the sunlight block's rotation", shows that rotation alone opens all four Starship items and all three late items.
- `docs/progression.md` (the solver's 2026-11-04 counts, corrected) and `docs/design/plans.md` (no longer says the two disagree) are updated. The Progression Map page was not rebuilt.

## Fix: the Replicator queue's text stays inside the panel
- The client check of `replicator-unreadable-mark` (landed earlier on 2026-11-06 without one) found its "Unreadable: given back" label running past the cancel "x" and out of the queue panel. It now wraps onto two lines inside the row (`ReplicatorScreen.renderQueue`).
- The same check found the "drag to reorder" hint, drawn beside "Queue 3/5", running out of the panel too. It is drawn under the last job now; five jobs still leave its line above "Output".
- Checked in the headless client: two Salvage Tool jobs and an unreadable one, then a full queue of five.

## Tooling: RestartListedTest
- A GameTest that spans a restart (`<name>BeforeRestart` and `<name>AfterRestart`) is skipped by every normal run (`GameTestFilter`), so one left off `.github/workflows/build.yml` would never run, not even in `tools/ci-local.sh`, which reads its list from there. The new unit test `RestartListedTest` reads the source and the workflow: every restart test is in the `restart:` matrix or on a `tools/restart-test.sh aero` step, every listed name has a test, and every test has both halves. A fourth check fails if the workflow's layout changes so the reader finds nothing. Today all 25 agree.
- `build.gradle` declares the workflow a test input, so a change to it alone runs the test again.
- The `gametest` skill listed the restart tests CI runs by hand and had already missed `aRelayListOutlivesARestart`; it now points at the workflow and the test instead.

## Tooling: docs-only branches run the rule tests
- A docs-only branch skipped every check: `tools/verify.sh` built nothing when only `.md` files changed, and `tools/land.sh` landed docs and art unverified. But unit tests read docs: `ContextSizeTest` (the `CLAUDE.md` files, `HANDOFF.md`, the skills), `DebugCommandsListedTest`, `PonderCatalogTest` and `ExtensionPointsListedTest` (their lists). So a docs-only change could break `main`, and sessions ran `fastTest --rerun-tasks` by hand to avoid it.
- `tools/rule-files.txt` holds those files as one regex. `tools/verify.sh` runs `fastTest` for a docs-only branch that touches one, and `tools/land.sh` won't land such a branch until `tools/verify.sh` has passed on it. Other docs and art still land unchecked.
- `build.gradle` declares the instructions (`CLAUDE.md`, `HANDOFF.md`, `src/**/CLAUDE.md`) and `.claude/skills` as test inputs, so a change to one alone makes `fastTest` run again instead of being up to date.
- `tools/test_land.sh` checks that a skill or a `CLAUDE.md` change is refused unverified, and that main stays put; `HANDOFF.md` and `docs/debug-commands.md` say so.

## Fix: a ship's crash counts only a real stop
- The full mod review (2026-11-06) found that `ship/ShipCrash` took any big change of a ship's speed in one tick for a hit, and broke whatever its hull's blocks met along the change: a ship thrusting away from a pad it rested on, one braking hard short of a wall, or one slowed by thick dust beside an asteroid broke blocks.
- The owner's answer (2026-11-06), "real stop only": a hit counts only when the ship was closing on the block it met and its speed toward that block dropped to about zero or reversed. Slow real crashes still count.
- `CrashRules.stopSpeed(closingBefore, closingNow)` (pure, unit-tested): the speed lost against a block, or 0 unless the ship was closing on it and at most `STOP_SHARE` (a quarter) of that closing speed is left. A bounce counts as a dead stop.
- `ShipCrash` now goes by each hull block's own speed, spin counted (`v + ω × r` about the centre of mass), so a corner-first hit and a spinning ship's end count. It looks when the centre's change plus the spin's change across the ship's box passes `crash.safeSpeed`; then each hull block whose own speed changed past it sweeps along that change, and a block met counts only if `stopSpeed` along that change beats `crash.safeSpeed`. A block breaks by the smaller of that stop and the hull block's own speed lost, still capped by how fast the sweep saw it close, so two ships closing at 400 each break what their own 200 would, as before. `LAST` is cleared on server stop.
- Speeds are relative to the met block's ship when it is on one: each tick gathers every ship's speed first, so a light ship rammed by a heavy one is closing on it too, and the heavy one that barely slowed doesn't hide the hit.
- **Known limit, from the rule as stated:** any drop to a quarter or less in one tick that loses more than `crash.safeSpeed`, within 1.5 blocks of a hull block, counts as a hit: braking hard, or thrust that reverses the ship, right beside a wall. Only a contact test could tell them apart, and Sable's contacts are off limits (collider culling, and the hang).
- **Dust:** covered by a unit test only (130 to 124.8 in a tick, the thickest drag, is not a stop). A GameTest would need a reliably thick cloud; the GameTest cloud helper only promises a density over 0.3, where drag can't reach a change of 5 in a tick.
- Tests: `CrashRulesTest` (`aShipThatStopsOrBouncesOffABlockHitIt`, `aShipThatGoesOnTowardABlockOrNeverClosedHitNothing`) and five GameTests in `ShipCrashGameTests`: `aShipSpeedingAwayFromABlockBreaksNothing`, `aShipBrakingShortOfAWallBreaksNothing` (fails with its own message if a task skips a tick), `aSlowRealCrashStillBreaks`, `aSlowCrashOffTheCentreStillBreaks` (a deck yawed 10 degrees) and `aSpinningShipsEdgeStillBreaks` (180 degrees a second into a glass post).
- Fault checks (`tools/fault.py`): with the point speed ignoring spin, `aSpinningShipsEdgeStillBreaks` fails (0 of 3 glass); with the plain change of speed counted as the stop, `aShipSpeedingAwayFromABlockBreaksNothing` and `aShipBrakingShortOfAWallBreaksNothing` fail (9 of 13 glass each). `aSlowCrashOffTheCentreStillBreaks` still passes with spin ignored: at a 10 degree yaw the centre's own speed is enough, so it guards the off-centre hit, not the spin; the spinning test guards that.
- A reviewer read the first version and found spin and off-centre hits broke nothing, closing taken centre to centre, ship-on-ship hits breaking twice as much, a braking test a skipped tick could fool, and `LAST` outliving a server stop; all five are fixed as above.
- `ShipCrashEvent.getSpeed()` is now the hull block's own speed lost, capped by the stop and by how fast the sweep saw it close: about its old meaning for a hit, and an event now fires only for a real stop.

## Fix: an addon's handler that throws can't stop a ship's step
- The full mod review (2026-11-06) found that `ShipHitEvent` was the only ship-layer event guarded against a handler that throws. `ShipSpeedLimitEvent`, `ShipKeepMovingEvent` and `ShipRestedEvent` are posted in the middle of a physics step, so one broken addon's throw there stopped the step, and every ship's sweep, keep and limit with it. A `ShipKeepMovingEvent` handler could also give back a speed that isn't a number, which went straight into Sable.
- New package-private `ship/motion/ShipEvents.ask(event, afterwards)`: posts the event and returns null if a handler threw (`RuntimeException`, `LinkageError`, `StackOverflowError`), logging once for each event and place it was thrown. `ShipSweeper.ask` now uses it; `ShipSpeedLimit.limit` falls back to config `ships.speedLimit`; `ShipKeeper` gives the ship its own speeds back (a fresh, unposted event) and ignores a throw from `ShipRestedEvent`.
- `ShipKeepMovingEvent.setLinear`/`setAngular` throw `IllegalArgumentException` on null or a speed that isn't finite, so the guard takes over. `ShipSpeedLimitEvent.setLimit` already ignored NaN.
- Tests: `ShipSpeedLimitGameTests.anAddonThatThrowsLeavesTheConfigLimit` (a handler throws for `vr_test_limit_throws`: the limit is the config's and a ship sent 50 over it is cut back) and `ShipKeeperGameTests.anAddonsBadSpinIsRefused` (a handler gives `vr_test_bad_back` a NaN spin: it turns as a plain keep, finite).
- Fault checks (`tools/fault.py`): the limit falling back to 1 instead of the config fails `anAddonThatThrowsLeavesTheConfigLimit` ("has the limit 1.0, not the config's 200.0"); no default event after a throw, and the setter taking NaN, each fail `anAddonsBadSpinIsRefused` (turned 0.1 rad, a spin let rest). **The fault "the guard catches nothing" printed no result** Re-run on its own after the landing: with the guard catching no `RuntimeException`, the test server crashed ("Sable ticking physics", `IllegalStateException: a broken addon's speed limit (test)` from `ShipSpeedLimit.limit` inside `ShipLayer.afterPhysicsStep`), so no test result was printed. The fault is caught, as a crash, which is the very bug the guard fixes.
- Docs: the keeper's bullets in `docs/design/ships-and-stations.md`, and the three event rows in `docs/design/extension-points.md`.

## Fix: a Cloud Siphon aboard a ship samples where the ship is
- The full mod review (2026-11-06) found `CloudSiphonBlockEntity.sample` reading the dust at its block position. Aboard a ship that is the ship's plot, far from every cloud, so a siphon on a ship flown into a dense cloud found no dust and made nothing. It now samples at `Ships.worldCentre`, where the block is in the world (and nothing in a plot with no ship).
- Test: `CloudSiphonGameTests.aSiphonAboardAShipSamplesWhereTheShipIs` assembles a deck with a siphon on it, 8 above and 12 beside a dense cloud's heart, turns it 400 ticks at 64 RPM, and needs the cloud's density and raw items.
- `docs/design/world-and-dust.md` says where it samples.

## Fix: a station out of sight stays on the station list
- The mod review (2026-11-06, "stations vanish") found that a station dropped off the level's `StationList`, and so off the HUD, as soon as its chunk unloaded: hearts register only while loaded (`Stations.track` from `onLoad`), and an unloading chunk calls `setRemoved` on its block entities, so the next refresh left the station out. Markers only ever showed stations within view distance.
- `Stations.refresh(level)` now keeps a station listed before whose heart isn't loaded, as it was last seen, while the chunk at its position is unloaded (`Stations.loaded(level, position)`, `ServerLevel.hasChunk`). Once that chunk is loaded again with no heart of its id (broken, its ship gone, or never there), the next refresh drops it. A heart that moves (assembled into a station, set down) keeps its id and claims its entry at once.
- The level's `stations` attachment is now saved with the level (`.serialize(StationList.CODEC)`), so markers outlive a restart. The codec already read lists without the newer fields.
- A Helper Drone looking for somewhere to charge passes over a station out of sight (`StationList.nearest(from, range, which)`): it could not reach it, and would stop at the edge of the loaded area.
- The Replicator's station speed, a drone's charge from a nearby station and the Uplink Seat share still read every listed station. Their ranges (8, 32 and 8 blocks by default) keep a player or drone in range of an out-of-sight station only at the very edge of the loaded area.
- GameTest `StationCoreGameTests.aStationOutOfSightStaysListed`: a listed station at a never-loaded spot (9,000,000) stays through a refresh, and one listed in a loaded chunk with no heart goes; `nearest` with the drone's filter skips the one out of sight. The existing `aPlacedCoreIsListed` still sees a broken core go. Fault-checked: not carrying stations out of sight, carrying them in a loaded chunk too, and `nearest` ignoring its filter each fail the test.

## Known issues
- A station on a ship that drifts into unloaded chunks is listed where the last refresh (up to a second before it unloaded) saw it. If that spot's chunk is still loaded, the station drops off the list until its ship loads again.
- The drone's filter in `HelperDrone.nearestHome` has no test of its own; the test checks the `nearest` filter it uses.

## Fix: villagers build round what a player puts down
- The full mod review (2026-11-06) found that a Monolith's houses were set over whatever stood there (`VillageBuilder`, any block that wasn't the house's own), and only other houses kept a site taken: a player's chests, machines or a Shield pylon's stone in a house's way were replaced, and since a house that has lost a block goes back to being built, again every time.
- Villagers now set a block only where the spot is empty (replaceable) or holds Earth's own ground, the new block tag `#void_reclaimer:village_clears` (`#minecraft:dirt`, `#minecraft:base_stone_overworld`, `#minecraft:sand`, gravel, Ashen Slag), and never over a block entity (`VillageBuilder.clears`).
- A new house goes only to a site where every block it sets may go (`roomFor`); otherwise the next site. A block a player puts in a standing house isn't damage (`damaged` counts only spots villagers could set again), and a house being mended builds round it.
- Tests: `MonolithGameTests.villagersBuildRoundWhatAPlayerPutDown` (a chest where the first house's floor would go, one put into a finished house's wall, and a real hole beside it that is mended) and `aDatapackSaysWhatVillagersDig` (the GameTest pack adds hay bales to the tag). Fault checks: a new house going anywhere, a player's block counted as damage, mending over anything, and the tag not read each fail them. All 21 Monolith GameTests pass.

## Fix: two villages near each other count only their own villagers
- The mod review (2026-11-06) found that a Data Monolith counted every survivor within 96 blocks (`Villagers.around`), whoever called them. Two Monoliths across a sector line could see each other's villagers: the second's count was already full, so nobody came to it, and the first never replaced one who died while the other's stood in for them.
- A villager a Monolith calls now carries a second tag with its Monolith's spot, `void_reclaimer.survivor_of.X.Y.Z` (`Villagers.ownerTag`; dots, so `/tag` takes it), and `Villagers.around` counts only its own (`Villagers.belongsTo`). A survivor from before this has no such tag and counts for every Monolith within reach, as before.
- GameTests: the new `MonolithGameTests.twoVillagesNearEachOtherCountOnlyTheirOwn` (two Monolith spots 40 blocks apart, a survivor of each and one from before, in deep space: the count goes by the spot, not the block), and `aVillagerComesToEachHouseAndAnotherForOneWhoDies` now checks that an arrival carries its Monolith's tag. All 23 Monolith tests pass. Fault-checked: counting every survivor, counting none from before the tag, and an arrival left untagged each fail a test.

## Known issues
- A survivor from before the tag still counts for every Monolith within reach until it dies, so an old save with two villages near each other keeps the old miscount for those villagers.
- A Monolith broken and built again somewhere else leaves its survivors tagged with the old spot: they count for no Monolith and stay as plain wanderers, and the new Monolith calls new ones. One built again on the same spot keeps them.

## Death screen: a ship's core shows its real distance (2026-11-06)
- Review bug: the "Restore at" card of a Backup Core aboard a ship or station measured the distance to the core's plot position, far from where the ship is. `client/screen/DeathScreenCores` now measures to `Ships.worldCentre` (either side), and shows no distance when the client can't see that ship. A core in the plain world measures as before.
- Checked by build and `fastTest` only; not checked in the game client (dying with a core aboard a ship needs a ship scene). Known issue: a core on a ship beyond the client's view distance shows its pips without a distance.

## Helper miners load no chunk (2026-11-06)
- Review bug: a miner whose mine point lay in an unloaded chunk read the 17³ blocks round it on every scan (`HelperDrone.findRock`/`isRock`), which loaded, and in new space generated, that chunk every `helper.pause` ticks, against the `helper/` rule that a drone never loads a chunk. `isRock` now checks `level.isLoaded` first; such a miner finds no rock and waits, as with no rock in reach.
- Test: `HelperMiningGameTests.aMinerWithItsMinePointUnloadedLoadsNoChunk` (mine point at 90,600 / 48,000; the chunk stays unloaded for 40 ticks). Fault-checked: without the guard it fails.
- Known issue: a miner whose mine point is beyond the loaded chunks now waits until the player comes near. Before, it loaded the chunk, found rock and flew off, only to stop where entities stop ticking.

## Three items had no model (2026-11-06)
Found while checking UI 1.5b: the Replicator's Parts list showed the Filter Cartridge as purple and black checks.
- **Item models:** the Filter Cartridge, the Ion Shield Upgrade and the Shield Cell had textures but no item model, so they showed the missing-model checks everywhere (inventory, Replicator, JEI). `ModItemModelProvider` now makes a plain one for each.
- **Two stray textures:** `textures/block/asteroid_platinum #b8d4e8_ore.png` and `asteroid_quartz #f2eee6_ore.png`, left over from making the ore textures (1df3b137), are gone. Their names are not valid resource paths, so the game only logged "Invalid path in pack" for them and never used them; the real `asteroid_platinum_ore.png` and `asteroid_quartz_ore.png` stay.
- **`AssetFilesTest`** (unit, no game): every item texture has an item model, and every file under our assets has a name the game can load.

**Test checklist:** in the game, the three items show their pictures in the inventory and in the Replicator's lists (Parts holds the Filter Cartridge). The client log has no "Unable to load model: 'void_reclaimer:item/" and no "Invalid path in pack: void_reclaimer:" lines.

## UI 1.1: text names the bound keys (2026-11-06)
The first step of the UI plan (`docs/design/ui.md`, new in this PR, with the style guide and the owner's answers on the audit and plan pages). Every line that named a fixed key now names it as the player has it bound, so a rebind or an AZERTY keyboard reads right.
- **The boot log** (`log.void_reclaimer.awakening.text`): "press %s to open the replicator", filled by a keybind component that the built-in Awakening milestone gives in its `log_text` (`replicator/Milestones.builtin`). No new field: a milestone's texts were already components, so a datapack names a key the same way.
- **The Helm and Tether Anchor descriptions** in the Replicator: the recipes give their description with keybind arguments (`ModRecipeProvider.replicatorNamingKeys`): WASD, Space/Shift, roll, pitch, yaw and Free Look for the Helm; Tether Recall for the anchor.
- **The Helm's Ponder scene** passes the bound keys' names (`MachineScenes.boundKeys`; Ponder fills its text with `String.format`).
- **The falling warning** on the HUD names the jump key, in capitals.
- **The Photo Mode key** is called "Photo Mode"; its own fixed keys were already listed in `docs/debug-commands.md`.
- **`BoundKeysInTextTest`** fails any lang line naming a bare key (press/hold + a letter, WASD, Space/Shift, Q/E, Left Alt, arrow keys, middle mouse; "Shift-click" in a screen and "right-click"/"sneak-use" stay), any built-in recipe description or milestone text whose lang line has placeholders the data doesn't fill, and any keybind argument that names no key mapping.
- **Not changed:** the debug showcase's signs (`debug/showcase`) still say "WASD", "Q/E" and "Hold G": they are a builder's tool, not the player's text.

**Test checklist (client):**
1. A fresh survival world: R, Logs tab, "Log 0001: Boot" ends "press R to open the replicator". Rebind Open Replicator to P in Controls; the log says P.
2. Controls: the Photo Mode key reads "Photo Mode".
3. `/void_reclaimer milestone grant @s void_reclaimer:starship` and `... first_structure`: the Replicator's Helm row's description names W A S D, Space, Left Shift, Q/E, the arrows and Left Alt; the Tether Anchor's names G.
4. Ponder on a Helm (hold W over it in JEI or the inventory): the second text names WASD, Space/Left Shift and Q/E, the last Left Alt.
5. As a Mech, walk off a ledge: "FALLING: SPACE FOR THRUSTERS".

## UI 2.2d: camera comfort: the ship's roll, the orbit camera's mouse (2026-11-06)
The fourth part of step 2.2 of the UI plan, HUD and Comfort options (`docs/design/ui.md`, "Config").
- **A new `camera` section** in the client config.
- **`shipViewRoll`, on by default:** at a Helm the view rolls with the ship, as before. Off, the view stays upright and the ship banks around it, for players a rolling view makes uneasy. The view still follows the nose when the mouse steers.
- **`orbitSensitivity` (0.1 to 3, 1 by default) and `orbitInvertY` (off):** how fast the mouse swings the third-person orbit camera, and whether its up and down swap. The assembly view's drag keeps its own speed.
- **Test:** `OrbitStateTest.thePlayersSensitivityScalesTheTurnAndInvertSwapsUpAndDown`. With the invert dropped it fails ("up and down swap"). The roll's switch is one check in `ShipCamera`, an event handler no unit test reaches. Not seen in the client: the test scene's ship sits level, so the roll needs a banked ship.

## Known issues
- **Step 2.2 is not finished: HUD scale and opacity are left.** Neither is a small change, so neither was started unattended:
  - *Scale:* every layer lays itself out from the GUI's width and height (`HudSlots`, vanilla's `leftHeight` and `rightHeight`, the chat), so a scaled layer needs those sizes divided by its scale. The likely way: scale only the free-standing corner pieces (the dust meter, the pinned objective, the markers' labels) and leave the slots by the hotbar at the GUI scale, which vanilla's own pieces there share.
  - *Opacity:* ImmediatelyFast batches the HUD's draws (`docs/toolchain.md`), so a tint set around a layer may not reach what it drew. Each draw would take its colour through one helper that scales the alpha (vanilla's font keeps an alpha of 4 and up; sprites take a colour through `blitSprite`'s tinted form or the shader colour, to be checked with ImmediatelyFast on). About 19 layers to touch; one PR per few layers.

## UI 2.2a: every config option named (2026-11-06)
The first part of step 2.2 of the UI plan, HUD and Comfort options (`docs/design/ui.md`, "Config"). NeoForge's config screen showed every option of ours as a raw key, such as `void_reclaimer.configuration.specksDensity`, because none had a name in the lang file.
- **Names from the config itself:** `datagen/ConfigNames` walks the client and common config specs on `runData` and writes a name for every option and section (the common config has 266 options): a hand-written one for the client's options, else one made from the option's own name, split at its capitals and digits, with FE, RPM, HUD, RCS, X, Y and Z kept in capitals.
- **Tooltips:** an option's comment becomes its tooltip, with "%" kept as one and without the "Range:" line NeoForge adds to a ranged option's comment, because with a lang tooltip the screen draws the range itself. Options of one name in different sections share a key (the screen looks a name up without its section), so a shared key gets no tooltip and the screen shows each option's own comment.
- **Test:** `ConfigNamesTest` checks every name and tooltip `ConfigNames` makes is in `en_us.json` as made, so a new option or a changed comment without `runData` fails it, and checks how a name is made.
- **Fault:** with the "Range:" line kept, the lang file no longer matches and both tests fail. Not looked at in the client's config screen yet: the key it reads (`<modid>.configuration.<name>`) was read from NeoForge 21.1's `ConfigurationScreen`.

## UI 2.2b: hide any HUD layer by id (2026-11-06)
The second part of step 2.2 of the UI plan, HUD and Comfort options (`docs/design/ui.md`, "Hiding a layer").
- **The option:** `hud.hiddenLayers` in the client config, a list of GUI layer ids, empty by default. A bare name is ours (`dust_meter`), any other mod's or vanilla's is written in full (`minecraft:experience_bar`); a name that is no id is left out. Its comment lists our layers and what each draws.
- **How:** `client/hud/HiddenLayers` cancels NeoForge's `RenderGuiLayerEvent.Pre` for a listed layer, and reads the list again only when the config hands it a new one.
- **The slots stay right:** a hidden `right_of_hotbar` notes that it showed nothing, so the chat doesn't keep rising over it, and a hidden `top_centre` still notes the boss bars, so the pinned objective goes under those and not under the hidden stack.
- **Test:** `HiddenLayersTest` checks how the names read as ids, with a bare name ours and a bad one left out, and that a hidden stack takes no room.
- **Seen in the client:** with `hiddenLayers = ["dust_meter", "right_of_hotbar"]`, seated at a Helm, the dust meter and the whole stack right of the hotbar (the pilot's rows, the tool module) were gone and the rest drew as before.

## Known issues
- **A hidden dust meter leaves its room:** the pinned objective keeps its place under where the dust meter would be, so a gap shows over it. It could move up when `dust_meter` is hidden; left for step 2.5 (HUD work done once a tick), which touches how the top left is laid out.

## UI 1.3c: the hint card (2026-11-06)
The last of three PRs for step 1.3 of the UI plan (`docs/design/ui.md`), one-time hints: the player now sees them.
- **`HintPayload`** (server to client): show a hint's card, or take it down. The server (`hint/Hints`) sends it when a hint is shown, when the player does what it teaches (its `until`), when a pack drops it, and on `hint reset`. A card whose time is up isn't taken down by the server: the client times it, so a longer Notification Time keeps it longer.
- **The card** (`client/hud/HintCardLayer`, layout in `HintCardLayout`): the kit card of the milestone toast, centred above the hotbar with its bottom 76 px up, clear of the action bar, the falling warning and the held item's name. Title in cyan, then the text, which names the bound keys. Up to 240 px wide, with an 8 px gutter on a narrow screen. Hidden with F1; a new hint replaces the card on show; a card from another world never shows.
- **The Logs tab** lists each hint seen as "Hint: <title>", after the milestones' logs, in the order they came; its text is the hint's. The tab still opens on the newest milestone's log, which a toast sends the player to read. Long log titles are cut with an ellipsis in the list and wrap on the right.
- **Tests:** `HintCardLayoutTest` (fastTest): clear of the action bar at any height and line count, fits a 320 px screen with its gutter, lasts longer with a longer Notification Time. `HintGameTests.theClientIsToldWhenToShowAndWhenItIsDone`: the client is told to show, told when it is done, and not told when the time is up.

**Test checklist:** a new world: after the boot, the "Thrusters online" card shows above the hotbar, naming your bound keys; thrust and it goes within a second. `/void_reclaimer hint show @s tether` shows the tether card; it goes after 20 s (longer with a longer Notification Time in Accessibility settings). Open the Replicator's Logs: "Hint: Thrusters online" and "Hint: …" rows below the milestone logs; the tab still opens on the newest milestone log. F1 hides the card. GUI scales 1 to 4: the card never covers the hotbar, the bars or the action bar.

Fault-checked: telling the client on time-up, and not telling it when done, each fail `theClientIsToldWhenToShowAndWhenItIsDone`. Seen in the headless client at GUI scale 3 (world vrui1): the flight card centred above the bars and hotbar, naming the bound keys, clear of the speed readout.

## UI 1.3a: hints as data (2026-11-06)
The first of three PRs for step 1.3 of the UI plan (`docs/design/ui.md`), one-time hints: a small kit card above the hotbar the first time something becomes true, naming the bound key. This one is the data and the registries; nothing shows yet. 1.3b adds the server check, the seen list, the event and the payload; 1.3c draws the card and keeps each hint in the Logs.
- **`void_reclaimer:hint`**, a synced datapack registry (`api.hint.Hint`): `when` (a condition id; a bare name is ours), optional `until` (done: the card goes, and it is never shown if this is already true), `after` (a milestone first), `order` (default 100), `seconds` (default 20, 1 to 600), `title` and `text` (defaults `hint.<ns>.<path>.title` and `.text`).
- **`void_reclaimer:hint_condition`**, a code registry (`api.hint.HintCondition`, `boolean test(ServerPlayer)`). Built in (`hint/HintConditions`): `always`, `thrusting`, `dust_sensor_fitted`, `tool_fitted`, `tethered`, `low_power`.
- **Five built-in hints** (`hint/BuiltinHints`, written by datagen), each text naming its keys as keybind components:
  - `flight`: after the boot, until the first thrust, 30 s. "Thrusters online / W A S D thrust along my view, Space and Left Shift up and down. Let go and the dampener stops me; Z switches it off."
  - `dust_sensor`: a Dust Sensor fitted. "B sends a pulse. Its echo gives a rough heading to the nearest cloud, and how strong it is."
  - `tool`: any tool fitted. "A tool works from an empty hand. Hold Left Alt to choose which tool is active."
  - `tether`: clipped to an anchor. "I can drift a little way before the line pulls me back. Far from it, hold G to be reeled home."
  - `low_power`: low power mode. "Thrusters, tools and the Replicator are offline until I recover. Sunlight recharges me; in the dark a trickle still does."
- `docs/design/extension-points.md` lists both registries; `docs/design/structure.md` has `hint/` and `api/hint`.
- **Tests:** `HintTest` (off the `fastTest` list, as text components need the game; a bare condition is ours, every field reads, defaults, a 0 s card refused, default lang keys from the id, each built-in hint names a built-in condition and has its lang lines); `BoundKeysInTextTest` now checks hint texts' placeholders and keybinds too.

**Test checklist:** nothing to see in the game yet (1.3c draws the card). `./gradlew test --tests '*HintTest'` and `./gradlew fastTest --tests '*BoundKeysInTextTest'` pass; a world loads with the new registry (`/void_reclaimer` commands still work, no registry error in the log).

Fault-checked: a bare `when` read as `minecraft:`, a 0 s card allowed and a missing lang line each fail `HintTest`; a key argument dropped from `flight.json` fails `BoundKeysInTextTest`.

## UI 1.3b: hints come up on the server (2026-11-06)
The second of three PRs for step 1.3 of the UI plan (`docs/design/ui.md`), one-time hints. The server now decides when each hint comes up and remembers what each player has seen; nothing is drawn yet (1.3c sends the card to the client and keeps each hint in the Logs).
- **`hint/Hints`** checks each player about once a second, after a two-second grace at login and respawn (as milestones do). One card at a time: the card on show ends when its hint is done (`until` true), its time is up or a pack dropped it; with none on show, the first unseen hint that is due, by `order` then id, is shown. Due means its `after` milestone is reached and its `when` is true. A hint whose `until` is already true when it comes up (the player flew before the flight hint) is marked seen and never shown. A hint naming a condition no mod registers is logged once and waits, unseen, for a mod that does.
- **`hint/HintData`**, the `void_reclaimer:hints` attachment: the ids seen, in order. Saved, kept on death, synced to the owner (the Logs list them in 1.3c). An id no hint has any more is kept, so a pack that comes back doesn't show its hints again; an old save reads as none seen. The card on show is a transient attachment (`hint_showing`): a card lost to a logout isn't shown again.
- **`HintShownEvent`** (`api.event`), cancellable, fired before a hint is shown for the first time: cancelled, it isn't shown and counts as seen, for a pack that teaches the same thing its own way. Listed in `docs/design/extension-points.md`.
- **Debug commands** (`docs/debug-commands.md`): `hint list <player>`, `hint show <player> <hint>` and `hint reset <player> [<hint>]`.
- **Tests:** `HintGameTests` (5), with three hints in the GameTest pack (`after_boot`, `done_by_power`, `unknown_condition`): a hint waits for its milestone, shows once and never again; one already done is never shown, and one on show ends once done or when its time is up; an unknown condition waits unseen; a cancelled hint counts as seen; the built-in hints wait for their conditions, so a new body sees only the flight hint, after the boot. `HintDataTest` (fastTest): a bare id is ours, an unknown id is kept, the synced copy matches, seeing and forgetting.
- No reviewer agent: the saved data is a plain list of ids, read leniently, and nothing is sent to the client yet.

**Test checklist:** nothing drawn yet. In a new world, after the boot, `/void_reclaimer hint list @s` shows `flight` on show and seen; thrust, and within a second it shows none on show; `hint reset @s` and it comes back only if not thrusting; `hint show @s tether` shows it whatever the conditions.

Fault-checked: the milestone wait skipped, the done early-out dropped and the event's cancel ignored are each caught by the GameTest meant for them (4 failed); a bare id read as `minecraft:` fails `HintDataTest`. Test players start awake, so the tests that wait for the boot call `TestPlayers.notYetAwake` first.

## UI 2.1b: the bars over the hotbar, and the chat (2026-11-06)
The third HUD slot of step 2.1 of the UI plan (`docs/design/ui.md`, "HUD slots"): the left of and over the hotbar. It fixes three overlaps from the audit's sweep. Vanilla's chat sits 40 px over the screen's bottom whatever is there, so on every GUI narrower than about 840 (720p at 2, 1080p at 3 and up) it covered the health numbers, and while piloting the attitude indicator. A big body's health bar ran under the energy cells. And the health bar told vanilla it took 2 px more than its bar, not counting its numbers, so vanilla's armour row would have been drawn on them.
- **The chat rises** (`client/hud/ChatClearance`, on NeoForge's `CustomizeGuiOverlayEvent.Chat`): it ends a pixel over the highest thing it reaches at the bottom of the screen: the stack over the hotbar's left half (the health bar and its numbers, vanilla's armour), the right half's (the energy cells, vanilla's air), the stack right of the hotbar (which now notes its top each frame), and the pilot's attitude indicator with its two rows. It never goes lower than vanilla's 40 px or than another mod put it, and it listens at low priority so a mod that places the chat itself goes first. NeoForge 21.1 moves the chat by the change in Y divided by the chat's scale; `HudSlots.chatPosY` multiplies it back so the chat lands where meant at any chat scale.
- **The energy cells rise over a long health bar:** a bar that would end within a pixel of the cells (from about 70 max health) sets vanilla's `Gui.rightHeight` so the cells go a pixel over its outline, beside its numbers. A short bar leaves them where they were.
- **The health bar claims its numbers:** `HealthBarMath.taken` is the bar, its numbers and a pixel, so the next row on the left (vanilla's armour) goes over them. The bar itself is where it was (`HealthBarMath.top`).
- **The attitude indicator** takes its place from `HudSlots` (the same spot as before), and its two rows stay on the screen on the smallest GUI: right-aligned to the box, they started at x -29 at GUI width 320.
- **Test:** `HudSlotsTest.theBottomOfTheScreenClearsAtAnyWidth` puts the hotbar, vanilla's experience bar and armour, the health bar and its numbers, the energy cells, the stack right of the hotbar at its tallest, the attitude indicator (off a ship and on one) and the chat's lowest line on screen at once, for bodies of 20, 60, 200, 600 and 2000 health, at GUI widths 320, 480 and 960, and fails any overlap or anything off the screen. Two more tests check the chat rises only over what it reaches and undoes NeoForge's scale.
- **Seen in the client** (`quick.sh hud left busy`, then six chat lines shot at GUI 320x240, 480x270 and 427x240): the chat's last line ends just over "20 / 20" at each, where vanilla's covered the numbers; the energy cells, the stack right of the hotbar and the top centre are where 2.1a and 2.1c put them. The sweep's own shots run longer than the chat lasts, so the small sizes were shot by hand.

## Known issues
- **Vanilla's experience level** (the green number over the hotbar's middle) shows on a health bar long enough to reach the middle (about 55 max health and up) once the player has a level. Not moved here: the mod may not give experience at all; if it does, the level could move or the bar could stop short of the middle.
- **While typing,** vanilla draws the open chat in its own place, over the HUD as before; only the chat shown while flying rises.
- **The hint card** over the hotbar's middle is not something the chat rises over, so on a narrow GUI fresh chat lines can sit on it until they fade.
- **The pilot column** against the right edge still overlaps the stack right of the hotbar on a narrow GUI: it joins that stack in 2.1d.

## UI 2.1d: the pilot's rows join the stack right of the hotbar (2026-11-06)
The last HUD slot of step 2.1 of the UI plan (`docs/design/ui.md`, "HUD slots"). While sitting at a Helm, the pilot's column of rows (axes, thrusters, supplies, the holds, the speed) was drawn up from 20 px over the screen's bottom against the right edge, on its own, so on a narrow GUI it ran over the stack right of the hotbar (the tether, the tool module) and its longest rows ran left over the hotbar.
- **One stack:** `PilotHudLayer.pieces` gives the rows to `RightOfHotbarLayer` as its lowest pieces, in the old order bottom up: the turn axes, the move axes, the thrusters, energy and fuel (only the kinds the ship carries), the RCS lock, the dampener, then the speed or why there is none. The tether and the tool module sit over them. The rows stay against the screen's right edge (`HudPiece.right`, 2 px from it, was 4), and a row longer than the room is cut with "..." like the rest of the stack.
- **An axis row wider than its room wraps:** the turn axes ("RR RL NU ND YL YR", 87 px) are wider than the 62 px right of the hotbar on the smallest GUI, so there the second three go on the lower row and the first three over them (`PilotHudLayer.upperLabels`). Half a row always fits.
- **The `void_reclaimer:pilot` layer** now draws only the attitude indicator left of the hotbar; the rows go with `void_reclaimer:right_of_hotbar`.
- **The chat** rises over the taller stack while piloting, as it does over the stack right of the hotbar (2.1b).
- **Test:** `HudSlotsTest` checks the stack right of the hotbar at its tallest while piloting too (both axis rows wrapped, eight rows more, then the tether and the module) against every other slot and the chat, at GUI widths 320, 480 and 960; it also checks half a turn row fits on each. `PilotHudLayerTest.anAxisRowWiderThanItsRoomWrapsIntoTwo` checks the wrap; with `upperLabels` always 0 it fails ("the first three go on a row over the rest").
- **Seen in the client** (`scene ship`, `debug sit`, `quick.sh hud pilot`): at GUI 640x360 the rows sit under the module's name against the right edge, the turn row whole; at GUI 320x240 the turn row wraps into "RR RL NU" over "ND YL YR" and nothing meets the hotbar, the energy cells or the module.

## Known issues
- **A supply row is cut on a narrow GUI:** "LOW ENERGY 3.0k/16.0k FE" is about 140 px, so right of the hotbar it shows whole only from GUI width about 480 (1080p at 4); narrower it reads "LOW ENER...". Before this it showed whole but ran over the hotbar. At GUI 320 "Dampener ON" (66 px) is cut too, to "Dampener ...". Step 2.4 (units and words) can shorten it, for example by dropping the unit or the capacity when the room is short.

## UI 2.1a: the stack right of the hotbar (2026-11-06)
The first of the HUD slots in step 2.1 of the UI plan (`docs/design/ui.md`, "HUD slots"). It fixes the afterburner/tether clash from the audit (finding A1): both lines were drawn at 30 px from the bottom, so with a warm burner and a clipped tether one sat on the other.
- **One stack:** the flight readout, the afterburner, the tether and the tool module are now one GUI layer, `void_reclaimer:right_of_hotbar` (`client/hud/RightOfHotbarLayer`), replacing the `tether` and `module` layers. Lowest first: the dampener or a flight warning, the speed, the afterburner while it is warm, the tether, the module. Each sits on the one below whatever shows, so the module no longer floats at a fixed height over a gap or onto a line.
- **Cut to the room:** a line longer than the room between the hotbar and the screen's edge ends in "..." instead of running off the screen. On the smallest GUI (320 wide) that is 62 px: the speed shows whole, "Dampener ON" is cut.
- **The parts:** `HudSlots` is the placing math (no game classes), `HudPiece` a piece (a height and a drawer, with `line` and `cut`). `FlightHudLayer` still draws the nose marker and the falling warning itself; its lines, the tether's and the module's are pieces now.
- **Test:** `HudSlotsTest` (fastTest) puts every piece of the stack on screen at once with the hotbar at GUI widths 320, 480 and 960 and fails any overlap or anything off the screen, and checks that the speed line is never cut. The top-centre stack (2.1c) and the health, chat and pilot fixes (2.1b) add their pieces to it.
- **Seen in the client** (2026-11-06, `quick.sh hud slots busy` on a full Mech): at all eight sizes the tool module sits right on the speed line instead of floating over a gap, and at the smallest GUI it reads "Mechani..." and the dampener "Dampener ..." where both ran off the screen before. The afterburner and tether lines were not lit in the client (the burner needs its module fitted and sprint held with thrust); `HudSlotsTest` covers their places.

**Test checklist:** `tools/heavy.sh tools/client-test/quick.sh start vrui1`, fly, `/void_reclaimer body preset @s mech full`, hold the afterburner until the "Burner" line shows, clip the tether: the lines read dampener, speed, burner, tether, module from the bottom, none on another. `quick.sh hud slots` (the 2.0 sweep): at every size the stack is right of the hotbar and on the screen; at 640x480 at 2 the longer lines end in "...".

## UI 2.1c: the stack at the top centre (2026-11-06)
The second HUD slot of step 2.1 of the UI plan (`docs/design/ui.md`, "HUD slots"). It fixes the crowded top centre from the audit: the weather line (y 4), the Dust Sensor's lines (y 6, 17 and 28) and the Ore Prospector's "following" line (y 22) were each drawn at their own height, so a storm warning sat on "No dust detected", and all of them sat on a boss bar.
- **One stack:** the sensor's lines, the followed ore and the weather are now one GUI layer, `void_reclaimer:top_centre` (`client/hud/TopCentreLayer`), replacing the `weather` layer. Top first: the sensor (its kind and density over a bar in a cloud; "clear", then the hum and its bar outside), the ore the prospector follows, the weather. Each sits under the one before whatever shows. The plan puts alerts at its top; none exist yet.
- **Under the boss bars:** the layer notes each boss bar as vanilla draws it (`CustomizeGuiOverlayEvent.BossEventProgress`, at lowest priority so a bar another mod hides doesn't count) and starts 3 px under the last. With none it starts at y 4.
- **Clear of the dust meter:** on the smallest GUI a centred storm warning reached the dust meter's amounts at the top left (2 px apart in the first shot; a longer weather name would cover them). Where the widest line would come within 4 px of the meter, the stack moves right just enough, and a line too wide even then is cut to the room between the meter and the edge (`HudSlots.topCentreBand`, `DustMeterLayer.right`). On wider screens it stays centred.
- **The pinned objective clears it:** the layer notes where it ended and where it started on the left each frame. When that would reach the objective's 150 px at the top left (the smallest GUIs), the objective goes 4 px under the stack; otherwise it stays where it was (under the dust meter, never above y 36). The top centre is registered last so it draws before the objective in the same frame.
- **Cut to its band:** a line wider than the room left on both sides of the stack's centre ends in "...". The cloud's title is cut so its dust icon still fits on its left.
- **Moved, not changed:** the sensor's markers and echo are still drawn by `DustSensorLayer`, the prospector's marks by `OreProspectorLayer`; their lines are pieces now (`DustSensorLayer.pieces`, `OreProspectorLayer.piece`, `WeatherLayer.piece`). The sensor's panel moves up 2 px (it started at 6, the stack at 4).
- **Test:** `HudSlotsTest` now puts the top centre at its tallest on screen with the stack right of the hotbar and the pinned objective, with and without a boss bar, with the top centre as narrow as the sensor's bar and as wide as the screen, at GUI widths 320, 480 and 960, and fails any overlap or anything off the screen. It also puts the dust meter in, with amounts of four digits. `PinnedObjectiveLayoutTest` checks the objective goes under the stack where they would meet and holds still where they would not. Faults caught: `HudSlots.down` placing each piece after adding its height, the objective's rule flipped, the stack ignoring the boss bars, the band ignoring the dust meter.
- **Seen in the client** (`quick.sh hud top busy`): at all eight sizes "No dust detected" and the storm warning are on two lines, the warning under; at 320x240 the warning ends 4 px right of the meter's amounts, and the pinned objective is under the meter.

## Known issues
- On the smallest GUI a vanilla boss bar (182 px, centred) crosses the dust meter. The mod shows no boss bars itself; only commands and other mods do. `HudSlotsTest` names the pair as known.

**Test checklist:** `tools/heavy.sh tools/client-test/quick.sh start vrui1`, then `quick.sh hud top busy`: at every size "No dust detected" and the storm warning are on two lines, the warning under; at 640x480 at 2 the pinned objective is under the warning. With an Ore Prospector fitted and an ore picked with its key, its line sits between the sensor's and the weather's. A boss bar (`/bossbar add t "Test"` then `/bossbar set minecraft:t players @s`) pushes the stack under it.

## UI 2.0: the HUD sweep (2026-11-06)
The first step of Phase 2 of the UI plan (`docs/design/ui.md`, "HUD sweep"): one command shoots the HUD at every GUI size that matters and joins the shots on one sheet, so a layout change is checked in one look and not by hand at each scale.
- **`tools/client-test/quick.sh hud NAME [STATE]`:** with the headless client in a world, it resizes the game's window and sets the GUI scale eight times, shoots each, and puts them on `build/client-shots/hud-NAME.png`, each labelled with its window, scale, GUI size and who plays at that size. The window and scale go back to 1280x720 at 3 after.
- **The sizes:** a layout depends only on the GUI size (the window over the scale), so smaller windows inside the 1280x720 screen stand in for big monitors. 1280x720 at 1 (1280x720), 960x540 at 1 (1080p at 2), 1280x540 at 1 (2560x1080 at 2), 1280x720 at 2 (1080p at 3 and 1440p at 4), 1280x540 at 2 (2560x1080 at 4), 960x540 at 2 (1080p at 4), 1280x720 at 3 (427x240, 720p at its largest) and 640x480 at 2 (320x240, the smallest GUI the game allows).
- **States:** `tools/client-test/hud_setup.txt` holds named blocks of commands that light the HUD first. `busy` gives a full Mech, dust of all four kinds, low energy, a hint card and an ion storm; `first` a hint card; `calm` ends the storm.
- **Why not a bigger screen:** shots, clicks (`gclick` takes scale-3 coordinates on a 1280x720 window) and the loading check all read the screen's corner, and the game centres its window on the screen when it opens, so a bigger Xvfb would move everything. Smaller windows need no change to any of them.
- **Seen on the first run** (client checked, 2026-11-06): `hud base` and `hud busy busy` each made a sheet of eight in about 18 s; afterwards the window was 1280x720 at the screen's corner at scale 3, the geometry `gclick` assumes (a click itself was not tried), and `hud x nosuch` was refused. The busy sheet shows the audit's clashes at every size: the storm warning drawn over the sensor's "No dust detected" at the top centre, and the tool module's name floating over a gap above the speed. At the smallest GUI (320 wide) "Mechanical Drill" runs off the right edge and the storm warning comes within a few pixels of the dust meter's numbers. Steps 2.1a and 2.1c fix these.

**Test checklist:** `tools/heavy.sh tools/client-test/quick.sh start vrui1`, then `tools/client-test/quick.sh hud base`: a sheet of eight shots, each the whole game window and nothing else, labelled. `quick.sh hud busy busy`: the same with every meter lit. After either, `quick.sh shot after` is 1280x720 at scale 3 and `gclick` still lands where it did. `quick.sh hud x nosuch` says there is no such state.

## UI 1.5b: a dot on each new design (2026-11-06)
The second of two PRs for step 1.5 of the UI plan (`docs/design/ui.md`, "New designs"): the Replicator marks what a milestone just unlocked, as the vanilla recipe book does.
- **The dot:** `Kit.newDot`, a 5 px white square in a dark outline (white, as the frame's cyan rivets hid a cyan one), drawn in front of items. It sits on the top left corner of a new design's slot, and near the top right of any category tab that holds one.
- **Seen means shown:** a new row the list has drawn is remembered; the screen tells the server (`DesignsSeenPayload`, in pieces of at most 256 ids) when the tab changes or the screen closes. So the dots stay while the player looks, and are gone the next time. A tab's dot goes once its new rows have been shown. Rows scrolled past without being drawn keep their dot.
- **Not here:** locked rows never carry a dot (a design is new only once its milestone is reached). JEI and the inventory's own tab bar are untouched.

**Test checklist:** a new world: open the Replicator. The boot's designs and their tab carry a white dot. Close and reopen: gone. `/void_reclaimer milestone grant @s void_reclaimer:first_dust`, open the Replicator: First Dust's designs and their tabs have dots; the boot's don't. Switch to a tab with dots and back: that tab's dots are gone, the other tab's stay until it is opened. Scroll a long tab so a new row is never drawn, close, reopen: that row still has its dot. `/void_reclaimer designs new @s` agrees with what the screen shows. GUI scales 1 to 4: the dot stays on the slot's corner and the tab's edge.

## UI 1.5a: new designs, kept by the server (2026-11-06)
The first of two PRs for step 1.5 of the UI plan (`docs/design/ui.md`), new-unlock marks: the server now knows which designs are new. The next PR draws the dots.
- **`replicator/NewDesigns`**, a new player attachment (`void_reclaimer:new_designs`; saved, kept on death, synced to the owner): the ids of the Replicator recipes unlocked but not yet shown in the list. `Replicator.store` fills it whenever the player's milestones change, so reaching one in play, a grant and `milestone grant` all count; a milestone taken away (`milestone revoke`) takes its designs back out. A save from before this has none, so an old world shows no dots. An id no recipe has any more is kept and simply never shows.
- **`DesignsSeenPayload`** (client to server, at most 256 ids): the rows the screen showed lose their mark; an id that wasn't new changes nothing.
- **Debug:** `/void_reclaimer designs new <player>` lists them; `designs seen <player>` marks all seen (`docs/debug-commands.md`).
- **Tests:** `NewDesignsGameTests` (x 185k and 190k): the boot's designs are new for a new player and First Dust's aren't; granting First Dust marks its designs and no others'; revoking it takes them back; seeing one design clears only that one, and an unknown id is ignored. `NewDesignsTest` (fastTest): bare ids are ours, unknown ones kept, an old save starts empty, a save round-trips, and removing nothing keeps the same data so nothing is synced.

**Test checklist:** a new world: `/void_reclaimer designs new @s` lists the four boot designs. `/void_reclaimer milestone grant @s first_dust`: the list grows by First Dust's designs. `/void_reclaimer designs seen @s`: none left. Nothing on screen changes yet.

## UI 1.4a: objectives in the order of play (2026-11-06)
The first of two PRs for step 1.4 of the UI plan (`docs/design/ui.md`): the Objectives panel at the top of the Logs tab now reads in the order a player meets the milestones. The panel lists them by milestone order, and the built-in orders had drifted from `docs/progression.md`'s order of play.
- **Diversified (two kinds) now comes before First Structure**, whose Backup Core takes all four dusts: orders 2 and 3, were 3 and 2. `docs/progression.md` swaps its rows 3 and 4 to match.
- **The first three Dyson tiers sit between Starship and Earth**: tier 1 at 51, tier 2 (which opens the portal) at 52, tier 3 at 61, after Earthfall (60); they were 100 to 102, after everything. So after Starship the panel shows Dyson tier 1, Dyson tier 2, Earthfall, where it used to show Earthfall, Restoration and the Climate Shield. Tier 4 stays at 103. `docs/progression.md` lists Earthfall as 7a and Dyson tier 3 as 7b.
- Nothing opens or closes: an order only sorts the checks, the Logs and the panel. A datapack's own orders still win.
- **Tests** (`ObjectivesTest`, full `test` task): the built-in orders follow the order of play; after Starship the next three are Dyson tiers 1 and 2, then Earthfall.

**Test checklist:** a new world with one dust kind gathered: the Logs tab's Objectives read Diversified, First Structure, Expansion (it was First Structure first). `/void_reclaimer milestone grant @s starship` (with what comes before it): the Objectives read Dyson tier 1, Dyson tier 2, Earthfall.

## UI 1.4b: the next objective on the HUD (2026-11-06)
The second of two PRs for step 1.4 of the UI plan (`docs/design/ui.md`): the first of the Logs tab's Objectives is pinned on the HUD, as the owner chose (on by default, with a switch).
- **Where:** top left, 4 px under the dust meter (`DustMeterLayer.bottom`: one 11 px row per dust kind, or nothing where the meter is hidden), and never above y 36, so on a narrow screen it clears the weather line and the Dust Sensor panel, which are centred at the top. Layout in `client/hud/PinnedObjectiveLayout`.
- **What:** the objective's title in cyan, the line with its numbers ("143 / 200 of one kind of dust"), and a 2 px cyan bar, all 150 px wide; longer text is cut with an ellipsis. It changes when the server sends new objectives, about once a second while they change.
- **When:** hidden with F1, F3 and while any screen is open (the Logs tab shows all three there). `hud.pinnedObjective = false` in `void_reclaimer-client.toml` turns it off. Objectives from another world never show in this one (`ClientObjectives` keeps the connection they came on).
- **Tests:** `PinnedObjectiveLayoutTest` (fastTest): under the meter, below the top lines with no meter or a short one, clear of the crosshair on a 240 px tall screen, in the left half of a 320 px wide one, and the bar never spills.

**Test checklist:** a new world: after the boot, "First Dust" and "0 / 1 kinds of dust" (or the like) show under the dust meter with an empty bar; gather dust and it moves on to the next. Open any screen: it goes, and comes back on close. F1 and F3 hide it. Set `pinnedObjective = false` in the client config: it goes. GUI scales 1 to 4: it never covers the dust meter, the weather line or the crosshair.

## UI 2.2c: reduce flashing (2026-11-06)
The third part of step 2.2 of the UI plan, HUD and Comfort options (`docs/design/ui.md`, "Config").
- **The option:** `hud.reduceFlashing` in the client config, off by default. On, the HUD's blinking warnings are steady: the health bar is red all the time below a quarter, the empty energy cells are red all the time at low power, and the lost signal's countdown stays on screen. The static of a weak link or an ion storm keeps one still pattern instead of a new one every tick, still denser the weaker the signal.
- **How:** `client/hud/Flashing` holds the blink and the static's seed as pure functions, read by `HealthBarLayer`, `EnergyBarLayer` and `StaticLayer`.
- **Not covered:** a wreck's distant blink (`RelicBeaconRenderer`, a second's fade once in 5 seconds), the holograms' flicker (85 to 100% brightness) and a body's Running Lights. The first two are slow fades; Running Lights blink in a pattern the player chose by fitting them, read from data (`LightPattern`), so a pattern could flash fast: an idea for the owner below.
- **The owner's rule** (`docs/design/ui.md`, "Style guide": motion only for meaning, and it obeys reduce flashing) has nothing else to cover yet: there is no boot animation or alarm.
- **Test:** `FlashingTest` checks a warning blinks, shows all the time with less flashing, and the static keeps one seed; with `shown` ignoring the option it fails ("a warning reduced to steady shows at tick 5"). Not seen in the client: a blink needs shots timed apart.

## UI 1.7: every respawn card reachable (2026-11-06)
Step 1.7 of the UI plan (`docs/design/ui.md`), the last of Phase 1: the death screen's "Restore at" cards no longer drop the ones that don't fit.
- **Paging:** as many cards show as fit under "Restore at:"; when some don't, a "+N more" button under them shows the next page, the last page ending on the last card, and there it reads "Back to the first". Before, a fifth Backup Core or shell on a 240 px tall screen simply wasn't there.
- **Mouse wheel:** over the cards it moves them one at a time, stopping at the ends.
- **Keyboard:** cards out of view are hidden, so Tab skips them; Enter or Space now chooses the focused card (it did nothing before) and presses the more button.
- **Tests:** `RespawnCardsTest` (fastTest): cards that fit all show; when they don't, the button fits under them on the shortest screen, and one too many gives its slot to the button; paging reaches every card and goes back to the first; the wheel stops at the ends.

**Test checklist:** `/void_reclaimer milestone grant @s void_reclaimer:expansion`, place five Backup Cores and charge them (or give a test world several), set the GUI scale so the window is 240 px tall (1280x720 at scale 3), then `/kill`. "Restore at:" lists the spawn card and three or four cores, then "+N more". Press it: the next cores. On the last page it reads "Back to the first". Scroll over the cards: they move one at a time. Tab to a card and press Enter: it lights as chosen; respawn: you wake at that core. On a tall window every card shows and there is no button.

**Checked:** `RespawnCardsTest` 7/7 in fastTest. Faults caught: the last page not wrapping to the first, the wheel running past the first card, and the more button's room left out (caught at 64 px of room, after the test was made to try every room from 44 to 400 px; at 146 px both answers were 4). Not yet seen in the client: the death screen needs several owned, charged Backup Cores, so it is checked with the HUD sweep's client run (`ui-hud-sweep.md`).

## UI 1.6b: scroll bars on the Replicator's lists (2026-11-06)
The second of two PRs for step 1.6 of the UI plan (`docs/design/ui.md`): the design list and the log list show how much is out of view.
- **`client/screen/ScrollBar`** (pure): the track, the thumb's size (how much of the list is in view, never under 8 px so a long list's thumb is easy to grab) and place, and the offset for a mouse height. **`Kit.scrollBar`** draws it: a dark track and a steel thumb, cyan while held.
- **The Replicator:** each list's bar stands in the 8 px gap right of its box. Drag the thumb, or press the track and the thumb's middle jumps there; the mouse wheel still scrolls. A list that fits shows none. The bars replace the "1-5/12" count that sat under the lists.
- **Tests:** `ScrollBarTest` (fastTest): no bar for a list that fits; the thumb's size follows the share in view and stays grabbable; it runs the whole track, and an offset out of range still draws inside; holding a grabbed thumb still keeps every offset of lists of 6, 12, 37 and 500 rows; dragging past the ends stops there; a press on the track centres the thumb.

**Test checklist:** a world with Expansion granted: the Replicator's busiest tab shows a bar right of the list, its thumb about half the track for 10 designs. Drag it down: the rows follow and stop at the last. Press low on the track: the thumb jumps there. The mouse wheel still scrolls and the thumb follows. A tab whose designs fit shows no bar. The Logs tab: with more than four logs, the same bar beside the log list. GUI scales 1 to 4: the bar never touches the list's box or the right column.

## UI 1.2: the milestone toast says what to do (2026-11-06)
The second step of the UI plan (`docs/design/ui.md`). The toast for a reached milestone said "New log entry" and the log's title on vanilla's advancement sprite, and left the player to guess where to look. It now says what the milestone brought and the bound key that opens it.
- **The card:** a new `Kit.card` (the kit's plum in a steel rim and a dark outline, with a cyan bar down the left), 180 px wide, growing with its text: the log title in cyan, then "+4 new designs. Press R to open the Replicator.", "A new design. Press R …" or, for a milestone with no designs (relic logs, Dyson tiers 1 and 4, paints, the shield's thanks), "Press R to read it in the Logs." The key is a keybind component, so it names the key as bound. The count is the client's Replicator recipes with that milestone, so a datapack's own designs count. The 1.3 hint card will use the same `Kit.card`.
- **It goes when it has done its job:** opening the Replicator after the toast showed hides it; otherwise it stays 10 s (was 6) times the Notification Time option. A toast that arrives while the Replicator is open stays its full time.
- **R goes where the toast points:** while a log-only toast waits (and no design toast), the Replicator key opens the Logs tab (`ClientReplicatorController.start`).
- `toast.void_reclaimer.log` ("New log entry") is gone; `toast.void_reclaimer.design`, `.designs` and `.read` replace it.
- **`MilestoneToastTextTest`:** which line for 0, 1 and N designs, the Replicator key as the argument, each line's placeholders matching its arguments (count before key), the design count per milestone, and the card's height growing with wrapped lines.

**Test checklist (client):**
1. A fresh survival world: the boot toast reads "Log 0001: Boot" (cyan) over "+4 new designs. Press R to open the Replicator." on the kit card, at GUI scales 1 to 4. Press R: the Recipes tab opens and the toast slides away.
2. `/void_reclaimer milestone grant @s void_reclaimer:starship`: a toast counts Starship's designs. Wait 10 s without opening anything: it goes.
3. Grant a milestone with no designs (`... schematic_ark_white` has one; `... shield_thanks` has none): "Press R to read it in the Logs."; R opens the Logs tab.
4. With the Replicator open, grant a milestone: the toast shows over the screen for its full 10 s.
5. Rebind Open Replicator to O in Controls; the next toast says O.
6. Accessibility, Notification Time 2x: the toast stays 20 s.

## UI 1.6a: the Replicator says why it can't make something (2026-11-06)
The first of two PRs for step 1.6 of the UI plan (`docs/design/ui.md`). An unlocked design whose Replicate button is off now says why, in caution amber at the top of the detail box under the list (up to two lines; the description keeps the lines left):
- "The queue is full: wait for a job to finish."
- "Needs room for 950 Metallic; you can hold 200. Storage Pods and Dust Compressors add room." A price bigger than the body holds comes before any shortage, since no amount of gathering pays it.
- "Needs 830 more Metallic." The first kind short, in the price's order.
- "Needs 2 more Iron Ingot." An item the job takes, once the dust is there.
- The rule is `replicator/WhyNot`, pure, with `WhyNotTest` (runs in `fastTest`): each reason, their order, and nothing to say when the design can be queued, a hair under the price included (as `DustCost.canAfford` has it).

**Test checklist:** a new world: select a design you can't afford: the amber line says how much more of which dust. `/void_reclaimer dust set @s metallic 0` and pick the Mech frame or another big price: "Needs room for …". Queue five jobs: "The queue is full". A recipe with items (a Fabricator part) with none held: "Needs N more …". Everything you can make: no amber line, and the description fills the box as before.

## UI 2.3: a shape per marker kind (2026-11-06)
- New `client/hud/MarkerShape`: a 5 x 5 pixel shape, centred on the mark, drawn as one fill per run of pixels. Each kind of mark has its own: a debris rock a small dot (as before), an ore a square, a dust cloud a plus, a station a ring, the lost body a cross, a relic a diamond, a wreck, shell or home a triangle. Before this every mark was the same 4 x 4 square (the rock's 3 x 3), told apart by colour alone.
- The seven marker layers draw through it: `RockMarkerLayer`, `OreProspectorLayer`, `DustSensorLayer`, `StationMarkerLayer`, `DeathMarkerLayer`, `RelicScannerLayer`, `WreckFinderLayer`. The labels keep their places (5 px under the mark, or 12 px over it), clear of the 5 px shape.
- `docs/design/ui.md`: a "Marker shapes" bullet in the HUD style guide; the plan line marks 2.2a to d and 2.3 done, and 2.2e (HUD scale and opacity) waiting on a design.
- Tests: `MarkerShapeTest` (3): no two kinds share a shape, every shape is the same both sides of its centre, and the fills draw exactly the shape's pixels. Fault-checked with `tools/fault.py`: a wreck drawn as a relic's diamond is caught ("kinds 5 and 6 share the shape diamond").
- **In-game checklist:** with a Storm Scanner in a storm, the debris rocks are 3 x 3 dots; a body with the Ore Prospector, Dust Sensor, Relic Scanner and Wreck Finder fitted show a square, a plus, a diamond and a triangle; a named station shows a ring; after a death the way back shows a cross. Each label still sits clear of its mark at the screen's top and bottom edges.

## Known issues
- **2.3 checked in the client for one kind only:** after `/kill` and a respawn in the world vrui1, the way back to the lost body shows the cross, 5 x 5 at GUI scale 3, with its label under it. The other six kinds draw through the same call and are tested as pixels, not seen in the game.
- **The Wreck Finder's three kinds share the triangle.** Home, a wreck and a shell differ by colour and by the label on the nearest few, not by shape.

## UI 2.2c, 2.2d and 2.3 seen in the client (2026-11-06)
Checks at the end of the unattended UI stretch, in the headless client (world vrui1, 1280x720 at GUI scale 3); no code changed.
- **2.2c, reduce flashing, checked:** in survival at 2 of 12 health, the health bar's fill sampled six times 0.1 s apart alternates between its low colour (`#FF8A8A`) and its red (`#D64545`) with `hud.reduceFlashing = false`, and holds the low colour in every sample with it `true`. The energy cells and the static were not looked at. The body heals about a point a second, so `/damage @s N minecraft:magic` has to take it under a quarter in one go (the creative player is immune to `/damage`). The world went back to creative and the option back to false afterwards.
- **2.3, marker shapes:** the lost body's cross, seen after `/kill` and a respawn (in the 2.3 entry).
- **2.2d, the ship's roll, checked:** at the Helm of `scene ship` (`debug sit`), the ship at roll +67 after holding Q: with `camera.shipViewRoll = true` the ship's blocks stay square to the screen and the attitude indicator's horizon tilts; with it `false` the view stays upright and the blocks stand tilted. The option went back to true afterwards. The orbit camera's sensitivity and invert were not looked at. The `/kill` for 2.3 left the lost body's wreck about 10 m from the Helm in vrui1.
- **Still not seen in the game:** 1.7's respawn card paging (needs five charged Backup Cores).

## Fix: two box tests built their tilted stick with JOML's broken rotationX (2026-11-07)
- In JOML 1.10.5 (Minecraft's), `Quaterniond.rotationX` sets z where it should set w: a half turn about a tilted axis, not a turn about X (checked in jshell: `rotationX(-45°)` gives x -0.383, y 0, z 0.924, w 0). `BodyBoxesTest.aGapOnlyACrossOfTwoEdgesShows` and its twin in `BodyBoxesResolveTest` used it for a stick "tilted 45°", so they checked a different stick from the one they described. Both now use `rotateX`, which is right, and still pass: the gap really is along the cross of the two sticks, as the comment says.
- New `QuaterniondRotationXTest`: one test fails once Minecraft's JOML is fixed (then the guard can go), the other fails if any code under `src/` builds a `new Quaterniond()` with `.rotationX(`. The main code never used it.
- The known issue in `docs/progress/ui-prograde.md` is marked fixed.
- Fault caught: the guard test with one box test put back to `rotationX`.

## UI: the hint card keeps clear of the stacks beside the hotbar (2026-11-07)
- The hint card (`client/hud/HintCardLayer`) narrows from 240 to 190 px (`HintCardLayout.BESIDE_WIDTH`, the hotbar and the 5 px gap to the stack right of it, less a pixel, each side of the middle) while what stands beside the hotbar rises above the card's bottom (76 px up): the stack right of the hotbar when it is tall, as at a Helm with a tool fitted, or the pilot's attitude box with its HDG/PIT rows on a ship. Otherwise it keeps 240. Fixes the known issue from UI 5.1c, where any card at a GUI 427 wide overlapped "Mechanical Drill" at the Helm.
- `VoidReclaimerClient`: the stack right of the hotbar is now registered after the hint card, so it draws just before it, and the card reads `RightOfHotbarLayer.top()` from this frame.
- `docs/design/ui.md`, "Hints": the narrower card.
- Tests: `HintCardLayoutTest.theCardKeepsBetweenTheStacksBesideTheHotbar` (every GUI width 320 to 960 at a Helm on a ship: the card ends left of the stack right of the hotbar and starts right of the attitude box; a stack only up to the card's bottom leaves it wide). The earlier width checks take the new arguments.
- **In-game checklist:** `/void_reclaimer scene ship`, `/void_reclaimer debug sit`, `/void_reclaimer body fit @s void_reclaimer:mechanical_drill`, `/void_reclaimer hint show @s helm`: the card sits over the hotbar between the HDG/PIT rows and the stack with "Mechanical Drill", touching neither. Off the seat, `/void_reclaimer hint show @s helm` again: the card is 240 wide.
- Seen in the client at 1280x720, GUI 3: at the Helm the card is 190 wide in four lines between "HDG 143" and "Mechanical Drill"; off the seat 240 wide in three lines.
- **Known, not fixed here:** a fresh chat line's background (the chat rises over the stack right of the hotbar, `ChatClearance`) darkens the card's top lines until it fades; world marker labels ("Test Station", "Shell") can cross the card, as they cross anything on screen.

## UI 7.1c: the config screen says vessel and Frigate (2026-11-07)
- The last of 7.1 (the owner's names: the Ship size class is a Frigate, a ship built from blocks a vessel). The config screen's tooltips are the options' comments, so 36 comment lines in `Config.java` and `ClientConfig.java` change: "ship" becomes "vessel" and the size class in `factor` and `hoverWeightFactor` becomes "Frigate". The option keys (`shipFrameRange`, `sweepFastShips`, the `ship`, `ships` and `shipBlocks` sections) stay, so config files keep loading.
- `datagen/ConfigNames`: names for the options and sections whose made name said ship: "Vessel", "Vessels", "Vessel blocks", "Vessel block recipes", "Vessel frame range", "Sweep fast vessels", and "Roll the view with the vessel".
- `ShipWordsTest` now covers the config screen too; a package path such as `ship/motion` in a comment is code and is left alone.
- **In-game checklist:** Mods, Void Reclaimer, Config: the Common config's sections read "Vessel" and "Vessels", the option "Vessel frame range"; the Client config's Cameras section has "Roll the view with the vessel".

## UI 7.1a: the Ship size class shows as Frigate (2026-11-07)
- The owner's call on the plan page (2026-11-06): the size class's display name is **Frigate**; its id `ship` stays. Display text only: item and recipe ids (`ship_keel`, `ship_shell`, `ship_core_kit`), the size class and chassis ids, saves and datapacks are untouched.
- `datagen/ModLangProvider`: "Remote Shell: Frigate", "Frigate Core Kit", "Frigate Keel", "Frigate Bow", "Frigate Bridge", "Frigate Wing", the socket "Frigate keel", the chassis and size names, the Frigate pieces' descriptions and tooltips, the cosmetics' tooltips, the Core Mk III, Uplink Module, Gyro Stabiliser and Ion Drive descriptions, the trim message, the Starship log's "frigate-sized body". 38 lines.
- `ClientConfig` cockpitCamera comment (the config screen's tooltip): "a big body (Frigate, Shuttle, Titan)".
- The showcase's holo labels: the Ship shell and Shuttle shell exhibits, the Earth gate, the test starship.
- `docs/design/body.md` ("Size classes"), `docs/design/ui.md` (the plan line).
- Not changed: ships built from blocks (7.1b makes them "vessels"), story ships in the relic logs, debug output (`ShipOverlay`, `/void_reclaimer ship ...`), code comments, the Starship milestone's name.
- **In-game checklist:** open the Replicator: the Frigate pieces read "Frigate Keel" and so on, and "Remote Shell: Frigate"; `/void_reclaimer showcase kit ship` then the Body tab: the chassis reads "Frigate".

## UI 6.3a: goggles lines for the Helm and the Docking Clamp (2026-11-07)
- The plan's 6.3, first part (b: Station Core and Anchor; c: Holo Projector). Create's goggles and Jade now read the **Helm** (pilot or "No pilot: sit in it to fly"; "Vessel: <name>" or "Vessel: unnamed", or "Not on a vessel: build it into one" in gold; "Docked: <station>" while a clamp holds it; "Thrusters: N", or "No thrusters: it cannot move" in gold) and the **Docking Clamp** ("Holding <vessel>, N blocks" and "Lets go when its power is cut" or "Sneak-use it to let go"; empty: "Not on a station", "Empty: no vessel is touching its face", "...must be level and square to the station", "...would overlap the station", "...the last try failed", or "Empty: power it to dock the vessel at its face").
- Both implement `MachineGoggles.Readout` (Jade picks it up) and Create's `IHaveGoggleInformation`. The client hears the lines' state in the block's update tag, a `goggles` compound, sent when the lines change (checked once a second, as the Gyroscope does). The clamp's update tag carries only that: never its docked block list or the vessel's saved data. The Helm counts the thrusters aboard in its once-a-second name pass (the station's too while docked: they all answer it).
- Tests: GameTest `GogglesGameTests.theGogglesReadAHelmAndAClampOffAVessel` (main suite, at 219_200); `StationGameTests.aPilotStaysInTheChairThroughDockingAndRelease` and `aPoweredClampDocksATouchingShipAndReleasesItWhenUnpowered` (aero) now read the docked Helm's and clamp's goggles and the released clamp's.
- Faults caught: either update tag without its `goggles` compound (main GameTest), the clamp's two ways of letting go swapped, "No thrusters" turned into "Thrusters: 0" (aero GameTests). Seen in the client with Jade: a Helm and a Clamp set in open space read "No pilot: sit in it to fly" / "Not on a vessel: build it into one" and "Not on a station: build it into one".
- **In-game checklist:** look at a Helm with Engineer's Goggles off a vessel: "No pilot", "Not on a vessel"; on `/void_reclaimer scene ship`'s Helm: "Vessel: Test Ship", "Thrusters: 9"; sit and look from the next block: "Pilot: Dev". A clamp on a station with nothing at its face: "Empty: power it..."; with Jade the same lines.

## UI 6.3c: goggles lines for the Holo Projector (2026-11-07)
- The plan's 6.3, last part (a: Helm and Docking Clamp; b: Station Core and Anchor; both done). Create's goggles and Jade now read the **Holo Projector**: what it shows ("Empty: a program or a Display Link writes to it", "Showing: N lines of text" (or "one line"), "Showing: Mission clock" and any readout by its lang name, "Showing: the model <id>", "Showing: the viewer's own body", the Ruined Earth or Dyson Sphere globe, "Showing: its vessel in miniature", "Showing: a map of the blocks around it", "Showing: the relay network"), then "Sneak-use: the next readout".
- New `display/HoloGoggles` (pure: the display to lines). The client already has the whole display in the projector's update tag, so nothing new is sent and no ticker is needed. `HoloProjectorBlock.sourceName` now asks it.
- Tests: `HoloGogglesTest` (3: empty and text, every mode, an addon readout named from the lang file or its id); GameTest `GogglesGameTests.theGogglesReadAHoloProjector` (main suite, at 219_280: empty, a clock readout, a relay map, and the update tag still carries the display).
- Fault caught: a relay map read as a block map (main GameTest). Not seen in a client (Jade shows any `Readout` the same way, seen for 6.3a and 6.3b).
- **In-game checklist:** look at a Holo Projector with Engineer's Goggles or Jade: "Empty: ..."; sneak-use it: "Showing: Mission clock"; `/void_reclaimer holo <pos> line 0 HELLO`: "Showing: one line of text".

## UI 6.3b: goggles lines for the Station Core and the Station Anchor (2026-11-07)
- The plan's 6.3, second part (a: Helm and Docking Clamp, done; c: Holo Projector next). Create's goggles and Jade now read a station's heart, the **Station Core** and the **Station Anchor** alike: "Station: <name>" (aqua); "Assembled: N of up to M blocks", or "Not a station yet: sneak-use to assemble up to M blocks"; and, when it gives a bonus, "The Replicator works 2× as fast within 8 blocks" (its own speed, the Anchor's 1.5, and `station.range`).
- New `station/StationGoggles`, held by both hearts: the lines' state as a record, worked out live on the server and told to the client in the update tag (a `goggles` compound, and nothing else: never the Core's chest, its owner or its id). Each heart's block now has a server-only ticker (the Core had none, the Anchor neither) that checks once a second whether the lines changed and sends a block update when they did. The station's block count (`StationAssembly.blocksOf`, which reads every cell of the station's box) is kept for 10 s before it is counted again.
- Tests: `StationGogglesTest` (4: numbers, which lines, no speed line without a bonus, the tag round trip); GameTest `GogglesGameTests.theGogglesReadAStationCoreAndAnchorInTheWorld` (main suite, at 219_240: both off a ship say "Not a station yet", the Core's update tag has no `Items`); `StationGameTests.aStationCoreAssemblesItsHullAndNamesIt` and `aStationAnchorAssemblesItsPlatformUpToItsSize` (aero) read "Station: Outpost 7", "Assembled: 4 of up to" and "Assembled: 4 of up to 2000 blocks" from the moved hearts.
- Faults caught: the Core's update tag without `goggles` (main GameTest), the speed line only above 2× (main), the block count stuck at 1 (aero). Seen in the client with Jade: an Anchor set in open space reads "Station: Delta Anchor", "Not a station yet: sneak-use to assemble up to 2000 blocks", "The Replicator works 1.5× as fast within 8 blocks". The assembled lines were not seen in the client (a sneak-use there didn't take); the aero GameTests read them from the moved hearts.
- **In-game checklist:** with Engineer's Goggles (or Jade) look at a Station Anchor set in open space: "Not a station yet: sneak-use to assemble up to 2000 blocks" and "The Replicator works 1.5× as fast within 8 blocks"; build it into a few blocks, sneak-use it, look again within a second: "Assembled: N of up to 2000 blocks". A Station Core says the same with 50000 and 2×; opening its chest still works.

## UI 5.1c: a first-time hint at the Helm (2026-11-07)
- New hint condition `void_reclaimer:at_helm` (`hint/HintConditions.AT_HELM`): sitting at a Helm (the player's vehicle is a `HelmSeat`).
- New built-in hint `void_reclaimer:helm` (`hint/BuiltinHints.HELM`, order 50, 30 seconds): "Helm linked. The mouse turns the ship. W A S D push it along my view, Space and Left Shift up and down, Q and E roll it. Backspace gets me up." Every key is a keybind component, so the card names the keys as the player has them bound. It has no `until`: nothing at the Helm means "learnt", so it stays its time (times the Notification Time).
- `docs/design/extension-points.md`: `helm` among the built-in hints and `at_helm` among the conditions. `docs/design/ui.md`: the plan line (5.1 done).
- Tests: new GameTest `HintGameTests.theHelmHintComesUpAtAHelm` (seats a test player in a real Helm's chair; not shown before, shown once seated). `HintTest` now expects six built-in hint files.
- **In-game checklist:** `/void_reclaimer hint reset @s`, `/void_reclaimer scene ship`, `/void_reclaimer debug sit`: within a second the "Thrusters online" card shows (order 0, until a thrust); `/void_reclaimer hint show @s helm` shows the "Helm linked" card above the hotbar with the bound keys, in three lines at 1280x720, GUI 3.
- **Known issue, seen here:** at a GUI 427 wide the card (240 wide) overlaps the top of the stack right of the hotbar when it is tall, as at the Helm ("Mechanical Drill"). Any card does, not only this one; fixed in the next PR.

## UI 2.2e (2 of 2): the HUD backgrounds' opacity (2026-11-06)
- New client option `hud.backgroundOpacity` ("HUD background opacity", 0 to 1, 1 by default): the HUD's backgrounds get see-through. They are the bars' empty tracks (the dust meter's, the health bar's, the Dust Sensor's, the pinned objective's), the box behind the signal map and the planetary grid's backdrop. A bar's fill and outline, the text and the marks stay solid.
- New `client/hud/HudBackground`: `of(argb)` scales a fill's alpha by the option; `fade` is the pure part. A fill carries its alpha in the vertex colour, so ImmediatelyFast's batching draws it the same.
- `HealthBarLayer` draws its outline as a frame (`renderOutline`) instead of a fill under the track, so a see-through track shows the world behind it. At opacity 1 it looks as before (the track pixel is still `#2A1A1C`).
- `DustMeterLayer.drawRows` takes the track's colour: the HUD passes it at the opacity, and the inventory screen keeps the solid track (`DustMeterLayer.TRACK`).
- `docs/design/ui.md`: the "Config" comfort paragraph describes the option; the plan line marks 2.2e done.
- Tests: `HudBackgroundTest` (3): at 1 the colour is kept and at 0 it is cleared, between those only the alpha scales, and out-of-range values are clamped. Fault-checked: with the opacity ignored, all three fail.
- **Seen in the client** (vrui1, 1280 x 720 at GUI 3): at 0 the dust meter's tracks, the pinned objective's track, the Dust Sensor's track and the map's box are gone, and the fills, the map's frame and the text stay. At 0.5, after `/damage`, the health bar's empty track blends with the block behind it (`(37,30,37)`, against `(42,26,28)` at 1). The option reloads live. Set back to 1 afterwards, and the world back to creative.
- **In-game checklist:** Config, HUD, "HUD background opacity" at 0, 0.5 and 1. Watch the dust meter, the health bar after damage, the Dust Sensor's bar, the pinned objective, the signal map (with a Signal Mapper) and the planetary grid on Earth.

## UI 2.2e (1 of 2): the HUD corners' size (2026-11-06)
- New client option `hud.hudScale` ("HUD corner size", 0 to 6, 0 by default): the HUD's corners, the dust meter and pinned objective at the top left and the signal bars and map at the top right, are drawn as if the GUI scale were that number, whatever the GUI scale is. 0 follows the GUI scale. A whole GUI scale keeps every pixel a whole number of screen pixels (the style guide: never scaled by a fraction). The other pieces keep the GUI scale.
- New pure `client/hud/HudScale` (the factor, edges turned between a corner's frame and the GUI's, rounded outwards, and the top right's shift) and `client/hud/HudCorners`, which wraps the four corner layers as `VoidReclaimerClient` registers them: a pose scale about the top left, or a shift and a scale about the top right. The layers draw as before; the top right ones still measure from the GUI's width, which lands on the screen's edge.
- A corner bigger than the GUI scale grows only as far as its quarter of the screen (half the width and half the height), so the two corners never meet each other or the pieces at the bottom; it never shrinks below the GUI scale to fit. On the smallest GUI (320 x 240) neither corner grows; at 1080p at GUI 2 (a GUI of 960 x 540) with the setting at 6, the top left is drawn at 6 (3 times its size) and the top right at 5 (2.5 times; the map's height is what stops it).
- The coupling between the corner and the top centre: `TopCentreLayer` keeps clear of the meter's right edge times the factor, and `PinnedObjectiveLayer` reads the top centre's bottom and left divided by it.
- `SignalMapperLayer` names its footprint (`WIDTH`, `HEIGHT`, the label's gap) for the fitting.
- `docs/design/ui.md`: the "Config" comfort paragraph describes the option; the plan line marks 2.2e's size done.
- Tests: `HudScaleTest` (4): 0 and the GUI scale draw as usual, every frame pixel is whole screen pixels and the top right's edge lands on the screen's, edges round outwards, and a big corner stays in its quarter at four screens and GUI scales 1 to 4. `HudSlotsTest`'s overlap check now runs with the top left at every size it is drawn at on each screen. Fault-checked with `tools/fault.py`: without the quarter cap, `aBigCornerStaysInItsQuarter` fails ("the top left leaves its quarter at 320x240, GUI 1, setting 2").
- **Seen in the client** (world vrui1, a linked Mech shell with a Signal Mapper, so both corners show): `quick.sh hud scale6` with `hudScale = 6` shows the top left at 4 and the top right at 3 at GUI 1280 x 720, both unchanged at 320 x 240, and no overlap at any of the eight sizes; at 1280 x 720 at GUI 3, `hudScale = 2` draws both corners at two thirds, sharp, the map still on the screen's right edge. The option reloads live when the file changes. Set back to 0 and the link woken afterwards.
- **In-game checklist:** Mods, Void Reclaimer, Config, HUD: "HUD corner size" set to each of 0 to 6 at GUI scales 2, 3 and 4. The dust meter, the pinned objective, the signal bars and the map grow or shrink in whole pixels; the top centre's lines move right of a big meter; the pinned objective goes under the top centre where they would meet.

## Known issues
- **The top centre band still ignores the map at the top right**, at any size (as before this change): on a narrow screen a wide top centre line can run under the map. `HudSlotsTest` leaves the top right out.
- **The quarter assumes the four built-in dust kinds.** A datapack with more kinds makes the meter taller than the fitting allows for, so a big top left can reach past half the screen's height.

## UI 2.5a: the HUD's scans and dust samples once a tick (2026-11-07)
- New `client/hud/PerTick`: a value the HUD works out at most once a client tick, shared by the frames until the next tick (a counter on `ClientTickEvent.Pre`), and worked out afresh within the tick for a new key (the body, compared by identity: a new level gives a new body) or a new number (a room). What a layer shows only changes on a tick, so this keeps ui.md's rule "nothing is rebuilt every frame" without changing what is drawn.
- Moved to once a tick:
  - the Storm Scanner's rock markers (`RockMarkerLayer`): the search for debris rocks within 48 blocks (`getEntitiesOfClass` each frame before), now a list of their positions;
  - the Dust Sensor's sample at the eyes (`DustSensorLayer`), which the markers and the top centre's lines each took once a frame, so twice;
  - the dust meter (`DustMeterLayer`): the kinds in order (each frame sorted the kind registry three to four times, and the inventory screen's rows once more), whether the body is in a cloud (a noise sample), and where the meter ends on the right (the top centre keeps clear of it).
- Tests: new `PerTickTest` (5): the frames of a tick share one value worked out once, the next tick works it out again, a new body or room does within the tick, keys are compared by identity, and a null (no sample outside deep space) is kept like any value. Fault check: dropping the tick from the comparison is caught (`theNextTickWorksItOutAgain`).
- `docs/design/ui.md`: the HUD rule names `PerTick`; the plan line splits 2.5 into a (this), b (the markers' order and labels) and c (the stacks' lines).
- **Seen in the client** (world vrui1, a full Mech with a Storm Scanner, in a Metallic cloud, a debris storm on): the cloud line, density bar and CORE/EDGE markers, the dust meter counting up, and the rock markers under each rock and at the screen's edges, as before.
- **In-game checklist:** in a cloud with a Dust Sensor, fly towards its core: the density, CORE and EDGE change smoothly; in a debris storm with a Storm Scanner, the rock dots follow the rocks.

## Known issues
- **Markers of different kinds put their labels over each other**: the death marker's "WRECK 756 b" and the Dust Sensor's "CORE 100 b" overlap when they point the same way, and a marker's label can sit on the top centre's weather line. Each marker layer keeps its own labels clear of each other (Wreck Finder, Ore Prospector) but not of the others'.
- The cloud scanner's outlines in the world (`client/render/CloudScannerRenderer`, not the HUD) still look up the clouds around the camera each frame; their shapes are cached.

## UI 6.5b: the igniter says what's wrong with a frame (2026-11-07)
- The plan's 6.5, second part. A Portal Igniter used on a frame that does not light now says why on the action bar, in place of failing in silence: the ring is not closed (or lies flat), the inside is too small or too big, or something is inside it. The igniter is still not used up when a frame fails.
- `PortalShape.find` now runs a private `check` that also says how far it got and why it stopped; `find` gives the same answers as before. `findAround` is the old search from each side of the clicked block, which `AtmosphericPortals.findFrame` uses. `problemAround` runs only when lighting fails: it searches again as if everything but frame blocks were empty, with a longer reach, so a whole ring with something inside reads as "something inside" and an oversized ring reads as "too big" from any of its blocks. Otherwise it gives the answer of the search that read the most of the ring. The CC peripheral's `findFrame` call does not pay for the second search.
- New fixed set `PortalShape.Problem` (OPEN, TOO_SMALL, TOO_BIG, BLOCKED), listed with the other "Outcomes of one action" in `docs/design/extension-points.md`.
- Tests: `PortalShapeTest` gains `aFrameThatDoesNotLightSaysWhy` (a gap, a stone in the top bar, a stone inside, a stone on the clicked block, too narrow, too low, too wide, too tall, one block alone) and `findAroundFindsTheFrameFromItsRing`; the GameTest `aBrokenFrameDoesNotLight` now checks a gap reads as not closed and, once mended, a stone inside reads as something inside.
- Fault caught: a whole ring with stone inside answered with the best failed search ("not closed") in place of "something inside". Not seen in a client: the action bar shows the message like any other.
- **In-game checklist:** build a portal frame with a gap and use a Portal Igniter on it: "The frame is not closed..."; close it and put stone inside: "Something is inside the frame..."; a 2-wide frame: "The frame is too small. It needs at least 3 by 3 blocks inside."

## UI 5.1b: key contexts for the Helm and the body (2026-11-07)
- New `client/input/SeatKeyContext`, two NeoForge key contexts: `HELM`, active at a Helm with no screen open, and `BODY`, active in a world away from a Helm with no screen open. Each conflicts with itself and vanilla's in-game and universal keys, never with the other.
- In `HELM`: roll, pitch, yaw, Free Look and Leave Seat. In `BODY`: the Module Wheel. A key in one isn't pressed or clicked while the other is active (NeoForge checks the context in `KeyMapping.isDown` and when it hands out clicks), so Left Alt is Free Look at the Helm and the Module Wheel elsewhere through the keys themselves, not only through checks in the code. A player who binds a Helm key onto a body key gets the one that fits where they are.
- `ClientPilotController`: when the player sits down or gets up, every key is set from the keyboard again (`KeyMapping.setAll`, as vanilla does when a screen closes). NeoForge drops a release while a key's context is off, so Left Alt let go after getting up would otherwise leave Free Look held at the next Helm.
- Unchanged: the dampener, RCS lock and Helm steering toggles work anywhere, as before; Separate, creative thrusters and Recall stay in-game keys (they share no key with a Helm key).
- Found while checking NeoForge's source (21.1): its Controls screen marks two keys on one key red whatever their contexts (`KeyMapping.same` falls back to comparing the keys), so Q/E (roll and vanilla's drop and inventory) and Left Alt stay red there. Only a mixin into the Controls list would change that; not done.
- Tests: new `SeatKeyContextTest` (3): the Helm's keys only at a Helm, the body's only away, never with a screen, and the two never conflict while each conflicts with in-game keys.
- `docs/design/ui.md`: "Keys" and the plan line.
- **In-game checklist:** at a Helm, hold Left Alt: free look, no Module Wheel; get up holding Left Alt and let go, sit again: the mouse steers (no free look stuck on); away from a Helm, Left Alt opens the Module Wheel and Q/E don't roll anything.

## UI 5.1a: a Leave Seat key, and Shift always heave-down at the Helm (2026-11-07)
- New key **Leave Seat** (`ModKeyMappings.LEAVE_SEAT`, `key.void_reclaimer.leave_seat`), Backspace by default (the owner's answer on the UI plan page, 2026-11-06).
- `ClientPilotController`: Shift is always heave-down at the Helm and never reaches vanilla, so heaving down while turning or strafing no longer gets the pilot up. A press of Leave Seat holds vanilla's sneak for `LEAVE_TICKS` (10) ticks or until the server lets the pilot go, so vanilla's own dismount runs (`Player.rideTick`), with the seat's dismount spot and any mod's mount event. One tick of sneak could be lost when two client ticks run between two of the server's. Presses away from a Helm are drained, so one can't get the player up the next time they sit down.
- With Leave Seat unbound, Shift gets up as before (when no other axis is held), so no one is kept in the chair; the HUD line and the message then name Shift.
- Sitting down at a Helm, vanilla's "Press Left Shift to Dismount" is replaced by "Press Backspace to leave the seat" (the bound key), before it is drawn, and read by the narrator.
- The pilot's rows right of the hotbar end with a dim line naming the key, "BACKSPACE: LEAVE SEAT", short "BACKSPACE: EXIT", which wraps onto two rows at GUI 320.
- The Helm's Ponder scene names the key ("…and press Backspace to get up").
- Tests: new `LeaveSeatTest` (2: a press holds the sneak for `LEAVE_TICKS` ticks, then none); `HudShortFormsTest` checks the short line wraps into two rows that fit at GUI 320; `HudSlotsTest`'s piloting stack has the line, two rows tall.
- `docs/design/ui.md`: "Keys", "HUD slots" and the plan line; the Helm's pending decision in PROGRESS.md is marked built.
- **In-game checklist:** sit at a Helm: the action bar says "Press Backspace to leave the seat"; hold Shift with and without W: the ship heaves down and the pilot stays; press Backspace: the pilot gets up beside the chair; unbind Leave Seat in Controls, sit, and Shift gets up again; the HUD's last pilot row names the key.

## UI 6.5a: link results in words (2026-11-07)
- The plan's 6.5, first part. A link, a wake or a shell order that fails now says why in words ("The link failed: the signal does not reach it"), not the result's code name ("The link failed: OUT_OF_RANGE"). The Uplink Seat, the body's own uplink and the shell orders all use it.
- `Links.Result.text()` gives the lang key `link.void_reclaimer.result.<name>`, one for each of the 20 results. The debug command `/void_reclaimer link` keeps the code name, for tests and bug reports.
- Tests: `LinkResultWordsTest` (2: every result has words that don't read as a code, and the key is the name in lower case).
- Fault caught: one result's words set back to its code name ("OUT_OF_RANGE"). Not seen in a client: the action bar shows the same message, with words where the code name was.
- **In-game checklist:** sit in an Uplink Seat and pick a shell out of the seat's signal: the action bar says "The link failed: the signal does not reach it"; link to a shell while already in one: "... you are in a shell already, so wake first".

## UI 2.5b: the markers' order and labels once a tick (2026-11-07)
- New `client/hud/EdgeMark`: a mark for the screen or its edge, worked out once a tick through `PerTick` (2.5a): where it is, its colour, and its label with the label's width. `EdgeMark.nearestFirst` sorts a layer's marks nearest first and labels the nearest few with how far off each is, in whole blocks. A frame now only projects each mark with the camera as it turns and draws it.
- Moved to once a tick: the Wreck Finder's and the Ore Prospector's sorting (every mark, each frame before), their labels and the Ore Prospector's colours; the nearest stations (`StationList.farthestFirstNearest`, a sort each frame before) and their labels; the Relic Scanner's labels; the death marker's check and label.
- **Bug fix:** the station marker's ring never showed. Its colour had no alpha (`0x9FE8FF`); a label drawn in such a colour is made opaque, but the shape is a fill, and a fill at alpha 0 draws nothing. Since 2.3 (a shape per marker kind) only the station's name and distance showed. It is `0xFF9FE8FF` now.
- Tests: new `EdgeMarkTest` (3): the nearest come first each in its own colour, only the nearest few are labelled, with the distance rounded to whole blocks and the width measured once, and no marks show nothing. Fault check: sorting farthest first is caught.
- `docs/design/ui.md`: the HUD rule names `EdgeMark`; the plan line marks 2.5b done.
- **In-game checklist:** with a Wreck Finder, turn: the nearest four wrecks keep their labels and the labels keep clear of each other; with an Ore Prospector the nearest eight ores are labelled in their colours; near a station its ring shows with its name.

## UI 4.5b: the milestone advancement tab (2026-11-07)
- The owner's call on the plan page (2026-11-06): our own advancement tab mirrors the milestones, vanilla's tabs stay. Built on 4.5a's trigger.
- New `datagen/ModAdvancementProvider` (registered in `DataGenerators` through NeoForge's `AdvancementProvider`) writes `data/void_reclaimer/advancement/milestones/*.json`, one per built-in milestone, each met by `void_reclaimer:milestone` naming it. Titles and descriptions are the milestones' own (`milestone.<ns>.<name>` and `.hint`); the root has its own two lang keys.
- The tree follows `docs/progression.md`: root (Awakening) > First Dust > Diversified > First Structure > Expansion > Starship > First Launches > Dense Swarm; then Structural Lattice > Complete Shell (challenge), and Earthfall (goal) > Restoration (goal) > Climate Shield > What They Left. Schematics are hidden children of the root; the relic logs are hidden children of Earthfall, Still Calling a challenge.
- A built-in milestone with no place in the tree fails datagen. `MilestoneTabTest` (fastTest) reads the generated files: every milestone has an advancement, each reaches the root, none shows a toast.
- A datapack's own milestones get no advancement from us; the datapack can add one with the trigger (docs/design/extension-points.md).
- Seen in the client (world vrui1): the "Void Reclaimer" tab on black, the trunk lit from the root to Starship, First Launches and Dense Swarm shown unlit with their hints, nothing hidden showing.
- **In-game checklist:** press L: a "Void Reclaimer" tab on black, the reached milestones lit, the next ones shown, schematics and logs hidden until found; reaching a milestone shows only the mod's milestone toast, no vanilla advancement toast.

## UI 4.5a: the milestone advancement trigger (2026-11-07)
- The owner's call on the plan page (2026-11-06): our own advancement tab mirrors the milestones and vanilla's tabs stay. This first PR is the trigger it is built on; the tab itself (datagen) is 4.5b.
- New extension point: the criterion trigger `void_reclaimer:milestone` (`replicator/MilestoneTrigger`, registered in the new `registry/ModTriggers`). Its optional `milestone` names one (a bare name is ours, through `ModCodecs.ID`); with none, any milestone meets it.
- `replicator/MilestoneAdvancements` fires it on `MilestoneReachedEvent`, and at log-in for every milestone the player has, so a save from before this, and an advancement a datapack adds later, catch up. `command/ModCommands` `milestone grant` fires it too, since a command grant posts no event.
- GameTest `ExtensionGameTests.theMilestoneTriggerMirrorsAMilestone` (x 197_500) with the test pack's `void_reclaimer_test:milestone_mirror`: reaching Awakening meets it, and so does the catch-up after `advancement revoke`. `ExtensionPointsListedTest.everyAdvancementTriggerIsListed` keeps `docs/design/extension-points.md` current.
- Known, debug only: `/void_reclaimer milestone revoke` leaves the mirror advancement done; `/advancement revoke` takes it.
- **In-game checklist:** none to see yet: the tab comes in 4.5b.

## UI 5.4: the orbit camera on O, as a toggle (2026-11-07)
- The owner's call on the plan page (2026-11-06): the orbit camera moves off middle mouse, which it shared with pick-block, to **O**, and is switched rather than held.
- `client/input/ModKeyMappings`: `ORBIT_CAMERA` defaults to O (a keyboard key). Minecraft saves every key in `options.txt`, defaults too, so a game that has run before keeps middle mouse, now as a toggle, until the key is reset in Controls.
- `client/camera/OrbitCamera`: each press in third person switches it, with "Orbit camera: ON. The mouse looks around me; [O] stops it." or "Orbit camera: OFF." on the action bar. A press in first person says "The orbit camera works in third person: [F5] changes the view." Going to first person turns it off (and says OFF). An open screen eases the view back without turning it off, so it orbits again when the screen closes.
- `client/camera/OrbitState.nextOn`, the pure rule, with `OrbitStateTest.theKeySwitchesItOnAndOffInThirdPersonOnly`.
- Lang: the key's name "Orbit Camera (toggle, third person)" and the three messages. The `orbitSensitivity` tooltip, `docs/design/body.md`, `docs/design/ui.md` ("Keys" and the plan line) and `docs/PLAYTEST.md` follow.
- **In-game checklist:** F5 to third person, O: ON on the action bar, the mouse swings the camera round the body and the body doesn't turn, scroll zooms; O again: OFF, the view eases back. O in first person: the message names F5. On, press F5 twice back to first person: OFF. On, open the inventory: the view eases back; close it: orbiting again.

## UI 5.2a: the pilot's axis rows in words, and the steering mode (2026-11-07)
- The plan's 5.2 ("labels instead of axis codes"), first part. Right of the hotbar at a Helm, the twelve codes ("F B R L U D", "RR RL NU ND YL YR") are now words: FWD BACK LEFT RIGHT UP DOWN, each lit by the ship's reach that way, and ROLL L R, PITCH U D, YAW L R, where the axis word is lit when both ways are covered, partly lit when either has any, and each letter by its own way.
- A row too wide for its room breaks between groups, never inside one (`PilotHudLayer.rows`, as few rows as fit, each as full as it can be). Where the words take more than two rows (GUI 320: three each, which pushed the stack into the top centre under a boss bar), the row shows its short form, codes in pairs: "F B  L R  U D" and "RL RR  PU PD" over "YL YR" (`PilotHudLayer.inWords`). From GUI 480 up the words show. `HudSlotsTest`'s tallest pilot stack is two rows per axis row plus the steering row, and finds no overlap.
- New row above the speed: "Steering MOUSE" or "Steering AIM" (short "STR MOUSE", "STR AIM"), from the player's flight settings, so no new network data.
- Tests: `PilotHudLayerTest` (rows, colours, every way shown once in each form), `HudShortFormsTest` (the codes fit two rows on GUI 320, the words show at GUI 480, the steering short forms fit), `HudSlotsTest` (the taller stack). Faults in `rows`, the colours and the fallback were each caught.
- Seen in the client (vrui1, `scene ship`, `debug sit`): "FWD BACK LEFT RIGHT" over "UP DOWN", "ROLL L R  PITCH U D" over "YAW L R", BACK dim on a ship with no thruster that way, "Steering MOUSE".
- **In-game checklist:** sit at a Helm on a vessel: the rows read in words, lit where thrusters face; at the smallest GUI (scale 4 on 1280x720 is 320 wide) the codes show in pairs; press the steering key: the row switches between MOUSE and AIM.
- Still to come in 5.2: the vessel's name, docked state, a prograde marker, vertical speed on Earth.

## UI 5.2b: the prograde marker, and the vertical speed on Earth (2026-11-07)
- The plan's 5.2, second part. While piloting, the centre slot shows where the ship is going: `client/hud/ProgradeLayer` (layer `void_reclaimer:prograde`, over the crosshair) turns the velocity the Helm already sends (along the Helm's forward, right and up) back into the world with the ship's pose as drawn (`ship/Prograde.world`, pure), and projects it with `ScreenProjection` like the markers. No new network data.
- A ring with a dot and three fins, 11 px square. While the way is behind the camera, the retrograde instead, the ring crossed through. Off the screen it waits at the edge in its direction, dim (24 px from the sides, 72 from the bottom, as the markers). Nothing under 0.1 b/s. Hidden by F1 and F3, and by id (`hud.hiddenLayers`).
- On Earth (`void_reclaimer:ruined_earth`), a new pilot row above the speed: "Vertical +1.2 b/s" (short "VS +1.2"), the world's up part of the same velocity, "0.0" when level.
- Checked: NeoForge 21.1's `Camera.setup` puts the event's roll into the camera's up and left vectors, so the projection already follows the ship view's roll (rule 5).
- Tests: `ProgradeTest` (the Helm's axes back into the world, a nose-up ship climbs at its forward speed, which way is ahead, the vertical speed's format), `ProgradeLayerTest` (both marks square, mirrored, different), `HudShortFormsTest` (the "VS" short form fits GUI 320; the test's font table now knows + and -), `HudSlotsTest` (the pilot stack one row taller). A grouped fault (no pose, `>` for `>=`, no level band) was caught: 3 failed.
- Seen in the client (vrui1, `scene ship`, `debug sit`): no marker at rest; after W the ring sits on the crosshair at 6.8 b/s; after D it moves right; off the screen it waits dim at the edge.
- **In-game checklist:** sit at a Helm, press W: the ring shows on the crosshair; press D: it slides right; look back with Free Look: the crossed ring shows; on Earth at a Helm, "Vertical" reads + climbing and - sinking.
- Still to come in 5.2: the vessel's name and docked state (5.2c).

## Known issues
- (Fixed 2026-11-07, `docs/progress/fix-joml-rotation-x.md`: both tests use `rotateX`, and `QuaterniondRotationXTest` guards it.) In JOML 1.10.5 (Minecraft's), `Quaterniond.rotationX` sets z where it should set w, so it is a half turn about a tilted axis, not a turn about X; `rotationY`, `rotationZ`, `rotateX` and `rotationAxis` are right. The main code doesn't use it; `BodyBoxesTest` (line 161) and `BodyBoxesResolveTest` (line 159) do, for a box "tilted 45°", so those two tests check a different box from the one they describe.
- In vrui1 the scene ship kept rolling at the Helm with the RCS lock on and no roll key held (roll -63, -127, -33 over a few seconds), its RCS thrusters at full throttle; it had hit other ships first. Not looked into.

## UI 2.4b: short forms right of the hotbar (2026-11-07)
- A row in the stack right of the hotbar that is wider than the room there now shows a short form instead of being cut with "...", and one still too wide wraps onto up to three rows (`HudPiece.fitted`, the forms longest first; `HudPiece.MAX_ROWS`). On the smallest GUI (320 wide) the room is 62 px.
- Short forms: "DMP ON" / "DMP OFF" (the dampener while flying, 64 and 70 px in full), "THR OFFLINE", "FALLING: DMP OFF" (wraps onto two rows), "BURN 80%" and "COOL 45%" (the afterburner), and for the pilot "PWR 19%" and "FUEL 19%" (the share left instead of the amounts, `PilotHudLayer.percent`: rounded down, never 0 while any is left nor 100 until full), "NO SHIP" and "NO THR". "TOO HEAVY: SINKING" and the speed to a ship wrap.
- The pilot's two holds become one row, "RCS DMP", each word lit while its hold is on, where "RCS lock OFF" and "Dampener OFF" don't both fit.
- A low supply keeps its LOW mark while it fits ("LOW PWR 24%"); where it doesn't ("LOW FUEL 24%" is 68 px), it shows the share alone in amber.
- `docs/design/ui.md`: "HUD slots" describes the short forms, the wrapping and the joined row; the plan line marks 2.4 done.
- Tests: new `HudShortFormsTest` (3): every short form fits the 62 px with its widest numbers (measured with the game font's widths for capitals, digits and %, failing on any other character), low energy keeps its mark, the falling warning breaks into two rows that fit, and a row shows its first form that fits. `PilotHudLayerTest` checks the share. `HudSlotsTest` now allows for a flight warning on two rows and the speed on three.
- **Seen in the client** (world vrui1, `quick.sh hud` sweeps at eight GUI sizes): flying, the smallest GUI shows "0.0 b/s" over "DMP ON" and every wider one "Dampener ON"; at a Helm (`scene ship`, `debug sit`) the smallest GUI shows "RCS DMP", "FUEL 99%" and "PWR 83%" where 427 x 240 shows "Dampener ON", "RCS lock ON", "FUEL 4.0k/4.0k mB" and "ENERGY 13k/16k FE". Nothing in the stack is cut there any more but the tool module's name ("Mechani...").
- **In-game checklist:** at GUI scale 4 on a 1280 x 720 window, fly with the dampener on and off ("DMP ON", "DMP OFF"), heat the afterburner ("BURN", then "COOL"), and sit at a Helm: one "RCS DMP" row whose words dim as each hold goes off.

## Known issues
- **The tool module's name right of the hotbar is still cut** on the smallest GUI ("Mechani..."): it has an icon and no short form.

## UI 2.5c: the stacks' lines and the pinned objective's once a tick (2026-11-07)
- The stack right of the hotbar (`RightOfHotbarLayer`) gathers its pieces once a tick for the room there (`PerTick`, keyed by the body and the room): the pilot's rows, the flight readout, the tether and the tool module make and measure their lines then, not each frame. A frame only places and draws them.
- The top centre (`TopCentreLayer`) does the same, keyed by the camera's entity: the Dust Sensor's lines, the ore the Ore Prospector follows and the weather. Where the dust meter ends is still read each frame, since the boss bars and the meter's width come with it.
- The pinned objective (`PinnedObjectiveLayer`) cuts its title and line to the width once a tick, keyed by the objective, so a new objective shows at once.
- What shows is unchanged. No new pure logic, so no new test: `PerTickTest` (2.5a) covers the memo, and `HudSlotsTest` the stacks' layout.
- `docs/design/ui.md`: the HUD rule lists the stacks and the pinned objective; the plan line marks 2.5c done, so step 2.5 is finished.
- **In-game checklist:** the stack right of the hotbar shows speed and the tool module, and the pilot's rows at a Helm; inside a dust cloud with a Dust Sensor the top centre shows its lines; the pinned objective shows at the top left and changes when a milestone is reached; change the GUI scale and the lines are cut to the new room at once.

## UI 3.2a: "systems online" at a new frame or sensor (2026-11-07)
- The plan's 3.2, first part. For a second after the body takes a frame of a new size class (Drone to Mech, ...) or a sensor not fitted before in this session, the HUD boots: a cyan scan line crosses the screen top to bottom in half a second over a light veil, while "SYSTEMS ONLINE" blinks a third of the way down with what came online under it ("Mech frame", "Wreck Finder"), on a dark box that fades with them (a HUD background, so `hud.backgroundOpacity` thins it); then the words hold and fade out. With reduce flashing on there is no line and no blink: the words fade in and out. Client only (`client/hud/BootLayer`, layer `void_reclaimer:boot`, over everything; `client/hud/SystemsBoot`, pure).
- Nothing at the first look at a player (joining, respawning, changing dimension): the body was already there.
- Tests: `SystemsBootTest` (no boot at the first look; a new frame boots and wins over its parts; only a sensor not seen this session boots; the line's sweep and the blink; with flashing reduced only a fade, rising then falling).
- Seen in the client (vrui1, at a Helm, `/tick rate 2` to slow it): the line with its glow and veil mid-screen, the words over their box, a sensor fitted again quiet. The first look found the words crossing a chat line, so they got their box.
- **In-game checklist:** `/void_reclaimer body preset @s mech` from a Drone: the line sweeps and "SYSTEMS ONLINE / Mech frame" shows; `/void_reclaimer body fit @s void_reclaimer:wreck_finder`: "Wreck Finder"; fit it again after taking it off: nothing; with reduce flashing on: a fade only.
- Still to come in 3.2: the log line that explains the new layer (3.2b).

## UI 2.4a: one set of units and words (2026-11-07)
- **Distances are in blocks** everywhere the player reads them: "19 b" on the HUD (the Dust Sensor's CORE and EDGE, the tether, the wreck marker, station markers, the Relic Scanner, the Ore Prospector, the Signal Mapper's height range, the Wreck Finder's three marks), "blocks" in screens and tooltips (the Probe screen's range, the respawn cards' "N blocks from here"). `debug prospect` says blocks too.
- **Speeds are in b/s** (blocks a second) everywhere: the flight and pilot readouts, the thruster and lander tooltips, the Body tab and `body get`.
- **Health is in health points, the health bar's own count**, never hearts. The hull plating's tooltip, a section's "+N health", the Body tab's health and the assembly view's "Health" row no longer halve the points. The hull plating's Replicator descriptions say 4, 12 and 40 health (were 2, 6 and 20 hearts).
- `docs/design/ui.md`: a new "Units" section.
- Tests: new `UnitsInTextTest` (2): no line in the generated `en_us.json` gives a distance in metres, a speed in m/s or health in hearts, and the check catches what it should (and lets "the dust meter", "+%s more" and "mB" through). `StatDeltaTest` now expects the assembly view's health in points. Fault-checked with `tools/fault.py`: a generated `m/s` put back is caught.
- **Seen in the client** (world vrui1, a Mech): the HUD reads "0.0 b/s", "WRECK 55 b" and the map's "±256 b"; the Body tab "12.7 b/s" and "20 health · reach +1" beside the bar's "18 / 20"; the Hull Plating Mk I tooltip "+4 health"; `body get` "top speed 12.7 b/s".
- **In-game checklist:** fly: the speed reads "b/s"; inside a cloud with a Dust Sensor: "CORE 12 b"; hover a Hull Plating Mk1: "+4 health"; the Body tab: "20 health · reach ..." for the Drone, matching the bar's "20 / 20".

## UI 5.2c: the vessel's name, and where it is docked (2026-11-07)
- The plan's 5.2, last part. While on a ship, the attitude box left of the hotbar has a third row over the heading: the vessel's name ("Vessel" when it has none), or, while a Docking Clamp holds it, "Docked: <station>" ("Docked" where that doesn't fit, or when the station has no name). The row takes no more room than the widest of the other two rows and cuts a long name with "..." (`PilotHudLayer.vesselForms`, `rowRoom`, `widestRow`). `HudSlots.ATTITUDE_ROWS` 2 -> 3, so the chat and the hint card keep clear of the taller block.
- Docking moves the vessel's blocks into the station's plot, so only the server knows a Helm is docked. The Helm looks once a second (and on its first tick) for a Docking Clamp on its ship whose docked blocks include it (`DockingClampBlockEntity.holds`), and its `Readout` carries `vessel`, `docked` and `dockedTo` (names cut to 64 characters). It goes to the pilot with the rest of the readout every tick.
- The Helm peripheral gained `getVesselName()`, `isDocked()` and `getDockedTo()` (`docs/CC_PERIPHERALS.md`).
- Tests: `AttitudeTest.theReadoutRoundTripsThroughItsCodec` (the new fields, and nothing left unread), `PilotHudLayerTest` (the row's forms for named, unnamed, docked and docked to an unnamed station; the row's room), `HudShortFormsTest` ("Docked" and "Vessel" fit over the attitude box at GUI 320; the test's font table now knows small letters), GameTests `aPilotStaysInTheChairThroughDockingAndRelease` (the docked Helm reads docked to "DockSeat" as the vessel's name; the released one reads its own name again, not docked) and `theHelmIsAPeripheral` (a Helm in the world names no vessel).
- **In-game checklist:** sit at a Helm on a named ship: its name shows over HDG; dock it at a station's clamp: within a second the row reads "Docked: <station>"; release: the name comes back.

## UI 7.1b: block ships are vessels (2026-11-07)
- The owner's call on the plan page (2026-11-06): a ship built from blocks (a Sable sub-level with a Helm and thrusters) reads **vessel**, so "ship" no longer means two things beside the Frigate size class (7.1a). Display text only: ids, keys, payloads and debug output keep "ship".
- `datagen/ModLangProvider`: "ship", "ships" and "block ship" in every lang value become "vessel", "vessels" (messages, the pilot HUD's "NOT ON A VESSEL" / "NO VESSEL", the key names "Vessel: Roll Left" and the rest, "Toggle RCS Lock (vessel)", the Helm hint, the Gyroscope's goggles line, the hull, thruster, Helm, clamp, envelope and Tractor Beam descriptions, the ship portal's messages). 54 lines.
- The Titan saucer's tooltip says "a body over 60 blocks long", not "a vessel": a Titan is a body.
- `client/ponder/MachineScenes`: the Ponder titles and texts for the Chemical Thruster, the Forge Energy parts, the Docking Clamp and the Helm (15 lines), and `docs/ponder-catalog.md`'s three titles.
- New `ShipWordsTest`: no lang value says "ship" or "ships" but the relic and schematic logs (`log.*`, the story's own ships); the size class reads Frigate. Config tooltips are left out until 7.1c.
- **In-game checklist:** Options > Controls: the Helm keys read "Vessel: Roll Left" and so on; `scene ship`, `debug sit`: the Helm hint says "The mouse turns the vessel"; sit in a Helm placed in the world, not on a vessel: the pilot HUD says "NOT ON A VESSEL"; the Helm's Ponder title is "Flying a Vessel from the Helm".

## Tool: the rest of the owner's plugins are committed (2026-11-07)
- `.claude/settings.json` gains the five plugins the owner enabled on 2026-11-07 beside jdtls-lsp, pyright-lsp and hookify: commit-commands, claude-md-management, context7, feature-dev and code-simplifier. The owner's answer at the start of the T14's 8-hour stretch: commit them in a small PR.
- How they fit this repo, for every session: jdtls hover is the quick API check for rule 5 (it indexes only the primary checkout); context7's docs are confirmed with a hover; commit-commands' `/commit` and `/commit-push-pr` are not used here (they skip the identity flags, `fastTest`, verify and `tools/ship.sh`, and the PR one calls GitHub); feature-dev and code-simplifier run sub-agents, so rule 9 applies.
- No code changes; nothing to check in game.

## UI 4.2a answer, part 2: the Systems list grouped under its categories (2026-11-07)
- Plan step 4.2a, the owner's answer of 2026-11-07 on the decisions page ("Pages are data, with no categories": "Add categories"). Part 2 of two: part 1 added the `void_reclaimer:codex_category` registry; here the Codex's Systems list shows it.
- **The list:** each category with an open page gets a heading row (its title in the accent colour, like the Controls table's headings, cut with a tooltip when too long), then its open pages in their order, then the next heading; "Other" comes last when a page has no category or one no pack has. A heading row is as tall as a page row, isn't clickable and doesn't light under the mouse. The wheel, the scroll bar and dragging count heading rows with page rows.
- **The chosen page** follows the list's order, so with no page chosen yet the Codex opens on the first page under the first heading (Flight, under Basics), as before.
- Code: `client/screen/CodexView`: `Row` (a heading or a page) and `rows(sections)`, the pure flattening; the list, its clicks, its wheel and its bar use the rows, and the page under the text uses the pages in that order.
- **Tests:** `CodexViewTest.eachHeadingStandsOverItsPages` (a fault leaving the headings out is caught). Client-checked: the headings over their pages, Flight chosen by default, a click on a heading changes nothing, a page opens on a click, the wheel scrolls past the headings.
- **In-game checklist:** open the Codex on Systems: "Basics" over Flight, Energy, Dust and the Dust Sensor, then "Making" over the Replicator, then "Self" over the Body (more show as milestones open them). Click a heading: nothing happens. Click a page: it opens. Scroll the list with the wheel and with the bar.

## UI 4.2a answer, part 1: Codex categories as data (2026-11-07)
- Plan step 4.2a, the owner's answer of 2026-11-07 on the decisions page ("Pages are data, with no categories": "Add categories"). Part 1 of two: the data and registry here; part 2 groups the Systems list under them.
- **The registry:** the synced datapack registry `void_reclaimer:codex_category` (`api/codex/CodexCategory`): an `order` (default 100, ties by id) and a `title` (default `codex_category.<ns>.<path>`; a datapack without a resource pack gives it inline). A page names its own with the new optional `category` field on `CodexEntry`; a page with none, or one no pack has, sits under "Other", last (`codex_category.void_reclaimer.other`). The unknown id is kept, as with the page's other ids. `CodexEntry` keeps its constructor from before categories (a page under none), so an addon that builds pages in code still compiles.
- **The grouping:** `codex/Codex.sections` turns pages, in their order, into headings by category order and then id, each keeping its pages' order, with "Other" last and no heading for a category with none of the pages.
- **Five built-in categories** (`codex/BuiltinCodex.CATEGORIES`, ten apart so a pack can put its own between them): Basics (flight, energy, dust, the Dust Sensor), Making (the Replicator, tools, machines), Self (the body, Backup Cores, the tether), Vessels (the Helm) and Restoration (Earth).
- **Debug:** `codex list <player>` prints the pages under their headings, as the Systems list will group them; under "Other", a page naming a category no pack has says which.
- Tests: unit `CodexEntryTest.aPageNamesItsCategory` (the field reads, bare ids ours, none is none, the old constructor gives none, the default title key), `pagesGroupUnderTheirCategoriesInOrder` (order then id, pages keep their order, "Other" last for none and unknown, no empty heading) and `theBuiltInPagesAreWhole` (each page in a built-in category, each category and "Other" with a lang line); GameTest `CodexGameTests.pagesGroupUnderTheirCategories` with the GameTest pack's `test_category` (order 5, between Basics and Making, an inline title) and `test_category_page`, and `test_entry` now naming a category no pack has.
- **Review:** the T14 session reviewed it (an extension point and synced data): no blockers. From its notes, `codex list` now sends each heading as a component, so it reads in the player's language. Left as they are: a pack category with the id `void_reclaimer:other` would share the Other heading's lang line (cosmetic, and our namespace is ours), and `BuiltinCodex.CATEGORIES` has no order (only datagen reads it).
- **In-game checklist:** `/void_reclaimer codex list @s`: five headings, Basics to Restoration, each over its pages, no "Other". Nothing changes in the Codex screen yet (part 2).

## Fix: `aSpinningShipsEdgeStillBreaks` no longer rides on a corner (2026-11-07)
- CI on `69594834` (the T14) failed `aSpinningShipsEdgeStillBreaks`: "0 of 3 glass broke, the deck going -2.96, 3.768 short of the wall". The same test passed on the Omen's CI of `837e77ff`, and earlier green runs broke only 1 of 3.
- **Cause, the test's scene:** the glass post stood a block off the deck's +x edge, where only the deck's corner reaches as it turns. The deck hit it every time (it bounced back at about 2.9 b/s in red and green runs alike), but `ShipCrash` looks for what a hull block hit from the block's centre, and the corner block's centre never got more than a sixth of a block into the post, so finding it went by where the spin stood on each tick; a slower, loaded machine moved that.
- **A try that was wrong:** the post right against the edge. The turning face then pushes the deck away gradually (-5.00 b/s), which is no crash: 0 of 3, every run.
- **Fix:** the deck has an arm, three iron blocks out from its +x edge, and the glass is one block where only the arm's tip sweeps through it head on: the tip block's centre passes 0.4 of a block inside it, 6.7 blocks from the middle at its nearest, past the 6.4 the deck's corners reach. Three runs: 1 of 1 broke each time, with the same numbers. The crash rule is unchanged.
- Fault check (`tools/fault.py`): with the point speed ignoring spin (`Motion.at` returning `speed` alone), the test fails.

## Known issues
- A ship's corner that only clips a block, by less than half a block, can pass it without breaking it: the look starts from hull block centres. Fine for play (a graze), and now kept out of the test.

## UI 6.1a: a station says what it would gather before it assembles (2026-11-07)
- The first half of UI 6.1 ("outline and count what would be gathered before it happens; failures say how many and where", `docs/design/ui.md`). This PR is the server side only: a check that assembling and setting down share, and a CC `preview()`. The sneak-use preview, its words and the outline are 6.1b.
- `station/StationAssembly.check(heart)` returns a `Check`: whether it is a set-down, the outcome, how many blocks it would gather, the heart's limit, the cells (what would be lifted, or the landing's footprint) and the problem cells, plus the tilt. `assemble()` and `disassemble()` now run the same check first, so a preview and the real thing cannot disagree.
- Too big: the cells where the count stopped are the problems (`station/AssemblyCells.frontier`, pure: the solid blocks next to the gathered set that are not in it). When Sable hands back no blocks, our own flood over the same 18 face-and-edge neighbours (`AssemblyCells.flood`, nearest first, capped) counts them.
- Set-down: not level (the tilt in degrees, `StationMath.tiltDegrees`), nothing to set down, still docked (the clamps' places), outside the world, blocked (every cell in the way). Outside the world is now checked before blocked: before, the first cell that failed decided which one you were told.
- CC: `preview()` on the Station Core and the Station Anchor returns `{action = "assemble"|"set_down", blocks, limit, problem = "none"|<outcome>, count}`; `count` is the number of problem cells, or the tilt rounded to whole degrees when it is not level. `docs/CC_PERIPHERALS.md` lists both.
- Tests: `AssemblyCellsTest` (4), `StationMathTest.theTiltIsHowFarUpLeansFromStraightUp`; GameTests `aStationPreviewCountsWhatItWouldGather` and `aSetDownPreviewSaysWhatIsInTheWay` (Aeronautics suite), and the CC peripheral tests now ask for `preview`.

## UI 6.2: helper drone links you can see (2026-11-07)
- The first step of Phase 6 (tools in the world). Linking a Helper Drone had no picture: the links were only chat lines when clicked, and a drone in flight showed nothing of what it was doing.
- Now, while a Helper Drone item is in either hand (`client/render/HelperLinksRenderer`, drawn after entities as lines and labels, so chunk rendering is untouched):
  - the item's own links are outlined in AI cyan, with a label each ("Source", "Mine near here", "Collect point", "Destination") and the route between them;
  - every drone within 64 blocks shows its links and route fainter, a line to where it is flying now in its status colour, and a mark over it: a glyph and a word, "✓ Working", "… Waiting", "▲ Low: going to charge", "▲ Blocked", "+ Charging", "- Idle: no links".
- The drone syncs its four links (`OPTIONAL_BLOCK_POS` entity data) and its status (`helper/HelperStatus`, worked out on the server each tick, since blocked and going home are server-only state). The pure parts are `helper/LinkMarks`: the marks, the legs between them and the link the drone is heading for.
- **Fix on the way:** the client never had a drone's links before, so `moving()` always read the ferry phase there, and miners and collectors never played the thrust animation in flight. They do now.
- `HelperStatus` is a fixed set (each value is a word over the drone, not content), listed in `docs/design/extension-points.md`.
- Tests: `LinkMarksTest` (6: marks, legs, heading for each job, the status order, an unknown id reads as idle); GameTest `aDronesLinksAndMarkAreSynced` (a ferry's and a half-linked miner's synced links equal their links, the ferry goes Working then Waiting at an empty chest, the half-linked one is Idle); the steering test now checks Blocked, the battery test Going home and Charging.
- Seen in a client (`/void_reclaimer scene drones`, 1280x720): link boxes, routes and the heading lines draw; marks read "✓ Working" and "… Waiting"; ✓ ▲ … + - all draw in the game's font (✓ from the fallback font, thinner). The first labels drew at about 60 % brightness, because they were drawn only in the see-through pass; they now draw like vanilla name tags, faint through blocks and in full colour in front. The labels are in the world, so the GUI scale does not change them. Fault checks: a status stuck at Working fails the sync, steering and battery tests; a miner's mine link not synced fails `aDronesLinksAndMarkAreSynced`.
- **In-game checklist:** place two chests, link a Helper Drone (source, destination) and release it. Hold a second Helper Drone item: the two chests are outlined faintly with a line between them, the drone has a line to the chest it is flying to and "✓ Working" over it. Empty the source: "… Waiting" in grey. Link the held item to a chest: a bright box labelled "Source". Put the item away: everything disappears.

## UI 6.4a: sectors in progress on the Planetary Grid (2026-11-07)
- Plan step 6.4a, built to the owner's answers of 2026-11-07 (on the decisions page, relayed by `reclaimer`): a third state on the grid for a sector whose Terraforming Spire tower is charging or pulsing.
- **The server's list of towers** (`terraform/SpireList`, `terraform/Spires`): an attachment `spires` on the Earth level, **not saved**, one row per assembled tower in a loaded chunk (where, its sector, whether it is at work). A tower writes its row from its own tick, and only when the row changes. Breaking or replacing the Spire removes it (`SpireBlock.onRemove`), and so does its chunk unloading (`ChunkEvent.Unload`). A far sector shows only whether it is restored.
- **What the grid carries** (`earth/PlanetMarks`, component `planet_marks`, synced but not saved): three bit sets, sectors in progress (at work and not yet restored), sectors with a tower, and sectors with a raised Data Monolith. They are refreshed with the map once a second. 6.4b will draw the towers and Monoliths.
- **On the grid** (`client/hud/PlanetaryGridLayer`): an amber plus (`Kit.CAUTION`) in a sector in progress, and "m in progress" in amber under "n of 16 sectors restored". The tooltip gets the same line. Both lines are now right-aligned to the map's right edge, and the backdrop widens to the left to hold them. Before, the centred count ran off the right of the screen.
- Tests: unit `SpireListTest` (3: bits per sector, off-planet rows, replace), `PlanetMarksTest` (4); GameTest `aTowerAtWorkShowsOnTheGrid` (an idle tower is listed, not in progress; a pulsing one is; a restored sector is not; a broken Spire's row goes at once). It checks its own sector only, as another test's tower may be at work elsewhere.
- **In-game checklist:** hold a Planetary Grid (`/give @s void_reclaimer:planetary_grid`) on Earth near a tower; start a pulse on an assembled tower with its cost in and its shaft turning. An amber plus appears on that sector within a second, with "1 in progress" under the count, and goes when the pulse ends and the sector turns green. Fly far enough that the tower's chunk unloads: the plus goes, and the sector shows only its colour.

## Known issues
- No GameTest covers a chunk unloading taking its tower off the list: a GameTest holds its chunks, and GameTest runs save no chunks. The unload handler is a few lines in `Spires.onChunkUnload`.

## UI 6.4d, PR 1: Holo Projector modes as a registry (2026-11-07)
- Plan step 6.4d, the first of three PRs (the owner's answer of 2026-11-06, "Anchor and Datapack Calls": `HoloDisplay.Mode` becomes a registry with a client renderer hook, so addons add modes; `reclaimer`'s rulings of 2026-11-07 for the shape). This PR is the server and data half; PR 2 is the client's renderer per mode, PR 3 the Earth globe's marks.
- **The registry** `void_reclaimer:holo_mode` (`api.holo.HoloMode`): a refresh, run when the mode is chosen and then every `every` ticks (read each time, so a config option drives it), and whether a line a program writes joins the mode's lines. The built-ins are in `display/HoloModes` under the ids in `HoloDisplay.Mode`: a readout composes its lines and a globe samples its progress every `holo.refreshTicks`, a map draws its picture every `holo.mapRefreshTicks`, text keeps written lines, and model, body and ship have no server work. Out of "Fixed sets".
- **`api.holo.HoloProjector`**, what a mode sees of a projector: its level and position, mode, source and subject, `show(mode, subject)`, `showLines(lines)` and `refresh()`. `HoloProjectorBlockEntity` implements it; its tick asks the shown mode whether it is due instead of a fixed list.
- **Saves:** `HoloDisplay.mode` is now an id through `ModCodecs.ID`. An old save's bare `"globe"` reads as `void_reclaimer:globe`, and an unknown id (an addon taken away) is kept and does nothing.
- What reads the mode: the goggles (an addon's mode says "Showing: <name>", from `holo_mode.<namespace>.<path>` in the lang file or its id), CC `getMode()` and CogScript (`"text"` for ours as before, the whole id for an addon's), the showcase exhibits, and the renderer, which draws a mode it has no picture for as its lines until PR 2.
- Tests: unit `HoloContentTest` (+2: a bare old save reads as ours; an addon's mode is kept and named whole), `HoloGogglesTest` (+1); GameTests `anAddonsModeRefreshesOnItsOwnBeatAndIsSaved` (the GameTest pack's `void_reclaimer_test:tally` mode) and `aModeThatIsGoneIsKeptAndDoesNothing`.
- **In-game checklist:** nothing a player sees changes. Place Holo Projectors showing text, a readout (sneak-use), a globe (`/void_reclaimer holo <pos> …` or CC `setGlobe("earth")`) and a map (CC `setMap()`); each looks and updates as before. A world saved before this PR keeps what its projectors showed.

## UI 4.2f: Collect output on every Codex view (2026-11-07)
- Plan step 4.2, the owner's answer of 2026-11-07 on the decisions page ("Collect only on the Journal": "Show it on every view").
- Collect output now shows on Systems and Controls too, so finished items can be taken from any Codex view. It keeps its place at the right of the button row, where it sits on the Replicator tab and the Journal.
- On Systems it took the place of Ponder and Recipes, so those two move to the row's left, before Collect, half of that space each (`ReplicatorScreen.init`). Change Keys on Controls already sits at the left.
- No unit test: a screen's layout, checked in the client (`quick.sh gui` shows no overlaps on any of the three views).
- **In-game checklist:** queue something and let it finish, then open the Codex: Collect output shows on Systems, Journal and Controls, in the same place, and takes the items. On a Systems page with both links (Flight), Ponder and Recipes sit at the left of the row and open as before.

## UI 4.2e: the Codex's Controls lists every key (2026-11-07)
- Plan step 4.2, the owner's answer of 2026-11-07 on the decisions page ("Controls: Movement first, in our words": "Keep as built" and "List every key, even for pages not open yet").
- Controls keeps Movement first and each open page's keys under its title, then adds "Other keys": the keys of the pages not open yet, in page order, and then our own key mappings (the `key.categories.void_reclaimer` category) that no page lists. Each shows once, and a key an open page already shows isn't repeated (`CodexView.otherKeys`).
- **Tests:** `CodexViewTest.otherKeysListsEveryKeyNoOpenPageShowsOnceEach`.
- **In-game checklist:** with few milestones (`milestone revoke` or a new world), open the Codex's Controls: Movement, the open pages' keys, then "Other keys" with the rest, such as the Signal Map's key. Grant every milestone: "Other keys" shrinks to the keys no page lists, or goes.

## UI 4.2a: the Codex's pages as data (2026-11-07)
- Plan step 4.2, the Codex, part a of three (the owner's order for the 2026-11-07 stretch: built with my defaults, every layout call on the decisions page). b is the screen, c the Ponder and JEI links.
- **The registry:** the synced datapack registry `void_reclaimer:codex` (`api/codex/CodexEntry`), one page per system, so a datapack or addon adds pages for its own. A page has an optional `after` milestone (none: open from the start), an `order` (default 100, ties by id), an `icon` item, the `keys` it lists with the player's bound keys, a `ponder` item whose scenes it opens, a `recipes` item it opens in JEI, and a `title` and `text` (defaults `codex.<ns>.<path>.title` and `.text`). Every id is ours when bare, and one nothing has (a removed mod's item, a milestone no pack has) is kept rather than failing the load: the page shows no icon or link for it, or never opens.
- **Which pages a player has:** `codex/Codex.visible` (open ones, by order and id) and `Codex.open`, from the registry and the milestones; the client will use them from the synced registry and synced milestones.
- **Twelve built-in pages** (`codex/BuiltinCodex`, in the AI's voice): flight, energy, dust, the Dust Sensor, the Replicator and the body at Awakening; tools and Backup Cores at First Dust; the tether at First Structure; machines at Diversified; the Helm at Starship; Earth at Earthfall (`docs/progression.md`). Movement keys are keybind arguments in the text, as in the hints; `keys` lists only our own mappings.
- **Debug:** `codex list <player>`: every page in order, open or locked for that player, with its fields.
- Tests: unit `CodexEntryTest` (defaults, every field, bare ids ours, unknown ids kept, default texts, a page opens at its milestone, the built-in pages whole: each reads, has a milestone, a unique order and both lang lines; off `fastTest`, as it needs text components); `BoundKeysInTextTest` now checks the Codex's texts' placeholders and keybinds, and that `keys` names our own mappings; GameTests `theBuiltInPagesAndAPacksPageLoad` (every built-in page and the GameTest pack's `test_entry` load; every icon, Ponder and recipe link is a real item) and `aPageWaitsForItsMilestone` (before the boot only a page with no milestone, after it the boot's pages in order, no First Dust page). The item check caught `atmospheric_portal`, a block with no item: Earth's icon is the Portal Frame.
- Faults caught: an icon naming no item; the order reversed; `open` ignoring the milestone; a page's title line missing; `keys` naming `key.jump`; the Helm's text one keybind short.
- **In-game checklist:** `/void_reclaimer codex list @s`: twelve pages, those at milestones you have marked open. Nothing shows in a screen yet (4.2b).

## UI 4.2a answer: the Replicator's AI core glyph on its Codex page (2026-11-07)
- The owner's answer of 2026-11-07 on the decisions page ("Codex icons": "A drawn icon for the Replicator"). The Replicator is built into the AI and has no item, so its page showed no icon; it now draws the AI core glyph. Part 1 of two: part 2 puts the same glyph on JEI's Replicator category (the answer "The Replicator tab's own icon", "A drawn AI core glyph").
- **Data:** `CodexEntry` gains an optional last field, `sprite` (a GUI sprite id, bare ids ours): drawn 16 by 16 in place of the `icon` item, in the Systems list and the page's header. One no resource pack has falls back to the item, so a datapack page can name a sprite that only its resource pack adds. A 9-argument constructor (with `category`, no sprite) is kept for addons, beside the 8-argument one.
- **Built in:** `BuiltinCodex.AI_CORE` = `void_reclaimer:icon/ai_core`, the Replicator page's sprite. `codex list` prints `, sprite <id>` after a page's icon.
- Code: `api/codex/CodexEntry`, `codex/BuiltinCodex`, `client/screen/CodexView` (`sprite(page)`, which skips a sprite the atlas doesn't have, and `drawIcon`, through `Kit.sprite` so its transparent edges blend), `command/ModCommands`.
- **Tests:** `CodexEntryTest.aPageMayDrawASprite` (the field round-trips; a page without one reads as empty); `CodexEntryTest.theBuiltInPagesAreWhole` now needs an icon or a sprite on every built-in page, and each sprite's PNG in our assets; `CodexGameTests.theBuiltInPagesAndAPacksPageLoad` checks the Replicator's sprite and that the test pack page's unknown sprite is kept. Faults caught: the Replicator losing its sprite (both the unit test and, in the generated page, the GameTest) and the codec field renamed. Client-checked: the glyph on the Replicator's row and in its page's header, the title beside it.
- **In-game checklist:** open the Codex on Systems: the Replicator row, under Making, shows the cyan ring glyph; click it: the page's header shows the glyph beside "Replicator". `/void_reclaimer codex list @s` shows `, sprite void_reclaimer:icon/ai_core` on the Replicator's line.

## Placeholder art
- `textures/gui/sprites/icon/ai_core.png` (16 by 16): a cyan ring round a bright eye with brass ticks, drawn by script in the style guide's ai_cyan, space_iron and brass ramps. Listed in `docs/art/ASSETS.md` with a Retro Diffusion prompt.

## UI 4.2i: change keys inside the Codex (2026-11-07)
- Plan step 4.2, the owner's answer of 2026-11-07 on the decisions page ("Change Keys opens vanilla's Key Binds": "Edit keys inside the Codex").
- On the Codex's Controls, every key row now changes its key in place. Hovering a row highlights it and says "Click to change this key, then press the new one. Esc keeps the old one." A click selects it and its key reads "> Press a key <". The next key pressed becomes its key, saved to the options at once (`Options.setKey`, then `KeyMapping.resetMapping`). The middle and side mouse buttons bind too; a left click elsewhere or on the same row, a right click, or Esc gives up and keeps the old key. While a row waits, every key goes to it first, so R and E bind rather than switch tabs, and Esc doesn't close the screen. Changing chips stops the wait.
- A key changed here is bound alone: one that had Ctrl, Shift or Alt with it loses that. Change Keys stays on Controls and opens vanilla's Key Binds, for other mods' keys and for keys with a modifier.
- **Tests:** `CodexViewTest.aClickFindsTheControlsRowUnderIt`, `onlyTheMiddleAndSideButtonsBindAKey`.
- **In-game checklist:** Codex, Controls: hover "Toggle Signal Map": the row lights with the hint. Click it: "> Press a key <". Press P: the row reads P, and P opens the map in the world. Click it again and press Esc: still P, and the screen stays open. Click it, then press the middle mouse button: "Middle Button". Rebind it to M afterwards.

## UI 4.2c: the Codex's Ponder and Recipes buttons (2026-11-07)
- Plan step 4.2, the Codex, part c of three, which finishes 4.2.
- **Under the chosen Systems page,** two buttons share the button row beneath the page's box:
  - **Ponder** opens the page's `ponder` item's scenes, when Ponder has scenes for it (`PonderIndex.getSceneAccess().doScenesExistForId`). Ponder's back arrow or Backspace comes back to the Codex; Esc closes everything, as it does wherever Ponder opens.
  - **Recipes** shows how the page's `recipes` item is made, in JEI's recipe screen (an output focus); Esc comes back.
  - Each shows only when the page has its link; Recipes only while JEI runs. The two keep their places, so Recipes stays on the right when a page has no Ponder link.
- **`client/screen/RecipeViewer`:** screens open recipes only through this, so they load without JEI. `VoidReclaimerJeiPlugin` fills it in `onRuntimeAvailable` and clears it in `onRuntimeUnavailable`. 4.6 (JEI follows the Replicator) will use it too.
- The Replicator screen now sets which buttons show at the end of `init`, not a tick later. Before, every button flashed up for the first frame on opening.
- Tests: `CodexEntryTest.theBuiltInPagesAreWhole` now also checks that each built-in page's Ponder link has a scene registered in `VoidReclaimerPonderPlugin`, by block id. Fault caught: Backup Cores' page pointing at the Dust Sensor, which has no scene.
- In the client (vrtest): Flight shows Recipes only, Backup Cores shows both. Ponder opened "Coming Back with a Backup Core" and Backspace came back to the same page. Recipes opened the Backup Core's Replicator recipe in JEI and Esc came back. After a close and reopen, the Codex was still on Systems with Backup Cores chosen. `gui` found no overlaps.
- **In-game checklist:** R, Codex, Systems. Flight: Recipes shows, Ponder doesn't. Backup Cores: both. Ponder: the scene plays, and Backspace comes back. Recipes: JEI shows the Backup Core's recipe, and Esc comes back.

## UI 4.2h: Esc in Ponder returns to the Codex (2026-11-07)
- Plan step 4.2, the owner's answer of 2026-11-07 on the decisions page ("Esc in Ponder closes everything": "Make Esc return to the Codex (patches Create)").
- Esc in a Ponder scene opened from the Codex's Ponder button now reopens the Codex, on the page it was on, instead of closing every screen. It goes straight back, past any scenes opened from the first one (Backspace and Ponder's back arrow still step back one at a time).
- No patch to Create: `client/screen/PonderReturn` handles `ScreenEvent.KeyPressed.Pre` on Ponder's screens (`NavigatableSimiScreen`). When Ponder's screen history (`ScreenOpener`) holds the Replicator screen, it cancels the key, empties the history as Ponder's own close does, and opens that screen again. Ponder opened anywhere else (the W key over an item, Create's own screens) keeps its Esc.
- No unit test: a key on a screen, checked in the client.
- **In-game checklist:** Codex, Systems, Machines, Ponder: the scene opens. Press Esc: the Codex is back on Machines. Open Ponder again, click a tag or a linked scene, press Esc: the Codex again. Hold W over a Create item in the inventory to open Ponder there and press Esc: every screen closes, as before.

## UI 4.2b: the Codex screen (2026-11-07)
- Plan step 4.2, the Codex, part b of three: the screen for 4.2a's pages. c is the Ponder and JEI links.
- **The Codex tab** takes the Logs tab's place in the one tab bar (`AiTabs.CODEX`, "Codex"). Its own row holds three chips:
  - **Journal:** the old Logs view (Objectives, logs, read hints), unchanged;
  - **Systems** (`client/screen/CodexView`): the open pages on the left (110 px, icon and title, a cut title whole in a tooltip), and on the right the chosen page: its icon and title in the accent colour, which stay put, then its text and a "Keys" heading over its keys, which scroll under them;
  - **Controls:** one table of keys. Movement comes first, the six movement keys under our own names ("Thrust up", not vanilla's "Jump"), then each open page's `keys` under its title. A key row shows the action dim on the left and the bound key on the right; an unbound key says "Not bound", dim.
- Every list scrolls by wheel and by its bar. **Change Keys** sits in the primary button's place on Controls and opens vanilla's Key Binds screen; Esc comes back to Controls. On the Codex tab, Collect output shows on the Journal only.
- The tab remembers its chip and the chosen page for the session. A log toast's key opens the Journal, and the Journal stays when the screen is laid out again (a resize, back from Change Keys).
- `itemAt` (JEI's look-up under the mouse) returns nothing on the Codex tab: before, it found queue and output items on the Logs tab, where neither is drawn.
- The toast line is now "Press %s to read it in the Codex." Player-facing config comments and the design docs say the Codex's Journal for the Logs tab (`ui.md`, `replicator-and-tools.md`, `relics.md`, `progression.md`).
- Tests: unit `CodexViewTest`: the list's rows fit the content box; the page keeps at least 170 px for its text, and the list, gap and page fill the box; the Journal is the first chip; the last chosen page stays chosen, else the first. That last test caught a crash before it shipped: `List.indexOf(null)` throws on an immutable list, which the first open of Systems would have hit, since nothing is chosen until the first click.
- Faults caught: the chosen page always the first; eleven list rows; the page's padding dropped from the width.
- In the client (vrtest, all twelve pages open): all three chips at GUI 1, 2 and 3; `gui` found no overlaps on Systems or Controls; Change Keys opens and Esc returns.
- **In-game checklist:** R, then the Codex tab: Journal shows the Objectives and logs; Systems lists the open pages, a click shows one, the wheel scrolls the list on the left and the text on the right; Controls lists Movement then each page's keys; Change Keys opens the key binds, Esc comes back; close and reopen: the same chip and page.

## Known issues
- `quick.sh scale N` leaves JEI's item list where it was at the old scale, so at scale 2 it draws over the screen until the screen is reopened. That's the test tool, not the game: a real scale change re-lays JEI out.

## UI 4.2d: Systems is the Codex's first chip (2026-11-07)
- Plan step 4.2, the owner's answer of 2026-11-07 on the decisions page ("Three chips: Journal, Systems, Controls": "Systems first").
- The Codex tab's chips now read Systems, Journal, Controls, and the Codex opens on Systems until another chip is chosen (it remembers the last one for the session, as before). A log's toast still opens the Journal: `ReplicatorScreen.Start.JOURNAL` picks it whatever was last.
- **Tests:** `CodexViewTest.systemsIsTheFirstChip` (the chip order and the page it opens on).
- **In-game checklist:** in a new session, open the Codex tab: Systems is lit, leftmost. Reach a milestone with only a log (`milestone grant`) and press R while its toast shows: the Journal opens.

## UI 4.2g: the Codex's Recipes and Uses buttons (2026-11-07)
- Plan step 4.2, the owner's answer of 2026-11-07 on the decisions page ("Recipes shows how it's made": "Both, as two buttons").
- Under a Systems page, a **Uses** button now sits beside Recipes: it opens JEI on what the page's `recipes` item is used in, as JEI's U key does. Ponder, Recipes and Uses share the row's left, a third each, before Collect output. Each still keeps its place and shows only when it has something to open: Uses only while JEI shows a recipe that uses the item, so a locked Replicator recipe doesn't count (`RecipeViewer.hasUses`, from the JEI plugin's input focus).
- `RecipeViewer.set` takes the uses viewer and its check beside the recipes ones; the JEI plugin fills all four and clears them when its runtime stops. The `recipes` field of a Codex page is unchanged and now drives both buttons (`docs/design/extension-points.md`).
- No unit test: the buttons only pass JEI's own lookups through; checked in the client.
- **In-game checklist:** on the Machines page, Ponder, Recipes and Uses sit at the left of the row and Collect output at the right. Uses opens JEI on the item's uses, and Esc comes back to the Codex. On a page whose item nothing uses yet, Uses is hidden.

## Known issues
- JEI's uses of a block open on its "Block Tags" category first (the Machines page's item lists `minecraft:mineable/pickaxe` before its machine recipes), as JEI's own U key does; JEI picks the order.

## UI 5.3a: the way in to a Docking Clamp, worked out on the server (2026-11-07)
- Plan step 5.3 (docking mode), part a: the data. The Helm now knows the way in to the nearest free Docking Clamp on another ship, every tick, and sends it with the pilot's readout; part b draws it on the pilot HUD.
- **What it says** (`ship/DockingApproach`, in the Helm's `Readout` as `approach`): the station's name; how far the hull is from the cell in front of the clamp's face (`StationMath.distanceToBlocks`, from the vessel's plot bounds); how fast it closes on the face, with the station's own spin counted (`ShipHistory` point velocities: the station's at that cell, the vessel's where its hull is nearest it, `StationMath.nearestInBlocks`, so a vessel turning to line up far out doesn't read its own turn as closing); the drift along the Helm's forward, right and up; how far it is turned and leaning against the station (`yawResidualDegrees`, `tiltDegrees`) and the clamp's 10° tolerance; whether the clamp is powered and its face clear; `ready()` when all of those would let the clamp take it; the cell's world point, for part b's marker; and, for two seconds after the clamp turned this ship away, why (misaligned, or blocked when its landing cells are taken).
- **Finding the clamp:** clamps register themselves when they load on the server (`DockingClampBlockEntity.loaded(level)`, a weak set, pruned as it is read); the Helm picks the nearest within 64 blocks of its hull that holds nothing and stands on another ship, again every 10 ticks or when its clamp goes or fills. None while docked.
- **CC:** the Helm's `getApproach()`: nil, or a table (`station`, `distance`, `closing`, `drift`, `yaw`, `level`, `tolerance`, `powered`, `faceClear`, `ready`, `point`, and `refused` while set).
- Code: `ship/DockingApproach` (new), `ship/HelmBlockEntity` (`Readout.approach` and its codec, `approach(...)`), `station/DockingClampBlockEntity` (`loaded`, `refusal`, `ALIGN_DEGREES` public), `station/StationMath.distanceToBlocks`, `compat/cc/HelmPeripheral.getApproach`.
- **Tests:** `StationMathTest.theDistanceToBlocksCountsTheirFarFaces` and `theNearestPointOfBlocksIsOnTheirSurface`; `AttitudeTest.theApproachRoundTripsWithTheReadout` and `anApproachIsReadyOnlyWhenTheClampWouldTakeTheShip`; `StationGameTests.aHelmShowsTheWayInToAClamp` (a ship two blocks off a clamp reads the station, a block and a half, square and level, unpowered; turned 20° into contact, the clamp answers misaligned and the readout says so); `CCPeripheralGameTests.theHelmIsAPeripheral` lists `getApproach`. Faults caught: the clamp not recording its refusal (the GameTest), `getApproach` never nil (the peripheral test), the codec dropping the approach and `ready()` ignoring the lean (`AttitudeTest`).
- **In-game checklist:** none to see yet (part b draws it). With CC: a computer beside a Helm on a ship near a station's clamp: `peripheral.wrap("left").getApproach()` gives the table; it turns nil once the ship docks.

## Review (the T14 session, rule 9)
- OK to land: the codec is symmetric, the weak set is touched only on the server thread (NeoForge calls `onLoad` from the server's block-entity tick, Sable plots included), walking the loaded clamps every 10 ticks costs microseconds, and the closing sign is right.
- Fixed from it: the vessel's speed is taken where its hull is nearest the face, not at the face up to 64 blocks out (a 5°/s turn there read about 5 b/s of false closing); the drift is written as exactly three floats, as read; a clamp put back without loading again (`clearRemoved`) rejoins the list; `ready()`'s doc says the landing cells are left to the clamp.

## UI 5.3b: docking mode on the pilot's HUD (2026-11-07)
- Plan step 5.3 (docking mode), part b: the client draws the way in that part a works out on the server (the Helm's `Readout.approach`).
- **The target** (`client/hud/DockingLayer`, layer `void_reclaimer:docking`, over the prograde marker): on the cell in front of the clamp's face, four corners round a dot, 11 px square like the prograde marker so the two read apart. Green when the clamp would take the vessel, red for two seconds after it turned the vessel away, otherwise cyan. Off the screen it waits at the edge in its direction, dim. It moves out of the top pieces' boxes like every other mark (`HudKeepOut`). It is drawn after the rows, with the text flushed first (text is batched and would land on top), because close in the clamp's front cell is often just under the crosshair, where the block is.
- **The block**: four centred rows, 14 px under the crosshair, top first:
  - the station and how far the hull is from that cell ("DOCK DockAhead: 3.5 b");
  - the closing speed ("CLOSING 0.8 b/s", or "BACKING OFF 0.4 b/s");
  - the alignment against the tolerance ("YAW 3° LEVEL 1° MAX 10°"), amber past it;
  - the verdict:
    - a refusal first, red ("TURNED AWAY: LINE UP", "TURNED AWAY: NO ROOM");
    - else what the clamp still needs, amber (power, then a clear face, then lining up);
    - else "READY: TOUCH THE CLAMP", green.
- Code:
  - `client/hud/DockingLayer` (new);
  - `ProgradeLayer.draw`, shared;
  - the layer in `VoidReclaimerClient`;
  - `hud.hiddenLayers`'s comment lists `docking`;
  - eleven `hud.void_reclaimer.docking.*` lang keys.
- **Tests:**
  - `DockingLayerTest`: the target's shape; the verdict's order and its colours; the rows; every row within the block's 188 px (the hotbar and its gaps); every verdict within the 136 px left at GUI 320 x 240.
  - `HudSlotsTest.theBottomOfTheScreenClearsAtAnyWidth` now puts the block on screen at every GUI size, for a pilot on a ship.
- **In-game checklist:**
  1. `showcase build station`, `showcase tour station`, `debug sit`.
  2. The block reads the station, 0.0 b, and "CLAMP NEEDS REDSTONE".
  3. The target sits on the clamp's front cell.
  4. Pull the lever: the vessel docks and the block goes.
  5. Fly off: it comes back within 64 blocks.
  6. `hud docking` while seated: the block clear of everything at all eight GUI sizes; at 320 x 240 only the station row is cut.
- **Seen in the client (2026-11-07):** steps 1 to 3 and 6. The block read "DOCK Showcase station: 0.0 b", "CLOSING 0.0 b/s", "YAW 0° LEVEL 0° MAX 10°" and an amber "CLAMP NEEDS REDSTONE"; with the bow already in the front cell, the target waits dim at the bottom margin over the verdict, like the prograde marker. Not seen: step 4 (the lever could not be reached from the seat in the headless client); the block going while docked is 5.3a's server rule (`HelmBlockEntity` sends no approach while docked).

## Known issues
- A hint card above the hotbar (for example "Helm linked" on first sitting) covers the block's top rows until it goes, about 20 seconds. Both are short-lived; left as is.

## UI fixes: HUD marks keep clear of the top pieces, and Jade's box moves under the top centre (2026-11-07)
- The last two of the six problems found while taking the UI screenshots (https://claude.ai/artifact/NSmqq4p5QKf2qHwB6SP9s3), client-side:
  - **Marks and labels keep out of the HUD's top pieces.** The dust meter, the pinned objective, the top centre's lines, the signal bars and the signal map each claim the box they drew this frame (`client/hud/HudKeepOut`, in their pose's units, so a bigger HUD corner claims more, with 3 px round each). Every HUD mark (wrecks, stations, relics, ore, rocks, the death mark, the dust cloud, prograde) and its label moves straight down out of those boxes (`KeepOut`). A WRECK label that read "600WRECK 3217 b" against the meter's amounts now sits under the meter.
  - **Jade's box moves under the top centre's lines** ("No dust detected", the signal, ore, weather) instead of drawing over them: a Jade before-render callback (`client/hud/JadeClearance`, reached only from the Jade plugin's client side) moves its box under the stack, and ours stay put. Checked in Jade 15.10.6's bytecode: Jade works out its box each frame, calls the callbacks, then draws at the box's place.
- Tests: `KeepOutTest` (4). Fault caught: a box that touches a piece left where it was (3 failed).
- Seen in a client (1280x720, GUI 2): at the portal frame, Jade's "Atmospheric Portal Frame" box sits under "No dust detected", and the WRECK label sits under the dust meter with its mark right of it. Not seen: a mark pinned into the meter's corner itself (the wreck stayed at the left edge's middle while behind me); the unit tests cover it.
- Corrects the PR before (`ui-shot-fixes`): chat does not cross the Helm's rows while it is closed; it only does while the chat is open for typing, where vanilla places it, by design.
- **In-game checklist:** with Jade installed, look at any block while the Dust Sensor's line shows at the top centre: Jade's box is under the line. Turn until a wreck or station mark reaches the top left: its label stays off the dust meter.

## UI 4.6b answers: JEI shows every recipe in creative and refreshes at once (2026-11-07)
- Plan step 4.6b, the owner's answers of 2026-11-07 on the decisions page ("Locked recipes hidden, in creative too" and "Checked once a second").
- **Creative shows everything:** in creative, JEI shows every Replicator recipe, locked or not; back in survival the locked ones hide again. The Replicator itself still shows a locked design as "???" in creative. The rule is `LockedRecipes.hides(creative, unlocked)`.
- **At once:** a recipe shows on the tick its milestone reaches the client, no longer up to a second later. Each client tick the plugin compares the player's milestones (from the Replicator's synced data) and the game mode with the ones JEI's hidden set was last brought up to date for (`LockedRecipes.changed`/`seen`), and asks JEI only when one changed. A sync brings a new list, so an unchanged one is skipped by reference, and a job's sync with the same milestones costs one list comparison.
- `docs/design/replicator-and-tools.md` also drops the stale "There is no JEI recipe transfer" sentence, since 4.6e wired "+".
- **Tests:** `LockedRecipesTest` gains `anUpdateIsDueOnlyWhenTheMilestonesOrTheGameModeChange` and `creativeShowsEveryRecipe`. Fault-checked: ignoring creative in `hides` and ignoring the game mode in `changed` each fail a test.
- **In-game checklist:** in survival with Structural Lattice revoked (`milestone revoke @s void_reclaimer:dyson_tier_3`), R over a Core Mk IV shows nothing. `/gamemode creative`, and R shows its Replicator recipe ("Unlocked by: Structural Lattice"). Back in survival it is gone again. `milestone grant` it, then straight away R over the Core shows the recipe while the milestone's toast is still up.
- Seen in the client: all four, as above.

## UI 4.6a: JEI's Replicator category draws real dust icons (2026-11-07)
- Plan step 4.6, JEI follows the Replicator, part a of four (b: locked recipes hidden until unlocked; c: lookups from Fabricator rows and Body parts; d: the Monolith's button inside its panel). Audit finding C10.
- **Costs:** JEI's Replicator category draws each cost as the kind's own icon (`DustIcons`, as on the Replicator's rows) and its amount, where it drew a plain coloured square.
- **Tooltip:** hovering a cost's icon or number shows the Replicator's own line, "Metallic: 36 held, 10 needed" (`replicator.void_reclaimer.cost_tooltip`), with the dust the player holds now. The gap between two costs shows nothing, as in the Replicator.
- **Category icon:** the four dust kinds' icons in a 2x2 square (the first four in kind order, scaled to 16 px). It was the Dust Sensor's item, which suggested the sensor makes things; the Replicator is built in and has no item.
- No unit test: the change is drawing and a hover inside JEI's category, and the JEI API is not on the unit test classpath. Checked in the client instead.
- In the client (vrtest): the Codex, Systems, Flight, Recipes opened the Thruster's Replicator recipe with the metallic and silicate icons, "10" and "5". Hovering them showed "Metallic: 36 held, 10 needed" and "Silicate: 36 held, 5 needed"; the gap between showed nothing. The category tab showed the four-dust square.
- **In-game checklist:** open any Replicator recipe in JEI (the Codex's Recipes button, or R on a thruster). The costs have dust icons; hover each for held and needed; JEI's category tab shows the four dust icons.

## UI 4.6a answer: JEI's Replicator category wears the AI core glyph (2026-11-07)
- The owner's answer of 2026-11-07 on the decisions page ("JEI category icon": "The Replicator tab's own icon", "A drawn AI core glyph (new art)"). Part 2 of two: part 1 (merge dcc9f8a4) drew the glyph on the Replicator's Codex page.
- **The icon:** JEI's Replicator category shows the AI core glyph (`BuiltinCodex.AI_CORE`, the same sprite as the Codex page) instead of the four dust kinds in a square. The Replicator is built into the AI and has no item, so the glyph is its mark wherever it appears.
- Code: `compat/jei/ReplicatorJeiCategory`: `AiCoreIcon`, a 16 by 16 `IDrawable` that draws the sprite with blending on, replaces `DustKindsIcon`.
- **Tests:** none new: it only draws, and `CodexEntryTest.theBuiltInPagesAreWhole` already checks the glyph's PNG is in our assets. Client-checked: the glyph on the Replicator category's tab in JEI's recipe view.
- **In-game checklist:** open the Codex on Systems, choose Tools and press Recipes (or press R over any Replicator recipe): JEI's Replicator tab shows the cyan ring glyph.

## UI 4.6b: JEI hides the Replicator's locked recipes (2026-11-07)
- Plan step 4.6, JEI follows the Replicator, part b of four. The rest of audit finding C10: JEI showed every Replicator recipe, so its list spoiled what the Replicator itself hides as "???".
- **Hidden until unlocked:** `VoidReclaimerJeiPlugin` hides every Replicator recipe whose milestone the player has not reached, as soon as JEI's runtime starts, and checks again once a second on the client tick; a recipe shows again within a second of its milestone. JEI is told only what changed (`compat/jei/LockedRecipes`, which holds no JEI types, so it is unit tested). A new runtime (joining a world, a recipe reload) starts with nothing hidden, so the set is cleared with it.
- **The Codex's Recipes button** hides while JEI shows no recipe for its item, which is when its only recipes are locked Replicator ones (`RecipeViewer.hasRecipes`, JEI's category and recipe lookups with the item as output; hidden recipes don't count).
- Only the Replicator's recipes are gated: machine and Fabricator recipes have no milestone and stay visible.
- Tests: `LockedRecipesTest` (3): each locked recipe is hidden once, an unlocked one comes back, a recipe that is gone comes back, and `clear` starts over. Faults caught: telling JEI to hide a recipe again on every check, and never showing a hidden recipe again.
- In the client (vrtest): with Structural Lattice (`dyson_tier_3`) revoked, R over a Core Mk IV opened nothing; two seconds after granting it back, R showed its Replicator recipe. With The Starship revoked, the Codex's Ruined Earth page showed Ponder only; after the grant, Ponder and Recipes. Flight's Recipes button still shows.
- **In-game checklist:** on a fresh body, look up a late item (say the Mechanical Drill) in JEI: no Replicator recipe. `/void_reclaimer milestone grant @s <its milestone>`: within a second its recipe is back. The Codex's Recipes button on a page whose item is still locked is hidden.

## UI 4.6c: JEI's lookups work on the Fabricator and the Body tab (2026-11-07)
- Plan step 4.6, JEI follows the Replicator, part c of four. Audit finding A5: R and U worked over the Replicator's items but not over Fabricator rows or Body-tab parts.
- **Fabricator:** `FabricatorScreen.itemAt` gives JEI the item under the mouse: a list row's result (anywhere on the row), a ghost cell or the Grid's result, or a queued job. `VoidReclaimerJeiPlugin` registers a container handler for the screen that hands it to JEI, so R shows how it is made and U what it is used in.
- **Body tab:** `BodyPanel` remembers which item the mouse was on when it last drew (an installed section or module, a part that fits, or a design to queue) and where, and `ReplicatorScreen.itemAt` asks it on the Body tab. Over anything else it gives nothing.
- JEI's "+" (recipe transfer) to queue a recipe in the Fabricator comes in its own PR next (the owner's answer of 2026-11-07).
- No unit test: these are hit tests on drawn screens, checked in the client.
- **In-game checklist:** at a Fabricator, hover a list row and press R, then U; switch to the Grid, lay out a recipe, hover a ghost cell and the result and press R; queue a job and press R over it. On the Body tab, choose a socket, hover the installed part and a fitting part in the list, and press R.
- Seen in the client: R over a Fabricator row (Acacia Fence) and over a queued job (Acacia Boat) opens its crafting recipe, with the Fabricator among the catalysts; R over the Body tab's installed Drone Hull opens its Replicator recipe.

## Known issues
- **Coming back from JEI, the Body tab has lost its chosen socket:** the screen is set up again on return and the panel starts with nothing chosen. It's older than this PR, but the lookups make it show. Not checked: the Grid's ghost cells, which go through the same hit test as the rows.

## UI 4.6a answer: JEI's cost tooltip says what's needed and where it is found (2026-11-07)
- Plan step 4.6a, the owner's answer of 2026-11-07 on the decisions page ("The cost tooltip": "Only what's needed" and "Also say where that dust is found").
- Hovering a dust cost in JEI's Replicator category now shows "Metallic: 40 needed" (it no longer says how much is held) and under it, in grey, "Found in Metallic clouds (about 1 cloud in 3)". The share comes from the kinds' cloud weights, so a datapack's kind gets its own line: `DustKinds.oneCloudIn` gives about one cloud in how many, as `DustKinds.pick` chooses them. Above two clouds in three it says "most clouds"; a kind at weight 0 says "Found in no cloud." Built in: Metallic and Silicate 1 in 3, Ice 1 in 5, Carbon 1 in 7.
- The Replicator's own tooltip keeps "held" and "needed": that is where the thing is made.
- **Tests:** `DustFieldTest.theCostTooltipSaysAboutOneCloudInHowManyHoldsAKind` (built-in kinds, a kind at weight 0, one in most clouds, an unknown id).
- **In-game checklist:** R over any Replicator-made item (a Thruster Mk I) and hover a cost's icon or number in JEI: two lines, "<Kind>: N needed" and the grey "Found in ..." line.
- Seen in the client: "Metallic: 10 needed" over "Found in Metallic clouds (about 1 cloud in 3)." on Thruster Mk I.

## Known issues
- JEI's Fabricator category still draws its dust costs as plain coloured squares with no tooltip; only the Replicator's category has the icons and the tooltip.

## UI 4.6e: JEI's "+" queues a recipe in the Fabricator (2026-11-07)
- Plan step 4.6, JEI follows the Replicator. The owner's answer of 2026-11-07: JEI's "+" queues the recipe in the Fabricator.
- **`compat/jei/FabricatorTransfer`** is a recipe transfer handler for `FabricatorMenu`, registered twice: once for crafting recipes and once for the Fabricator's own (`void_reclaimer:fabricating`). "+" on a recipe looked up from the Fabricator's screen sends `FabricatorActionPayload.queue`, as a click on its row does. It queues one job, or with shift as many as the queue holds. Nothing moves into a grid: the job takes its items from the body, and JEI goes back to the Fabricator's screen.
- **Grey when it would be refused:** `Fabricator.predict` gives the answer `Fabricator.queue` would, checked in the same order, without paying or asking addons. The checks run in this order: a recipe it runs, known (limited crafting), room, energy, the dust (own recipes), the items, the output fit. Over a grey "+", JEI shows the server's own action-bar line (`message.void_reclaimer.fabricator.*`, or "That opens at %s." for an own recipe's milestone). For missing items, the slots the body is short of show red (`Fabricator.shortOf`, from `Fabricator.needs`). Only an addon's refusal (`FabricatorJobQueuedEvent`) can't be foreseen; then the server says so on the action bar as before.
- **Tests:** `FabricatorShortOfTest` covers which slots show red (it needs a Bootstrap, so it runs under `test`, not `fastTest`). In `FabricatorGameTests`, every queue now goes through a helper that first asks `predict` and fails when the two answers differ. That covers the sticks, the bucket, every refusal (missing items, special recipes, a full queue, no energy, limited crafting) and the own recipes (dust, milestone).
- **In-game checklist:** at a Fabricator, carrying 3 oak planks, open a planks recipe from JEI (U over the planks). "+" on Oak Button queues it, and JEI goes back to the Fabricator with Queue 1/8 and 2 planks left. "+" on Oak Door is grey; hovering it shows "You don't carry what that takes." with the plank slots red.
- Seen in the client: both, as above.

## Known issues
- JEI's tooltip over "+" reads "Move Items" with "[CLICK to craft one]" and "[SHIFT + CLICK to craft many]". That is JEI's own text: nothing moves, but one and many fit.
- Not checked in the client: "+" on the Fabricator's own recipe category. It runs the same handler and payload as crafting recipes, and the GameTest checks its prediction.

## UI 4.3b: kit panels for the assembly view, module wheel and side preview; the inventory's band closed (2026-11-07)
- The second half of plan step 4.3 (one style).
- **Inventory:** the slots start just under the tab bar (`BodyInventoryMenu.GRID_Y` 44 → 24), closing the empty band where its own tabs were. The dust reserves move under the hotbar, in the slots' panel, and the body preview takes the whole height on the right (132 → 210 px tall).
- **Assembly view:** the kit's frame round the whole screen, reaching in up to 18 px where the screen has room (none at 1280x720 and GUI 3, where its band shows in the gutters only); the tree and the details on kit insets; the title on a plate; the blueprint grid in the AI cyan's mid tone; the grid label dim; socket markers the kit's cyan; the stat-change box a kit inset.
- **Side preview** (the body beside the Replicator's Body tab on roomy screens): a small kit panel of its own, which now stops before the Replicator's frame (it covered the frame's left edge, as its position was worked out from the content's edge).
- **Module wheel:** kit cells (dark outline, steel rim, cyan on the active tool, plum inside, the selected blue under the mouse); its title and the hovered tool's name on plates, so they read over the world.
- Tests: `SidePreviewTest` gains `theBoxStopsShortOfTheFrame`. Fault caught: a box reaching into the frame.
- Seen in a client: the inventory (GUI 3), the assembly view (GUI 3 and 2), the Body tab's side preview (GUI 2), the module wheel (GUI 3); `quick.sh gui` reports no overlaps on the inventory and the assembly view.
- **In-game checklist:** press E: slots just under the bar, dust reserves under the hotbar, the body tall on the right. Press R, Body, 3D view: the kit frame round the screen. At GUI scale 2, the Body tab's body preview sits left of the panel in its own frame, not over it. Hold Left Alt with two tool modules: kit cells.

## UI 4.6d: the Monolith's Raise the Shield button in a row of its own (2026-11-07)
- Plan step 4.6, JEI follows the Replicator, part d. Audit finding A4: the button sat beside the panel, past the kit's frame, so JEI's list covered it and a narrow window cut it off.
- **The owner's answer of 2026-11-07: a new row, with every slot moved down.** `MonolithMenu.SHIELD_ROW_Y` (65) is the button's row, under the four lines of text. The tributes move from y 78 to 98, the inventory from 108 to 128 and the hotbar from 166 to 186. The archive slot stays beside the text, and the screen grows from 190 to 210.
- The button sits at the row's left, as wide as its label and 16 tall. It shows from the start, greyed until the Climate Shield can go up (`SHIELD_READY`), with "Charge all four Shield Pylons first." over it. Once the Shield is up (`ClimateShield.isUp`, which the client knows), the button goes and the row reads "The Climate Shield is up." A click still sends `RAISE_SHIELD`.
- Replaces the title-row version (branch `ui-monolith-button`, never landed).
- No unit test: a screen's layout, checked in the client.
- **In-game checklist:** open a raised Monolith's screen. The button shows greyed under the text with its tooltip, the tributes and the inventory sit a row lower, and taking a tribute and shift-clicking still work. With every sector healed and the pylons charged (or `showcase` it), the button lights and a click raises the Shield; open the screen again and the row says the Shield is up.

## UI 4.3a: one set of text colours, purple out of the Monolith and Probe (2026-11-07)
- The first half of plan step 4.3 (one style). Twelve screens each kept their own text, dim and accent colours (five greys, three light blues, a purple and three reds); they now take one set from `client/screen/Kit`: `TEXT`, `DIM`, `ACCENT` (the light AI cyan), `OK`, `CAUTION` and `CRITICAL`, as in the style guide (`docs/design/ui.md`).
- Purple is gone: the Monolith's and the Probe Launcher's titles are the light cyan, the Probe chart's range ring the kit's cyan, and a held Blueprint's wanted sockets in the assembly view white (as the new-design dot). The body's paint palette still offers purple: that is the player's choice.
- Red now means only empty or broken: no power (the Replicator's "paused"), a part worn past use, a queued job that can't be read back. A warning the player can act on is amber: too little dust for a recipe, an overloaded frame, a rule the body breaks, a worn part that still works, the cancel × under the mouse, a worse stat in the assembly view.
- The Backup Core's sunlight bar is cyan (energy), not yellow; the respawn cards' names no longer dim when not chosen (the rim says which is chosen).
- Tests: `KitColoursTest` (2: every text colour reads at 4.5:1 or better on the panel's middle, the inset and a row; no screen keeps its own `TEXT`, `DIM`, `ACCENT` or `WARN`, or the retired purple). Faults caught: the status red as the text colour (2.68:1); a Monolith with its own purple `TEXT`.
- Seen in a client (1280x720, GUI 3): the Replicator (short costs amber, Queue in light cyan), the inventory, the Probe Launcher (light cyan title) and its chart (cyan ring).
- **In-game checklist:** press R: costs you can't pay show amber, not red. Place a Probe Launcher (`/setblock ~ ~ ~2 void_reclaimer:probe_launcher`), open it: the title is light cyan; press Map: the ring is cyan.

## Known issues
- The Monolith screen was not opened in the client (it needs a finished village structure); its change is the same three constants as the others.
- `KitButton`'s label colours are unchanged (the button sprite has its own lit and rest shades).

## UI 4.1: one tab bar on the AI's screens (2026-11-07)
- The first step of Phase 4 (the AI's own screens), approved by the owner on 2026-11-07. The inventory and the Replicator had different tab rows: the inventory's was Inventory, Replicator, Body, Logs and a Break Down button that looked like a tab; the Replicator's was its five recipe categories, Logs and Body, with Inventory as a button in the corner, and E did nothing inside it.
- Now both share one bar (`client/screen/AiTabs`): Inventory, Replicator, Body, Logs, in the same place in the frame's title row, the open tab lit. The Replicator's title plate is gone (the lit tab says where you are); its low-power warning sits right of the bar.
- Under the bar each tab keeps a row of its own: the Replicator's categories as chips (still from the `void_reclaimer:replicator_category` registry; many share the row), and the Body tab's 3D view button. The Replicator tab of the bar goes back to the last category chosen.
- Keys: E opens the Inventory and R the Replicator from either screen; the key of the tab already open closes it. Esc closes.
- Break Down (the owner's answer) is an action at the foot of the inventory's slots, not in the tab row.
- New-design dots sit on a tab's or chip's top right corner, clear of its label (the dot on "Modules" used to sit on the word); away from the recipes, and on the inventory, the bar's Replicator tab carries it.
- Tests: `AiTabsTest` (3: the bar fits beside the low-power warning, the tabs sit in order, chips share the row for 1 to 20 categories). Fault caught: chips kept at 30 px overflow the row at 10. All 1222 unit tests pass.
- Seen in a client (1280x720, GUI 3): the same bar on both screens, `quick.sh gui` reports no overlaps on either; Body tab shows its 3D view button in the row; E from the Body tab opens the inventory, R from there the Replicator, R from Logs goes to the recipes, R again closes.
- **In-game checklist:** press E: the bar reads Inventory (lit), Replicator, Body, Logs, with Break Down at the bottom of the slots. Press R: the same bar, Replicator lit, categories as chips under it. Click Body, press E, press R, press R.

## Known issues
- The inventory has an empty band under the bar, where its tabs were. Its slots' places come from `BodyInventoryMenu` (shared with the server), so moving them up is a change of its own; for 4.3 (one style).
- The Logs tab's row under the bar is empty until the Codex (4.2) gives it sections.

## UI 6.5c, the owner's answer: "Shield Up" (2026-11-07)
- The owner's answer of 2026-11-07 on the decisions page (https://claude.ai/artifact/CMS2fv2ALcGZQ365tAcaLG, `shield-title`): the Climate Shield's title is **"Shield Up"**, with the same subtitle. The title's lang text changes from "Climate Shield"; the key and `ClimateShield.announceTo` stay. `HudShortFormsTest` still checks that both fit a GUI 320 wide.
- The subtitle now reads **"The storms are over."** (it was "is up. The storms are over.", written to follow "Climate Shield").
- Docs: `docs/design/earth.md` (the 6.5c line) and the `announceTo` comment.
- Seen in the client: "Shield Up" over "The storms are over." after `/void_reclaimer debug shield down`, then `up`, on Earth.
- **In-game checklist:** `/execute in void_reclaimer:ruined_earth run tp @s 100 150 100` (creative), `/void_reclaimer debug shield down`, then `/void_reclaimer debug shield up`: "Shield Up" over "The storms are over.".

## UI 6.5c: the Climate Shield's title, the low-power warning sound (2026-11-07)
- Plan step 6.5c, approved by the owner on 2026-11-07: the Shield and low power get messages that match how much they matter.
- **The Climate Shield going up** (`earth/ClimateShield.raise`, so by a hand at a pylon, the Monolith's button or `debug shield up`): every player on Earth sees the title "Climate Shield" over the subtitle "is up. The storms are over.", in vanilla's default title times (about 5 s), and hears `void_reclaimer:shield_up` (vanilla's beacon activating, pitched down, until real audio exists). A player elsewhere isn't told. The one chat line that went only to the raiser is gone, with its lang key.
- **Low power starting** (`energy/Energy.update`): the red action-bar line as before, plus a short warning sound only that player hears, `void_reclaimer:low_power` (vanilla's beacon deactivating, pitched up). It plays once, as low power starts, not while it lasts.
- Both sounds are subtitled ("Climate Shield rises", "Low power warning"). `ui.md` now counts 11 sounds.
- Test support: `TestPlayers.recordPackets` keeps the game's own packets of the given classes (titles, sounds) sent to a test player, as `record` does for our payloads.
- Tests: GameTest `everyoneOnEarthIsToldItIsUp` (the title, subtitle and sound in that order on Earth, nothing off Earth, nothing again when it is already up); `zeroEnergyEntersLowPower` now also checks the warning sounds once over 22 ticks; unit `HudShortFormsTest.theClimateShieldsTitleFitsTheSmallestGui` (the title at four times and the subtitle at twice the font's size, each within 320). Faults caught: no announcement (the Earth player was told nothing); the warning on leaving low power, not on entering (0 warnings); the whole sentence as the title (464 px).
- Seen in a client (1280x720, GUI 3, on Earth with `debug shield up`): the title and subtitle centred, clear of the HUD's corners and the chat. 720p caps the GUI at 3, so the 320-wide case is checked by the unit test only.
- **In-game checklist:** `/execute in void_reclaimer:ruined_earth run tp @s 100 150 100` (creative, or you fall), `/void_reclaimer debug shield down`, then `/void_reclaimer debug shield up`: "Climate Shield" over "is up. The storms are over.", with a beacon sound. In survival, `/void_reclaimer energy set @s 0`: a short power-down sound once, with the red line.

## Known issues
- The sounds are placeholders (vanilla beacon sounds), as all ours are until the owner's audio.

## UI fixes from the 7 November screenshots (2026-11-07)
- Four of the six problems found while taking the UI screenshots (https://claude.ai/artifact/NSmqq4p5QKf2qHwB6SP9s3), all client-side:
  - **The milestone tab opens at its start.** Vanilla centres a tab on its whole tree, and ours opened on empty space. `AdvancementTabStartMixin` sets the first scroll for our tabs only, from `client/screen/MilestoneTabStart` (the root at the left edge, halfway down a tall tree; vanilla's centre when the tree fits).
  - **Background opacity is a slider.** NeoForge's config screen gives a slider only to whole-number options with fewer than 256 steps, so the option is now `hud.backgroundOpacityPercent`, 0 to 100. A new key: an old `backgroundOpacity = 1.0` was read as 1 percent when the key was kept, which made the backgrounds nearly clear.
  - **"W A S D" no longer splits across lines** in the flight and Helm hints: the four keys are joined by non-breaking spaces, which the game's line breaker never breaks at, and `assets/minecraft/font/default.json` adds a 4 px space for U+00A0 (the vanilla font had no glyph for it).
  - **The hint card is drawn above the chat**, so a long chat line runs behind the card instead of across its text, and the card hides while the chat is open.
- Tests: `MilestoneTabStartTest` (3). Fault caught: the tab's scroll set back to vanilla's centre. All 1215 unit tests pass.
- Seen in a client (1280x720): the tab opens with the core icon at the left, vertically centred; the opacity slider reads 100 and the old key left the config file; the Helm card reads "W A S D push it along my view," on one line; a long chat line is cut off behind the card; with the chat open the card is gone.
- **In-game checklist:** press L and open the Void Reclaimer tab: its first milestone is in view at the left. Mods, Void Reclaimer, Config, Client, HUD: "HUD background opacity" is a slider at 100. Sit at a Helm (`/void_reclaimer scene ship`, `/void_reclaimer debug sit`, `/void_reclaimer hint show @s helm`) and say a long line in chat.

## Known issues
- Still open from the screenshots, for the next PR (`ui-hud-keepout`): Jade's box at the top centre draws over the dust readout and signal; marker labels (WRECK) sit on the dust meter at the top left.

## UI 4.3c: the owner's answers to 4.3a and 4.3b (2026-11-07)
- The owner answered six of the 4.3 calls on the decisions page (https://claude.ai/artifact/CMS2fv2ALcGZQ365tAcaLG), each against the default built:
  - **One red for text and marks alike:** `Kit.CRITICAL` is the status red `#C8363B`, not the lighter `#F27270`. `KitColoursTest` holds it to a 2.5:1 floor (it reads at 2.68:1 on the plum) instead of 4.5:1, so it can't get darker.
  - **Worse stats dim, with a down arrow, no colour:** in the assembly view a stat a swap makes worse reads `5.0 > 4.2 ↓` in `Kit.DIM`; better stays green.
  - **A pulsing outline for a Blueprint's wanted sockets:** the socket keeps its own marker colour (by kind, or a worn part's tint) and gets an 11x11 ring round it whose alpha rises and falls every 1.2 s (`AssemblyMarkers.pulse`).
  - **Sunlight back to yellow:** the Backup Core's sunlight bar is `#FFE08A` again.
  - **The reserves back beside the body:** the inventory's dust reserves sit under the body preview on the right again, where they were before 4.3b (the box ends at 152); the band stays closed, so the preview starts at the tab bar and is 132 px tall, 20 more than before 4.3b. The space under the hotbar is empty again, as before 4.3b.
  - **The blueprint grid back to steel blue** `#4C7FA8` on the view's navy.
- Tests: `AssemblyMarkersTest.aWantedSocketsRingPulsesInItsOwnColour`; `KitColoursTest` with the critical floor.
- Seen in the client (1280x720, GUI 3): the steel-blue grid; the ring pulsing round the Back socket after a Blueprint of the basic mech was saved and two thrusters taken off; the reserves under the body; the yellow sunlight bar; Core Mk II's preview reading `4.3 > 4.6 ↓` and `0.035 > 0.033 ↓` dim beside green energy and sun charging.
- **In-game checklist:** carry a saved Body Blueprint, take a part off, open the assembly view: the socket that differs pulses. Hover a heavier part: the worse rows are dim with ↓. Open the inventory: the reserves are beside the body. Open a Backup Core: the sunlight bar is yellow.

## Known issues
- **The change box can run past the view's left edge:** with a long label and a long value (Core Mk II: "Sun charging" and `0.035 > 0.033 ↓`) it is about 14 GUI px wider than the view at 1280x720, so it covers the tree's edge. It draws on top, like a tooltip, and stays readable. The arrow added about 10 px of that. Shortening "Acceleration" doesn't help, because "Sun charging" is as wide. A fix would put a value under its label when the box doesn't fit.

## UI 3.2b: the AI says what came online (2026-11-07)
- The plan's 3.2, second and last part. When the "systems online" boot plays, the AI writes one line in the chat about what came online, so it can be read again once the boot's second is over: "Wreck Finder online. It marks my wrecks and shells on the HUD, however far off they are, in the level I am in." The name is in the boot's cyan.
- **Where the text comes from:** a sensor's own lang line `<its description id>.online` (all seven built-in sensors have one, in the first person like the Codex); a frame's `body.<namespace>.size.<path>.online`, else the shared "The Body tab shows its mounts and how much mass it carries." A sensor with no line, such as an addon's, still boots but writes nothing. A pack or an addon gives its own sensor or frame a line by adding the key (`docs/design/extension-points.md`).
- Code: `client/hud/BootLayer.log`, `SystemsBoot.onlineKey` and `logKey` (pure), lang in `ModLangProvider`.
- **Tests:** `BootLogTest` (3): every sensor module in `ModItems` has its `.online` line and it takes no arguments, and the count matches every `ModuleStats.simple(ModuleKind.SENSOR` there; the line's shape has the name then the text; its own line wins over the fallback, and an addon's sensor with no line gets none.
- Fault-checked with `tools/fault.py` in one run: `logKey` always giving the fallback, and the Wreck Finder's line taken out of `en_us.json`; both caught.
- Seen in the client (vrtest): `body preset @s mech` wrote "Mech frame online. The Body tab shows its mounts and how much mass it carries." with "Mech frame" in cyan; fitting the Wreck Finder wrote its line under the boot.
- **In-game checklist:** `/void_reclaimer body preset @s mech` from a Drone: the boot plays and the chat reads "Mech frame online. The Body tab shows its mounts and how much mass it carries."; `/void_reclaimer body fit @s void_reclaimer:wreck_finder`: "Wreck Finder online. It marks my wrecks ..."; take it off and fit it again: nothing; open the chat (T): the lines are there.

## UI 4.7a: the Backup Core's screen says why it can't charge, and keeps a typed name (2026-11-07)
- The plan's 4.7, small screens keep input and say why, part a (b: the Probe's boxes get labels and units).
- **Why it can't charge**, under the sunlight bar (the panel is 12 px taller): "All 3 charges are full." (dim: nothing is wrong); else, while the Charge button is grey, the dust short in the Replicator's own words, "Needs 6 more Metallic." (caution amber); and "No sunlight: the sky above is blocked." (amber) when no sky light reaches the core. The rule is `CoreCharging.whyNoCharge` and `whyNoSun` (pure). The sky light is the server's own formula, now `BackupCoreBlockEntity.skyLight`, so the screen and the charging agree.
- **A typed name is kept:** through a resize (the box keeps what was typed), and when the screen closes by Done, Esc or walking away, the name goes to the server as Rename would send it, the way a sign keeps its text. It was lost unless Rename or Enter was pressed.
- **Tests:** `CoreChargingTest.theScreenSaysWhyTheCoreCantCharge` (no line while it can charge; full first, whatever the dust; dust short with how much), `theScreenSaysWhenNoSunlightReachesTheCore` (dark says so; deep space's dim sun doesn't; a full core doesn't), `theReasonsFitInsideTheCorePanel` (each line within the panel's 200 px, measured with `HudShortFormsTest.width`, now public). Fault-checked with `tools/fault.py` in one run: the full check removed, and dark only below zero light; both caught.
- **Not seen in the client** (the session ran out of room). **In-game checklist:** place a Backup Core and open it: with 3 charges, "All 3 charges are full." in grey; `/void_reclaimer core list @s` to read charges; with less than 10 Metallic, an amber "Needs N more Metallic."; put a block on top: "No sunlight: the sky above is blocked."; type a name and press Esc: reopen, the core has it; type a name and resize the window: the box keeps it.

## UI 4.4c follow-up: the Fabricator's focus keeps its recipe when the list sorts again (2026-11-07)
- **The bug, found in 4.4c's client check:** Enter on a Fabricator row queues a job, the job takes items from the body, and the list sorts again by what the body can afford. The ring stayed on the same row while another recipe moved under it, so a second Enter could make something else, and the narrator would read the new recipe only if the player waited.
- **The fix:** `FabricatorScreen.sort` notes the recipe of the row the keyboard is on and, after sorting, scrolls so that recipe stays on the same row, or as near as the list's ends allow, moving the focus with it (`RecipeRows.follow`, pure). Typing in the search box is unchanged: the focus is in the box then.
- **Tests:** `RecipeRowsTest.theFocusMovesWithItsRecipeWhenTheListSortsAgain` (the same row with the list scrolled, near the top, near the end, a short list).
- Fault-checked with `tools/fault.py`: the scroll allowed past the list's last full page, caught. **Not seen in the client** (the unit test covers the placing; the screen code only applies it).

## UI 4.4c: the Fabricator's list answers the keyboard and the narrator (2026-11-07)
- The plan's 4.4, keyboard and narration, part c: the Fabricator's recipe list. The Replicator's queue, the body tree and the parts are still to come.
- **The list's rows are widgets now** (`FabricatorScreen.FabricatorRow`, one over each of the six shown rows; the screen still draws them and takes the mouse's clicks). Tab reaches them right after the search box, so a player can type, Tab to what was found and make it: Tab now leaves the search box, which used to keep it. The AI's cyan rings the row the keyboard reached. The arrows move between rows, and Down from the last row scrolls the list on, up from the first back (`RecipeRows.scrollAfter`). Enter makes one and Shift+Enter fills the queue, as a click and a shift-click do (`FabricatorScreen.queue`, shared with the click).
- **The narrator reads a row** as its tooltip shows it, in the test's example: "Iron Pickaxe, 3 x Iron Ingot (you carry 1), Each job: 40 energy, 2 s. You don't carry what this takes. Recipe 4 of 30" (`RecipeRows.fabricator`, pure; lang `narrator.void_reclaimer.fabricator.position`), then vanilla's "Press Enter to activate" while it has the focus. The tooltip's own last line ("Click to make one…") is left out.
- **The F6 layout check** no longer lists the rows as click regions (`debugRegions`): they are widgets now, and the old regions showed as six false overlaps with them.
- **Tests:** `RecipeRowsTest` gains the Fabricator row's words, with and without what's missing. Fault-checked with `tools/fault.py`: the missing line read for a recipe that can be made, caught.
- **Seen in the client:** typed "iron" in the search, Tab ringed Block of Iron; Down and Enter queued an Iron Axe (16 iron to 13, 8 sticks to 6; it came out in the Output); Down past the sixth row scrolled the list; a mouse click on a row queued Iron Door with no ring. `quick.sh gui` reports no overlaps. The narrator's speech wasn't heard (no speech engine in the headless client).

## UI 4.4b: the Codex Journal's log rows answer the keyboard and the narrator (2026-11-07)
- The plan's 4.4, keyboard and narration, part b: the Journal's log list (the Codex's Journal page). The queue, the body tree, the parts and the Fabricator list are still to come.
- **The log rows are widgets now** (`ReplicatorScreen.JournalRow`, one over each of the four shown rows; the screen still draws them). Tab reaches them after the Codex's page chips, and the arrows move between them. The AI's cyan rings the row the keyboard reached; a mouse click opens a log as before, with no ring. Down from the last row scrolls the list on, and up from the first back. Enter or Space opens the log in the right column, as a click does.
- **The narrator reads a row** as "<title>. Entry 7 of 9" (`RecipeRows.journal`, pure; lang `narrator.void_reclaimer.journal.position`), then vanilla's "Press Enter to activate" while it has the focus. The open log's text is the row's hint, so choosing a log reads its text out, and reaching the open one reads it too.
- **One base for both lists:** the recipe rows (4.4a) and the log rows share `ReplicatorScreen.ListRow` (silent, draws nothing, the arrows scroll at the ends, `ringed()` for the screen's ring).
- **Tests:** `RecipeRowsTest` gains a Journal row's words and the Journal's four-of-nine scroll. Fault-checked with `tools/fault.py` in one run: the position read one low, and the arrows scrolling past the list's end; both caught.
- **Seen in the client** (after `showcase kit`): Tab put the ring on a log row; Up moved to the first row and then scrolled the list back one; Enter opened "Seed Vault"; a mouse click opened "Ark White" (its text in the right column) with no ring. The narrator's speech wasn't heard (the headless client has no speech engine). Milestone toasts covered the right column for half a minute after `showcase kit`.

## UI 4.7b: the Probe Launcher's boxes get labels and its stats units (2026-11-07)
- The plan's 4.7, small screens keep input and say why, part b (a, the Backup Core, landed as 43e0fecb). The plan's 4.7 is finished.
- **Each aim box has a label above it**, in dim grey: "X east", "Y up", "Z south", the axis as F3 shows it and the way it counts up. The boxes had none (the audit's C12): the words were only in the narration. The labels hide in blind mode, where "Facing N°, up N°" takes that row. The aim row moved down 10 px for them, and the panel is 10 px taller (`ProbeMenu.AIM_Y`, `STATUS_Y`, `INVENTORY_Y`, `HOTBAR_Y`; layout only).
- **The stats say what each number is**, on two lines beside the payload: "Range: 250 blocks" (the goggles' wording) and "64 RPM, 80% power". The one line "250 blocks, 64 RPM, 80%" didn't say what the percent was, and at a five-digit range it ran past the panel's edge. Lang: `screen.void_reclaimer.probe.range` and `.drive` replace `.stats`.
- **Tests:** `ProbeLabelsTest.eachBoxHasALabelThatFitsOverIt` (each label within the 38 px box) and `theStatsNameTheirUnitsAndFitBesideThePayload` (the units are there, and both lines fit the 118 px beside the payload at the widest numbers: a five-digit range, 256 RPM, 100%). `HudShortFormsTest.width` knows the comma now. Fault-checked with `tools/fault.py` in one run on the generated lang: a label too wide for its box, and the power's word dropped; both caught.
- **Seen in the client:** the labels over the boxes and the two stats lines, no overlaps (`quick.sh gui`); in blind mode the labels give way to the heading line.

## UI 4.4a: the Replicator's recipe rows answer the keyboard and the narrator (2026-11-07)
- The plan's 4.4, keyboard and narration, part a: the Replicator's recipe rows. The queue, the logs, the body tree, the parts and the Fabricator list are still to come.
- **The rows are widgets now** (`ReplicatorScreen.RecipeRow`, one over each of the five shown rows; the screen still draws them). Tab reaches them after the category chips, and the arrows move between them. The AI's cyan rings the row the keyboard reached; a mouse click selects as before, with no ring and no click sound. Down from the last row scrolls the list on, and up from the first back (`RecipeRows.scrollAfter`). Enter or Space chooses the design, as a click does.
- **The narrator reads a row**, in the test's example: "Mechanical Drill. New design, 10 Metallic, 4 Ice, 6 seconds. Design 3 of 12", then vanilla's "Press Enter to activate" while it has the focus (our own texts may not name a fixed key, `BoundKeysInTextTest`). A locked row reads "Locked." and its milestone hint, never the "???" it shows (`RecipeRows.narration`, pure). The lang keys are `narrator.void_reclaimer.recipe.*`.
- **Tests:** `RecipeRowsTest` (3): a design row's words in order, a locked row's hint instead of "???", and the arrows scrolling only past the shown ends and never past either end of the list. Fault-checked with `tools/fault.py` in one run: the scroll at the last row removed, and a locked row reading "???"; both caught.
- **Seen in the client:** Tab put the ring on the third row; four Downs moved to the last row and then scrolled the list two designs on; Enter chose Nanite Swarm (its description showed); a mouse click chose Charging Pad with no ring. The narrator's speech wasn't heard: the headless client has no speech engine, so the unit test is what checks its words.

## Test client: a key name X doesn't know stops `xt.py`
- `tools/client-test/xt.py` (under `quick.sh key`) sent nothing and said nothing for a name X doesn't know: `quick.sh key shift+Down` looked like it worked in the 4.4d client check and moved nothing. It now stops with "no key named …" and exit 1, and `key` with a `+` acts as `chord` (`quick.sh key shift+Down` holds Shift and taps Down). A chord checks every name before pressing any, so a bad last key leaves no modifier held down. The client-test skill says so.
- Checked: `xt.py key shift+Dwn` and `key Dwn` exit 1 with the message; `key shift+Down` and `key Down` exit 0 on Xvfb.

## UI 6.1b: a station shows what it would gather before it assembles (2026-11-07)
- The second half of UI 6.1. Before, a sneak-use on a Station Core or Anchor assembled at once, and a failure said only "something is in the way" or "too many blocks".
- Now the first sneak-use previews, and a second one on the same heart within 10 seconds does it (the Break Down pattern):
  - an action-bar line says what it would do and how to go ahead ("Gathers 412 blocks, up to 2000. Shift + Right Button again to assemble.", with the player's own keys), or what stops it: how many blocks are in the way and where the nearest is from where you look ("3 blocks are in the way of the landing; the nearest is 4 blocks below you."), how far off level, how many would be outside the world and on which side, or that more than the limit are connected;
  - an outline for 10 seconds: the outer edges of what would be gathered, or of the landing, in cyan (seams between flat faces left out, so a wall reads as one panel), the bounds fainter, and each block in the way, or where the count stopped, as an amber box crossed on every face.
- The second step checks again, so it assembles whatever is connected at that moment. A failed preview arms nothing. A use on another heart previews that one instead. The preview remembers which job it showed: if the heart was assembled or set down in between (by CC, say), the next use previews again rather than doing the other job unseen (`reclaimer`'s review). CC `assemble()` still acts at once.
- Code: `station/Silhouette` (pure: outer edges, joined along their lines), `station/Bearing` (pure: the way and distance in words), `station/PreviewArming` (who previewed which heart until when; forgotten on logout and server stop), `network/StationPreviewPayload` (server to client; at most 65,536 cells, beyond that only the bounds; `CLEAR` takes it away), `client/render/StationPreviewRenderer` (depth-tested lines after entities, corners taken from the camera in doubles; gone with a new level or a logout). The goggles line and the Anchor's status lines name the keys and the two steps.
- Tests: `SilhouetteTest` (7), `BearingTest` (4), `PreviewArmingTest` (6); GameTest `aSneakUsePreviewsThenAssembles` (Aeronautics suite): the first use sends a 4-cell outline and arms, another heart, a failed preview, a preview of the other job and a run-out one don't go ahead, the second use assembles and clears the outline, and the words for a blocked landing.
- **In-game checklist:** build a Station Anchor into a few blocks, sneak-use it: a cyan outline round the blocks and "Gathers N blocks, up to 2000…". Sneak-use again within 10 s: it assembles and the outline goes. Wait past 10 s instead: the outline goes and the next sneak-use previews again. Put a block where the station would land and sneak-use the assembled station: the landing is outlined with the block in amber, crossed, and the line says where it is.

- **Seen in a client** (T14, 2026-11-07, at `af390f5d`): in creative, where Shift sneaks (`ThrusterFlight.isActive` is off for creative players unless `creativeThrusters` is on), a Station Anchor on a 3 x 3 stone slab: the first sneak-use drew the cyan outline round the 10 blocks and the action bar read "Gathers 10 blocks, up to 2000. Left Shift + Right Button again to assemble."; the second said "Station Anchor Vega assembled." and the goggles read "Assembled: 10 of up to 2000 blocks". In survival zero-G Shift still thrusts down, so a scripted look there needs a Gravity Generator's field. The script is `~/Projects/reclaimer-scratch/look-61b.sh` (`/clear` first: vanilla skips a block's use when sneaking with an item in hand).

## UI 6.4b: towers and Monoliths on the Planetary Grid (2026-11-07)
- Plan step 6.4b, with `reclaimer`'s rulings of 2026-11-07: the grid shows where the planet's Spire towers stand and where Data Monoliths are raised, from the `planet_marks` bit sets 6.4a added.
- **On the grid** (`client/hud/PlanetaryGridLayer`): a needle 1 px wide under a 3 px cap, 5 px tall, at the lower right of a sector with a tower; a pillar 2 x 4 px at the lower left of a sector with a raised Monolith; both in the accent colour (`Kit.ACCENT`, the owner's answer of 2026-11-07). The amber plus of a sector in progress stays in the middle.
- **The shapes** (`client/hud/PlanetaryGridLayout`): `PLUS`, `MONOLITH` and `TOWER` as pure rectangle lists relative to a cell, drawn by one fill helper. They never overlap and stay 2 px inside the 18 px cell, clear of the 1 px outline of the player's own sector.
- Tests: unit `PlanetaryGridLayoutTest` gains two (every glyph inside the cell clear of the outline, and no pixel filled twice across the three).
- **In-game checklist:** on Earth, hold a Planetary Grid (`/give @s void_reclaimer:planetary_grid`) in a sector with an assembled Spire tower and a raised Data Monolith: within a second, that cell shows a pale cyan needle at its lower right and a pillar at its lower left; start a pulse and the amber plus shows between them. Only towers in loaded chunks are marked.

## UI 6.4c: a marker for the way home on Earth (2026-11-07)
- Plan step 6.4c, with `reclaimer`'s rulings of 2026-11-07: on ruined Earth, an edge marker points at the return gate to deep space.
- **The marker** (`client/hud/WayHomeLayer`, layer `void_reclaimer:way_home`): the gate's two posts, "‖" (`MarkerShape.GATE`, a shape of its own in `KINDS`), in the accent colour (`Kit.ACCENT`, the owner's answer of 2026-11-07), labelled "GATE n b", pinned to the screen edge in the gate's direction and kept clear of the HUD's top pieces through `HudKeepOut`, as the death and station markers are. It shows once the gate stands and not within 16 blocks of it. It points at the middle of the gate's opening. It can be hidden by id (`hud.hiddenLayers`, whose comment and `ui.md` list name it).
- **The gate reaches the client:** the `portal_links` attachment of the Earth level is now synced to every client in it (`PortalLinks.STREAM_CODEC`: the gate, and the exit the way back leaves by). Before, only the server had it.
- Tests: unit `PortalLinksSyncTest` (2: nothing, and the gate and exit whole, round trip with nothing left over), `WayHomeLayerTest` (2: no gate, no marker; the middle of the opening), and `MarkerShapeTest`, which now covers the gate's shape (its own, centred, clear of its label).
- **In-game checklist:** go down through an Atmospheric Portal (the return gate is built where you land), fly 30 blocks away: a pale cyan "‖" with "GATE n b" points back at it, at the screen's edge when the gate is behind you. Within 16 blocks it goes. In deep space it never shows.

## UI 6.4d, PR 2: each Holo Projector mode's picture, by id (2026-11-07)
- Plan step 6.4d, the second of three PRs (PR 1, the `void_reclaimer:holo_mode` registry, landed as `c5aeb482`). This is the client's half: `reclaimer`'s ruling of 2026-11-07, a client-side map keyed by mode id, not a synced registry, so a mode an addon adds only on the server falls back to its lines.
- **`api.holo.HoloModeRenderer`** draws one mode's picture from an **`api.holo.HoloPicture`**: the projector, its lines, colour, size, height, billboard, time, flicker and spin, plus `raise` (the beam, then the pose at the picture's middle) and `drawLines` (a panel of lines, as text shows), so an addon's picture matches ours.
- **`api.event.RegisterHoloRenderersEvent`** (client only, mod bus) is posted once from `FMLClientSetupEvent.enqueueWork` by `client/render/holo/HoloRenderers.collect`, after the built-ins are in. A second renderer for one id throws.
- **`HoloProjectorRenderer`**: the if-chain on the mode is gone; each built-in picture (text and readout, model, body, globe, ship, map) is a renderer taking the frame's `Picture`. A mode with no renderer shows its lines, or "NO RENDERER" with its name (`modeName()`) when it has none. Nothing a player sees changes for the built-in modes.
- A built-in renderer handed a `HoloPicture` that is not the projector's own (an addon's renderer wrapping ours) draws that picture's lines instead of failing on a cast (`reclaimer`'s review, nit 1).
- Tests: unit `HoloRenderersTest` (a built-in handed another picture draws its lines; every constant in `HoloDisplay.Mode` has a built-in renderer, read by reflection so a new mode can't be missed; an addon's mode gets its own; a second renderer for a mode is refused). No GameTest: the GameTest server has no client.
- **In-game checklist:** Holo Projectors showing text, a readout, a model, the body, a globe, a ship and a map look as before. A projector set to a mode no mod has (`/data merge block <pos> {display:{mode:"example:gone"}}`, as a world from an addon taken away) shows its lines; cleared (`/void_reclaimer holo <pos> clear`) before the merge, it shows "NO RENDERER" and "example:gone".

## UI 6.4d, PR 3: the planet's marks on the Earth globe (2026-11-07)
- Plan step 6.4d, the last of three PRs (PR 1 the `holo_mode` registry, PR 2 a client renderer per mode). A Holo Projector's Earth globe now shows what the Planetary Grid marks (UI 6.4a/b), in the owner's colours of 2026-11-07: a sector whose Spire tower is at work in amber (`Kit.CAUTION`, a restored one stays green), and a pale-cyan (`Kit.ACCENT`) needle where a tower stands, at the lower right of its sector, and a pillar where a Data Monolith has risen, at the lower left. Marks face the viewer and are left out on the planet's far side.
- **Data:** `HoloGlobes.Progress` gains `marks` (`earth/PlanetMarks`, now with a `CODEC`), sampled with the rest by `HoloGlobes.sample` from `Spires.marks` (so, like the grid, only towers in Earth's loaded chunks). It is saved with the projector's picture as a copy, sampled again on the globe's beat (`holo.refreshTicks`); an old save reads with no marks. The caption's second line adds "m in progress" while any sector is.
- **Client:** `GlobeLook.WORKING`, `MARK`, `earthColor(sector, restored, working)` and `mark(sector, tower)`; `HoloGlobeRenderer.earth` takes the billboard turn for the marks.
- **Drawing (found in the client check):** the marks are drawn solid (`RenderType.entityCutoutNoCull` on the panel texture's opaque middle), after the ground and the air shell, and they write depth. Drawn translucent in a buffer of their own, the ground was drawn over them (batches can be reordered, ImmediatelyFast's included) and they barely showed. Why: in `BufferSource` each non-fixed render type shares one buffer and asking for another ends the last batch, so the old order drew the ground, then the marks at 1.04 radii, then the air shell at 1.06 over them. They now stand 1.08 radii out, outside the air shell, and being solid and depth-writing makes them independent of the order. They take their colour from an opaque white texel of the panel texture (row 10 of 16, between the scanlines; `HoloTexturesTest` fails if an art drop changes it) and pulse with the globe by brightness (`GlobeLook.markLit`), since a cutout ignores alpha. The far-side test was checked with every sector marked in two colours: the marks it keeps cover the ones it would drop.
- Tests: unit `GlobeTest` (+3: a sector at work is amber until restored; each mark stands inside its own sector, needle and pillar apart; a mark pulses by brightness), `HoloTexturesTest` (the marks' panel texel is opaque white), `HoloGlobesTest` (+2: the caption counts sectors in progress; the marks survive a save and an old save has none); GameTest `aTowerAtWorkShowsOnTheGrid` also checks the globe's sample marks the tower at work.
- **In-game checklist:** on Earth, build a Spire tower and start it, raise a Monolith, then a Holo Projector with `/void_reclaimer holo <pos> globe earth`: the tower's sector is amber with a pale-cyan needle at its lower right, the Monolith's sector has a pillar at its lower left, the caption reads "Restored n / 16  1 in progress"; turning the globe, marks on the far side disappear. A restored sector is green with its needle. A quick look without a tower: `/data merge block <pos> {display:{progress:{marks:{working:2,towers:6,monoliths:8}}}}` on the globe's projector shows sector 1 amber, needles in sectors 1 and 2 and a pillar in sector 3, until the next refresh samples the real planet.

- **Client check (2026-11-07, T14):** the showcase projector on Earth (tower in sector 9, Monolith in sector 10) shows a needle and a pillar below the equator on the near side as the globe turns, gone on the far side. The quick `/data merge` look above does not stay: the server's next refresh writes the real marks back at once.

## UI 4.4f: the body's part places answer the keyboard and the narrator
- Plan step 4.4f, the last list of 4.4, after the socket tree (e). `BodyPanel` owns 48 `PartSpot` widgets and gives them out as it draws the details' slots (`spot`): the open section's mounts, the inventory's parts that fit, and the designs to queue when nothing fits. The host screens add them after the tree rows (`BodyPanel.widgets()`, which replaces 4.4e's `treeRows()`; `show` replaces `showTree`). They draw nothing and take no clicks; the panel rings the one the keyboard reached, one pixel outside the slot, so the active tool mount's own cyan outline still shows.
- **Keys:** Tab reaches them after the tree rows; the arrows move among them by place (vanilla's arrow navigation), so Down from a mount reaches the list under it. Enter runs the slot's click: choose a mount, install a part (Shift+Enter fits its pair too, as a shift-click), or queue a design.
- **Narrator:** "Tool mount: Mining Drill. Part 1 of 5", "Sensor mount: empty. Its modules listed" on the chosen mount, "Install Basic Hips", or a part's name and the panel's own reason it can't go in, and "Queue Dust Sensor in the Replicator" (`RecipeRows.mount`, `install`, `queue`; lang `narrator.void_reclaimer.body.*`), then vanilla's usage line.
- Not in this step: the text buttons in the details ([Remove], [Repair], paint, trail and blueprint chips, the area filters). They stay mouse-only, as before; an idea for the owner.
- Docs: `docs/design/ui.md` (the list-row rule's sub-bullet) and `docs/design/body.md`. The plan line's "e and f done" waits for the next fold, so this PR stays off the line the T14's landings change.
- Tests: unit `RecipeRowsTest` (+1: what each kind of place says). Two faults caught (a blocked part said "Install"; "Its modules listed" dropped).
- Seen in the client (2026-11-07, mech preset, Torso open): 13 Tabs ring the first mount; Right three times and Enter chose the Cosmetic mount, and the list below switched to Cosmetic modules; Down from it rang the design under it. `quick.sh gui`: "No overlaps". The narrator was not heard (headless).

## UI 4.4e: the body's socket tree answers the keyboard and the narrator
- Plan step 4.4e, after the recipe rows (a), the Journal (b), the Fabricator (c) and the queue (d). `BodyPanel` (shared by the Replicator's Body tab and the assembly view) now owns one `TreeRow` widget per tree row it can show; the host screen adds them (`treeRows()`) where they belong in its Tab order, and the Replicator hides them off the Body tab (`showTree`). Each frame the panel's tree drawing places them on its rows. They draw nothing and take no clicks: the panel still draws the rows and handles the mouse.
- **Keys:** Tab and the arrows reach the shown rows, and the AI's cyan rings the one reached. Enter opens or closes the socket's details, as a click does. Down from the last shown row scrolls the tree on, up from the first back (`RecipeRows.scrollAfter`, as on the other lists). Tab order: after the 3D view button on the Body tab; first of all in the assembly view, as the tree is what that screen is for.
- **Narrator:** "Hips: Basic Hips. Socket 2 of 9", or "No section installed" (the panel's own line) for an empty socket, then "Details shown" after the socket whose details are open (`RecipeRows.socket`, lang `narrator.void_reclaimer.body.socket` and `.open`), then vanilla's usage line.
- The GUI layout debug no longer lists a tree row's click region where its row widget marks the same place, so `quick.sh gui` reports "No overlaps" on both screens.
- Docs: `docs/design/ui.md` (the list-row rule's sub-bullet) and `docs/design/body.md` (the assembly view). The plan line's "e: the body tree, done" waits for the next fold, so this PR stays off the line the T14's 6.4 landings change.
- Tests: unit `RecipeRowsTest` (+1: what a socket row says, empty and open). Two faults caught (the "Details shown" dropped; the position off by one).
- Seen in the client (2026-11-07, mech preset): on the Body tab, Tab rings a tree row; Down from the last shown row scrolled the tree from 1-10/16 to 3-12/16 with the ring on the last row; Enter opened Left forearm's details. In the assembly view, Tab rings Torso first, Down twice and Enter opened Pelvis. `quick.sh gui`: "No overlaps" on both. The narrator was not heard (headless).

## UI 4.4d: the Replicator's queue answers the keyboard and the narrator
- Plan step 4.4d, after the recipe rows (a), the Journal (b) and the Fabricator (c). Each place in the queue is a `ReplicatorScreen.JobRow` widget, after the Replicate button in the Tab order and before Collect. It draws nothing and takes no clicks: the screen still draws the queue, its "x" still cancels and a drag still moves.
- **Keys:** Tab and the arrows reach the jobs, and the AI's cyan rings the one reached, lighting its "x" in caution amber. Enter cancels the focused job, as the "x" does. Shift with Up or Down moves a waiting job one place, as a drag does, never in front of the job being made (`RecipeRows.moveTo`, pure), and the focus goes with it. Cancel the last job and the focus steps up to the one above, or leaves the queue when it is empty.
- **Narrator:** "Cancel Iron Axe: 40% made. Job 1 of 3" (`RecipeRows.job`, lang `narrator.void_reclaimer.queue.job`), then vanilla's "Press Enter to activate". A job whose result can't be read says the queue's own "unreadable" line as its name, and a stack of several says its count.
- Docs: `docs/design/ui.md` (the list-row rule's sub-bullet, the plan line) and `docs/design/replicator-and-tools.md` ("Reorder").
- Tests: unit `RecipeRowsTest` (+2: what a job says, the percent never past 100; where Shift and an arrow move a job). Two faults caught (a move in front of the running job; the percent unclamped).
- Seen in the client (2026-11-07): Tab from Replicate rings the first job and lights its "x"; Down rings the next; Shift+Down moved a Charging Pad below a Body Blueprint, the ring with it; Enter cancelled the ringed job, and on the last job the ring stepped up to the one above; a click on an "x" still cancels one job; `quick.sh gui` reports "No overlaps". The narrator was not heard (headless). To hold a queue still for a look, `/void_reclaimer energy set @s 0` before queuing: sunlight refills it within a minute. `quick.sh key shift+Down` sends nothing; `xt.py chord shift+Down` does.

## The body's socket tree: its page counter no longer runs into the summary line
- On the Replicator's Body tab, the tree's footer read "All sections installed 1-10/16": the page counter sat 40 px from the tree's right edge, one space after the summary, and a longer translation would have drawn over it. The counter now goes under the summary whenever the two, with an 8 px gap and the tree's margins, don't fit side by side (`BodyPanel.counterBelow`), and sits at the tree's right edge by its own width when they do. The assembly view's narrower tree already put it under; that case is unchanged.
- Tests: unit `BodyPanelFooterTest` (3; text widths from `HudShortFormsTest.width`). Two faults caught (a 1 px gap; never under).
- Seen in the client (2026-11-07, mech preset): the Body tab shows "All sections installed" with "1-10/16" under it; `quick.sh gui` reports "No overlaps".

## Systems online: the server logs each frame size and sensor the first time it comes online
- The owner's answer of 2026-11-07 on the decisions page (call "The boot line is a chat line", 3.2b): "A Journal row in the Codex instead", built as two PRs. This first one is the server and the save; the next one shows the rows in the Codex's Journal and drops the chat line.
- `body/OnlineSystems` (attachment `void_reclaimer:online_systems`: saved, kept on death, synced to the owner) lists every system that has come online in the player's body, the first time ever, in the order it came: a frame by its size class's id, a sensor by its item's id. `body/SystemsLog` looks about once a second on the server and adds what is new at the end, the frame first, then the sensors in the order the body lists its mounts. Each new entry fires `api/event/SystemOnlineEvent` (player, kind, id; not cancellable), for a pack that plays its own line or grants something the first time a frame or a sensor comes online. A body that already had its systems when this came in logs them all at its first look. An id nothing has any more is kept (rule 9), and an entry that can't be read at all, such as one of a kind this version doesn't know, costs only itself (`ModCodecs.eachOnItsOwn`).
- `OnlineSystems.Kind` (frame, sensor) is a new fixed set, listed in `docs/design/extension-points.md`.
- Docs: `docs/design/ui.md` ("Systems online"), `docs/design/extension-points.md` (the event, "Fixed sets").
- Reviewed by the reviewer agent (saved data). Taken: the event, a real tick for the first look, a Titan half logged by its size class, the log living through a death, the doc wording. Not taken: an unknown kind is dropped, not kept unread (it costs only itself, as the doc says).
- Tests: `OnlineSystemsTest` (6: order, first time ever, a bare id is ours, an unknown id kept, an unreadable entry dropped alone, the synced copy); `SystemsLogGameTests.eachSystemIsLoggedTheFirstTimeItComesOnline` (the first look on the tick it comes due, a sensor fitted, a second look, a new frame, a Titan half logged as the titan, one event per new entry in order, a rejoin through the player file with an unknown id, and a death). Faults caught with `tools/fault.py`: with the sensors left out of the look, the GameTest fails; with a system logged again, the unit test fails. With the event not posted, or the look run on every tick, the GameTest fails.

## Systems online: the AI's line is a row in the Codex's Journal, not a chat line
- The owner's answer of 2026-11-07 on the decisions page (call "The boot line is a chat line", 3.2b): "A Journal row in the Codex instead", the first time ever, one row per frame size or sensor, no toast. The second of two PRs; the first (`boot-journal-log`) is the server's log, `body/OnlineSystems`.
- `ReplicatorScreen.logRows` lists, after the hints seen, a row for each system in the player's synced `online_systems` log, in the order it came: the title "Online: Mech frame" (`replicator.void_reclaimer.online_log`) and the AI's line, the thing's own `.online` line with its keys as bound (`SystemsBoot.keys`), else for a frame the frame line. `BootLayer.row` builds it: a frame by its size class from the registry, a sensor by its item.
- The HUD's boot still plays as before; `BootLayer` no longer writes the chat line, and `hud.void_reclaimer.boot.log` is gone from the lang. `SystemsBoot.FRAME_LOG`, `frameId` and `rowKey` are pure and tested.
- Docs: `docs/design/ui.md` ("Systems online", "Hints", the plan's 3.2b).
- Tests: `BootLogTest` (+1: a frame row falls back to the frame line, a sensor with no line has no row; the chat line's key is gone). Fault caught with `tools/fault.py`: with a sensor given the frame line, the test fails. Seen in the client: the Journal ends "Online: Mech frame", "Online: Dust Sensor", "Online: Relic Scanner"; the Relic Scanner's row reads "J sends its long-range ping…"; fitting a Signal Mapper still boots, with no chat line.

## The Codex: Uses is its own field on a page
- The owner's answer of 2026-11-07 on the decisions page (call "The button row"): "Uses as its own field". `CodexEntry` (`void_reclaimer:codex`) gains an optional `uses`, an item whose uses the page's Uses button opens in JEI; a page without one opens its `recipes` item's uses as before (`CodexEntry.usesItem`), so every existing pack page reads the same. The old ten-argument constructor stays for addons. The bare id is ours and an id nothing has is kept, like the other fields.
- Built in: the Dust page, which has no recipe of its own, gets `uses: metallic_grains`, so it shows Uses alone: what grains become (blasting, and Create's mixing and compacting).
- `/void_reclaimer codex list` prints a page's `uses` (`docs/debug-commands.md`).
- Docs: `docs/design/extension-points.md` (the `void_reclaimer:codex` row), `docs/design/ui.md` ("The Codex", the Uses sentence).
- Tests: `CodexEntryTest` (+1); `CodexGameTests.theBuiltInPagesAndAPacksPageLoad` checks each built-in `uses` names an item, that the GameTest pack's page keeps a `uses` no mod has, and that the Dust page has its own. Fault caught with `tools/fault.py`: with `usesItem` always the recipes item, the new unit test fails. Seen in the client: Codex, Cosmic Dust shows only Uses, and it opens JEI on Metallic Grains' uses.

## Fix: reached milestones no longer toast again at every join
- Joining a world toasted every milestone already reached ("Log 0001: Boot +4 new designs", the Dyson tiers, ...), seen in the client with no commands. NeoForge passes the client's current value as `previous` to a synced attachment's reader, and something on the client reads the Replicator data before the first sync arrives, which makes an empty default; so the first sync looked like every milestone newly reached. The Replicator data now has its own sync handler, `replicator/ReplicatorSync`: it sends whether a sync is the first (joining, coming back, changing dimension), and a first sync tells the client nothing changed. Milestones reached later still toast; the first log at a new world still does, since milestones are checked only 40 ticks after a join.
- This also ends the join half of the idea "Batch a flood of milestone toasts" (a `showcase kit` still grants many at once).
- Tests: `ReplicatorSyncTest` (2, full `test` only: it needs the game loaded): a first sync over an early empty default passes no previous and toasts nothing; a later sync passes the previous and toasts what is new. Fault caught (passing `previous` on a first sync too). Seen in the client: joining the test world shows no toast; `milestone revoke` then `grant` of Expansion toasts "Log 0005: Outgrown".

## JEI's Fabricator category shows its dust costs as the Replicator's does
- Fixes the known issue "JEI's Fabricator category still draws its dust costs as plain coloured squares with no tooltip". The Replicator category's cost row (each kind's own icon and number, and over one of them "Metallic: 4 needed" and where that dust is found) moved into `compat/jei/DustCostRow`, and both categories draw and explain their costs through it. Which cost the mouse is on is a pure function, `DustCostRow.costAt`, with the Replicator's rule unchanged: only over an icon and its number, not the gap before the next.
- Docs: `docs/design/replicator-and-tools.md` (the Fabricator's JEI line).
- Seen in the client: U on the Fabricator, its JEI tab: the Metallic icon and "4", and over it "Metallic: 4 needed" and "Found in Metallic clouds (about 1 cloud in 3)".
- Tests: `DustCostRowTest` (3). Fault caught with `tools/fault.py`: without the gap check, the gap test fails.

## progress_fold.py: `--help` prints how it works instead of folding
- `python3 tools/progress_fold.py --help` ran the real fold: it ignored its arguments, rewrote `PROGRESS.md` and deleted the notes. On 2026-11-07 it did that in the primary checkout, which then held up a landing's move of that checkout until the change was put back. Now `-h`/`--help` prints the docstring, and any other argument is refused with exit 2 before a file is touched. `main(argv, root)` takes a root, so tests run it on a scratch repository.
- Docs: `docs/debug-commands.md` (the fold's line).
- Tests: `tools/test_progress_fold.py` (+3: help folds nothing; an argument is refused untouched; no arguments folds). Fault caught by hand: with the refusal removed, the argument test fails.

## The Body tab keeps its chosen socket when JEI hands it back
- Fixes the known issue "Coming back from JEI, the Body tab has lost its chosen socket". A screen JEI returns to, or one whose window is resized, sets itself up again, and both hosts of the body panel (`ReplicatorScreen`, `AssemblyScreen`) made a new panel with nothing chosen. `BodyPanel.keepPlace(last)` now hands the new panel the old one's chosen socket and mount, its area filter and the tree's scroll; a screen's first set-up keeps nothing.
- Seen in the client: Body tab, Torso chosen, R over a design to queue opened JEI's RecipesGui; Esc came back to the Body tab with Torso still chosen and its details shown.
- Tests: `BodyPanelKeepPlaceTest` (2). Fault caught with `tools/fault.py`: without the socket and mount handed over, the first test fails.

## Systems online: our own boot lines name the keys that work the sensor, as bound
- The owner's answer of 2026-11-07 on the decisions page (call "The lines name no keys", 3.2b): "Name the keys in our own lines". `SystemsBoot.keys(line)` lists the key mappings each of our `.online` lines names, and `BootLayer` gives them to the line as keybind arguments, so the chat says the key the player has bound: "Relic Scanner online. J sends its long-range ping, ...". Five lines name a key: the Dust Sensor's pulse, the Signal Mapper's hide, the Ore Prospector's and the Mind's Eye's ore pick, and the Relic Scanner's ping. A pack's or an addon's line still names none, since nothing can pass it a key.
- Docs: `docs/design/ui.md` ("Systems online").
- Tests: `BootLogTest` (+1, and each built-in line has a placeholder for each key it is given, and each key has a name). Fault caught with `tools/fault.py`: with the Relic Scanner given no key, two tests fail. Seen in the client: fitting a Relic Scanner, then a Signal Mapper, wrote "Relic Scanner online. J sends its long-range ping, ..." and "... M hides it or brings it back."

## Docking mode shows sideways drift (2026-11-07)
- The owner's answer of 2026-11-07 on the decisions page (since-dock-drift, "Add a drift row"): docking mode's block under the crosshair (UI 5.3b, `client/hud/DockingLayer`) has a fifth row, third from the top, under the closing speed: "DRIFT RIGHT 0.3 DOWN 0.1 b/s". It reads the approach's `drift`, right then up in the Helm's frame, the same numbers CC's `getApproach()` gives; each way is named and its speed unsigned.
- Where the words don't fit (under 382 x 304 GUI px, where the attitude rows stand beside the block), the row names the ways by the pilot's own short forms, "DRIFT R 0.3 D 0.1 b/s", so it fits the 136 px at 320 x 240 without a cut. "NO SIDEWAYS DRIFT" while both ways are under 0.05 b/s.
- With five rows the block is 10 px taller, so the small-screen layout (since-dock-small, kept as built) now starts under 304 GUI px tall rather than 288, and the block starts 12 px under the middle rather than 14: on a 240 px tall screen with a huge health bar (600 health and up) the fifth row met vanilla's armour row (`HudSlotsTest`). It is 4 px under the crosshair now.
- Tests: `DockingLayerTest.theDriftRowSaysWhichWayAndHowFast` (the ways, the unsigned speeds, the short forms, the dead band) and the two fit tests now include the drift row at its widest (full form within 188 px, short form within the smallest screen's room). `HudSlotsTest` measures the block at its new height.

## Docking mode's range is a setting (2026-11-07)
- The owner's answer of 2026-11-07 on the decisions page (since-dock-rules, "Range as a setting"): the 64 blocks from the hull within which a Helm shows the way in to a free Docking Clamp is now config `ship.dockingRange` (64 by default, 1 to 512), not the constant `DockingApproach.RANGE`.
- It sets both where the Helm picks a clamp (`DockingApproach.nearestClamp`, now given the range) and where it stops showing one, so the HUD's docking mode and CC's `getApproach()` follow it together.
- Test: `aHelmShowsTheWayInToAClamp` now also sets the range to 1, with the clamp's face a block and a half away, and checks the approach is gone; it puts the range back before asserting.

## Fix: Jade's box keeps off the dust meter and the pinned objective (2026-11-07)
- Seen in the 6.1b look (T14, 1280 x 720 at GUI 2, a Station Anchor's goggles lines): Jade's box, 415 px wide for "The Replicator works 1.5× as fast within 8 blocks", reached left over the dust meter's four reserves and the pinned objective at the top left. `JadeClearance` only moved it under the top centre's lines.
- Now it also moves straight down past every top piece that claimed its box this frame (`HudKeepOut`: the dust meter, the pinned objective, the top centre's lines, the signal corner), as the HUD's marks and labels do, through the same tested `KeepOut.below`. Ours stay put; a box that touches nothing stays where Jade put it.
- No new unit test: the move is `KeepOut.below` on `HudKeepOut`'s boxes, both covered by `KeepOutTest`, and `JadeClearance` loads only with Jade. Checked in a client instead (below).

## The Codex's Controls: a key can take Ctrl, Shift or Alt, and any mouse button binds
- The owner's answer of 2026-11-07 on the decisions page (call "since-key-edit"): "Allow modifiers" and "Allow the mouse buttons". New pure `client/screen/KeyCapture` decides what a waiting key row makes of the presses: a key binds with the modifier held as it went down (Ctrl + G), a modifier pressed and let go alone binds alone (Left Shift), any mouse button binds, left and right included, with a held modifier too; Esc still keeps the old key. `CodexView` binds through `KeyMapping.setKeyModifierAndCode`, as NeoForge's key binds screen does, and `ReplicatorScreen` hands a waiting row every click before its tabs and buttons and every key release.
- Change Keys still opens vanilla's key binds screen, now only needed for other mods' keys. The hover hint says a modifier key may be held and a mouse button clicked (no key named, `BoundKeysInTextTest`).
- Docs: `docs/design/ui.md` ("The Codex", the Controls sentence).
- Tests: `KeyCaptureTest` (7); `CodexViewTest` loses the middle-button-only test. Fault caught with `tools/fault.py`: with the held modifier dropped, two tests fail. Seen in the client: Dust Sensor Pulse became CTRL + G, then Left Button, then Left Shift; a click on the Inventory tab while waiting bound Left Button and stayed on Controls; Esc kept the old key.

## The Journal: "No objective now" wraps in its box
- With every milestone in reach reached, the Journal's Objectives box said "No objective now: you have reached every milestone in reach." on one line, which ran on past the box into the details beside it (seen at GUI scale 3, 1280 x 720). `ReplicatorScreen.renderObjectives` now wraps it to the box's width, a line every 10 px.
- Tests: none; the fix is drawing only. Seen in the client: the line wraps onto two lines, inside the box.

## The Replicator's queue: Delete or Backspace cancels a focused job, not Enter
- The owner's answer of 2026-11-07 on the decisions page (call "Enter cancels a job; Shift+Up/Down moves one", 4.4d): "Delete or Backspace cancels". `RecipeRows.cancels(key)` names the two keys; `JobRow.keyPressed` sends the cancel on them, and Enter and Space now do nothing on a job, so a stray Enter can't lose a running job's progress. Shift with Up or Down still moves a waiting job.
- The narrator reads a job as "Iron Axe: 40% made. Job 1 of 3", without the "Cancel" in front and without vanilla's "Press Enter to activate" usage line, which would now be wrong.
- Docs: `docs/design/ui.md` (the 4.4d line).
- Tests: `RecipeRowsTest` (+1, and the job lines without "Cancel"). Fault caught with `tools/fault.py`: with Enter cancelling instead, the new test fails. Not seen in the client.

## The body's socket tree: Enter opens a socket's details and never closes them
- The owner's answer of 2026-11-07 on the decisions page (call "Enter opens or closes a socket", 4.4e): "Enter only opens". `BodyPanel.open(socket)` is the row's Enter: it opens the socket's details, and on the open socket does nothing, so its chosen mount stays. A click on the row still opens or closes them, as before. This answers the 4.4e decision pending "Enter opens or closes a socket's details".
- Docs: `docs/design/ui.md` (the list-row rule's 4.4e line).
- Tests: `BodyPanelEnterTest` (2). Fault caught with `tools/fault.py`: with Enter toggling again, the first test fails. Not seen in the client: the row's Enter calls the tested method and nothing else changed.

## Phases
Original plan, with where each stands (the revised plan for what is left is in `CLAUDE.md`, "Revised phase plan"):
- [x] 1. Deep Space & Spawn
- [x] 2. Zero-G Flight
- [x] 3. Cosmic Dust
- [x] 4a. Replicator (queue, milestones and logs, JEI, Scaffold, Salvage Tool)
- [x] 4b. Nanite Swarm, Tether Anchor, Backup Core (plus death marker and starter nebula)
- [x] 5a. Body data (frames, parts, size classes, scale, stats, storage, modules)
- [x] Extensibility + body sections (datapack registries, events, chassis/sockets, paint, wear, blueprint, kits)
- [x] Foundations: Aeronautics required, Dyson counters and sky
- [x] 6. Asteroids
- [x] 7. Machines (part 1 materials and Create chains, part 2 custom machines)
- [x] Art: RD art pass 1 (48 icons and textures, first RD module model), art tooling and picker, Test Starship placeholder entity
- [x] 5b-1. Body rendering, third person; first person in big ships (cockpit camera); the 3D body preview in the inventory. Open: first-person pieces for the Drone and Mech (art).
- [x] 7b. Ships: Chemical, Ion and RCS thrusters, TFMG fuels, the Helm (seat, holds, HUD and camera), Earth flight (wind, Earthfall, Aeronautics parts), stations (Station Core, Docking Clamp, ships through the portal), the launch complex, the helper drones. Open: the owner's airship kit (interview first).
- [x] 8. Zero-G Frame, payloads and machinery recipes
- [x] 9-10 (revised): Mass Driver (now the launch complex), Starship milestone
- [x] 11-12 (revised): Ruined Earth (dimension, three-era sky, Atmospheric Portal), the Terraforming Spire's Genesis Pulse
- [ ] 13-14 (revised): the Data Monolith and villagers, Restoration
- [ ] Holo-displays (parked; plan in `docs/HOLO_DISPLAYS_PLAN.md`)

## Known issues
- **The Aeronautics suite sometimes crashes the JVM (cause unproven).** Five SIGSEGVs in one afternoon's Aeronautics runs, with and without the chunk task fix, none in the main suite: the G1 collector's threads (full GC, marking, young GC) and `CompoundTag.write` on `IOWorker-chunk`; one run also logged a null inside a saved chunk's NBT list. That pattern suggests a bad reference in the Java heap, but what wrote it was not found. Sable's native physics code is one suspect (it builds real ships in that suite, though it also loads in the main suite); bad memory on this machine is not ruled out. CI has not been checked for it.
- `tools/gametest.sh` prints "the server did not exit within 40 s" on both suites. It happens with and without the plot lookup fix, and CI on `main` is green, so it looks harmless; the cause is not known.
- The Aeronautics thruster tests that failed now and then with a ship that never moved may or may not be cured by "Fix: a new ship could lose the contents of its blocks": the cause it fixes is proven, the link to those failures is not. If one comes back, its failure message now shows the thruster's state before assembly, just after it, and at the end.
- Opening a world shows vanilla's "Worlds using Experimental Settings" warning, because the mod adds a datapack dimension. NeoForge usually suppresses it after the first confirmation, but it came back after the test world was opened by a dedicated server. It's harmless; it could be removed with a mixin if wanted.
- Sounds were not heard during testing (the headless test client has no audio device). The sound events, `sounds.json`, and the triggering logic are in place, but volume and pitch need a listen on a real machine.
- Dust Sensor markers use the FOV setting, not the dynamic FOV (sprint or speed effects), so markers can be slightly off-position while the FOV is changing.
- A cross-dimension `/tp` that the lock cancels still prints vanilla's "Teleported ..." chat line. The player does not move, and the lock message shows on the action bar.
- The flight HUD sits right of the hotbar and overlaps the first-person hand area slightly (the Drone and Mech still show the vanilla hand in first person).
- The GameTest suite's memory grows about 25 MB per test because every test keeps its forced chunk for the run (see "Test infrastructure: the GameTest server's memory"). The JVM has 6 GB; a later refactor should let the tests of one class share a cleared area.
- Pointed dripstone (and modded falling blocks that don't extend `FallingBlock`) still detach. Their falling entity floats in zero-G and drops as an item after vanilla's 30-second timeout.
- Gravity is set when an entity joins a level. When gravity generators arrive, this has to become position-based.
- Without the starter nebula (the default), a world can spawn far from any Silicate cloud. You can't make Scaffold without silicate, so the start may mean a long flight. Revisit after play-testing.
- Sneak + scroll for the Nanite range also thrusts down while Shift is held (Shift is the "down" thruster key). With the dampener on the drift is small.
- With an active Nanite module, a plain right-click on a block uses the block; sneak + right-click builds against it.
- Thruster trails are only drawn for the local player.
- The death screen list shows core charges as of the moment of death; sunlight charges gained while the screen is open appear only after respawn.
- Respawn at a core always uses the spot above the core (or the first free side). It doesn't check whether that spot is dark or enclosed.
- In one client session, queueing a kit did nothing (no job, no dust taken, no message) while single items queued fine. It did not happen again after a restart, and logging showed the request arriving and queueing correctly. Watch for it.
- The milestone toast was not caught in a screenshot (it fires on first login, during "Loading terrain"). Its trigger is covered by tests.
