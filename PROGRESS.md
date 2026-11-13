# Progress

## Ideas for the owner
Debug tools and recommendations noted during unattended stretches (`CLAUDE.md` rule 10), raised when the stretch ends. Remove an entry once the owner has answered it.
- **Count issued parts (2026-11-07, from the T14's review):** a `debug issued <player>` command, or a line in `body get`, counting issued parts in the body and inventory, to test the starter-parts rule without reading stacks by hand.
- **"Your old body's parts" (2026-11-07, from the T14's review):** if issued parts get an issue number ("Decisions pending"), parts from an older body could say "These fit a body I no longer am": a small story beat for the AI.
- **The CC Helm peripheral could report the cap:** `speedCap` is in the readout now, so a `getSpeedCap()` or an `atCap` field would be one line.
- **A recycle path for old-issue parts:** they now sit in chests unused. The Replicator could take them back for a little dust, or the panel could offer to scrap them.
- **A recycle path for parts from an old body** (the T14 and its reviewer): a part whose issue number no longer fits could give a little dust back in the Replicator instead of sitting useless.
- **A debug command `body issue <player> [n]`** (the T14): it shows or sets the starter issue number, to test old-issue parts without dying.
- **The Mech preset's core can't run its own arms:** its tier 2 limbs come off but won't go back on (`TIER_TOO_HIGH`). A preset with a core that runs it, or tier 1 limbs on it, would stop a new Mech player from losing an arm for good after taking it off. Found while testing the child-socket fix.
- **A spike on entities in Sable's plot chunks** (held 1.9): if Sable keeps and moves entities placed in a vessel's plot, a held body could ride there while unloaded and never be left behind by a vessel that moved. A spike with `javap` signatures and a test would tell, without reading Sable's source.
- **Shorter waits for tests** (from the 1.9 review): a GameTest-only switch (or the config above) so a test of the 30 s give-up runs in a second.
- **A client test: log out held on a 45° deck, log back in** (from the 1.9 review): shows the login issue above and the resume as a player sees it.
- **A second pass over the 196 open decisions (2026-11-08):** most from 11-07 before 15:58 were probably on the 61-call page you answered then ("keep as built" for all but nine). Matching each one to that page's ids would move most of them to `docs/history/decisions-accepted.md`.
- **Build the sunlight block next** (2026-11-08, from the owner's question "is the mod playable?"): it is the one block between today's game and a survival run to the Starship items (`docs/reachability.md`, last row). Its design is decided in `docs/progression.md`; the owner said on 2026-11-05 that it doesn't jump the queue, so this only asks again, now that a playable run has come up.
- **A full playthrough by script** (2026-11-08): the tests check each system alone. A long GameTest or client-test script that plays from spawn to the first Starship item with real recipes (no commands) would show where a survival run stalls, and keep showing it.
- **"FALLING: DAMPENER OFF" while standing on a rock:** with natural gravity a pilot who lands on a big asteroid with the dampener off reads a red FALLING warning while at rest. A calm "LANDED" (or nothing) when the body is on the ground would read better.
- **An event for natural fields:** an addon could want to give a rock no gravity, or more (a "dense core" asteroid). A `NaturalGravityEvent` per rock, fired once when its cell is first read, would do it; not built without a yes.
- **The box overlay shows the heading** (2026-11-09, the reviewer): a facts line with the server's heading (yaw, pitch, roll, lagging, when heard) and a "Client sees" line, so a client and server whose boxes disagree show it at a glance. Nothing in `docs/debug-commands.md` shows the heading today.
- **Another player's caught-up rolled body drawn rolled** (2026-11-09, the reviewer): `BodyTurning.at` could return the heard view with its roll instead of null when the roll isn't 0; only other players' bodies would change. Multiplayer only.
- **`debug attractor launch [ship] [speed]`** (2026-11-09): launch a named ship on a circular orbit round the test black hole from the chat, as the orbit tests do with `DebugAttractor.launch` (raised before the stretch, not picked).
- **Tests leak unnamed fracture pieces** (2026-11-09): `anAddonCanKeepARockWhole` (X 92,400) leaves a broken-off piece behind. Harmless today, but `nameShip`'s taken-name check would catch it only if it were named. A shared `removeAllNear(pos, r)` cleanup for fracture tests would stop it.
- **`debug hold` shows the turned box** (2026-11-09, the reviewer): the angle between the swept up and the exact up, the ground face it stands on, its box's gap to what is under it, and its corrections, so a sunk or wedged box shows in one command.
- **Face hysteresis for point fields** (2026-11-09, the reviewer): one point field offers a single frame, so the 10% switch margin never applies at the 45° line and a body there can change faces every tick, posting a `BodyHoldEvent` Leave and Enter each time. Biasing the nearest face toward the current one by a few degrees would stop it.
- **A debug overlay of a held body's last step attempt** (the reviewer, step-up, 2026-11-10): the legs it tried, the area it gathered blocks from, and which way won, drawn in photo mode, so a body that will not climb is explained by looking.
- **A fuzz test of move claims with `Holds`' own gathering** (the reviewer, step-up): random decks and claims through the server's real block gathering, not a test's hand-built lists; partly there in `TurnedSweepTest`.
- **Should the 50° `STEEPEST` be measured against the move's own way?** (the reviewer, step-up): today a face counts as too steep by its angle to the body's up; measured along the way the body moves, a ramp crossed at a slant would be walkable.
- **A warning before a gravity field runs dry:** a generator out of FE lets a walker go at whatever speed its deck has (12.7 b/s seen) with no notice. A HUD line or chime when the field you stand in has under ten seconds of power would give time to grab on.
- **`quick.sh` helpers for held-body checks:** a "hold key for N ticks" command, and "stand the Mech here" (a thrown Mech keeps its client speed through `/tp`; today only a client restart clears it).
- **A turn hold with some slack.** `AimController` closes the whole gap in one tick, which is exact only while its idea of the thrusters' strength is. A lower gain would forgive an error there, but `Aimed` then overshoots its target (its unit test fails at a quarter), so it needs a braking term too. Worth doing only if rocking shows up again in play.
- **A debug command to power a generator** (2026-11-09): charging the tour's gravity deck in the headless client meant aiming a block onto it, which a flying Mech's right-click wouldn't place; `debug charge` filling the Forge Energy of the blocks near you (generators, machines) would make that one command. Today `debug village power` does it for a Data Monolith only.
- **A `debug hold` readout** (2026-11-09): the hold's face, exact up, feet, speed and standing for a player, without a trace in the code; this bug took two temporary traces to read.
- **`debug rockwear`** (the reviewer): list the share left and the core's place for each rock whose field reaches you, and measure on the spot; nothing in `docs/debug-commands.md` reads natural gravity but the photo-mode lines.
- **An event when a rock's field ends or comes back** (the reviewer), in `api.event`: an addon could drop a "core shard" or mark the rock.
- **A core marker for the Dust Sensor or goggles:** a HUD marker on the core block of the rock you stand on, so you know which block not to mine (or which to mine to float your base free).
- **Take the claimed up only on the arc the server expects** (the reviewer, 2026-11-10): between the up its box had and its exact up, plus a margin, instead of anywhere within 20 degrees. Worth it only if the lean ever matters (reach checks).
- **A count of refused ups in `debug held`** (the reviewer): how often a client's up was over the 20 degrees, to see whether that is enough near a point field's middle, where a two-tick stall at a sprint already passes it.
- **A GameTest of a real face crossing on a point field** (the reviewer): today's test sends the stale move by hand; walking a player round a point generator's corner would cover the whole handover.
- **`tools/ship.sh` could refuse a squash that undoes main:** before it commits, compare the branch's change with `git merge-base`'s tree and stop when it deletes or reverts files that a merge on `origin/main` newer than the branch's first commit added (or simply print the `--stat` of deletions and ask for a `--deletes-ok` flag when more than 50 lines of `src/main` go). A `git reset --soft` onto the wrong commit took a landed feature off `main` on 2026-11-10 and every check passed.
- **Boots that draw the body in.** With the thrusters off, a magnetic block within a block or two under the feet could pull the body gently down to it, so switching off just above a deck lands you on it instead of leaving you adrift out of reach.
- **A way to set strength by hand.** Strength, and now its sign, is still set only by a computer. A wrench with a sneak-scroll (Create's value box) on the generator would let a player without CC make a repulsor or a soft field.
- **Split the module specs before the next one.** `ModuleStats` now fills all sixteen fields its codec can group. A `specs` sub-record (or a map by spec id, which would also let addons add their own specs) should come as its own small PR before any new module kind; the map form needs a careful look at saved stacks.
- **"Boots locked" on the HUD (the reviewer's idea, and mine):** the client never hears that its hold is the boots'. One synced bit would show a small "BOOTS" mark by the flight readout, and warn before an edge.
- **A weak field takes a booted body off its boots (the reviewer's idea):** today any field, however weak, comes first. A config share of normal gravity under which boots win would keep a body on a hull inside a big rock's faint field.
- **A boots test scene (the reviewer's idea):** `scene boots`, a hull deck with an edge strip, a window block and a ship rolled 90 degrees, to check the boots in a client in one go.
- **`debug spin`:** a readout of the ship you are in: its spin in radians a second and turns a minute, its axis, and the pull where you stand. It would make ring stations quick to tune.
- **`debug spin <rate>`:** sets the spin of the ship you are in or looking at, and with no number reads it back with the pull where you stand. A ring station to try spin gravity in would then be two commands (`scene ship`, `debug spin 1`).
- **`debug held` could say which rule holds a body** (a field, the boots or the spin) with the spin's pull and face; today a spin hold reads "by the hold rule". The reviewer raised it too.
- **A hold's own mark for the spin**, sent to the client, would close the open client's-up issue and feed that readout; it is a packet change, so it waits for a yes.
- From the review of 6.1b part one: `debug hold <targets> park` (a variant of `debug hold` that calls `Holds.holdParked`), to try a parked Shuttle in the game by hand.
- From the same review: `debug held` (`HoldReadout`) should show a hold's yaw and "parked", and the box overlay should draw the boxes a parked body is really swept by (`BigBoxes.stand`), not its flying boxes.
- **Space Engineers' Space Ball** (the plan asks to raise it): a small rolling ball whose virtual mass a script sets, used as a cheap adjustable mass and a toy. Our block's 0 to 1 setting covers the adjustable part; a ball that fields carry about loose (an entity, not a block) would be the new part.
- **A pulled-mass interface in `api.gravity`**, like `GravitySource`, so an addon's block can be pulled by fields too. Small: `MassPull` would take the interface instead of our block entity.
- **`debug mass`:** a readout of each vessel's mass blocks, the gravity at each and the push (`MassPull.pushed` is there for it), and a line in the ship overlay.
- **A bigger deck field in `scene frames`** (radius 24), so a Shuttle fits and parks there without a `/data merge` first.
- **A goggles line on the mass block** with the gravity it stands in, so a builder sees a drive work without a computer.
- **An event as a gravity field is built**, so an addon can change or cancel one (a zone that switches gravity off, a suit that ignores weak fields). Nothing fires there today.
- **A reset hook for per-session static state** (`WarmRuns.onClean(Runnable)`, or reuse of whatever clears it at server stop): the three tests above would then pass warm, and the same hook would show which statics a real server restart depends on. Small; worth it only if warm false failures become a nuisance.
- **Fault checks on the warm GameTest server** (`tools/fault.py --warm`): a baseline warm run that must pass, the fault swapped in, a run that must fail, the code swapped back; about 8 s a fault against 30 s cold, falling back to cold when the change cannot be swapped. Not built: the owner's answer keeps warm runs to iterating, and a fault check is proof for a merge. Worth a yes or no.
- **Reset hooks for test statics:** `AeronauticsGameTests.EARLIER_RUNS_CLEARED` and the factory runs' flags are per-JVM state inside tests. A small `WarmRuns.onBegin(Runnable)` that tests register with would reset them in one place. Why: the next test that keeps a static will fail warm in the same puzzling way.
- **`tools/gametest-warm.sh run SUITE FILTER --twice`:** run a filter twice in a row and say which tests passed once and failed the second time. Why: that is exactly how the three leftovers here were found, by hand.
- A `hud_setup.txt` state `marks` (a station, a shell and a wreck near the player, turned to put them at one edge) would let the HUD sweep check marker labels in one command; today it is set up by hand.
- **The top centre's lines and the map at the top right** (a known issue since UI 2.5): on a narrow screen a wide line can run under the Signal Mapper's map. The band could stop short of the map as it does of the dust meter (`HudSlots.topCentreBand`), but with a meter on the left and a map on the right a long line, such as a storm warning, would then be cut at GUI 320 wide. The choice is yours: cut the line, wrap it onto a second line, or move the map down. Not built.
- A `debug still` command (or a `quick.sh hold`) that zeroes the test player's speed and holds it, for HUD sheets that need something in the crosshair.
- The Station Anchor's Jade lines are long ("Left Shift + Right Button shows what it would gather"); shorter text would help at every size.
- **`body fit` into a named mount (2026-11-11):** `body fit <player> <module>` takes the first mount and replaces what is there, so a Signal Mapper and a Storm Scanner can't be on the test Mech together and the map beside a long storm line could not be seen in the client. A `body fit <player> <module> <socket> <index>` form, or a `map` state for the HUD sweep, would show it.
- **The "Mech preset's core can't run its own arms" idea above is done** (2026-11-11, `79b8bdfd`): remove it.
- **A debug command that opens a block's screen (2026-11-11):** the Artificial Mass block's new screen line was shipped unseen because reaching it needs a powered block in a field and a click. `debug screen <pos>` would open any of our block screens for the test client.
- (The reviewer's.) `/void_reclaimer link shells` shows only the list's link number. With each shell's outbox (number, saved, made) and the loaded copy's number and role beside it, every crash bug in this area could be read in one command.
- (The reviewer's.) One helper, say `Wrecks.finish`, for "this is a wreck now, or its items changed: new generation, outbox", used by scrap, salvage and die, so the next path cannot forget it as `die` did.
- (The reviewer's.) `Links.salvaged` raises the copy's own number by one; `Links.link` takes the highest of the copy, the list and the outbox, plus one. Using the same in `salvaged` would stop an old copy's bump ever equalling a lost newer copy's number. No route to doubled items was found today.
- **A debug command that prints an item's tooltip as text** (for example `/void_reclaimer debug tooltip`, for the held item): checking the gyro's tooltip took a client start, an inventory screenshot to find the slot, a hover and a second screenshot. With the command it is one line in the log, for any item, and a test could read it too. Not built.
- **The Planetary Grid could mark a waiting tower** apart from a working one. Today it shows only "at work", which a waiting tower also is.
- From the reviewer agent (2026-11-11): a `debug landing` readout (each push's fall, speed, surface, impulse and the deck's speed change); the air ticks beside the fall in `HoldReadout`; a GameTest that adds up what a held player pushes into a deck over a climb-and-drop loop, which should come to about nothing.
- **Docking and the Relay going dark have no event of ours** (`api.event` has none for either), though both are moments an addon would want. The CC plan adds one for each as the first half of that block's PR; they would be worth having even without CC.
- **`debug pushes`** (the reviewer's): the last few pushes on the nearest ship: who, mass, speed, impulse, cancelled or not. Nothing in `docs/debug-commands.md` shows pushes today.
- **A GameTest "a caged magma cube does not drive the deck"** (the reviewer's): a real size-4 magma cube, goals kept, 400 ticks on a sleeping deck; it would also catch any later mob whose jump the held-jump mixin misses.
- **A budget of landing push per ship per second** (the reviewer's): caps any free drive, known or not, if mob farms on ships become a thing.
- **Stop held slimes hopping along the world's up** (a mixin on `Slime.jumpFromGround`), or turn the hop to the frame's up.
- **The Planetary Grid could mark a claimed sector as "at work"** even when its tower's chunk is unloaded: the saved claim (`spire_claims`) now knows which Spire is pulsing over each sector and where. Today a far sector shows no tower (your answer of 2026-11-07), so a player whose second tower reads "Another Spire is restoring this sector" has to remember where the first one stands. Why: the claim makes a far tower matter, and the grid is where a player would look for it.
- **`debug spires` (approved idea i166) could list the claims too**, with a way to clear one (`debug spires claims [clear <sector>]`): a stuck claim is otherwise invisible.
- **"Another Spire is restoring this sector" could say where**: the claim knows the holder's spot, so the message and CC's `pulse()` answer could give its x and z. Why: the holder may be 250 blocks off in an unloaded chunk, and the player has to find it to free the sector.
- **`/void_reclaimer debug cc events`**: a debug command that lists which blocks have listening computers and queues a test event on one. Why: CC events can otherwise only be seen by building a computer, writing a script and making the block's moment happen; the list would show at once whether `listen()` took.
- **Landing facts in the hold readout** (the reviewer's): the speed brought in, the ticks in the air and the last landing (speed, the part that pushed, woke or not) in `debug hold`. Drives through a gap or a face change would show at once.
- **A GameTest for the gap drive** (the reviewer's): two stacked fields on one deck with a gap; a cow walks off the upper ledge again and again and the deck must not gain speed.
- An event that lets an addon change what a stop costs (armour, a better Anchor), beside the two told-only events.
- A `debug anchor` readout: the reserve, the last stop's cost, the FE paid in the last second and how far the station has shifted since it took hold.
- (the reviewer) CC events for the Anchor, `vr_anchor_held` and `vr_anchor_let_go` through `listen()`, as the Railgun just got: a script could sound an alarm when the reserve runs dry.
- (the reviewer) A broken Anchor keeps its charge on the item, as it keeps its name; breaking a full one now loses up to 100,000 FE.
- From the reviewer: an item-count fuzzer for menus, a GameTest helper that opens any menu, fires a few hundred random clicks (pick up, shift-click, number keys, throw, buttons) and checks that the items in the block, the inventory, the cursor and the world still add up. It would have caught the page bug at once, and would cover the Station Core's storage to come.
- From the reviewer: keep the chest's filled-slot count in the block entity instead of scanning 128 slots each time it is asked; it also gives a `debug anchor` line its number.
- A closed slot that still holds something could be drawn with a red rim, so a player sees why nothing more goes in.
- `debug anchor`: one line with the chest's open and filled slots beside the reserve readout the reviewer asked for.
- A CC event (`vr_anchor_low`, `vr_anchor_empty`) and an addon event when the reserve goes low or runs out, so a computer can throttle the station or call for charge.
- Send the low share to the screen (one data slot), so the amber bar follows the config.
- A `scene anchor` debug scene: a small assembled, charged station with an Anchor. Seeing "Holding" in the client took two failed tries by hand.
- A CC event for a hard landing on a ship (`vr_ship_landing`, with the speed), now that the addon event carries it: a deck computer could sound an alarm or log who dropped in.
- **A "resolved" mark for known issues.** 33 of 163 bullets are stale and every reader pays for them. A short slug on each (`ki-held-login`) and a line the fold understands would let a fix PR close one by grep. (The agent's idea.)
- **One played-run checklist from every "not seen in the client" bullet**, in the order of play: about 25 bullets become one session. (The agent's idea.)
- **`debug thrusters on|off`**, so client checks do not depend on the X key's timing (raised before, at the boots work).
- **`CLAUDE.md` says `PROGRESS.md` is 290 KB; it is 632 KB.** A one-line fix when a rule next changes there.
- **A docking an addon can refuse.** `ShipDockedEvent` comes after the ship is docked and cannot be cancelled. A second, cancellable event just before the blocks move would let an addon or a datapack script refuse a docking (a locked port, a toll). Not built: say if you want it.
- **Tell the docked ship too.** `vr_docked` goes only to the clamp's computers. The visiting ship's Helm already answers `isDocked()` and `getDockedTo()`; it could also hear `vr_docked` (the station's name) and `vr_undocked`, so a ship's own computer can shut its engines down on arrival. Not built: say if you want it.
- A fifth Anchor state, "Not this Anchor's station", for an Anchor aboard a ship it did not assemble, with a hover that says to set the ship down and assemble from this Anchor. Today it reads "Not a station yet".
- Other blocks that could send the same notice: a Relay or a Gravity Generator that goes dark, a Helper Drone out of charge, a full Railgun Catcher. Each is one line on the server now.
- A short sound with a warning notice, so it is noticed while flying.
- **The Spire's `getSector()` could answer `index` too.** `vr_sector_restored` names a sector by its number from 0; `getSector()` gives x and z only, so a script has to work the number out to know whether the event was about its own tower's sector. One more field. Not built: say if you want it.
- **An idea on the list is done:** "Docking and the Relay going dark have no event of ours" was built this stretch (`ShipDockedEvent`, `ShipUndockedEvent`, `RelayPowerEvent`); the line can go when the list is next tidied.
- **A script-loss switch on the Helm's own screen** (hold or coast), beside the parking hold: the plan sets it from Lua only, so a player with no computer at hand cannot see or change it except on the goggles line. Client work for the UI plan.
- A row of the Core's screen could show the station's size and what the next slot costs ("412 blocks: next slot at 416"), so the growth is not a surprise.
- From the reviewer: the Core's chest is full-grown at 3,664 blocks, but a Core assembles up to 50,000, so past 7% of its size a station gets no more chest. A slower step (one slot per 200 blocks reaches the cap at the limit), or a cap tied to the block limit, would keep it growing all game.
- From the reviewer: `debug` readouts say "items N of 256 slots used" for a Core, which reads as 256 open slots; for a growing chest it could say "N used, M open of 256".
- From the reviewer: one once-a-tick open-slot count in `StationGoggles` would serve the Anchor's chest too (it has the same hopper cost at 128 slots) and keep the two chests' rules in one place.
- From the reviewer: a CC test that calls `list` through a real computer would show which of the two `list` methods a script reaches.
- The Anchor's and the Core's screens could share one screen class for the paged part, as the menus now do.
- **A debug command that flies a Helm without CC** (the reviewer's): `debug helm script <six axes>`, `dampener on|off`, `lose`, `clear`, a stand-in computer driven from chat, to try script flight and both loss settings in the game without writing Lua. Nothing in `docs/debug-commands.md` flies a Helm with no player. Not built.
- **A script that only holds costs a full walk of the thrusters each tick;** the parking hold has a shortcut for a ship at rest that a holding script could share, so a station held by a computer costs what a parked one does. Not built.
- **The goggles say "A computer has the Helm" while a pilot sits or the vessel is docked too** (PR C's line); "A computer waits for the Helm" would say why the script does nothing. Not built.
- **A public way for another mod to fly a Helm** (`api`): the script seam is already there. Not built: say if addons should have it.
- **`clearInput()` could end the hold after a loss, or `setParked(false)` could** (the reviewer's). Today the only way out from Lua without changing the saved setting is to take the Helm again (`setDampener(false)`), then `clearInput()`. Not built.
- A check at the start of a GameTest run (or in `tools/verify.sh`) that warns when a run directory's config file differs from the defaults: a stale file turns a changed default into a red test on one machine only. (The reviewer's idea.)
- Give a Core placed from a pick-block copy a fresh station id and no owner, so creative testing cannot make two Cores of one station. (The reviewer's idea.)
- **`debug helm` for a Helm with no pilot.** Today the command finds the Helm by the player seated at it. To trace a script's flying it would need another way in: the Helm the player looks at, or the nearest Helm. Then it could also say who flies (pilot, script, the hold after a loss, nobody). Not built: say if you want it, and which way in.
- **A turn should not open a main engine for a sliver of torque** (see "Found while testing"). The allocator could leave out a thruster whose push is mostly not torque on the axis asked (say, under a tenth of its force times the ship's length), or the steering could ask nothing on an axis whose authority is under some floor. Either changes how every ship turns, so it is yours to decide; not built.
- **`faceVelocity` against a matched vessel.** Today it follows the velocity in the world. Facing the drift against the vessel the Helm matches would be the useful one near a station. Not built.
- **From the reviewer:** `debug helm` for a Helm a script flies (by position or the block looked at), since today's needs a pilot; a "reached" signal for `faceDirection` (an event or a `getAutopilot` field), so a script need not poll the attitude; hysteresis for `faceVelocity` around its 0.1 blocks a second, so a ship hovering at that speed does not flick between turning and holding. (Its fourth, a context record for a command, is built in PR G.)
- **Left Alt does two things away from a Helm** (found by `KeyDefaultsTest`): it opens the Module Wheel on a body with tool mounts, and it is the free look. With tool mounts, holding it opens the wheel and the free look never starts. If free look should work on such a body too, one of the two needs another default key.
- **A pure closed-loop test of the Helm's holds** (the reviewer's `HelmLoopSim`): a point mass run through `PositionHold`, the dampener's loop and the take-off rule, over thrusts from 0.25 to 40, asserting no overshoot and no speed gained without thrust. It needs the tick's take-off rule pulled out into `ThrustAllocator`. The reviewer's scratch simulation found the free braking in seconds.
- **"Free speed this second" in `debug helm`**: what the Helm took off or gave outside the thrusters, beside the thruster arrows.
- **A Lua `keepAlive()`** for the dead man's switch, so a script need not renew by giving its command again or toggling a hold.
- **The matched vessel's exact snap has the same hole on a small scale**: a Helm matched to a vessel that changes speed slowly follows it for nothing inside the take-off band. It needs a second vessel to spend the fuel, so it is left as it was; say if it should go.
- **`holdPosition` with a facing**: `holdPosition(x, y, z)` and `faceDirection` together (a command for the speed and one for the heading, kept apart). Today it is one command at a time.
- **Hold against the matched vessel**: a spot in a station's frame, so a ship keeps its place beside a moving station.
- **`debug helm` naming a script's command and its spot** (with the reviewer's `debug helm` for a Helm a script flies).

**Seen to fail:** 18 of 18 faults caught (`tools/fault.py`): 9 in the two GameTests (the command's velocity not fed in, the dampener not forced on, the place, the braking read each way, the Lua forms and the read-back, an approach 20 times too eager failing the overshoot check) and 9 in the unit tests (frames, the stoppable rule, push and brake, arrival, the gentle closing, the at-rest rule, the cap).

**Reviewer (Opus, xhigh), on the committed diff.** Taken: the free braking and speeding up (finding 1: the exact snap toward a wanted speed that is not zero; now only at rest, with the gentle closing for weak axes it had hidden the need for); the speed cap (2); renewal moving the spot (3, in the docs); the origin as a fallback place (5); the two wrong sentences in the docs (7); a match not looked up under a command (8). Tests added for an overshoot, the at-rest rule, the cap and the spot being in the world. Not taken: the Helm's own speed in the dampener (4), the high braking estimate (6), `holdPosition()` answering false before the script arrives when the Helm has no place (8), and GameTests for fuel drawn, a matched vessel under a command and a move axis under the hold; each is under "Known limits".
- **`matchVelocity(name)`**: keep pace with a vessel by name, not only the nearest.
- **A matched vessel's place, not only its speed**: with `holdPosition` in the matched vessel's frame a ship would keep station beside a moving station (PR G's idea, from the other side).
- **The end told to the pilot too**: a line on the Helm's HUD when a match ends out of range; today it ends silently for a pilot as well.
- **The Helm's script and match state as a pure class** (the reviewer's): script, command, match, loss hold and timer change from about ten places in `HelmBlockEntity`; a pure class with transition methods would let a unit test check "told once, only for its own end, the match goes with the command" over every way a command goes. The reviewer's four findings here were all of that kind.
- **`debug helm` for scripts** (the reviewer's, and asked before): the script's computer, its command, the matched vessel and whether it is in the picking or the keeping range, the ticks left on the dead man's switch, the last end told; and `debug helm command <name>` to give a Helm a command with no computer.
- **Charge fuel for the free take-off** (the reviewer's): closes the free tow for pilots and scripts alike.
- **`getAutopilot()` naming `matchVelocity`'s vessel**, and the event carrying the vessel's id, so a listener knows which one left.
- **`MatchVelocity` owning its target** (a vessel's id in the command, not the Helm's one matched slot): a script's `matchNearestVessel()` match and its command would then no longer share a slot.

**Reviewer:** the reviewer agent (Opus) read the diff. No blocking finding. Taken: a match cleared by hand (`clearMatchedVessel()`, a pick that finds none) told a false `out_of_range`, and now takes the command with it untold; a refused `matchVelocity()` wiped the match, and now touches nothing; the GameTest could not fail with `keepsPace` unused in the tick, and now compares the two velocities to a thousandth; the match outlived the command on a takeover, `clearInput()`, a loss and an end by an invalid handle; the reason's constant moved into the API; a refused call renews the switch. Not taken, under "Known limits": the free tow, a throwing listener, a ship's own moving part, two GameTest cases.
- **`vr_autopilot_done` for a command that was taken** (a pilot sat down, a clamp took the vessel): today a script learns of those from `vr_pilot_seated` and `vr_docked`, or by `getAutopilot()` reading nil.
- **`approachDock(name)`**: a clamp by its station's name, not only the nearest free one.
- **The hull's real nearest block for the pilot's readout too** (`getApproach().distance` and the HUD still measure from the ship's bounds; the command now uses a real block).
- **Tell the docked computer** (`vr_autopilot_done "docked"` or a `vr_docked` at the Helm's new block): a script could then go on after its own dock without polling.
- **`debug helm` for scripts** (asked before): for this command it would show the dock's distance, yaw, level, ready and refusal each tick; the GameTest's failure message carries those today.
- **A way round**: a waypoint off the clamp's face before the approach (the stand-off spot first, from any side), so a script need not start in front of the clamp.
- **A `scene dock` debug scene** (the reviewer's): a station with a powered clamp and a ship with a Helm, and a computer when CC is there, set to run `approachDock`; `docs/debug-commands.md` has `scene station` and `scene ship` but nothing that stages a dock, and the in-game check is still owed.
- **`getAutopilot()` telling the phase** (the reviewer's): for `approachDock`, `waiting` with why (unpowered, blocked, lining up) or `closing`, and the station's name; today a script decodes `getApproach()`.
- **Prefer a clamp that would take the ship** (the reviewer's): a powered clamp with a clear face over a nearer one without, so a row of clamps with one powered works.
- **Approach a clamp a computer works**: let `approachDock` go in to an unpowered clamp too and wait in its cell for the station's `dock()` (today it needs redstone).
- **The docked end as a pure class** (the reviewer's): given, flying, ended and docked ticks in, told or not out, so the attribution's cases are unit tests.

**Reviewer:** the reviewer agent (Opus) read the diff. One blocking finding, taken: any refusal of the ship in the clamp's two-second memory ended a new command at once, and for a misaligned hull touching a powered clamp every retry did; now only a taken landing cell ends it, only for a command older than that memory, and a misaligned refusal backs the ship off to line up. Also taken: `docked` told for a command that had gone a tick before (the Helm's script is now asked); a hull already in the cell docking before the Helm's first tick; the command changing clamps under itself; no margin on going in (half the tolerance, then the whole); the bounds' nearest point missing the hull, which the test ship showed at once (a real block now); the docs' "a clamp took" lines, the stand-off's wording, the redstone line; the roll and the Helm's block tested on the real ship. Not taken, under "Known limits": a clamp worked without redstone, the pilot sitting down in the dock's tick, four GameTest cases.
- **A guard for config set by a GameTest**: two dozen GameTest classes set a config value for a few ticks and put it back (in the aero suite `ANCHOR_MAX_BLOCKS`, `STATION_MAX_BLOCKS`, `BODY_PUSH_SPIN`, `TRACTOR_MOST_MASS`, `HELM_SPEED_CAP`), most beside every other test of their batch. A unit test could fail for a GameTest that calls `Config.X.set(` without a batch of its own, or list the ones allowed, as `RestartListedTest` guards restart tests; it would have caught this one before it cost a ship.
- **A block of stone as a second visitor is enough to test a clamp from the autopilot's side**: the same step could test "prefer a clamp that would take the ship" if that idea is taken.
- **`getSubject()`**: a program can set a mode's subject and cannot read it back (`getModel()` reads it only for a model).
- **A limit on the subject in `HoloProjector.show` itself**, so an addon's own code and the debug command (i179) cannot save a huge string either.
- **A mode's own check of its subject**: `HoloMode` could carry a predicate, so `setMode("addon:radar", "sideways")` could answer `bad_subject` from the addon, as ours do.
- **`MilestoneChecks` is a start on idea i104** (a datapack check at server start): the same listener could resolve the other ids a
  datapack entry points to (a recipe's milestone and category, a chassis's size class, a relic's schematic) and warn the same way.
- **A failing fold of two branches onto one test class:** `ReplicatorLogicTest` is the catch-all for milestone unit tests and boots
  the game; a small `MilestoneChecksTest` beside it would need the same `fastTest` exclusion. Left in the one class for now.
- **A run without CC in the full CI** (`tools/ci-local.sh`): one filtered start with `-PwithoutCC`, about 20 s, would keep "optional" true; today nothing fails when a class outside `compat/cc` and the GameTests starts to need CC.
- **`tools/gametest.sh --without-cc`**, so the run gets the script's clean world and JVM kill instead of a bare Gradle call.
- **Split the nine classes** so only their CC tests need CC (the decision above): a run without CC would then cover most of both suites.
- **`ShipWatch` for the `approachDock` rig and the anchor tests**, which sample a ship from their own tasks: the same skipped ticks can hide a peak there. Not looked at one by one.
- **More ids for the start-up check:** it does not yet look at ids that name items or blocks (an asteroid vein's `block`, a
  monolith shape's `block`, a codex entry's `icon`), a milestone criterion's dust `kind` or `dimension`, a relic's `kind`,
  or a module's weather list. Each is a few lines in `DatapackChecks.problems`; say if they are wanted.
- **A command for the same list** (`/voidreclaimer debug datapack`), so a pack maker can check after `/reload` without
  restarting: the check runs only at server start today.
- **A serial number for each command** (the reviewer's): each command call returns a rising id, carried in `vr_autopilot_done` and on the event. Why: `replaced` is told after the new command stands and CC events arrive late, so a script cannot tell whether an end is about the command it just gave or the one before.
- **A "self" flag on the end** (the reviewer's): a third argument saying the Helm's own script caused it (`clearAutopilot`, a command of another name). Why: it answers the pending question about a script hearing its own clear as noise, without taking the end off the game bus.
- **The script's state as a pure class with a table-driven unit test** (already in "Ideas for the owner"; the review adds weight): ends are now told from about ten places, and both older bugs found were "the match goes with the command" transitions such a test would have caught.
- **`DockingAutopilots.flying` prunes its map on every call**, now for every Helm under any command: fine today, worth one prune a tick if scripted fleets grow.
- **`getAutopilot()` could say how the last command ended** (`lastEnd = { command, reason }`), for a script that polls and does not listen. Small, server only.
- Name the Replicate key where the player looks: in the Codex's Controls page, or as a small "Ctrl+Enter" hint beside the Replicate button when the keyboard was the last input.
- The first sheet with chat shows that at the smallest GUI (640x480 at 2) three chat lines sit right over the boots readout and reach the far-left signal markers' height; a full chat (ten lines) covers the markers on the left half. Worth a look when the HUD is next tuned: the chat could be narrowed there, or the markers drawn over it.
- **The same lag for the body and dust syncs** (`/vrphoto synclag` taking a kind): the Body tab reads `BodyData`, which this lag does not hold, so a race between a body change and a queued design can't be made with it yet.
- **A second test world for the headless client** (`quick.sh world NAME`): leaving one world and joining another is the only way to see a cross-world leak, and `/vrclient statics` is made for exactly that check.
- **Find why the client hung after closing:** if it happens again, a thread dump (`jstack PID`) taken by `stop` before the kill would name the thread that kept the JVM alive.
- **A chosen swatch that has the keyboard's ring shows only the ring** (the cyan ring sits where the white "chosen" outline is). A second, inner outline for "chosen" would show both.
- **i161 (one label placer for every marker layer) reads as built too:** every marker layer has placed its label through `HudKeepOut.label` since 2026-11-11. If nothing more was meant by it, it can come off `docs/approved-ideas.md`.
- A debug command that sets the link's signal for a minute (`link signal <player> <0..1>`) would make the static, the bars,
  this warning and the countdown checkable in seconds; finding the range edge by teleport took most of this item's time.
- `link spawn` shells did not appear in the seat's picker (eight rows, no scroll seen), so a fresh seat could not link to one.
  Worth a look: either the picker cuts its list at eight or a spawned shell is not on the player's list.
- **Correction to i023's idea about the picker:** the seat's picker shows eight shells a page and has a next-page button
  (`ShellPickerScreen.ROWS_ON_A_PAGE`), which I missed in the test client; a `link spawn` shell was most likely on a later
  page, so there is nothing to fix. The test world's list is long with old wrecks: a debug command to forget wrecked shells
  would shorten it.
- Once the cause is known, the wind should skip a ship that lies on ground (or ease to nothing at the ground), or a parked
  airship will creep however the sleep question ends: in the test the hull had crept about a tenth of a block in 15 seconds.
- The corrector pushing a held hull into what holds it may also explain small creeping of docked or clamped ships far from the origin; worth one GameTest (a ship pressed on a wall by a thruster in deep space) when the fix is built.
- **A corner-first crash breaks very little, at any speed (from the bench above):** a deck turned 30 or 45 degrees breaks 1 to 3 glass blocks at 8 b/s and the same at 30 b/s, then stops dead; flat-on it breaks all 9 it meets at every speed. So what a crash breaks goes by how many blocks touch, hardly by speed, between 8 and 30 b/s. If a fast crash should plough deeper, the bench is now there to tune it against. Nothing changed.
- The showcase's village exhibit (`debug/showcase/earth/VillageExhibit`) could call this to show all eight houses; not changed, as the exhibit's look is yours.
- **From the reviewer:** `station/MassPull.push` pushes a ship with mass blocks every step inside a field, so one resting on a deck under a gravity generator probably never sleeps either (unverified; a test like the Earth one would show it). The ship overlay's precision line could say "standing down" or "correcting". `shipPrecisionBench` could log how far the centre moves in a spin with no drift far out.
- **A keeper that gives back only motion a ship really covered** (from i119, 2026-11-12): a deck held by a wall reports a drift of 0.005 b/s and goes nowhere, and the keeper hands that drift back after a sleep. Summing what the ship covered each step while its speeds held tells the two apart (measured: 2% covered at a wall, 100% in free drift). Tried, passes every keeper test, not built.
- **A debug line for "why is this ship awake"** (from i119): the overlay could show a ship's reported speed beside what it really covered in the last second, and which step last moved it (corrector, keeper, wind). Both i119 and the wall test took hand-added prints to see.
- **`aSlowDriftStopsAtAWall` never drifts:** its deck starts against the wall. A second test with a real gap (a block away at 0.2 b/s) would cover a true slow hit.
- `quick.sh screen NAME` could shoot a made-up screen at the eight GUI sizes on one sheet, as `quick.sh hud` does for the HUD: a screen's layout depends on the GUI size the same way, and the clipped Shell Picker rows were found at one size only. It needs the same resize step as `hud`; say yes and it is one small PR.
- **A lane that overlaps the big suites.** Lane 2's restart tests could start while `gametests` (173 s) and `aeronautics` (78 s) run, which would end the whole run near 600 s instead of 824 s. Not built: the two 10 GB-heap suites share the machine with it, and the tests that need timing may flake. Worth one measured try on the Omen.
- **A restart-only mode for `tools/ci-local.sh`** (say `--only-restart`): after a change to a save or a chunk handler the restart tests are the part that matters, and they are now about 9 of its 14 minutes.
- **A correction to the backlog:** i071 said 22 restart tests; the real count is 31 (28 main and 3 Aeronautics). Its line is gone from `docs/approved-ideas.md` with this PR.
- **A seat index saved with the level** (id to dimension and position) would let a break be told to a player who is offline, make `occupant()` and the picker's "seat gone" cheap, and remove the 20-tick heal's reason to exist. A small PR of its own; not built.
- **A chat line or a toast when the seat is lost**, so the player knows why the main body's charge stopped. Not built: a text the player reads is a design call.
- **A debug readout for a link** (`debug link`): its `since`, `seatEnd`, the charge so far, and whether a seat with its id is loaded. It would have made every question in this change a one-line answer. Not built.
- **`getCharge` on the Uplink Seat peripheral** (the energy the link has gained so far and whether the seat stands), for a CC script that tends a row of seats. Not built.
- **Print the trace in chat on every crash** (or on every crash that breaks something), behind a config switch off by default: a playtester who just saw a ship stop dead could paste the lines into a bug report with no command typed in time.
- **Write the trace to a file when blocks break,** so a long unattended test (a bench, a CC script) leaves the evidence for each break beside its log.
- **Use it for the corner-first crash:** a ship that hits a wall with a corner at 8 to 30 b/s breaks only 1 to 3 glass and then stops dead, which is what i150 (the touch test) is meant to fix; `shipCrashYawBench` plus this trace shows which hull block met what and where the 0.25 share cut it.
- **A correction to the backlog:** i085 (an `api` gravity-source interface) was already built (`api.gravity.GravitySource`, implemented by the Gravity Generator and the Dense Core, tested by `TestSource` in `GravityGameTests`, listed in `docs/design/extension-points.md`); its line is gone from `docs/approved-ideas.md` with this PR.
- **`quick.sh screen NAME`:** one call that opens a screen, shoots it at each of the eight GUI sizes and lists any overlap, as a sheet. Fit problems (the Shell Picker's rows, the Station Core's line) were found one size at a time by hand.
- **A body preset that fits its mass budget.** `body preset @s mech full` gives a body at 5.5 of 5 mass: every shot of the Body tab and Assembly view in that state shows "Mass 5.5 / 5" in orange and "Too heavy: slower, hungrier". That is the real warning, but a test body that reads as a normal body would make the usual picture of these screens; a `full` that fits, or a second preset, would do it.
- **A word from `debug crash` and `debug sweep` right after `scene ship`:** the ship is still assembling for a second and the answer is "No ship in this level", which reads as a failed command. "No ship in this level (one may still be assembling)" would save the retry.
- **Move `BodyStats` into `api.body`** (21 files and the users in the `body` package), so `BodyStatsEvent` stops naming a game class. It is a record that an addon builds to replace the stats, so it moves, not gets an interface. Mechanical, and best done when no other branch is open on the body package.
- **Move `OnlineSystems.Kind` into the api** (13 files), or let `SystemOnlineEvent` name the system by a `ResourceLocation`. It is saved by name (`frame`, `sensor`) and sent by ordinal, so the move keeps both; it needs the saved-data rule (old saves load, fault-checked, reviewed, full CI).
- **A `BodyParts.module(socket, kind, index)` read:** the module at a mount, without handing out `BodyData.Mount`.
- **Prove "the api jar alone" with a compile, not a text scan.** `ApiReachesTest` keeps a list true; a small test addon (a listener for every api event, a criterion) compiled against `apiJar` and Minecraft and NeoForge only would show what an addon can really do. The workshop's example addon could be that proof once `BodyStats` and `OnlineSystems.Kind` are behind api types.
- **Check the api's signatures by reflection** (the reviewer's idea). A unit test that loads the compiled `com.voidreclaimer.api` classes and walks every public and protected method, field, constructor, supertype and generic argument, failing on any `com.voidreclaimer.*` type outside `api`. It turns "in signatures" versus "only in bodies" (kept by hand in "The api jar") into a checked fact, and it catches wildcard imports, which `ApiReachesTest`'s regex misses.
- **A signature snapshot that enforces the version bump** (the reviewer's idea). A sorted list of the api's public signatures in a text file; a test fails when a signature goes or changes while `API_VERSION` stays the same (additions only need the file refreshed). The "raise it when..." rule becomes mechanical, so a future refactor cannot forget the bump.
- **A way to skip look-only changes without the game jar** (the reviewer's idea). `boolean sameParts(BodyParts other)`, or a documented `equals`, so a `BodyChangedEvent` listener can ignore a change of look.
- **One `/vrphoto screen` entry per state** for the pictures that have several: the Backup Core dark and full, the Anchor holding and empty, the Monolith's five archive states. A name like `backup_core_dark` would show the line that is hardest to reach in the game.
- **The aim boxes could show the whole aim.** One way: a line of text under the boxes ("Aim: -29999999, 319, 29996000") that is always the whole number, with the boxes left as they are for typing. Another: stack the three boxes in a column: nine characters need about 62 pixels a box (9 digits of 6 pixels and an 8-pixel border), and three of them are 186 pixels, more than the panel's 160 inner pixels, so a row cannot hold them and a column can. A third: let the box show the front of its number, with the sign, until it is clicked. Which it is, is a layout call; the picture is how to look at it.
- **A `probe_blind` and a `probe_no_casing` entry**, one per state, in the idea the Backup Core note already gave (one `/vrphoto screen` name per state).
- **`tools/fault.py` could run a Python test** (a mode such as `py tools/art/test_art_page.py`), so the Python tools' tests are fault-checked by the same tool, restore and all, in place of the scratch script this PR used.
- **The page could say when it was built** ("Built from 541 rows on 2026-11-12"), so the owner sees at a glance whether the page is behind the list.
- **A `/vrphoto screen` entry per state**, as the Backup Core and Probe notes said: the Fabricator idle, waiting for room, and with an empty Grid.
- **A colored item** (a data component carrying the dye), so dyed lamps can be carried, plus a recipe (dye and lamp) and washing the dye off with a water bottle or a cauldron.
- **A showcase row of all sixteen dyes**, or an airlock: a Create Deployer holding dyes already recolors a light (and uses the dye up), and a CC script can flip one between red and green with `setColor`, which was the use the idea named. A Ponder scene could show it.
- **An "old chunk loads" GameTest helper** (the reviewer's): it would decode a hand-written chunk-section palette through the codec `ChunkSerializer` uses, so every future block-state property gets a one-line test of the real save path. The full CI cannot check it, since it only makes fresh worlds.
- **One shared CC color parser** (the reviewer's): the lights and the Holo Projector would take the same inputs (case-insensitive dye names, `#RRGGBB`, CC's own `colors.red` constants), so a script written for one works on the other.
- **Keep the air bar full while drowning is harmless** (`LivingBreatheEvent`), so a body under water shows no empty bar and bubbles for nothing.
- **A debug command for stuck bodies** (`debug stuck`): whether the vanilla box, each hit box and the held-frame check each say the body is in a wall, and where the move would send it. The review showed those checks can disagree, and this is how it would be found.
- **A Ponder scene of the drones' own** (what a Helper Drone does: ferry, collect, mine, and how a Relay, a pad and a Station Core keep it going), using the shared helper.
- **`tools/ci-local.sh` could keep its last result in a file** (say `build/ci-result.txt` in `reclaimer-ci`: the commit, the seconds, green or red), beside the per-step logs it already writes. Today the closing line ("done in 839s: main at 3e7b5b77 is green") is printed only on the terminal of whoever started the run, so a session that did not start it, or one restarted in the middle of it, cannot tell which commit the last full CI covered and whether it was green until `HANDOFF.md` is edited. Small, and it makes "whoever runs it reads the result and tells the other" something the other machine can read for itself.
- **A `GameTestConfig.with(value, body)` helper** that sets a config value, runs the test and puts the value back however it ends. Today 138 `Config.X.set(...)` calls in the GameTests put values back by hand (a `finally`, a delayed reset), and a test that fails before its reset leaves the value set for the next one in its batch.
- **A debug command that places Backup Cores the player owns** (say `debug core place <count>`): checking the waiting-core line needs four cores with an owner, and `/setblock` gives none, so a quarter of an hour in the test client went on trying to place a fourth by hand (a right-click on a core uses the core, so it cannot be placed against another's face, and the view did not seem to follow `/tp` with a rotation). One command would have shown the line in a minute, and the same command would serve the respawn paging check (1.7) that is still unseen.
- **A `scene dock`** (a station with a free Docking Clamp facing a ship that is ready to approach it): `debug dock` and the docking HUD are for a seated Helm and a clamp on a station, and today the only station with a clamp is one a GameTest builds, so the readout's main path ("Approach to ...", ready or not) and `debug dock on` cannot be seen in the test client in two commands the way `scene ship` and `debug sit` give a ship to fly.
- **A test that keeps goggles and Jade lines short** (a unit test over the lang file, like `TranslationKeysTest`): the longest goggles or Jade line in the mod is the waiting Backup Core's (79 characters with its arguments counted as two digits), the next is 57 and the median 26, and Jade draws its whole box smaller, in whole steps, once a line passes half the GUI's width. A limit of 60, with that one line on a short list of allowed long lines, would pass today and fail the next 79-character line the day it is written. It is a number for you to set, so it is not built; the shorter wording for the waiting line is ready on the Omen's local branch `core-waiting-shorter` (749f0542) if you answer the row `n1112z-waiting-line-width` with "shorten".
- **The Helm's texture is 128 x 92**: the client log says "Texture void_reclaimer:block/helm with size 128x92 limits mip level from 4 to 2", the only warning from our mod in a start of the test client (the rest come from Create Propulsion, TFMG, JEI and vanilla). A size that is a multiple of 16 both ways, 128 x 96 for example, would let the game mip it fully, so it would stay sharper at a distance. Art is yours, so only the note.
- **`quick.sh log`: the client log's warnings and errors grouped by logger, with the ones that name our mod first.** I did this by hand with `grep` four times in one evening (the test client's `run/logs/latest.log` and the full CI's `build/ci-*.log`), and a bad `translatable` key or a missing texture would show there before it shows on a screen. It would sit beside `quick.sh gui` as the other "look for me" command.
- **Mark the deliberate WARN in the log** (small): the portal's "could not be assembled" line reads like a failure in every full CI log, and it cost a look tonight. Ending it with " (a test forced this)" when the ship's name is in `UNASSEMBLED_FOR_TESTS` would tell a reader at once. Not built.
- **A test that keeps goggles and Jade lines short** (say 60 characters with each argument counted as two digits): the longest after this change is 57, so it would pass today and say so when a line like the first waiting line is added. `TranslationKeysTest` already reads the lang file; the width limit is a number the owner could set (and a pattern for the lines that are meant to be long).
- **`vr_docked_here` for a docked Helm**, an event of its own with the station's name and the clamp's place, kept the same way: a restarted script would know where it is without asking `isDocked()` and then looking for the clamp.
- **A general "the block moved" hand-over in `ListeningComputers`**: an undock moves the Helm and restarts its computer too, so a script flying out hears nothing of `vr_undocked` either. `hold` now makes that a few lines for `ShipUndockedEvent`.
- **`getApproach()` could say why the clamp is not ready** (`reason = "no_signal" | "blocked" | "misaligned"`), so a script that hears `not_ready` can tell the player what to fix. The clamp already knows which check failed.
- **`getAutopilot()` could carry `waited`** for `approachDock`, the ticks counted so far, so a script can show a countdown.
- (From the T14's Titan review) A debug `body migrate-preview <player>` that says what loading a body of an older format would change (for the Titan: which neck gets a Core Mk I), before a save is opened for real.
- (From the T14's Titan review) The Titan shell's recipe could take a `#void_reclaimer:tier4_cores` tag instead of the Core Mk IV item, so an addon's tier 4 core works too (extensibility rule 3).
- (From the T14's Titan review) Now that the shell takes a Core Mk IV, the "cheap" `shellPrices` fee could drop by about one core's metallic cost, so the shell's total price stays where it was.
- **`tools/ci_due.py` prints main's old count for a docs-only branch** ("8 of 10") even when that branch resets the counter. Only the wording is wrong, but it reads like a mistake. It could say "not due: no game code changed; main's count before this merge: 8".
- **A short player README would carry i078 and i079,** which wait because there is no README or published modpack list. It could cover the required and optional mods, a pointer to Jade Sable Compat for Jade on ships (MIT, client only), and a note that Jade can be moved off the top centre, where our HUD markers can sit. Not built: a new file players read is yours to call.
- **One shared slot-choice function** over (empty slots, locked slots, selected, tool active), called by both `InventoryLockMixin.getFreeSlot` and `InventoryLock.keepsOut` and unit-tested, so the two copies of the hand rule cannot drift apart. (The Opus reviewer, through the T14)
- **Cover `isItemValid` in the same mixin** (false for a locked slot), so an addon that asks before it inserts skips locked slots too. (The Opus reviewer)
- **A debug command that gives an item by each path** (`Inventory#add`, the item handler, the whole capability) and prints which slot it landed in, or whether it was dropped. (The Opus reviewer)
- From the reviewer: a `replicator jobs <player>` debug command listing each job's place, id, recipe and progress; a client debug toggle that finishes job 0 the moment a drag starts, so a drag across a sync can be made by hand (`/vrphoto synclag` can't); give every `NO_ID` job an id once at login and delete the place-and-recipe fallback.
- Arm the trap in the GameTest server's start and make a run fail (or at least log) when a caller other than a test's own is listed at the end of a run, so a new bug of this kind shows up in CI without anyone looking.
- A `debug lookups` line in the crash-report details, with the top callers, when the trap is on.
- **Approved ideas that are already built** (2026-11-13): `docs/approved-ideas.md` still listed i161 two days after it was built (1b11437e, 2026-11-11). A check that greps merged commit subjects for each listed id and prints the matches (today: i036, i072, i112 and i189, all with work left) would catch a forgotten removal.
- **`ci_due.py` and debug files** (2026-11-13, the T14 and the Omen both): it said "Full CI due: DebugMenus.java: CompoundTag" for i072's debug command, which only fills a placed block. Leaving `debug/` out of its saved-data words, as it already leaves out `gametest/`, would stop that false alarm; not changed, since the rule is yours.
- **An in-world way to pin a Holo Projector's readout** (i036): today only CC and the debug command pin it. A wrench click on the projector, then on the block, would let a player without a computer do it; on the Running page as `n1113k-i036-pin-cc-only`.
- **A ship whose RCS lock is off keeps rolling after Q and E come up (T14, seen at `scene ship`'s Helm, 2026-11-13; the Omen's check, same day):** with "RCS lock OFF" on the HUD (the state of the T14's test world), `debug helm` prints roll authority 0 and a roll started with Q or E holds its 54.4 degrees a second for as long as one watches, with the dampener on: the dampener is linear only, and the lock is what stops a spin (the code's own comment says so). On the Omen's world, with the lock on, authority was pitch 83, yaw 77, roll 140, a roll was -76 or +76 degrees a second and the spin braked to 0 within about half a second of the key coming up. So it is not a bug, only a thing to know: a ship with its lock off tumbles for good after a roll key, and a new player may not know the lock is off. Whether the lock should start on for a new body is the owner's call; nothing changed.
- **Say why a pinned readout is blank** (i036, 2026-11-13): while the pinned block is gone or is not the readout's kind, the hologram shows nothing and the goggles still say "Reads the block at x, y, z from it". A dim "nothing there to read" under it, in the goggles or on the hologram, would tell a player the pin is why.
- **Turn a pin with its contraption** (i036, 2026-11-13): implementing Create's `TransformableBlockEntity` on the Holo Projector would turn the pin's offset with a contraption's rotation (and mirror), so a pinned readout on a bearing or a gantry keeps its block. Small, but it needs a contraption GameTest.
- **"Turn a pin with its contraption" is done** (i036, 2026-11-13): the Holo Projector implements Create's `TransformableBlockEntity` (06410250), and a GameTest turns a pinned projector on a real Create bearing (ac9c3559), so the earlier idea of that name can go on the next prune.
- **`debug use` does not assemble a Create bearing** (2026-11-13): it goes through `ServerPlayerGameMode.useItemOn` as a click does and reports success, yet a motor-driven Mechanical Bearing stays unassembled (above). Worth a look before relying on `debug use` for Create blocks; a real right-click was not tried, since in zero-G a `/tp ... facing` did not hold the view on the block.
- **A readout of kept stacks:** `/void debug kept <pos>`, or a goggles line like the Fabricator's "can't be read" count, so a player sees what a block holds unseen before breaking it (the reviewer's idea).
- **Bring kept stacks back on a tick,** as the Fabricator's `bringBackReadable` does, not only at the next load, once their mod is back and there is room (the reviewer's idea).
- **Sneak-use with an empty hand takes an ion shield out** of a Relay or an Uplink Seat, without breaking it (the reviewer's idea).
- Run the six cases above once a week (i088) and add a row to the baseline when a change touches Sable, ships or stations; a script that appends the `BENCH` summary lines to a file under `docs/` would make it a one-line job. Not built; say if you want it.

## Decisions pending (for the owner)
Choices taken alone during unattended stretches, each the safest reversible default. The section named after each item has the details; the owner can overrule any of them.
Older ones, 2026-11-07 to 2026-11-12, are in `docs/history/decisions-2026-11-07-to-12.md` (moved on 2026-11-13: open questions live on the Running Decisions page, and these stay here only while their rows are open).
- **The title no longer fits the words.** Default taken: "Log 0004: Redundancy" is left as it is, because the owner approved the words and not a new title. The log is now about variety, not redundancy, so the title reads a step off; "Log 0004: Variety" would fit. Say which.
- **Who gets it.** Default taken: every player on the server when a Monolith rises, since the log is about the world and not about a person; a player who joins afterwards does not get it (nothing grants it again). Giving it to the player who placed the Monolith would need the event to say who.
- **The milestone's title and hint.** Default taken: "Standing" for the title (the log's own name) and "Raise a Data Monolith on healed ground" for the hint (the Objectives panel does not list it). Both are mine.
- **The mark and where unread items show.** Default taken: in the same table as the rest, named `unread <id>` with their count, so `link census` before and after a mod is removed shows them moving from the readable names to `unread` ones. A separate line for them would be the other way.
- **A job that can't be read counts its readable items as unread too.** Default taken, since the whole job is kept as saved and nothing in the game sees it.
- **The drone only hovers.** Default taken: it stands over the pad for the whole scene. A drone that flies in, docks and shows a charge would say more about the pad, and needs the scene to drive its position (`modifyEntity`) and a charging mark; the helper is where that would go.
- First Green's log has placeholder words, written by me (default): the owner may supply their own. Also on the Running page (`n1112z-first-green-log`).
- The Levitite Blend gets a JEI note and no recipe change (default: the smaller of the two the idea names). Also on the Running page (`n1112z-levitite-note`).
- The waiting line's words ("Not on your list: waiting for a slot (place N in line), as 3 cores are listed") and the three CC names are mine (default). Also on the Running page (`n1112z-core-waiting-line`).
- 6,000 is my default for the pad's buffer (the smallest round number that holds one drone's trip). Also on the Running page (`n1112z-pad-buffer`).
- `quick.sh start` and `window` refuse beside a heavy job and do not hold the lock while the client is up (default: the half of i180 that cannot hold a verify up forever). Also on the Running page (`n1112z-quick-idle`).
- How the Levitite Blend can be fed by a hopper (default: recipes unchanged, the JEI note stands). Also on the Running page (`n1112z-levitite-design`).
- Whether the waiting Backup Core's line stays at 79 characters (default: it stays, as you chose; the shorter line is ready on a local branch). Also on the Running page (`n1112z-waiting-line-width`).
- The Levitite Blend's JEI note says to put the powder in first and the recipes stay as they are (default: the smaller of the ways to answer "a hopper can feed it"; the recipe change is the row `n1112z-levitite-design` on the Running page).
- The words that make a merge "due now" (saved data: `CompoundTag`, `ListTag`, `SavedData`, `saveAdditional`, `loadAdditional`, `AttachmentType`, `NbtOps`, `NbtUtils`; chunks: `TicketType`, `ForcedChunk`, `setChunkForced`, region tickets, `LevelChunk`, `ChunkAccess`, `ChunkMap`) are my default: wide enough to catch a save change, narrow enough that datapack codecs do not count. Also on the Running page.
- **The `docked` end is kept 10 seconds for the restarted computer.** Built: 200 ticks, a constant (`CCEventBridge.DOCKED_END_HELD_TICKS`), handed to the first `listen()` on the docked Helm. Other choices: not at all, scripts read `isDocked()` (as before); a config value; or keeping the computer's listener across the move, which CC does not allow since it makes a new computer instance.
- **`getMovedTo()` on `HelmAutopilotEndedEvent`** is new public API beyond the one `ShipDockedEvent` getter that was agreed. It is how the CC side learns the new place without knowing of clamps. The other choice: the bridge works it out itself from `ShipDockedEvent`, with the two events' order to get right.
- **What counts as waiting for `not_ready`.** Built: only a tick with the clamp not ready and the hull within 1 block of its waiting spot. The other choice: every not-ready tick since the command was given, which would also end a long flight in to an unpowered clamp before the ship is even there.
- **The count goes back to 0 whenever the clamp is ready**, so a clamp that flickers (a redstone clock, a vessel that lines up and slips) never ends `not_ready`. The other choice: a count that only pauses.
- **A renewal keeps the count.** A script that gives `approachDock()` again every few seconds still hears `not_ready` after 30 seconds in all. The other choice (a renewal starts again) would make the end unreachable for such scripts.
- **600 ticks is a constant, not config** (`ApproachDock.NOT_READY_TICKS`). Say so if a server should set it.
- **The Core Kit's price.** You said the Titan Core Kit's price rises by the second core. The kit gives three sections and no core: the core that unfolds on a neck comes only with the Titan shell (`Bodies.preset`). So I put the second core on the shell's price, as a Core Mk IV it takes as an item, and left the kit's price as it was. Other options: also raise the kit's price; or have the kit give a Core Mk IV too, at a higher price.
- **A neck fitted by hand comes with an empty core mount.** The player fits a core; on a tier-4 Titan only a Mk IV goes in, as for the saucer. A half with an empty neck still separates, on the fallback store. Filling it with a free core when it is fitted would hand out a core each time a neck goes on. Other options: refuse to separate a half with no core; or refuse a neck until a core is fitted to it.
- **An old Titan runs at tier 1 after it loads** (a Mk I in its neck, and the weakest core sets the tier) until a Mk IV replaces it; parts already on it keep working, but no new tier-2-or-higher part goes on. That follows your "a Mk I core" and "the weakest core". Other option: an old Titan gets a copy of its saucer's core instead (a free Mk IV).
- **The neck is lighter by the second core's mass** (1.6, from 3 to 1.4), so a whole Titan keeps your 12 s half turn; a hand-built Titan whose neck has no core yet turns a little faster until one goes in. Other option: keep the neck at 3, and the Titan turns in about 12.4 s.
- **How the Dyson Sphere adds to two cores:** weighted by each core's sunlight, so each gains what it would alone (you said only that the sunlight rates add up).
- **i112, one per-player cache helper:** the T14 found every static per-player map already cleared on logout or server stop, except `Wear.GATHERED`, which is harmless to lose. Default: not built; the line stays in "Build it" with the finding. Say if you still want it as a tidy-up. (Running page row `n1113c-i112-not-built`)
- **The program's name is `dock`, at the ROM's top level** (`/rom/programs/dock.lua`), so it is typed as `dock`. Another mod with a ROM `dock` would clash; a `void_reclaimer` subfolder would need an autorun file to add it to the shell's path. Default: `dock`. (Running page row to add: `n1113d-dock-name`)
- **i135 is a guard in `tools/ship.sh`, not a change to the handoff mod.** The mod is shared by every project; the guard holds whatever a handoff or a reminder says. Running page row `n1113e-i135-guard`.
- **The name `SystemKind`** (beside `ModuleKind` in `api.body`), for what was `OnlineSystems.Kind`. Default: `SystemKind`. Running page row `n1113f-system-kind-name`.
- **A probe whose payload can't be read waits in the air** (not landed, no chunk held) until its mod is back. The other way would land the capsule and keep the raw item in it as a block, which needs a block entity on the capsule. Default: it waits. Running page row `n1113f-probe-waits`.
- **A drone with a cargo it can't read stops working until the mod is back** (it counts as loaded, so it waits at its destination). The other way would set the stack aside in a slot of its own and let the drone go on working, at the cost of a second saved field and a second thing to drop or keep when it is taken back. Default: it waits. Running page row `n1113f-drone-cargo-waits`.
- **The 300 ms pause after a cancel stays** (i186 said "no pause"), for the reason above. Default: keep it. Running page row `n1113e-i186-pause-stays`.
- **Ids are random numbers, not a saved counter.** Nothing new is saved beside the job; `freshId` skips any id the queue already holds. Default: random. Running page row `n1113e-i186-random-ids`.
- Is the trap's mixin in the shipped mod, off until `debug lookups on`, or should it be test-only (the i019 line said "test-only mixin")? Default taken: in the mod, off at start, since a bug seen in a real game is the one that needs it and it costs one flag read per lookup. Easy to undo: delete `ChunkLookupTrapMixin` and its line in `void_reclaimer.mixins.json`.
- **A gone mod's job waits behind the others, and a job that makes nothing at all is still given back** (i146 asked for the first; the second can never finish). It holds one of the 5 queue slots until its mod is back or it's cancelled. Default: as built. Running page row `n1113g-i146-waits-behind`.
- **Which blocks a click near a ghost uses.** Default: a block entity, a menu, or a use of its own in its class; a block in the ghost's own cells prints unless it has a block entity. No tag was added for a datapack to change it. Running page row `n1113g-i016-click-rule`.
- **Which thrusters share, and how fast.** Default: any electric thruster with any touching one (an Ion Thruster feeds an RCS jet and the other way), every 10 ticks as lights do, with no config switch. A ship battery block that feeds everything it touches (the idea's other half) was not built. Running page row `n1113h-i099-share`.
- **Where the Uplink is refused.** Default: aboard any ship, moving or parked, the same as a passenger already was; making the mirror ride along with the ship was not built (far harder). Running page row `n1113h-i046-aboard`.
- **Where the line goes and what it says.** Default: the top of the stack right of the hotbar, in the flight readout's dim blue-grey, naming the bound key. Running page row `n1113i-i163-orbit-line`.
- **Wait, or move aside.** The idea gave two ways: toasts move left of an open screen, or wait while one is open. Default: they wait, under any screen but the chat (a toast doesn't cover the chat). Server notices (`NoticeToast`, such as the Station Anchor's low reserve) still show at once, since a warning shouldn't wait. Running page row `n1113i-i175-toasts-wait`.
- **A command, not a key.** The idea said a Ponder-like key. Default: a debug command, `showcase what`, since a key binding would sit in every player's controls list for a debug world. A key, or `showcase what` on a key in photo mode, is the other way. Running page row `n1113j-i090-command`.
- **i100 not built:** a Helm driving Create Propulsion's thrusters would switch them to Propulsion's saved peripheral mode, so a crash mid-flight leaves one firing (above). Running page row `n1113j-i100-not-built`.
- `debug screen` leaves the block it placed where it stands (default taken alone: break it by hand, as `setblock` would leave it; a `debug screen clear` or a block that removes itself on close are the alternatives).
- The three gravity entries are left with no energy so their fields never push the tester out of the menu (default taken alone: `debug charge` switches them on, so the screen's picture differs from `/vrphoto screen`'s lit generator).
- **How a player pins without a computer.** Default taken: only CC (and the debug command). An in-world way (say, sneak-use with a wrench on the projector, then on the block) needs a gesture of its own. Running page row `n1113k-i036-pin-cc-only`.
- **A pinned block that is gone shows nothing** rather than falling back to the nearest, so a readout never quietly switches machines. Same row.
- **`ci_due.py` and `debug/` (2026-11-13, the T14):** the idea in "Ideas for the owner" said to leave `debug/` out of the saved-data words. Default taken alone: leave out only the loose NBT words there, keep the words that store something (`SavedData`, `saveAdditional`, `loadAdditional`, `AttachmentType`) and the chunk words. Easy to widen or revert: one regular expression in `tools/ci_due.py`.
- **The Module Wheel's key (2026-11-13, default taken alone):** the wheel moved from Left Alt to the key under Esc (grave accent), so Left Alt is only Free Look and free look works on bodies with tool mounts. Other choices: a mouse button (middle is the orbit camera's old key), Left Alt for the wheel and Free Look moved instead, or a modifier pair such as Ctrl+Q. The default is reversible: one constant in `ModKeyMappings`.
- **The README's burner line (2026-11-13):** the owner asked for the Aeronautics hot-air number (i040) under "Recommended settings" and in `docs/pack/defaultconfigs/aeronautics-server.toml`. The T14 has not measured it yet, so the README names the setting (`hotAirStrength`, checked in Aeronautics 1.3.2's server config) and says a value will follow. The number, and the pack's default config file, go in when the T14 sends it, in their own small PR.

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

## Tools: the art list covers everything the mod draws (2026-11-07)
The owner asked for one page of all the art still needed. `docs/art/assets.csv` (the list `rd_generate.py` reads) had missed what was added since 2026-10-29, so `tools/art/asset_list.py` now lists:
- **Item icons:** `core_mk3`, `core_mk4`, `helm`, `helper_drone`, `void_alloy`, `incomplete_quantum_receiver`, and the 16 Shuttle and Titan section icons. Those sections are parts of one whole model each, so they need icons only.
- **Block textures:** the 12 asteroid ores, the 4 rich asteroid veins, and the faces of the Chemical and Ion Thrusters, Cloud Siphon, Docking Clamp, Holo Projector, Kinetic Drive Base, Launch Controller, Magnetic Barrel, Payload Chamber, Quantum Receiver and Station Core (the Uplink Seat shares the Station Core's faces).
- **Holo-displays:** `holo/panel.png` and `holo/glow.png`. The panel's note says `HoloTexturesTest` needs its marks texel opaque white.
- **Missing module models:** now read from every `module(...)` in `ModItems` without a `geo/module` model. That gives 28 modules (sensors, compressors, plating, cores mk3/mk4 and others), none of them drawn on the body.
- **A new group, "Entity and block models (GeckoLib)":** Titan, Shuttle, Mining Probe, Mass Driver, Station, Mech Suit, the Test Starship, the Spire tower and the Helm block. Each row gives its texture size, what uses it, `--promote-as` and its animation names.
  - The owner's own RD models count as owner art.
- **Future phases:** the rows for the Helm, Mass Driver, Spire, asteroid ores and Cloud Collector are gone, because those now exist.
- `ASSETS.md`'s hand-written "At a glance" counts were stale. A generated "Counts (generated)" table replaces them.
- The art README and skill now name the `forge` remote for the `art-staging` courier branch; GitHub is suspended.
- The list grew from 428 rows to 526. The new rows are mostly placeholders; 28 modules and 16 future rows still have no file.
- `test_rd_generate.py` passes (44).
- The page built from the list: https://claude.ai/artifact/TkNAvQeh65PSQAYCdrAK2s (private). For each group it gives what the art is, the output, how it comes into the mod, its cost and a command. It also has a row picker that writes one command per job kind, and a short list of animations to keep for each model. Prices come from `rd_generate`'s own offline table. Still needing art, 240 rows: $67.23 with Blocky or $52.43 with Blocky Lite. Everything, 418 rows: $130.99 or $86.12.

## Fix: a helper drone flying off to charge shows its thrust on the client
- The mod review of 2026-11-06 (link, helper and holo area, bug 1) found `HelperDrone.moving()`, which picks the thrust or idle animation, reading server-only state on the client. The links and job phases have been synced since; the trip to charge was not (`home` is the server's), so a drone flying to a pad or a Station Core showed its job's animation instead, and one charging could show thrust. The client now reads the trip from the synced mark (`HelperStatus.onTripToCharge()`): Going home shows thrust, Charging doesn't. The server keeps its own reading.
- Tests: `LinkMarksTest.theClientKnowsATripToChargeOnlyByTheMark` (unit); its fault (Charging not counted as a trip) was caught. Not seen in a client: a drone goes to charge only with a powered pad or core in reach, and thrust against idle is hard to judge from a still; worth a look in the next playtest with a helper drone low on battery near a Charging Pad.

## Fix: the hint card no longer covers the docking readout on a short screen (2026-11-07)
The T14 saw the "Helm linked" hint over the docking readout at GUI 640 x 360. The card's bottom sits 76 px up from the bottom of the screen, and the readout's five rows end 62 px under the middle, so on a screen under about 360 GUI px tall the two cross (for a three-line hint at 360; any hint at 240).
- `HintCardLayout.reaches(guiHeight, height, blockBottom)` says when a card would reach into a block over it. `DockingLayer.shows(mc)` and `DockingLayer.bottom(height)` give the readout's state and bottom edge; the readout's own render uses `shows` too.
- While the readout is up and the card would reach it, `HintCardLayer` doesn't draw the card and holds its time, so it shows in full once the readout goes. On a tall screen nothing changes.
- `HintCardLayoutTest.theCardWaitsWhereItWouldCoverTheDockingReadout`: the T14's case, the smallest GUI, 480 and 540 tall never wait, and the touching edge. Fault (`reaches` always false) caught.
- `docs/design/ui.md`, "Hints", says so.
- **Not seen in a client with a docking approach:** no scene puts an empty clamp on another ship within 64 blocks. The normal card was checked with the HUD sweep (`quick.sh hud hint-wait first`).

## Fix: a Replicator cancel or move on a queue that moved on does nothing
- The mod review (2026-11-06, "Replicator cancel can hit the wrong job", confirmed) found that the screen's cancel and move sent only the job's place in the queue (`ReplicatorActionPayload` with an index). A double-click on a job's "x", or the job ahead finishing between the click and the server, cancelled the job behind it, refunding it and losing its progress. The Fabricator already sent the recipe id for this.
- **Server:** the payload's cancel and move carry the recipe id of the job the screen showed at that place (`ReplicatorActionPayload.cancel(index, recipe)`, `move(from, to, recipe)`), and the server acts only if the job there still makes it (`Replicator.cancel(player, index, recipe)`, `Replicator.move(player, from, to, recipe)`, through the new `ReplicatorActionPayload.apply(player)`). A cancel or move with no id does nothing. The internal `Replicator.cancel(player, index)` (an unreadable job giving back what it took) is unchanged.
- **Screen:** the "x" and Delete or Backspace on a focused job take no cancel for 300 ms after one (`RecipeRows.CANCEL_GAP_MS`, `cancelTooSoon`): in singleplayer the new queue usually comes back between a double-click's two clicks, so the second click would name the job that moved up under the "x" rightly, and only a pause stops it. A drag notes the job's recipe as it starts and sends that, so a queue that moves on mid-drag moves nothing. Shift with Up or Down names the job it just carried (the focus goes with it before the sync), so holding it still moves one job.
- **Known limits:** two jobs of the same recipe side by side can't be told apart, by the server or the screen; a pause of more than 300 ms between clicks cancels the next job, as the player can see it there. The refund of a same-recipe job is that job's own (its items, the body that paid). A per-job id would end both (see the ideas).
- **Reviewer agent** (opus, high; rule 9, the payload changed), on the first version, which had only the server check: (1) the usual double-click was still not stopped, since the sync is back before the second click, while the docs said "never": taken, the 300 ms gap and honest docs; (2) fast Shift with Up or Down named the old queue's job and was refused: taken, the moved job is carried; (3) a drag read the recipe at release: taken, noted at the start; (4) the GameTest skipped the payload's handler: taken, `apply` and two no-id cases; (5) the known limit was too narrow: taken; (6) a redundant bound check: removed.
- Docs: `docs/design/replicator-and-tools.md` ("Reorder").
- Tests: GameTest `ReplicatorGameTests.aCancelOrMoveOnAQueueThatMovedOnDoesNothing`, through the payload: a second cancel of the scaffold leaves the thruster behind it, a cancel past the end, a move from a place the job left and a cancel or move with no id do nothing, and a cancel and a move naming their jobs still work. Unit `RecipeRowsTest.aSecondCancelInsideTheGapIsDropped`. Not seen in a client.

## Fix: the Station Anchor's goggles and Jade lines fit a small screen (2026-11-07)
The T14 saw Jade's box for an unassembled Station Anchor run off the right edge of a 640-wide GUI; here it ran off at 427 x 240. The line "Not a station yet: Left Shift + Right Button shows what it would gather, up to 2000 blocks" was about 90 characters, and Jade sizes its box to its longest line.
- `goggles.void_reclaimer.station.not_assembled` is now "Not a station yet: up to %s blocks", and a new `station.preview` line says "%s + %s shows what it would gather" (`station/StationGoggles`). The Core and the Anchor both use them.
- `StationGogglesTest` expects the two lines; fault (no preview line) caught.
- Seen in the client: the HUD sweep (`quick.sh hud jade-after`, looking at an Anchor) shows the whole box on screen at all 8 GUI sizes, 320 x 240 included.
- `docs/design/ships-and-stations.md` quotes the new lines.
- Still there, not from this change: at GUI 427 and 320 wide, Jade's box moves under the top pieces and sits over the crosshair; in deep space the left-edge marker labels draw over it.

## Ideas: the art page's builder (2026-11-07)
The art page (https://claude.ai/artifact/TkNAvQeh65PSQAYCdrAK2s) is built from `docs/art/assets.csv` by a builder kept outside the repo, in `~/Projects/reclaimer-scratch/artpage/`.

## Addon workshop Phase 2: the api jar: done
- `./gradlew apiJar` and `apiSourcesJar` build `void_reclaimer-<version>-api.jar` (and its sources) from `com.voidreclaimer.api` alone: 138 entries. `publishToMavenLocal` publishes it as `com.voidreclaimer:void_reclaimer-api` and the mod as `com.voidreclaimer:void_reclaimer`, artifacts only. Checked: both in `~/.m2`.
- A composite build reaches the api jar by the capability `com.voidreclaimer:void_reclaimer-api` (the `apiJarElements` variant). The addon workshop (`voidien/reclaimer-workshop`, Phase 3) uses it.
- The forge's Maven (`/api/packages/voidien/maven`) is set up only when `forgeMavenToken` is in `~/.gradle/gradle.properties`.
- `ApiReachesTest` (unit) keeps the classes of ours outside `api` that the api package names to the list in `docs/design/extension-points.md`, "The api jar". Fault-checked: dropping `dust.DustData` from the list fails it.

### Known issues
- The api leaks four internal types through signatures: `BodyData` and `BodyStats` (`BodyChangedEvent`, `BodyStatsEvent`), `DustData` (`MilestoneContext`) and `OnlineSystems.Kind` (`SystemOnlineEvent`). An addon that calls those methods against the api jar alone fails to compile until each gets an api type in front.

## Addon workshop: Phases 1 to 3 done (2026-11-07)
- The workshop is the private forge repo `voidien/reclaimer-workshop` (local copy `~/Projects/reclaimer-workshop`). It leaves this repo untouched apart from the api jar ("Addon workshop Phase 2: the api jar", above).
  - **Phase 1, the reference library:** `refs.lock` and `tools/refs.py` (pinned, scanned for a no-LLM AGENTS.md). There are pages for Ponder, Flywheel, Registrate, Create: Hypertubes, Create: Power Loader and Steam 'n' Rails (the 1.21.1 port, PoppyBlossom/Railway-1.21.1 0.3.0-beta.2, the version our 2026-10-30 spike loaded). Create, Sable and Aeronautics/Simulated get our own calls only.
  - **Phase 3, the addon template:** `addons/example` (it posts a chat line on `MilestoneReachedEvent`), the shared `gradle/addon.gradle`, `tools/new_addon.py` with its self-test, and the `/new-addon` skill.
- The example built against the api jar from `~/.m2` and through `-PreclaimerDir=../reclaimer-main` (a composite build; the substitution resolved to the project). A `runServer` smoke test loaded it and reached "Done".
- Full CI on `70f01a0f`: green (997 s).

### Known issues
- **A dev run without CC: Tweaked crashes on server start.** Outside production NeoForge registers our GameTests: `GameTestHooks.addGameTestMethods` reflects every holder's methods, and `CCPeripheralGameTests` names CC types, giving `NoClassDefFoundError: dan200/computercraft/api/peripheral/GenericPeripheral`. Players are unaffected (production registers no GameTests), and our dev runs always have CC. The workshop's addons now run with CC: Tweaked.

## Answered ideas out of PROGRESS.md (2026-11-07)
- The owner's answers on the ideas page (2026-11-07, 164 ideas) took 192 lines out of `PROGRESS.md`'s "Ideas for the owner": the ones answered Build it (136) or Later (18), the ones answered No, and the ones found done or duplicated. i086/i087 (the held-bodies plan) count as built. The owner asked for this edit.
- The stale Decisions-pending entry "Chunk saves in deep space (i026), waiting for a go" is gone: i026 landed in `4dde9f80`.
- What is still to build went to the new `docs/approved-ideas.md`, grouped Build it, then Later, by area, each line with its id. `docs/design/plans.md` points to it.
- Kept in "Ideas for the owner": the two unanswered T14 ideas ("Count issued parts" and "Your old body's parts").

## Addon workshop Phase 2: `API_VERSION` (2026-11-07)
- `com.voidreclaimer.api.VoidReclaimerApi`: `API_VERSION = 1` and `apiVersion()`. The constant is inlined into an addon at compile time; the method reads the running game's value. It goes up by one with any change that could break an addon built against the last api, and additions leave it alone (`docs/design/extension-points.md`, "The api jar").
- `ApiVersionTest` (unit) keeps the number in that doc equal to the constant. Fault-checked: with `API_VERSION = 2` it fails.
- This was the last missing item of the workshop prompt's Phase 2.

## Turn speed on the assembly screen (i047 item 3, 2026-11-07)
- A part's stat changes show the turn as degrees a second (`StatDelta.TurnLimits.degreesPerSecond`, `BodyHeading.degreesPerTick` at the config's `bodyTurning` numbers, read through `BodyTurning.limits()`), not the bare turn rate. Mass counts, so a heavy part now shows as "Turn speed, °/s 45 > 30" in the worse colour. Before, the row moved only when the turn rate itself did. A body below the Ship faces where it looks and has no row. The old lang line `assembly.void_reclaimer.stat.turn_rate` is replaced by `assembly.void_reclaimer.stat.turn`.
- The stats block (the Replicator's Body tab and the assembly view) gains "Turns 45°/s" for a Ship and up. The cosmetics under it now start under however many lines the stats took, rather than at a fixed 94 or 106 pixels.
- Tests: `StatDeltaTest` (45°/s for a basic Ship, 30 with half its mass again and worse, a bigger turn rate better, the config's fastest holds, no row for a Drone, and none for a Mech becoming a Ship, which would read "Infinity > 45"). Fault-checked: the per-second factor and the finite guard. Seen in the game: "Turns 39.4°/s" on a full Ship preset's Body tab, the cosmetics under it.

## Fix: the death screen's shell card needs the network's range (i047, 2026-11-07)
- From an earlier review, confirmed in the code: `ShellReach.request` checks the signal only for a link from a seat (`seat != null`), and the death screen's shell card asks with none, so a player could die and wake in any shell, however far out of range.
- `Links.onRespawn` now reads the signal from where the player woke to the shell (`Signal.read`) before linking. Out of range, the player stays in the new Drone and is told "That shell is out of the network's range from here. You woke in a new Drone." It isn't made a seat link, which would charge the main body while away.
- `aPlayerWakesInTheShellTheyChose` put its shell 98,800 blocks from the spawn and passed only through this gap; its shell is now 600 blocks from the spawn.
- Test: `MainWreckGameTests.aShellOutOfRangeIsNotWokenInFromTheDeathScreen`. Fault-checked: without the check it fails with "woke in a shell 223,000 blocks from the spawn".
- **Known issue:** the death screen still offers an out-of-range shell. Its status comes from where the player died, not where they will wake (the spawn or a chosen Backup Core), so the card can't say yet. Greying it out would need the status per wake place.

## Deep space chunk saves leave out empty sections (i026, 2026-11-07)
- Measured first, with a throwaway GameTest timing `ChunkSerializer.write` on an empty deep-space chunk, warmed up: **1.07 ms** of the server thread per chunk, all of it packing 254 empty sections (the result was 1.1 KB compressed). A player flying fast unloads several chunks a tick, so it showed up. After the change the same chunk takes **0.06 ms**.
- `mixin/ChunkSerializerMixin` and `space/EmptySections`: in `void_reclaimer:deep_space` only, a section that is all plain `minecraft:air` and holds only the generator's biome is not written. Its light, if any, still is. `hasOnlyAir()` alone was not enough: it counts cave air, void air and modded air-like blocks, which would have come back as plain air (the T14's review). Vanilla loads a missing section (or one saved with light alone) as air with the plains biome (`LevelChunkSection(Registry)`, read in the 21.1.265 sources), so the save marks the chunk tag with `void_reclaimer:left_out` = the biome id, and a load of a marked save gives every section it wrote no biomes for that biome back. The load does not look at the level's generator, so it keeps working if a datapack changes deep space's generator later.
- Saves stay loadable: worlds saved before this wrote every section, carry no mark and load exactly as before; a marked save naming a biome no longer registered also loads as vanilla does. An unmodded game opening a newer world sees the left-out sections as plains. Sable plots and asteroids have blocks, so their sections are written as before.
- Tests in `EmptySectionGameTests`:
  - `aDeepSpaceSaveLeavesOutEmptySectionsAndLoadsTheSameChunk` writes a chunk with one stone block, checks only sections with blocks are written, reads it back and compares every section's blocks and biomes. Fault-checked both ways: with no biome restore it fails with "section 0 came back as minecraft:plains"; leaving out sections with blocks fails with "the save wrote 0 sections of blocks for 1 with blocks".
  - `aSectionOfCaveAirIsWrittenAndComesBackAsCaveAir`: one cave air block in an otherwise empty section survives a save and a load. Fault-checked: with `leavesOut` back to `hasOnlyAir()` alone it fails with "the cave air came back as block.minecraft.air".
  - `aSaveWithoutTheMarkLoadsAsVanillaLoadsIt`: with the mark removed, the empty sections load as plains, as vanilla loads them. Fault-checked: restoring unmarked saves too fails with "an unmarked save gave its top section void_reclaimer:deep_space, not vanilla's plains".
- Ruined Earth is left alone: biome restoration rewrites its biomes, and the change was planned for deep space only. Its air sections could get the same treatment later (they would need their written biome kept, which `leavesOut` already checks).

## Held bodies 2.10a: the maths of a rolled flight view (2026-11-08)
- Pure `flight/FlightAttitude(yaw, pitch, roll)`: its axes in the world (`basis`, unrolled exactly vanilla's view, up and right as `FlightPhysics.thrustDirection` uses them), a roll about the look, two mouse turns, the attitude back from its axes (`of`, the yaw nearest the last, over the top coming back within ±90 with yaw and roll turned half round), and a camera's in-between (`between`).
- Two mouse turns: `turnLevel` turns the mouse's movement by the roll into vanilla's yaw and pitch, so with no roll it is vanilla's turn and the roll never drifts; `turn` turns about the body's own axes, Space Engineers' way, which loops over the top but rolls the view when yawing while pitched.
- `FlightAttitudeTest` (13 tests), fault-checked: the roll's sign and the level turn's pitch.
- Not wired in yet: Q/E keys (2.10b) and flight and camera (2.10c) come next.

## Held bodies 2.10c1: thrust along a rolled body's axes (2026-11-08)
- `ModAttachments.FLIGHT_ROLL`: a flying body's roll about its look, in degrees (Float, not saved, not synced: flight runs on the client, the server only checks speed, which a roll doesn't change).
- `ThrusterFlight.attitude(player)` (the heading from `BodyTurning.of`, rolled) and `thrust(player, input)` (`FlightAttitude.basis().along`) replace `FlightPhysics.thrustDirection` in `step` and in the exhaust trail (`ClientBodyController`). With no roll it is the same thrust as before.
- GameTest `FlightGameTests.aRolledBodyThrustsAlongItsRolledAxes` (X 66_500): rolled 90 right, Space pushes toward the old right (-X looking south) and strafe right toward the old down, the thrust's size unchanged. Fault-checked (the roll dropped in `attitude`).
- Nothing sets the roll yet, so play is unchanged: the Q/E keys, the mouse turn and the camera roll are 2.10c2.

## Known issues
- A big body's hit boxes don't roll (plan Phase 3.1).

## Held bodies 2.10c2: Q/E roll in flight, with the camera and mouse (2026-11-08)
- Keys "Flight: Roll Left" and "Flight: Roll Right" (`ModKeyMappings.FLY_ROLL_LEFT`/`RIGHT`, Q and E, `SeatKeyContext.BODY`, so the Helm's own Q/E are untouched). `client/input/ClientFlightRoll`: while on thrusters with no screen open, drains vanilla's drop and inventory clicks that share a key with them (as `ClientPilotController` does at the Helm), and rolls `ModAttachments.FLIGHT_ROLL` at `ThrusterFlight.rollPerTick`: the new config `flight.rollRate` (90 degrees a second), and no faster than a big body turns (`BodyTurning.degreesPerTick`). Off thrusters the roll is reset to 0 at once.
- The mouse: `HeldTurnMixin` hands a rolled flyer's turn to `ClientFlightRoll.turn` (`FlightAttitude.turnLevel`), moving the last tick's angles with it as vanilla's turn does.
- The camera: `client/camera/FlightCamera` (priority LOW, after the orbit camera) rolls the view so the body's rolled up is the top of the screen, through `ShipCameraMath.roll`, between ticks by the last tick's roll. Photo mode is left alone.
- The Codex's flight page lists the roll keys and the Inventory key, and its text names the roll keys.
- Unit test `FlightAttitudeTest.theFlightCameraShowsTheRolledAxes` (vanilla's `Camera.setRotation` maths: the screen's top and right are the body's rolled up and right), fault-checked (the camera roll's sign).
- Client check (headless client, survival Drone in deep space): E and Q roll the view both ways; Q dropped nothing and E opened nothing; I opened and closed the body inventory; Space while rolled -45 moved the body along the rolled up (dot product 1.000 with the expected axis).

## Known issues
- The body model doesn't roll in third person: the camera rolls round an upright body. The model and a big body's hit boxes rolling wait for Phase 3.1.
- Landing, sitting down or being held drops the roll at once (step 2.11 eases it).

## Held bodies 2.11: settling upright, and taking off level with the frame (2026-11-08)
- `client/camera/CameraSettle` (LOWEST priority, after every other camera handler): when the view's mode changes over (flying, held, seated, level), the roll eases from what was drawn last to the new one at 180 degrees a second (pure `RollSettle`, `RollSettleTest`: the short way round, the cap, a stalled frame), so a rolled flyer landing and being held turns onto the frame's floor, and one landing elsewhere or sitting down turns level, without a snap. A roll that changes smoothly (a turning vessel) is never eased; one that jumps more than 45 degrees between two frames in the same mode is (`RollSettle.jumped`): a hold moving onto another face, or the take-off roll below, which is set on the tick after a frame has already drawn the released hold. Photo mode is left alone.
- Taking off from a vessel's field (`ClientFlightRoll`), with `camera.shipViewRoll` on, the flight roll starts at the frame's up (`Holds.worldUp`, `FlightAttitude.rollToward`; `FlightAttitudeTest.rollTowardBringsTheUpToTheFramesUp`), so the view and the thrust axes don't jump.
- `CameraSettle.Mode` listed under "Fixed sets".

## Held bodies 2.6: the body model turned by its frame (2026-11-08)
- Most of 2.6 was already on `main` (`cf0fe914`): `HeldClient.push` moves and turns a held player (`BodyRenderEvents`) and a shell (`BodyHostRenderer`). The push comes before `BodyRenderer.preRender`'s lift, so the lift is along the frame's up.
- New here: a player walking in its frame (`HeldClient.localLook`: held, with `Hold.look` set, `walksInFrame`, its ship on the client, not posed) is turned by the whole frame (`HoldRule.frameTurn`, the ship's turn times the frame's basis, with yaw 0 at `FrameLook.reference`). `BodyRenderer.applyRotations` then turns it by the local look: the yaw, plus the pitch for rigs that pitch. Before, it was tilted upright and then turned by the world's yaw, which on a wall says nothing about a look along the wall's up. A held body doesn't lean (the lean reads world motion against the world's yaw). Others (mobs, shells, flyers) keep `drawnTilt`.
- Unit test `HoldRuleTest.theFrameTurnOfVanillasLookIsTheFramesLook`: for all six ups, several yaws and pitches, and on a turned ship, the frame turn of vanilla's look is `FrameLook.look`, and the body's up is the frame's. It passes, and catches both faults tried with `tools/fault.py`: the ship's turn dropped, and the frame's left axis flipped.

- **Client check (`build/client-shots/held-26-*.png`):** a Mech held on the 45° deck, seen from the front view at two looks 90° apart, stands square to the deck and shows the camera the same chest face both times: it faces its look. On a wall (the cube's west inner face, `debug hold @s east`), the cube is too small for a third-person camera, with a Mech or a drone, so that view was inconclusive; the wall case is the unit test's (all six ups) and takes the same render path.

### Known issues
- **A grounded held player slid on the client once, not reproduced.** In the last session's run, `Holds.travel` saw an "outside" push of about (0.0025, 0, -0.0148) in the world every tick and folded it into the frame's velocity, so the body slid off the 45° deck after about 5 s. On a fresh client start with the recipe below it stood still for over 10 s, through a 45° and a 90° turn, a release, and a hold on a wall. A temporary logging mixin at HEAD of `Entity.setDeltaMovement(Vec3)` saw only one writer for the held player besides our own placement: vanilla's small-speed zeroing in `LivingEntity.aiStep`, which can change each axis by under 0.003, under the 0.005 outside threshold except when all three axes are near 0.003 at once. The earlier run had hot-swapped several builds and rebuilt the scene, so a drifting deck or a stale swap is the likeliest cause. If it comes back, the same mixin finds the writer.
- **Held mobs and shells don't turn with a spinning deck.** `Holds` sets only a player's yaw from its local look; a held mob or shell keeps its world yaw, so on a spinning deck it stays facing the same way in the world while the deck turns under it.
- **Photo mode drops a held body.** A held body in photo mode fell through its deck; `quick.sh photo` also leaves photo mode on (`/vrphoto exit`).

### The client recipe that holds
`/void_reclaimer debug holdbodies on`, `/void_reclaimer weather stop`, `/tp @s 23608.5 215 19980` (before the rebuild: rebuilding the scene with the body standing in it makes the deck drift and Sable throws the body), `/void_reclaimer scene frames`, wait 4 s, `/void_reclaimer body preset @s mech full`, `/gamemode survival`, `/tp @s 23608.5 202.0 20002.0 -90 20`, `/void_reclaimer debug hold @s`. Front view: F5 twice from first person (the back view puts the camera inside a Mech).

## Held bodies 2.3: the camera stands in a ship's frame (2026-11-08)
- `client/camera/HeldCamera` (client, `ViewportEvent.ComputeCameraAngles`): while a held player walks in its frame (`walksInFrame`, a local look set, riding nothing, not in photo mode), the view's yaw and pitch come from `Hold.look` turned by the ship's `renderPose` this frame, so a turning ship doesn't step the view tick by tick. The view rolls so the frame's up is up on screen (`ShipCameraMath.roll` with a world up vector, a new overload the quaternion one now uses); straight along up it keeps the last roll. `camera.shipViewRoll` off keeps the view upright, as for a pilot.
- The eyes: `CameraPhotoMixin` adds `HeldCamera.eyeShift` (`FrameLook.eyeShift`, pure): from vanilla's eye height above the feet along +Y to the same height along the frame's up, by the ship as drawn. On a wall the camera is no longer inside the wall; on a ceiling it hangs below it.
- The third-person front view and the orbit camera keep their own yaw and pitch and only roll. A Drone or an engaged Mech flying in a frame keeps the world's view: rolled, its mouse would turn it about a tilted axis.
- Unit tests: `ShipCameraMathTest.aFramesUpAcrossTheViewRollsItAQuarterTurn` (a wall's up east rolls the view +90 looking north, -90 looking south, the last roll kept looking along it, the vector form equal to the quaternion form) and `FrameLookTest.theEyesMoveFromAboveTheFeetToAlongTheFramesUp`.

### Known issues
- Raycasts (the crosshair's block, reach, use) still start at vanilla's world-upright eye, so on a wall the outline is drawn from about 1.6 blocks off the camera until plan step 2.5 moves `getEyePosition` into the frame.
- While orbiting, the roll is worked out from whichever yaw the event had when `HeldCamera` ran: the order against `OrbitCamera`'s handler isn't fixed, so an orbiting view in a frame can roll a little off its floor.

## Held bodies 2.7: the HUD's held down mark (2026-11-08)
- New layer `void_reclaimer:held_down` (`client/hud/HeldDownLayer`): while a ship's frame holds the player and its ship is on the client, a box in the attitude indicator's place with "DOWN" over it and an arrow along the frame's down as the screen shows it, shortened as down turns into or out of the screen; a ring with a dot when looking at the floor, a crossed ring when looking away. The maths is pure (`HeldDownMark`), from the camera's vectors, which carry NeoForge's roll (`Camera.setRotation(yaw, pitch, roll)`).
- The chat rises over it (`ChatClearance`), the client option `hud.hiddenLayers` hides it by `held_down`, and `HeldDownMark.Kind` is listed under the fixed sets.
- Unit test `HeldDownMarkTest`: level, partly down, at and away from the floor, rolled 90° each way and upside down; the box, its floor line and label inside the attitude box's place at GUI 320, 480 and 960; the ahead ring centred and unlike the crossed one. Fault-checked: the arrow's sideways sign flipped, and behind read as ahead, each caught.
- Client check (`build/client-shots/down-*.png`): walking in the frame on the 45° deck the view rolls level and the arrow points down the screen; at the floor the ring with a dot, away from it the crossed ring. A full Mech held there is a flyer (see below) and its arrow points along the deck's tilt on the unrolled view.
- 2.6 checked again on the path it changed: a thrusterless Drone walking in its frame (`build/client-shots/w26-*.png`), seen from the front view at three looks 90° apart, shows the camera the same face each time while the deck turns behind it. The Mech checked for 2.6 earlier was a flyer, so it went down the old `drawnTilt` path.

### Known issues
- **A Mech held after flying stays a flyer.** A Mech in zero-G is engaged, and `ClientFlightController` keeps a held, engaged Mech engaged (it only disengages on the ground while its thrusters are active, which they aren't while held), so `Holds.walksInFrame` is false: no local look, no rolled view, and it is drawn as a flyer. Plan steps 2.9 (the Mech walks and engages) and 2.11 (settling upright) are where this belongs. For client checks of walking in a frame, use a body with no thrust: `body preset @s drone`, then `body remove @s` each of `rotor_front_left`, `rotor_front_right`, `rotor_back_left` and `rotor_back_right`.

## Held bodies 2.8a: a sneaking held player stops at edges (2026-11-08)
- `FrameSweep.backOff`: vanilla's `Player.maybeBackOffFromEdge` along the frame's up. Each axis across up, then both together, loses 0.05 at a time while the box moved that far has nothing under its feet within a step; a move up along up, or a body neither standing nor within a step of the floor, is left alone, and so is the move along up.
- `Holds.walkSweep`: a walking player's own move runs through it while sneaking (`isShiftKeyDown`, as vanilla's `isStayingOnGroundSurface`); the speed the back-off held back is kept, as vanilla's, and only a block's stop takes speed. A flying player is never held, so vanilla's flying check needs no copy.
- Unit tests in `FrameSweepTest` for every up: backing off to the last place with floor under it while moving along the edge as asked, an outside corner, an L of floor where only the diagonal hangs over (vanilla's both-together pass), nothing changed away from an edge, and nothing changed falling or jumping (the floor within a step still counts as ground).
- Fault-checked: the both-together pass left out, and the floor looked for on the wrong side for a negative up, each caught; with the back-off left out of `Holds.walkSweep` the GameTest walked off the wall.
- GameTest `aSneakingHeldPlayerStopsAtTheEdgeOfAWall` (X 318 000): a held player sneaking along a wall stops with its box still over the wall's edge, then walks off it once it stops sneaking.
- Ladders, the second half of plan step 2.8, are their own PR.

## Held bodies 2.9c: an engaged Mech lands on a wall and is held (2026-11-08)
- Root cause of "a Mech held after flying stays engaged": `ZeroGravity.isZeroG` is true in any field that pulls more than `gravityStandAngle` off world-down, and `FlightInput.engagedNext` keeps a walker engaged whenever it is in zero-G; vanilla's `onGround` never fires against a wall either. So a Mech that flew onto a vessel's wall never disengaged, and was never held.
- `Holds.wouldHoldWalking(player)`: whether a vessel's field would take this body with legs into its frame if it stopped flying, by `decide`'s own rule (`HoldRule.frameFor` on the same pulls), behind `gravity.holdBodies`. Client-safe.
- `BoxCollision.restsAlong(body, down, depth)`: its boxes, or its one box, meet a block in the world or on a vessel within `depth` along `down`.
- `ThrusterFlight.engagedNext(player, upHeld)` (common code, so a GameTest can reach it; `ClientFlightController` calls it): in such a field the body is not in zero-G for this, and it has landed when it rests along the pull 0.1 deep. `canEngage` counts such a field as gravity.
- `ThrusterFlight.isActive` is left alone: a body in a sideways field stays on thrusters until it is held, so nothing is stuck if a `BodyHoldEvent.Enter` cancels the hold.
- GameTest `HeldPlayerGameTests.anEngagedMechLandsOnAWallAndIsHeld` (X 318_600).

## Known issues
- Where an addon cancels `BodyHoldEvent.Enter`, a Mech that lands on such a wall counts as disengaged while it rests there, but is not held: it is still in zero-G, so it stays on thrusters, and it counts as engaged again once it leaves the wall. Untested in the game.

## Held bodies 2.5: eyes, box and walls in the frame (2026-11-08)
- `HeldEntityMixin` hooks three of vanilla's `Entity` methods for a held body:
  - `getEyePosition()` and `getEyePosition(float)` add `Holds.eyeShift`, so the eyes are along the frame's up and the crosshair, reach and use go from where the body looks;
  - `makeBoundingBox` returns `Holds.worldBox`: the body's box stood along its frame's up at its feet, turned with the ship, and the world box round that;
  - `isInWall` asks `Holds.inWall`: the ship's own blocks at the eyes in the frame, a thin square 0.8 of the width across, as vanilla's.
- `Holds.liftClear` now builds the box the body will have once let go from `getDimensions`, and `release` calls `setPos` after clearing the hold so the box is world-upright again.
- New GameTests in `HeldPlayerGameTests`:
  - `aHeldBodyOnACeilingSeesReachesAndBreathesInItsFrame` (batch `held_ceiling`): a Mech hangs from an upside-down deck with a second layer where its world-upright eyes would be. Over 80 ticks of its own tick it is never in a wall and loses no health; `getEyePosition` is on `Holds.eyes` to 0.000000; its look hits the pillar in front 2.500 from the eyes at eye height (1.944); put inside the pillar, it is in a wall.
  - `aHeldBodysBoxStandsAlongItsFrame` (batch `held_box`): on a wall a Mech's box is 0.72 x 0.72 x 2.16 along the wall's up (world +z), its middle 0.0000 off; let go, it is 0.72 x 2.16 x 0.72.
- Fault-checked, each hook alone (`tools/fault.py`): without the eye shift, "its eyes are not along its frame's up" (3.888 off, twice the eye height); without the box, "the held box does not stand along the wall's up"; without the wall check, "inside the pillar it is not in a wall"; without `release`'s `setPos`, "let go, the box is not world-upright".
- The crosshair (`client/camera/HeldPick`, `HeldPickMixin` at the end of vanilla's `GameRenderer.pick(float)`): on the client, `Entity.pick` still casts the ray from the world-upright eyes although `getEyePosition` gives the shifted ones. Before the fix, the outline and a placed block landed about 1.4 blocks north of and nearer than the crosshair on the 45° deck. The server's `pick` is right: with the eye shift faulted, the ceiling test's look hits 3.888 from the eyes instead of 2.500. So for a held local player `HeldPick` picks again, as vanilla does but with a direct `level.clip` from `getEyePosition` along `getViewVector`: the nearer of the block (a ship's block measured in the world through `Ships.inWorld`, its hit kept in plot coordinates for use) and the entity, each within its own reach, and it sets `crosshairPickEntity`. Logged in the same frame, vanilla's hit and `player.pick`'s were the same block, and the direct clip's was about 2 blocks away. Client check: frames scene, `/tp @s 23608.5 201.0 20001.0 -90 20`, `/void_reclaimer debug hold @s`, mouse moved. The outline sits under the crosshair, and red wool placed with right-click lands there (`build/client-shots/held-pick-7.png`, `-8.png`). Client only, so no GameTest; a riding, unheld or spectating-another player keeps vanilla's pick.
- All 57 held and hold GameTests pass with the turned box.
- Found: Sable doesn't route vanilla's `isInWall` to a ship's blocks (without the hook the ceiling count stayed 0 and the pillar read as no wall), and vanilla's `pick` on a ship returns its hit in the ship's plot coordinates.

### Known issues
- `getEyeY()` is not hooked: it gives only a y, which a turned frame has no single answer for. Vanilla uses it for a few things (water at the eyes, some mob looks); left for now.
- The eyes and box use the ship's `logicalPose` on both sides, not the client's `renderPose`, because common code must not name `ClientSubLevel`. The client's crosshair is a fraction of a tick behind the drawn ship on a fast-turning deck.
- Entity types that override `makeBoundingBox` (shulkers, interaction entities, wind charges) keep vanilla's upright box when held.
- Unrelated, seen on `main` too: a plain `/tp` onto a deck with `debug holdbodies on` left the player unheld and drifting at 5.1 b/s; the decks also drift once bumped, so rebuild the scene (`scene frames`) and use `debug hold @s` for client checks.
- Review: asked of the T14 session (`reclaimer-t14`) at about 23:30 on 2026-11-07. No reply had come by landing, so it landed on the local checks alone.

## Held bodies 2.2a: the maths of looking in a frame (2026-11-07)
- `space/hold/FrameLook`, pure: a look from yaw and pitch about any of the six ups (vanilla's own on an unturned floor), the angles back from a look (the yaw nearest the last, never wrapped; along up the last yaw is kept), the world's yaw and pitch for a turned look, and a mouse turn that stops pitch at the frame's own ±90.
- Nothing calls it yet: the mouse hook (a client mixin on vanilla's `Entity.turn`: NeoForge's `CalculatePlayerTurnEvent`, which the plan named, carries only the sensitivity and the cinematic flag, never the mouse's movement), the local angles in `Hold` and the camera are the next PRs of step 2.2 and 2.3.
- `FrameLookTest`: vanilla's look on a floor, round trips along every up, the last yaw kept along up, no wrap, the pitch stop, and a sweep on a wall (up east) through the world's straight up that never jumps more than the mouse turned, with the world angles still pointing where the body looks.
- Fault-checked (`tools/fault.py`): no unwrapping of the yaw, no keeping the last yaw along up, a flipped left, and world angles worked out about the wrong up each make a different test fail.

## Held bodies 2.8b: ladders in the frame (2026-11-08)
- A held player now climbs ladders aboard a ship. Before, it couldn't: vanilla's `onClimbable` looks at the world block where the body is drawn, never the ship's, and a held player's walk never ran vanilla's climb anyway.
- `Holds.climbing`: the block at the feet in the ship's coordinates is a ladder (NeoForge's `isLadder`, so vines, scaffolding and modded climbables count), and `HeldWalk.climbsAlong` keeps only one standing square to the frame's up: a ladder whose facing lies along up is flat on the floor or ceiling. A climbable block with no facing counts.
- `Holds.climbSweep`: vanilla's `handleOnClimbable` along up (`HeldWalk.climb`: each axis across up capped at 0.15, down along up no faster than 0.15, none while sneaking), then 0.2 up (`HeldWalk.climbUp`) after a move that pushes into something or holds jump. The fall so far is forgotten while climbing, so no fall damage on letting go at the bottom.
- `LivingEntityJumpingAccessor` reads vanilla's protected `jumping`.
- Unit tests in `HeldWalkTest`: which ladders climb for every up and facing; the caps, sneaking and the climb's speed along every up.
- GameTest `aHeldPlayerClimbsALadderInItsFrame` (X 318 200, a wall turned 90°): climbs at vanilla's 0.1176 a tick, holds on sneaking, slides at no more than 0.15 a tick back to the wall.

### Known issues
- Held mobs don't climb: only a player's walk runs the climb. Vanilla mobs climb ladders rarely, and only on their own path, which held mobs don't follow.
- A ladder's own climb sound and the climbing pose aren't played or shown, as vanilla's come from `onClimbable` at the drawn world block.

## Held bodies 2.9a: a Landing Module brakes along the pull (2026-11-08)
- `Landers.brake` holds the fall along `ThrusterFlight.down` (the field's pull in deep space, world down elsewhere) instead of world −Y, so in a Gravity Generator's field pulling toward a wall the brake holds the fall toward that wall. The ground is measured by a clip along down from the box's face toward it (`Landers.reachToward`); straight down this is the old bottom-centre clip exactly.
- Pure `Landers.holdFall` and `reachToward`, unit tested in `LandersTest` (a wall's pull, 45°, straight down as before, rising left alone).
- GameTest `GravityGameTests.aLandingModuleBrakesAFallTowardAWall` (X 292_600): in a wall field 3.2 blocks from the wall, a fall of 1.0 a tick toward it is held to 0.263 (0.15 + 0.85 x 3.2/24), the speed along the wall is untouched, and a body with no module is not braked. Fault-checked: world-down in `brake` is caught.

## Held bodies 2.2b: the mouse turns the look in a ship's frame (2026-11-07)
- `mixin/HeldTurnMixin` (client): vanilla's `Entity.turn` on the local player goes to `Holds.turnLook` first, which turns the player's own yaw and pitch about its frame's up (`Hold.look`, `FrameLook.turn`) and cancels vanilla's turn. Only a player held in a frame it walks in (`walksInFrame`), riding nothing, with the ship known on its client; anyone else turns the vanilla way.
- `Hold.look` is null until the first mouse turn, then seeded from the current view in the ship's coordinates. A new frame (a new `Hold`) starts it again from the view.
- Each tick `walkPlayer` sets the world yaw, pitch and head yaw from the local look through the ship's pose (`Holds.face`), so the view turns with the ship and vanilla's raycasts go where the body looks. The walk's forward is the local yaw laid on the floor. The world yaw is the one nearest the last, never wrapped, so it interpolates the short way. A mouse turn also moves last frame's angles by as much, as vanilla's does.
- The world angles reach the server through vanilla's move packets: `Holds.move` swallows only the position.
- GameTest `aHeldLookTurnsAboutItsFrameAndWithItsShip` (batch `held_look`): a Mech on a wall spinning about its up turns 180° by the mouse, through the world's straight up, then holds still 20 ticks. The view stays within 0.1° of the look turned by the ship's pose (0.005° measured), never jumps 7° in a tick, and passes straight up.
- Fault-checked (`tools/fault.py`): without the per-tick `face` in `walkPlayer` the view lagged the ship by 28.6°; with `turnLook` returning false the turn assert failed.
- A trap for tests: vanilla's view vector comes from Mth's sine table and is a little short of unit length, so `acos(dot)` reads a few tenths of a degree between two equal directions. The test measures by `atan2(|a×b|, a·b)` (`degreesBetween`).

### Known issues
- Not yet seen in the game: the camera still draws the world-upright view (plan step 2.3, `HeldCamera`), so on a wall the picture and the raycasts differ until then. In-game check: stand on a gravity generator's wall, turn the mouse past straight up, and see the crosshair's block outline follow the look.

## Held bodies 2.4: the server's checks on a moving deck (2026-11-08)
- Most of plan step 2.4 came with 2.1. The server takes a held player's move in the ship's coordinates (`HeldMovePayload`, `Holds.acceptMove`), sweeps it among the ship's blocks and places the body by its own pose. The thruster flight checks (`ServerFlightHandler.checkSpeed`, `checkOverlap`, `FlightTracker.inFrame`) never run for a held player, who is never on thrusters. A flyer is never held.
- New GameTest `HeldPlayerGameTests.aHeldPlayerWalksOnAMovingDeckWithNothingSentBack` (batch `held_moving_deck`):
  - a 45° deck spins at 1 rad/s and drifts 3.4 b/s while a held player claims a walk across it, one claim a tick, its own tick run between;
  - result: 117.5° turned and 6.9 blocks drifted; every claim taken exactly; nothing sent back; the player's world position on the deck's pose to 0.0000 after each move and each tick;
  - halfway, a claim 0.5 into the deck stopped at its surface, and it alone was sent back.
- Fault-checked (`tools/fault.py`): without the place by the server's pose in `acceptMove`, "the server did not place the player on the deck by its pose".
- The audit of code that reads a player's speed as absolute: in our server code only `ThrusterFlight` (never for a held player), the void boundary (its push near the top or bottom of the world is taken as a knock, which is fair) and entities' own motion (debris, crates). Sable's own readers (its crash damage) are not ours to read (its licence) and stay unchecked.

### Known issues
- Still open from 2.1: a walk-speed window against the body's stats, like the flight check's, would be stronger than the bank. Left for later.

## Held bodies 2.9b: a body taking off from a moving deck keeps its frame (2026-11-08)
- `ShipFrame.aboard` returns the ship a body is held on (`Holds.of`). Sable never tracks a held body, so a player held for a while on a moving deck had no ship frame, and taking off it flew off at plain world speed instead of the deck's.
- GameTest `HeldPlayerGameTests.aBodyTakingOffFromAMovingDeckKeepsItsFrame` (X 318_400): held on a spinning, drifting 45° deck, the frame is the deck at its speed where the player is; let go, it still is.

## Helm cap indicator on the pilot HUD (i047 item 2, 2026-11-07)
- The Helm's readout carries its speed cap (`Readout.speedCap`, config `ship.helmSpeedCap`, one float more in the payload). `Readout.atCap()` is true from the last block a second under the cap, the ramp where the keys ease off (`HOLD_RAMP`), and over it.
- At the cap the pilot's speed row turns amber and reads "119.9 b/s AT CAP", or "119.9 CAP" where room is short (`PilotHudLayer.speedForms`). Under it, the row is the usual "49.7 b/s".
- Tests: `PilotHudLayerTest.theSpeedRowSaysWhenTheHelmsCapHoldsTheShip` (under, in the ramp, over, no cap sent) and the readout's codec round trip in `AttitudeTest`. Fault-checked: with no ramp, the ramp case failed; with the cap not read back, both codec tests failed.
- Seen in the headless client (`scene ship`, `debug sit`, `debug shipspeed 0 0 -97`, forward held): "119.9 b/s AT CAP" in amber.

## Held bodies 2.12: holding bodies is on by default (2026-11-08)
- Config `gravity.holdBodies` now defaults to true: a Gravity Generator's field on a vessel holds bodies in the vessel's frame, so they walk on its floors, walls and ceilings and ride it exactly. Its comment (and the generated config tooltip) says what off does: a field only pulls, as in open space.
- The held GameTests turn it on and, at their end, put back the default (`HOLD_BODIES.getDefault()`) instead of `false`, so a later test sees what a new world sees. `nothingIsHeldWithTheSwitchOff` still turns it off and puts the default back once it has looked.
- The whole suite with it on: main 1006 of 1006, Aeronautics 107 of 107 (the local `run/` and `run-aero/` configs set to true to match a clean checkout).

## Held bodies 2.10b: an Inventory key (2026-11-08)
- `ModKeyMappings.INVENTORY` ("Open Inventory", I by default, as in Space Engineers, in-game context): opens the inventory as vanilla's key does (a horse's or a boat's own where it has one, else the body inventory in survival and the creative screen in creative), and closes the body inventory. So the inventory stays a key away in flight, where Q and E are to roll (2.10c).
- Client only; not yet checked in the client.

## Issued parts carry their starter body's number: parts from an old body don't fit
- The owner's choice (2026-11-07, the T14's review of starter-parts-stay-out, finding 1): issued starter parts were left out of a main body's wreck, but parts put away in a chest before a death came back whole. So each death still made a set of Drone parts, with one extra step.
- `void_reclaimer:issued` now holds the starter issue number, not a bare mark. A mark saved before this (an empty compound) reads as issue 0, which is the first body (`Codec.withAlternative`).
- New player attachment `void_reclaimer:starter_issue`: an int, saved, kept on death, and synced to its owner for the tooltip. `IssuedParts.issueStarter(player)` raises it and stores `Bodies.starter(next)`. It is called by `Links.leaveWreck` and by the `body reset` debug command. A first join's default body is `Bodies.starter()`, issue 0, which matches the counter's default of 0. The `Outboxes` crash rebuild only rebuilds the wreck and issues no body.
- `Bodies.installSection` and `installModule` refuse a part from another issue with `BodyRules.Check.OLD_ISSUE`, which says "That part came with an old body. It no longer fits this one." Its tooltip reads "From an old body: it no longer fits".
- **Main body only** (the owner's second choice, 2026-11-07, after the reviewer's finding 1): a shell takes no issued part (`BodyRules.Check.NOT_MAIN_BODY`, "That part came with my main body. It fits only there, not in a shell."). Otherwise a player could swap a current starter thruster onto a shell, free the shell's own made thruster, and die for a new set, gaining one unmarked part per death. The server reads the link; a client reads `HOME_DUST_CAPACITY`, which is set only while linked. The tooltip now reads "Came with a new body: fits only your main body, and is lost if it is wrecked".
- The Body panel doesn't list a part that doesn't fit, so with only old parts the Replicator's list shows instead. The Shift pair fit skips such a part too, and a Blueprint passes it over.
- `body reset` refuses while linked ("unlink first"). It would reset the shell's body and leave the main body's own parts unable to go back on.
- Parts already on a shell from before this keep working; only installing one is refused. A shell's wreck still keeps its issued parts (`Wrecks.make(shell, false)`).
- **Known, by design:** marks saved before this read as issue 0, and every counter starts at 0, so parts stashed before an earlier death fit the current body once more. Each player gets at most one more set this way.
- **Reviewer agent** (opus, high; saved data + gameplay): (1) the shell swap: taken, by the owner's choice above; (2) the panel showed only greyed-out parts and hid the Replicator list: taken, it filters them out; (3) old saves get one more use: noted above; (4) `body reset` while linked: taken, refused; (5) the doc pointed addons at a class outside `api`: taken, it names the attachment; (6) the old-mark test parsed only the component codec: taken, it parses a whole saved stack.
- Docs: `docs/design/replicator-and-tools.md` (the death line), `docs/design/extension-points.md` (the component row).
- Tests:
  - GameTest `MainWreckGameTests.aPartFromAnOldBodyNoLongerFits`. After a death the counter is one higher. A stashed issue-0 thruster is refused and stays in the inventory. A made thruster goes on, and the new body's own thruster comes off and goes back on. A stack saved with the old empty mark reads as issue 0.
  - GameTest `aStarterPartFitsOnlyTheMainBody`. Linked into a shell, a current starter thruster is refused and neither the shell nor the inventory changes; after waking, it goes on the main body.
  - Fault-checked three ways, each caught: no number check, no raise at a new body, and no shell check. Five tests that compared a player with `Bodies.starter()` after a death now compare with the player's current issue.

## Rams shatter rock (i047 item 6, 2026-11-07)
- The owner liked "rams shattering rock is one tag line", so asteroid rock left `void_reclaimer:crash_proof` (`ModBlockTagsProvider`): a big body flying into rock fast enough breaks it, weakest first, by speed and the square root of mass, like any other block. Rock's hardness is 3, so a Ship breaks it below top speed. Mining by hand or with other tools still does nothing; only a crash or a drill-type part breaks rock. `CLAUDE.md` core design 6 and `docs/design/plans.md` say so.
- A rammed block keeps its full drop, as `machines-and-materials.md` already said for crashes.
- The same tag covers ship crashes and debris rocks, so a ship flown into an asteroid, and fast space-weather debris, also shatter rock. Loose fracture pieces are ships, so ramming one breaks its blocks too.
- Test: `CrashGameTests.aRamShattersRock` (it was `aCrashDoesNotDoADrillsWork`, which checked the opposite): a Ship at 0.7 of top speed into a wall of metallic rock breaks it. Fault-checked by putting the asteroid tag back.

## Fix: a core cut out whole no longer lands in the Salvage Tool's hand (2026-11-07)
- Found while checking the ideas page: `Salvage` gave a block salvaged whole (a Data Core from `RelicCoreBlock`, the `SalvagedWhole` api) with NeoForge's `ItemHandlerHelper.giveItemToPlayer`. That inserts slot by slot through `PlayerMainInvWrapper` (read in the 21.1.265 sources), past `InventoryLockMixin`, so it took the first empty slot: the empty hand holding the Salvage Tool, even with other slots free. The tool then stopped working until the core was moved. It now goes through `Inventory.add`, as a picked-up item does (other free slots first, never a locked slot, the hand only when nothing else is free), and drops beside the player when there's no room.
- Locked slots were not reachable this way in practice: salvage needs an empty hand, and the hotbar comes before the locked rows.
- Test: `RelicSalvageGameTests.aCutOutCoreKeepsOutOfTheToolHandAndLockedSlots`. Fault-checked: on the old code it fails with "the core went into the tool's hand".
- The idea "Addons can still fill a tool's hand" said nothing of ours called `giveItemToPlayer`; `Salvage` did. The only call left is the debug artifact command in `ModCommands`, which gives like `/give`.

## Fix: dying in a new body no longer makes free Drone parts (i047, 2026-11-07)
- From an earlier review, confirmed in the code: `Links.leaveWreck` leaves the body as a wreck holding every section and module as items, and the player goes on in a new `Bodies.starter()`. Dying in a starter body left a full set of Drone parts to loot, every time.
- The owner's choice (2026-11-07): the starter body's parts are **issued**, a new data component `void_reclaimer:issued` (`body/IssuedParts`), and the main body's wreck (`Links.leaveWreck`, and a wreck rebuilt after a crash, which can't tell the two apart) leaves issued parts out, installed or carried. A shell's wreck keeps them, so scrapping a shell built from them gives them back (the T14's review). Parts made or found go in as before. A tooltip line says "Came with a new body: lost if your main body is wrecked" (`client/IssuedPartTooltips`).
- Body parts have no item-to-dust path (the Salvage Tool works on blocks), so nothing else needed the mark.
- Bodies saved before this have unmarked parts, which still go into their first wreck.
- An issued part doesn't stack with a made one, and a Body Blueprint fits a plain part before an issued one (it ranks parts with no components first).
- Test: `MainWreckGameTests.aWreckLeavesOutTheStarterBodysIssuedParts`. Fault-checked both ways: without the filter on carried items it fails with "the wreck kept an issued Thruster Mk I"; without it on the body's own parts, "the wreck kept an issued Drone Hull". Five older tests looked up starter parts as plain stacks and now find them by item (`TestPlayers.slotOf`, `Inventory.contains(Predicate)`).
- The Body tab's "fit the pair" finds a second copy by item when no exact copy is there (`BodyPanel.secondSlot`), so an issued and a made Thruster Mk I make a pair. One-of-a-kind parts from wrecks still need an exact match.
- Test: `MainWreckGameTests.aShellsWreckKeepsItsIssuedParts`.
- **Known gap (the owner's call, "Decisions pending"):** parts put away in a chest before a death still come back after it, so dying can still make parts with one extra step. The starter parts are cheap Replicator outputs (the Drone kit is 40 Metallic and 20 Silicate) and no recipe takes them, so this stays small.
- **The owner's decision of 2026-11-07** (to the T14's review, relayed by the T14: "Go with your suggestions"): the stash-before-death gap gets closed. Issued parts will carry a per-player issue number, raised at each starter issue, and `BodyRules` will refuse an issued part from an older issue, with a tooltip like "From an old body: no longer fits". It changes saved item data, so it is its own PR, which the T14 builds. Shells keeping their issued parts and `BodyPanel.secondSlot` pairing by item stand.

## Tools: `tools/gametest.sh --chunk-saves`
- `tools/gametest.sh --chunk-saves main|aero [filter]` (or `VR_CHUNK_SAVES=1`) runs a suite with real chunk saves and a real stop, as CI does (`-PgametestChunkSaves`). It keeps the script's cleanup of the entities, forced chunks and level attachments that a run leaves in the world.
- Why: on 2026-11-07 a bare `./gradlew runGameTestServer -PgametestChunkSaves`, run while reviewing i026, kept an earlier run's dropped item in the world. `ShowcaseBuilderGameTests.anExhibitBuildsIdleAndTheSameTwice` then failed ("1 items lie about") on every run, with no bug behind it. It passes with the cleanup. This came from the review's ideas, and the owner said to go ahead (2026-11-07).
- Checked: `tools/gametest.sh --chunk-saves main anExhibitBuildsIdleAndTheSameTwice` passed, and 15 region files were written during the run, so saves were on.
- Docs: `docs/debug-commands.md` (a new row), `docs/testing.md`.

## Held bodies 3.1: the turned-box backend (2026-11-08)
- `BodyBoxes.place(chassis, fitted, feet, Quaterniondc turn, scale)`: a body's boxes by any turn of its axes, not only a yaw and a pitch; the yaw-and-pitch `place` now calls it with `BodyBoxes.turn(yaw, pitch)`, so every caller is unchanged.
- `BodyBoxes.turn(boxes, by, about)`: placed boxes turned as one about a point, their middles round it and their own axes with it.
- `BodyBoxes.Moved` gains `normals`: the way out of each thing a move met, unit long, in order (empty when nothing stopped it; the two-argument constructor keeps the old call sites), and `grounded(up, steepest)`: whether one of them faces within the given angle of any up. A body standing still meets nothing, so the caller probes a hair along its down, as `BoxCollision.restsAlong` does.
- Nothing calls the new pieces yet: plan step 3.2 (an up that keeps changing, point fields) is the first.
- Unit tests `BodyBoxesTurnTest`: a turn made of a yaw and a pitch places as the angles do (50 random); turning placed boxes equals placing them turned (50 random pairs); a body stood on a wall reaches along the wall's up; a fall onto a floor and a slide into a wall each report one normal, grounded only with the matching up; a body tilted 30° lands on a deck tilted the same, grounded along the deck's up and not the world's.

## Addon workshop Phase 3: the template finished (2026-11-07)
- The workshop's main is at `aba9556` (`voidien/reclaimer-workshop`, remote `origin`). Phase 3 now has all of the prompt's list:
  - The template is `addons/example_addon` (folder = mod id, so `:addons:<mod_id>` for every addon). It has a Create kinetic block with a block entity (the Spin Counter: it counts turns and takes 1 stress unit per RPM), a Sable-aware block (the Locator: it projects its position out of a ship through Sable Companion), a Ponder stub, datagen for lang, block states, models and loot, two GameTests (a Creative Motor turns the counter; the locator off a ship), and its own `CLAUDE.md` and `README.md`.
  - `--for-core`: `for_core` in an addon's `gradle.properties` chooses its kind. A general Create addon compiles against Create (and the Ponder, Flywheel and Registrate jars nested in it) and runs with Create, Sable and Aeronautics only. A for-core addon also compiles against the api jar, requires `void_reclaimer`, checks `VoidReclaimerApi.API_VERSION` at start, and runs with the whole mod. `tools/new_addon.py` drops or keeps the template's `for-core:start`/`for-core:end` regions.
  - Sable Companion 1.6.0 is jar-in-jar (from `https://maven.ryanhcode.dev/releases`, as Create: Power Loader does). `runGameTestServer` and `runData` are in `gradle/addon.gradle`, with only the addon's GameTest namespace enabled.
  - The `/new-addon` skill runs the first build and the GameTests.
- Checked: both kinds were built from the generator and passed both GameTests (a general addon's run takes about 15 s). The counter test fails when the counter stops counting. The generator's self-test makes both kinds, and fails when for-core stripping or the folder renames break.

### Known issues
- **Both were seen working in a client on 2026-11-07, after this note was first written.** The Ponder scene plays once its schematic has air above the floor (workshop `be5c5a9`: Ponder skips `setBlock` outside the level's bounds, so a 1-high plate froze the scene at its first frame with no error). The Locator, placed on the `/void_reclaimer scene ship` ship and used, said "On a ship, at ... in the world" with a world position (workshop `432f9c9`). Its GameTest still covers only the case off a ship; Phase 4's ship harness would give it a sub-level.
- **A for-core addon still needs CC: Tweaked at dev runtime (tried 2026-11-07).** With CC left out and only `example_addon`'s GameTest namespace enabled, the dev server still crashed on start with `NoClassDefFoundError: GenericPeripheral`: NeoForge registers Void Reclaimer's GameTest classes whatever the namespaces, and one names a CC type. The workshop keeps CC for for-core addons (workshop `3cf64ac`).

## Fix: a missing section empties its child sockets (2026-11-08)
- The mod review of 2026-11-06 found `body.md`'s rule "a missing section empties its child sockets" not in the code: `BodyRules` never read `Socket.parent()`, so a Mech without its upper arm kept its forearm, hand and tool, and a hand could go on with no forearm.
- `BodyRules.normalize` now gives back, with their modules, the sections hanging off an empty socket, down the joint tree; `removeSection` goes through it, so taking a forearm off takes the hand too (and `debug-commands.md`'s "body remove takes child sections" is now true). `canInstallSection` refuses a socket whose parent is empty with the new `Check.NO_PARENT` ("That socket hangs off an empty one. Fit the section above it first."). A socket hanging off the core socket, or off a socket its layout doesn't have (a split half's joint), always has its parent. A body saved with an orphan gets it back as a pending item at login, as any misfit. `Blueprints.build` fits sections parents first (`BodyRules.depth`), since a saved design's map can come back in any order.
- GameTests (`BodyPresetGameTests`): `removingASectionLeavesTheOtherLimbs` now checks the hand came off with the forearm and back to the pack; `aSectionHangsOnlyOffAFittedOne` (89_140) refuses a hand on no forearm, takes it once the forearm is back, and gives back a forearm and hand saved on no upper arm; `aBlueprintFitsAnArmBeforeItsHand` (89_160) builds an arm from a design listed children first. Fault-checked, each caught: no pruning, no install refusal, no blueprint order. The other body, blueprint, Titan split and extension GameTests still pass.

## Known issues
- **The plain Mech preset's core can't run its own limbs:** its tier 2 arm comes off but won't go back on (`TIER_TOO_HIGH`); the new tests fit a Mk IV core first. The review noted the same preset's tier 2 hands on a tier 1 core.
- `Socket.required` is still read nowhere but the core socket's rule (the review's other half of this finding).

## Held bodies 3.2b: a client keeps a held body's up itself (2026-11-08)
- A client now sets each held body's exact up before each move from the fields it sees (`Holds.refreshUp`: the pulls of the hold's own ship toward its face, as the rule adds them), so a body walking round a point field turns smoothly between the server's syncs, and the client's own player, which the server tells only when its frame changes, no longer keeps the up it was first held with. Which frame holds a body stays the server's call; a client keeps the last up where none of its frame's fields reaches.
- This clears the known issue in `held-exact-up.md`. Still nothing moves a body by the exact up: the point-field sweep is next.
- GameTest: `aPointFieldKeepsItsUpExactly` also resets the pig's up to the face's axis and checks `refreshUp` brings back the rule's way to 1e-9. Fault-checked: `refreshUp` matching the wrong face (caught). The client call itself (`Holds.travel` on a client) is not seen in a client: nothing on the client reads the up yet.

## Held bodies 3.2b: a hold keeps its up exactly (2026-11-08)
- Plan step 3.2, second part: the data. `HoldRule.Pull` and `Frame` carry `exact`, the way a field pulls as a unit vector in the ship's coordinates: a plane field's face, a point field's "away from its centre"; one face's fields add their ways by strength, and a way with no length (a body at a point field's very centre) or not finite stands along the face (`HoldRule.unitOr`). `Hold.exactUp` is set when a hold is taken and every tick the rule keeps it, saved in `SavedHold` (`exact_up`, read leniently: a save from before 3.2 or an unreadable value loads the face's axis) and sent in `HeldStatePayload` after `grounded`. The server's "held in ship" debug line shows it when it differs from the face.
- Nothing moves a body by it yet: the frame's sweep, eyes, box and look still go by the face (`Hold.up`). Next: the point-field sweep with 3.1's turned boxes, the look carried with `FrameUp.carry`, then the camera's capped turn.
- Tests: `HoldRuleTest` (a point field's way exactly, two fields' ways by strength, a kept frame takes its fields' way now, no length means the face), `SavedHoldTest` (round trip to the bit, an old save and a garbled one stand along the face, no length and NaN too, made unit long), `HeldStatePayloadTest` (round trip). GameTest `aPointFieldKeepsItsUpExactly` (321_000, 230, 3_000; batch `held_rule_point`): a pig standing off the middle of a point-field generator's top is held on the UP face with its exact up within 0.001 rad of away-from-centre and more than 0.2 rad off the deck's up, and saves that up. Fault-checked, each caught: the point pull losing its way, the kept hold not updating it, the save dropping it, ways not weighted by strength, the kept frame keeping its old way, a strict codec on `exact_up`.

## Known issues
- **The client's own player hears its exact up only when its hold starts or changes face** (it moves itself, so the server syncs it rarely): its copy lags while it walks round a point field. Nothing on the client reads it yet; the next part will have the client work out its own up from the fields it sees, as it already does its pull.

## Held bodies 3.2a: the maths of an up that keeps changing (2026-11-08)
- Plan step 3.2, first part (pure maths, as 3.1 was). `space/hold/FrameUp`: `carry(oldUp, newUp, forward)` turns the way a body faces by the smallest turn that takes its old up to its new (Rodrigues), laid flat across the new up, so a body walking straight ahead round a point field's centre keeps walking straight and faces the way it began after a lap; ups half a turn apart turn about the forward itself, so a body flipped over keeps its facing. `toward(from, to, maxRadians, side)` eases the view's up onto the body's at a capped rate along the great circle. `flatten` and `angle` are the helpers.
- Nothing calls it yet: the next part of 3.2 gives a point-field hold a continuous up (`Hold.up` is a block direction today), sweeps it with 3.1's turned boxes, and carries the look with `carry`.
- Unit tests `FrameUpTest`: a lap round 20 random great circles, in 360 and in 37 uneven steps, ends within 1° of the starting facing and never strays 1° from the walk (the plan's test); a forward along the turn's axis stays put; carrying there and back returns, always flat and unit long; a flip keeps the facing; the capped turn never turns more than the cap, never away from the target, and lands in the fewest steps, half a turn included. Fault-checked, each caught: the carry turning the wrong way (the lap), a flip about any axis rather than the forward (the flip test, after it was given forwards that rule out a lucky axis), the capped turn overshooting (the cap test).

## Held bodies 1.9: a held body saves its hold and waits for its vessel (2026-11-08)
Plan step 1.9. A held body (a mob, an item, a parked shell or a player) no longer loses its frame when its chunk saves or its vessel unloads.
- `space/hold/SavedHold`: the saved form (ship, up, pull, feet, speed, standing, by the rule, fall, whether its leaving was posted) and the pure wait rule `step`. The `saved_hold` attachment (`ModAttachments.SAVED_HOLD`, not synced, not kept on death) is written by `HeldEntityMixin` at the head of `saveWithoutId`, so it goes with every chunk save and every `entity.save`.
- `Holds.init` watches Sable's sub-levels (as `Relays.init` does): a vessel removed with `REMOVED` is gone for good; `UNLOADED` is not.
- `Holds.lost`: a held body whose vessel is missing on the server keeps its hold as a saved one and stands still where it is; a vessel gone for good lets it go as before. A hold of the rule's posts `BodyHoldEvent.Leave` either way. Every place that let a body go on a null ship now calls it.
- `Holds.waitForShip`, each tick from `decide`: waits up to 30 s (600 ticks) for an unloaded vessel, and holds the body again at its saved feet as soon as the vessel is loaded, wherever it is now (posting `Enter` only if its `Leave` was posted, so the two always pair; a cancel leaves it free). A body more than 5 blocks (`MOST_MOVE`) from where it began to wait floats free. `decide` then keeps a resumed hold of the rule's 40 ticks (`Hold.fieldGrace`) with no field, for the generator to load, then lets it go the usual way, lifted clear. Letting go (even of a body only waiting), a teleport and a removed vessel forget the saved hold.
- After review (an Opus reviewer read the first version): the wait for the field at the saved feet before resuming was dropped for the grace after it (it let a body float free inside the deck, unlifted, and checked the field at the wrong place for a moved vessel); a body that drifted while waiting no longer snaps back; `release` of a waiting body forgets its wait; the fall distance saves; events pair.
- Tests: `SavedHoldTest` (codec round trip, missing fields, every branch of `step`); GameTests `aSavedHeldPigComesBackToItsPlaceOnAMovedDeck` (saved, the deck moved 6 blocks and turned 45° to 30°, loaded: held again at the same feet on the moved deck), `aSavedHeldPigWhoseShipIsGoneFloatsFree`, `aPigWhoseShipUnloadsWaitsAndOneWhoseShipIsRemovedIsLetGo` (Sable `UNLOADED` vs `REMOVED` under held pigs, one `Leave` each, then the waiting pig pushed 6 blocks stops waiting without a second `Leave`) and `aSavedPigWhoseFieldIsGoneIsKeptAWhileThenLetGo` (loaded after its generator went: held again, still held 20 ticks on, let go by 60, 0 `Enter` and 1 `Leave`); restart pair `aHeldPigOutlivesARestart` (a pig on a 180° ceiling deck stands there again after a real restart, unhurt), added to CI's restart list. `TestEventListeners.COUNT_HOLD` counts a tagged body's hold events. Fault-checked, each caught: no save in the mixin (restart test), resume at the current position instead of the saved feet (moved-deck test), `gone` always false (gone-ship test), a removed-for-good check always true (lost test), no 5-block check (lost test), no grace (grace test), a grace that never runs out (grace test), `Leave` posted again on a drop (lost test). All 42 held GameTests pass.
- Docs: `space/hold/CLAUDE.md`, `Hold`'s javadoc, the held-body notes in `docs/design/ships-and-stations.md`, `BodyHoldEvent` and `SavedHold.Step` (a fixed set) in `docs/design/extension-points.md`.

## Known issues
- **A body held again inside a block placed while it was away** (held 1.9, from review): the resume puts it at its saved feet without checking the vessel's blocks there, so a block built on that spot while the body's chunk was unloaded holds it inside the block until it walks or is let go. Rare in singleplayer; a sweep up from the feet would fix it.
- **A held player can be free on its own client at login** (held 1.9 review, older than 1.9): when the player logs in held and the vessel hasn't reached its client yet, the first sync finds no ship there and the client drops its copy, while the server still holds it; the next sync every 4 ticks puts it right once the ship arrives, but `afterServerTick` syncs others only (self false). Not seen in a test; a client test "log out held on a 45° deck, log back in" would show it.

## Compat: a body another mod carries is left alone; Hypertubes trips built in (2026-11-08)
Addon workshop Phase 5, the Void Reclaimer side. A Create: Hypertubes trip sets a body's position each tick on both sides; our thruster flight, the server's speed check and a vessel's field all fought it.
- `api/CarriedEntities`: an entity is carried while its persistent-data boolean `void_reclaimer_carried` is set, or a registered `Predicate<Entity>` says so (asked on both sides; one that throws counts as no and is logged once). New extension point, added to `docs/design/extension-points.md`; the api version stays 1 (nothing removed or changed).
- `compat/hypertube/HypertubeTrips`: the built-in test, reading Hypertubes' trip flag `hypertube_travel` by name (0.6.0's `TravelConstants.TRAVEL_TAG`); nothing of Hypertubes' is compiled against.
- `ThrusterFlight.isActive` is false for a carried player, so its client doesn't fly it and the server's speed and overlap checks (`ServerFlightHandler`, only run while it is active) clear their window instead. `Holds.eligible` is false for a carried entity, so a field doesn't take it and lets go of one it held.
- Tests: `CarriedGameTests.aCarriedBodyIsNotHeldAndAHeldOneIsLetGo` (a trip's pig, a stand-in addon's pig and one whose addon test throws, with a plain pig; then the plain pig given the flag is let go and the trip's pig, its trip over, held) and `aPlayerOnATripIsNotPulledBack` (2 blocks a tick for 25 ticks on a trip, then pulled back off it). The GameTest pack registers the stand-in tests. Fault-checked: the check out of `isActive` (player test fails), out of `eligible` (pig test fails), the built-in not registered (both fail).
- With held 1.9: a body waiting for its vessel (a saved hold) stops waiting once it is carried, since holding it still each tick would stall a trip (`Holds.waitForShip`; `aWaitingBodyThatIsCarriedStopsWaiting`, fault-checked).

## PROGRESS.md pruned (2026-11-08)
The owner's ask: prune `PROGRESS.md`, losing nothing. It went from 967 KB to 287 KB. First the 31 waiting notes were folded in. Then:
- Entries folded before 2026-11-07 moved word for word to `docs/history/progress-2026-10.md` (28-31 Oct) and `docs/history/progress-2026-11-01-to-06.md`, in their old order, Known issues included.
- 109 "Decisions pending" first committed before 2026-11-07 moved to `docs/history/decisions-accepted.md`. The owner's answer: a default logged before 11-07 and never overruled counts as accepted. Each line was dated by the first commit that added its text (`git log -S`), not by the fold that moved it.
- 196 decisions from 11-07 and 11-08 stay open, and so do the entries from 11-07 on, the "Phases" list and the closing "Known issues".
- A sorted line-by-line check showed every old line in one of the four files.
- `CLAUDE.md`'s pointer now names `docs/history/`.

## Unattended stretch 2026-11-07 23:40 to 2026-11-08 05:00 (wrap)
- Landed, in the owner's order of 03:25: the `PROGRESS.md` prune (a965562b), held 1.9 saving after the reviewer's findings (bc5c356d), the Hypertubes compat hook (46e8f3c3), then held 3.2a (f81232bc). Full CI green on 46e8f3c3. Workshop Phase 5 committed and pushed (5ac9529). `HANDOFF.md`'s "Where things stand" brought up to date.
- Slip: commit 0a368780 (held 1.9) carries a `Co-Authored-By` line naming the model, against the owner's rule; it can't be rewritten without a force push.

## Unattended stretch 2026-11-08 04:57 to 06:25 (wrap)
- Landed: held 3.2b, a hold keeps its up exactly (d432cdb4); the review's child-socket fix (bcdc75aa); a client keeps a held body's exact up itself (96751d8a). Full CI green on bcdc75aa in 950 s (the T14 was told); one code merge since.
- 3.2c, the point-field sweep along the exact up, was left for a session with time for the reviewer: it changes the sweep and the server's move check on both sides. Its design is in the held-bodies plan, under 3.2.
- Of the 2026-11-06 review's link and helper bugs, still open: helper drones serving chests on ships or in another dimension (a design call), a miner that may eat a base's rock (suspected), the death card bypassing the signal (a design call), and `Wrecks.scrap` writing the link list before the shell's chunk: a crash in between brings the shell back as a shell while the list says wrecked (no items lost; low). The last needs a restart test and a review, so it waited.

## Held bodies 3.2c, part one: the turned sweep's maths (2026-11-08)
- `space/hold/TurnedSweep`, pure and not called yet (as 3.2a's `FrameUp` landed): a held body's box turned to its exact up (`bodyBox`, `turnTo`), its move among the ship's blocks through the turned-box backend (`sweep`: the move, the speed it keeps, grounded, hit along up, hit across), `stands` (a probe along its down), `turnPush` (what it takes to turn its up where it stands) and `onAxis` (an up on its face's axis keeps `FrameSweep`, bit for bit). A body stands on what faces within 50 degrees of its up (`STEEPEST`): the face holding it is the nearest to its up, so the deck can lean 45 degrees off it and a little more inside the switching margin.
- Next, 3.2c proper with the reviewer: `Holds.sweep`, `stands`, `acceptMove` and the pull and walk splits take this path where the exact up is off the axis (notes in the plan, under 3.2c). No step-up and no sneak edge stop on it at first.
- Unit tests: `TurnedSweepTest` (7). Fault-checked, each caught: up and across swapped, the box's middle, the turn from the wrong axis, `onAxis` flipped, grounded along its down.

## Unattended stretch 2026-11-08, its last hour
- Landed after the first wrap: a unit test that a body box leaning up to 45 degrees off a level deck still stands on it (679f6401), and 3.2c's first half, the turned sweep's maths (`TurnedSweep`, e5a5c79c). Full CI green on e5a5c79c in 947 s (the T14 was told).
- 3.2c's second half, wiring `TurnedSweep` into `Holds`, waits for a session with time for the reviewer; the plan's 3.2c notes list each call site.

## Test: a leaning body stands on a level deck (2026-11-08)
- Test only, ahead of held 3.2c: `BodyBoxesTurnTest.aLeaningBodyStandsOnALevelDeck` drops a body box leaning 10, 30 and 45 degrees, about three axes, along its own down onto a floor of axis blocks, and checks `Moved.grounded` stands it along its own up within 50 degrees, the margin the point-field sweep will ask. A turned box meets axis blocks by a corner or an edge, so this pins down that those contacts still count as ground. Fault-checked: flipping the contact's way out (caught).

## Debug switches reset on server stop (approved idea i114, 2026-11-08)
- `debug sweep passes` (`ShipSweeper.passes`) and the speed-limit bench's `ShipSpeedLimit.measuring` go back to their usual values when the server stops, so a world opened next in the same game starts with the sweep and the limit as they ship. `docs/debug-commands.md` says so; i114 is struck from `docs/approved-ideas.md`.
- Unit test `DebugSwitchResetTest`; both resets fault-checked (caught).

## Docs: the Mech preset's core is a call (2026-11-08)
- Approved idea i022 (the plain Mech preset's Mk I core can't run its tier 2 limbs) matters in play, not only in tests: a built-in Mech Remote Shell unfolds as that preset (`RemoteShellItem.bodyOf` falls back to `Bodies.preset` for a built-in chassis with no basic body in its data), so a shell's arm taken off can't go back on (`TIER_TOO_HIGH`). Not changed unattended, as each fix shifts balance.

## GameTest exit limit raised to 60 s (approved idea i025, 2026-11-08)
- `tools/gametest.sh` now gives the server 60 s, not 40 s, to exit by itself after the test summary before it warns "did not exit ... CI would hang" and kills it. A clean shutdown takes about 33 s, close enough to 40 s that the warning fired on healthy runs. i025 is struck from `docs/approved-ideas.md`.

## heavy.sh says when it waits (approved idea i033, 2026-11-08)
- `tools/heavy.sh` prints "heavy.sh: waiting for another heavy job to finish" when the lock is already held, so a queued verify, landing or GameTest run is not taken for a hang. The other half of the idea, exit 134 read as a JVM crash, was already in `tools/verify.sh` ("the JVM crashed, not a test: run it again"). i033 is struck from `docs/approved-ideas.md`.
- Checked by hand while a full CI run held the lock: `timeout 3 tools/heavy.sh true` printed the line and waited.

## land.sh names a conflict first (approved idea i032, 2026-11-08)
- The message the idea named ("has no checks, but changes code") went with the GitHub path in `7ef92b93`. What was left of it: a branch that both conflicts with `main` and has not passed `tools/verify.sh` was refused as unverified (exit 3), so verifying it first only led to the conflict next. `tools/land.sh` now checks the merge before the verify gate, so a conflict is always the reason given (exit 1). i032 is struck from `docs/approved-ideas.md`.
- `tools/test_land.sh` lands an unchecked conflicting branch and expects exit 1 and the conflict message; the old order fails it (checked by hand: exit 3).

## The Solar Tracker: rotation from sunlight (approved idea i149, 2026-11-08)
- The owner's sunlight block (`docs/progression.md`, "Rotation and FE"), built with the owner's answers of 2026-11-08: 16 RPM and 128 SU, and a cheap Fabricator recipe. `solar_tracker` (`machine/SolarTrackerBlockEntity`, a Create generator like the Quantum Receiver) reads the effective sky light at the block above it once a second, as a Backup Core does. Any light turns it at `solarTrackerRpm` (16); it gives `solarTrackerStress` (128 SU, one Mechanical Press) times the light's share, with deep space's sun as full (`machine/SolarOutput`, pure). In the dark it stops. Config section `solarTracker` with the toggle `solarTracker`.
- Recipe: the Fabricator at First Dust, 3 iron ingots, 2 andesite alloy, a shaft, 10 Metallic and 20 Silicate, energy 20, 200 ticks (placeholder price).
- `tools/reachability.py` counts a tracker as rotation. `docs/reachability.md` now reaches 4 of 4 Starship items, 3 of 3 payloads and 437 Create items in today's game, with nothing added. `docs/progression.md`, the design doc, `HANDOFF.md` and the art list follow it; i149 is struck from `docs/approved-ideas.md`.
- Goggles say how much sunlight reaches it. CC: `SolarTrackerPeripheral` (`getSpeed`, `getStressCapacity`, `getSunlight`, `getOutputShare`), with rows in `docs/CC_PERIPHERALS.md`.
- Tests: `SolarOutputTest` (5); GameTests `SolarTrackerGameTests.sunlightTurnsATrackerAndDarknessStopsIt` (sunlight turns the network, the toggle stops it, a sealed stone box stops it) and `CCPeripheralGameTests.theSolarTrackerIsAPeripheral`. Five faults were caught: the network not told, light ignored, the toggle ignored, the CC stress missing its speed, and brighter light over full.
- **Placeholders:** `block/solar_tracker_side.png` and `_end.png`, tinted from the Receiver's, until the owner's `sun_track` model.
- **Known issues:** not looked at in a client; sky light on a Sable ship's plot is not checked; no Ponder scene (listed in `docs/ponder-catalog.md`). Steam, the cheaper Forge Energy block and a stronger tracker with Solar Sail are still to build. A played survival run to Starship has not been done.

## The Solar Tracker gives 256 SU (the owner's answer, 2026-11-08)
- `solarTrackerStress` defaults to 256 SU, up from 128, at the same 16 RPM. That matches a Water Wheel or a Hand Crank. Create's config says an alternator takes 64 SU per RPM (1,024 SU at 16 RPM), so it took eight trackers at 128 SU and takes four now. `docs/progression.md` and the design doc say so. The tests read the config, so none changed.

## The Solar Tracker Mk II (the owner's answer, 2026-11-08)
- `solar_tracker_mk2` (`machine/SolarTrackerMk2BlockEntity`, a subclass of the first tracker with its own numbers) turns at 32 RPM and gives up to 2,048 SU, by the same light rule: enough for one alternator at 32 RPM. Config: `solarTrackerMk2Rpm` and `solarTrackerMk2Stress`, with the `solarTracker` toggle covering both tiers.
- Fabricator: a Solar Tracker, a High-Output Solar Sail and 4 andesite alloy, with 40 Metallic, 60 Silicate and 20 Carbon (placeholder price). The sail is made from three Starship items, so the Mk II follows Starship. `docs/progression.md` counts the Solar Sail as used.
- CC: the Solar Tracker peripheral serves both tiers. Tests: `SolarTrackerGameTests.aMk2TrackerTurnsFasterWithMoreStress`, and `CCPeripheralGameTests.theSolarTrackerIsAPeripheral` now checks the Mk II too.
- Faults caught: the Mk II using the first tracker's stress, and its speed.
- **Placeholders:** `block/solar_tracker_mk2_side.png` and `_end.png`, tinted from the Receiver's. No Ponder scene (listed in `docs/ponder-catalog.md`). Not looked at in a client.

## The Steam Turbine (the owner's answers, 2026-11-08)
- Our own steam block, `steam_turbine` (`machine/SteamTurbineBlockEntity`, `SteamTurbineBlock`). It melts ice items into a 16,000 mB tank and burns Carbon Flakes (`#void_reclaimer:heater_fuel`). While it boils it turns at 64 RPM with 4,096 SU. `machine/SteamRules` is the pure tick: ice melts only when it fits, fuel is lit only when there is water, and a dry tank keeps its fuel. Config section `steamTurbine` (speed, stress, tank, water per tick, fuel ticks) with the toggle `steamTurbine`.
- **New extension point:** the data map `void_reclaimer:steam_water` (item to mB). Built in: Raw Ice Shards 250, Ice 1,000, Packed Ice 9,000, Snow Block 500, Snowball 125. The GameTest pack adds Prismarine Crystals at 777 for `aDatapackAddsIceToTheTurbine`. Listed in `docs/design/extension-points.md`.
- Funnels and hoppers can only put things in; a hand inserts what it holds. It drops its items when broken and is in `StationGameTests.HOLDERS`.
- Fabricator: 4 copper sheets, a Heater, 2 andesite alloy and a shaft, with 20 Metallic and 10 each of Silicate, Ice and Carbon (placeholder price). Copper sheets need a press, so it follows the first trackers. `tools/reachability.py` counts it as rotation too.
- CC: `SteamTurbinePeripheral` (`isRunning`, `getSpeed`, `getStressCapacity`, `getWater`, `getWaterCapacity`, `getIce`, `getFuel`, `getBurnTicks`).
- Tests: `SteamRulesTest` (6) and `SteamTurbineGameTests` (3). `aTurbineWithoutFuelOrWaterStandsStill` covers no fuel and no water, `iceAndFuelTurnATurbine` covers the slots, insert-only and the toggle, and the third is the datapack test. Also `CCPeripheralGameTests.theSteamTurbineIsAPeripheral` and the holders test. Eight faults were caught: the network not told, the ice slot taking anything, the data map ignored, a hopper taking items out, the toggle ignored, fuel lit with no water (GameTest and unit test), and CC `getWater`.
- **Placeholders:** `block/steam_turbine_side.png` and `_end.png`, tinted from the Receiver's. No model, smoke or sound; no Ponder scene (listed). Not looked at in a client.

## The Solar Panel: Forge Energy from sunlight (the owner's answers, 2026-11-08)
- The cheaper sunlight block from the art notes, which makes only Forge Energy. `solar_panel` (`machine/SolarPanelBlock`, half a block high; `SolarPanelBlockEntity`) reads the sky light above it once a second, as the trackers do, and makes 10 FE a tick in deep space's sun, less in dimmer light (`machine/SolarPanelRules`, pure), into a 4,000 FE buffer. Config section `solarPanel` (`solarPanelFePerTick`, `solarPanelBuffer`) with the toggle `solarPanel`.
- It pushes into every touching block that takes Forge Energy, and cables can pull from it. **The owner's idea:** touching panels share, half the difference each tick as touching ship lights do (`LightPower.share`), so a layer of panels is one source.
- Fabricator at First Dust: 2 iron ingots, a redstone, 4 Metallic and 16 Silicate (placeholder price). `tools/reachability.py` counts it as Forge Energy for a Heater's superheat.
- CC: `SolarPanelPeripheral` (`getGeneration`, `getEnergy`, `getEnergyCapacity`, `getSunlight`, `getOutputShare`).
- Tests: `SolarPanelRulesTest` (3). `SolarPanelGameTests` (3): a lone panel fills, one beside a Charging Pad hands everything over, the toggle; a row of four feeds a pad as one; dark makes nothing. Also `CCPeripheralGameTests.theSolarPanelIsAPeripheral`. Seven faults were caught: no push, light ignored, a panel taking energy in, the toggle, CC `getEnergy`, the buffer cap, and no sharing. A first version skipped pushing into other panels; the fault check showed that did nothing, as a panel takes no energy in, so it went.
- **Placeholders:** `block/solar_panel_top.png`, `_side.png` and `_bottom.png`, drawn by script. No Ponder scene (listed). Not looked at in a client; sky light on a ship's plot is not checked.

## Sunlight aboard Sable ships (the owner's answers, 2026-11-08)
- **Tested:** `StationGameTests.sunlightReachesPanelsAndTrackersAboardAStation` (aero) puts a Solar Panel, a Charging Pad and a Solar Tracker on a station and assembles it. In the ship's plot, sky light reads 10, the same as on the deck before lifting. The panel fills and fed the pad 440 FE in 45 ticks, and the tracker turns.
- **The panel follows the ship's real facing:** the plot's light knows nothing of how the ship is turned, so a panel aboard a ship also makes energy by how much its top faces world up. That is the ship's rotation applied to up (`Ships.orientation`), its height part (`SolarPanelRules.facing`): level full, 60 degrees half, on its side or upside down nothing. Off a ship the facing is always 1. The owner chose world up over the real sun, which sits near deep space's western horizon at its fixed time. Goggles show "Facing the sky" when it is under full, and CC has `getFacing()`.
- **Trackers ignore the turn** (the owner's answer): a tracker tracks the sun, so only open sky matters.
- The test turns the ship 60, 90 and 180 degrees and checks the panel's facing and output and that the tracker turns. Faults caught: the facing ignored (GameTest) and an upside-down panel counted as facing the sky (`SolarPanelRulesTest.aTurnedPanelMakesLess`).
- **Known issue:** a panel or tracker in the world under a ship's hull still reads full sky light, as the ship's blocks are in its plot. `Ships.hullOverhead` could tell; not built.

## A ship overhead shades panels and trackers (the owner's answer, 2026-11-08: "fix it")
- A ship's blocks sit in its plot, so the world's sky light under a hull stays open (the test logs 10 there). `machine/Sunlight.at(level, pos)` gives the sky light, or 0 when `Ships.hullOverhead` finds a ship's solid hull straight above a block in the world. The Solar Panel and both Solar Trackers read their light through it. `Ships.hullOverhead` got a block form with no entity (`CollisionContext.empty()`).
- Test: `StationGameTests.aShipOverheadShadesPanelsAndTrackers` (aero). A 5 x 5 stone ship is assembled six blocks over a panel and a tracker, and both stop; moved 40 blocks off, both work again. Fault caught: no hull check.
- **Known issue:** the ray stops at the first block, so a world block between the two (a glass roof, say) hides a hull above it. The body's own charging has the same rule.
- **The Backup Core too** (the owner's yes, 2026-11-08): its sunlight charging and its screen's "no sun" line read through `Sunlight.at`, so a core under a ship's hull stops charging. The shade test puts a core under the roof too: it charged nothing there and charged again once the ship moved off. Fault caught: the core on the old light.

## Black hole spike (b): the Interstellar look (the owner's order, 2026-11-08)
- `client/render/BlackHoleLook` draws a preview black hole on the client only, placed by `/vrphoto blackhole here <radius>` and cleared by `blackhole clear` (listed in `docs/debug-commands.md`). It uses plain quads in a level-render event, with no shaders (Iris is unsupported) and no chunk-render mixins (Sodium).
- **The shape:** a black shadow; a flat accretion disk reaching close to the shadow, its near half crossing in front and its far half hidden behind; the bent image of the far side as smooth arcs over and under the shadow; a thin bright ring at the shadow's edge; streaks swirling inward; and the side turning toward the viewer brighter. Far off it is drawn nearer at the same size on screen, as wreck beacons are.
- **Found:** vanilla's additive `lightning` type drew nothing in this event, so the glow uses our own additive type built from vanilla's states (`Glow`). Normal alpha blending let the dim near half darken the arcs behind it.
- **Checked in the client** (shots in `docs/images/black-hole-spike-level.png` and `-above.png`), from just above the disk's plane and from about 35 degrees above. Still to tune for the real render: the near half over the shadow is faint. Recorded in `docs/design/plans.md`.

## Black hole spike (a): a Sable ship holds an orbit (the owner's order, 2026-11-08)
- `BlackHoleSpikeGameTests.blackHoleOrbitBench` (aero, a bench: it runs only when named, never in CI). A 3 x 3 iron ship starts 40 blocks from a point with a circular orbit's speed (25 b/s, a lap in about 10 s). Each tick it gains an inverse-square pull toward the point through `RigidBodyHandle.addLinearAndAngularVelocity`, with dust drag off for the run.
- **Result:** the radius ran 39.39 to 40.65 blocks, the same on every one of four laps, with no drift out of the plane. Sable plus a per-tick pull holds an orbit, so the real pull can be a ship-layer step with no orbit assist. Recorded in `docs/design/plans.md`; listed in `docs/debug-commands.md`.
- **Fault check:** with the pull removed the bench fails. The ship flew out of the forced chunks and was unloaded within 56 ticks, which shows an orbiting station needs its chunks kept loaded.

## A test black hole that pulls vessels (the owner's ask, 2026-11-08)
- The first of two PRs for the owner's orbit scene; the scene itself, with three decks and an orbit readout, is the next. The real pull is black hole Phase 2, after Station Anchor A2 (`docs/design/plans.md`).
- **`debug/DebugAttractor`:** one point per level (a level attachment, `debug_attractor`, saved with the level until cleared) that pulls every vessel within its reach toward it, as a step of the ship layer after dust clouds' drag (`ship/motion/CLAUDE.md`). Vessels only: no bodies, no edge, no danger. `launch(ship, velocity)` sends a new vessel off once Sable has made its body.
- **`space/OrbitMath`** (pure): the owner's numbers, GM = 12 x (3 r) squared for edge radius r, no pull beyond 20 r, and a circular orbit's speed. Edge 8: GM 6,912, a circle 60 out goes 10.73 b/s, about 35 s a lap.
- **Clients** are told by `DebugAttractorPayload` on a change, on login and on a change of dimension, and draw it with `client/render/BlackHoleLook` (the spike's Interstellar look, its shadow the edge radius). Forgotten on logout.
- **Commands:** `debug attractor here <edge>`, `debug attractor clear`, `debug attractor` (`docs/debug-commands.md`).
- **Tests:** `OrbitMathTest` (4); `DebugAttractorGameTests.aShipLaunchedRoundTheTestBlackHoleKeepsItsOrbit` (aero): a 3 x 3 vessel launched 60 blocks out at the circular speed keeps its radius within 5 blocks for 200 ticks (measured 59.87 to 59.99) and goes at least 80% of the way round a circle would (1.79 radians). Faults caught: no pull step (it never leaves, 0 radians round); the launch without the pull (it flies off and unloads).
- **Known issue:** a level has one attractor, so a GameTest that sets one must stay more than its reach (160 blocks for edge 8) from every other test; this one uses 360,000 and up and clears it at the end.

## The orbit scene and its readout (the owner's ask, 2026-11-08)
- The second of two PRs for the owner's orbit scene, after `debug-attractor`. The owner's answers of 2026-11-08: three decks, not one; a seat on each; an unloaded deck freezes where it is (catching up is a Phase 5 question, in `docs/design/plans.md`); a readout in this PR.
- **`/void_reclaimer scene orbit` (`debug/OrbitScene`, `TestScenes.Scene.ORBIT`):** a test black hole of edge 8 at the scene's centre, and three 5 x 5 iron decks with a Helm each, named `Orbit Test 30`, `60` and `120`, launched on circles of those radii a third of a lap apart (laps of about 12, 35 and 99 s). The view is 90 blocks above and 40 back, so no deck is more than 160 blocks off across the ground and all stay loaded. Building again takes away the loaded decks and starts over; an unloaded one from before stays where it was.
- **`debug orbit` (`debug/OrbitReadout`):** each loaded vessel in the black hole's reach: distance, speed, a circle's speed there, its lap (vis-viva, `OrbitMath.semiMajorAxis` and `lapSeconds`) or "not bound", and the speed it would come back with (`ShipResume.remembered`, a read of `ShipSpeeds`).
- **Tests:** `OrbitMathTest` (7, three new); `DebugAttractorGameTests.theOrbitSceneSendsThreeDecksRoundTheTestBlackHole` (aero): built twice, three decks, each with a Helm, each within 10% of its radius for 200 ticks and at least 80% of the way round a circle would go, and the readout shows each as bound. Each attractor test runs in a batch of its own, since a level has one attractor.
- Faults caught: building again without taking the old decks away (6 decks, not 3); decks never launched (they fall in).
- **Known issue:** the test pull has no edge, so a vessel that falls almost straight in is flung out past the centre (the pull grows without limit there). The real black hole's edge (Phase 2) ends that; for the scene, keep the decks on their circles.

## A ship that comes back moves as it went (the owner's ask, 2026-11-08)
- Sable freezes a ship whose chunks unload and wakes it where it was when they load again, or when the world opens, but with 90% of its speed: 12 to 10.8 b/s after a chunk reload, 3 to 2.7 after a restart. An orbiting station sank each time.
- **The fix:** `ship/motion/ShipResume` adds steps to the ship layer. Before each physics step, ahead of the sweep, a ship that was away gets back the speeds (linear and spin, world axes) it ended its last step with, if it came back within half a block of where they were taken. Last in each step, every ship's speeds are remembered. `ShipSpeeds` is the pure part: by ship id, keeping the 4,096 ships seen most recently. The records are saved data (`void_reclaimer_ship_speeds`), written when the level saves, so they match the pose Sable saves; after a load every remembered ship counts as having come back. Config `ships.resumeSpeeds` (on). New extension point: `ShipResumeEvent` (cancellable; an addon may change the speeds). `ship/motion/CLAUDE.md` and `docs/design/ships-and-stations.md` give the new order.
- **Tests:**
  - `ShipSpeedsTest` (10).
  - `ShipResumeGameTests.aShipThatFliesOutOfItsChunksComesBackAtFullSpeed` (aero, CI): a drifting, spinning ship leaves its only loaded chunks and comes back with its speed and spin. Fault caught: 10.8 instead of 12 without the restore.
  - `ShipResumeGameTests.anAddonChangesTheSpeedsAShipComesBackWith` (aero, CI): a test listener halves the speeds through `ShipResumeEvent`. Fault caught (`tools/fault.py`): 12 instead of 6 when the event's answer is ignored.
  - Restart pair `aDriftingShipKeepsItsSpeed` (aero): a step in `.github/workflows/build.yml`. Fault caught by hand: 2.7 instead of 3. Re-run after the review fixes: back at (3, 0, 1).
  - `tools/ci-local.sh` now reads every `tools/restart-test.sh aero` step from the workflow rather than naming one.
  - `blackHoleUnloadedChunksBench` now asserts the orbit goes on: back at 24.59 b/s against 24.65, its radius 40.7 to 41.6 after.
- **Known issue:** a test reads a ship's speed in the server tick it is found, and the restore happens in the physics step after, so read a few ticks later.
- **Reviewed** by the reviewer agent. Fixed from it:
  - The restore ran after the step, on top of the sweep's give-back, so a fast ship coming back just short of a rock could leave at up to twice its speed. It now runs before the sweep.
  - After a hard crash Sable may wake a ship at an older place than its remembered speeds, which would throw an orbit off. Speeds now carry their place and are given only there.
  - A ship is never given its speeds twice in a step.
  - The data is written only when it holds any.
  - An addon event, `ShipResumeEvent`.
  - Test tidying: drag set back to the value found, the ship removed on failure.
- **Left as ideas, from the review:** use Sable's removal reasons to drop dead ships and to know a ship has come back; a debug readout of a ship's remembered speeds; a crash test for an orbit.

## Black hole spikes: ellipses and chunk loading (the owner's ask, 2026-11-08)
- `BlackHoleSpikeGameTests` now flies four aero benches (each runs only when named), sharing one flight helper. The new three:
  - `blackHoleEllipseBench`: started at 30 blocks with the speed for an ellipse out to 60, the closest and farthest passes measured 29.97 and 60.16, the same every lap.
  - `blackHoleFollowedChunksBench`: a 3 x 3 window of forced chunks moved with the ship kept the orbit identical to a fully loaded one.
  - `blackHoleUnloadedChunksBench`: with only the start loaded, the ship is unloaded as it leaves (tick 39). Loading its chunks again two seconds later brings it back at exactly that spot, heading the same way within about 2 degrees but with about 90% of its speed (24.65 to 22.17 b/s; 25.4 to 23.1 with `--chunk-saves`), so its orbit sinks. It uses a new spot each run, because an earlier run's lost ship is still there.
- **Recorded:** the owner's starting numbers for black hole sizes, bands and orbits, and these results, in `docs/design/plans.md`. Phase 5 must keep an orbiting ship's velocity across an unload. The benches are listed in `docs/debug-commands.md`. The gametest skill now says lost ships come back.

## Camera: hold Free Look to look around without turning the body (2026-11-09)
- **Why:** step 2 of the Space Engineers handling the owner approved on 2026-11-09 (hold Left Alt). With the mouse now turning a big body itself, looking around needs its own key. The Helm already had one.
- **Built:** `ModKeyMappings.FLY_FREE_LOOK` (Left Alt, the body's key context, so it and the Helm's Free Look share the key without clashing; in the Codex's Flight controls). While it is held the mouse swings the orbit camera's angles, in first person too, and the body does not turn; letting go eases the view back as the orbit camera does (`OrbitState.swings`, `OrbitCamera`). The O toggle is unchanged: third person only. The scroll wheel zooms only in third person.
- **Tests:** `OrbitStateTest.freeLookSwingsTheCameraInFirstPersonToo` (fast); fault check: `swings` without the key, caught.
- **Known issues:** not yet tried in the game. The free look turns about the world's up, so with a rolled view it swings at an angle to the screen. It works on foot and on a deck too, not only on thrusters, which may want narrowing.
- **Checklist in the game:** in first person on thrusters hold Left Alt and move the mouse: the view looks around, the body and its thrust keep their heading, and the view eases back on release. The same in third person, where the camera swings round the body and the wheel zooms. At a Helm, Left Alt still frees the view from steering. The O toggle works as before.

## Flight roll: the body's model rolls with it (2026-11-09)
- **Why:** the owner found that Q/E roll in flight only rolls the camera, so in third person the camera rolled round an upright model.
- **Built (the owner's answer of 2026-11-09: model and hit boxes, this PR the model):** `BodyLook.turn(yaw, pitch, roll, rigYaw)` rolls the model about its look, positive to the right as a flight roll is, and `BodyRenderer` draws the local player's body with its flight roll (`ClientFlightRoll.roll`) when it pitches with the view (a Drone, Ship, Shuttle or Titan; the upright Mech doesn't pitch, so it doesn't roll either). Off thrusters the model eases upright from what was drawn last at the camera's rate (`RollSettle.ease`) rather than snapping.
- **Tests:** `BodyLookTurnTest.aRolledModelStandsAlongItsFlightAxes` (200 random turns: the model's nose and up are `FlightAttitude.basis()`'s forward and up; fault caught). In the client, a Drone in third person rolled 45° with E: the world tilts on screen and the Drone stays square in it.
- **Known:** a big body's model rolls about its heading, which trails the view as its weight lets it, while its roll follows the view at once. A big body's hit boxes don't roll yet (next PR: the roll goes to the server). Bodies other than the local player's (none in singleplayer) never roll.

## Plan: more of the CC: Tweaked track (owner, 2026-11-08; docs only)
- **The owner approved eight more CC ideas and made scripting a main pillar:** "I want to implement cc and scripting as much as possible". They are items 10 to 18 in `docs/design/ships-and-stations.md`, "CC: Tweaked track": a vessel sensor, old scripts found in wrecks, a survey scanner, programs shipped with the mod, orbit telemetry, a railgun cargo network, scripted shells, a CC showcase exhibit and Create Display Link sources.
- **The owner's favourite is old scripts in wrecks:** "I really like your idea of finding old scripts that function well". Working programs written by the earlier AIs, with the lore in their comments, tiered by wreck, and each tested so it keeps working.

## Plan: the CC: Tweaked track and CC ship control (owner, 2026-11-08; docs only)
- The owner approved all eight CC ideas and CC control of ships at our Helm, alongside Create: Avionics. Saved in `docs/design/ships-and-stations.md` ("CC: Tweaked track"), with a pointer in `docs/design/plans.md`.
- The order: events; Helm control (with the reviewer); turtle upgrades (drill first); the Relay modem; data cores as disks; storage CC can see; the sky sensor block; drone jobs; a cortex-module spike.
- **Helm answers:**
  - raw input and autopilot commands, both;
  - a seated player wins, with a pilot-override event;
  - the computer must be wired in on the vessel;
  - remote ships go through a computer on board, over the Relay modem.
- **The owner's word:** "do not start on code". Nothing is built.

## Flight: the mouse turns a big body itself (2026-11-09)
- **Why:** the owner's answers of 2026-11-09: big bodies act just like ships, Space Engineers style; yes to the mouse turning the craft, for bodies, shells and vessels; and the recommendations stand (movement past the body's rate is dropped; today's way stays as an option). Step 1 of three: free look on a held key (Left Alt) is next, the Helm's dampener relative to a nearby vessel comes after held bodies 3.2d.
- **Built:** client config `camera.craftMouseTurn` (on). In a Shuttle, Frigate or Titan on thrusters the mouse turns the view at the body's turn rate at most, measured in real time between mouse turns, and drops the rest (`body/CraftTurn`, `ClientFlightRoll.craftScale`). The heading follows such a view with no easing (`ModAttachments.DIRECT_TURN`, transient and client only; `BodyTurning.turn`), so the view is fixed to the body. A body a block or a ship holds back stops its view three ticks of turn ahead. The Drone and the Mech are unchanged, and a linked shell is the player's body, so it follows the same rule. The server is unchanged: it already hears the heading from the flying client and holds it to the turn rate.
- **Tests:** `CraftTurnTest` (fast): the rate for the time passed, nothing saved up, a sweep cut along its own direction, the lead rule. GameTest `TestScenesGameTests.aBigBodyTheMouseTurnsKeepsToItsView` (X 330,400): a Titan whose view turns at 0.9 of its rate stays on it (0.0000 degrees behind) and, eased, trails by 3.8. Fault checks, each caught: the eased step in place of the direct one; no cut; a saved-up turn; the lead rule without "may turn back".
- **Known issues:** not yet flown in the game: the feel of the mouse in a Shuttle and a Titan, and the third-person view, are for the owner's check. The roll keys still add to the mouse's turn, so rolling and turning together can reach the three-tick lead, where the mouse waits for the body.
- **Checklist in the game:** fly a Titan and sweep the mouse: the view turns slowly and stops when the mouse does, the body never trails it. Fly a Shuttle: quick but capped. Turn a Titan's nose into an asteroid: the view stops with it and turns back freely. Set `craftMouseTurn` off: the view is free again and the body follows. Fly a Drone: unchanged.

## Debug tools: `debug charge` (2026-11-09)
- **Why:** the owner asked for it after the landing-slide hunt: charging the tour's gravity deck in the headless client meant placing a Creative Energy block on a ship's generator by hand, which a flying Mech's right-click wouldn't do.
- **Built:** `/void_reclaimer debug charge [radius]` (8 by default, up to 64) fills the Forge Energy of every block that keeps some within the radius of you, in the world and aboard the ships near you (their blocks are in their plots, so each is measured where it really is), and lists what it charged (`debug/DebugCharge`). Listed in `docs/debug-commands.md`.
- **Tests:** `DebugReadoutGameTests.debugChargeFillsTheBlocksNearInTheWorldAndAboard` (X 324,600: a generator in the world and one aboard a deck are filled and the deck's is said to be aboard; one 20 blocks off is left; fault caught: without the ships, the one aboard stays empty).

## Debug: who waits for a ship, and what carries a body (2026-11-10)
- **Why:** two ideas the owner ticked on "Stretch Calls 11-10" (the third, the exact up and lean, `debug held` already said): a body that will not stand on a deck, or hangs still in space, should be explained by one command.
- **Built:** `debug held waiting` lists every body in the dimension waiting for a ship that isn't loaded: where it is, the ship, the face, ticks waited and ticks until it gives up (`SavedHold.WAIT_UNLOADED`). `debug held forget <targets>` ends a wait now: the saved hold is forgotten, a hold of the rule's own posts its `Leave` as when a wait runs out, and the body floats free. `debug held <targets>` adds the wait's length to its "saved hold waits" line and, for a body another mod carries, "carried by" the flag or the registered test's id. For that, `api.CarriedEntities.carriedBy(entity)` (new, public: what says a body is carried, or null); `isCarried` now asks it. `Holds.waiting(level)`, `Holds.forgetWait(entity)`, `HoldReadout.waiting(level)`.
- **Tests:** GameTest `DebugReadoutGameTests.debugHeldListsTheWaitingAndNamesWhatCarries` (a pig with a saved hold for a ship that isn't there: listed after 10 ticks with "waited 10 ticks, gives up in 590"; its own readout says the same; forgotten once and not twice, its saved hold gone and the list empty; with the carried flag its readout names the flag). Fault checks, each "Caught: 1 failed": the list always saying 0 ticks; forget forgetting nothing; the carried text turned round. `tools/gametest.sh main debugHeld,Carried`: all 7 passed.
- **Known issues:** the list is the server's and covers the dimension the command is run in. A body with a saved hold that has not ticked since it loaded is not in it yet.

## Debug tools: `debug held` (2026-11-09)
- **Why:** the owner asked for it after the landing-slide hunt, which needed two temporary traces in the code to read a hold.
- **Built:** `/void_reclaimer debug held [targets]` (you by default) says what the server has of each one's hold: the ship and face holding it and by what, its pull, its exact up and how far it leans off the face, its feet, speed and fall in the ship's coordinates, whether it stands and on what face it is pressed, the up its box is still turning from, and its look; or that it isn't held, or that its saved hold waits for its ship (`space/hold/HoldReadout`). Listed in `docs/debug-commands.md`.
- **Tests:** `DebugReadoutGameTests.debugHeldReadsAHold` (X 324,800; fault caught).
- **Known:** the server's copy only; a client's own copy (what it flies by) isn't shown.

## A rare failure of removingTheShipUnseatsThePilotInTheWorld (2026-11-08)
- **Known issue:** once, in the full Aeronautics suite of a local `tools/verify.sh` (not CI), the test's ship outlived `sable remove @e[name=vr_test_92000,limit=1]`, so the pilot stayed seated. Alone it passed three runs of three. A suspect, not confirmed: two ships with the test's name (one from an earlier run: local runs keep Sable's `sublevels` storage, which `tools/gametest.sh` doesn't clear, though the store was empty when checked), and `limit=1` removing the other.
- **Diagnostics added:** the failure now says how many ships had the test's name before the removal and what `sable remove` answered. If it happens again, that names the cause; a fix goes in then.

## Fix: the rare failure of removingTheShipUnseatsThePilotInTheWorld (2026-11-09)
- **Cause:** `tooMuchDrillingBreaksOffAPieceThatDrifts` used the same spot, (92,000, 200, 3,000), so its broken-off piece was named `vr_test_92000` too, and it never removed the piece. Its batch (`fracture`) runs before `defaultBatch`, so in a full aero run two live ships had the name when the Helm test removed its ship with `sable remove @e[name=vr_test_92000,limit=1]`, and the removal could take the piece. The failure of 2026-11-08 showed just that: after the removal a ship named `vr_test_92000` still sat at the test's spot with the pilot's Helm on it. Alone the Helm test passed because the drilling test didn't run. Sable's stored ships held nothing near 92,000, so ships from earlier runs were not it.
- **Fixed:** the drilling test has its own X (91,500) and removes its piece. `AeronauticsGameTests.nameShip` now fails with the cause when another live ship already has the name, so a shared X shows at once and not one run in many. Two other pairs of tests share an X (96,000 and 117,800) but run in different batches and remove their ships, so they never meet; the check would catch them if they did. The `gametest` skill says so under "Coordinates".
- Closes the known issue in "A rare failure of removingTheShipUnseatsThePilotInTheWorld (2026-11-08)".

## Flight roll: the mouse turns freely, Space Engineers' way (2026-11-09)
- **Why:** the owner found Q/E roll in flight "throws off the direction of the mouse controls". The level turn (`FlightAttitude.turnLevel`, the default taken at step 2.10) turns the mouse's movement by the roll but yaws about the world's up: looking well up or down the view drifts off the way the mouse goes (about 26° at 70° down and 45° of roll, a third of the speed one way) and stops at straight up and down.
- **Built:** the owner's answer of 2026-11-09 (it answers the pending "Roll in flight (2.10): which mouse turn?"): in flight the mouse turns the body about its own axes (`FlightAttitude.turn`, through the new `mouseTurn`), rolled or not, so the view always goes the way the mouse does on the screen and loops over the top. `ClientFlightRoll.turn` moves the last tick's roll with a turn that rolls the view, as it does the yaw and pitch, so a loop doesn't spin the camera between ticks. Client config `camera.freeFlightTurn` (on; "Free mouse turn in flight") turns it back to the level turn.
- **Tests:** `FlightAttitudeTest.pitchedAndRolledOnlyTheFreeTurnGoesTheWayTheMouseDoes`. In the client (a Drone, 70° down, E held half a second): a real mouse move of 10° to the right went from facing 30.0/70.0 to 54.8/75.0, which only the free turn gives for that roll; 30° more down looped over straight down to −86.3/73.2.
- **Known:** turning while looking up or down rolls the view (as in Space Engineers), and letting go of thrusters then eases that roll away. The body model doesn't roll yet (next PR), nor do a big body's hit boxes (the one after: the roll goes to the server).

## Test tools: a run starts with no ships from the last one (2026-11-09)
- **Why:** `ShipCorrectorGameTests.aShipFarOutStillStopsAtAWall` failed in a verify and then alone, three runs in a row, its ship stopping 3.5 blocks short of its wall, and passed once `run/world` was deleted. Sable keeps ships beside the chunks (`sublevels/`), a ship test that fails never reaches the line that removes its ship, and `tools/gametest.sh` cleared entities, forced chunks and saved attachments at the start of a run but not ships. The owner said yes to the fix (2026-11-09).
- **Built:** `tools/gametest.sh` also deletes each level's `sublevels/` and what Sable, Aeronautics and the ship layer note about ships in its data (`sable_sub_level_*.dat`, `void_reclaimer_ship_speeds.dat`, `aeronautics_unloaded_balloons.dat`). Not for a restart test's second half (`VR_KEEP_WORLD`), as before.
- **Tests:** both suites pass with the cleanup (main 1041, aero 115): no test relied on a ship from an earlier run.
- **Known issues:** the failure was not reproduced. The wall test, made to fail so that it left its deck (alone, and with its whole class so later batches unloaded the deck), passed on the kept world both times. So a left ship is the likely cause, not a proven one: if the wall test stops short again on a world this script cleaned, look elsewhere, and save `run/world` first.
- **Full CI:** green on 787350f7 in 1026 s (2026-11-09, on the Omen); the count starts again.

## HUD: the goggles readout gives way at the Helm (2026-11-10)
- **Why:** the owner's tick on "Stretch Calls 11-10". Looking at an RCS Thruster from the chair, Create's goggles panel ("Firing at 24% throttle / Energy") drew over the pilot's speed and exit rows.
- **Built:** `client/hud/HiddenLayers` cancels Create's layer `create:goggle_info` while the player sits at a Helm (`hiddenAtTheHelm`), whatever `hud.hiddenLayers` says. Hidden, not moved: the panel is Create's and sits by the crosshair. On foot nothing changes.
- **Tests:** unit, `HiddenLayersTest.theGogglesReadoutGivesWayOnlyWhileAtTheHelm`. Seen in the headless client (`build/client-shots/goggles-seated-before.png`, `-after.png`): seated at the scene ship's Helm with goggles on and an RCS Thruster under the crosshair, the panel lay over the Mechanical Drill, exit and speed rows with the rule switched off (hot-swapped) and is gone with it on; 8,673 pixels differ, all in the panel's place. Jade's panel at the top of the screen still names the block and its energy.
- **Known issues:** a pilot can no longer read a block through goggles from the chair (a thruster's throttle, a tank); the pilot HUD carries speed, fuel and power. No config switch.

## "GRAV 0.2 g": the gravity felt, on the HUD (held bodies 3.4, part three, 2026-11-10)
- **Why:** the owner's answer of 2026-11-10: a HUD line when inside a natural field. It is how a pilot learns why a rock draws the body in and where that ends.
- **Built:** `client/hud/GravityHudLine`, a piece in the stack right of the hotbar, above the flight readout and below the tether: "GRAV 0.2 g" (`hud.void_reclaimer.gravity`) while the pull at the body's middle (`ZeroGravity.pullOn`) is 0.005 g or more, in deep space, flying or walking. `GravityField.shown` (pure) writes the share to two places with no trailing zeros.
- **Shown for every field, a generator's too** (see Decisions pending).
- **Tests:** unit, `GravityFieldTest.aPullIsShownAsAShareOfNormalGravityAndNotAtAllWhenTooWeak`; fault check: a zero pull shown as "0" instead of nothing, "Caught: 1 failed". No GameTest: the line is client-only.
- **Seen in the headless client (2026-11-10):** standing a Drone on the large metallic rock at -47886 510 -47464, the stack reads "GRAV 0.2 g" over "0.0 b/s" over the dampener line.
- **Known issues:** at a GUI 320 wide the line "GRAV 0.25 g" is about as wide as the 62 px of room and may wrap onto two rows; it has no short form. On a rock with the dampener off the line below it reads "FALLING: DAMPENER OFF" even while the body rests on the ground (as in any generator's field before this).

## Gravity fields listed by place (held bodies 3.4, part one, 2026-11-10)
- **Why:** plan step 3.4. Every body in deep space asked every field in the level for its pull each tick. That is fine for a few generators and not for what comes next: natural fields on big asteroids (the owner's answers of 2026-11-10 on the "Stretch Calls 11-10" page).
- **Built:** `space/FieldIndex` cuts space into 64-block cubes and lists each field in every cube its sphere's box touches (27 at most for the widest generator). `GravityFields.at(level, at)` gives the fields whose sphere holds a point, in the same order as `fields(level)`; `GravityFields.pull` and the hold rule (`Holds.decide`, `refreshUp`, `wouldHoldWalking`) ask it. The index is rebuilt with the fields, once a tick per level. Nothing a player sees changes: a field outside its sphere pulled nothing before.
- **Tests:** `FieldIndexTest` (300 random fields against 5,000 points: the same fields in the same order as reading them all; a field found right up to its edge across cubes, at negative coordinates and 30 million blocks out; a field with no reach left out). Fault check: listing a field only in its lowest cube along x, "Caught: 2 failed". `tools/gametest.sh main Gravity,Held` passes unchanged.
- **Known issues:** none. `fields(level)` still builds every field each tick; only the asking is by place.
- **Next:** part two, natural fields from big asteroids, sent to clients (the client has no world seed); then their weakening as a rock is mined, and the HUD line.

## Big asteroids pull: natural gravity (held bodies 3.4, part two, 2026-11-10)
- **Why:** the owner's answers of 2026-11-10 ("Stretch Calls 11-10"): only big rocks (about 500 blocks and up, ice and rock alike), the same pull as a generator (flyers too) but weak, no power.
- **Built:** `space/NaturalGravity` (pure): a rock's blocks from its shape (`4/3 π rx ry rz`), its field (point mode, in the world's frame, radius `maxExtent × reach` capped at 384), and the search of a point's cell and the cells a field could reach it from. `space/NaturalFields`: per level, on both sides, a cache of each cell's fields, made anew when the seed, the spawn or a rule changes. `GravityFields.at` gives the generators' fields, then the natural ones, so `pull`, `ZeroGravity`, flight's weight and the hold rule all feel them with no change of their own. `ZeroGravity.update` lost its "no generators, no pull" shortcut.
- **How a client knows:** a new synced level attachment `asteroid_seed` (the world seed, not saved, set on load where deep space has `AsteroidChunkGenerator`), as the dust field's seed is told. No payload of fields: both sides work them out from the same function.
- **Config** (`shipBlocks`): `naturalGravityMinBlocks` 500, `naturalGravityStrength` 0.2 (0 turns it off), `naturalGravityReach` 1.5.
- **Debug:** the photo-mode client lines list each natural field that reaches the player ("Client: natural field at ..., radius, g"): missing there, the client was not told the seed.
- **GameTest server:** natural gravity is paused there (`NaturalFields.pause`, set in `TestEventListeners`) and runs only inside `NaturalGravityGameTests`, in its own batch. A fresh test world's rocks are anywhere, and many tests at fixed places measure exact pulls or expect to drift.
- **Tests:** unit, `NaturalGravityTest` (only a rock of enough blocks pulls, counted by blocks and not length, ice too; the pull toward the middle at a fifth of normal out to the reach and nothing past it; the cap and the off switch; every field of a real seed's rocks found from 20 points inside it and from none just outside, some across a cell wall). GameTest `NaturalGravityGameTests.aBigAsteroidPullsAndASmallOneDoesNot` (the level carries the seed; a large rock of the real world pulls down above it, sideways beside it, nothing past its reach; a small rock nothing; an item above the large one hangs still while paused and falls 3.3 blocks in a second once on). It picks a rock with no other rock's field at the places it measures, so any seed will do. Fault checks: the block count ignored ("Caught: 2 failed"), only a point's own cell searched ("Caught: 1 failed"), the old "no generators, no pull" shortcut back for items ("Caught: 1 failed", the item fell 0.0), every field as wide as the cap ("Caught: 1 failed"). `tools/gametest.sh main NaturalGravity,Gravity,Held,ZeroG`: all 83 passed.
- **Seen in the headless client (2026-11-10):** a full Drone put 30 blocks above the large metallic rock at -47886 510 -47464 sank onto its top and stood there; the client's own lines read "natural field at -47885.1 510.4 -47463.3, radius 32, 0.20 g" and "pull 0.000 -0.016 0.000, gravity, on the ground", so the client was told the seed and feels the same pull as the server.
- **Known issues:** a rock's field is counted from its shape as generated, so a rock mined hollow or away still pulls (next: the field weakens as it is mined and ends with its core block). The same flat strength for a 500-block rock and a giant. No HUD line yet (next). Above the top of a big rock the pull is near world-down, so things there stand as on a planet (`gravityStandAngle`) and elsewhere round it they are held to its faces: the same as a point generator at its middle.

## Big bodies: the heading turns by the shortest rotation, with a roll (2026-11-09)
- **Why:** since the free mouse turn (b74e16fe) a flyer can loop over the top, where vanilla's angles turn half round in yaw and roll. A big body's heading chased the view's yaw and pitch as two numbers, so after a loop a Ship, Shuttle or Titan would corkscrew about 180 degrees round its nose at its turn rate (a Titan for about 12 seconds). Step 3a of the owner's "model and hit boxes roll" answer of 2026-11-09.
- **Built:** `BodyHeading` is (yaw, pitch, roll), the two-argument form unrolled. `toward` (now also with the view's roll), `atMost` and the part turns in `turn` go along the shortest rotation between the two whole turns (`rotation()`, the boxes' own turn plus the roll; a slerp), `degreesPerTick` of that rotation's angle (`degreesTo`) a tick, easing in as before; the angles come back through `FlightAttitude.of`, so the yaw is never wrapped and a straight-up look keeps its yaw.
- **Changed:** a turn in yaw and pitch at once now goes along the real shortest rotation, so its angle is the true one (49.6 degrees, not 50, from level to 40 right and 30 down), and part way it can carry a little roll that is gone when it arrives. Turns in yaw alone or pitch alone are as before.
- **Tests:** `BodyHeadingTest.aViewThatLoopedOverTheTopIsFollowedOverTheTop`, `aRolledViewIsFollowedInRoll`, `itsRotationIsTheBoxesTurnUnrolled`; `yawAndPitchArriveTogether` now checks 3 degrees along the shortest rotation. Fault (no roll in `rotation()`) caught by three.
- **Known:** nothing feeds the view's roll into the heading yet, and the boxes, the payload and the server still take yaw and pitch only (step 3b, with the reviewer). Until then a big body that loops is followed over the top but drawn with its roll from the view.

## Big bodies: the hit boxes roll with the flight roll (2026-11-09)
- **Why:** the owner's answer of 2026-11-09 to "should the body model roll with Q/E?": the model and the hit boxes. Step 3b, after the heading learned to roll (3a).
- **Built:**
  - A big body's own turn follows its view's flight roll too (`BodyTurning.turn`), at its turn rate, and is drawn between ticks along the shortest rotation (`BodyHeading.lerp`).
  - Its boxes are placed by the whole turn (`BodyHeading.rotation`; `BodyTurning.place`, `BoxCollision`), and the cockpit camera's offset rolls with it (`CameraPhotoMixin`).
  - The server hears the roll: `BodyHeadingPayload` gains `roll` (the heading's while it lags its view, the view's while it doesn't), kept in `BodyTurning.Heard` (synced to other players, not saved). A lagging roll is held to the turn rate with the yaw and pitch; a rolled body that caught up says its roll once a second and on each change. `lagging` still means behind the view, so the server's speed check gives a turn's push only to a body turning, not to every rolled one.
  - Thrust follows a big body's heading's roll (`ThrusterFlight.attitude`); the model draws it (`BodyRenderer`).
- **Tests:** `TestScenesGameTests.aRolledBigBodysBoxesRollWithIt` (X 96,600: a Ship heard rolled a quarter turn has its server boxes 7.78 wide and 17.62 tall, from 17.62 by 7.78, and the overlap check meets a slab above it only when rolled; a Titan's turn follows its view's roll under a degree a tick); `BodyHeadingTest.drawnBetweenTwoTicksItGoesHalfTheShortestRotation`. Faults caught: boxes placed without the roll (`BoxCollision` and `BodyTurning.place` each); the turn ignoring the view's roll.
- **Review (reviewer agent):** no client/server disagreement and nothing a client could abuse. Fixed from it: `debug/BoxOverlay` placed and pointed the boxes unrolled; the overlap check's boxes were untested; the client's last word now remembers whether it was lagging; the server's `ThrusterFlight.attitude` takes the heard roll; `lerp` returns at once when nothing turned; a stray javadoc; stale comments in `ModAttachments`, `ClientFlightRoll` and hit-boxes.md.
- **Known:** stopping or starting flight drops a big body's heading to its view at once, roll and all, with no turn check (as it already did for yaw), so a Ship rolled in a low tunnel that lands stands its boxes upright into the walls. Another player's big body that has caught up with its view is drawn unrolled (its roll reaches the server but the renderer reads only a lagging heading; multiplayer only). A Drone and a Mech have no boxes of their own to roll.

## Held bodies 3.2d, part 1: the box and eyes stand along the box's up (2026-11-09)
- **Why:** plan step 3.2d. Since 3.2c a body off its face's axis (on a point field) moves as a box turned to its exact up, but its own box, eyes and suffocation check still stood on the axis: a pig leaning on a ball was pushed, picked and lit from where it wasn't.
- **Built:** `Holds.boxUp(hold)`: the axis on the axis (bit for bit as before), else the up the box last turned to (`sweptUp`), else the exact up. `worldBox` (the body's own box, through `makeBoundingBox`), `eyes`, `eyeShift`, `inWall` and `liftClear` go by it. Off the axis `worldBox` is the world box round the turned box's eight corners, and `inWall` tests a thin square turned to that up (`BodyBoxes.push`). `acceptMove` and `stands` use the same helper in place of their own copies of the rule.
- **Kept on the axis on purpose:** `Holds.centre`. A point field's up is worked out from it (`pulls`), and each side works that out afresh from the feet (`refreshUp`); by the exact up it would depend on itself, and `aPointFieldKeepsItsUpExactly` caught that (the client's way differed from the rule's).
- **Tests:** `HeldRuleGameTests.aPigDroppedBesideABallRestsOnItsSide` now also checks the leaning pig's `Holds.eyes`, eye position and own box against its exact up, that its eyes are in no wall, and that a block put on them is one. Fault checks, each caught: `eyes` by the axis; `eyeShift` by the axis; the box's corners by the axis; the turned wall test never true.
- **Known issues:** the wall check does not show a case where the turned square and the axis square give different answers, and `liftClear` off the axis has no test of its own. The draw, the crosshair (`HeldPick`) and the look (`HoldRule.drawnTilt`/`frameTurn`, `FrameLook.reference`) still go by the axis: part 2, client. The area `CLAUDE.md` is 15 characters under its limit, so the `centre` rule is in the code and the design doc only.
- **Checklist in the game:** stand a pig on a ball with a point generator (`debug held` reads its exact up): F3+B shows its box leaning with it, not standing on the face's axis; on a flat deck nothing changes.

## Held bodies 3.2e: the frame turns smoothly between ticks (2026-11-09)
- **Why:** the second half of plan step 3.2e. The camera and the draw read the up a body's box stands along once a tick, so on a small ball (about 4.6 degrees a tick at a walk) the view and the body would tip 20 times a second, not once a frame.
- **Built:** `FrameLook.between(oldUp, up, partial)`: the up that far along the least turn from last tick's to this one's (`FrameUp.toward`). `Holds.travel` notes the up as the tick begins (`Hold.boxUpBefore`, with its game time in `boxUpTick`; neither saved); `Holds.drawnUp`, `drawnBasis` and `drawnLook` give the up, the basis and the look carried to it for a frame. `HeldCamera` (eyes, angles, roll), `HeldClient.push` and `localLook`, and `Holds.drawnTurn` go by them. A body whose own tick didn't run this tick is drawn at its up now.
- **Not changed:** anything the server does, any save or payload. On a face's axis the old and new up are the same vector and every result is the one before, bit for bit.
- **Tests:** `FrameLookTest.betweenTicksTheFrameAndItsLookTurnEvenly`: the up turns evenly from the old to the new, and the look carried to it starts where it looked a tick ago, ends where it looks now and turns steadily between.
- **Known issues:** not seen in the game; the camera and draw lines themselves have no test. Another client's player has no local look here, so it only leans (as before).
- **Checklist in the game:** walk round a small ball with a point generator, in first and third person: the horizon and your body tip smoothly, with no 20-a-second judder. On a flat deck nothing changes.

## Held bodies: two camera fixes from the owner's flight (2026-11-10)
- **Why:** the owner flew the showcase gravity deck with `gravity.holdBodies` on (it was `false` on the laptop, which explains the Mech pushed up the slope in the morning's video) and filmed a camera flicker, then said the camera was "a little weird when looking straight up".
- **The flicker:** each tap of Space on the deck showed the view unrolled for one tick, 30 degrees on that deck. The thrusters fire in the player's own tick, after `ClientFlightRoll`'s tick handler has run, so the take-off's roll was set a tick late; `CameraSettle` eases only jumps over 45 degrees (`RollSettle.LARGEST_STEP`), so a smaller one was drawn as it was. `ClientFlightRoll.afterClientTick` now sets the take-off's roll at the end of the same tick. Recorded in the headless client at 60 frames a second before and after: the tilted frames are gone.
- **Straight up:** the held view rolled to the frame's up, which lies along the line of sight when the look is straight up or down, so the roll kept its last value and the mouse turned nothing there; the view then snapped when the look came down. `HeldCamera` now rolls to the view's own top (`FrameLook.viewUp`: the look pitched 90 degrees up, the same roll everywhere else), so the view turns with the mouse straight up, as vanilla's does. The orbit and front views still roll to the frame's up.
- **Tests:** `FrameLookTest.theViewsTopIsSquareToTheLookAndTurnsWithTheYawStraightUp`. The camera itself is client only: checked by recordings on the deck (Space taps; looking up to the stop and turning).
- **Also tried in the headless client (plan step 3.3's open checks), no code changed:** an engaged Mech flown into a world field lands and is held, on the top and on a side face of the test cube, and leaves on held Space. On a generated asteroid (small, ice, a point generator at its middle) it lands and is held, but **a one-block step stopped it for good** on its first face: no step-up where the up is off the face's axis, as 3.2c's known issues said.
- **Known issues:** the step on a rough asteroid, above. Leaving the cube's east face with Space held for 3 s, the Mech went 2 blocks out along the face's up and 29 along the world's: seen before these fixes, cause not looked into.

## Held bodies 3.2d, part 2a: a leaning body is drawn leaning (2026-11-09)
- **Why:** plan step 3.2d. After part 1 a body off its face's axis has its box and eyes along its box's up, but was still drawn standing on the axis: a pig on a ball stood straight out of the face while its box leaned.
- **Built:** `HoldRule.drawnTilt` takes any up (a unit vector in the ship's coordinates); `Holds.drawnTurn` gives it `Holds.boxUp`. This is the draw of every held body that doesn't walk by its own look: animals, items, shells, a flying player. On the axis it is the same turn as before.
- **Tests:** `HoldRuleTest.aLeaningBodyIsDrawnAlongItsOwnUp` (fast); `HeldRuleGameTests.aPigDroppedBesideABallRestsOnItsSide` also checks `Holds.drawnTurn` takes +Y to the pig's exact up. Fault checks, both caught: `drawnTurn` by the face; the tilt losing the up's z.
- **Known issues:** not seen in the game. A player walking in its frame is still drawn, looks, walks and has its camera about the face's axis (`HoldRule.frameTurn`, `FrameLook`, `HeldCamera`, `Holds.face`): that is one change on both sides, with 3.2e (the look carried as the up changes), and wants a review. `HeldPick` needed nothing: it clips from the eyes, which part 1 moved.
- **Checklist in the game:** a pig on a ball with a point generator stands leaning with its box (F3+B); walk it round an edge and it tips over smoothly; on a flat deck nothing changes.

## Held bodies 3.2d and 3.2e: a walking player looks about its leaning up, and the look is carried (2026-11-09)
- **Why:** plan steps 3.2d (the rest) and 3.2e (its first half). On a point field a walking player's box and eyes leaned (parts 1 and 2a) but its look, walk, draw and camera still went about the face's axis, so "level" was not level and "forward" ran into or off the ground.
- **Built:** `FrameLook.Basis` (left, up, forward) with `basis(face)`, `basis(face, up)` (the face's basis turned by the least turn from its axis to the up; the face's own on the axis, bit for bit), `look`/`fromLook` in a basis, and `carry`. `Hold.lookUp` (not saved) is the up the look is measured about; `Holds.lookBasis(hold)` gives the basis, and `Holds.carryLook` brings the look to `Holds.boxUp` by the least turn between the two ups: before a walk, before a mouse turn, and again after the move (the box turns in the move; without that the look ran a tick behind the eyes). `Holds.face`, the walk's forward, `HoldRule.frameTurn` (the draw), `HeldCamera`'s angles and roll go by the basis; `HeldCamera.eyeShift` goes by `boxUp`, which part 1 missed: the camera stood on the axis while the eyes leaned. `Holds.boxUp` is public for it.
- **Not changed:** the server's state. The look is the client's own (and a test player's); nothing of it is saved or sent, so no payload or save changed. When another face takes the body the look is read from the world's view again, as before.
- **Tests:** `FrameLookTest.aLeaningBasisStandsOnItsOwnUpAndIsTheFacesOnTheAxis`, `aLapOfABallBringsTheLookBack` (the plan's lap: 720 steps round a ball over four faces, the look within 0.05 degrees of the way walked, the yaw back within 1 degree); `HoldRuleTest.aLeaningWalkerIsDrawnByItsLeaningBasis`; GameTest `HeldPlayerGameTests.aLeaningLookIsLevelAcrossItsUpAndCarriedAsItTurns` (X 331,000): a Mech's up swings 44 degrees between two leans; its view ends 0.001 degrees from the carried look (8.77 from the same yaw about the new up) and stays level within 0.006. Six fault checks, each caught: `carry` doing nothing; the basis never leaning; the draw's basis from the face; `carryLook` not carrying; `lookBasis` from the face; no carry after the move.
- **Known issues:** not seen in the game, and the camera and draw lines have no test. Not reviewed by the reviewer agent: no saved data or payload changed. The camera's up snaps with the box when it turns in parts (blocked turns); easing it (`FrameUp.toward`) is the second half of 3.2e. The lap in the game (a real ball's blocky faces, no step-up off the axis) is untested: the lap test is the maths only.
- **Checklist in the game:** on a ball with a point generator, walk straight ahead all the way round: the horizon stays level, forward stays forward, and you come back facing the way you set out. Look around while leaning: up and down stop at your own up and down. On a flat deck nothing changes.

## Held bodies: a leaning body climbs a step (2026-11-10)
- **Why:** on a generated asteroid with a point field a Mech stopped for good at the first one-block step (the headless check after 3.3). Off its face's axis a held body moves as a turned box (`TurnedSweep`), and that way had no step-up; near the world's blocks (`Holds.worldSweep`) there was none either.
- **Built:** `TurnedSweep.sweep(..., step, stood, claim)`. A body on its feet that is stopped across its up goes straight up by its step height, across, and straight back down, its box turned to its up throughout. A leaning box has two ways up and each fails where the other works (out from the face it stands on, or along its own up), so both are tried and the one that lands on its feet furthest along the ground is taken, if that beats the plain move. Neither the climb nor the drop slides (`BodyBoxes.straight`, new): on a face that leans off the up a sliding drop would run back off the step. A body in the air does not step, as in vanilla.
- **The server's check of a player's move** (`Holds.acceptMove`) passes `claim`: the claimed move already has the climb in it, and a straight sweep of that catches on the step's corner. So a claim that rises no more than a step is walked both ways a step goes, to the height it claims, with no ground needed, and the nearest to the claim is taken if it is nearer than the plain move. A wall too high to step still stops a claim.
- **Where it applies:** `Holds.turnedSweep` (off the axis) and `Holds.worldSweep` (the world's blocks near a held body, on the axis too), so the seam between a world floor and a docked deck a hair higher no longer stops a body dead. On a face's axis with no world blocks near, nothing changed (`FrameSweep`).
- **Tests:** unit, `TurnedSweepTest` (`aLeaningBodyClimbsAStepWhicheverWayItLeans` at 10 and 30 degrees both ways, `aStepsClimbIsNoSpeedAndABodyInTheAirDoesNotStep`, `theServerTakesAStepsClaimWhole`) and `BodyBoxesTest.aStraightMoveStopsWhereItFirstTouchesAndDoesNotSlide`. GameTests (main suite): `HeldWorldGameTests.aPigLeaningOnAnAsteroidClimbsAStep` (a pig leaning 12 degrees on a 7-block rock walks onto slabs and stands on them leaning 33 degrees) and `HeldPlayerGameTests.theServerTakesAClaimThatClimbsAStepOffTheAxis` (a player who lands and climbs a block in one move, while the server has it in the air: taken whole, nothing sent back). Fault checks: no step for a body the move did not land ("Caught: 1 failed", the pig); the server's claim flag off ("Caught: 1 failed", the player).
- **A fault that taught something:** the first two versions of the player test passed with the claim flag off. While the server knows the face a player stands on, its ordinary step lands a stepped claim in the same place; the claim path is needed only when the server has the player in the air (a landing and a climb in one move). The test now does exactly that.
- **The review (the reviewer agent, once) found three faults, all fixed here:** (1) blocks were gathered only round the move itself, so a step's across leg, shifted up by the step along a leaning way, could pass through blocks nobody listed: a crafted claim could clip into a ceiling. `TurnedSweep.reach(box, velocity, step)` now says how far any leg can go (the step height and the move's own length), and `Holds` gathers the ship's and the world's blocks by it. (2) A jump against a ledge lost its rise, because a body that stood before the move stepped even while going up: now nothing steps while it rises off its face, as on a face's axis. (3) Leaning over 40 degrees away from a step, the riser counted with the ground (it is within the 50 degrees a body stands on), so the move was never "met across" and no step was tried: any face met that looks back along the move now counts as a riser. What is level is the face stood on before the move, and only a landing goes by the face it lands on.
- **Tests for those:** `everyLegOfAStepStaysAmongTheBlocksGatheredForIt` (4,000 random leans, moves and claims in a cave of blocks: the same result from the gathered blocks as from all of them), `aJumpAgainstAStepKeepsItsRise`, leans of 42 and 48 degrees away in `aLeaningBodyClimbsAStepWhicheverWayItLeans`, and `aClaimThatRisesMoreThanAStepIsNotWalkedAsOne`. Each fault put back alone: "Caught: 1 failed", four times. `tools/gametest.sh main Held,Gravity`: all 80 passed.
- **Known issues:** leaning over 40 degrees toward a step, a body does not step (either way up it comes down with its side on the step's edge, not its feet); it slides up the edge on that side instead, with or without a step height, and gets there some ticks later. Nothing tests the step where the world's blocks are beside a ship's deck (`Holds.worldSweep`), the seam named above: the same `TurnedSweep.sweep` runs there, but taking `step` out of that call would fail no test. A tick stopped across now costs up to six more sweeps (two ways, three legs each) and gathers blocks further out; not measured with many held mobs against walls. No sneak edge stop off the axis still.
- **Checklist in the game:** on an asteroid with a point-mode Gravity Generator at its middle, walk a Mech over one-block ledges toward a face's middle and away from it, and across the seam where a ship is docked to rock.
- **Seen in the headless client (2026-11-10):** on the small ice asteroid at -47410 845 -46524 (a point generator at its middle, radius 12), where a Mech had stopped for good on the south face, the Mech now walks off that face onto the top, and with A and W held in half-second bursts goes west face, underside, east face, underside, north face, standing at every reading but one mid-edge, never stopped by a ledge. The first try seemed to throw it off the rock at 12.7 b/s: the generator had run out of charge (20,000 FE lasts a few minutes at radius 12) and let it go.

## Held bodies 3.2c, part two: a point field's sweep along the exact up (2026-11-09)
- **Built:** where a hold's exact up is off its face's axis (a point field), `Holds.sweep` moves the body as a box turned to that up (`Holds.turnedSweep`, by `TurnedSweep.sweep`), and on a face's axis it is `FrameSweep` as before, bit for bit.
  - Before each move the box turns to the new up (`Holds.turnBox`): pushed clear of what its corners would dip into (`TurnedSweep.turnPush`), or, where it can't turn that far, kept at the up it had until it can (`Hold.sweptUp`, not saved). The server turns it before it measures a player's move claim (`acceptMove`), as the client did before moving, so the push counts once.
  - The fall, the ladder and the block-under probes (friction, jump factor, step sounds) go along the exact up (`Holds.fieldUp`). The pull, friction split, walk and jump go along `Holds.moveUp`: the exact up, or, while the body stands, the face of what it stands on (`Hold.ground`, from the new `TurnedSweep.Swept.ground`: the contact nearest its up, within 50°). So a body off the middle of a deck stays where it stands instead of sliding to the middle (see "Decisions pending").
  - A box whose up leaves the axis on the same hold (a generator switched from plane to point, a second field) turns from the axis it stood on (`Hold.sweptUp` records it after each move on the axis), and a turn that needs more than a tick's push (`MOST_PUSH`, over about 34° for a pig) goes half or a quarter of the way a tick. A standing body whose ground no move has found yet (a new or resumed hold) is pressed onto its face's plane, so it doesn't slide after a reload. Both from the reviewer's findings.
  - `stands` probes along the box's own up off the axis. `Hold.upVector()` stays the face's axis: the box others see, the eyes, the centre and the drawing move in 3.2d.
- **Tests:** `TurnedSweepTest.aBodyPressedOntoTheFaceItStandsOnDoesNotSlide`; `HeldRuleGameTests.aPigOffCentreOnAPointFieldStandsLeaning` (X 321,400: a generator built into the deck, the pig rests leaning with its turned box's bottom on the deck and stays put 20 ticks) and `aPigDroppedBesideABallRestsOnItsSide` (X 322,400: a 5-block iron ball round the generator; the pig is held to its east side, leaning, and stays). `aStandingPigTurnsWhenItsFieldBecomesAPoint` (X 323,400: a pig standing on a plane field's deck turns on the deck, not into it, when its generator switches to a point field, in parts); `HeldPlayerGameTests.theServerTakesClaimsOfABoxTurningOffItsAxis` (X 323,600: twelve claims of a player whose box turns and is pushed up each move are all taken as they came, none sent back). `aPointFieldKeepsItsUpExactly` still passes.
- **Known:** no step-up and no sneak edge stop off the axis yet (a sneaking player walks off edges there); until 3.2d the suffocation check (`inWall`) and the light are read at the eyes along the face's axis, which on a steep lean can be outside the turned box, under an overhang the body doesn't touch; the server and client each keep their own `sweptUp`, so after a correction or a rejoin they can disagree for a tick about whether the box has turned yet. Also, when a player's moves come bunched (a server stall) and it walks toward a point field's middle, the server turns to the up it worked out at its last tick, not the one the client used, and can be off by more than `CORRECT_OVER` (about 0.035 for a sprint a block from the generator): one correction, a small snap, per bunched pair (the reviewer's finding; a fix is in "Ideas for the owner").

## Held bodies: the world's blocks stop them too (2026-11-09)
- **Why:** a body held by a ship's field moved among that ship's blocks only, so over the world's own blocks it sank through them: found landing a Mech beside the tour's gravity deck, where it sank through the showcase floor (y 600 to 597). The owner said to fix it (2026-11-09).
- **Built:** where the world's blocks are near a held body (`Holds.worldParts`: each block's box turned into the ship's coordinates by the inverse of the ship's turn), it moves among its ship's blocks and the world's in one turned-box sweep (`Holds.worldSweep`, `TurnedSweep.sweep` with extra boxes), on its face's axis as well as off it, on the client and the server alike. It stands on a world floor within 50 degrees of its up and is pressed onto that floor's face (`moveUp` now uses a noted face on the axis too; one is noted there only near the world's blocks), so a world floor that leans in a tilted ship's frame holds it still. Before moving it is pushed out of world blocks its ship's own motion carried into it, a tick's push at most (`BodyBoxes.pushOut`). The sneak edge stop stands down near the world's blocks. With none near, the axis sweep is exactly as before.
- **Review (reviewer agent):** the first version cut the move at the world's blocks after the ship's sweep. It found: a slide along a world block could carry a body into its ship's blocks, and then through them; on the axis a world floor leaning in the ship's frame never held a body still (it crept down it at up to 0.8 blocks a second, the owner's tour case); a sneaking player on the world's floor couldn't move; a moving ship drove world blocks into a body; the test's stepped platform hid the creep and didn't assert the speed. All answered by the one-sweep design above and the new test.
- **Tests:** `HeldRuleGameTests.aHeldPigStandsStillOnTheWorldsFloorBesideItsShip` (X 324,400: a pig in a 30-degree deck's field over a flat floor of the world's stone beside the deck stands on it and moves under 0.01 in 40 ticks). `HeldPlayerGameTests.theServerPushesAHeldPlayerOutOfTheWorldBeforeItMeasuresItsClaim` (X 325,400: a held player's box 0.1 into a world block at a deck's edge; the claim from where the push leaves it is taken as it came, nothing sent back). `MoveUpTest` (unit: a face noted on the axis is pressed on only while the box was last moved along the axis). Seen to fail: without the push in `acceptMove` the feet end a push too far; with the stale-face check out of `moveUp` the unit test fails (no GameTest did: all 71 of `Held,Gravity` passed with that fault in); earlier, `moveUp` back on the axis let the pig creep off, and no world boxes let it fall through.
- **Found on the way:** `itemsXpAndShellsAreHeldButNotAMirror` fails in a long-used local GameTest world, with or without this change, and passes on a fresh one (as on CI): blocks left by other runs near its deck. A note for whoever sees it: delete `run/world`.
- **Second review:** fixed: the server now pushes a player out of the world's blocks before measuring its claim (it counted the push twice); a push out of the world that would drive a body deeper into its ship's blocks is dropped; a stale face is no longer pressed on the axis; the world is gathered out to a full push.
- **Known:** near the world's blocks there is no step-up and no sneak edge stop, which covers the ship's own slabs and stairs within about 0.7 blocks of a world block, and can stop a body dead at the seam between a world floor and a docked deck a hair higher; world boxes carry no speed of their own in the frame; friction, step sounds, the jump factor and ladders read the ship's blocks only (world ice or a world ladder does nothing for a held body); a world block taller than its cell (a fence) is met only once the body is inside its cell; letting go checks the ship's blocks only for room; a moving ship's world blocks are where each side's copy of the pose has them, so beside a fast ship a held player on world ground can be corrected; another ship's blocks still don't stop a held body; `worldParts` assumes a ship's scale is the same along every axis (it is 1 today).

## Held bodies 3.3, part two: the client draws the world's frame (2026-11-10)
- **Why:** part one made the world a frame on the server, but the client's camera, HUD down arrow, body draw and photo-mode facts each looked up the hold's ship and gave up without one, so a body held in the world's frame would have been drawn upright with a level view. This goes in before the rule (part three) turns such holds on.
- **Built:** `HeldClient.drawnPose(level, hold, partial)`: the ship's pose as drawn, or no turn and no shift for the world's own frame (`Holds.pose`), null when the ship isn't here. `HeldClient.push` and `localLook`, `HeldCamera` (`eyeShift`, `onCameraAngles`) and `HeldDownLayer` (`shows`, `down`) take the frame from it instead of a `ClientSubLevel`; `PhotoDebug`'s "Client: holds" line says "the world".
- **Not changed:** ship holds draw from the same `renderPose(partial)` as before, fetched through one method. No field takes a body into the world's frame yet, so nothing in the game changes with this PR.
- **Tests:** none new: this is client drawing, which no GameTest sees. `fastTest` and the main suite's `Held` tests pass (the common code under it). It gets its first check in the client with part three, when a generator on world blocks holds a body.
- **Known issues:** unseen in a client until part three. A ship's blocks still do not stop a body held in the world's frame (part one's note).
- **Checklist in the game:** nothing to see yet.

## Held bodies 3.3, part one: the world as a frame (2026-11-10)
- **Why:** plan step 3.3, "an identity frame for fields on world blocks (the asteroid case)". A hold named a ship and every line took that ship's pose, so nothing could be held among the world's own blocks: a body on an asteroid or a station built in place stood world-upright or not at all.
- **Decided (owner's standing "go with your recommendation, log it"):** the world's frame is an id, not a null: `Holds.WORLD` = `BodyHoldEvent.WORLD` = `new UUID(0, 0)`, which no ship has. A saved hold, both payloads and the event keep their shape, so no save or packet format changed and old saves load as they did. Three parts: this one (the frame, server and common), the client (camera, HUD arrow, draw), then the rule (world fields take bodies; the pig round the asteroid).
- **Built:** `Holds.WORLD`, `isWorld`, `pose(level, id)` (a ship's pose, or no turn and no shift for the world), `holdInWorld(entity, up, pull, exact)`. Every `ship(level, hold.ship).logicalPose()` in `Holds` (19 places) now goes through `pose`; `relativeSpeed` takes the frame's id and counts no ship speed in the world; `worldNear` is empty in the world's frame, so its blocks are swept square by `FrameSweep` and not a second time as turned boxes. The debug readout says "held in the world".
- **Not changed:** the hold rule (`decide`, `pulls`): no field takes a body into the world's frame yet, so nothing in the game changes with this PR. Ship holds: the same code with the pose fetched one call lower.
- **Tests (main suite, `HeldWorldGameTests`):** `aBodyHeldInTheWorldStandsOnAWall` (falls onto a stone wall, stands on its face, placed exactly at its feet, box along the wall's up), `aBodyHeldInTheWorldIsHeldAgainWhenItLoads` (saved, loaded, held again at once, no saved hold left), `aBodyHeldInTheWorldStepsUpAlongAWall` (walks onto an open trapdoor on the wall). Fault checks: `pose` giving nothing for the world failed the first two; the world's blocks met twice failed the third (no step up on the turned path).
- **Known issues:** a ship's blocks do not stop a body held in the world's frame (a ship landing beside a walker passes through it): needs a "ships near" pass like `worldNear` the other way round. On a client the camera, the HUD's down arrow and the draw still ask for a ship (`HeldCamera`, `HeldDownLayer`, `HeldClient`, `PhotoDebug`): part two, before the rule turns it on. `Pose3d()` is taken as "no turn, no shift" from what the first test measures (the body lands exactly at its feet), not from reading Sable.
- **Checklist in the game:** nothing to see yet.

## Held bodies 3.3, part three: a generator on world blocks holds bodies (2026-11-10)
- **Why:** plan step 3.3, the asteroid case. Parts one and two made the world a frame on the server and the client; nothing took a body into it.
- **Built:** `Holds.pulls` no longer passes fields with no ship by: their pull goes to the frame `Holds.WORLD`, and `Holds.decide` takes the body in through `Holds.pose` (no ship needed), posting `BodyHoldEvent.Enter` with `BodyHoldEvent.WORLD`. So a Gravity Generator on an asteroid holds bodies at any angle as one on a ship does, a point field all the way round. `Holds.wouldHoldWalking` follows, so a Mech flying into such a field lands and is held.
- **Found in the client and fixed:** on a wall of world blocks the Mech hovered 0.31 blocks off the face and fell for ever (fall 73 and growing). Vanilla pushes its own player out of blocks beside its feet as if its box stood upright (`LocalPlayer.moveTowardsClosestSpace`, four columns 0.35 of its width out); on a ship's deck no world block is there, on a world wall the wall is. `HeldPushOutMixin` (client) skips that push for a held player; its frame's sweep keeps it out of blocks.
- **Changed for players:** with `gravity.holdBodies` on, a body under a world field is held even on a level floor, where it used to walk the vanilla way; vanilla's upright walking is left with the config off. `GravityGameTests.aFloorFieldBringsThingsDownAndLetsGoWhenOff` now runs with it off, in its own batch, to keep testing that path.
- **Readouts:** `debug held` and the debug layer's player lines say "the world" for the world's frame, not a ship id "(not loaded)". The config's comments (and so its menu tooltip) say the field holds in the world's frame too.
- **Tests:** `HeldWorldGameTests.aWorldFieldHoldsABodyInTheWorldsFrame` (a plane generator on a world wall takes a pig, `Enter` once with the world's frame, a refused pig stays free, the generator gone lets go once) and `aPigWalksRoundAnAsteroid` (the plan's test: a lap of a 7-block cube, point field at its middle, over all four edges, back where it began in 198 ticks). Fault checks: world fields passed by again, "Caught: 2 failed"; a point field's face fixed to up, "Caught: 1 failed". Main suite: all 1048 passed. In the headless client a Mech dropped on the same rock walked two laps with W held, standing on every face, and its hold came back from a save.
- **Known issues:** the mixin has no test (client only). A ship's blocks still do not stop a body held in the world's frame. On a cube the body leans up to 45 degrees at an edge (the owner's "level with the block you stand on" question is still open, for after a flight in the game). No step-up and no sneak edge stop where the up is off the face's axis (3.2c's known issues), so a rough asteroid's one-block steps toward a face's middle may stop a walker: not yet tried on a generated asteroid.
- **Checklist in the game:** place a Gravity Generator on an asteroid, wrench it to point mode, charge it. Fly a Mech in, switch the dampener off (Z) or land: it stands on the rock. Walk over an edge and on round; the view should follow without a snap. Jump, sneak, break and place blocks from a side face. Leave by engaging thrusters. Try a plane-mode generator on a rock wall too.

## Test: the Helm cap with dry side jets (2026-11-10)
- **Why:** the owner's tick on "Stretch Calls 11-10": pin the Helm speed cap on low power with a test, no balance change. Seen on 11-09: a scene ship at 10% energy, tumbling, reached 119.9 b/s against a cap of 100 with forward held.
- **What it is:** not the low power as such. At the cap the keys lose only their push along the way the ship already goes (`ThrustAllocator.underCap`); a push across that way stays whole and still adds speed. The brake over the cap (`overCap`) pushes straight against the drift, so it needs thrusters that face against it. A ship drifting sideways (or tumbling, which keeps turning its nose across its drift) with those jets dry or missing passes its cap and settles where the main engines' share of the brake meets what is left of the key: by the sums, where the drift is 0.79 of the speed, so about 127 b/s against a cap of 100.
- **Built:** GameTest `AeronauticsGameTests.aShipThatCannotBrakeSidewaysPassesItsCap` (aero suite, batch `helm_cap`): the Helm test ship with only its bow and stern engines fed, drifting east at a cap of 1 b/s, forward held, dampener off: it does 1.56 b/s after eight seconds (the two tests beside it call 1.4 "held"). It asserts the pass, and its failure message says to turn it over once the cap is made to hold. No game code changed.
- **Fault check:** every key push cut at the cap (option b below, in `HelmBlockEntity`): "Caught: 1 failed", "the cap held at 1.0 with the side jets dry". `tools/gametest.sh aero SpeedCap,PassesItsCap`: all 3 passed.
- **Known issues:** the test asserts behaviour that may be a bug; it is there to hold the fact still until the decision below.

## Helm holds, fix 2: main engines leave a turn to the jets (2026-11-10)
- **Why:** the second defect of the Helm's holds (`helm-same-tick-thrust`, "Engines answering a turn"). With every thruster now answering in the same tick it became the worse one: on the holds rig the turn hold asked for a steady 0.09 of pitch against a spin of 0.002 radians a second, the stern engine opened for it, the dampener's bow engine was cut to match, and the ship drifted on between the two at 0.19 blocks a second for good.
- **Cause:** `ThrustAllocator.throttles` scored a thruster's turn by the direction of its torque alone. An engine whose push passes 0.04 blocks off the centre of mass turns the ship the right way, so it counted like a jet 3 blocks out.
- **Built:** a thruster counts for a turn by its lever too: in full with at least half (`LEVER_SHARE`) of the best lever any working thruster has for the turn asked, in proportion below that. Dry thrusters do not set the best lever, so an engine that is all the ship has for a turn still turns it (`theMouseStillTurnsAShipUnderFullThrust` passes unchanged). `AimController.Authority` asks the allocator what it can really get, so the turn hold's idea of the ship's strength follows by itself. Nothing saved, no new extension point.
- **Tests:** unit, `ThrustAllocatorTest`: `anEngineAHairOffTheCentreLineLeavesATurnToTheJets`, `anEngineThatIsAllTheShipHasForATurnStillTurnsIt`, `aThrusterWithHalfTheBestLeverCountsInFull`. Aero GameTest `aSlowPitchNeverSetsTheMainEnginesAgainstEachOther` (X 89,375). Four fault checks, all caught: no weighting (unit: the engine opens fully; GameTest: "pushed against each other for 10 ticks"), dry jets setting the best lever, the share at 1.
- **Not in this change, next:** the stall. With this in, the rig ends at 0.078 blocks a second with every thruster off: the take-off still waits for all three axes inside the dead band.
- **Known issues:** not seen in the game. On the holds rig the jets' own pitch lever is short (about half a block), so at a full pitch request the engines still open about a sixth: less waste, not none. A ship whose only pitch is its engines behaves as before, and pitches over under thrust if their push misses its middle.

## Helm holds, fix 3: the dampener brings a ship to a dead stop (2026-11-10)
- **Why:** the last of the three defects of the Helm's holds (`helm-same-tick-thrust`, "The stall"). With the first two fixed the holds ship still ended at 0.078 blocks a second, every thruster shut.
- **Cause, measured:** ship-frame drift 0.042, -0.042, -0.051. The Helm took the last of a drift off only with all three axes inside `HOLD_DEADBAND` (0.05), and the third sat just outside it, where the dampener asks a thruster for about 0.05 of its force, and the turn hold's small request at the same time took that under what a thruster opens for (`ThrustAllocator.DEAD_ZONE`).
- **Built:** the take-off works on each axis on its own (`ThrustAllocator.slowAxes`), and from `HelmBlockEntity.TAKE_OFF_BAND`, twice the dead band, so it overlaps the speeds where the thrusters still open. It still takes off only what the ship's working thrusters against the drift could in a tick (`stoppable`), so an axis with no jets, or dry ones, keeps its drift. Nothing saved.
- **Tests:** aero `theDampenerBringsAShipToADeadStop` (X 89,125: under 0.001) and `aFastAxisDoesNotKeepASlowOneDrifting` (X 150,500: a ship with two engines pushing north, sliding east at 2, loses a drift south of 0.03); unit `onlyTheSlowAxesOfADriftAreTakenOff`, `theTakeOffReachesUpToWhereTheHoldsPushForSure`. The two-engine ship of `theMouseStillTurnsAShipUnderFullThrust` became a helper, `twoEngineShip`. Fault checks, all caught: the old take-off (0.078 again), all axes or none at the wider band ("the slow drift south should be gone"), `slowAxes` reading the wrong axis, the band back at the dead band.
- **Known issues:** not seen in the game. On the holds rig either half alone (each axis on its own, or the wider band) reaches a dead stop, so the rig proves the two together and the other tests each half. The take-off is free: under 0.1 blocks a second a ship stops without spending energy on it, as it did under 0.05. `theHoldsStopAShovedAndSpinningShip` still allows 0.6 blocks a second; the new test is the strict one.

## SE handling step 3, part 2: the Helm matches speed with a nearby vessel (2026-11-09)
- **Why:** Space Engineers' relative dampeners (Ctrl+Z there), the second half of step 3 of the Space Engineers handling plan: flying beside a moving vessel, or docking with one, without fighting the dampener.
- **Decided (the owner accepts my recommendations and asked for them logged):** the key is **Ctrl+Z** at the Helm, beside the dampener's Z, as in Space Engineers. It matches the **nearest** other vessel within `ship.helmMatchRange` (128 blocks between the hulls' boxes, 0 turns it off); Space Engineers takes the grid the pilot looks at, and nearest needs no aiming from a chair. Only the speed is matched, not the other vessel's spin. The match is the Helm's, is **not saved**, ends when the key is pressed again, when the other vessel is gone or is more than 1.5 times the range away, and does nothing while docked. The speed cap and the speed readout stay the world's.
- **Built:** the pure `ship/SpeedMatch` (`gap`, `inRange`, `drift`); `HelmBlockEntity.matched`, `toggleMatch(pilot)`, `matchNearest`, `clearMatch`, `matchedVessel`; in `serverTick` the dampener's hold request and its dead-band take-off work on the drift from the matched vessel, the take-off sets the vessel to the other's speed exactly, a matching vessel is never told to rest in its drift, and a parked Helm that matches skips its at-rest short cut. `ToggleFlightSettingPayload.Setting.MATCH_SPEED` (added at the end), key `TOGGLE_MATCH_SPEED`, four action-bar messages, the Helm codex entry's keys, peripheral `getMatchedVessel`/`matchNearestVessel`/`clearMatchedVessel`, config `ship.helmMatchRange`.
- **Tests:** `SpeedMatchTest` (three); `AeronauticsGameTests.aHelmMatchingAVesselHoldsItsSpeed` (X 89,250) and `aHelmNotMatchingStopsDeadBesideAVessel` (X 90,250); `CCPeripheralGameTests.theHelmIsAPeripheral` checks the three methods. Seven fault checks, each caught: the drift ignoring the match, a Helm matching unasked, the unit drift, the kept range, the gap of overlapping boxes, the peripheral claiming a match, a peripheral method renamed.
- **Known issues:** not seen in the game. The pilot HUD has no row for the matched vessel (the action bar names it once). Ctrl+Z beside other mods' Ctrl bindings is untried. Not reviewed by the reviewer agent: nothing is saved, and one payload value is added at the end.
- **Known issue found on the way, older than this change: the Helm's holds do not always settle.** The two GameTests read the speed only, because on the holds rig the same shove ends two ways depending on where the vessel stands (the same code at X 89,000 and X 89,750, no second vessel, measured tick by tick):
  - *A rocking.* At X 89,750 and 90,250 the vessel rocks about its long axis at 0.2 to 0.3 radians a second for as long as the lock is on, and its speed jumps between exactly 0 and 0.3 blocks a second. With no drift at all the main engines fire at full force: the allocator serves the turn hold's small pitch request with the bow and stern engines, whose push passes just off the centre of mass, so a tiny turn costs a large shove, which the dampener then fights. Fuel goes all the while (a third of the engines' charge in 7 seconds).
  - *A stall.* At X 89,000 the vessel settles at 0.086 blocks a second and stays there with every thruster off: two axes are just inside the 0.05 dead band and the third at 0.054, where the ramp asks for less than a thruster gives, and the take-off waits for all three axes to be inside the band.
  - Neither is fixed here. A fix belongs to `ThrustAllocator` (weigh a thruster's unasked-for push against the turn it gives) and to the take-off (per axis, or a band the ramp can reach), each with its own tests.
- **Test trap met again:** scheduling some 30 `runAfterDelay` tasks at once from inside a running task made that task run a second time (the pilot was seated twice: "the pilot could not sit"). 16 did not. The `gametest` skill's warning covers `runAfterDelay` in bulk too, not only `onEachTick`.
- **Checklist in the game:** assemble a second vessel, stand by it and send it off (`debug shipspeed 0 0 -2`), sit at a Helm near it with the dampener on, press Ctrl+Z ("Matching speed with ..."): your vessel takes up its speed and keeps beside it; fly about it with the keys and let go: you stay beside it. Ctrl+Z again: you stop dead and it leaves. With no vessel in range: "No vessel in range to match".

## SE handling step 3, part 1: the Helm's parking hold (2026-11-09)
- **Why:** the owner's chosen extra "a Helm switch for dampeners on empty ships" (`docs/design/ships-and-stations.md`, "To come"), the first half of step 3 of the Space Engineers handling plan.
- **Decided (the owner accepts my recommendations and asked for them logged):** the switch belongs to the Helm, not the pilot, and is saved with it. It is **off by default**, so no vessel behaves differently until its pilot parks it: Space Engineers keeps dampeners on the grid and on by default, but here a pilot who steps out in flight flies beside a coasting vessel, and that stays. Its key is **P** at the Helm. It is called the **parking hold**. Parked, the Helm holds drift and spin both, whatever the last pilot's own dampener and RCS lock were. It does not hold while docked.
- **Built:** `HelmBlockEntity.parked` (`parked()`, `setParked`, `togglePark(pilot)`); in `serverTick` an empty parked Helm goes on as a pilot touching no key would, with the dampener and the RCS lock on (same allocator, dead band, drift take-off, `ShipKeeper.letRest`, fuel and energy); at rest it only looks at the vessel's speed. `ToggleFlightSettingPayload.Setting.PARKING_HOLD` (added at the end, so the ids before it keep their meaning), key `TOGGLE_PARKING_HOLD`, action-bar messages, a goggles line, the Helm codex entry's keys, peripheral `isParked`/`setParked`.
- **Tests:** `AeronauticsGameTests.aParkedHelmStopsItsEmptyShip` (X 89,500) and `anEmptyShipNotParkedKeepsGoing` (X 90,500); `CCPeripheralGameTests.theHelmIsAPeripheral` checks the two methods and that the hold is saved. Four fault checks, each caught: never parking, always parking, parking with the holds off, not saving.
- **Known issues:** not seen in the game. The pilot HUD has no row for it (the action bar and the goggles say it). A parked vessel that is moving walks its thrusters every tick, as a piloted one does. Not reviewed by the reviewer agent: one saved boolean, absent meaning off, and one payload value added at the end.
- **Checklist in the game:** fly a vessel, press P ("Parking hold: ON"), get up with Backspace while moving: the vessel brakes to a stop and stops turning without you. Press P again before getting up: it coasts as before. Goggles on the Helm show the hold. Relog: it is still on.

## Helm holds, fix 1: every thruster answers the Helm in the same tick (2026-11-10)
- **Why:** the owner's yes to fixing the Helm's holds before flying SE handling steps 1 to 3. This is the rocking of `helm-match-speed`'s known issue, and its cause is not the one written there.
- **Cause, measured tick by tick on the holds rig (X 89,750, the shove 5 ticks after sitting):** a thruster set its force in its own tick from the throttle it had then. One that ticked before the Helm fired on the Helm's command of the tick before; one that ticked after, on this tick's. The turn hold (`AimController`) asks for exactly the torque that closes the gap in one tick, and with a tick's lag that never settles: the spin swings with a period of six ticks for as long as the hold is on (0.2 to 0.3 radians a second in roll here). Which thrusters lag depends on the order the ship's blocks tick in, so the same ship rocked at one test position and not at another, and a player's ship would by how it was built. With the fix the two rigs give the same numbers to four places.
- **Built:** `ElectricThrusterBlockEntity` and `ChemicalThrusterBlockEntity` (the Ion, RCS and bio engines too, which extend them): `fire()` sets the force and pays for it; `setCommandedThrottle` fires again when the thruster has already ticked this game tick, after giving back what the first firing took (`lastEnergy`, `lastBurn`), so a tick costs what its last command costs and nothing more. Nothing is saved. A Gyroscope already acted on its command at once.
- **Tests (aero):** `theHoldsSettleAShipWhateverItsTickOrder` (X 89,750: the worst spin over two seconds stays under 0.05), `anElectricThrusterToldAfterItsTickFiresOnThat` (X 90,750), `aChemicalThrusterToldAfterItsTickFiresOnThat` (X 91,250). Four fault checks, all caught: no second firing in either thruster (the electric one also brings the rocking back, at 0.33), no giving back in either (40 FE for 20; 500 mB at 2 a tick).
- **Not in this change, measured on the same rigs, next:**
  - *The stall.* Both rigs now end at 0.086 blocks a second with every thruster off (ship-frame drift 0.046, -0.049, -0.054): the take-off waits for all three axes inside `HOLD_DEADBAND`, and just outside it the hold asks for less than a thruster opens for.
  - *Engines answering a turn.* The bow and stern engines' push passes 0.04 blocks off the centre of mass, and `ThrustAllocator` scores a thruster's turn by its direction alone, so a small pitch request opens them (3 to 8 of 60 force here while slowing; with a steadier turn request, both engines against each other for good). A lever weighting in the allocator stops it; tried, not landed.
- **Known issues:** not seen in the game. `theHoldsSettleAShipWhateverItsTickOrder` shows the fault only while that rig's blocks tick thrusters before the Helm, which nothing in the test forces; the two direct tests do not depend on it. Mouse steering loses the same tick of lag on such thrusters, so `debug helm` may read a shorter lag than before. Not reviewed by the reviewer agent: nothing saved, no networking.

## Two older tests that leaned on the lag
- `theMouseStillTurnsAShipUnderFullThrust` turned for 60 ticks at 3 degrees and asked for a nose east of north. A ship that follows the mouse exactly comes half round in that time, nose off east again; the old lag made it turn less, so it passed. It now turns for 20 ticks. Its two engines also push a little under the ship's middle and it has nothing to pitch with, so it pitches over under thrust (before this change too, at half the rate: the lag kept one engine shut half the time).
- `theHelmDebugReadoutSaysWhatHappened` read the trace after 60 ticks. The ship now holds the mouse's rate steadily for the trace's 40 ticks, and a steady spin has no lag to measure. It now reads after 8 ticks, while the spin builds. The trace's line for this case said "the ship has hardly moved"; it now says "the spin has hardly changed, change the turn and ask again".

## Held bodies: a landing on a tilted deck doesn't slide up it (2026-11-09)
- **Why:** the owner landed a Mech on the tour's gravity deck (turned 30 degrees) and was pushed up the slant. Reproduced in the client at the exhibit: in the Mech's last flying tick vanilla's collision stops the fall into the slope one axis at a time (its y speed zeroed) and keeps the rest of the approach (z +0.15), and the frame that takes it a tick later carried that as a slide of about 0.4 blocks up the slant before ground friction stopped it. Not the roll: the roll was 0 throughout.
- **Built (the owner's answer: keep only real sideways speed):** `ThrusterFlight.travel` remembers the speed each flyer asked for before collision, for one tick (`askedSpeed`), and `Holds.relativeSpeed` gives a new hold that speed when the body flew the tick before. A straight landing stops where it lands; a body landing while it strafes still slides as on the ground.
- **Tests:** `HeldPlayerGameTests.aBodyTheFrameTakesFromFlightKeepsTheSpeedItAskedFor` (X 324,200: the speed bent by hand as vanilla bends it, since a test player's flight doesn't meet a ship as a client's does; fault caught), `aMechStandsStillOnASlantedDeck` (X 323,800) and `anEngagedMechLandsOnASlantedDeckAndIsHeld` (X 324,000), the owner's case on the server. Client check at the exhibit: landing straight down with thrust held, the Mech settles 0.18 into the deck along its normal and doesn't move along it, where before it slid 0.4 up the slant.
- **Known:** a held body collides with its ship's blocks only, so over world blocks it can sink through them (seen over the showcase floor beside the deck); the owner said fix it (2026-11-09), next PR.

## An orbit outlasts a crash: the restart pair (2026-11-09)
- **Built:** `DebugAttractorGameTests.anOrbitOutlastsACrash` (aero restart pair, batch `attractor_crash`, a fixed spot at X 376,008 past the orbit test's spots). A 3 x 3 iron ship is launched on a 60-block circular orbit round the test black hole (edge 8), the world is saved, the ship flies on 2 s and the JVM halts (`RestartTests.crash`). After the restart Sable wakes it where the save had it; it must go within 2% of the orbit's speed and keep its radius within 5 blocks for 200 ticks. Listed in `.github/workflows/build.yml` (`RestartListedTest`).
- **Measured:** woke at 10.746 b/s of a circular 10.733; radius 59.97 to 60.09. Fault-checked with the speed restore off: it woke at 9.712 b/s (Sable's 90%) and failed.
- `ShipResumeGameTests.aShipRemovedForGoodForgetsItsSpeeds` moved from X 370,008 to 380,008, out of the orbit test's spots (360,008 to 372,408).
- Builds the last of the review's ideas in "A ship that comes back moves as it went (the owner's ask, 2026-11-08)": a crash test for an orbit.

## Tests: the ship-shade test no longer fails on the core's 20-tick update (2026-11-09)
- **Why:** `StationGameTests.aShipOverheadShadesPanelsAndTrackers` failed in a verify ("a Backup Core under a ship charged to 0.001"). A Backup Core adds its sunlight once every 20 ticks of game time, and the test set the core down about 2 ticks before its roof became a ship; when an update fell in that gap the core gained one update's charge under the open sky, and the test asked for exactly zero. About one run in seven.
- **Fixed:** the test reads the core's charge once the roof is a ship and asks that it gains nothing more in the 45 ticks under it (two updates at least), and that it gains again once the ship has moved off. Test only.
- **Seen to fail:** with the core charging by the world's sky light alone (`skyLight` in place of `Sunlight.at`): "charged from 0.0 to 0.0022".

## A ship removed for good forgets its speeds (2026-11-09)
- **Built:** `ShipResume` listens to Sable's `SubLevelObserver` (as `Holds` and `Relays` do). A ship removed for good (`SubLevelRemovalReason.REMOVED`) is queued, and its saved speeds are dropped at the end of the next physics step (`ShipSpeeds.forget`), after every ship is remembered, so a removal in the middle of a step can't be written straight back. A ship that only unloads (`UNLOADED`) keeps its speeds, as before. Before this a removed ship kept its row until 4,096 newer ships pushed it out.
- **Tests:** `ShipSpeedsTest.aShipRemovedForGoodIsForgotten`; `ShipResumeGameTests.aShipRemovedForGoodForgetsItsSpeeds` (aero, X 380,008). Fault-checked: with the drain not forgetting, the GameTest fails with "a ship removed for good kept its speeds".
- Builds the first of the review's ideas in "A ship that comes back moves as it went (the owner's ask, 2026-11-08)": Sable's removal reasons.

## Showcase: walking on a vessel (the owner's ask, 2026-11-08)
- The third new exhibit of the showcase update. **`gravity_deck`** (ships wing, slot 7, `debug/showcase/ships/GravityDeckExhibit`): a 9 x 9 iron deck with a 3-high wall and a ladder on its far edge and a Gravity Generator in a near corner, assembled uncharged and turned 30 degrees toward the visitor; its own view looks down onto it from above the near edge. One Creative Energy block beside the generator turns its field on. Chest: the energy block and Create goggles.
- Its check: one vessel, one uncharged generator, the ladder aboard, and the deck turned 30 degrees. Fault caught: the turn left out. Checked in the client: the first view showed the deck's underside, so it leans the other way now, with the view raised.
- **Rule change (owner, 2026-11-08):** the full CI (`tools/ci-local.sh`) runs after every fifth code merge, not every third (`CLAUDE.md` rule 8, `HANDOFF.md`, `docs/testing.md`, `docs/machine.md`).

## Showcase: solar power (the owner's ask, 2026-11-08)
- The first of the showcase update's new exhibits (the owner's answers: new exhibits, then fresh pictures, the page at its old link, and a PDF).
- **`solar_power`** (factory wing, slot 18, `debug/showcase/factory/SolarExhibit`): three touching Solar Panels lighting a Hull Lamp they touch, and a Solar Tracker and a Mk II, each on two shafts to a stressometer. No motor: sunlight runs it as soon as it is built. Chest: Create goggles.
- Checked in the client: the lamp is lit, and the stressometers read 16 RPM and 256 SU, and 32 RPM and 2,048 SU.
- Its check: every block in place, and each stressometer turning along x with its tracker. Fault caught: a stressometer turned the other way.

## Showcase: the Steam Turbine (the owner's ask, 2026-11-08)
- The second new exhibit of the showcase update. **`steam_turbine`** (factory wing, slot 19, `debug/showcase/factory/SteamTurbineExhibit`): the turbine on two shafts to a stressometer, with a chest over a hopper feeding it. Idle until the ice and Carbon Flakes from the supply chest go in the chest on top. Shares `SolarExhibit.line` with the trackers.
- Checked in the client: with 32 Raw Ice Shards and 16 Carbon Flakes in the top chest, the turbine ran at 64 RPM and the stressometer read 4,096 SU.

## A mined rock pulls less: natural gravity (held bodies 3.4, part 2b, 2026-11-10)
- **Why:** the owner's answer of 2026-11-10 ("Stretch Calls 11-10"): a big rock's field weakens as the rock is mined and ends when the core block is gone.
- **Built:** `space/RockWear`: the share left of each mined rock (0 to 1, keyed by the block its middle lies in; a rock not listed is whole), the new saved and synced level attachment `rock_wear`. `NaturalGravity.samples` gives 128 fixed blocks of a rock, the same every time; `NaturalGravity.left` turns a count of them into a share; `NaturalGravity.worn` scales a field. `NaturalFields.measure` counts the samples and the core block in loaded chunks (never loading one), and `NaturalFields.at` scales each field by its rock's share and leaves out an ended one, on both sides. The server measures every 100 ticks (`MEASURE_EVERY`), for the rocks whose whole field reaches a player in deep space.
- **Rules of `left`:** core block not loaded: what it had. Core gone: 0. Under half the samples loaded: what it had (or 1/128 if it had ended and its core is back). Otherwise blocks there over blocks seen, never under 1/128 while the core stands.
- **Why by sampling:** no one place sees every block that goes (players, Create drills, ramming, nanites, explosions), and a look at the world counts them all, and blocks put back too. 128 block reads per rock near a player every five seconds.
- **Tests:** unit, `NaturalGravityTest` (the samples are the rock's own blocks, the same every time and spread through it; the share by blocks, ended with the core, kept when unseen; a worn field pulls by what is left; `RockWear` keeps only mined rocks and survives its codec). GameTest `NaturalGravityGameTests.aMinedRockPullsLessAndNothingWithoutItsCore`: a small pulling rock of the real world, whole at first; 837 blocks cut from about 1,563 leave 0.48 of its pull; its core gone it pulls nothing; a core put back it pulls again; then the core goes with nobody measuring by hand, and five seconds on the server has seen it for the player near. Fault checks, each "Caught: 1 failed": a gone core keeps the old share (unit); the share always 1 (unit); `NaturalFields.at` not scaling (GameTest, "half a rock pulls 1.0"); the tick never measuring (GameTest, "the server had not seen the core go by itself: 0.484375 left").
- **Known issues:** the pull changes up to five seconds after the block goes, and in steps of 1/128. A rock nobody is near is not measured, so a machine mining a far rock changes nothing until a player comes within its field. The 128 samples can lie a few percent off the true share. A rock a ship rams apart counts like mining; ice that melts leaves water, which counts as still there. A rock only partly loaded is judged by the part seen (once half its samples are), so a giant mined on the near side reads too low until the rest loads. A rock whose middle lies outside the world's height never weakens. The weakening is linear: half the rock, half the pull.
- **The reviewer (2026-11-10, once, for the saved and synced data):** no bug in the game code; sync checked in NeoForge's sources (`setData` reaches the level's players, and login, respawn and a change of dimension send the level's attachments). Fixed from it: the GameTest left its rock half cut on a kept world (it now puts every block back, on failure too); one unreadable entry in a save dropped every rock's wear (`RockWear.CODEC` now leaves out only that entry; unit-tested, with a far negative key through NBT); `NaturalFields.at` built new fields on every call once any rock was worn (worn cells are now kept per record of wear). Left as known issues: the partly loaded bias and the rock outside the world's height, below.

## Held bodies: a move says which up its box turned to (2026-11-10)
- **Why:** the owner's yes on "Stretch Calls 11-10" to the reviewer's idea of 2026-11-09. When a player's moves came bunched (a server stall) near a point field's middle, the server turned its box to the up of its own last tick, not the one the client used, and sent a correction: a small snap per bunched pair.
- **Built:** `HeldMovePayload` carries `sweptUp`, the up the client's box stood along for the move (null before it has one; the four-argument constructor stays). `Holds.acceptMove` turns the server's box to `HoldRule.claimedUp(claimed, exact)`: the client's up where it is a finite unit vector within `HoldRule.MOST_SWEPT_OFF` (20 degrees) of the server's own, the server's own otherwise. The claim's sweep no longer turns the box a second time (`turnedSweep`): where a turn only half fitted, the server made two tries a move to the client's one.
- **Why 20 degrees:** a sprint a block from a point field's middle turns the up 16 degrees a tick. A false up gains only a lean: the box is swept among the blocks whatever its up, and the next move is measured against the server's own exact up again.
- **Tests:** unit, `HoldRuleTest.theClientsSweptUpIsTakenOnlyNearTheServersOwn` and `HeldMovePayloadTest.aMoveCarriesTheUpItsBoxTurnedTo`. GameTest `HeldPlayerGameTests.theServerTurnsItsBoxToTheUpABunchedMoveSays` (main, batch `held_player_swept_up`, at 326_200): twelve turning moves with the server's exact up refreshed every third, all taken, none sent back; then an up 30 degrees off, not taken.
- **Faults caught:** the server ignoring the claim's up ("did not take the bunched claims"), the 20-degree check removed ("took an up far from its own"), the second turn put back in `turnedSweep` ("did not take the bunched claims").
- **Known issues:** not seen in a client: a real stall is hard to make by hand, and the client's side is one argument. On the face's axis the up is not used (the box stands on the axis on both sides). After the server refuses an up it sends a correction only if the feet differ, as before.
- **The reviewer (2026-11-10, once, as the owner asked):** one bug, fixed: `acceptMove` turned the box before it checked the claim's frame, so a move still on its way from the face a body just left set the up of the new hold's box, with no push, and the first move on the new face snapped. The frame check now comes first; the GameTest sends such a move and the fault (the check put back after the turn) is caught: "a move for another frame turned the new hold's box". Also from it: the taken up is made exactly a unit vector (`HoldRule.unitOr`); the GameTest cleans up before it asserts; `debug held`'s line no longer says "still turning" for a box at its client's up. It found no way for a false up to pass a block, stand where it couldn't, or drift: a lying client can keep its server box leaned up to 20 degrees (eyes about 0.55 blocks aside), no more.
- **Left as it is:** `ModPayloads.PROTOCOL_VERSION` stays "1" though the packet's bytes changed, the project's habit since Phase 2 (decision below). A client on the axis while the server is off it is turned to the axis with a push the client didn't make, as before this change.

## Fix: the mined-rock gravity is back on main (2026-11-10)
- **What happened:** the merge of `helm-cap-dry` (`035bb364`) took 3.4 part 2b off `main` again, 32 minutes after it landed (`3432024f`): `RockWear`, the wear in `NaturalFields` and `NaturalGravity`, the `rock_wear` attachment, their tests, the design doc's line and the note `docs/progress/gravity-mined.md`. The branch's commit (`11d770f1`) sat on `3432024f` but held the tree of an older `main` plus the Helm test, most likely from a `git reset --soft` onto a newer commit than the one the branch was cut from; the checks passed because the code without 2b is whole.
- **Fixed:** the eight files are back exactly as in `3432024f` (the tree the last full CI ran on); nothing else on `main` differed. `main` lacked the feature from 13:52 to this merge; no save was made on it meanwhile.
- **Found by:** the fold, where a grep for the note's ideas in `PROGRESS.md` came back empty.
- **Known issues:** none new; the note `gravity-mined.md` rides with this PR and folds next time.

## Fix: full CI red on 847e14b6, the floor field's sand (2026-11-10)
Full CI on `847e14b6` was red in 1029 s on one GameTest, `GravityGameTests.aFloorFieldBringsThingsDownAndLetsGoWhenOff`: "sand above the floor did not fall onto it". Every other step was green.

- **Cause, as read from the code (not reproduced):** the test put its sand two blocks north of the generator, at Z -2, which is the next chunk. `inEntityTickingArea` waits only for the generator's chunk to tick; the next chunk ticks blocks once its own neighbours are in, and those the test does not force. On a fresh world under a full run they came late and the sand's one scheduled tick was never run. Alone, on a fresh world or an old one, the test passes (tried both), so the fix was not seen to turn a red run green.
- **Fix:** the sand stands in the generator's chunk (Z +2), and the test asserts so. Test-only; no game code changed.

### Known issues
- The next full CI run is the real check of this fix. If the test fails there again, the cause is another one: look first at whether the generator lit within the two ticks before the sand's scheduled tick.

## Client checks: Mag Boots, the module, the goggles option (2026-11-10)
Seen in the headless client on `ab79d8ba`, the three checks the stretch's PRs left open.

- **X and boots on an iron floor:** a full Mech standing on world iron blocks. X shows "Thrusters: OFF" and `debug held` reads "held by the world's own frame, face up, by its Mag Boots; pull 100% of normal, standing yes"; the DOWN mark shows beside the hotbar. X again shows "Thrusters: ON" and lets go.
- **The Mag Boots module:** a preset Drone on the same floor is not held and X does nothing for it. After `body fit @s void_reclaimer:mag_boots` (it goes in the hull's utility mount) X switches the thrusters off and it is held the same way.
- **The goggles option:** Mods, Void Reclaimer, Config, Client Settings, HUD shows the row "Goggles readout at the Helm" as the last one, OFF.
- Not seen: boots on a ship's deck in the client (the GameTests cover a spinning deck on the server), a pushing field, a box field, spin gravity.

## Known issues (Mag Boots in the client)
- A Mech whose feet were half a block over the floor was not taken when X switched its thrusters off: the boots reach 0.35 of a block (`Holds.BOOTS_REACH`), and with the thrusters off the body can no longer fly down to the floor. It drifts until X is pressed again.

## Debug: `debug rockwear` (2026-11-10)
The owner's pick for the stretch's spare item ("Stretch Calls 11-10b"). `debug rockwear` lists each big rock whose gravity field, whole, reaches you, nearest first: about how many blocks it has, where its core block is and how far, how far its field reaches, whether the core block is there, gone or not loaded, the share left on record (`RockWear`), and its pull where you stand, worn and whole. With none in reach it says so and how many mined rocks the level has on record. It reads the record and the core block only; it measures nothing.

- `NaturalFields.readout`, `debug rockwear` in `ModCommands`, the row in `docs/debug-commands.md`.
- Test: `NaturalGravityGameTests.aMinedRockPullsLessAndNothingWithoutItsCore` now also reads the readout for the half-mined rock (core's place, "core block there", the share, the pull) and the ended one ("core block gone, 0% left"). One fault caught: a readout that ignores the record.

## HUD: a switch for the goggles readout at the Helm (2026-11-10)
The owner's answer on "Stretch Calls 11-10b" (goggles: hidden while seated, plus a config switch). Create's goggles readout stays hidden while the player sits at a Helm; the new client option `hud.gogglesAtHelm` ("Goggles readout at the Helm", off by default) shows it there again.

- Files (workflow rule 2's list, written here because the stretch was unattended): `ClientConfig.GOGGLES_AT_HELM`, `HiddenLayers.hiddenAtTheHelm` (now takes the option), `ConfigNames`, the generated lang, `docs/design/ui.md` ("Hiding a layer").
- Test: `HiddenLayersTest` also checks that the option brings the readout back. One fault caught: a rule that ignores the option.
- Not seen in the client: the option's row on the config screen.

## Gravity Generator G2: the box shape (2026-11-10)
Held bodies plan, Track G2. A plane field can be a box instead of a sphere: width and depth across the face the generator stands on, centred on it, and height out of that face, each 1 to `gravityMaxRadius`, in the generator's own frame, so a ship's box turns with it. Point mode stays a sphere.

- **By hand:** a sneaking wrench swaps sphere and box; a sneak-click steps all three sides of a box together. **By computer:** `getShape`/`setShape("sphere"|"box")`, `getBox`/`setBox(width, height, depth)`.
- **Power:** by the box's floor, width times depth over four where a sphere has its radius squared; the height is free.
- **Words:** the readout and goggles say "radius 16" or "box 4 wide, 6 high, 12 deep".
- **Code:** `GravityField.Box`, `boxAxes`, `inBox`, `pullBox`, `boxReach`, `fePerTickBox` (pure); `GravityFields.Field` gains `box` and `holds`, and its `radius` is the sphere that holds the box (what `FieldIndex` sorts by); the generator saves `box`, `width`, `height`, `depth` (a save without them is the sphere it was).
- Files (workflow rule 2's list, written here because the stretch was unattended): `space/GravityField`, `GravityFields`, `FieldIndex`, `NaturalGravity`, `station/GravityGeneratorBlock` and `BlockEntity`, `compat/cc/GravityGeneratorPeripheral`, `debug/GravityOverlay`, the lang provider and generated lang, `GravityFieldTest`, `FieldIndexTest`, `GravityGameTests`, `docs/CC_PERIPHERALS.md`, `docs/design/world-and-dust.md`.
- Tests: four unit tests in `GravityFieldTest` (inside and outside each side, the reach holds the corners, the cost, the axes for every facing); `GravityGameTests.aBoxFieldPullsOnlyInsideItsBox` (items inside fall, items past the width and over the height stay, save and client tag, an old save, point mode, the cost, the readout, the sneak-click).
- Faults caught, three of three: `inBox` without the width, `fePerTickBox` without the quarter, a save without the `box` key.

## Known issues (the box shape)
- A sneaking wrench no longer picks the Gravity Generator up, as Create's wrench does for other blocks: the plan put the shape there.
- The debug gravity overlay still draws a box field's rings as the sphere that holds it; its label gives the box's sides.
- Not seen in the client: the goggles line for a box, and a box on a turned ship (only the world's frame is tested; the axes turn by the same pose call as the field's up).
- No GameTest drives the wrench itself or the CC functions; the test calls what they call.

## Gravity Generator G1: negative strength (2026-11-10)
Held bodies plan, Track G1 (the owner's order on "Stretch Calls 11-10b": G1, then G2, then spin gravity). A Gravity Generator's strength now runs from -1 to 1. A negative field pushes: away from the face it stands on in plane mode, away from its middle in point mode. Its "down" turns with it, so a body the field holds stands on the far surface (a plane field's frame is the opposite face). Power is charged by the strength's magnitude. Only a computer sets the strength, as before (`setStrength`); the readout and the goggles show the sign ("strength -50%").

- `GravityField.strength` (-1 to 1), `pullOnly` (a rock's own field never pushes: `NaturalGravity`), `fePerTick` by magnitude, `pull` with a negative strength; `Holds.pulls` turns a pushing plane field's up; the peripheral's and `docs/CC_PERIPHERALS.md`'s words; `docs/design/world-and-dust.md`.
- Saved data: the same `strength` number, now read as -1 to 1. Old saves hold 0 to 1 and read the same.
- Files (workflow rule 2's list, written here because the stretch was unattended): `space/GravityField`, `space/NaturalGravity`, `space/hold/Holds`, `station/GravityGeneratorBlockEntity`, `compat/cc/GravityGeneratorPeripheral`, `GravityFieldTest`, `GravityGameTests`, the two docs.
- Tests: `GravityFieldTest` (the range, the cost, a push where a pull would be, nothing behind a plane or outside the sphere); `GravityGameTests.aNegativePointFieldPushesItemsOut`, `aNegativePlaneFieldLiftsThingsAndHoldsBodiesToTheFarSide` (an item lifted, a Mech held with up DOWN and back to UP at +1), and `aGravityGeneratorKeepsItsSettings` now keeps -1 as the lowest.
- Faults caught, three of three: `Holds.pulls` without the turned up, `fePerTick` without the magnitude, `pull` refusing a strength under zero.

## Known issues (negative gravity)
- Not seen in the client: a body walking a ceiling under a pushing floor field, and the debug gravity overlay's arrows for it.
- With holding off (`gravity.holdBodies` false) a pushing field only pushes; nothing stands under it, since no push is within 30 degrees of world-down unless the generator hangs from a ceiling.

## Helm cap: at the cap the keys only turn the drift (2026-11-10)
- **Why:** the owner's answer on "Stretch Calls 11-10b" to "May a ship that cannot brake across its heading pass the Helm's cap?": no, option (a). That pending decision is closed.
- **Cause, as pinned before:** `underCap` takes the lengthening part out of what the keys ask for, but the turn that is left needs a push against the drift. With those jets dry, missing or weak, the thrusters gave only the other half, more speed across, and the ship settled about a quarter over its cap (127 against 100).
- **Built:** `ThrustAllocator.capShare`, pure: at the cap and over it, it works out the force the thrusters would really give for the keys (through the allocator, with the turn, on top of the holds' and the brake's throttles) and keeps the largest share of the key push at which that force pushes along the drift no harder than with no keys. `HelmBlockEntity` now works out the holds and the brake first and scales the keys by that share. Under the cap nothing changes; a ship with jets all round keeps its whole push across the drift.
- **What a player sees:** a starved or lopsided ship at its cap can no longer be steered by keys its jets cannot answer; it stays at the cap. A ship with strong engines and weak side jets turns its drift at the cap only as fast as the side jets can.
- **Tests:** unit, `ThrustAllocatorTest`: five new (`atTheCapAShipWithJetsAllRoundKeepsItsWholePushAcrossTheDrift`, `...ThatCannotBrakeAcrossItsHeadingGetsNoPushThatAddsSpeed`, `atTheCapStrongEnginesAreHeldToWhatWeakSideJetsCanTurn`, `theBrakeOverTheCapIsNotUndoneByTheKeys`, `justUnderTheCapTheKeysAreNotHeldBackTwice`). Aero GameTest `aShipThatCannotBrakeSidewaysPassesItsCap` turned over and renamed `aShipThatCannotBrakeSidewaysKeepsItsCap`: it now fails over 1.1 against a cap of 1.
- **Known issues:** not flown in the client. The turn keys and mouse are not held back: a ship that turns with its main engines can still gain a little over the cap from them, and the brake takes it off as before.

## Mag Boots 4.2: the Mag Boots module (2026-11-10)
The owner's answer on "Stretch Calls 11-10b" (boots-module: build now with a placeholder dust price, unlocking at First Structure). A **Mag Boots** utility module gives a body without legs, a Drone included, what a Mech has built in: the thruster switch on X, and with its thrusters off its boots hold it to `#void_reclaimer:magnetic` blocks by the same rule (`Holds.bootsPull`).

- **The spec:** `ModuleStats.MagBoots(energy_factor)`, the sixteenth and last field the module codec's group can take, so no split was needed yet; the next spec needs one. `flight/BootModules` finds it (a working section, the cheapest counts); `ThrusterFlight.hasSwitch` is legs or the module, and `switchedOff`, the X key's server side and the boots' cost go through it.
- **The item:** `ModItems.MAG_BOOTS` (tier 1, mass 0.3), its tooltip line, the Replicator recipe at 40 metallic and 30 silicate dust, 60 ticks, from First Structure (**a placeholder price**), its description, the creative tab. The X key now reads "Toggle Thrusters (legs or Mag Boots)".
- **No state, so no CC readout:** the switch is the body's own `FlightSettings.thrustersOff`.
- **Placeholder art:** `textures/item/mag_boots.png` is a copy of the Landing Module's icon.
- Files (workflow rule 2's list, written here because the stretch was unattended): `api/body/ModuleStats`, `flight/BootModules`, `flight/ThrusterFlight`, `network/ToggleFlightSettingPayload`, `space/hold/Holds`, `registry/ModItems`, `registry/ModCreativeTabs`, `body/part/ModuleItem`, the lang and recipe providers and their generated files, `gametest/MagBootsGameTests`, `docs/design/` (`extension-points.md`, `ships-and-stations.md`, `ui.md`).
- Test: `MagBootsGameTests.aBootsModuleGivesADroneTheSwitchAndTheHold`: a bare Drone has no switch and is not held; with the module it is held to iron and pays; a stack carrying the spec with a factor of 4 pays four times; thrusters on or the module out lets go. Two faults caught: no switch from the module, and a cost that ignores the factor. The X key's server side (`ToggleFlightSettingPayload`) has no test of its own for the module.

## Known issues (the Mag Boots module)
- Not seen in the client: a Drone walking a hull deck on its boots, and how it drifts with its thrusters off and nothing under it (it moves by vanilla's rules there, as a Mech does).
- A body whose thrusters are off loses the switch, and so flies again, when its module comes out or its section breaks; putting the module back finds the thrusters still off.

## Mag Boots 4.1b: the boots rule
A body with legs whose thrusters are switched off (X on foot, 4.1a) is now held by its boots to a magnetic block under its feet, where no gravity field holds it: on a ship, a wreck or the world's own blocks. Asked for on the decisions page of 2026-11-10 (boots-key, boots-what, boots-go, boots-cost).

- **The tag:** `#void_reclaimer:magnetic` (`ModTags.MAGNETIC`, a new extension point, in `docs/design/extension-points.md`): our hull, deck, hatch, relic hull, scaffold and portal frame blocks, iron and netherite blocks, the iron trapdoor, heavy weighted pressure plate and anvil, and optionally `c:storage_blocks/iron|steel|nickel|cast_iron`, Create's casings and industrial iron.
- **The rule (`Holds.decide`, `bootsOn`, `bootsPull`, `magneticUnder`):** a field's own rule comes first. A free body is taken feet first by a magnetic block within 0.35 under its box (its middle, sides and corners; more on a tilted deck, where it rests on a corner); a held one keeps its frame while one is within 0.75 under its box or half a block past it (`BOOTS_MARGIN`), so one window or shaft in a hull floor, or sneaking out over an edge, does not throw it into space. They let go when the block goes, power runs low, the thrusters come on, a field takes over, or on a jump (off the ground and rising over 0.2 a tick), which leaves with the deck's speed at that point plus the jump. Fluids never let them go (the owner's note). The pull is normal gravity's.
- **Cost:** config `gravity.bootsEnergyCost`, 0.25 energy a second while they hold a player, charged only once the hold stands (a hold an addon's `Enter` refused costs nothing).
- **No new state:** `Hold.boots` is transient and worked out each tick; `SavedHold` and the network are unchanged.
- **`debug held`** says "by its Mag Boots".
- **Tests:** `MagBootsGameTests.aMechsBootsHoldItToASpinningDeckUntilItJumps` (a deck turning 86 degrees and moving 0.3 blocks a tick: slip 0.0000, never off the deck; the jump leaves rising 0.40 and 0.03 across) and `bootsHoldToMagneticBlocksAndLetGoByTheRules`. Also `bootsTakeTheFaceOfATurnedDeckThatLooksUp` (a deck on its edge: the north face). Nine faults caught: no boots branch, a fluid check, no jump release, no drain, any block instead of the tag, the world's up turned the wrong way into the ship, no margin, the middle only.
- **Review (the reviewer agent, once, as the owner asked):** it found the rule looked only under the body's middle (an edge or one untagged floor block let go into space), a wide body on a steep deck out of reach, and energy charged before a hold could be refused: all three fixed here. Left as known issues: the two below it marked minor.
- **Files:** `registry/ModTags.java`, `datagen/ModBlockTagsProvider.java` and the generated tag, `Config.java`, `space/hold/Hold.java`, `Holds.java`, `HoldReadout.java`, `space/hold/CLAUDE.md`, `gametest/MagBootsGameTests.java`, the design docs. Workflow rule 2's file list could not be asked during the unattended stretch.

## Known issues
- A boots hold taken again from the disk whose block went while it was unloaded holds on for two seconds (the grace a field's hold needs), since nothing saved says it was the boots'.
- A jump is seen by the rise in the player's last move claim; if three or more claims land in one server tick the rise is missed and the jump stays in the hold. Rare in singleplayer.
- Past 45 degrees of tilt a free body is taken on the ship's face nearest the world's up, which is then a side face.
- No test yet for the handover between a field and the boots, or for the drain itself running a body into low power.
- A change of pull (boots taking over from a field, or back) is not sent to the client, as with fields today: until its frame changes the client walks with the pull it first heard.
- Boots take a free body only feet first; they do not wrap round a hull's edge onto another face.
- Not checked in the client yet: the X key press and boots holding on a hull deck.

## Tools: ship.sh stops a squash that undoes main (2026-11-10)
The owner's answer on the page "Stretch Calls 11-10b" (guard: yes, first). Merge `035bb364` once took the mined-rock gravity back out of main: its single commit held an older tree after a `git reset --soft` onto the wrong commit, and every check passed.

- `tools/ship.sh`: after the fetch and before merging main, it counts the lines under `src/main` that the branch removes and that main's last 20 first-parent commits before the branch point added to the same file (lines shorter than four characters are not counted). Over 50, it stops, names the files with the most, and merges and pushes nothing. `SHIP_DELETIONS_MEANT=1 tools/ship.sh ...` says the removals are meant.
- `tools/test_ship.sh`: three new cases (40 landed lines removed lands; 60 stops and names the file; 60 with the variable lands).
- Checked on real history: the incident's branch counts 260; of main's last 40 merges no other counts above 12.
- `docs/debug-commands.md`: both rows updated.

Known limit: it reads only `src/main`, so an older tree that differs only in tests, docs or tools still passes; the squash habit (reset only to `git merge-base origin/main HEAD`, then read `git diff --cached --stat origin/main`) stays.

## Spin gravity 5.1: the pull on loose things (2026-11-10)
Held bodies plan, Phase 5 (the owner's order on "Stretch Calls 11-10b": G1, G2, then spin gravity as time allows), part one of two. A ship turning faster than config `gravity.spinThreshold` throws the loose things inside its bounds outward from its axis: the spin squared times the distance from the axis, up to normal gravity, no Coriolis.

- `space/SpinGravity` (pure): `pull(spin, centre, at, threshold)`. `space/SpinFields.pull(level, at)`: every ship whose bounds hold the place, its angular velocity from Sable's `RigidBodyHandle`, its axis through the centre of mass. `GravityFields.pull` adds it, so `ZeroGravity.update` pushes mobs, items, XP and parked shells. Config `gravity.spinThreshold` (0.1 rad/s).
- Server only. No saved data, no packet, no new extension point.
- Files (workflow rule 2's list, written here because the stretch was unattended): `space/SpinGravity`, `space/SpinFields`, `space/GravityFields`, `Config`, `SpinGravityTest`, `gametest/SpinGravityGameTests`, `docs/design/world-and-dust.md`.
- Tests: `SpinGravityTest` (straight out and growing with distance, four times for twice the spin, a tilted axis, the threshold and the axis itself, the cap); `SpinGravityGameTests.aSpinningShipThrowsWhatIsAboardOutward` (X 335_400: nothing at rest, thrown outward when spun, nothing above the bounds).
- Faults caught, three of three: `GravityFields.pull` without the spin, a pull under the threshold, a pull along the axis.

## Known issues (spin gravity)
- **A body on thrusters does not feel it.** A player's move is its client's, and a client reads no spin pull yet. Part two: the spin from `ShipMotion` history on the client.
- **Nothing is held by it.** A mob thrown to a ring's rim is pressed against it but not held in the ship's frame, so it does not walk the rim as a floor. Part two: a pull for `Holds.pulls` whose up points at the axis.
- "Inside its bounds" is Sable's world-aligned box round the ship: wider than a tilted hull, so a loose item just outside a tilted spinning ship is pushed too.
- Each pulled entity asks Sable for the ships at its place every tick. Not measured on a busy world.
- Not seen in the client.

## Mag Boots 4.1a: the thruster switch on X (2026-11-10)
The first PR of held bodies plan step 4.1 (the owner's answer on "Stretch Calls 11-10b": X toggles thrusters and boots together). The boots themselves come next; this is the switch they hang on.

- `FlightSettings.thrustersOff` (saved as `thrusters_off`, off in old saves, synced with the other toggles) and `ToggleFlightSettingPayload.Setting.THRUSTERS`, which only a body with legs (`Bodies.walks`) can toggle. The action bar says "Thrusters: OFF. You walk, jump and drift." or "Thrusters: ON."
- `ThrusterFlight.switchedOff`: such a body does not fly (`isActive`), cannot engage (`canEngage`) and is never engaged (`engagedNext`), in zero-G too, where it drifts. So in a field's hold Space jumps instead of taking off.
- Keys: `ModKeyMappings.TOGGLE_THRUSTERS` on X in the body's key context; `TOGGLE_RCS_LOCK` moved to the Helm's context, so X at the Helm is still the RCS lock and neither fires for the other. NeoForge's Controls screen marks the two red, as it does Left Alt's pair.
- Tests: `FlightInputTest.theThrusterSwitchRoundTripsAndIsOnForOldSaves`; GameTest `FlightGameTests.aMechSwitchesItsThrustersOffAndADroneCannot` (two faults caught: the check in `isActive`, the legs check in the toggle).
- Not seen in the client yet: the key press itself (the `client-test` skill), with the boots PR.

## Spin gravity 5.2a: a body on thrusters feels it (2026-11-10)
Held bodies plan, Phase 5, the client's half of the pull. A player's move is its client's, and a client has no word of a ship's spin, so 5.1's pull never reached a body on thrusters. A client now reads the spin from the poses it has seen of the ship and pulls its own body with it; the server's rule is unchanged.

- `SpinGravity.spin(then, now, ticks)` (pure): the turn between two orientations as radians a second in the world. `body/ShipMotion.spin(level, ship)`: that over the history this side keeps, up to 20 ticks. `SpinFields.fromPoses` and `turnsOn`: the pull from it, about the point the ship's pose turns on. `SpinFields.pull` uses them on a client. `ZeroGravity.onEntityTick` has every player watch the ships within 64 blocks each tick, so the history is there before the body is aboard.
- Measured, not assumed: a Sable pose's `rotationPoint` is the ship's centre of mass (the test compares the two on a lopsided, tilted deck).
- No saved data, no packet, no new extension point.
- Files (workflow rule 2's list, written here because the stretch was unattended): `space/SpinGravity`, `space/SpinFields`, `space/ZeroGravity`, `body/ShipMotion`, `SpinGravityTest`, `gametest/SpinGravityGameTests`, `docs/design/world-and-dust.md`.
- Tests: `SpinGravityTest.theSpinIsReadFromTwoOrientations`; `SpinGravityGameTests.theSpinReadFromPosesIsTheShipsOwn` (X 335_600: the spin from poses within 2% of Sable's, the turning point within 0.01 of the centre of mass, the pull from poses within 5% of the server's, nothing for a ship with no history). Faults caught, three of three; the third first passed uncaught because the test watched for longer than the history's window, so the test now watches 12 ticks.

## Known issues (spin gravity on a client)
- **Not seen in the client.** The GameTest runs the client's code path on the server's level; nobody has flown a body inside a spinning ship yet. There is no command to spin a ship for a look (see the idea).
- While a ship's spin changes, a client's reading is up to 20 ticks behind the server's, so a body's weight lags for a second after a ring spins up or stops.
- A body still is not held by spin gravity: it flies with weight toward the rim and does not walk it (5.2b).

## Spin gravity 5.2b: held to the rim (2026-11-10)
Held bodies plan, Phase 5, the last part: where no field and no boots hold a body, a spinning ship's pull takes it into the ship's frame with its up toward the axis, so it stands on the rim. Behind config `gravity.holdBodies`, as every hold by rule.

- `SpinFields.at` and `Spun`: each spinning ship's pull at a place, apart (`pull` adds them up as before). `Holds.spinPulls`: a `HoldRule.Pull` per ship, its up the ship's face nearest "toward the axis", its exact up toward the axis.
- `Holds.decide` asks the spin third: a field's rule, then Mag Boots, then the spin. Boots come first so a booted Mech stays on a spinning deck's floor (`aMechsBootsHoldItToASpinningDeckUntilItJumps` still passes). `Holds.refreshUp` reads the spin's pull where no field of the frame reaches the body; `wouldHoldWalking` accepts a spin frame.
- **Only a real spin takes hold:** config `gravity.spinHoldShare` (0.1 of normal gravity; `HoldRule.spinHolds`, a held body kept down to 0.8 of it). Under it the pull only pushes, so a ship turning to steer does not stand its crew on a wall. **A held body keeps its face** while "toward the axis" is within 55 degrees of it (`HoldRule.spinUp`), so it does not flip between faces in a corner.
- No saved data, no packet, no new extension point: the hold carries no mark that it is the spin's.
- **Reviewed once** (the reviewer agent, on the hold rule). Fixed from it: a slowly turning ship took everything aboard (the share above); a body in a corner could change face every tick (the kept face); the spin was looked up for every entity each tick (now only where the rule may take the thing and no field or boots did); a body taken from the disk could go to the spin's face before its field was back (the spin waits out `fieldGrace`). Not fixed: see the client's up below.
- Files (workflow rule 2's list, written here because the stretch was unattended): `space/SpinFields`, `space/hold/Holds`, `gametest/SpinGravityGameTests`, `gametest/HeldHandoffGameTests`, `docs/design/world-and-dust.md`, `HANDOFF.md` (the merge counter).
- Tests: `SpinGravityGameTests.aSpinningShipHoldsAPigToItsRim` (X 335_800): a walled deck spun at 1.5 rad/s takes a floating pig, which ends standing on a wall, and lets it go when spun down. The first version failed for a true reason, not a bug: a pig at rest in the world moves against the spin in the ship's frame (0.15 blocks a tick at 2 blocks out), so with walls on two edges only it slid out between them. The deck now has four walls and the test takes whichever wall the pig meets.
- `HeldHandoffGameTests.aStandingBodyLetGoIsLiftedClearNotKicked` is unchanged and is the test for the share: its deck turns at 0.15 rad/s, over the push threshold, and without the share the spin took the let-go pig again the next tick. `HoldRuleTest.aSpinTakesABodyOnlyWhereItPullsEnough`, `aBodyInACornerOfTheRimKeepsItsFace`.
- Faults caught, five of five: the share off (the let-go test fails), the kept face off (the unit test fails), and the spin branch of `decide` off (the pig is not held), the spin beating the boots (the booted Mech's test fails), the up pointing away from the axis (the pig never stands on a wall). The Gravity, Held, MagBoots and SpinGravity GameTests pass together, 94.

## Known issues (held to the rim)
- **Not seen in the client.** No body has walked a ring yet; there is no command to spin a ship (the `debug spin` idea).
- A body let go inside a ship that spins hard enough (`Holds.release`, a jump off boots) is taken again by the spin the next tick, as a field would take it.
- **The client's up (the reviewer's fifth, open):** `Holds.refreshUp` falls back to the spin's up whenever no field of the body's frame reaches it. On a spinning ship with a Gravity Generator, a client that misses the field at its very edge would tilt a field-held body toward the axis until the next sync. A mark on the hold that it is the spin's would end it; that mark would have to reach the client, a packet change, so it was left.
- In a square room the drift carries a body into a corner, the furthest place from the axis, where it stands tilted 45 degrees against both walls, half a block over its own wall (the test allows it). A round rim has no corner.
- A body at rest in the world is taken with the speed it has, so it slides round the rim against the spin until a wall or friction stops it. True to physics, but a ring with no walls across it may feel like a treadmill.
- Off the middle of a flat wall the exact up tilts toward the axis, so a body's box meets the wall corner first and it stands a few hundredths of a block over it (0.06 in the test at 0.35 aside); the test allows half the body's width by the tilt and 0.05.
- A hold by the spin cannot be told from a field's in `debug held`.

## HUD: BOOTS over the held-down box (2026-11-10)
The owner's answer on "Stretch Calls 11-10c" (boots-hud): a small BOOTS mark while Mag Boots hold.

- The held-down box left of the hotbar reads "BOOTS" in the accent colour, in place of the dim "DOWN", while the body's Mag Boots are what holds it (`client/hud/HeldDownLayer`, `HeldDownMark.label`). Nothing new is sent: the hold's boots mark already reaches the client.
- Files: `client/hud/HeldDownLayer.java`, `HeldDownMark.java`, `datagen/ModLangProvider.java` and the generated lang (`hud.void_reclaimer.held_boots`), `HeldDownMarkTest.theLabelNamesTheBootsWhileTheyHold`, `docs/design/ui.md`.
- **Seen in the client** on `scene boots`: a Mech with Mag Boots fitted (`body fit @s void_reclaimer:mag_boots`), thrusters off over the hull deck, reads BOOTS in the accent colour.
- **In-game check:** `/void_reclaimer scene boots`, a Mech in survival, thrusters off (X) on the hull deck: the box reads BOOTS; inside a Gravity Generator's field it reads DOWN.

## Mag Boots: the pull-in (2026-11-10)
The owner's answer on "Stretch Calls 11-10c" (boots-draw): a gentle pull from about 1.25 blocks for the Drone, scaled up for the Mech and bigger.

- **Reach:** `Holds.bootsDraw`: config `gravity.bootsDrawReach` (1.25, 0 to 16; 0 turns the pull-in off) times the body's scale over the Drone's (0.4), never under the old 0.35 and at most 16. A Mech (scale 1.2) reaches 3.75 blocks. The pure rule is `HoldRule.bootsDraw`.
- **The pull:** a free body with a magnetic block within that reach under its feet is taken into the frame at once and drawn down at 0.3 of the normal pull (`Holds.BOOTS_DRAW_SHARE`); once it stands the pull is whole. An airborne booted hold lasts while the block is within the draw reach. `magneticUnder` now looks at every block of the way down (`HoldRule.depths`), not only the two ends.
- **The client:** the body's own client moves it, so a change of a booted hold's pull is sent in the marks-only word (`HeldStatePayload.onlyMark`), which now sets the pull too.
- Files: `Config.java`, `space/hold/Holds.java`, `space/hold/HoldRule.java`, `network/HeldStatePayload.java` (comment), `MagBootsGameTests.bootsDrawABodyInFromAsFarAsItsSizeReaches`, `HoldRuleTest`, `docs/design/ships-and-stations.md`, the generated config names.

## Gravity Generator: a box field costs by its volume (2026-11-10)
The owner's answer on "Stretch Calls 11-10c" (box-cost: by volume, a tall box costs more). `GravityField.fePerTickBox` now takes the height: the volume to the power two thirds, over four, stands where a sphere's radius squared does. A cube as wide as a sphere costs what the sphere does; any box costs what the cube of its volume does.

- With the default numbers (0.1 FE per radius squared): 8 x 8 x 8 costs 1.6 over the base, 8 x 16 x 8 costs 2.5 (was 1.6), 16 x 4 x 16 costs 2.5 (was 6.4), 32 cubed 25.6 as before.
- Files: `space/GravityField.java`, `station/GravityGeneratorBlockEntity.java`, `GravityFieldTest.aBoxCostsByItsVolume`, `GravityGameTests.aBoxFieldPullsOnlyInsideItsBox`, `docs/design/world-and-dust.md`.

## Debug: `debug spin` (2026-11-10)
The owner's yes on the page "Stretch Calls 11-10c" (read and set). `debug spin` reads the spin of the vessel you are in, or the nearest within 64 blocks, and the spin gravity where you stand; `debug spin <rate> [x|y|z]` sets it turning about one of its own axes (its up when none is named), replacing whatever spin it had and leaving its drift.

- `debug/SpinReadout` (`pick`, `lines`, `set`), the command in `ModCommands`, the row in `docs/debug-commands.md`.
- Test: `SpinGravityGameTests.debugSpinSetsAndReadsAShipsSpin` (X 336_000): a deck at rest reads "not turning"; set to 0.6 over a spin of 0.3 it turns at 0.6 about its own up; the readout's pull is `SpinFields.pull`'s; set about x it turns about x; the nearest vessel is taken from 30 blocks and none from 200. Faults caught, two of two (a set that adds to the old spin; a nearest with no limit).
- No saved data, no packet, no extension point.

## Gravity Generator: built round a Dense Core (2026-11-10)
The owner's answer on "Stretch Calls 11-10c" (aitu) and at the briefing: the plain Gravity Generator needs ONE Dense Core added to today's cost.

- **Recipe:** the Replicator's Gravity Generator now takes 1 Dense Core with its 90 / 60 / 30 / 60 dust and 120 s, still at Starship. No other price changed.
- **Where a Dense Core comes from:** the middle of a big asteroid generated since the Dense Core landed. `tools/reachability.py` counts it among what deep space gives; `docs/reachability.md` is unchanged, `docs/recipes.md` shows the new input, `docs/progression.md` names it in the Starship row.
- **Text:** the Replicator's description line for the generator says it is built round a Dense Core and where one is found.
- Files: `datagen/ModRecipeProvider.java`, `datagen/ModLangProvider.java` and the generated recipe and lang, `tools/reachability.py`, `GravityGeneratorRecipeTest` (new), `docs/progression.md`, `docs/recipes.md`, `docs/design/world-and-dust.md`.
- **In-game check:** at Starship, open the Replicator's Blocks tab: the Gravity Generator lists 1 Dense Core and cannot be queued without one; with one carried it builds and the core is used up. JEI shows the same input.

### Decisions pending (for the owner)
- **A world made before the Dense Core has none in the rocks already generated**, so there a first Gravity Generator means flying to rocks in chunks nobody has loaded yet (or the one-time swap offered in the Dense Core note). Default: leave it; say if old worlds should get the swap.

## Dense Core: the block (2026-11-10)
The owner's answers on "Stretch Calls 11-10c" (dense-core) and at the briefing: a visible Dense Core block at the middle of each big rock; placed, it makes a small free field.

- **The block** (`void_reclaimer:dense_core`, `asteroid/DenseCoreBlock`): dark violet, glows a little, drops itself. A bare hand or any tool breaks it, slowly (hardness 8). It is not in `#void_reclaimer:asteroid_blocks`, so helper drones don't mine it and rock fracture leaves it.
- **In rocks:** every rock big enough to pull (`naturalGravityMinBlocks`, natural gravity on) is generated with one for the block at its middle. The rock's pull still ends when that block is gone, as before. **Old chunks keep plain rock at the middle** and pull as before; only newly generated rocks have a Dense Core to take.
- **Placed:** a sphere of 8 blocks pulling to the block at a quarter of normal gravity, always on, no power (`gravity.denseCoreRadius`, `gravity.denseCoreStrength`). It works on a ship, turns nothing (a point field has no up) and holds bodies by the same rule as a Gravity Generator's point field.
- **How:** `GravityFields` now lists any block entity that is a `GravityFields.Source` (`made()` gives its field or null); the Gravity Generator and the Dense Core are the two. No data, save or packet change: the Dense Core's block entity keeps nothing.
- **No computer peripheral:** it has no state and no actions. **No recipe:** it is found, not made; the Gravity Generator's recipe takes one in the next PR.
- **Placeholder texture:** `block/dense_core.png` (listed in `docs/art/ASSETS.md`).
- Files: `asteroid/DenseCoreBlock.java`, `DenseCoreBlockEntity.java` (new), `asteroid/AsteroidChunkGenerator.java`, `space/GravityFields.java`, `space/NaturalGravity.java`, `station/GravityGeneratorBlockEntity.java`, `Config.java`, `registry/ModBlocks.java`, `ModItems.java`, `ModBlockEntities.java`, `ModCreativeTabs.java`, datagen (block state, loot, tags, lang) and generated data, `GravityGameTests.aDenseCoreMakesASmallFieldOfItsOwn`, `NaturalGravityGameTests.aBigRockIsGeneratedWithADenseCoreAtItsMiddle`, `docs/design/world-and-dust.md`.
- **Checks:** the four gravity suites, 100 tests green on a fresh world; two faults caught (a Dense Core making no field; the generator not placing one). **Seen in the client:** in newly generated chunks the middle of a giant rock (`asteroid locate giant`, `debug rockwear`) is a Dense Core with its block entity; one placed in open space drew an item in from five blocks.
- A new block entity is listed on the level's next tick, so a placed Dense Core (like a generator) starts pulling one tick after it is set. Also: `docs/ponder-catalog.md` lists it as not worth a scene, and `tools/art/asset_list.py` lists its texture.
- **In-game check:** in a new world fly to a big rock, `debug rockwear` for its core block, dig to it: a Dense Core. Take it and the rock's pull ends. Place it in open space and drop an item beside it: the item drifts in.

### Decisions pending (for the owner)
- **The free field's numbers:** 8 blocks, a quarter of normal gravity. Mine; both are config. Default: keep.
- **Any hand breaks a Dense Core** (slowly), where rock needs a drill. Default: keep; say if it should need the drill or a later tool.
- **Old worlds have no Dense Cores** in rocks already generated. Default: leave them (the rocks still pull). A one-time swap of the middle block when a rock is first measured is possible: say if you want it.
- **A rock's Dense Core also makes its own small field** inside the rock, on top of the rock's pull (never over normal gravity). Default: keep, it is one rule for every Dense Core.

### Ideas for the owner
- `GravityFields.Source` could move to the public API so an addon block can make a gravity field. Not done: it is inside `space/` for now.

## Gravity Generator: the field preview (2026-11-10)
The owner's answer on "Stretch Calls 11-10c" (box-cost) and at the briefing: a toggle for a 3D preview of the field, not in the GUI but as phantom blocks in the world, the way the Monolith's ghost print shows.

- **"Show field" / "Hide field"** on the generator's screen, right of the FE line. Shown, the field's skin stands in the world as small translucent blocks: violet where it pulls, amber where it pushes. It follows every change of the settings, and aboard a ship it turns with the ship.
- **What is drawn** (`client/render/FieldPreview`, pure): the cells whose middle is in the field with a neighbour that is not, by the same rules the field pulls by (`FieldPreviewTest.insideIsWhereTheFieldPulls` holds the two together). Over about 3,000 cells the skin is thinned to a cage of lines, doubling the spacing until it fits; a box keeps its twelve edges whole. A field wider than 129 blocks (a raised `gravityMaxRadius`) is sampled every few blocks.
- **Client-only** (`GravityPreviewRenderer`, a block entity renderer): which generators show is this client's own set, nothing saved or sent, off after a restart. No server, save or network change.
- Files: `client/render/FieldPreview.java` (new), `GravityPreviewRenderer.java` (new), `client/screen/GravityGeneratorScreen.java`, `VoidReclaimerClient.java`, `datagen/ModLangProvider.java` and the generated lang, `FieldPreviewTest` (new), `docs/design/world-and-dust.md`.
- **Seen in the client:** a violet half sphere over a floor generator, an amber box of 20 x 6 x 12 at -50%, and a 64-block sphere as a cage of lines from 100 blocks off; the button fits beside the FE line.
- **One fault caught:** `inside` for a box without its floor check fails `insideIsWhereTheFieldPulls` and `aSmallFieldShowsItsWholeSkinAndNothingInside`.
- **In-game check:** place a Gravity Generator, open its screen, press "Show field": a violet half sphere over its face; swap to Box and step the sides, and the cage follows; take the strength under 0 and it turns amber; "Hide field" takes it away.

### Decisions pending (for the owner)
- **The preview is forgotten on a restart, and is yours alone.** It is a client-side toggle for each generator. Default: keep. Saving it on the block (so a computer could switch it, and it survives a restart) would be a small server change: say if you want it.
- **The preview shows the skin as small blocks on a cage of lines**, not every block of the volume: a 64-block sphere is over 70,000 skin cells. Default: keep; the look (size of the blocks, colours, how dense) is easy to change.

## Gravity Generator: one screen (2026-11-10)
The owner's answers on "Stretch Calls 11-10c" (box-sides, box-wrench, strength-hand) and at the briefing: one screen on a right-click.

- **The screen** (`client/screen/GravityGeneratorScreen`): a kit panel with no slots. Rows: Pulls (To itself / Onto its face), Shape (Sphere / Box; greyed with a tooltip while it pulls to itself, since that field is always a sphere), Radius for a sphere or Width, Height and Depth for a box, and Strength from -100% to 100%. Each number has a minus and a plus: a click steps 1 block or 10%, a shift-click 8 blocks or 50%. Under them: On, Dark or Switched off, and the FE it uses a tick.
- **How it talks** (`station/GravityGeneratorMenu`, menu type `void_reclaimer:gravity_generator`): no new packet. The client reads its own copy of the block entity, which the server already sends on every change; a press is a vanilla menu button, so the server checks the player still stands by the block (Sable's reach check, so it works on a ship) and every setter keeps its range. A spectator can't open it.
- **Gone:** the sneak-click that stepped the radius (`stepRadius`, `GravityField.nextRadius`, `RADII`) and the sneaking wrench's shape swap. A sneaking wrench now picks the block up, as Create's does everywhere. The plain wrench still swaps the mode, and the computer API is unchanged.
- **Mine, not asked:** the mode is on the screen too, since a box needs "onto its face" and the shape row has to say why it is greyed.
- Files: `station/GravityGeneratorMenu.java` (new), `client/screen/GravityGeneratorScreen.java` (new), `station/GravityGeneratorBlock.java`, `GravityGeneratorBlockEntity.java`, `registry/ModMenus.java`, `VoidReclaimerClient.java`, `space/GravityField.java`, `datagen/ModLangProvider.java` and the generated lang, `GravityGameTests.aScreenSetsTheGenerator`, `GravityGeneratorMenuTest`, `GravityFieldTest`, `docs/design/world-and-dust.md`, `docs/design/ui.md`.
- **In-game check:** place a Gravity Generator, right-click it; swap the shape to Box and step the sides; shift-click a minus; take the strength under 0 and see loose items pushed away; sneak-use a wrench on it and it is back in the inventory.
- **Seen in the client** at GUI scales 2, 3 and 4: the rows line up, a shift-click steps 8, the strength goes to -60%, the Shape button greys with its tooltip. Fixed there: the state and the FE use met on one line, so the use has its own line under the state. A field at full strength can pull you out of reach of the block, and the screen then closes, as any block's does.
- **Next:** the phantom-block preview in the world, with its toggle on this screen.

## Mag Boots: the wider magnetic tag (2026-11-10)
The owner's answer on "Stretch Calls 11-10c" (boots-magnetic). `#void_reclaimer:magnetic` now also has: the storage blocks of copper, gold, brass and zinc (and aluminum and lead, by the same "every metal storage block"); our Viewport, Viewport Pane, Hull Door, Hull Lamp and Light Strip; and Create's machines.

- **Our own materials, checked as asked:** every `hull/` recipe result not already in the tag was read. All five have hull plating in the recipe, directly or through the Viewport or the lamp, so all five went in. Nothing of ours with glass in it is left out.
- **Create's machines** have no tag of their own, so datagen lists every Create block a wrench turns (`IWrenchable`), one by one, about 190 optional entries, less the cloth and wood ones (sails, belts, water wheels, windmill parts, table cloths, copycats). A datapack can take any out. A later Create's new blocks are not in until the data is generated again.
- Files: `datagen/ModBlockTagsProvider.java`, the generated `tags/block/magnetic.json`, `MagBootsGameTests.bootsHoldToMagneticBlocksAndLetGoByTheRules` (one fault caught, in the generated JSON), `docs/design/extension-points.md`.

## Debug: `scene boots`, and spin gravity seen in a client (2026-11-10)
The owner's answer on "Stretch Calls 11-10c" (scene-boots: yes, with a spinning ring). `/void_reclaimer scene boots` builds three ships (`debug/BootsScene`): a hull deck with a stone strip on its east edge (boots let go there), a Viewport and an iron block set in it; the same deck rolled 90 degrees; and a square stone ring, nothing magnetic in it, turning at 1.5 rad/s with a pig inside. The command says when `gravity.holdBodies` is off, as it does for `frames`.

- Files: `debug/BootsScene.java` (new), `debug/TestScenes.java` (`Scene.BOOTS`), `ModCommands` (the hint), `docs/debug-commands.md`, `TestScenesGameTests.theBootsSceneSpinsItsRing` (one fault caught: a ring that doesn't spin).

**Client check of spin gravity (the first time it was seen in a client), on this scene:** the pig drifts out and stands on a wall of the ring, `debug held` says "by the ship's spin". A Mech put inside with its thrusters on is not taken (as designed: flyers fly); thrusters off (X), it is on the rim within a few seconds, the HUD shows the gravity arrow and "GRAV 0.28 g", the camera stands along the rim's up, and it walks along the rim and round a corner onto the next face, still held. A jump comes back down.

## Known issues (scene boots, spin in a client)
- **A config file written before 2026-11-10 keeps the old spin numbers** (0.1 rad/s and a tenth): a changed default doesn't reach a value already in `void_reclaimer-common.toml`. The test client's file had them (set to 0.25 by hand in the `reclaimer-main` worktree). The owner's own run directory may too: see "Decisions pending".
- `debug spin` read the ring at 1.35 rad/s in the client, steady, against the 1.5 it was given (the GameTest reads it within 0.1 of 1.5 at 300 ticks). Not looked into; the pig or the Mech being taken along may cost the ring some spin, or the first seconds do.
- A held Mech standing still on the rim reads a speed of 0.018 b/t into the floor in `debug held`. It does not move; not looked into.

## ModuleStats: the utility specs split off (2026-11-10)
The owner's answer on "Stretch Calls 11-10c" (specs-split). `ModuleStats`'s codec was full at sixteen fields, so the next module spec had nowhere to go. The seven utility specs (afterburner, lander, deflector, air filter, ion shield, stabiliser, Mag Boots) are now one nested record, `ModuleStats.Utility`, read and written by a map codec: in data each is still a key of the module itself, so no datapack, item or save changes. `ModuleStats` keeps `afterburner()` and the rest, so no caller changed. Room now: nine more utility specs, six more fields on the module.

- Files: `api/body/ModuleStats.java`, `BodyStatsTest.utilitySpecsStayKeysOfTheModuleItself`, `docs/design/extension-points.md`.
- No new GameTest: the module GameTests (Mag Boots, afterburner, lander and the rest) read their specs from data through this codec.

## Spin gravity: the spin mark reaches the client (2026-11-10)
The owner's answer on "Stretch Calls 11-10c" (spin-mark: yes). A hold the ship's spin holds is marked on the server (`Hold.spin`, set by `Holds.decide` beside `Hold.boots`), and both marks now travel in `HeldStatePayload` (one more byte). When a mark changes in a frame that stays, a word of the marks alone goes out (`Holds.syncMark`, `HeldStatePayload.onlyMark`), so a player's own place and speed are not set back. `Holds.refreshUp` takes a hold's up from the spin only with the mark, which closes the reviewer's open finding from 5.2b (a field-held body on a client that misses the field at its edge). `debug held` says "by the ship's spin". The client now also hears `Hold.boots`, which the BOOTS HUD mark will read.

- Files: `space/hold/Hold.java`, `Holds.java`, `HoldReadout.java`, `network/HeldStatePayload.java`, `HeldStatePayloadTest`, `SpinGravityGameTests.aBodyTheSpinHoldsIsMarkedAndItsClientsTold` (X 336_200), `docs/design/world-and-dust.md`.
- Four faults caught (the mark never set; `refreshUp` ignoring it; no mark-only word; the spin bit not written). Gravity, Held, MagBoots and SpinGravity pass, 96. No reviewer run: one byte and one early return.

## Spin gravity: the owner's numbers (2026-11-10)
From the page "Stretch Calls 11-10c" and the briefing after it: the slowest spin that pushes loose things is 0.25 rad/s "for now" (was 0.1), and a spin takes a body onto the rim from a quarter of normal gravity (was a tenth). Both are config defaults (`gravity.spinThreshold`, `gravity.spinHoldShare`); "every spinning ship pulls" and the corners stay as built, to be looked at again after testing.

- `Config`, the lang file, `docs/design/world-and-dust.md`. `aSpinningShipHoldsAPigToItsRim` now spins its deck at 2.5 rad/s (two blocks out that is 39% of normal). The Gravity, Held, MagBoots and SpinGravity GameTests pass, 95.

## Known issues (spin numbers)
- **A pig let go on a deck turning at 0.3 rad/s is kicked** (0.05 blocks a tick off its speed; `aStandingBodyLetGoIsLiftedClearNotKicked` passes at its own 0.15). Seen when that test was tried at 0.3; it is not the spin's pull (far too weak there), so it looks like the lift on letting go meeting a faster deck. Not looked into.
- With the share at a quarter, no GameTest spins a deck between the two numbers any more; the share's own check is `HoldRuleTest.aSpinTakesABodyOnlyWhereItPullsEnough`.

## Big bodies aboard, 6.1a: their boxes stood in a frame (2026-11-10)
The owner's answers on the page "Next Phase Calls 11-10d" (2 of 19): Phase 6 goes first, then G4; build on, the owner flies when they can. This is the first PR of Phase 6. It changes nothing in the game.

- **Finished:** `space/hold/BigBoxes` (pure). `stand` places a big body's hit boxes in a frame's own coordinates: upright along the frame's up, turned about it by the body's yaw there, never pitched or rolled. On a floor it is the turn the body flies level with. `fits` says whether a body stood so is whole inside a field and clear of blocks (touching a deck counts as clear, `CLEAR` 0.0001).
- **Tests:** `BigBoxesTest` (6). Faults caught: the frame's turn left out; the field check left out; the block check left out.
- **Files planned for the rest of 6.1** (rule 2, the owner being away): `Holds.eligible` and `decide` (a parked Frigate or Shuttle), `Holds.sweep` and `worldBox` (several boxes), `HeldMovePayload` only if the body's yaw has to cross, `docs/design/hit-boxes.md`, GameTests in `HeldBodyGameTests`.
- **Known issues:** nothing calls it yet. No in-game check is possible until 6.1b.

## Gravity Generator: a box field costs straight by its volume (2026-11-10)
The owner's answer on the page "Next Phase Calls 11-10d" (`volume`: straight by volume, big rooms far dearer).

- **Finished:** `GravityField.fePerTickBox` charges the volume over sixteen where it charged the volume to the two-thirds power over four. A 4-wide cube still costs what the sphere of its width does and a room 4 high costs what its floor's area did; every doubling of a side doubles the cost. A 16 x 4 x 16 deck: 6.4 FE a tick over the base (it was 2.5). A 32 x 8 x 32 hall: 51.2 (it was 10.2).
- **Tests:** `GravityFieldTest.aBoxCostsByItsVolume`, new numbers.

## Dense Core: it needs a drill (2026-11-10)
The owner's answer on the page "Next Phase Calls 11-10d" (`core-break`: it needs a drill).

- **Finished:** a new block tag `#void_reclaimer:needs_drill` (all asteroid rock and the Dense Core). `asteroid.Drilling` and the tool modules' dig speeds go by it instead of the rock tag, so a Dense Core is untouched by a bare hand, digs at a drill's, laser's or harvester's speed, costs their energy and wear, and drops itself. Helper drones and fracture still go by the rock tag, so they leave it alone as before.
- **Extension point:** the tag is in `docs/design/extension-points.md`; a datapack can add its own blocks to it.
- **Tests:** `MiningLaserGameTests.aDenseCoreNeedsADrillAndComesOutWhole`.
- **Other answers on that page that need no change:** `core-field` (8 blocks at a quarter, as built), `core-old` (only test worlds exist), `preview-save` (client-only), `pull-in` (as built).

## Gravity fields: addons can make them (2026-11-10)
The owner's answer on the page "Next Phase Calls 11-10d" (`source-api`: yes, into the public API).

- **`api/gravity/GravitySource`:** an interface on a block entity, with `made()` (a `Made` from the `point`, `plane` or `box` factories, or null for no field), a box's `Sides`, and the static `add`, `remove` and `changed`. It replaces `GravityFields.Source`, `Made` and `Sides`; the Gravity Generator and the Dense Core implement it, and they behave as before.
- **Held to a generator's limits:** `GravityFields.build` holds any source's strength to -1..1 and its radius and box sides to 0..256, and reads no sides for a point field.
- **Tests:** `GravityGameTests.anAddonsSourceMakesAFieldHeldToAGeneratorsLimits` (a test block entity, not placed, added, changed, emptied and removed through the API alone; strength 5 and radius 10,000 come out as 1 and 256). Without the strength clamp it fails.
- **The api jar:** `GravitySource`'s static methods call `space.GravityFields` in their bodies, so it joins the `ApiReachesTest` list (method bodies only; an addon compiles fine).
- **Row** in `docs/design/extension-points.md`.

### Ideas for the owner
- A `GravityFieldEvent` (an addon changes or cancels a field as it is built) was not added: nothing asks for it yet. Say if you want one.

## Mag Boots: Create's doors, ladders and scaffolding are not magnetic (2026-11-10)
The owner's answer on the page "Next Phase Calls 11-10d" (`magnetic-list`: take out doors, ladders and scaffolding).

- **Finished:** `ModBlockTagsProvider` leaves Create's four doors, three ladders and three scaffoldings out of `#void_reclaimer:magnetic`. Create's two trapdoors stay, as the vanilla iron trapdoor does; our own Hull Door and Scaffold stay (asked for earlier).
- **Tests:** `MagBootsGameTests.bootsHoldToMagneticBlocksAndLetGoByTheRules` now checks a door, a ladder and a scaffolding are out and a trapdoor is in.

## Known issues: the ring's spin reading, narrowed (2026-11-10)
A look in the client at the open note "`debug spin` read the ring at 1.35 rad/s against the 1.5 it was given". No code change.

- On `scene boots` the ring reads 1.500 rad/s, steady, for as long as watched: with its pig aboard, after the pig is removed, and after `debug spin 1.5 z`. A Mech hovering inside it with thrusters on (not held) leaves it at 1.500 to 1.501.
- So the earlier 1.35 came with a Mech taken onto the rim. A body pushes vessels, and a 7-block stone ring is light beside a Mech: the likely cause is the Mech's landing or standing costing the ring a tenth of its spin, which would be the physics as built, not a fault of the readout. **Not confirmed:** in this session the headless client's X key did not switch the thrusters off, so the Mech was never taken.
- To finish it: on `scene boots`, Mech preset, survival, thrusters off, drift to the rim, and read `debug spin` before and after `debug held` says held. If the spin falls at the moment of landing and then stays, it is the push.
- Still open beside it: a held Mech standing still on the rim reads 0.018 b/t into the floor in `debug held`.

### Decisions pending (for the owner)
- **Should a body standing in a spinning ring slow it?** Today a heavy body can (if the reading above is the push). Default: leave it as built. A held body could be made weightless to the vessel that holds it, so a ring keeps its spin whoever boards: say if you want that.

## Big bodies aboard, 6.1a2: the frame's sweep moves several boxes (2026-11-10)
Second PR of Phase 6. It changes nothing in the game: a held body still moves by its one box.

- **Finished:** `space/hold/TurnedSweep` has `sweep(up, body, ...)` and `stands(up, body, ...)` for a body given as a list of boxes (what `BigBoxes.stand` gives), with and without a step, and `shifted`. The list moves, steps and lands as one. The old width-and-height calls run through the same code and build their box from the feet as before, so their numbers are the same to the last bit.
- **Tests:** `TurnedSweepTest`, four new: a body of one box moves as the box does (records equal, at three leans and three step heights); a long body stops where its nose meets a wall; it climbs a slab as one; it stands where any box of it rests. Faults caught: a step taken from where the body began; only the first box moved; only the first box asked whether it rests.
- **Next (6.1b), files planned:** `Holds.eligible`, `decide` (take a parked big body that `BigBoxes.fits`), `sweep`, `stands`, `pushFromWorld`, `worldBox`, `liftClear` (move by `BigBoxes.stand` where the body has boxes), `acceptMove`; GameTests; the reviewer once, as it changes the hold rule and the move claim.

## Held bodies 6.1b, part one: a parked big body moves by its own boxes (2026-11-11)
`Holds.holdParked` holds a big body flat on a face of a ship's frame, pointing the way it pointed (`Hold.yaw`, `BigBoxes.yaw`), and `Holds` then moves it by its several hit boxes (`bigSweep`, `stands`, `pushFromWorld`): no step, walk, jump or climb. The yaw is in `HeldStatePayload` (flag bit 8 and a float, only for a big body) and the saved hold (`yaw`, optional; an old save has none). Bodies of one box take the calls they took before. Nothing in the game makes such a hold yet: the rule (X for every body, a Shuttle that fits) is the next PR.

Tests: `HeldPlayerGameTests.aParkedShuttleRestsAndStopsOnItsOwnBoxes` (X 337_400); `BigBoxesTest.theYawOfAWayIsTheYawThatTurnsTheBodyToIt`, `SavedHoldTest.aBigBodysYawComesBackAndAnOldSaveHasNone`, `HeldStatePayloadTest`.

## Known issues: a parked big body (2026-11-11)
- A parked big body's eyes, its place in a wall check, its lift clear at release and its boots pull still go by its one small entity box (`Holds.eyes`, `inWall`, `liftClear`, `bootsPull`), as a flying big body's entity box is that small box too.
- Its drawn heading and its flying boxes (`BoxCollision.boxes`) do not follow the frame yet: on a turning ship the model and the boxes other bodies meet stay at its world heading while its held boxes turn with the deck. The third PR of 6.1b.
- A held body deeper than a tick's push in a world block is pushed twice on the server for a move claim (once in `acceptMove`, once in the sweep) and once on its client, so its moves are sent back until the overlap is worked off. Not new (the one-box `worldSweep` does the same), but a big hull on a moving ship meets asteroids more often. Found by the review of this PR; its own PR.
- A parked body's boxes are built several times a tick on the server (`Bodies.view` and `BigBoxes.stand` in the push, the sweep and the ground probe). Fine for one Shuttle; build them once per move before the Titan.

## Debug: `debug thrusters on|off` (2026-11-11)
The owner's yes of 2026-11-11. `/void_reclaimer debug thrusters on|off` sets the player's thruster switch (X on foot) without a key, so a client check or a script does not depend on a key arriving. It sets and does not toggle. Listed in `docs/debug-commands.md`; `FlightGameTests.debugThrustersSetsTheSwitch`.

## G4, part one: the Artificial Mass block (2026-11-11)
- `station/ArtificialMassBlock` and its block entity: on Forge Energy (a base of 5 FE a tick plus up to 40 more by the mass set, a 20,000 FE buffer; config `massFeBase`, `massFePerMass`, `massFeBuffer`), lit while it runs, switched off by redstone. Its mass, 0 to 1, is set by a computer (`ArtificialMassPeripheral`: `getMass`, `setMass`, `getPulledMass`, `isOnline`, `isPowered` and the energy reads). A right-click and Create's goggles read it out.
- Printed in the Replicator after Starship for dust (120, 40, 20, 40) and 1 Dense Core: a placeholder price, by the owner's "dust and 1 Dense Core, like the generator".
- Nothing pulls on it yet: that is part two (`pulledMass` is what it will read). Its screen is part three; until then only a computer changes the mass, and a new block is at full mass.
- Placeholder textures: `block/artificial_mass.png`, `block/artificial_mass_lit.png` (the generator's side, darkened and brightened).
- Tests: `CCPeripheralGameTests.theArtificialMassIsAPeripheral`, `MassRulesTest`. Faults caught: redstone ignored, mass while dark, power not by the mass set.

## G4, part two: gravity fields pull a vessel by its Artificial Mass blocks (2026-11-11)
- `station/MassPull`, a new step of the ship layer (after the test black hole's pull, before the speed limit): every running mass block aboard a vessel is pushed where it stands by all the fields that reach it (`GravityFields.at`: every generator's, its own vessel's included, big asteroids' natural gravity, Dense Cores'), added up to no more than normal gravity, by its mass as set. A push off the centre of mass turns the vessel. A vessel without a running mass block is never touched; a mass block in the world does nothing.
- `MassRules.impulse` is the pure maths; config `massKilograms` (10) is what a full block weighs to a field. Measured: a 5 x 5 iron deck with a generator and two mass blocks is 103 kg (about 3.7 a block) and gains 6.21 blocks a second each second in its own field, exactly as worked out.
- The peripheral gains `getGravity()`: the gravity at the block, as shares of normal gravity along the world's axes.
- The mass blocks loaded in each level are kept by `MassPull` (the block entity's `onLoad`, `setRemoved`, `onChunkUnloaded`), grouped by vessel once a tick.
- Tests: `MassPullGameTests.fieldsPullAVesselByItsMassBlocksAndNoOther` (X 341_000 and 341_100; the push, no turn, a vessel without stays put, no push once the mass is set to nothing, the computer's reading), `aFastVesselDoesNotOutrunItsOwnField` (X 341_200; at 29 blocks a second it is pushed every tick), `MassRulesTest.aFieldPushesByTheWeightOfTheMassSet`. Faults caught: the layer's step removed, the mass setting ignored, the impulse's scale.
- **Client check of Held bodies 6.1b (on `fcef5561`, not noted before):** on `scene frames`' 45 degree deck a Shuttle parked (`debug held`: "held by Frames deck, face up, by the hold rule", feet 1.463 above, standing), was drawn tilted with the deck inside its hit-box overlay, and `debug thrusters on` let it go. The four-view photo was too hard to read to confirm the nose's direction from pixels; the GameTest's numbers stand for that.

## Known issues
- **A drive has no top speed of its own.** A vessel's own generator pushes its own mass blocks for as long as both have power, so only the ships' speed limit stops it. Space Engineers is the same.
- **One odd reading, not explained:** with `massKilograms` at 1,000 (a hundred times the default) the test deck hit the speed limit in a tick, and a second later `MassPull.pushed` read zero though both blocks were lit. At the default, and at 29 blocks a second, the push is there every tick (`aFastVesselDoesNotOutrunItsOwnField`). Worth a look if anyone raises the number that far.
- No readout in the game shows what pushes a vessel yet (the goggles show the mass only); a computer's `getGravity` does.
- The block is not an extension point: an addon's own block can't be pulled this way (see the ideas).

## G4, part three: the Artificial Mass block's screen (2026-11-11)
- A right-click opens a screen (`station/ArtificialMassMenu`, `client/screen/ArtificialMassScreen`, menu type `artificial_mass`): the mass on one row with a minus and a plus (5% a click, 25% a shift-click, kept to 0 up to 1), and under it whether it runs, its power and what it uses. Built as the Gravity Generator's is: no slots, the numbers from the client's own block entity, a press as a menu button, never for a spectator, closed for a player out of reach (Sable's check, so it works aboard a vessel).
- The right-click's action-bar readout and its three lang lines are gone; the goggles still read the block out.
- With this, G4 is built by its four answers: fields (every generator's, natural gravity, Dense Cores), the setting (screen, computer, redstone off), power (a base plus by the mass) and the price (dust and 1 Dense Core).
- Tests: `MassPullGameTests.aScreenSetsTheMass` (X 341_300), `ArtificialMassMenuTest`. Faults caught: a spectator opening it, no reach check, the big step.
- Full CI on `a58cafc0` (the fifth code merge): green in 1037 s; written into `HANDOFF.md`.
- **Client check (2026-11-11, on `da58eec6`):** a right-click opened the screen in the test client; two clicks on minus read 90% and "Uses 41 FE a tick", an unpowered block read "Dark" in the caution colour, and `quick.sh gui` found both buttons with no overlaps.

## Known issues
- `StationGameTests.ourScreensStayOpenAboardAStation` has neither the Gravity Generator's screen nor this one aboard its test station; both use the same reach check as the three it has.
- The screen does not show the gravity the block stands in (the client is not sent it); a computer's `getGravity` does.

## Held bodies 6.1b, part three: a parked body points where its deck carries it (2026-11-11)
- `Holds.parkedHeading` gives a parked big body's heading in the world from its ship's pose; `BodyTurning.of` answers with it first, so `BoxCollision`'s boxes, the box overlay and the thrust axes see the body where it stands on a ship that turns or tilts, whatever its view does.
- Drawn the same way: `HeldClient.push` turns by the whole frame and `localLook` gives the parked yaw with no pitch, for the player's own body and anyone else's.
- Let go, it keeps pointing where it stood (`BodyTurning.resume`) and turns to its view at its own rate, on the flying client and in what the server has heard.
- `BodyHeading.of(rotation, nearYaw)` reads a turn back as yaw, pitch and roll (pure; `partWay` uses it).
- Tests: `HeldPlayerGameTests.aParkedShuttlePointsWhereItsDeckCarriesIt` (14 boxes, corners equal on a deck tilted 20 and turned 35 degrees; the heading is heard at release), `BodyHeadingTest.aTurnReadsBackAsTheHeadingThatMakesIt`. Faults caught: `BodyTurning.of` ignoring the parked heading, no `resume` at release, a flipped up in `BodyHeading.of`.

## Known issues: a parked body's heading (2026-11-11)
- A parked body let go while its thrusters stay off (it drifts out of the field) snaps to its view: only a flying body turns from where it stood.
- `BodyTurning.at` (the HUD's nose mark, the photo camera) still answers by the view for a parked body; the body's drawing does not use it while parked.
- The heading is by the ship's pose this tick; between ticks the drawing uses the drawn pose, so the two can differ by a tick's turn on a fast-spinning ship.

## Held bodies 6.1b, part two: X parks a Shuttle where it fits (2026-11-11)
- **X switches any body's thrusters off** (the owner's briefing answer of 2026-11-11). `ThrusterFlight.hasSwitch` is true for every body; what legs or a Mag Boots module give is boots (`ThrusterFlight.hasBoots`), and `Holds.bootsOn` asks that. A body without legs reads "Thrusters: OFF. You drift, and gravity sets you down." and the key is named "Toggle Thrusters".
- **The park rule** (`Holds.decide`, `parkLift`, `flat`, `hasBoxes`): a body with hit boxes whose thrusters are off, or that has no thrust, is parked (`Holds.holdParked`'s kind of hold) in a ship's plane field when its size class says `parks_aboard` and it fits whole: clear of the ship's blocks and the world's and inside the field, where it is or up to half a block higher. It falls to the deck and rides; X again lets it go and it flies. The fit is asked only at the take.
- **`parks_aboard`** is a new optional field of `void_reclaimer:size_class` (false by default; true for the Shuttle), so the Frigate and the Titan are a data line each when their turn comes.
- Tests: `HeldPlayerGameTests.aSwitchedOffShuttleParksWhereItFits` (not held flying, not among posts, parked where it fits, resting, let go switched on, a Ship never held), `FlightGameTests.aMechAndADroneSwitchTheirThrustersOff`, `MagBootsGameTests` (a bare Drone switches off and has no boots). Faults caught: `parks_aboard` false in the Shuttle's JSON, `fits` given no blocks, `hasSwitch` back to legs only.
- Extension rule 7: `parks_aboard` is covered by the built-in Shuttle (true) and Ship (false) in the rule's GameTest; the test pack has no size class of its own with it.

## Known issues: the park rule (2026-11-11)
- The drawn body and `BoxCollision.boxes` keep the world heading the body was taken with: on a ship that turns, a parked Shuttle is drawn (and hits flying things) where it pointed, not where it stands. The next PR makes the heading follow the frame.
- No GameTest covers a body at a field's edge (`parkLift`'s "inside the frame's plane fields" check); the unit test of `BigBoxes.fits` does.
- Not looked at in a client yet.

## Known issues: a Mech on the ring does not slow it (`ring-slow`, 2026-11-10)
The owner's answer on the page "Next Phase Calls 11-10d" (`ring-slow`: confirm first; keep it if it is the push). Checked in the headless client. No code change.

- **What was done:** `scene boots`, the ring's pig removed, a Mech preset in survival put two blocks from the ring's axis, thrusters switched off. The spin pushed it out and the hold rule took it at the rim ("held by Boots ring, face west, by the ship's spin").
- **Result: it is not the push.** `debug spin` read 1.500 rad/s before the Mech was taken, at the moment it was taken, and for a further 50 seconds with it standing there, read every 4 seconds. The 1.35 of the earlier note did not come back, so nothing here confirms that a body boarding the ring costs it spin.
- **So the earlier 1.35 is unexplained.** It may have come from a Mech flown into the ring with thrusters on (a body pushes vessels), which this check did not do. The pending question "Should a body standing in a spinning ring slow it?" has no case behind it for now: a held body standing on the rim did not slow it.
- **Seen beside it:** the Mech came to rest in the ring's corner, 7.7 to 7.8 blocks from the axis and 37° off the face's up, and crept toward the middle of the face by about 0.01 block a second. `debug held` still reads a speed of 0.038 b/t into the face while it stands (the open note of 2026-11-10 had 0.018).
- **The X key is fine.** The last check blamed X. Checked again on a fresh client: with a Mech in survival, X sets `thrusters_off` in the player's flight settings and X again clears it, although "RCS lock" (at a Helm only) and vanilla's "load toolbar" share the key. Why X did nothing in the earlier session is not known; the likeliest cause is a key sent before the world had settled.

### Decisions pending (for the owner)
- **A corner of the square ring holds a body 37° off the face.** It stands and stays, but it looks odd. Default: left as built (a round ring would not have corners).

### Ideas for the owner
- A debug command `debug thrusters on|off` would let a client check or a script switch a body's thrusters without a key, and would not depend on timing.

## Fix: a gravity drive cut out at 30 blocks a second (2026-11-11)
- The "odd reading" of G4 part two, explained: a vessel's own fields are placed once a tick, and its blocks move every physics step, so the fields trail it by up to a tick. At 30 blocks a second (the ships' speed limit) that is a block and a half, and a deck's mass blocks fell out of their own deck field: `MassPull.pushed` read zero from the tick the speed passed 30.0. Under the default limit it only showed at the limit itself, where nothing more could be gained anyway; with `ships` speed limit raised, a drive would have stopped at 30.
- `MassPull` now reads a vessel's own fields where the block stood when they were placed (`lag`), and every other field where the block is now.
- `MassPullGameTests.aFastVesselDoesNotOutrunItsOwnField` now flies for 70 ticks through the limit (it passed 63 of 70 ticks before the fix).  Fault caught: the lag ignored.

## Known issues
- A turn within the tick is not made up for: a vessel spinning very fast reads its own field a tick's turn off.
- Held bodies and mobs aboard a fast vessel read its fields the same once-a-tick way; that is their own code (`space/hold`) and was not looked at here.

## Tooling: the test client runs in a branch's own worktree (2026-11-11)
The owner's ask of 2026-11-11 (#2 of the speed-up ideas): visuals are checked before a merge, not on `main` after it. `tools/client-test/quick.sh` was never tied to `reclaimer-main` in code, only by habit and by which worktrees had the `vrtest` world. `start` now copies the world and `options.txt` (GUI scale 3, which `gclick` counts on) from any checkout that has them when the worktree has none, and refuses, naming the checkout, while another checkout's test client is up: they share display :99 and debug port 5005. Checked by hand in `reclaimer-w2` with its world moved away: copied, in the world after 22 s, a shot taken.

## Tooling: the fold rides in a phase's last code PR (2026-11-11)
The owner's ask of 2026-11-11 (#4 of the speed-up ideas): no separate docs-only PR, with its own verify and landing, just to fold the notes. `SHIP_FOLD=1 tools/ship.sh ...` runs `tools/progress_fold.py` after merging `main` and commits it as "Fold the progress notes" before the checks, so it writes onto `main`'s `PROGRESS.md` and cannot conflict. Workflow rule 6, `HANDOFF.md` and `docs/progress/README.md` say so; only a phase's last PR folds. `tools/test_ship.sh` checks that a plain ship leaves the notes and a folding one folds them in its own commit. Nothing in `ship.sh`'s deletion guard had to change: it counts lines under `src/main` only, and a fold never needed `SHIP_DELETIONS_MEANT=1` (the session notes that said so were wrong). This PR was itself shipped with `SHIP_FOLD=1`.

## Tooling: a GameTest run starts with the config's defaults (2026-11-11)
The owner's ask of 2026-11-11 (#3 of the speed-up ideas). `tools/gametest.sh` deletes the run directory's `void_reclaimer-common.toml` at the start (`run/config`, `run-aero/config`), as it clears entities and ships, so every value is the code's default, as on CI. Before, a toml written under an older default kept the old number (`massKilograms` stayed 1000 after the default became 10, and cost an hour on 2026-11-11), and a test that failed between `Config.X.set` and putting it back left its value for later runs. A restart test's second half (`VR_KEEP_WORLD`) keeps the file; `tools/gametest-warm.sh start` resets it too. A direct `./gradlew` run does not. Checked: a toml edited to `massKilograms = 1000.0` came back as 10 and `MassPullGameTests` passed; both whole suites pass on defaults (1082 and 126).

## Tooling: light jobs beside a heavy one (2026-11-11)
The owner's answer of 2026-11-11: `compileJava`, `compileTestJava` and `fastTest` get a lock of their own and may run beside one heavy job. `tools/light.sh ./gradlew TASKS` holds `/tmp/void-reclaimer-light.lock` (one light job at a time), never waits for the heavy lock, and refuses anything but those tasks, `classes` and `testClasses`: a property, an unknown task, a bare `./gradlew` or a script. `tools/test_light.sh` (run by `tools/verify.sh` when either file changes) checks what passes, what is refused, that two light jobs take turns and that a held heavy lock does not hold one back. `docs/machine.md` has the rule.

## Tooling: a warm GameTest server (2026-11-11)
The owner's ask of 2026-11-11 ("implement your ideas, start with #5"). `tools/gametest-warm.sh start|run|status|stop [main|aero] [filter]` keeps one GameTest server up between runs, for iterating only: `tools/verify.sh`, `tools/ship.sh`, `tools/fault.py` and CI still start a fresh server (the owner's answer).

- `-PgametestWarm` (`build.gradle`, both GameTest run configs) sets `void_reclaimer.gametestWarm` and opens a debug port (5006 main, 5007 aero; the client keeps 5005).
- `GameTestWarmMixin` starts the server idle, takes a request file (`<run dir>/warm/request`, one line: the filter), runs the matching registered tests through the server's own `startTests`, prints the usual summary and goes idle where a normal server halts. `GameTestQuickExitMixin` leaves a warm server alone. Nothing changes without the property.
- `WarmRuns` picks tests by filter (it notes each test's class at registration, as a test function carries none), and between runs removes test players, loaded entities, forced chunks and ships, then waits for the chunk count to hold for 10 ticks. An entity an earlier run left in an unloaded chunk is refused when it loads (each entity is marked with its run's number).
- `run` compiles, swaps changed classes in through `jdb` as `quick.sh swap` does, and says when a change needs a restart (a new or renamed method or field, a mixin).
- Measured on the Omen: start 13 s; `MassPullGameTests` 1.5 s warm, 3 to 5 s with a swap, against about 30 s cold; `StationGameTests` 6 s; the whole main suite 149 s (no gain: use it for a class or a test).
- Checked by hand: the same class twice; a method body broken (`MassRules.impulse`), caught without a restart, restored, green again; a filter matching nothing; both suites. Unit tests: `WarmRunsTest`.

## Known issues: the warm GameTest server
- The mod's static state and saved level data are not reset between warm runs. Run twice, the whole main suite failed 2 of 1082 the second time and `StationGameTests` 1 of 28: `anOutboxLoadsTheChunkItsShellIsIn` (a shell is looked for once a session), `factory_run_assembly` and `aShipsHullShadesABodyFromTheSun` ("no sun in the open"), each time on every later run. The tool says to confirm a failure cold. The last two have no known cause yet.
- `git checkout` is refused in a worktree while its warm server runs (the guard hook): stop it first.

## Debug: `debug mass` (2026-11-11)
The first of three debug aids the owner asked for on 2026-11-11. `debug mass` (`debug/MassReadout`) lists every loaded Artificial Mass block by its vessel: the vessel's mass, how many blocks run, what pushed it at its last physics step, and each block's place, state, mass and the gravity it stands in, read exactly as the pull reads it (`MassPull.felt`, new, beside `MassPull.loaded`). Blocks in the world are listed apart as pulling nothing. Tested inside `fieldsPullAVesselByItsMassBlocksAndNoOther` (the pulled deck listed with two blocks in normal gravity and a push of two, the plain deck not listed); two faults caught (the gravity read without the vessel's lag, the push left out). Not yet seen in the client. It was also the real PR the new tools were timed on (`docs/testing.md`).

## Tooling: several faults in one run (2026-11-11)
The owner's ask of 2026-11-11 (#6 of the speed-up ideas). `tools/fault.py "main A" F old new -- "unit *T" G old new -- ...` runs its faults back to back, each put back before the next goes in, so one `tools/heavy.sh` holds the lock for them all and no other job slips in between. Every fault is checked against its file before the first runs; each prints under a heading, a last line counts them, and the exit status is the worst (not caught over proved nothing over caught). One fault alone behaves as before. `tools/test_fault.py` covers the splitting and the exit status; tried on three real faults (two unit, one GameTest).

## Debug: a Shuttle parks in `scene frames` (2026-11-11)
The third of three debug aids the owner asked for on 2026-11-11. The two decks' fields in `scene frames` reach 24 blocks (they reached 8), so a Shuttle switched off over a deck is inside the field whole and parks, with no `/data merge` on the generator first. So that no field reaches another's, the decks moved from 24 and 48 blocks east of the cube to 40 and 96 (`FrameScenes.DECK_AT`, `SPINNER_AT`), and the view stands further back. `theFramesSceneHoldsItsPigs` also checks the two fields' radius (one fault caught: the radius back at 8); its check that the generators stay full now allows for a tick of each one's own spend, which at radius 24 is over the old 50 FE. Seen in the client: all three in view from the scene's own viewpoint; a Shuttle (`body preset @s shuttle full`, `/tp @s 23624.5 204.0 20003.5`, `debug thrusters off`) reads "held by Frames deck, face up, by the hold rule ... standing yes" in `debug held`.

## Goggles: the gravity an Artificial Mass block stands in (2026-11-11)
The second of three debug aids the owner asked for on 2026-11-11. The mass block's goggles (and Jade) gain a line, "Gravity here 100%": how strong the gravity where it stands is, as a share of normal gravity, whether it runs or not, so a builder sees a gravity drive work without a computer. The server reads it exactly as the pull does (`MassPull.felt`) and sends it in the block's update tag (`gravity`, in hundredths), once a second and only when it or the stored energy changed; it is never saved. Tested inside `fieldsPullAVesselByItsMassBlocksAndNoOther` (the line reads 100% on a deck in its own field, a client-side copy loaded from the update tag has 100, the saved tag has no `gravity`). Two faults caught (the tag sent with 0, the line drawn with 0). Seen in the client: a mass block set in the world inside `scene frames`' tilted deck field reads "Gravity here 100%" in the goggles and in Jade, and `debug mass` lists it with gravity (0.00, -0.71, -0.71), which is also the first look at `debug mass` in a client. Full CI ran before this PR: green on `cdce6b7d` in 1038 s.

## `debug hold <targets> park` (2026-11-11)
The owner's yes on the "Stretch Calls 11-11" page: a debug command that parks a body without the thruster switch or a deck's field.

- `ModCommands`: `debug hold <targets> park` calls `Holds.holdParked` in the nearest ship's frame, up being the ship's up, at normal gravity. It says "Parked N".
- It does not ask whether the size class parks or whether the body fits, so a Ship or Titan can be seen parked before the rule allows it.
- `HeldPlayerGameTests.debugHoldParkParksABigBody`; fault-checked by sending `park` down the plain hold.
- Listed in `docs/debug-commands.md`.
- This is the fifth code merge since the last full CI: the full run on `main` follows it.

## `tools/fault.py --warm` (2026-11-11)
The owner's yes on the "Stretch Calls 11-11" page: a fault check on the warm GameTest server, for iterating only.

- `tools/fault.py --warm "main FILTER" FILE OLD NEW ...` sends `main` and `aero` faults to `tools/gametest-warm.sh run`; `unit` and `restart` faults in the same list run cold as before.
- It refuses, before anything runs, when no warm server is up or when a fault is not a class under `src/main/java` (a mixin, a data file, generated JSON): a running server takes only a changed method body. A fault the server then cannot swap in "proved nothing" (exit 3).
- After each fault the files are put back as always, and `tools/gametest-warm.sh swap` (new: compile and swap, run nothing) puts the good classes back into the server. If that fails it says to stop and start the server.
- It prints that the fault check before a ship is run cold. `tools/ship.sh` and `tools/verify.sh` are unchanged.
- `tools/test_fault.py` covers which faults go warm and which files are refused.
- Tried on a real warm server (2026-11-11): a doubled `MassRules.impulse` was caught by two `MassPull` tests in seconds, and the next warm run of the class passed again, so the swap back works.

## `GravityFieldEvent`: an addon can change or cancel a gravity field (2026-11-11)
The owner's yes on the "Stretch Calls 11-11" page: an event fired as a gravity field is built.

- `api.event.GravityFieldEvent` (cancellable): level, source block entity, ship id or null, and the field as `GravitySource.Made`, which `setMade` replaces. Posted from `GravityFields.build` for every source that makes a field, after the checks that its ship is there; the result is held to a generator's limits as before.
- A handler that throws is logged once per place thrown and the source keeps its own field.
- `GravityGameTests.aListenerChangesOrCancelsAFieldAsItIsMade` with a listener in `TestEventListeners` (it answers only for the source at `FIELD_AT`).
- `docs/design/extension-points.md` has the row.

## `api.gravity.PulledMass`: an addon's block can be a pulled mass (2026-11-11)
The owner's yes on the "Stretch Calls 11-11" page: a pulled-mass interface in `api.gravity`, like `GravitySource`.

- `api.gravity.PulledMass`: `pulledMass()` plus the static `add` and `remove`. `MassPull` keeps and pushes any block entity that implements it; `ArtificialMassBlockEntity` is now one of them and nothing else about it changed.
- `debug mass` lists an addon's mass with its pulled mass ("running" while it has any).
- `MassPullGameTests.anAddonsPulledMassPullsItsVesselHeldToOneBlock`: an unplaced test block entity aboard a deck, through the API alone.
- `docs/design/extension-points.md` has the row; `station.MassPull` joins the classes the api reaches (in method bodies only, so an addon compiles).

## The Artificial Mass screen shows "Gravity here N%" (2026-11-11)
The owner's answer on the "Stretch Calls 11-11" page: the goggles' line is on the block's own screen too.

- `ArtificialMassScreen`: a fourth line under the state, from the same synced `gravityPercent()` and the same lang key as the goggles; the panel is 11 pixels taller (95).
- Like the goggles' line it can be up to a second old on a client.
- Client-only; seen in the test client inside a deck's field in `scene frames` ("Gravity here 100%", the same as the goggles' panel beside it); the panel has no overlaps (`quick.sh gui`). No automated test: the number's sync is covered by `MassPullGameTests`.

## Artificial Mass costs two Dense Cores (2026-11-11)
The owner's answer on the "Stretch Calls 11-11" page: the Artificial Mass block's Replicator recipe takes two Dense Cores, not one.
Its dust (120 / 40 / 20 / 40), time and milestone are unchanged. The Replicator's description says "two Dense Cores".

- `ModRecipeProvider` (`replicator/artificial_mass`), the generated recipe and `docs/recipes.md`.
- `ArtificialMassRecipeTest` reads the generated recipe; fault-checked by putting the count back to 1 in the generated JSON.
- `docs/design/world-and-dust.md` states the price.

## The warm server resets what a stop resets (2026-11-11)
The owner's yes on the "Stretch Calls 11-11" page: make the three tests that failed on a second warm run pass. All three do, and both whole suites now pass run after run on one warm server (main twice, 149 s and 133 s; aero three times; before, aero failed four tests on its second run).

- **Per-session state:** as each warm run begins, `WarmRuns.reset` calls every listener of the server's stop in the mod (the 15 classes in `WarmRuns.SESSION_STATE`: `Outboxes`, `Links`, `Stations`, `ShipCrash` and the rest) with an event made on the spot. The event is never posted, so Sable and Create hear of no stop. `WarmRunsTest.everyListenerOfTheServersStopIsResetBetweenWarmRuns` fails when a class gains such a listener and is not listed. This is what `anOutboxLoadsTheChunkItsShellIsIn` needed (`Outboxes.SETTLED`); checked with `tools/fault.py --warm`: without the call the test fails on its second run.
- **Ships left unloaded:** a ship whose chunks unloaded before its run ended was not there to be removed, and Sable brought it back with its chunks in the next run, where it shaded a player (`aShipsHullShadesABodyFromTheSun`, "no sun in the open") or held another test's ship name. `WarmRuns` now marks each ship with the run it was first seen in and removes one from an earlier run as soon as it is back. `aShipsHullShadesABodyFromTheSun` also removes its hull at its end, as every ship test should.
- **`factory_run_assembly`** failed for a reason of its own: a flag in its generator's closure, set once for the server. The run now clears it when it starts.
- No production code changed: `WarmRuns`, its mixin's one call, two tests and the docs (`gametest` skill, `docs/testing.md`, `docs/debug-commands.md`).

## Known issues: the warm GameTest server (2026-11-11)
- A ship from an earlier run can be in the world for one tick before it is removed; a test that looks for ships in that tick could see it. Not seen in seven whole-suite runs.
- Statics with no stop listener, saved level data and a test's own statics are still not reset. A warm failure is still confirmed cold.

## Space Ball: a plan (2026-11-11)
The owner's "Yes, plan it" ("Just a small test toy and debug tool"): the plan is at the end of `docs/design/plans.md`, in three steps (the entity, `debug ball`, GameTests). Nothing is built.

## The warm server's weight (2026-11-11)
The owner's answer on the "Stretch Calls 11-11" page: a warm GameTest run is light while it only runs tests, heavy when it has to compile first.

- `tools/gametest-warm.sh` takes its own lock. `run` and `swap` take the light lock (`tools/light.sh`'s) when no source, resource or build file is newer than the last compile for that server, and skip Gradle; otherwise they take the heavy lock (`tools/heavy.sh`) and compile. `start` takes the heavy lock while the server comes up; the lock is free again once it waits for requests.
- `tools/gametest-warm.sh weight [main|aero]` prints which lock a run would take now.
- `tools/heavy.sh` gives its command `VR_HEAVY_HELD=1`, so the script wrapped in it does not wait for the lock it is under.
- A source edited while a light run waited for the light lock ends the run with "run it again" rather than compiling under the wrong lock.
- `tools/test_warm_weight.sh` (in `tools/verify.sh`) runs a copy of the script in a made-up checkout: what is light, what is heavy, and which lock each asks for.
- The guard is untouched: it still refuses to start another heavy job while a warm server is up.
- Tried on a real server (2026-11-11): `start` 13 s under the heavy lock; a run with nothing changed was light, 2 s; after a touched source it was heavy, 4 s with the compile, and light again after.

## HUD: marker labels from every layer keep apart (2026-11-11)
- Every marker layer (stations, the death mark, the way home, the dust cloud, relics, wrecks and shells, ore) places its label through `HudKeepOut.label`, which keeps the labels drawn this frame and steps a new one a line clear of them. Before, each layer only knew its own labels, so a wreck's, a shell's and a station's labels at one edge drew over each other at small GUI sizes.
- The stepping is the pure `KeepOut.label` (`KeepOutTest`, three new tests; two faults caught: a label that does not move, and one that turns back up after a top piece moved it down).
- Seen in the test client at all eight GUI sizes (`quick.sh hud`): an Anchor's, a station's and a wreck's labels on one spot stack a line apart, at the centre and at the right edge; two frames in a row place them the same.

## Known issues
- Marker labels can still draw over Jade's box at GUI 427 and 320 wide: the placer does not know that box (`JadeClearance` is separate).
- The "Anchor Hadar" label over a distance number was not shot again; it is the same kind of overlap and should be gone.
- Three or more marks on one spot give a stack of labels with the marks themselves still on top of each other.

## HUD: marker labels go under Jade's box (2026-11-11)
- `JadeClearance` claims Jade's box each frame as a labels-only box (`HudKeepOut.claimForLabels`), and `HudKeepOut.label` keeps labels out of it as it does out of the top pieces. Marks themselves stay on their targets: only the text moves. This closes the known issue the label fix before it left open.
- The filter is the pure `KeepOut.fresh` (`KeepOutTest.aLabelsOnlyBoxMovesLabelsAndLeavesMarksAlone`; two faults caught, one each way).
- Seen in the test client at all eight GUI sizes, looking at a Station Anchor with three far marks behind the box: no label on the box.

## Known issues
- A label pushed under Jade's box at GUI 427 and 320 wide can land on Create's goggles tooltip beside the crosshair, which is Create's and claims nothing.
- A mark (the 7 px shape) can still sit on Jade's box, by choice.

## HUD: Create's goggles readout shrinks on a small screen (2026-11-11)
- The second half of the owner's ask of 2026-11-11. On a GUI under 520 px wide at GUI scale 2 or more, Create's goggles readout is drawn a whole GUI-scale step or two smaller, about the crosshair (`client/hud/GogglesFit`: a scaled pose round the `create:goggle_info` layer between NeoForge's layer events; nothing of Create's is touched). The steps are `OverlayFit`'s, as for Jade's box.
- Seen in the test client on the eight-size sheet, wearing goggles and looking at a Station Anchor: two thirds at 427x240, half at 320x240, sharp, beside the crosshair; full size at 640 wide and up. Half size at 480x270 is by the unit test only: the limit was moved after the sheet so the readout shrinks where Jade's box does.
- `OverlayFitTest.theGogglesReadoutShrinksUnderGui520Wide`; one fault caught (a narrower usual width).

## Known issues
- The readout's real size is not known, so a short readout shrinks on a small GUI as a long one does.
- At GUI scale 1 nothing shrinks: there is no sharp size under it.

## HUD: Jade's box shrinks on a small screen (2026-11-11)
- The owner's ask of 2026-11-11. A Jade box over half the GUI's width or a third of its height is drawn one or two whole GUI-scale steps smaller, about its centre line (`client/hud/OverlayFit`, used by `JadeClearance`). Whole steps only: the pixel font blurs at any other size. At GUI scale 1 nothing changes.
- Seen in the test client on the eight-size sheet, looking at a Station Anchor (a box 285 GUI px wide): full size at GUI 640 wide and up, half size at 480x270 and 320x240 (GUI scale 2), two thirds at 427x240 (scale 3). Sharp, centred, the frame round the text.
- `OverlayFitTest` (4 tests); two faults caught (the height limit dropped; a box that never fits left at full size).
- Full CI ran on `21ef19e8`: green in 1032 s. `HANDOFF.md` has it, and the counter starts again at 1 with this PR.

## Known issues
- Jade's own "auto scale" still applies on top; the two multiply.
- The test client's player drifts about 1.4 blocks a second in `vrtest` whatever the dampener says, which spoils a HUD sweep that needs a block in the crosshair; a barrier box with the block as one wall holds it. The cause was not looked for.

## Debug: `debug still` holds the test player where it is (2026-11-11)
The owner's yes of 2026-11-11 to an idea from the HUD work: the `vrtest` player drifts about 1.4 blocks a second, which spoiled HUD sheets and needed a barrier box.

- `/void_reclaimer debug still`, `debug still on|off` (`debug/DebugStill`): the server keeps who is held and tells the client (`DebugStillPayload`); the client skips the held player's travel at the head of `LivingEntityTravelMixin`, so there is no thrust, drift, fall or walking, whatever body it wears. A `/tp` still moves a held player. A login tells the client how things are, and a logout lets go.
- GameTest `debugStillStopsAndHoldsAPlayer` (the command flips, stops the player, `on` and `off`); fault-checked.
- Seen in the test client: a Mech thrusting at about 0.5 b/s stopped dead on `debug still on`, did not move with W held for two seconds, and flew again after `off`.
- Listed in `docs/debug-commands.md`. `HANDOFF.md` gets the running decisions page's link.

## Known issues
- The drift itself is not explained: in this session the bare test player did not drift at all in two four-second readings, before any body preset. It may come with a scene or a body; `debug still` hides it either way.

## Natural gravity: under a tenth of a rock left, its field ends (2026-11-11)
The owner's answer on the running decisions page (`g-hollow-rock`): "Under a tenth left, the field ends". Before, a rock mined down to its core still counted as a field at 1/128 of its pull.

- `NaturalGravity.left`: a share under `END_SHARE` (0.1) is 0, so the field ends and a body walking on the rock floats free. Blocks put back past a tenth start it again. A rock seen less than half keeps what it had, an ended one too (it used to come back at 1/128).
- Unit tests in `NaturalGravityTest` (a bare core, 12 and 13 of 128 samples, an ended rock on half a look); fault-checked.

## Holo displays: an addon may replace a built-in picture (2026-11-11)
The owner's answer on the running decisions page (`v-holo-api`): "Let an addon replace a built-in picture (last one wins, with a log line)".

- `HoloRenderers.register`: a second renderer for a mode id replaces the one before it instead of failing the load, and logs which class replaced which. It holds for an addon's own modes too.
- Unit test `aSecondRendererForAModeReplacesTheFirst`; fault-checked. `docs/design/extension-points.md` and the event's Javadoc say so.
- The client-only API types stay in `com.voidreclaimer.api` (that box was not ticked).

## Mag Boots: no trapdoors, Hull Door or Scaffold in the magnetic list (2026-11-11)
The owner's answer on the running decisions page (`b-magnetic`, 2026-11-11): "Take out trapdoors, the Hull Door and our Scaffold".

- `#void_reclaimer:magnetic` (`ModBlockTagsProvider`) no longer holds the iron trapdoor, Create's trapdoors (`framed_glass_trapdoor`, `train_trapdoor`), our Hull Door or our Scaffold. Our hatches stay: the answer named trapdoors, and the page listed hatches apart.
- GameTest `bootsHoldToMagneticBlocksAndLetGoByTheRules` reads the four; fault-checked by putting the iron trapdoor back in the generated tag.
- `docs/design/extension-points.md` says so.

## Artificial Mass: dearer to run, and the goggles say which way it pulls (2026-11-11)
Two of the owner's answers on the running decisions page (`m-cost` "Dearer to run", `m-goggles` "Add which way it pulls").

- **Cost:** `massFeBase` 5 to 10 and `massFePerMass` 40 to 80 FE a tick, so a full block uses 90 (was 45). Config defaults only: an install that already wrote its config keeps the old numbers.
- **Goggles and Jade:** "Gravity here 100%, pulling down" (`ArtificialMassBlockEntity.pullFace`): the nearest of the block's six faces to the pull it feels; no direction under half a percent. The face rides in the update tag beside the strength and is never saved.
- GameTest `fieldsPullAVesselByItsMassBlocksAndNoOther` reads the line on the server and on a client's copy; fault-checked (the tag sending no face).

## The Mech's basic body is in its data, with a Mk II core (2026-11-11)
The owner's answer on the running decisions page (`h-mech-preset`, option c): the plain Mech preset's Mk I core could not run its
own tier 2 limbs, so a limb taken off would not go back on, in a Mech Remote Shell too.

- `Chassis.withBasicBody`; datagen (`ModDatapackProvider.mechBasicBody`) gives the Mech chassis a `basic_body`: its basic sections,
  the rotor arm on `back`, and a Mk II core. A Mech shell unfolds from that data (`RemoteShellItem.bodyOf`), so a datapack can
  change it. `BuiltinBodies` stays free of item stacks (unit tests load it without registries).
- `Bodies.presetCore` gives the Mech a Mk II core, so `body preset mech` and the data agree.
- GameTest `RemoteShellGameTests.theMechsBasicBodyIsInItsDataAndTakesItsLimbsBack`: the data's body, the shell's body and the preset
  are the same, and every limb taken off may go back on.
- The Mech shell's price went up by the difference between a Mk II and a Mk I core, so scrapping a shell gives no gain:
  parts 190/130/30/55 to 215/150/40/70, reduced 140/95/20/40 to 160/110/30/50, premium 235/160/35/65 to 265/185/50/85; cheap unchanged.

## Wordings from the running decisions page (2026-11-11)
Two small text changes the owner asked for on the running decisions page, in one PR since both are one line of lang.

- **Config screen** (`v-config-names`): the `ship` section reads "Helm" and `ships` reads "Vessel physics" (were "Vessel" and "Vessels"); their comments say "The Helm." and "Vessel thrusters and physics.". The keys in the file do not change.
- **Station Anchor** (`i1111-anchor-jade`, "Shorten them"): its sneak-use line reads "Left Shift + Right Button: preview" (was "... shows what it would gather"), so Jade's box and the goggles readout are narrower.

## Held bodies: the player's lap round an asteroid, and the look kept over an edge (2026-11-11)
The lap test the plan's step 3.2e still owed, with a player. Writing it found a fault, fixed here.

- **GameTest** `HeldWorldGameTests.aPlayerWalkingRoundAnAsteroidKeepsItsLook` (batch `held_world_player_lap`, X 333,400): a Mech on foot on a rock seven blocks across, a point field at its middle, looks east and level and holds forward. It walks over the edge, down the east face, under the rock, up the west face and back onto the top. Every tick its look is level across its box's up within 1°, and at the end it is within 1° of east laid across its up (0.006° measured).
- **The fault:** going over to another face makes a new hold, and the new hold began with no look in the frame. The world view stood still for that tick while the box turned (1.9° at each edge at walking pace, so about 7° a lap), and on the server the look stayed lost. `Holds.keepLook` hands the old hold's look to the new one, measured about the new face, in the server's rule and in the client's handling of the server's word. Another frame's hold still starts with none.
- Fault-checked two ways: without `keepLook` ("lost its look going over an edge"), and without the carry after a move ("did not stay level").
- `HANDOFF.md` and the plan now say 3.2d, 3.2e and 3.3 are on main; next is 3.4, which waits for the owner.

## Known issues
- The client's side of `keepLook` is the same helper but no test drives it: a lap walked in the game is still worth a look (the camera should not hitch at a rock's edge).

## Roll speed: 180 degrees a second, and by the gyros (2026-11-11)
The owner's answer on the running decisions page (`h-roll-rate`): faster, as Space Engineers feels, and scaled by the body's gyros.

- `FlightPhysics.ROLL_SPEED` is 180 degrees a second (was 90); `FlightPhysics.rollPerTick` is the pure rule: the roll speed, and no
  faster than the body turns. A big body's turn is its turn rate (its Gyro Stabilisers) over its mass, so its gyros set its roll
  as they set its turn: a Shuttle now rolls at its full 120 (was held to 90), a Frigate at 45, a Titan at 15.
- The config key is `flight.rollSpeed` (was `rollRate`), so a config file written under the old default takes the new one.
- Space Engineers, looked up: a small grid may spin at up to 360 degrees a second and a large one at 180, reached by gyro torque
  against mass. We differ: no spin-up, so the lower number.
- Unit test `FlightPhysicsTest.aBodyRollsAtTheRollSpeedAndNoFasterThanItTurns`.

## Known issues
- Not felt in the game yet: the roll keys want a hand on them. Fly a Drone and a Shuttle and roll.

## CC track: the owner's answers, in the plan (docs only, 2026-11-11)
`docs/design/ships-and-stations.md` now records the owner's CC answers from the running decisions page: the list's order 1 to 18, the
T14 runs the track first; both our data cores and shards and CC's treasure disks carry old scripts; a few are broken on purpose;
shipped Lua is tested by a GameTest with a real computer and by a unit test on CC's Lua VM; and what a Helm does when its flying
script stops (the dampener holds, or it coasts) is a setting on the Helm. No code.

## The top-centre stack keeps left of the map, and its lines wrap (2026-11-11)
The owner's answer on the running decisions page (`i1111-top-centre-map`): wrap the line.

- `HudSlots.topCentreBand` takes where the top right corner starts (the signal bars, the Signal Mapper's map; `width(mc)` on each
  layer, at the corner's HUD scale): the band moves left just enough to clear it, and sits between the meter and the map when it
  can clear only one.
- `HudPiece.centredIn`: a weather or Ore Prospector line wider than the band wraps onto up to three centred rows; past that it is
  cut as before. The pieces are still made once a tick, now also keyed by the band's room.
- Unit test `HudSlotsTest.theTopCentreKeepsLeftOfTheTopRightCorner`. Seen in the test client at all eight GUI sizes, with a
  pretend 70 px map to force the wrap at 320 x 240: two centred rows, Jade's box moved under them.
- **`hud NAME marks`**: a new state in `tools/client-test/hud_setup.txt`: the station scene, a full Mech, a Mech shell, `debug still`
  and a fixed place, so marks and labels stay put across the sweep's eight sizes (`docs/debug-commands.md`).

## Known issues
- **A mark's label can sit on the goggles readout.** The `marks` sweep shows "WRECK 97269 b" drawn over the goggles' box at the
  small GUI sizes: labels move out from under Jade's box, not from under the goggles readout. Open since 11-07 (marker-label overlaps).
- A real map beside a long storm line was not seen together in the client: the Signal Mapper and the Storm Scanner share the Mech's
  one sensor mount, so `body fit` puts on one or the other.

## Warm GameTest server: `--twice`, and a reset hook for tests' own statics (2026-11-11)
Two ideas the owner said yes to on the running decisions page (`i1111-warm-twice`, `i1111-warm-hook`).

- `tools/gametest-warm.sh run [main|aero] [FILTER] --twice` runs the same tests two times over on the one server and then lists which passed once and failed the second time (they lean on what their own first run left), which failed once only, and which failed both times.
- `WarmRuns.onBegin(reset)`: a test class registers a reset for its own statics from its static initializer; every reset runs as each warm run begins (`WarmRuns.resetTests`, one that throws is logged and the rest run). The two "once per run" flags (`EARLIER_RUNS_CLEARED` in `AeronauticsGameTests` and `RuinedEarthShipGameTests`) use it. Unit test `aTestsOwnResetRunsAsEachWarmRunBegins`.
- `docs/debug-commands.md` and the `gametest` skill say so.

## The mass block's screen says which way it pulls; shorter station lines (2026-11-11)
The owner's second round of answers on the running decisions page.

- **`n1111b-pull-words`: "Show the direction on the screen too."** The Artificial Mass block's screen reads "Gravity 100%, pulling
  down" (`screen.void_reclaimer.artificial_mass.gravity_toward`, shorter than the goggles' line so it fits the 160 px frame), from
  the face the server already sends for the goggles (`ArtificialMassBlockEntity.pullFace`).
- **`n1111b-anchor-line`: "Shorten the others too."** No words were given, so these are mine: "Assembled: 4 of 2000 blocks" (was
  "of up to"), "Not assembled: up to 2000 blocks" (was "Not a station yet: ..."), "Replicator 1.5× within 8 blocks" (was "The
  Replicator works 1.5× as fast within 8 blocks"). The Station Core shares the lines, so its readout is shorter too.

## Known issues
- The mass block's screen line was not looked at in the test client: by the font's widths "Gravity 100%, pulling south" is about
  140 px in a 160 px frame. Open the screen in a field and read it.

## The second round of running-decisions answers (2026-11-11)
The owner answered the last 19 rows of the running decisions page. Two asked for changes, both landed (`5d1cd269`); two are asked back above; the rest keep what is built. The page now holds six open rows, all from this stretch. Full CI was green on `e4c9ead7` in 1037 s.

## Fix: a scrapped or killed shell stays a wreck after a crash (2026-11-11)
The last open link bug of the 2026-11-06 review. `Wrecks.scrap` saved the owner's list at once ("wreck") while the shell's chunk waited for an autosave. A crash in between brought the chunk's shell back whole under a list that said wreck, whenever the chunk held the shell (no outbox, or an outbox already seen in one save): the picker would not offer it and the Replicator took its jobs for gone, until the next level save with it loaded, or an order, corrected the list.

- **The fix:** a scrap now ends with `Links.salvaged(shell)`, as a salvage in part does: the wreck's link number goes up by one and its copy goes in the outbox, marked as made, before `Links.saveNow`. After a crash the chunk's shell is an old copy: `Outboxes` rebuilds the wreck and the old copy goes (`BodyHost.restore`, or its own check through `Links.replaced`). No new save field.
- **A parked shell killed by a command** (`BodyHost.die`) had the same fault one step later (found by the reviewer): nothing is saved at the kill, but the next link, wake, salvage or scrap anywhere saves the whole list. It gets the same line.
- **Also better:** a shell scrapped while its wake's outbox was still there used to be rebuilt through `Wrecks.make(host, true)`, which leaves out issued parts; it is now rebuilt as the wreck it was (read from the code, no test of its own).
- **Tests:** the restart pairs `aScrappedShellStaysAWreckAfterACrash` and `aKilledShellStaysAWreckAfterACrash` (both in the CI matrix): a shell through two level saves, wrecked, the list saved, crash. Afterwards the chunk alone is seen to hold the one old shell; then the owner joins, and there is one wreck, its sections counted once, the list still saying wreck. Faults: without either `Links.salvaged` line its pair fails ("no newer copy of the wreck is in the outbox"; the first version of the test said "came back as a SHELL").
- **Reviewed once** by the reviewer agent (saved data): no bug in the fix; its findings were the `die` case, the test's unproven precondition and wording, all taken in.

## Known issues
- A shell's wreck rebuilt from its outbox after a crash drifts (`Outboxes.rebuild` calls `Wrecks.setDrifting` for every made outbox), though a scrapped shell's wreck otherwise stays still. It was already so for a wreck salvaged in part; now any scrap followed by a crash does it. The outbox does not say whose wreck it was or how it moved. Left as it is.
- If the owner's snapshot can't be written (`Links.saved` returns null), a scrap is as before this fix, and the log line says "stays where they are", which is wrong for a scrap.
- Of the 2026-11-06 review's link and helper bugs, still open after this: helper drones serving chests on ships or in another dimension (a design call), a miner that may eat a base's rock (suspected), and the death card bypassing the signal (a design call).

## Compact Gyro: a utility module that speeds a Drone's or Mech's roll (2026-11-11)
The owner's answer on the running decisions page (third round, row `n1111c-roll`): "A gyro module for the Drone and Mech too (new part)".

- **Item `compact_gyro`, "Compact Gyro":** a utility module, tier 1, mass 0.15, no minimum size, `Stabiliser(turn_rate 0.05, roll_speed 90)`. Replicator recipe beside the Mag Boots.
- **`roll_speed`** is a new optional field of the module component's `stabiliser` spec (default 0, so every existing module and datapack reads as before). `BodyStats.rollBoost` sums it over the worn modules, fading with the wear of each one's section, as `turn_rate` does.
- **Roll:** `FlightPhysics.rollPerTick(rollSpeed, rollBoost, turnPerTick)` is `min(min(rollSpeed + rollBoost, 2 x rollSpeed) / 20, turnPerTick)`. A Drone or Mech with one gyro rolls at 270 degrees a second instead of 180. A big body still rolls no faster than it turns, so there only the gyro's small turn rate counts.
- A new field rather than `turn_rate`: the Rotor Arm already has a turn rate, so reusing it would have changed every Drone's roll.
- The roll runs on the client and is neither saved nor synced (the server checks only speed), so there is no server check to change.
- The tooltip says "Roll +90° a second on a Drone or Mech" under the turn-rate line.
- Datagen put it in the `artifact_bases` item tag by itself, as every module is.
- Tests: `FlightPhysicsTest.rollGyrosSpeedASmallBodysRollUpToTwiceTheRollSpeed`, GameTest `aCompactGyroRollsASmallBodyFaster` (a Drone and a Mech take it, the boost is 90, the roll is half as fast again, a worn section gives less). Fault checks: dropping the boost from `rollPerTick`, and dropping the `rollBoost` sum from `BodyStats`.

**Placeholder art:** `textures/item/compact_gyro.png` is a copy of the Gyro Stabiliser's icon; it has no body model (listed under "Missing module models").

## Known issues
- Not seen in the client: the tooltip line and the feel of a 270 degree roll.

## Compact Gyro: the tooltip seen in the client; the new size class waits on its questions (2026-11-11)
- **Seen in the headless client:** the Compact Gyro's tooltip reads "Utility module · Tier 1 · Mass 0.15", "Turn rate +0.05", "Roll +90° a second on a Drone or Mech". That closes the tooltip half of the gyro entry's known issue; the feel of a 270 degree roll is still the owner's to try.
- **A new size class above the Mech** (the owner's answer of 2026-11-11, row `n1111d-titan-mech`: "A new class above the Mech instead, and the Titan stays a ship"): no code. Its 14 questions (name, size, role, rank, how the body is made, art, walking, turning, hit box, decks, unlock, shell and Core Kit, the Titan, when) are the second section of the running decisions page, rows `n1111g-*`.

## Fix: a ship the portal's far side can't assemble takes its crew along (2026-11-11)
A bug from the mod review of 2026-11-06 (`ShipPortalTravel`, after a failed assembly). A crossing takes the ship apart, sets its blocks beyond the far gate and asks Sable to assemble them. When that returned nothing, the code logged a warning and stopped: the ship was gone, its blocks lay loose in the other dimension, and the crew, already taken off their seats, floated where the ship had been.

- **Now** the crew is moved to their spots on the loose hull all the same, and each gets a red chat line: "The vessel came through the portal in loose blocks. Assemble it again." No seat, name, cooldown or velocity is given, since there is no ship to give them to.
- **Test seam:** `ShipPortalTravel.UNASSEMBLED_FOR_TESTS`, a set of ship names whose far-side assembly fails on purpose. Only the GameTest adds to it; there is no other way to make the assembler refuse a ship that fits.
- **GameTest** `aShipTheFarSideCantAssembleTakesItsPilotAlong` (aero suite, its own batch `ship_portal_loose`, X 118,000): the ship is gone in space, none arrives, the three stones, the Helm and the chest's 7 diamonds lie before Earth's gate, and the pilot stands at the loose Helm. It holds Earth's gate chunks (loose blocks in an unheld chunk came back as generated) and clears the landing spot before and after, because every ship arrives at Earth's one gate and a failed run's loose hull blocked the other crossing tests. Fault check: putting the early `return` back fails it with "the pilot stayed behind".

## Known issues
- Whether Sable's assembler ever refuses a ship that fits is not known; the fix covers it if it does.
- A crew member standing on the hull lands on loose blocks under Earth's gravity; not seen in a client.

## HUD: top-centre lines wrap onto two rows at most (2026-11-11)
The owner's answer on the running decisions page (`n1111c-top-wrap`): two rows at most, not three.
- `HudPiece.centredIn` wraps a weather or Ore Prospector line onto a second centred row; a line that would need a third is cut with "..." as before the wrap (`HudPiece.MAX_CENTRED_ROWS`). Right of the hotbar a line still wraps onto three (`MAX_ROWS`): the answer was about the top centre.
- Unit test `HudShortFormsTest.aTopCentreLineWrapsOntoTwoRowsAtMostAndIsCutPastThat`, fault-checked.
- Docs, riding along: the owner's Colossus answers (the size class above the Mech) in `docs/design/body.md`, `docs/design/hit-boxes.md` and the build order in `docs/design/plans.md`. No code: it is built after the approved work.
- `HANDOFF.md`: code merges since full CI: 3.

## Fix: one Spire at work per sector
- The mod review (2026-11-06, "Two Spires in one sector both pay", confirmed) found that each tower checked only whether its sector was already restored. Two towers in one sector could both charge, and both paid a catalyst and two tanks for one sector.
- **The rule:** a Spire refuses to start while another tower in its sector is charging or pulsing. The refusal is the new outcome `SpireBlockEntity.Start.SECTOR_BUSY`, which reads "Another Spire is restoring this sector" in chat and the goggles, and `"sector_busy"` from CC's `pulse()`. The other towers come from `Spires`' list (towers in loaded chunks, not saved), and each is read live, so a stale row never holds a sector. A start lists its tower at once (`Spires.note` in `tryStart`), so a second tower asked in the same tick is refused.
- **A tower already charging** when another one pulses keeps its full charge and waits, paying nothing (reclaimer's call, 2026-11-07: keep the charge rather than drop it). This happens when it started while the first tower's chunk was unloaded. The goggles read "Charged: waiting while another Spire restores this sector", and CC has the new `isWaiting()`. When the pulse ends, the sector is restored and the held charge ends unpaid, as before. If the pulsing tower is broken first, the held charge pays and fires. When two towers are both charging, the first to finish pays and pulses, and the other waits.
- **Reviewer agent** (opus, high; gameplay logic): (1) a tower whose frame falls mid-pulse dropped off the list, so a second tower could pay: taken, a pulsing tower stays listed (`Spires.note`) and a pulse counts by the sector it restores; (3) a reloaded tower was unlisted until its first tick: taken, `onLoad` lists it; (4) a debug pulse naming no sector held the sector: taken, it holds nothing now; (5) the generated lang was stale: `runData` before landing; (2) and (6) below.
- **Known issue (reviewer's 2):** a pulsing tower whose chunk is unloaded is not seen. A second tower in a loaded part of the sector may then pay and restore it, and the first finishes its paid pulse later for nothing. A saved per-sector claim on the Earth level would close it; that's a save change, so it's left for its own PR.
- `SpireCostGameTests`' eight towers stand in one sector (14) and needn't move: each test charges and takes down its tower within a single tick, so no two are ever at work together.
- Docs: `docs/design/earth.md` (a line after PR 4), `docs/CC_PERIPHERALS.md` (`isWaiting`, `"sector_busy"`).
- Tests: GameTest `SpireCostGameTests.aPulsingTowerWhoseFrameFellStillHoldsItsSector`: a tower whose frame fell mid-pulse still refuses a second tower, and a debug pulse naming no sector holds nothing. Fault-checked three ways, each caught: no refusal at start, no hold of a full charge, and the fallen tower dropped from the list. GameTest `SpireCostGameTests.oneTowerAtWorkPerSector`. While one tower charges, the second is refused. With the first pulsing, the second's charge is held full and unpaid. Once the first is gone, the second pays and fires. Not seen in a client.
## Debug: the `scene ship` ship can roll (2026-11-11)
A bug from the 2026-11-06 review: holding roll at the scene ship's Helm did nothing, with roll authority 0 in `debug helm`.
- **Cause:** the scene, not the Helm. Its eight RCS jets sat round the keel's own line and pushed straight away from it, so none had a lever to roll with. The authority was right to say 0.
- **Fix:** a stub wing each side of the keel with a jet over and under it (`debug/TestScenes.ship`). A world that already has a "Test Ship" keeps its old one: `/sable remove @e`, then `scene ship`, builds the new one.
- **Test:** `StationGameTests.theShipSceneIsReadyToFly` (aero suite) now also sits a pilot and fails unless the Helm has pitch, yaw and roll authority, read through the new `HelmTrace.authority()`. Fault-checked: without the wing jets it reads roll 0.0 and fails.
- **Seen in the test client:** holding E at the Helm, `debug helm` read roll 89.9 degrees a second, authority pitch 83, yaw 77, roll 140.
- Docs, riding along: the owner's second Colossus answer (one box, plus boxes for the arms only) in `docs/design/body.md` and `docs/design/hit-boxes.md`.
- `HANDOFF.md`: the bug is off the review list; code merges since full CI: 4.

## Docs: two questions on the running decisions page (2026-11-11)
- The owner's fifth round on the page is in: the Colossus keeps one box plus boxes for its arms (`docs/design/hit-boxes.md`, "Colossus"), and a vessel that arrives through the portal in loose blocks keeps taking its crew along.
- The review's suspected "a miner may eat a base's rock" is confirmed by reading `HelperDrone.findRock`: any open asteroid rock within `helper.mineRadius` of the mine point is dug, ore excepted. Not changed: what to spare is the owner's call.

## The pilot HUD's far-out row (2026-11-11)
The owner's answer on the running decisions page: two steps, a note at 1,000,000 blocks and a warning at 4,000,000.

- While at a Helm on a ship, off Earth, the rows right of the hotbar gain one over the speed: amber "FAR OUT: COARSE MOTION" (short "FAR OUT") once the largest coordinate reaches 1,000,000, red "TOO FAR OUT: MOTION IN STEPS" (short "TOO FAR") from 4,000,000 (`PilotHudLayer.farOut`, pure, 0, 1 or 2).
- Client config `helmFarOutNote` and `helmFarOutWarning` (0 to 30,000,000; 0 switches a step off).
- The row shares its place with Earth's vertical-speed row: a row each made the pilot's stack overlap the top centre at GUI 320x240 under a boss bar (`HudSlotsTest`), so the tallest stack is as tall as before.
- Tests: `PilotHudLayerTest.farOutIsANoteThenAWarningByTheLargestCoordinate` (fault-checked: the warning step moved, "expected: <2> but was: <1>"); the two short forms in `HudShortFormsTest`.
- Seen in the client with the two limits lowered: the amber and the red row, short forms at that width.
- Full CI is due: this is the fifth code merge since c252c4fd (unless the T14's Spire fix lands first and takes the run).

## Docs: the owner's four answers of 2026-11-11, late (2026-11-11)
- **CC: Tweaked track: code may start.** The owner: "Yes: build the track in the order proposed". The "do not start on code" of 2026-11-08 is lifted in `docs/design/ships-and-stations.md`; the T14 starts at item 1 (computer events).
- **Waking a ship when a body lands on it:** "Wake it, and a landing pushes the ship by the body's mass and speed". Recorded under the ship layer's extras with what Sable offers (`javap`, signatures only): `SubLevelPhysicsSystem.get(level).getPipeline().wakeUp(body)`. Not built yet.
- **The far-out row:** kept as built, the shared row and the words.

## ship.sh: the verify's time limit is a variable (2026-11-11)
- `tools/ship.sh` gave `tools/verify.sh` 400 s; on the T14 a verify takes about 406 s, so a ship died there with nothing failed. `SHIP_VERIFY_TIMEOUT=N` now sets the limit (default 400), and a run stopped at the limit says so instead of "failed".
- Listed in `docs/debug-commands.md` and the script's header.

## A hard landing wakes and pushes the ship (2026-11-11)
The last but two of the ship layer's extras; the owner's answer on the running decisions page: "Wake it, and a landing pushes the ship by the body's mass and speed".

- A held player's body that lands on a ship's deck after a fall wakes the ship (`PhysicsPipeline.wakeUp`, from `javap`) and pushes it the way the body fell (`ShipPush.landed`, called from `Holds.fallAndStep` on the server). The speed is the fall's, worked out from the distance the server swept (`ShipPushMath.landingSpeed`); the push uses the flying body's numbers and posts `ShipPushedEvent`.
- Config `bodyLandSpeed` (10 blocks a second; 0 switches it off): a slower landing pushes nothing, so a jump on a deck, which lands at about 9, is no drive.
- Tests: GameTest `HeldPlayerGameTests.aHardLandingWakesAndPushesTheDeckAndAJumpDoesNot` (a 5 x 5 deck asleep for three seconds: 2.9 b/s after a 10-block landing, nothing after a 1-block one); unit `ShipPushMathTest.aLandingIsAsFastAsItsFallAndNoFasterThanDragAllows`. Fault-checked twice: without the slowest-landing rule "a jump's landing pushed the deck ... 0.6375 b/s"; with the fall's speed zeroed "a hard landing did not push the deck".
- The reviewer agent (once) found four things, all fixed here: a landing on world rock beside the ship pushed the ship (now only the ship's own blocks under the feet count, `Holds.onDeck`); a client could claim a path that built a fall with no time to fall (the speed is held to the pull times the ticks off the ground, `Hold.airSince`; the test's third case, fault-checked: "a fall with no time to fall pushed the deck"); a deadly landing pushed nothing (the push now comes before the damage); an addon could not tell a landing from a hit (`ShipPushedEvent.isLanding()`).
- Known, from the review, not fixed: climbing gives the ship nothing back, so walking off a ledge of two blocks or more, over and over, drives a ship along its down. And a body that flies into a field fast and lands from half a block pushes nothing. The world-rock case and the push-before-damage order have no test of their own.
- Known: the test cannot tell the wake from the push, since Sable cannot be asked whether a ship sleeps. Not looked at in the client.

## Docs: the plan for CC computer events (CC track, item 1)
- Plan only, no code in this PR (the owner's yes to building the track came on 2026-11-11, the page's row n1111j-cc-code, after it was written): `docs/design/ships-and-stations.md`, "CC: Tweaked track", item 1.
- **The finding:** all 25 of our peripherals are CC generic sources, which are never told what computers are attached, so none can queue an event. A real `IPeripheral` would be told, but it replaces the generic peripheral whole, CC's built-in `inventory`, `energy_storage` and `fluid_storage` functions included, which seven of the event blocks have today. So the sources stay and each event block gains `listen()` and `stopListening()`; a detached computer is dropped when the next event finds it gone.
- The plan gives: the shared classes (`ListeningComputers`, `CCEventBridge`), the event's shape, a table of 20 CC events with the event of ours each comes from, the order of eight PRs, the tests, and what the first PR has to prove.
- **Settled by the owner on 2026-11-11 (the page's rows n1111k-cc-event-names and the `listen()` row):** event names keep the `vr_` prefix, and a script calls `listen()` once.
- Checked against CC: Tweaked 1.120.2's API sources (`GenericSource`, `LuaFunction`, `IPeripheral`, `AttachedComputerSet`), not from memory.

## Full CI green on 1996dc40 (2026-11-11)
- Run on the T14: 1959 s, all 27 restart tests, GameTests 471 s, datagen and the Aeronautics suite passed. Two code merges since: the far-out row (9b9a974f) and the landing push (24d4c2ba).

## Ships: a mob's hard landing pushes the deck too (2026-11-11)
The owner's answer on the running decisions page ("Mobs too, with a mass by their size") to the landing push of 24d4c2ba.

- `Holds.fallAndStep` hands every server-side landing on a ship's own blocks to `ShipPush.landed`, not a player's alone. A mob falls through its own tick (`Holds.travel`), so its fall is the server's own sweep and the air-time cap holds as it does for a player.
- `ShipPush.landingMass`: a player's body its own mass; a `Mob` its box's volume in blocks (width x width x height, `ShipPushMath.mobMass`) times the new common config `mobPushMass` (1.0: a cow is 1.1, a pig 0.7, about a Drone); anything else that lives (an armour stand) nothing. `bodyPushMass` 0 still stops every push.
- A shell or a wreck (`BodyHost`) pushes with its body's mass.
- From the review: a mob's landing speed is held to how fast the server really moved it down (`Hold.sweptDown`), so a mob that brakes its fall (a chicken) lands softly; and a fall that something pushed up the frame since the mob last stood (`Hold.powered`: a slime's or magma cube's hop, which the held-jump mixin does not stop, or a knock) pushes nothing. Without that a caged magma cube drove a ship for ever.
- `ShipPushedEvent` holds a `LivingEntity`: new `getEntity()`; `getPlayer()` is null for a mob's landing (documented; `docs/design/extension-points.md`).
- Tests: GameTest `HeldPlayerGameTests.aMobsHardLandingPushesTheDeckByItsSize` (nothing from an armour stand, a cancelled cow or a cow thrown up off the deck; a calf pushes, a cow over three times harder; fault-checked: a zero mass, the mobs-only gate, the powered-fall gate, a mass that ignores size); unit `ShipPushMathTest.aMobWeighsItsBoxsVolume`.

### Known issues
- A mob that walks off a ledge of two blocks or more inside a ship pushes it as a player does (the ledge drive, asked on the running decisions page): a mob farm that drops mobs onto a deck is a small free drive along the ship's down.
- Items, helper drones and armour stands still push nothing.
- The reviewer ran once; its findings are fixed except these, left on purpose: an addon listener written before today that calls `getPlayer()` without a null check would throw inside a mob's tick (no addon uses the event yet; documented); a landing pushes at full strength whatever block it lands on (slime, hay), as a player's does; a rider's mass is not counted.
- No test of its own: `Hold.sweptDown` (a braking mob), a `BodyHost`'s mass, and a held slime's real hop (the test throws a cow instead).
- Held slimes and magma cubes still hop, along the world's up: `Slime.jumpFromGround` never calls the method `HeldLivingEntityMixin` cancels. It moves no ship now, but they hop the wrong way on a turned deck.
## Spire: a pulse holds its sector by a saved claim
- Closes the known issue the one-tower rule left (the reviewer's finding 2 on "Fix: one Spire at work per sector"): a tower pulsing in an unloaded chunk was not seen, so a second tower in a loaded part of the sector could pay as well.
- **The claim:** `terraform/SpireClaims`, a saved level attachment on Earth (`spire_claims`, not synced): one row per sector with a paid pulse under way, naming the Spire block. `Spires.claim` writes it when the pulse leaves (`SpireBlockEntity.start` with a sector), `Spires.release` takes it away when the pulse ends or stops (no profile, no biome) and when the Spire is broken or replaced (`Spires.forget`). The first to claim keeps the sector.
- **Reading it:** `Spires.heldByOther`, asked first by `SpireBlockEntity.otherAtWork`, so both the refusal (`SECTOR_BUSY`) and the held charge (`isWaiting`) honour it. A holder in an unloaded chunk is believed. A holder in a loaded chunk is read live, and a claim it does not bear out (no Spire, or one not pulsing over that sector) is dropped there and then, so a stale claim lasts only until its chunk loads.
- **Saves:** a world saved before this has no `spire_claims` and reads as no claims. A Spire puts its own claim right when its chunk loads (`onLoad`) and once a second while its pulse runs (`syncClaim`): a pulse saved before claims existed takes its sector then, if no other tower holds it; a Spire that is not pulsing over a sector lets go of anything it held. Only a Spire on the planet's ground claims (`RuinedTerrain.onPlanet`), so one in a ship's plot that leaves through the portal cannot leave a claim behind. A row that cannot be read costs that row alone (`ModCodecs.eachOnItsOwn`).
- A charge is still seen only in a loaded chunk. Nothing is paid until a charge ends, and a charge does not advance in an unloaded chunk, so two charges cannot both pay: whichever ends first claims, and the other waits.
- No new CC method: `pulse()` already answers `"sector_busy"` and `isWaiting()` already reads the held charge.
- Docs: `docs/design/earth.md` (the one-tower line), `ModAttachments` (the `spires` comment said "Saved"; it is not).
- Tests: unit `SpireClaimsTest` (one holder per sector, letting go, the save round trip, a bad row costs itself). GameTest `SpireCostGameTests.aPulseHoldsItsSectorByASavedClaim`: a claim from an unloaded chunk refuses a tower and stays; a stale claim on a loaded spot is dropped; a pulse claims, a second claim takes nothing, a sectorless pulse and a broken Spire let go; `onLoad()`, called by hand, takes the sector for a pulsing Spire and lets go for one that is not. `SectorGameTests.aPulseRestoresItsSectorAndStopsAtItsEdge` now also checks the claim is held during the pulse and gone when it ends. The two older tests (`oneTowerAtWorkPerSector`, `aPulsingTowerWhoseFrameFellStillHoldsItsSector`) release the claim first, so they still test the live list. Restart test `aPulseHoldsItsSectorOverARestart` (in the CI list): a tower pays and pulses, the server stops with its chunk unloaded; after the restart the claim is back, a second tower is refused while that chunk is unloaded and again once it is loaded, and starts when the first Spire is broken.
- **Not tested:** the once-a-second re-claim in `tick()`. Ticking a pulsing tower lets the wave change the ground of the test world, which is kept between tests, and the Spire tests avoid that on purpose. The same `syncClaim` is tested through `onLoad` and `start`.
- **Review (the reviewer agent, Opus):** no blocking bug, six findings. Taken: 1, the on-planet guard; 2, the re-claim on tick, and `syncClaim` drops a stale other holder before it claims; 4, `getChunkNow` in place of `isLoaded` and `getBlockEntity`, so reading a claim never loads a chunk; 5, three test gaps; 6, `setChanged()` on the stop for a missing profile. Not fixed: 3, below.

## Known issues
- **A crash can lose a claim** (the reviewer's finding 3). A level attachment is saved only at an autosave or a stop, a chunk whenever it unloads. A pulse that paid after the last autosave, in a chunk that then unloaded, has no claim after a crash until its chunk loads again (`onLoad` puts it back). A second tower started in that sector in between pays too. It needs a crash inside one autosave interval and a second tower straight after; closing it would mean saving the level's data whenever a claim changes.

## CC events, PR 1: the bridge and the Fabricator (CC track, item 1)
- The owner's yes to building the CC track came on 2026-11-11 (the page's row n1111j-cc-code). This is the first code of it.
- **`compat/cc/ListeningComputers`:** the computers that asked for a block's events, by dimension and position. `listen` and `stop` are called from CC's threads and `queue` from the server's, so it is a concurrent map of concurrent sets. A computer no longer attached is found when the next event is queued to it (`NotAttachedException`) and dropped. Emptied when the server stops (it is in `WarmRuns.SESSION_STATE`); never saved.
- **`compat/cc/CCEventBridge`:** on the game bus only while CC: Tweaked is loaded (`CCCompat.Sources.register`). `FabricatorJobFinishedEvent` becomes `vr_fabricator_done`: the block's name on that computer, the recipe's id, and what went into the output as a list of `{name, count}`.
- **The Fabricator** (`FabricatorPeripheral`) gains `listen()` and `stopListening()`. Neither runs on the main thread: they touch only the map.
- Not in this PR: `vr_fabricator_queued`. `FabricatorJobQueuedEvent` fires before the job is paid for and can be cancelled, so it is not yet "a job was queued"; it needs its own moment after the queue.
- No new extension point: the bridge listens to events that are already listed, and nothing registers with it.
- Docs: `docs/CC_PERIPHERALS.md` (a new "Events" section, the Fabricator's two functions and its event), `docs/design/ships-and-stations.md` (the CC track's item 1).
- Tests: GameTest `CCPeripheralGameTests.aListeningComputerHearsAFabricatorFinish`. A test computer calls `listen()` through CC's own generic peripheral object, the one a real computer calls, so the test proves CC passes the computer in. A real stick job then runs to its end: two listening computers each get one event with their own name for the block, the recipe and 4 sticks; one that never asked, one that stopped and one that was cut off get nothing, and the one cut off is dropped from the list. It also holds that the Fabricator still has CC's built-in `list` and `pushItems`: `Lookup.whole` asks CC's real provider (`impl.Peripherals.getGenericPeripheral`), since `Lookup.of` builds a provider of its own that lists our functions alone.
- Fault checks (`tools/fault.py`, cold), each caught: the bridge not registered; a cut-off computer kept; `stop` not removing; the attachment name fixed to "left"; `listen` always answering true. `CCPeripheralGameTests` and `FabricatorGameTests` pass whole.
- No reviewer agent (rule 9): no saved data, no networking, no new extension point, and the threading is one concurrent map.
- **In-game check still to do** (needs the client): a real computer beside a Fabricator and one on a wired modem, each running the script in `docs/CC_PERIPHERALS.md`.

## Tools: a restart test deletes its world when it ends
- `tools/restart-test.sh` deleted the suite's world only before a run. A restart test saves its chunks for real, so one whose second half failed before its cleanup left what it built on disk for the next plain run.
- Seen on 2026-11-11 (T14): the fault check on `aPulseHoldsItsSectorOverARestart` made the second half fail, as it should; the pulsing Spire it left at (20, 200, 300) claimed sector 14 when its chunk loaded, and five `SpireCostGameTests` failed in the next `tools/verify.sh` ("did not start", `SECTOR_BUSY`). Deleting `run/world` made them pass.
- Now the world is deleted when the run ends too, pass or fail, and the script exits with the second half's result. `VR_KEEP_RESTART_WORLD=1` keeps the world, to look at what a failed run left.
- The `gametest` skill said the next plain run "starts on a fresh world too"; that is now true. `docs/debug-commands.md` says the same.
- Tests: `bash -n`; a restart test run by hand leaves no `run/world` and exits 0.
## Ships: only the speed a body brings pushes the deck it lands on (2026-11-11)
The owner's answer on the running decisions page to the ledge drive: "While a body is in the air the field pulls the deck toward it, so a landing about cancels".

- `Hold.enteredDown`: how fast a body was going down its frame when the hold took it. A mob's is its own speed then; a player's comes from its first claim in the hold, less a tick of pull, held to 1.5 times its body's top flight speed. It is 0 once the body has stood, and for a hold read from a save.
- `Holds.fallAndStep`: the landing's speed (now `ShipPushMath.landingSpeed(fall, pull, entered)`, held to `entered + pull x ticks in the air`) still wakes the ship and is what `bodyLandSpeed` measures; the push is by `enteredDown` alone. So a fall from rest inside the field, a walk off a ledge, a jump or a slime's hop pushes nothing.
- The cancel is taken at the landing, not as a pull each tick: with the 10 blocks a second floor kept (the owner's answer), a pull each tick would make every jump a drive the other way.
- `ShipPush.landed` wakes first and posts `ShipPushedEvent` only when something pushes; a cancelled event no longer stops the wake. `Hold.powered` (d2a02eb0) is gone: nothing a body does after it first stands pushes.
- Tests: `HeldPlayerGameTests.aHardLandingWakesAndPushesTheDeckAndAJumpDoesNot` (a fall from rest pushes nothing; one begun at 10 blocks a second pushes) and `aMobsHardLandingPushesTheDeckByItsSize` (the same for a cow); fault-checked both ways (no push at all; the whole speed pushes). Unit: `ShipPushMathTest` for the entry speed.
- The fifth code merge since the full CI: it runs next, here (the idle machine, by the owner's rule of today).

### Known issues
- A body that falls a long way inside one ship's field (a tall hangar) wakes the ship and pushes nothing, by the owner's answer. A hard landing that pushes now needs a body that arrives at speed: it flies in with thrusters off, or falls in from another frame.
- From the review, left for now: a hold made again in mid-air on the same ship counts the speed gained under its first field as brought in. Two fields with a gap between them on one ship (fall out of the upper, into the lower), or a deck field beside a wall field, are a ledge drive again. The fix: remember a release from a ship with no stand since, and carry `enteredDown` across to a hold on the same ship a few ticks later.
- The reviewer ran once; fixed from it: a player's first claim brings no more speed than the claim itself moved it down, the event's docs, and the bunched-claims case of the test (it could no longer fail). Left: a body that comes in faster than drag allows is counted at the speed it came with.
- No test that the wake alone happens for a fall from rest.

## Tools: a folding ship may use a note as its body (2026-11-12)
`SHIP_FOLD=1 tools/ship.sh "subject" "title" docs/progress/<slug>.md` used to pass the whole verify and then stop in `tools/land.sh` with "no file docs/progress/<slug>.md": the fold had removed the body (the T14's report). `tools/ship.sh` now copies the body outside the tree before the fold and hands `tools/land.sh` the copy. `tools/test_ship.sh` has the case (it fails with "no file" on the old script).

## Tools: the folding ship's copy of the body is cleaned up (2026-11-12)
The first landing with the body copy (2aed1922) ended with "kept: unbound variable": the exit trap named a local that was gone by then, so the copy stayed in the temp directory. The landing itself was whole. The trap now carries the path, and `tools/test_ship.sh` fails on that message.

## Station Anchor A2, part one: the reserve and the hold (2026-11-12)
The owner's go of 2026-11-12 ("Go, all three"), from the answers of 2026-11-05. The Station Anchor now runs on Forge Energy and holds its station still.

- **Reserve:** `StationAnchorBlockEntity` takes FE on any face (the energy capability, `MachineSetup`), up to `station.anchorFeBuffer` (100,000); nothing comes out. Saved with its switch and the station it holds.
- **Hold:** `station/AnchorHold`, a new step of the ship layer after `MassPull` and before the speed limit. An Anchor that is assembled, switched to hold and charged takes its station's speeds away after every physics step and tells the keeper (`ShipKeeper.letRest`). Each stop costs by the motion's energy (`AnchorRules.energy`, `cost`: `station.anchorFePerEnergy`, 10 FE a unit, rounded down, the part dropped carried to the station's next stop, so a steady push is paid for bit by bit). A reserve that can't pay pays what it has, and the station keeps the speed of the energy left (`AnchorRules.left`). Empty, it drifts; charged again, it takes hold on its own.
- **Upkeep:** `station.anchorFeUpkeep` (10 FE a tick) while it holds, times one plus `station.anchorOverDrain` (4) times the share over `station.anchorMaxBlocks`.
- **Switch:** hold or drift, on by default; only CC can turn it until the screen lands (`getHold`, `setHold`; also `getEnergy`, `getEnergyCapacity`, `getEnergyUse`, `isHolding`).
- **Events:** `ShipAnchoredEvent` and `ShipLetGoEvent` (`isEmpty`), told only, posted through `ShipEvents.ask` (now public). A broken Anchor, or a station set down, lets go as the block goes (`StationAnchorBlock.onRemove`).
- **Tests:** `AnchorRulesTest`; `AnchorHoldGameTests.aChargedAnchorHoldsItsStationStill` and `anAnchorGivesWayToAHitItsReserveCannotPay` (X 5_200 and 5_400), fault-checked four ways: no stop, no give-way, no payment, no let-go event; and `aSteadyPushIsPaidForBitByBit` (X 5_600), fault-checked by dropping the carried part. The CC and save tests cover the new functions and fields.
- **Review (the reviewer agent, once):** nine findings, seven fixed here. A broken Anchor's let-go no longer swallows another Anchor's on the same station (the memory is by the Anchor's own id, and ends when that Anchor takes hold again). A stop's cost under one FE is carried, not dropped: a steady push under about 1.8 blocks a second squared on the test deck was held for nothing. A listener that switches or breaks the Anchor as it takes hold is obeyed in that step. The upkeep reads only the cached block count (it built the station's name every tick). A reserve over a buffer made smaller in the config is cut to it. Energy that is no number costs nothing and energy without end is never free. The events' docs say where they really come from.
- **Measured:** a deck of 25 iron blocks and the Anchor has a mass of 101, so a stop from 2 blocks a second costs 2,020 FE; a hit moved the held deck 0.05 blocks before it was stopped.

## Known issues: Station Anchor A2, the hold
- A held station is stopped after the physics step that moved it, so each hit shifts it by one step of the hit's speed, and it is never put back where it was.
- Thrusters firing on a held station burn its reserve, but little: a stop costs by energy, and a steady push arrives in small steps (a push of 1 block a second squared on a 100-mass deck: about 12 FE a second, beside 200 of upkeep), and the price changes with how many physics steps a tick has.
- An Anchor built into any ship holds it, not only a station it assembled itself (a Helm ship with a charged Anchor aboard stands still).
- If Sable unloads the Anchor's own chunk while its ship stays loaded, the hold ends with no let-go event (not seen; Sable's side was not read).
- The reserve, the switch and whether it holds show only through CC until the screen (part three); the goggles say nothing of them yet.
- No restart test: the reserve and switch are covered by the save test only.
- No test of a broken Anchor's let-go, of a station set down, of two Anchors on one station, or of the upkeep over the block limit in the game (the unit test covers the number).

## CC events, PR 3: the Probe Launcher and the Launch Controller (CC track, item 1)
- **`vr_probe_fired`** goes to the computers listening to a Probe Launcher: the target's x, y and z, then the payload as `{name, count}`. `ProbeFiredEvent` comes before the shot and can be cancelled, so the bridge hears it at the lowest priority, as it does the railgun's.
- **`vr_launch`** goes to the computers listening to a Launch Controller: the payload as `{name, count}`, then the satellites and the trusses it counted for. Heard at the lowest priority, so the counts are what the listeners left (`MassDriverLaunchEvent` lets them change). A cancelled launch still uses its payload and raises the controller's launches, so it is sent too (`receiveCanceled`), with both counts 0.
- `listen()` and `stopListening()` on `ProbeLauncherPeripheral` and, for the Launch Controller, on `DysonPeripheral`.
- `CCPeripheralGameTests.TestComputer` and `describe` are open to the package, so a test can stand with its block's rig.
- Docs: `docs/CC_PERIPHERALS.md` (both blocks' functions and events), `docs/design/ships-and-stations.md` (the "Done, PR 3" line).
- Tests: GameTests `CCPeripheralGameTests.aListeningComputerHearsAProbeFired` (a refused shot queues nothing; a real shot gives one event with the target and the drone shell) and `LaunchComplexGameTests.aListeningComputerHearsALaunch` (one truss launched gives one event reading 0 satellites, 1 truss).
- **Not tested:** the two zeros of a cancelled launch (the test listener cancels by the controller's x, which `cancelledLaunchStillUsesThePayload` owns).
- **In-game check still to do** (needs the client): a real computer on each block.
- **Fault checks (`tools/fault.py`), each caught by its test:** the probe's handler at the highest priority (it then tells of a refused shot); the target's x sent as 0; the Probe Launcher's `listen` answering `false`; the trusses sent as 0; the launch queued one block above the controller; the Launch Controller's `listen` answering `false`.
- `CCPeripheralGameTests`, `LaunchComplexGameTests` and `ProbeLauncherGameTests` pass whole.
- **No reviewer agent** (rule 9): no saved data, no networking and no new extension point.

## CC events, PR 2: the Cargo Railgun and its Catcher (CC track, item 1)
- **`vr_railgun_fired`** goes to the computers listening to a Cargo Railgun: its Catcher's x, y and z, then how many stacks went. `RailgunFiredEvent` fires before the shot and can be cancelled, and nothing else stops the shot after it, so `CCEventBridge` hears it at the lowest priority, where a cancelled one never comes. A listener that cancels at the lowest priority after ours would still make a false event; none of ours does.
- **`vr_railgun_arrived`** goes to the computers listening to the Railgun Catcher a crate was sent to: `true` if it was caught, `false` if it came down beside the Catcher or was knocked off course on the way (`RailgunFlights.adrift` posts the same event).
- **API addition:** `RailgunArrivedEvent.catcher()`, the block the crate was sent to. `place()` is a point in the world (a ship's centre when the Catcher is on a ship), which does not name the block. The constructor gained the argument; only `RailgunFlights` makes the event. `docs/design/extension-points.md` says so.
- **`ListeningComputers.listen(BlockEntity, computer)` and `stop(BlockEntity, computer)`:** what every source's `listen()` and `stopListening()` answer. `FabricatorPeripheral` uses them now, and `RailgunPeripheral` has both functions for either end (`RailgunEnd`).
- Docs: `docs/CC_PERIPHERALS.md` (the railgun's two functions, its events and a dispatcher script), `docs/design/ships-and-stations.md` (the "Done, PR 2" line).
- Tests: GameTest `CCPeripheralGameTests.listeningComputersHearARailgunShotAndItsArrival`: a shot the test listener refuses queues nothing; a real shot gives the railgun's computer one `vr_railgun_fired` with the Catcher's place and 2 stacks; the Catcher's computer gets one `vr_railgun_arrived` with `true` when the crate is caught; neither hears the other's event, and a computer that never listened hears nothing.
- **In-game check still to do** (needs the client): the dispatcher script on a real computer.
- **Not tested:** the `false` a Catcher is told for a crate knocked off course (it needs a storm to cross the flight); the handler is the same one line.
- **Fault checks (`tools/fault.py`), each caught by the test:** the bridge hearing `RailgunFiredEvent` at the highest priority (it then tells of a refused shot); the stacks sent as 0; `caught` sent as `false`; the event's catcher as `BlockPos.ZERO`; `listen` answering `false`.
- `CCPeripheralGameTests` and the Railgun classes pass whole (49 tests).
- **No reviewer agent** (rule 9): no saved data, no networking and no new extension point; the one API change is a getter added to an existing event.

## CC events, PR 4: the Shield Pylon and the Data Monolith (CC track, item 1)
- **`vr_pylon_charged`** goes to the computers listening to a Climate Shield pylon, once, when its charge is full. No values.
- **The Data Monolith's four events**, to the computers listening to it: `vr_monolith_raised` (no values) when its shape is filled; `vr_house_built` (the house's corner x, y and z, then its design's id) for each house finished, a repair included; `vr_villager_arrived` (no values) for each survivor who comes; `vr_tribute` (the trust it was sized by, then the items as a list of `{name, count}`) for each tribute.
- `VillageTributeEvent` can be cancelled and its listeners may change the items, so `CCEventBridge` hears it at the lowest priority: a stopped tribute sends nothing, and the items are what the listeners left. They are what the village gave; what the Monolith's slots had no room for stayed in the village, and the event does not say how much fitted.
- `listen()` and `stopListening()` on `PylonPeripheral` and `MonolithPeripheral`. A doc comment in `PylonPeripheral` that had slipped onto the wrong function is back on `isRaised`.
- `MonolithGameTests.villageAt` takes an optional step run when the Monolith's block stands, before it rises, so a test can listen in time for `vr_monolith_raised`.
- Docs: `docs/CC_PERIPHERALS.md` (both blocks' functions and events, and a script that empties the Monolith on each tribute), `docs/design/ships-and-stations.md` (the "Done, PR 4" line).
- Tests: GameTests `ClimateShieldGameTests.aListeningComputerHearsAPylonCharged` (nothing after one tick's charge, one event when full) and `MonolithGameTests.aListeningComputerHearsItsVillage` (the four events in order with their values; a house only begun and a tribute the test listener stops tell nothing; a computer that never listened hears nothing).
- **In-game check still to do** (needs the client): a real computer on each block.
- **No reviewer agent** (rule 9): no saved data, no networking, no new extension point.
- **Fault checks (`tools/fault.py`), each caught by its test:** the pylon's event queued one block above it; the pylon's `listen` answering `false`; the Monolith's rise queued one block above; the house's design sent as an empty string; the villager's arrival queued one block above; the tribute's handler at the highest priority (it then tells of a stopped tribute); the tribute's items sent empty.
- `ClimateShieldGameTests`, `MonolithGameTests` and `CCPeripheralGameTests` pass whole.

## Station Anchor A2, part two: the chest (2026-11-12)
The Anchor has a chest, built to the owner's answer of 2026-11-06 (not the "nine slots" an earlier note of mine said): it starts small and grows with the station.

- **The chest** (`station/StationAnchorBlockEntity`, `AnchorRules.chestSlots`): `station.anchorChestSlots` (3) slots to start, one more for every `station.anchorChestBlocksPerSlot` (16) blocks of the assembled station, up to `station.anchorChestMaxSlots` (128). All 128 slots always exist; a slot past the open ones refuses items but gives up what it holds, so a shrinking station or a lowered config loses nothing. Saved as `chest`; dropped when the Anchor breaks; the item capability on every face; `HoldsItems`, so it keeps its items once aboard a station.
- **The menu** (`station/StationAnchorMenu`, `ModMenus.STATION_ANCHOR`): 27 slots a page, with previous and next buttons. The server's slots look into the chest at the player's page; the client's are a plain 27-slot handler, because slot contents reach a client before the page number does. Pages cover the open slots and anything a closed slot still holds.
- **A plain screen** (`client/screen/StationAnchorScreen`): the kit frame, the station's name, "Chest: N slots" (and "page P of Q" with the two buttons when there is more than one page). A plain right-click opens it, which is the owner's answer. The reserve, the switch, the upkeep and the warnings are part three; until then the old status line still goes to the action bar on open.
- **CC:** `getChestSize()` and `list()` on the Anchor's peripheral (`docs/CC_PERIPHERALS.md`).
- **Tests:** unit `StationAnchorMenuTest` and one more case in `AnchorRulesTest`; GameTests `AnchorChestGameTests` (`theAnchorsChestOpensOnlyItsSlotsAndTurnsItsPages`, `theAnchorsChestGrowsWithItsStation`), the Anchor added to `everyBlockThatHoldsItemsKeepsThemOnceAboardAStation`, and the two new names in the peripheral test.
- **Fault checks, each caught:** every slot open; no drop on break; the page button doing nothing; the chest not growing.
- **The review (one pass of the reviewer agent) found an item loss, fixed here:** the menu clamped its page whenever it was read, so a shift-click that emptied the last page changed the page in the middle of the click, and the click's last write emptied the same slot of the page before. The page now changes only between clicks (`settlePage`, from `broadcastChanges` and the page buttons). The test puts a stack in that slot first; with the old clamp back it fails: "emptying the last page wiped the first page's slot 13". The review found the rest sound: assembly with the menu open, drops, the update tag, old saves, closed slots.
- **Seen in the client:** the screen with three slots and no page buttons; with a stack in closed slot 40, "page 1 of 2", the two buttons, and the stack alone on page 2. `quick.sh gui` reports no overlaps.

## Known issues: the Anchor's chest
- A pipe, a hopper or CC sees all 128 slots; the closed ones refuse items. `list()` gives only the filled slots.
- A shift-click from the inventory fills only the page shown.
- The status line still goes to the action bar behind the screen (until part three moves it into the screen).
- Helper Drones were not tested against the chest; they reach it through the same item capability as a hopper.
- On a paged chest the page text ends right against the `<` button (no overlap, but tight); part three lays the screen out again.
- Rows two and three of the player's inventory draw dim in the screen (most likely the body's locked storage rows, as in the inventory screen); not looked into.

## Fix: the Anchor's steady-push test could crash the GameTest server
- `AnchorHoldGameTests.aSteadyPushIsPaidForBitByBit` asked for its 80 nudges in a loop of `helper.runAfterDelay(tick, ...)` from inside a delayed step. That grows the framework's map of delayed steps while `GameTestInfo.tickInternal` walks it; when the map is rebuilt the walk can throw a `NullPointerException` ("this.wrapped is null") and the whole server stops. It did on the T14 in the verify of CC events PR 5 (batch `anchor_steady`, main at 341b8bc4); it does not every run, since it hangs on where the steps land in the map.
- Now each nudge asks for the next, with a new lambda each time, and the reckoning comes three ticks after the last, as before. Nothing in the mod changes.
- The `gametest` skill's gotchas say so.
- Checked: the test passes 5 times running; `AnchorHoldGameTests` passes whole.

## Station Anchor A2, part three: the screen and warnings (2026-11-12)
The last of the three A2 PRs the owner approved ("Go, all three").
- **The screen** (`client/screen/StationAnchorScreen`, now 176 x 207; the chest and inventory moved down 27 px): a "Hold: on/off" button on the title row, "Reserve  N / M FE" with a bar (green, amber under a quarter, red when empty), and a state line: "Not a station yet", "Holding" with "N FE/t, T left", "Switched off" or "Reserve empty: drifting". Hovering the state line shows the assemble or set-down text as a tooltip; a plain use no longer writes it to the action bar.
- **The menu** (`StationAnchorMenu`): nine more data slots. A data slot carries 16 bits, so the reserve, capacity and block limit go in two halves and `join` puts them together. Button 2 flips the hold switch.
- **Goggles and Jade:** one more line, the state with the percent (`anchor_state` and `anchor_percent` in the update tag; the chest is never in it).
- **Warnings** (`StationAnchorBlockEntity.warn`): one chat line to the owner when a holding Anchor's reserve falls under config `station.anchorLowReserve` (0.25; 0 never warns), with the percent and the time left, and one when it runs out. Both are ready again only after the reserve has been above the share, or the Anchor was switched off or set down. The two flags are saved.
- **Pure rules** (`AnchorRules`): `state`, `percent` (never 0 while anything is left), `low`, `secondsLeft`. The state is four int constants, not an enum.
- **Tests:** `AnchorStateTest` (unit); `AnchorScreenGameTests.theAnchorsScreenShowsItsReserveAndItsOwnerIsWarned` (the menu's numbers over 65,536, the switch button, the update tag, and the warnings: low, empty, nothing more on a trickle that runs out twice, low again after a refill).
- **Fault checks, all caught:** the empty flag forgetting itself on a trickle ("a trickle that ran out twice more: [low, empty, empty, empty]"); the hold button doing nothing; the reserve's high half sent as 0. The first was **not** caught at first: the test's trickle of 5 FE was under one tick's upkeep (10 FE), so it was gone before the Anchor looked. The trickle is now two ticks of upkeep and one more.
- **Seen in the client** (unassembled Anchor at 20,000 of 100,000 FE): the button, the reserve line, the amber bar, "Not a station yet" and its tooltip, the chest line; `quick.sh gui` reported no overlaps; Jade's box shows "Reserve 20%" and fits. **Not seen:** the "Holding" line with its "N FE/t, T left", because my sneak-use from the test client did not assemble the Anchor (the first try had nothing connected; the second, on a 3 x 3 deck, did not take). The GameTest checks those numbers; the look is still owed.

## Known issues: the Anchor's screen and warnings
- The screen's amber line is fixed at a quarter; it does not follow `station.anchorLowReserve`. Syncing it is one more data slot.
- The owner must be online to be warned; nothing is kept for later.
- The update tag is resent whenever the percent changes, at most once a second (`StationGoggles`).
- The dim second and third inventory rows in the screen are the body's locked storage slots, not a fault of this screen.
- The "Holding" state line has not been seen in the client (above).

## CC events, PR 5: the Terraforming Spire (CC track, item 1)
- **`vr_sector_restored`** goes to every Terraforming Spire on the planet that a computer listens to, whichever tower restored the sector: the sector (numbered from 0, row by row from the north-west, as `SectorRestoredEvent` has it), then how many sectors are restored now.
- **`ListeningComputers.queueWhere(level, which, event, values)`:** an event that belongs to no one block goes to every listened-to block of the level that `which` picks. The bridge picks loaded Spires (`level.isLoaded(pos)` first, so no chunk is loaded to ask; a Spire in an unloaded chunk has no running computer either).
- `listen()` and `stopListening()` on `SpirePeripheral`.
- The event carries the sector as one number from 0, while the Spire's `getSector()` answers `column` and `row` from 1. The docs say which is which. **Idea for the owner:** `getSector()` could also answer `index`, so a script compares the two without arithmetic.
- Docs: `docs/CC_PERIPHERALS.md` (the Spire's functions and event), `docs/design/ships-and-stations.md` (the "Done, PR 5" line).
- Tests: GameTest `SectorGameTests.listeningSpiresHearASectorRestored`: two Spires each get one event with sector 6 and a count of 2; a listened-to place with no Spire and a computer that never listened get nothing; `EarthRestoration.set` and a sector already restored tell nothing; a Spire that stopped listening misses the next one.
- **In-game check still to do** (needs the client): a real computer on a Spire while a pulse finishes.
- **No reviewer agent** (rule 9): no saved data, no networking, no new extension point.
- **Fault checks (`tools/fault.py`), each caught by the test:** the event sent to every listened-to block, a Spire or not; the count sent as the sector; `queueWhere` stopping after the first block; `stopListening` answering `true` without stopping; `listen` answering `false`.
- `SectorGameTests` and `CCPeripheralGameTests` pass whole.

## ShipPushedEvent for every hard landing (2026-11-12)
The owner's answer to `n1111m-land-event`: "Post it for every hard landing, with a zero push and the landing's speed".
- `ShipPush.landed` used to return after waking the ship when nothing of the landing pushed (a fall from rest inside the field). It now posts `ShipPushedEvent` for every landing over `bodyLandSpeed`, with a zero `getSpeed()` when nothing pushes.
- `ShipPushedEvent.getLandingSpeed()` is new: all of the speed the body met the deck with, in the world, blocks a tick. For a hull hit it equals `getSpeed()`. The old constructors are kept.
- Cancelling a zero-push landing changes nothing: there is no push to stop, and the ship was already woken.
- **Test:** `HeldPlayerGameTests.aMobsHardLandingPushesTheDeckByItsSize` now asserts the cow's fall from rest posts exactly one landing with a zero push and a landing speed over `bodyLandSpeed`, and still does not push the deck (`TestEventListeners.LOG_SHIP_PUSH`).
- **Fault check, caught:** the old early return put back: "a fall from rest should post one landing with a zero push and its landing speed; posted []".
- `docs/design/extension-points.md` and `ships-and-stations.md` say so.

## Showcase: the Station Anchor exhibit (2026-11-12)
The owner asked for the showcase to be updated after Station Anchor A2. The ships wing has a new exhibit at slot 8, `station_anchor` (`debug/showcase/ships/StationAnchorExhibit`): a 5 x 5 iron deck with a Station Anchor, assembled through `StationAssembly` into a small station and left uncharged. The supplies are one Creative Energy block, goggles and 64 iron blocks; the label says what to try (push it, charge it, open its screen). Its check wants one Anchor aboard, on its station, with no charge and the "reserve empty" state. `ShowcaseAero` passes with it (6 tests). Row added to `docs/showcase/ships.md`.

## Known issues: the Anchor exhibit
- Building it sends the visitor the Anchor's "reserve empty" chat line once, because a freshly assembled Anchor with no charge counts as run out (part three's rule). That is true of any new Anchor in survival too; see the decision below.
- Not looked at in the client.

## CC events, PR 6: the Helm (CC track, item 1)
- **The events of a ship go to every Helm built into it** that a computer listens to. A Helm on no ship hears nothing.
  - `vr_ship_hit`: how fast the two were closing (blocks a second), then the share of the stop this Helm's ship takes. Both ships' Helms are told; the other ship's get one minus the share. Heard at the lowest priority, so the share is what the listeners left. `ShipHitEvent` fires just before a physics step, where a handler may change nothing but the event: the bridge only queues a computer's event.
  - `vr_ship_crash`: how fast the first broken block was hit. **Once a tick for a ship**, not once a block as `ShipCrashEvent` comes. A block an addon keeps (a cancelled event) tells nothing, and a block of the world that a ship broke is on no ship, so nobody is told.
  - `vr_ship_rested` and `vr_ship_resumed`: no values. A return an addon cancelled is not told.
- `Ships.idAt(level, pos)`: Sable's id for the ship a block is part of, so `compat/cc` names no Sable type.
- `listen()` and `stopListening()` on `HelmPeripheral`.
- Docs: `docs/CC_PERIPHERALS.md` (the Helm's functions, events and an alarm script), `docs/design/ships-and-stations.md` (the "Done, PR 6" line).
- Tests: GameTest `AeronauticsGameTests.aListeningComputerHearsItsShip` (aero suite): a real assembled ship with a Helm, and the four events posted as the ship layer posts them. It hears its own ship's rest, return, a hit against the world (share 1), a hit from a ship that takes a quarter (share 0.75) and one crash for two blocks in a tick, in order; nothing for another ship's events, a cancelled return, a kept block, a world block; a Helm in the world hears nothing; the next tick's crash is told again.
- `WarmRuns.SESSION_STATE` names `CCEventBridge` now: it keeps the tick of each ship's last crash told and clears it when the server stops (`WarmRunsTest` caught the missing name).
- **Fault checks (`tools/fault.py`), each caught by the test:** the Helms of every ship told, whichever ship it was; the other ship given the same share, not the rest; a crash told for every block; a cancelled return told; `listen` answering `false`.
- `AeronauticsGameTests` (aero, 75 tests) and `CCPeripheralGameTests` (main, 32 tests) pass whole.
- **Rides along (docs):** `HANDOFF.md`'s CI line: the full CI ran on 8048fea9 on the T14, green in 1945 s; five code merges since (the Anchor's chest, its screen, the hard-landing event, the Anchor exhibit, this one), so the next run is due.
- **Not tested:** the events as the ship layer itself posts them in a real collision (its own tests cover when they fire).
- **In-game check still to do** (needs the client): the alarm script on a ship that is flown into a rock.
- **No reviewer agent** (rule 9): no saved data, no networking, no new extension point; nothing in `ship/motion` changes.

## Fix: a broken Heater drops its fuel (2026-11-12)
A known issue from the 11-01 to 11-06 archive, found again by a sort of every "Known issues" section (below): a Heater that was broken took the fuel waiting in it along. `HeaterBlock.onRemove` now drops it. The piece already burning is spent, and the power stored goes with the block, as before. A change of the Heater's own heat level is not a break and drops nothing.
- Test: `HeaterGameTests.aBrokenHeaterDropsItsFuel` (7 Carbon Flakes in, a heat change keeps them, a break drops 7). Fault check: with the drop taken out, the test fails with "a broken Heater with 7 Carbon Flakes waiting dropped 0".

## Known issues, sorted (2026-11-12)
An agent read all 61 "Known issues" sections of `PROGRESS.md` (163 bullets) and the archive's, read-only, and I checked its "fix now" items against the code. Counts: 3 to fix now (4 with the Heater, fixed here; the agent's fifth, a helper miner digging a base's rock, the owner answered on 2026-11-11: leave it), 29 to check in a played run, 1 for the reprice, about 96 accepted limits, 33 stale (already fixed by later work). The list is on the state-of-the-mod page.
- **Still to fix, none built here** (each is in `space/hold`, where a fix wants its own careful PR):
  - A held player can be free on its own client at login while the server still holds it (Held bodies 1.9): the client's `travel` finds no ship yet and lets go, and the later syncs go to others only.
  - A body is resumed inside a block placed on the vessel while it was away (`Holds.waitForShip` does not look).
  - A held body deeper than one tick's push in a world block is pushed twice on the server (a parked big body, 2026-11-11).

## Ship docked and undocked events (CC track, item 1, the first half of PR 7)
- **Two new events in `api.event`,** for addons and for the Docking Clamp's CC events that come next:
  - `ShipDockedEvent`: a Docking Clamp has just docked a ship. Carries the clamp's block, the station's id, the id and name the ship had, and where its blocks are now in the station's plot. Posted last in `DockingClampBlockEntity.dock`, with the clamp already reading as docked.
  - `ShipUndockedEvent`: a clamp has just let its ship go. Carries where the clamp is or was, the station's id (null if no ship is there any more), the new ship's id and its name. Posted where the ship is made again, so a clamp that was broken or blown off tells it too, a tick later.
- Both are told only: nothing to change or cancel. A ship turned away, a clamp that already holds its ship, a clamp holding nothing and a ship with no block left fire nothing.
- Docs: two rows in `docs/design/extension-points.md`.
- Tests: GameTest `StationGameTests.aClampTellsOfAShipDockedAndLetGo` (aero suite) with the test listeners (`TestEventListeners.SHIP_DOCKINGS`, ships named `vr_test_...`): no ship at the face tells nothing; a docking is told once with the right clamp, station, ship and blocks; docking again tells nothing; letting go is told once with the new ship's id; letting go of nothing tells nothing; a second docking and a broken clamp are told too.
- **Fault checks (`tools/fault.py`), each caught by the test:** a docking not told; the station's id given as the ship's; the blocks' old places given, not the new; the letting go told for the block above the clamp; the letting go told with no name.
- `StationGameTests` passes whole (aero, 29 tests).
- **No reviewer agent** (rule 9): nothing saved changes, no networking; the extension point is two told-only events.

## CC events, PR 7: the Docking Clamp (CC track, item 1)
- `vr_docked` and `vr_undocked` go to the computers listening to a Docking Clamp, each with the ship's name (an empty string for a ship never named), from `ShipDockedEvent` and `ShipUndockedEvent`.
- `listen()` and `stopListening()` on `DockingClampPeripheral`.
- A clamp that is broken lets its ship go a tick later; by then it is no peripheral, so no computer is told (the game-bus event still fires).
- Docs: `docs/CC_PERIPHERALS.md` (the clamp's functions, events and a greeting script), `docs/design/ships-and-stations.md` (the "Done, PR 7" line).
- Tests: GameTest `StationGameTests.aListeningComputerHearsItsClamp` (aero suite): a real station, clamp and visiting ship; `listen()` and `stopListening()` called through CC's own peripheral object; docking and letting go asked of the clamp itself, because `dock()` and `release()` need the main thread and the test has no Lua machine to wait on one. The listening computer hears one `vr_docked` and one `vr_undocked` with the ship's name; letting go of nothing tells nothing; a computer that never asked hears nothing; `stopListening()` empties the list. `CCPeripheralGameTests.theDockingClampIsAPeripheral` now asks for `listen` and `stopListening` too.
- **Fault checks (`tools/fault.py`), each caught by the test:** `vr_docked` queued for the block above the clamp; `vr_undocked` with no name; `listen` answering `false`; `stopListening` answering `true` and ending nothing.
- `StationGameTests` (aero, 30 tests) and `CCPeripheralGameTests` (main, 32 tests) pass whole.
- **In-game check still to do** (needs the client): the greeting script on a station with a monitor.
- **No reviewer agent** (rule 9): no saved data, no networking, no new extension point in this half.

## Station Anchor screen: seen holding, and a long name no longer runs under the switch (2026-11-12)
The look owed from A2 part three, done in the showcase world (`quick.sh start vrshowcase`, the `station_anchor` exhibit, a Creative Energy block set on the Anchor with `/setblock` at its own block position, which `debug look`'s text gives).
- **Seen in the client:** Jade reads "Holding, reserve 100%"; the screen reads "Reserve 100,000 / 100,000 FE", a full green bar, "Holding" in green with "10 FE/t, 8 min left" on its right, and "Chest: 4 slots" for the 27-block station. A click on the switch turns it to "Hold: off" and the state line to "Hold off: drifting" in grey, with no use figure. `quick.sh gui` reports no overlaps.
- **Fixed:** the station's name ran under the "Hold: on" switch when it was long ("Showcase station_anchor"). `quick.sh gui` could not see it, as the title is not a widget. The title is now cut with an ellipsis to the room left of the switch (`StationAnchorScreen.fit`). Client-only; seen in the client, no test.

## Known issues: the Anchor's screen
- The cut name is shown whole nowhere on the screen; Jade and the goggles show it whole.
- In the showcase, Jade's box sits over the crosshair at GUI scale 3 while one stands close to the Anchor. That is where Jade is set in the test client, not something of ours.

## CC events, PR 8: the Relay (CC track, item 1)
- `vr_relay_online` (no values) and `vr_relay_offline` (the reason) go to the computers listening to a Relay, from `RelayPowerEvent`.
- `listen()` and `stopListening()` on `RelayPeripheral`.
- Docs: `docs/CC_PERIPHERALS.md` (the Relay's functions, events and a backup-generator script), `docs/design/ships-and-stations.md` (the "Done, PR 8" line).
- Tests: GameTest `RelayGameTests.aListeningComputerHearsItsRelay`: two computers listen through CC's own peripheral object and a third does not; both hear the Relay come online; one stops; the other hears it go dark with `unpowered`; the third hears nothing. `CCPeripheralGameTests.theRelayIsAPeripheral` now asks for `listen` and `stopListening` too.
- **This ends item 1 of the CC track** (computer events) but for `vr_fabricator_queued`, which needs a moment after the queue, and the events that wait for items 2, 4 and 7.
- **Fault checks (`tools/fault.py`), each caught by the test:** online and offline swapped; `vr_relay_offline` with no reason; `listen` answering `false`; `stopListening` answering `true` and ending nothing.
- `RelayGameTests` and `CCPeripheralGameTests` pass whole (44 tests).
- **In-game check still to do** (needs the client): the backup-generator script beside a Relay whose power is cut.
- **No reviewer agent** (rule 9): no saved data, no networking, no new extension point in this half.
- **The owner's answer (2026-11-11): keep a reason, always `unpowered`.** The plan's table gave two reasons, unpowered and storm; in the code a storm thins the links that pass through a Relay and never darkens one, so there is nothing to tell for a storm. Scripts need no change if a second reason comes.

## Relay power event (CC track, item 1, the first half of PR 8)
- **A new event in `api.event`, `RelayPowerEvent`,** for addons and for the Relay's CC events that come next: a Relay has just come online or gone dark. Carries the Relay's block, its own id and `isOnline()`. Posted in `RelayBlockEntity.serverTick` after the block's state and the dimension's list of relays are changed.
- Told only. A Relay placed dark, one given too little to start, one broken and one unloaded fire nothing.
- **A storm fires nothing:** in the code a storm thins the links that pass through and darkens no Relay, so "offline by storm" (the plan's second reason) has no moment to tell. `SpaceWeatherEvent` already tells of storms.
- Docs: a row in `docs/design/extension-points.md`.
- Tests: GameTest `RelayGameTests.aRelayTellsWhenItComesOnlineAndGoesDark` with the test listeners (`TestEventListeners.WATCHED_RELAYS`, `RELAY_POWER`): nothing for a Relay that never ran; one event when it comes online, one when it runs out, each with its block and id.
- **Fault checks (`tools/fault.py`), each caught by the test:** the event saying what the Relay was, not what it is; the event told for the block above; the event told on every running tick.
- `RelayGameTests` passes whole (11 tests). The first whole run crashed the server: the new test stood at the X of an older Relay test, which removed its block; it has its own X now (176,500).
- **No reviewer agent** (rule 9): nothing saved changes, no networking; `link`'s save order is untouched (the event is posted after the tick's own writes and changes nothing).

## Station Anchor: it holds only its own station (2026-11-12)
The owner's answer to `n1112a-anchor-any-ship`: "Hold only the station the Anchor assembled".
- `AnchorHold.anchored(level, ship)`: a ship is held only when its user data names a heart (`station_core`, written by `StationAssembly.assemble`, now through `StationAssembly.mark`; read by `heartOf`) and an Anchor aboard has that id. `StationAnchorBlockEntity.station()` is the ship when so, and `holds()`, `state()`, the warnings and the hold events go by it in place of "is on a ship".
- Aboard any other ship (a Helm ship, a Station Core's station) a charged Anchor reads "Not a station yet", holds nothing, fires no `ShipAnchoredEvent`, warns of nothing and uses no upkeep. CC `isAssembled()` still says whether it is on a ship; `isHolding()` is false there.
- Test: `AnchorHoldGameTests.anAnchorHoldsOnlyItsOwnStation` at (6_200, 230, 0): a charged Anchor aboard a deck it did not assemble lets it drift, reads state 0 and keeps its full reserve; marked as its station, it stops the deck and says so once. The shared deck helper (`withAnchoredDeck`, used by the hold, screen and chest tests) now marks its deck as the Anchor's station.
- Fault check (the rule taken out of `station()`): caught, with "an Anchor held a ship it did not assemble: ... speed 0.000, holds true, state 1".

## Known issues: the Anchor's own station (2026-11-12)
- A station whose assembling Anchor is broken is no longer held by a second Anchor aboard, or by a new Anchor set in its place (a new block has a new id): set the station down and assemble it again from the Anchor that should hold it. Not seen in a played run.
- An Anchor aboard a ship that is not its station reads "Not a station yet" on its screen, and the hover tells how to assemble; nothing says "this ship is not mine to hold".
- Whether a piece that Sable splits off a station keeps the station's user data was not checked: if it does not, an Anchor on the piece stops holding.

## Station Anchor: two Anchors share one upkeep (2026-11-12)
The owner's answer to `n1112a-anchor-two`: "Share one upkeep between them".
- `AnchorRules.share(upkeep, holders, index, tick)`: each holding Anchor's part of the station's upkeep this tick. The parts add up to the upkeep exactly; what does not divide (10 FE over 3) goes one unit each to as many Anchors, a different one first each tick, so over as many ticks as Anchors each has paid the same. No state is kept.
- `StationAnchorBlockEntity.stationUpkeep()` is the whole upkeep (what `energyPerTick()` was); `energyPerTick()` is now the Anchor's own part, rounded up (`AnchorRules.shareShown`), so the screen's "N FE/t" and time left, the low-reserve warning and CC `getEnergyUse()` show the part. `AnchorHold.holders` counts the holding Anchors aboard and the place of one.
- A stop (a hit) is still paid by the first Anchor, then the next: not asked, not changed.
- Tests: `AnchorRulesTest.anchorsHoldingOneStationShareItsUpkeepToTheUnit`; `AnchorHoldGameTests.twoAnchorsShareOneUpkeep` at (6_400, 230, 0): two charged Anchors on one deck lose 300 FE together over 30 ticks, 150 each, and each says 5 FE/t.
- Fault check (each paying the whole upkeep): caught, with "spent 300 and 300 FE, the station's upkeep 10 FE/t".
- Also: the javadoc of `anAnchorGivesWayToAHitItsReserveCannotPay`, which the last PR's new test had been set under, is back on its test.

## Known issues: shared upkeep (2026-11-12)
- An Anchor that runs empty stops sharing at its next tick; for that one tick the others do not cover its part.
- Each Anchor counts the station's blocks on its own ten-second clock, so for up to ten seconds after the station grows past its limit two Anchors can split two slightly different upkeeps.
- Two Anchors sharing were not seen in a client.

## Station Anchor: its warnings are toasts, not chat (2026-11-12)
The owner's answer to `n1112c-anchor-low`: "A toast or HUD warning instead of chat".
- `network/NoticePayload(title, body, warning)`, server to client, and `client/screen/NoticeToast`: a kit card like the milestone toast, the title in the caution amber when it warns, gone after 10 s times Notification Time. Any block can send one; the Anchor is the first.
- `StationAnchorBlockEntity.tellOwner` sends it in place of a chat line: the station's name as the title, then "Anchor reserve at N%: about T s of holding left. Feed it Forge Energy or the station drifts." or "Anchor reserve empty. The station drifts until the Anchor has charge." (lang keys `toast.void_reclaimer.station_anchor.low` and `.empty`; the two `message.` keys are gone). When and how often it warns is unchanged.
- Test: `AnchorScreenGameTests.theAnchorsScreenShowsItsReserveAndItsOwnerIsWarned` now records the notices; the sequence it asks for is the same (low; low, empty; no more from a trickle; low again).
- Fault check (the notice not sent): caught, with "under the low share the owner heard []".
- Seen in the client, in the showcase world: with the Anchor's reserve set to 24,000 and then 5 FE, two cards came up at the top right, "Showcase station_anchor" in amber over "Anchor reserve at 23%: about 119 s of holding left. Feed it Forge Energy or the station drifts.", and the empty one under it.

## Known issues: the notice toast (2026-11-12)
- A notice sent while Photo Mode's screen is open waits and shows when it closes.
- The time left is in seconds only ("about 119 s"); the Anchor's screen says minutes.
- The owner hears nothing when offline, as before, and no sound plays.

## Refactor: the paged chest menu is its own class (2026-11-12)
Before the Station Core's growing chest (the owner's answer to `n1112b-core-storage`): `station/PagedChestMenu` now holds what `StationAnchorMenu` did for its chest: the 27 slots of a page, the page a player is on and its clamp between clicks (`settlePage`), the closed slots, shift-click, the page buttons and the three paging numbers. It asks a `PagedChestMenu.Host` (the chest, how many slots are open, the last filled one) and its subclass for its own numbers (`extra`). `StationAnchorMenu` keeps the reserve, the state and the hold switch. No behaviour change: the Anchor's unit tests and its 9 GameTests (chest, screen, hold, peripheral) pass unchanged.

## CC events: `vr_ship_crash` counts the blocks (CC track, item 1; the owner's answer of 2026-11-11)
- **The owner's answer to "once a tick for a ship, or once for each block?":** once a tick, with a count of the blocks broken.
- `vr_ship_crash` now carries two values: how fast the first block was hit, then how many of the ship's blocks broke that tick.
- It is told **as the tick ends**, not at the first block: `CCEventBridge` counts each `ShipCrashEvent` by ship and tells the ship's Helms once from `ServerTickEvent.Post`. A script that read only the speed needs no change.
- A block an addon keeps (a cancelled event) is not counted; a block of the world is on no ship and nobody is told, as before.
- Docs: `docs/CC_PERIPHERALS.md` (the Helm's event table), `docs/design/ships-and-stations.md` (the PR 6 line and the event table). The plan's table in `ships-and-stations.md` also names the docking and Relay events now that they exist, and says the plan is built.
- Tests: `AeronauticsGameTests.aListeningComputerHearsItsShip` (aero suite): two blocks in one tick are told once, after the tick, as speed 5 and 2 blocks; nothing is told before the tick ends; a later tick's single block is told as 1.
- **Fault checks:** 4 of 4 caught (`tools/fault.py`): the count not kept, the tick's list not cleared, the event told at the first block as well, the two values swapped. `AeronauticsGameTests` passes whole (75 tests).
- **Rides along:** `HANDOFF.md`'s CI line: the full CI ran on `76186f1c`, green in 2033 s on the T14; five code merges since, this one included, so the next run is due.
- **Known limit:** a Helm that broke off with a piece of the hull in the same tick is on a new ship by the tick's end and is not told of the crash that freed it.
- **No reviewer agent** (rule 9): no saved data, no networking, no new extension point.

## CC track item 2: the plan for ship control at the Helm (2026-11-11, docs only)
`docs/design/ships-and-stations.md`, item 2 of the CC: Tweaked track, gained "The plan", as item 1 had before its code: where a script's input enters `HelmBlockEntity.serverTick`, the analog `PilotAxes`, the Helm's new Lua functions, what happens when a pilot sits or the script's computer is lost, the pilot-override events, the autopilot as "a speed to hold and a way to face", nine small PRs (A to I) and their tests. No code.

## Station Core: its chest grows with the station (2026-11-12)
The owner's answer to `n1112b-core-storage`: the Core's storage grows too, "start 9, cap 256".
- `StationCoreBlockEntity`: the chest is 256 slots (`SLOTS`), of which `chestSlots()` are open: `station.coreChestSlots` (27) and one more for every `station.coreChestBlocksPerSlot` (16) blocks of the assembled station, up to `station.coreChestMaxSlots` (256). `canPlaceItem` closes the rest, for hoppers and hands alike; a closed slot still gives up what it holds. The Core stays a vanilla container, so a save from before loads with every item where it was.
- `station/StationCoreMenu` (the shared `PagedChestMenu`) and `client/screen/StationCoreScreen`: the station's name, "Chest: N slots, page P of Q", 27 slots a page, the page buttons beside the name. They replace the vanilla three-row chest screen.
- The item capability is the Core's own `chest()` (`MachineSetup`); it drops everything when broken, closed slots too.
- CC: `getChestSize()` and `list()` on `station_core` (`docs/CC_PERIPHERALS.md`).
- Tests: `CoreChestGameTests.theCoresChestOpensOnlyItsSlotsAndTurnsItsPages` (fills only the open slots, the screen and its pages, a closed slot at 255, a 27-slot save, the drop) and `theCoresChestGrowsWithItsStation` (50 blocks: 30 slots), both in the aero suite; `theStationCoreIsAPeripheral` reads the chest by CC.
- Review (the reviewer agent, read-only): no item loss or duplication found; it checked the save's slot byte (0 to 255 round-trips), the drop, assembly and set-down, the paged menu over an `InvWrapper`, and that the client's menu gets its position. From it: the open count is worked out once a tick, the station items test (`everyBlockThatHoldsItemsKeepsThemOnceAboardAStation`) now puts the Core's items in slot 255, and the known issues below.
- Fault checks, all caught: `canPlaceItem` always true ("the open slots did not fill and no more"); the block count taken as 0 ("a chest of 27 slots, not 30"); CC `list()` empty ("the core's chest by CC: 27 slots, {}").
- Seen in the client, in the showcase world: a Core named "Outpost Seven" with an emerald in slot 40 showed "Chest: 27 slots, page 1 of 2" and, on page 2, the one emerald in an otherwise hidden page. The page buttons first sat on the slots line and covered its end; they moved beside the name, which is cut with an ellipsis when long.

## Known issues: the Station Core's chest (2026-11-12)
- A station must reach 3,664 blocks for all 256 slots at the placeholder step of 16.
- A hopper at a Core whose open slots are full tries all 256 slots every tick, since the empty closed slots keep the chest from reading as full (the review's find). The Core works its open count out once a tick, so each try is a comparison; the Anchor's chest (128 slots) still works it out for every slot. Not measured.
- A spectator can open the Core's chest (vanilla lets a spectator look into a chest) but sees only page 1: the server ignores a spectator's button presses, and the buttons still draw as live. The Anchor's screen refuses a spectator.
- CC: Tweaked gives every block with an item capability its own `list()` and `size()`, so the Core (and the Anchor before it) has two methods named `list`; both answer slot number to name and count, and which one a script reaches is not tested. CC's `size()` on the Core is now 256, not 27 (`docs/CC_PERIPHERALS.md` says to use `getChestSize()`).
- A save from this build opened by an older build loses what the Core holds past slot 27.

## Notes from the stretch of 2026-11-12
- The held-login bug was not reproduced in one try: `debug hold @s` on the Anchor exhibit's deck, the client stopped and started again; `debug held` and a photo both showed the hold kept, "0 moves sent back".
- The full showcase rebuild ended with "75 exhibits on build/showcase/index.png" and "0 exhibits failed to build". On the index picture every exhibit has a photo with something in it. Two things to look at again: `earth_spire`'s photo is taken from against a wall of ground (grey rock and sand fill the frame, no Spire in sight), and the relic wrecks are very dark against the sky (shapes can be told, details not).

## Station Anchor: it holds any station (2026-11-12)
The owner's second answers of 2026-11-12: "An Anchor also holds a Station Core's station" (`n1112i-anchor-second`) and "Any Anchor aboard an Anchor's station holds it" (`n1112i-anchor-lost-heart`).
- `AnchorHold.anchored(ship)` is now `StationAssembly.isStation(ship)`: any ship a station heart assembled, an Anchor or a Station Core, whether or not that heart is still aboard. Every Anchor aboard holds and shares the upkeep. A ship that is no station (a Helm ship) is still not held.
- Test: `AnchorHoldGameTests.anAnchorHoldsOnlyItsOwnStation` now makes the deck a station of a Station Core that is not aboard, and the Anchor holds it.

## CC item 2, PR B: a script flies the Helm (2026-11-11)
The second PR of ship control at the Helm (`docs/design/ships-and-stations.md`, CC: Tweaked track, item 2, "The plan"). **It is not whole without PR C** (a lost computer's input is dropped only by `clearInput()` until then): the two land one after the other.

- **A script is a third source in `HelmBlockEntity.serverTick`,** beside the pilot and the parking hold: with nobody seated and no clamp holding the vessel, the Helm steers from the script's six axes (`PilotAxes`, PR A) and its dampener. Everything after that point is the code a pilot's keys go through: the holds, the speed cap, `ThrustAllocator`, the thrusters' fuel, the gyroscopes. It never has aim steering or creative thrusters.
- **New Lua functions on the Helm** (`HelmPeripheral`, main thread): `setInput(surge, sway, heave, roll, pitch, yaw)`, `setDampener(on)`, `setRcsLock(on)`, `clearInput()`, `getInput()`, `hasControl()`. The last computer to call `setInput`, `setDampener` or `setRcsLock` is the Helm's script; both holds are on for a computer new to the Helm. **`setRcsLock` is the owner's answer of 2026-11-11** (relayed by reclaimer from the Running Decisions page): the first plan kept the lock always on. Not a number is an error; a value outside -1 to 1 is held to the range.
- **The player wins, and so does a clamp:** while a pilot sits or the vessel is docked, the script's axes are set to zero each tick and input set then is not kept, so nothing lurches when the pilot gets up or the clamp lets go. The script stays the Helm's (its dampener holds the ship when the pilot leaves) and sets its input again. The plan had the seat's zeroing in PR E; it is here because without it this PR would fly an old order.
- **Nothing is saved** and no packet changed: the script lives on the server's Helm and is gone at a restart, as `listen()` is.
- The ship package learns nothing of CC: the Helm knows its script's computer only as an object it compares.

**Tests** (`AeronauticsGameTests`, the aero suite): `aScriptAtTheHelmFliesTheShip` (half of surge opens the stern engine about half way; all of it moves the ship north as a pilot's W does; out of range is held; not a number is refused; a second computer takes the Helm and the first cannot let go for it; `clearInput` shuts the engine) and `aSeatedPilotWinsOverTheScript` (a pilot holding back shuts the engine the script had open; the script's axes read zero and stay zero when set under the pilot; when the pilot leaves the script has the Helm again with nothing asked, and flies once it sets input anew).

**Still owed:** a docked ship under a script has no GameTest yet (the rule is one line shared with the pilot's). What the RCS lock's off position does to a real spin is tested with PR C's loss tests, which shove a ship under a script with both holds off. In the game: a real computer flying a ship from beside the Helm and from a wired modem.

**Fault checks:** 7 of 7 caught (`tools/fault.py`): the script not used as the input; its axes not zeroed under a pilot; input kept when set under a pilot; `clearInput` letting go for another computer; `hasControl` true under a pilot; not a number taken; `setRcsLock` not kept. `AeronauticsGameTests` passes whole.

**Reviewer agent** (rule 9; Opus, on B, C and D together): no blocking bug. Taken here: a Helm its script flies now forgets the last pilot's mouse as an empty one does (the next pilot's first tick could turn by the last one's sweep); the new functions are in `theHelmIsAPeripheral`'s list, so CC is seen to offer them. Known and written down, not changed:
- **A computer rebooted beside the Helm keeps the Helm** (CC attaches the same object again, and the once-a-second look does not see the gap); through a wired modem a reboot is a loss. PR C's dead man's switch covers it: the new program must renew the input or the Helm takes the ship.
- The Helm's script functions (`scriptInput`, `Script`) are public in `ship/` and are **not** an addon's way in: only `compat/cc` calls them. An API for another mod to fly a Helm is an idea, below.

## CC item 2, PR A: the six analog axes (`PilotAxes`) (2026-11-11)
The first PR of ship control at the Helm (`docs/design/ships-and-stations.md`, CC: Tweaked track, item 2, "The plan"). No behaviour changes: a pilot flies exactly as before.

- **`ship/PilotAxes`** (new, pure): surge, sway, heave, roll, pitch and yaw as doubles from -1 to 1, with `PilotInput`'s signs. A value outside the range is held to it, and one that is not a number counts as 0. `PilotAxes.of(PilotInput)` gives a pilot's keys as -1, 0 or 1; `moves()`, `turns()` and `isActive()` say what is touched (an axis is touched when it is not exactly 0).
- **`ThrustAllocator.throttles`, `keyForce` and `holdRequest`** take `PilotAxes`; the `PilotInput` forms stay and hand over to them. Half an axis asks for half the force; an axis touched at all is left alone by the dampener and the RCS lock, as a held key is.
- **`AimController.Request`** holds `PilotAxes` (its `PilotInput` constructors stay). Part of a turn axis asks for that part of the key rate, or with no rate, that part of the torque.
- **`HelmBlockEntity.serverTick`** turns the pilot's keys into axes once and steers from them. `PilotInput` itself, its packet and its attachment are untouched: it is still what the client sends.

**Tests:** `PilotAxesTest` (7): all 4,096 key combinations give the same throttles, force and holds through `PilotInput` and through its axes; the range and not-a-number; half and quarter axes through the allocator; a touched axis against the dampener and the lock; half a turn axis against the key rate. The older `ThrustAllocatorTest`, `AimControllerTest` and `KeyRotationTest` pass unchanged, which is the proof that nothing moved.

**Fault checks:** 5 of 5 caught (`tools/fault.py`, `PilotAxesTest`): the range not held, pitch and yaw swapped in `PilotAxes.of`, a lightly touched axis taken by the dampener, a part turn axis asking the whole key rate, a part surge asking the whole force.

**No reviewer agent** (rule 9): pure code, and the older tests passing unchanged is the proof.

## Station chests: the review's follow-ups (2026-11-12)
Two things the reviewer raised on the Station Core's chest (26e252b6).
- `station/OpenSlots`: how many slots of a growing chest are open, worked out at most once a game tick. The Core had this inline; the Station Anchor's chest now has it too. A hopper at a chest whose open slots are full asks about every closed slot every tick, and each ask was three config reads and a ship lookup.
- `debug` readouts (`DebugReadout`): a growing chest reads "items N of M open slots used, 256 in all" in place of "N of 256 slots used", which read as 256 open slots. Any other block's line is unchanged.
- Test: `DebugReadoutGameTests` reads a Station Core's line. The Anchor's and the Core's chest tests pass unchanged.

## CC item 2, PR C: a Helm that loses its script (2026-11-11)
The third PR of ship control at the Helm (`docs/design/ships-and-stations.md`, CC: Tweaked track, item 2, "The plan"; the owner's answer of 2026-11-11: what happens next is a setting on the Helm).

- **The Helm asks.** A CC generic source is never told that a computer detached, so once a second (`SCRIPT_TICKS`) the Helm asks its script's computer whether it is still attached (`IComputerAccess.getAttachmentName()`, which throws `NotAttachedException` when it is not). The ship package still knows nothing of CC: it sees a `HelmBlockEntity.Computer` with one question, `attached()`.
- **Lost, the script's input is dropped and the setting acts:** `hold`, the default, holds the vessel as the parking hold would (the dampener and the RCS lock, no input) until a pilot sits or a script takes the Helm again; `coast` leaves an empty Helm. The parking hold's own switch is not touched.
- **The dead man's switch (the owner's answer of 2026-11-11, relayed by reclaimer from the Running Decisions page; the first plan let the last input stand).** A script that calls none of `setInput`, `setDampener` and `setRcsLock` for `helmScriptTimeout` ticks has lost the Helm exactly as if its computer had gone: a program that crashed or ended does not fly on. The number is config (`Config.HELM_SCRIPT_TIMEOUT`, 100 ticks = 5 seconds, 0 turns the switch off); `getScriptTimeout()` reads it in seconds. **The 5 seconds are mine to pick, the owner said: say if it should be another number.** A script that only holds a vessel must renew too (`setDampener(true)` every few seconds).
- **New Lua functions:** `setOnScriptLoss("hold" | "coast")`, `getOnScriptLoss()`, `isHoldingAfterScriptLoss()`, `getScriptTimeout()`.
- **Saved on the Helm** (new, both optional, so an older Helm reads as "hold" and not holding): `script_loss_coast`, and `script_loss_hold`, which is also written while a script flies a Helm set to hold. A computer forgets its hold on the Helm over a restart, so a vessel saved under a script comes back held (or coasting, by its setting) until the computer's startup script takes it again.
- **Goggles:** "A computer has the Helm" and "Its computer was lost: holding still".

**Known limits**
- A Helm is written out and read back when its vessel docks or is let go (it moves between plots), so docking takes the Helm from its script as a loss does: after the clamp lets go, a Helm set to hold holds until the script sets its input again. `hasControl()` says so.
- `debug helm` does not name who flies (the plan had it here): the goggles line does. It needs a way to name a Helm with no pilot: an idea in PR E's note.
- **Not tested:** that a pilot taking the seat ends the hold after a loss (two lines in the tick); the saved flag over a real restart (the plan asked for a restart test; the tag's write and read are tested in one run).

**Tests** (`AeronauticsGameTests`, the aero suite, on the parking hold's rig): `aHelmThatLostItsScriptHoldsItsShip` (a shoved, spinning ship under a script with its dampener off; the computer goes; the Helm stops the ship, says so on its goggles and in Lua, leaves the parking switch alone; the saved tag says hold while the script flies and reads back as holding; told to coast it lets go; a new script ends the hold) and `aHelmSetToCoastLetsItsShipGoWhenItsScriptIsLost` (the same ship keeps its speed and its spin, the script's RCS lock being off; a mode that is neither is refused; what is saved), and `aScriptThatStopsRenewingLosesTheHelm` (a script that speaks again at 60 ticks still has the Helm 105 ticks after it took it; 105 ticks after it last spoke the Helm has no script and holds). The goggles are read as the state the client is sent, since the rig's ship is gone by then. `theHelmIsAPeripheral` lists the new functions.

**Fault checks** (`tools/fault.py`, 2026-11-11): 10 of 10 faults caught. The first run caught 9: with the once-a-second question taken out, the dead man's switch found the lost computer in time and the test passed, so `lostScriptShip` now also asks that the script is gone 25 ticks after its computer. `AeronauticsGameTests` passes whole, and `theHelmIsAPeripheral` in the main suite.

**Reviewer agent** (rule 9; Opus, on B, C and D together): no blocking bug in this PR. It read CC's own classes: a shut-down computer does detach, beside the Helm and through a wired modem, and one computer's calls by one route carry the same `IComputerAccess`, so the Helm knows its script's computer; a computer rebooted beside the Helm is attached again as the same object (the dead man's switch covers that).

**Still owed in the game:** a computer broken in flight under each setting; a script that errors, to see the switch take the ship.

## Station Core: its chest starts at 16 slots and grows to 512 (2026-11-12)
The owner's note on `n1112i-core-start`, "Start with 16, cap at 512", and the answer to `n1112i-core-step`, "One slot per 16 blocks, like the Anchor".
- `station.coreChestSlots` is 16 (was 27), `station.coreChestMaxSlots` 512 (was 256), both with a range up to 512; the step stays 16 blocks a slot, so the chest is full-grown at 7,936 blocks.
- `StationCoreBlockEntity.SLOTS` is 512. A plain container's save holds 256 slots (the slot is one byte), so slots 0 to 255 are saved as before under `Items` and slots 256 to 511 under the Core's own list `more_items` (an int `slot` and the `item`). A save with 27 slots, or with 256, loads with every item in its slot.
- The item's container component refuses more than 256 stacks: `collectImplicitComponents` gives it the first 256 slots only. Nothing we ship copies that component to the item; the chest drops when the Core breaks, all 512 slots.
- The reviewer agent read the diff (saved data) and found one bug before it shipped: placing a Core item that carries a chest (a creative pick-block copy) loaded slots 256 to 511 from the item's block entity data and then emptied them, because the container component clears every slot past its own. `applyImplicitComponents` now puts those slots back. It found no loss or duplication in the chunk save, `/data merge`, `/clone` or structure templates.
- Three fault checks caught their breaks: the put-back removed, `more_items` not saved, the component given all 512 slots.
- Seen in the client: a fresh Core reads "Chest: 16 slots" with 16 open slots.
- Tests: `CoreChestGameTests.theCoresChestOpensOnlyItsSlotsAndTurnsItsPages` (slots 255, 256 and 511 through a save; saves of 27 and of 256 slots; the component; a placed copy; the drop), `StationGameTests.everyBlockThatHoldsItemsKeepsThemOnceAboardAStation` (the Core's items ride in slot 511), `DebugReadoutGameTests` ("1 of 16 open slots used, 512 in all").

## Known issues
- **A config file written before this change keeps its old numbers.** The defaults changed, but NeoForge leaves a value already in the file alone: a world or install that has `coreChestSlots = 27` and `coreChestMaxSlots = 256` in its config keeps them until the two lines are deleted or edited.
- A Core placed when the start was 27 has 11 slots closed until its station passes 176 blocks. What they hold stays and can be taken out; nothing goes in.
- A hopper or Helper Drone at a Core whose open slots are full now asks about up to 496 closed slots a tick (the open count itself is worked out once a tick).
- An item whose id no longer exists is dropped from `more_items` on load, as a plain container drops it from `Items`.
- A creative pick-block copy of a Core carries the original's `station_id` and owner, so placing it makes two Cores with one station id (it did before this change too).
- While an item's components are collected the Core hands out a copy of its first 256 slots; every caller found runs on the server thread. Whether Sable or Aeronautics collect components from another thread was not checked (their source is not read).

## CC item 2, PR E: a script hears the pilot come and go (`vr_pilot_seated`, `vr_pilot_left`)
- A computer listening to a Helm (`listen()`) now hears two more events, each with the player's name: `vr_pilot_seated` when a player takes that Helm's chair, `vr_pilot_left` when they are gone from it.
- They are `HelmPilotEvent.Seated` and `.Left` (PR D) passed on by `CCEventBridge.onHelmPilotSeated` and `.onHelmPilotLeft` (one listener each: the bus refuses one for the abstract class), to the computers listening to **that Helm only**, not to every Helm on the ship: the chair is the Helm's own. A Helm on no ship is told too.
- This closes the loop of the "player wins" rule (PR B): a seated pilot zeroes the script's input, and `vr_pilot_left` is the script's cue to set it again.
- Docs: `docs/CC_PERIPHERALS.md` (the Helm's event table), `docs/design/ships-and-stations.md` (the event table).
- Test: `AeronauticsGameTests.aListeningComputerHearsItsPilot` (aero suite, X 347,000): a real test player sits and gets up; the listening computer hears one of each with the name; a computer that flies the Helm without listening hears nothing.
- **Fault checks** (`tools/fault.py`, 2026-11-11): 4 of 4 faults caught (the wrong event name, the name left out of each, `vr_pilot_seated` not sent). `AeronauticsGameTests` passes whole.
- **Not in this PR:** `debug helm` naming who flies (the plan put it in C, then here). `debug helm` finds its Helm through a seated player, so a Helm under a script has nobody to find it by; it needs a way to name a Helm with no pilot, which is a small design choice of its own. Left as an idea below.
- **No reviewer agent** (rule 9): the bridge only queues; no saved data, no networking, no new extension point.

## CC item 2, PR D: `HelmPilotEvent` (2026-11-11)
The event of our own that the Helm's pilot-override CC events need first (CLAUDE.md "Extensibility", rule 4; `docs/design/ships-and-stations.md`, CC: Tweaked track, item 2, "The plan").

- **`api.event.HelmPilotEvent.Seated` and `.Left`** (told only): a player took a Helm's chair, or the one who sat there is gone from it. Each carries the level, the Helm's block, its ship's id (null on no ship) and the player's id and name. Posted from the Helm's own tick (`HelmBlockEntity.tellOfPilot`), so within a tick of the change; one pilot giving way to another in a tick is a `Left`, then a `Seated`.
- **The Helm saves whom it last told of** (`told_pilot`, `told_pilot_name`; new, optional): a Helm is written out and read back when its vessel docks or is let go, with its pilot still seated, and must not tell of them again; and a pilot seated when the server stops is told of as gone when the Helm next loads.
- **A Helm broken or taken away under its pilot** has no tick left to tell from, so its seat tells `Left` as it goes (`HelmSeat.tellOfLostHelm`, when the Helm's place is loaded and holds no Helm), with the ship the Helm was on.
- **Not told** (in the event's javadoc): a player who quits a world seated and comes back seated; a Helm replaced by another in the same place within a tick tells `Seated` again with no `Left`; a copy of a Helm (a schematic, `/clone`) carries whom the first told of and tells of them as gone.
- Row in `docs/design/extension-points.md`; `TestEventListeners.HELM_PILOTS` records the events of Helms on ships named `vr_test_...`.

**Test:** `AeronauticsGameTests.aHelmTellsOfItsPilot` (aero): told once when a pilot sits, with their id, name, the Helm and the level; not again when the Helm is read back from what it saved with the pilot seated; told once when they get up, and the Helm forgets them. A Helm saved before this PR (no told tags) with a pilot seated tells of them once; and a Helm removed under a second pilot tells `Left` for them, with the ship.

**Fault checks** (`tools/fault.py`, 2026-11-11): 6 of 6 faults caught, the seat's `Left` among them. The test listener hears `Seated` and `Left` each by its own class: the bus refuses a listener for the abstract `HelmPilotEvent` (an addon must do the same; the javadoc says so).

**Reviewer agent** (rule 9; Opus, on B, C and D together): no blocking bug. Taken from it: `Left` from the seat when the Helm is gone, the read-back step of the test, and the javadoc's "not told". Not verified by it or by a test: that a Helm is saved and read back when its vessel docks (docking does make a new block entity); the told tags are there for that case.

**Not yet:** the CC events `vr_pilot_seated` and `vr_pilot_left` (PR E, on `CCEventBridge`).

## Fix: losing a shell no longer writes over what its wake wrote (2026-11-12)
- The mod review of 2026-11-06 ("`Links.wake` stores the Replicator data from before the shell's arrival", older, confirmed): when a shell is lost its item-paid Replicator jobs end. `Replicator.leftBy` works that out before the mind moves home, and `Replicator.settle` stored that older data after the move, so a dimension the move marked as visited (`noteDimension`) was written over and a set-foot milestone waited for the next login. The same held for `Links.leaveWreck` and the death drops.
- `Replicator.settle` now stores `ReplicatorLogic.endJobs(now, lost)`: the data as it is now, with only the jobs and the unread items taken from what `leftBy` worked out. The order of the saves is unchanged.
- Test: `RecipeInputsTest.endingALostBodysJobsKeepsWhatWasWrittenSince` (a unit test of the pure rule). Fault check: taking the visited list from the older data is caught.
- `HANDOFF.md`: the Station Core's growing storage is no longer "left"; it is built (16 to 512 slots).

## Known issues
- No GameTest drives a lost shell's wake across two dimensions with an item-paid job queued; the existing lost-shell tests cover that the jobs still end.

## Debug: `debug stations` lists every station of a level (2026-11-12)
The owner's yes to idea i124 (`docs/approved-ideas.md`, "Debug tools"); struck there.
- `/void_reclaimer debug stations` (`debug/StationsReadout`): nearest first, each station's name, its heart's block id (a Station Core, a Station Anchor or an addon's heart), its blocks against the most it assembles (or "not assembled"), its Replicator speed, how many of its chest's slots are open, how far it is and whether the asker is in its reach (`station.range`). A station whose chunk has unloaded is given as the level's list last saw it.
- `Stations.hearts(level)`: the loaded hearts of a level, read-only, for the readout.
- Listed in `docs/debug-commands.md`.
- Test: `CoreChestGameTests.theCoresChestGrowsWithItsStation` reads the readout for a Core in the world and for the same Core assembled (50 blocks, from 5,000 blocks away).

## Debug: unread counts for a body and a Replicator (2026-11-12)
The owner's yes to ideas i142 and i148 (`docs/approved-ideas.md`, "Debug tools"); both struck there.
- `/void_reclaimer body get <player>` adds a line: how many saved sections, modules and handed-back items the body keeps that can't be read ("Unread parts kept: 3 (1 section, 2 modules, 0 items to hand back); a missing addon?", or "none").
- `/void_reclaimer replicator unread <player>`: the same for the Replicator's queued jobs and output items; it returns the count.
- Both lines come from `debug/UnreadReadout`, plain functions of the unread lists.
- Listed in `docs/debug-commands.md`.
- Tests: `UnreadReadoutTest` (three unit tests). No GameTest: the commands only print these lines.

## CC item 2, PR F: the autopilot's frame, `faceDirection` and `faceVelocity` (2026-11-11)
The first autopilot PR of ship control at the Helm (`docs/design/ships-and-stations.md`, CC: Tweaked track, item 2, "The plan", "The autopilot").

- **`ship/Autopilot`**, pure: a command a script gives the Helm in place of flying every axis. A sealed interface with one record a command (each is a Lua function of the Helm, so the set is closed); each tick it says where the nose should point, in the world, or nothing. `FaceDirection` (a unit vector, from a way of any length a number can hold; three zeros or a part that is not a finite number is refused, the argument named) and `FaceVelocity` (the way the vessel goes; under its own `SLOWEST`, 0.1 blocks a second, nothing).
- **In the Helm's tick** the command's way is turned into the ship's frame and handed to `AimController.Aimed` as the look, where a pilot's look goes with aim steering: the script's settings say "aim steering" only on a tick its command names a way. So the turn is the pilot's own: no faster than the vessel can stop, eased at the end, through the real thrusters and gyroscopes. A turn axis the script sets with `setInput` wins on that axis; roll is held by the script's RCS lock.
- **The command is part of the script** (`HelmBlockEntity.Script.autopilot`, not saved): it goes with the script's loss and `clearInput()`, and a pilot taking the seat or a clamp taking the vessel ends it where the script's axes are zeroed. Giving a command takes the Helm and counts for the dead man's switch, as ending one does; a command must be renewed like any input. The switch's wording everywhere (the config comment, `docs/CC_PERIPHERALS.md`, the plan) now says so, and that a command ends the hold after a loss.
- **New Lua functions:** `faceDirection(x, y, z)`, `faceVelocity()` (both answer whether the command was kept), `getAutopilot()`, `clearAutopilot()`.
- **Not in this PR, against the plan's line for F:** the wanted velocity (it comes with `holdPosition`, PR G, its first user) and `vr_autopilot_done` (with PR H: neither of these two commands ends, so the event could not be tested here). The plan's line says so.

**Tests:** `AutopilotTest` (unit, 6: the unit vector, what is refused and how it is said, ways of 1e200 and 1e-200, prograde, nothing when going nowhere, and the aim steering turning toward a command's way with a held axis winning). `AeronauticsGameTests` (aero), on the parking hold's rig with its pilot up: `aScriptsFaceDirectionTurnsTheShip` (a ship facing north told to face east points east within a degree 150 ticks on, and is still; the command reads back; three zeros are refused; `clearAutopilot` ends it and leaves the script the Helm) and `aScriptsFaceVelocityTurnsTheShipTheWayItGoes` (its own ship, a gyroscope and no thrusters, so turning does not push it: shoved north, east and up with the script's dampener off it coasts as shoved and turns its nose onto its way within a degree, up as well as round; the turn is made with the script's RCS lock off; `setDampener` and `setInput` leave the command standing; a pilot takes the seat, the command is gone and a new one is answered false). `theHelmIsAPeripheral` lists the four functions.

**Seen to fail** (`tools/fault.py`, `~/Projects/reclaimer-scratch/apf-faults.sh`): 15 of 15 faults caught (5 through `aScriptsFaceDirectionTurnsTheShip`, 7 through `aScriptsFaceVelocityTurnsTheShipTheWayItGoes`, 3 in `FaceDirection.of` through `AutopilotTest`).

**Reviewer agent** (Opus, xhigh; rule 9, an extension of the Helm's script logic): no blocking bug. Taken: the dead man's switch's wording; `FaceDirection.of` scaled by its largest part, with its own message for not-a-number and a constructor that refuses one; "on no ship a command is kept and nothing flies" in the docs; the tests above for the renewal, the seated pilot and the lock off, with a fault each; `FaceVelocity`'s own threshold; the line under "Fixed sets". Not taken: the one-degree checks read a single tick (the largest error over 20 ticks would be stricter).

**Known limits**
- With the script's RCS lock off a command still turns the nose, but the roll is free (the aim steering's rule for a pilot too). On the parking hold's rig, whose yaw jets also roll it, `faceDirection` with the lock off was 34 degrees out after 150 ticks; the lock-off turn is tested on the gyroscope ship.
- **Found while testing, not new with this PR: a ship whose jets cannot turn it cleanly is pushed by the turn.** On the parking hold's rig (yaw and roll jets, no pitch jets, main engines a little off the centre of mass) `faceVelocity` with the dampener off went from 1.2 to 4 blocks a second in seven seconds: the steering asked for pitch, the only thrusters with any pitch were the main engines, and the allocator opened them. A pilot with aim steering and the dampener off looking above that ship's level gets the same. With the dampener on (the default) the hold takes the push back out. It is the allocator's rule that a turn may use any thruster with a lever; see the idea below.
- `faceDirection`'s GameTest turns in yaw only (that rig has no pitch jets); `faceVelocity`'s turns in pitch too, on a gyroscope.
- A way dead astern turns left about (the aim steering's rule).
- `faceVelocity` follows the velocity in the world, not the drift against a matched vessel.

**Still owed in the game:** a real computer calling each function, and a look at a ship turning to a way and following its velocity through a curve.

## Debug: `debug spires` lists the towers the server sees (2026-11-12)
The owner's yes to idea i166 (`docs/approved-ideas.md`, "Debug tools"); struck there.
- `/void_reclaimer debug spires` (`debug/SpiresReadout`): the assembled Terraforming Spire towers of the level, nearest first, each with its position, sector, whether it is at work, and how far it is. It reads the list the Planetary Grid is drawn from (`SpireList`), so it holds only towers in loaded chunks; it returns the count.
- Listed in `docs/debug-commands.md`.
- Tests: `SpiresReadoutTest` (three unit tests). The readout is a plain function of the list.
- Also struck from `docs/approved-ideas.md`: i127 (a test that every enum is under "Fixed sets"), which was already built as `ExtensionPointsListedTest`.

## Test: every block that holds items drops them when broken (2026-11-12)
The owner's yes to idea i106 (`docs/approved-ideas.md`, "Tests and CI"); struck there.
- `StationGameTests.everyBlockThatHoldsItemsDropsThemWhenBroken` (aero suite): each of the 14 blocks of `HOLDERS` is set in the world with 5 nuggets, broken, and must drop exactly 5 (a railgun's spill counts as its flight). The twin of `everyBlockThatHoldsItemsKeepsThemOnceAboardAStation`; a new block that holds items goes in `HOLDERS` and gets both.
- Test-only; nothing in the mod changes.

## Tests: `KeyDefaultsTest` catches default keys that share a key (2026-11-12)
The owner's yes to idea i101 (`docs/approved-ideas.md`, "Tests and CI"); struck there.
- `KeyDefaultsTest` reads `ModKeyMappings.java` and fails when two of our default keys share a key where both can act (the Helm's keys and the body's never act together, as `SeatKeyContext` has it), or when one takes a key vanilla uses in the game, unless the share is in the test's `KNOWN` list with its reason.
- It also fails when a key is written in a shape it can't read, so no key is skipped silently.
- Eight shares are listed as known: Left Alt for the Module Wheel and the body's free look; Q and E for roll against vanilla's drop and inventory keys (at the Helm and in flight, where our code makes vanilla's step aside); X against vanilla's load-hotbar key (twice); P against vanilla's social screen.
- No change to the game.

## Tests: every wither keeps the unread entries (2026-11-12)
The owner's yes to idea i145 (the reviewer's idea; `docs/approved-ideas.md`, "Tests and CI"); struck there.
- `WithersKeepUnreadTest` finds, by reflection, every public method of `BodyData` and of `ReplicatorData` that returns its own type (`withSection`, `plusPending`, `withoutUnlocked` and the rest), calls it on an object that keeps unread entries, and fails naming any method that lost one. A new method is covered the day it is written.
- `BodyData.withUnread` is left out by name: replacing them is its job.
- A third test proves the check can fail, with a stand-in record whose one bad method drops the list.
- The Fabricator is not covered: it keeps its unread lists in the block entity's own fields, not in a value that methods rebuild.
- It boots the game, so it is on `fastTest`'s exclude list in `build.gradle` and runs in `./gradlew test`.
- No change to the game.

## CC item 2, PR G: `holdPosition` (2026-11-11)
The second autopilot PR of ship control at the Helm (`docs/design/ships-and-stations.md`, CC: Tweaked track, item 2, "The plan", "The autopilot").

- **`ship/PositionHold`**, pure: the speed a vessel should have toward a spot. Each of the ship's three axes on its own, as the dampener works: toward the spot, a block a second for each block left, never more than half the thrusters' braking on that axis could stop in the distance left, 8 blocks a second at most, nothing within a hundredth of a block. A weak axis closes more gently: for each block no more than its weaker thrust over 4 (`Rules.damping`, 4 times the dampener's ramp), so the dampener's own loop can follow and the ship does not swing past the spot. An axis without thrusters both ways is not flown (it could not get there, or could not stop there). The numbers are a `Rules` record with one `DEFAULT`.
- **`Autopilot.HoldPosition(x, y, z)`**, the third command. A command is now told an **`Autopilot.Situation`** each tick (the Helm's place in the world, the vessel's velocity and orientation, and what its thrusters can stop along each axis, each way) in place of the bare velocity: the context record the reviewer of PR F asked for. A command may now name **a velocity** as well as a facing (`Autopilot.velocity`, null by default).
- **In the Helm's tick** a command's velocity goes where a matched vessel's speed goes: the dampener stops the drift from it. **The last of a drift is taken off for nothing only on an axis where the command wants no speed** (`Autopilot.atRest`): toward a speed that is not zero the thrusters do the work and burn for it (the reviewer's blocking finding: the wanted speed changes a little each tick, and the exact snap carried the ship along with every thruster shut). The command's velocity stays a ramp under the Helm's speed cap (`Autopilot.underCap`), so the cap's brake does not fight it. The dampener is on for the tick whatever the script set (as aim steering is on for a facing). A command's velocity wins over a matched vessel's.
- **The held point is the Helm**, not the centre of mass: it is the one point of the ship a script can name. `HelmBlockEntity.worldSpot()` reads it.
- **New Lua functions:** `holdPosition()` (here), `holdPosition(x, y, z)`, `getPosition()`; `getAutopilot()` gives the spot.
- The rig's renewal at 80 ticks is the RCS lock again (on as it was), so a test's own dampener stands.

**Tests:** `PositionHoldTest` (unit, 8), `AutopilotTest` (two new: `atRest`, `underCap`). `AeronauticsGameTests` (aero), on the autopilot's rig: `aScriptsHoldPositionBringsAShovedShipBack` (told to hold, then shoved north and east at 3.4 blocks a second: 150 ticks on the Helm is within half a block of its spot and the ship is still; the command and `getPosition` read back) and `aScriptsHoldPositionTakesTheShipToASpot` (a spot six blocks north and two east, the script's dampener off: there within half a block and still, never more than a quarter block past it on the way; two numbers and not-a-number are errors). `theHelmIsAPeripheral` lists the two functions.

**Known limits**
- One command at a time: `holdPosition` cannot be combined with `faceDirection`. The heading under it is the script's RCS lock or its own turn axes.
- A turning ship holds the Helm's place, so the ship swings about its Helm, not its centre of mass.
- An axis with thrusters one way only is not used at all, even where coasting there and braking would do.
- The hold is against the world: next to a moving station it is left behind. Holding a place against a matched vessel is PR H's and I's ground.
- The GameTests move along the rig's north-south and east-west axes. Its roll jets push up and down, so the command holds that axis too, and the tests' distance counts it.
- **The Helm's point is held with the centre of mass's speed.** While the ship turns, the Helm circles its centre and the hold chases it, about the Helm's speed round the centre over the closing rate behind; it settles when the turn ends. (Reviewer's finding 4, not taken: feeding the Helm's own speed into the dampener would make a spinning ship thrust in circles.)
- The ship stops where the wanted speed falls inside the dampener's dead band (0.05 blocks a second): 5 hundredths of a block from the spot for a ship whose thrust is 4 blocks a second each second or more, further for a weaker one (0.4 blocks at a thrust of 0.5).
- The braking the approach counts on is every thruster with any push along the axis, electric ones at full with any charge: an estimate on the high side, which the half share and the gentle closing cover (reviewer's finding 6, not taken).
- `holdPosition()` with no numbers, given again, holds the new place (documented; a `keepAlive()` is an idea below).
- **No GameTest shows that the thrusters do the braking** (fuel or charge drawn): `Autopilot.atRest` is unit-tested, and its use in the tick is one line no test fails without. A closed-loop unit test is an idea below.
- Not tested: a command's velocity winning over a matched vessel's, and a `setInput` move axis under the hold.

**Still owed in the game:** a real computer calling `holdPosition()` on a ship, a push with another ship, and the ship coming back.

## Tests: a docked Helm shows no approach (2026-11-12)
The owner's yes to idea i171 (`docs/approved-ideas.md`, "Tests and CI"); struck there.
- `StationGameTests.aPilotStaysInTheChairThroughDockingAndRelease` now also checks that the Helm's readout gives no approach while its ship is docked (UI 5.3a's server rule), so the HUD's approach block goes.
- The test now sets a second ship with a free Docking Clamp six blocks from the station: without it nothing was in range to show, and the check passed with the rule taken out. With it, the fault check catches the rule's removal.
- No change to the game.

## Fix: the turbine test and the solar panel test shared blocks (2026-11-12)
`SteamTurbineGameTests.aTurbineWithoutFuelOrWaterStandsStill` failed once in a verify run with "the shards melted to 0 mB". Root cause:
its two turbines stood at (327,008, 80, 8) and (327,011, 80, 8), and `SolarPanelGameTests`' first test clears x 327,001 to 327,013 on
the same row and sets panels at 327,010 and 327,011. Both run in one batch, so whichever started second cleared the other's blocks; it
passed whenever the timing was kind.

The turbine tests now stand at z 72, four chunks from the solar row. Test only: no game code changes.

Checked by a run of both classes together: 6 passed.

## CC item 2, PR H: `matchVelocity` under a script, `HelmAutopilotEndedEvent` (2026-11-11)
The third autopilot PR of ship control at the Helm (`docs/design/ships-and-stations.md`, CC: Tweaked track, item 2, "The plan", "The autopilot"). The first of H's two PRs, as D and E were split: the command and its end on the game bus here, the CC event `vr_autopilot_done` next.

- **`Autopilot.MatchVelocity`**, the fourth command. Its velocity is the matched vessel's, which `Autopilot.Situation` now carries (`matched`, null with none in range). A command's velocity already puts the Helm's dampener on for the tick (PR G), so the match works with no pilot, with the ship not parked and with the script's own dampener off.
- **Another vessel's velocity is kept exactly** (`Autopilot.keepsPace`): PR G's rule lets the Helm take the last of a slow drift off for nothing only where a command wants no speed; `matchVelocity` names a real vessel's velocity and keeps the pilot's own Match Speed rule, the last tenth of a block a second taken off exactly.
- **A command can end by itself:** `Autopilot.ended(Situation)` answers a word, or null while the command stands. `matchVelocity` ends `out_of_range` when the matched vessel is too far off or gone. The Helm's tick then drops the command, keeps the script (its axes, its holds) and posts **`HelmAutopilotEndedEvent`** (`api.event`: the level, the Helm's block, the ship's id, the command's name, the reason). Told only.
- **Not told:** a command the script ended or replaced, and one that went with a pilot taking the seat, a clamp taking the vessel or the script's loss. Those are not the command's own end.
- **The match is the command's.** `matchVelocity()` picks the nearest vessel as `matchNearestVessel()` does; the match goes with the command however the command goes: `clearAutopilot()`, another command in its place, another computer taking the Helm, `clearInput()`, the script's loss, and the command's own end. And the command goes, untold, with a match ended by hand (`clearMatchedVessel()`, a `matchNearestVessel()` that finds none). A refused `matchVelocity()` touches nothing (`HelmBlockEntity.nearestVessel` looks without assigning) and still renews the dead man's switch for the Helm's own script.
- **The reason's word is in the API:** `HelmAutopilotEndedEvent.OUT_OF_RANGE`.
- **New Lua function:** `matchVelocity()`. False with no vessel in range (a command the script had before stands), on no ship, and when a command is not kept.
- `docs/design/extension-points.md` has the event's row and `matchVelocity` in the `Autopilot` line of "Fixed sets".

**Tests:** `AutopilotTest.matchVelocityAsksForTheMatchedVesselsVelocityAndEndsWithoutOne` (unit). `AeronauticsGameTests.aScriptsMatchVelocityKeepsPaceAndTellsOfItsEnd` (aero), on the autopilot's rig with a block of stone assembled beside it and sent north at 2 blocks a second: false with nothing beside it; kept beside the stone, the Helm naming the command and the vessel; `clearAutopilot` and `faceVelocity` in its place each end the match; 80 ticks on the ship goes north at the stone's own speed to a thousandth (the exact take-off) and no end was told; a match cleared by hand takes the command with it; the stone removed, the command and the match are gone, the game bus heard `matchVelocity out_of_range` once, and the script still has the Helm. `theHelmIsAPeripheral` lists the function.

**Seen to fail:** 13 of 13 faults caught (`tools/fault.py`): the command's velocity and its end (unit and GameTest), the event's post, the refusal with no vessel, the match going with a cleared and a replaced command, the command dropped at its end, the matched velocity reaching the command, `keepsPace` (unit, and unused in the tick), and the command going with a match cleared by hand.

**Known limits**
- A script that called `matchNearestVessel()` and then `matchVelocity()` loses that match when the command ends or is replaced: the two share the Helm's one matched vessel.
- A pilot who takes the seat while `matchVelocity` runs finds the Helm still matched to that vessel (the pilot's own Match Speed key takes it off).
- The command keeps the vessel's velocity, not a place beside it: the gap left when it was given stays, and drifts with any error.
- The end is told a tick after the vessel leaves range or goes, when the Helm's tick sees it.
- **A free tow, as a pilot's Match Speed is:** under the Helm's dead band no thruster fires and the last of the drift is taken off for nothing each tick, so a ship under `matchVelocity` follows a vessel that speeds up slowly (to about a block a second each second) with every thruster shut. A script makes that automatic. The fix belongs to the take-off rule for pilots and scripts alike (an idea below).
- A listener of `HelmAutopilotEndedEvent` that throws stops the Helm's tick (`ShipRestedEvent` logs and goes on; this one does not yet).
- If a bearing's or hinge's moving part is a vessel of its own, the nearest vessel can be the ship's own part (the pilot's Match Speed has the same hole); not checked.
- No GameTest for a pilot taking the seat under `matchVelocity` telling nothing, nor for a refused `matchVelocity()` leaving a match that is past the picking range and inside the keeping one.

**Still owed in the game:** a real computer calling `matchVelocity()` beside a moving station, and the command ending as the station leaves range.

## Tests: a Station Anchor charges a drone at its share (2026-11-12)
The owner's yes to idea i134 (`docs/approved-ideas.md`, "Tests and CI"); struck there.
- `HelperBatteryGameTests.anAnchorChargesADroneAtItsShareOfACores`: one Helper Drone in a dark box gains charge beside a Station Anchor, then beside a Station Core, five seconds each; the Anchor's gain must be its share of the Core's (`station.anchorDroneChargeShare`, 0.5), within 0.1.
- No change to the game.

## CC item 2, PR H, second half: `vr_autopilot_done` (2026-11-11)
The CC event for a command's own end (`docs/design/ships-and-stations.md`, CC: Tweaked track, item 2, "The autopilot"), on `HelmAutopilotEndedEvent` from the first half.

- **`CCEventBridge.onHelmAutopilotEnded`** queues **`vr_autopilot_done`** on the computers listening to that Helm (`listen()`), with the command's name and how it ended: today `"matchVelocity"`, `"out_of_range"`. To that one Helm, as the pilot's events are: the command was its own.
- A script that gave the command hears it only if it also called `listen()`, as with every `vr_` event (the owner's answer of 2026-11-11: events stay `listen()`).
- Rows in `docs/CC_PERIPHERALS.md` ("Events" of the Helm) and the events table of the design doc.

**Test:** `AeronauticsGameTests.aScriptsMatchVelocityKeepsPaceAndTellsOfItsEnd` (aero): its computer now listens, and hears `vr_autopilot_done`, `matchVelocity`, `out_of_range` exactly once after the matched vessel is removed, and none while the command stands or when the script cleared or replaced it.

**Seen to fail:** 1 of 1 fault caught (`tools/fault.py`): with the bridge's `ListeningComputers.queue` line gone the test fails, "the matched vessel gone, the listening computer heard []".

**Still owed in the game:** a real computer in `os.pullEvent("vr_autopilot_done")` beside a station that moves out of range.

## Debug: `systems list|forget|clear` (idea i003, 2026-11-12)
The owner's yes to idea i003. The log of systems that came online (`online_systems`, the Codex's Journal rows) could only be read in the
Journal and only grew by fitting parts. Three commands under `/void_reclaimer systems`:

- `list <player>`: the log, oldest first, kind and id on each line (`debug/SystemsReadout`). Returns the count.
- `forget <player> <id>`: takes every entry with that id out, frame or sensor (`OnlineSystems.without`), and sends the log to the player.
  The server's next look, about a second later, logs it again if the body still has it, and fires `SystemOnlineEvent` again. It fails
  with a message when the log has no such id. Ids in the log are suggested.
- `clear <player>`: empties the log; the next look logs the body's frame and sensors again.

No saved data changes shape: the commands store an `OnlineSystems` the codec already writes.

Tests: `OnlineSystemsTest.forgettingAnIdTakesItsEntriesAndKeepsTheOrderOfTheRest`, `SystemsReadoutTest` (3),
`SystemsLogGameTests.theSystemsCommandsForgetAndClearTheLog` (main suite, at 405,000). Fault checks, both caught by the GameTest: `clear` storing the log as it was ("clear left ..."), and
`without` keeping every entry ("forgetting a logged id returned 0").

Not seen in the game: whether the HUD's boot plays again after a `forget` or `clear`. The boot is played by the client watching the
body (`BootLayer`), so it may not; the Journal's rows and the event do follow the log.

## Debug: `link outboxes <player>` (idea i030, 2026-11-12)
The owner's yes to idea i030. The outbox logic (`link/Outboxes`: one look a session, a rebuild when the shell is missing, the copy
ending after two saves) could only be followed in the log. `/void_reclaimer link outboxes <player>` prints one line for each outbox:
the shell's id (first 8 characters), its epoch, "a wreck" when it was one, saved once or not, looked at this session or not, whether
its chunk's entities are loaded, whether the shell is in the loaded world and at which epoch (or "an older copy"), and where.

It reads only: `Outboxes.rows(player)` loads no chunk and changes no state. No saved data changes.

Tests: `OutboxesReadoutTest` (3), `LinkOutboxGameTests.theOutboxReadoutSeesTheShellComeAndGo` (main suite, at 79,950). Fault check, caught:
a row that reads a missing shell as there ("a discarded shell reads ...").

## CC item 2, PR I: `approachDock` (2026-11-12)
The last autopilot PR of ship control at the Helm (`docs/design/ships-and-stations.md`, CC: Tweaked track, item 2, "The plan", "The autopilot").

- **`Autopilot.ApproachDock`**, the fifth command: fly in to the nearest free Docking Clamp in range until it takes the vessel. It names all three things a command can: a facing (the nose laid level in the station's frame and snapped to the nearest of its four ways), a wanted up (the station's; new, `Autopilot.level`) and a velocity (toward a spot off the clamp's face, plus the face's own velocity, so a moving station is followed).
- **`Autopilot.Dock`**, in `Autopilot.Situation`: the clamp as the ship sees it, in the world's frame (the way from the hull's block to the clamp's face, the face's normal and velocity, the station's turn, the ship's nose, whether to go in, whether the clamp turned the ship away for good). `DockingApproach.dock` builds it from the same look `getApproach()` reads.
- **Where the hull goes.** The ship's nearest real block to the cell in front of the clamp (`DockingApproach.hullBlock`, looked for again every 10 ticks, kept while going in) is the one brought to that cell: the nearest point of the ship's bounds can be air, and was on the test ship. While the clamp would take the ship (powered, its face clear, no refusal standing, yaw and level within **half** its 10 degrees; then up to the whole 10 once going in, `DockingApproach.readyToSeat`) that block's face is sent half a block past the cell's middle, so it fills the cell and the clamp's own look takes the vessel. Otherwise the ship waits three blocks out along the face's normal: it turns there, and it does not press on a clamp nobody powered. Waiting never ends the command.
- **The clamp is the command's.** It is picked when the command is given and kept until it ends; giving the command again while it stands renews it and keeps the clamp. The pilot's approach readout shows that clamp meanwhile.
- **The closing speed** is `PositionHold.wanted`, as `holdPosition`'s is: it falls with the distance and is never more than the thrusters can stop from.
- **The roll.** `AimController.Request` gained a wanted up (`level`); `Aimed` rolls toward it when no roll key is held. Only this command names one.
- **The ends.** From the Helm's tick, as `matchVelocity`'s is: `out_of_range` when the command's clamp is out of range, gone or took another vessel; `refused` when a cell the vessel would land in is taken (the clamp's `BLOCKED`), and only for a command older than the clamp's two-second memory, so a pilot's earlier try never ends a fresh command (`DockingApproach.turnedAway`). A `MISALIGNED` refusal ends nothing: the ship backs off, lines up and goes in again. **`docked` comes from `ship/DockingAutopilots`**: a dock moves the Helm and its computer into the station's plot and the script is lost with it, so the Helm notes each tick that it flies an approach, and on `ShipDockedEvent` for that vessel (within two ticks, and only if that Helm's script still has the command) `HelmAutopilotEndedEvent` is posted with the Helm's block and the vessel's id as they were before the dock.
- **The reasons' words are in the API:** `HelmAutopilotEndedEvent.DOCKED`, `REFUSED`.
- **New Lua function:** `approachDock()`. False with no free clamp in `dockingRange` (a command the script had before stands), on no ship, and when a command is not kept.
- `docs/CC_PERIPHERALS.md` has the function's row and the event's reasons; `docs/design/extension-points.md` the event's row and `approachDock` in the `Autopilot` line of "Fixed sets".

**Tests:** `AutopilotTest` (unit, six: the facing and the level, closing and waiting, the ends, the aim steering's roll, the approach's two gates, the nearest block) and `DockingApproachMemoryTest` (the approach's copy of the clamp's refusal memory is the clamp's). `AeronauticsGameTests` (aero), on the autopilot's rig with a one-clamp station north of it, the ship set 2 blocks aside, yawed 20 degrees and rolled 15: `aScriptsApproachDockFliesInUntilTheClampTakesTheShip` (the clamp powered: the clamp takes the ship and the game bus hears `approachDock docked` once, with the Helm's old block) and `aScriptsApproachDockWaitsOffAClampThatWouldNotTakeIt` (not powered: the ship lines up and waits off the face, the command stands, nothing is told). `theHelmIsAPeripheral` lists the function.

**Seen to fail:** 24 of 24 faults caught (`tools/fault.py`). Unit: the facing, the level, the seat and the stand-off, the ends, the aim's roll, the margin on going in (both ways), a standing refusal backed off from, the refusal that ends, the nearest block, the clamp's memory. On the real ship: a command that only ever stands off never docks, one that only ever closes does not wait, one that does not turn neither waits lined up nor docks, one that does not roll level never docks, a bounds point in place of the real block never docks, the `docked` end not posted or posted with another block, the Helm not saying it flies in, no refusal with no clamp in range, the dock not reaching the command, and the command's velocity not reaching the tick.

**Known limits**
- **The nearest block is not always one that can reach the cell**: on a hull with a hollow facing the clamp, the nearest block may sit behind others, which then meet the station first. The command waits pressed toward the face until the script gives up.
- **A straight line in.** Nothing steers round the station or anything else on the way; the script must start on the clamp's side.
- **The Helm's dampener drives the centre of mass**, not the hull's block, so a turning ship's block swings while it closes; the wait three blocks out is what keeps that harmless.
- **The docked vessel's own computer never hears `vr_autopilot_done "docked"`**: it moved with the Helm, and the event names the Helm's old block. A script reads `isDocked()` after the dock. A listener on the game bus (an addon, KubeJS) does hear it.
- `DockingAutopilots` is a map in memory, as the plan's commands are never saved: a server stopped in the two ticks between the last approach tick and the dock tells nothing.
- **A clamp worked only by a computer's `dock()` or a player's hand is never flown in to**: the command goes in only to a clamp with a redstone signal (`docs/CC_PERIPHERALS.md` says so).
- **A false `docked` is still possible in one tick**: a pilot who sits down between the Helm's tick and the clamp's look that takes the vessel (the seat zeroes the script in the Helm's next tick, which never comes).
- No GameTest for the `refused` and `out_of_range` ends on a real ship, for a command ended a tick before a dock telling nothing, for a station that is turned or moves, nor for a second clamp in range (unit tests cover the gates).

**Still owed in the game:** a real computer calling `approachDock()` and the clamp taking the ship; the same at a station that drifts.

## Debug: `scene ship` no longer goes back to a wreck (idea i062, 2026-11-12)
The owner's yes to idea i062. `scene ship` went back to any live ship named "Test Ship", so a piece with no Helm stopped a new ship
being built. Now (`debug/TestScenes.ship`):

- it goes back only to a Test Ship that still has a Helm, wherever that ship has flown, as before;
- a Test Ship with no Helm is renamed "Test Ship wreck" (`TestScenes.SHIP_WRECK_NAME`) and left where it is;
- the new ship is built at the scene's spot, or 24 blocks above it for each step a wreck lies within 24 blocks (`TestScenes.shipSpot`),
  so it is never assembled inside the old one.

Tests: `StationGameTests.theShipSceneIsReadyToFly` (aero suite) now breaks the Helm and builds again: the old ship is renamed, there is
one Test Ship, a new one, and it stands clear of the wreck. Fault checks, both caught: going back to any Test Ship ("the ship with no Helm is still named Test Ship"), and
building at the spot whatever lies there ("the new ship was built 0.03 blocks from the wreck").

Not seen in the game. A wreck is never removed, so each one stays until the owner removes it or the world is reset.

## Tests: the chassis codec refuses a basic body that does not fit (idea i123, 2026-11-12)
The owner's yes to idea i123. `Chassis.CODEC` refuses a `basic_body` with a section for a socket the chassis lacks, and one with nothing
in its core socket, but nothing tested either check: reading the item stacks needs the game's registries, so it has to be a GameTest.

`BodyGameTests.aChassisRefusesABasicBodyThatDoesNotFitIt` (main suite) writes the Mech's chassis to JSON, reads it back unchanged,
then reads it with an extra section and with the core socket's section removed, and checks each error names its cause.

Test only: no game code changes. Fault checks, both caught: each of the two checks switched off ("... gave: no error").

## Tests: no codec of ours reads our own registry with `byNameCodec()` (idea i126, 2026-11-12)
The owner's yes to idea i126. `byNameCodec()` reads a bare id as `minecraft:`, which is how the milestone criterion type broke;
`ModCodecs.byName` reads it as ours. `ByNameCodecTest` (in `fastTest`) reads every file under `src/main/java` and fails on a
`byNameCodec()` whose registry is not one of vanilla's (`BuiltInRegistries.`). Today's three uses are all vanilla's item and block
registries, where `minecraft:` is right.

A cast or a call's result before `.byNameCodec()` counts too, as it cannot be shown to be vanilla's.

Test only. Fault check, caught: `TerraformProfile`'s block codec reading the block registry through a cast; the test named the file.

## Debug: `holo <pos> mode <id> [setting]` (idea i179, 2026-11-12)
The owner's yes to idea i179. A Holo Projector could be put into an addon's mode only by CC or `/data merge`. The `holo` command now
has `mode <id> [setting]`: it calls the same `show` the API offers, so the mode refreshes at once, and it takes any id, so a mode
nothing registered can be shown too (kept, doing nothing, as a removed addon's would be). Registered ids are suggested.

Tests: `HoloGameTests.theHoloCommandShowsAnyMode` (main suite, at 132,300). Fault check, caught: the setting dropped ("the setting reads").

Not seen in the game: the command was run only by the GameTest.

## Tests: a recipe gives a shell of a datapack chassis (idea i122, 2026-11-12)
The owner's yes to idea i122. A Replicator recipe could already give a Remote Shell with a `shell_body` component, but nothing
documented or tested it. The test pack now has `replicator/tripod_shell` (a Drone Shell item with `shell_body` set to the pack's
tripod), and `docs/design/extension-points.md` says how to write one beside the component's row. No game code changed.

Tests: `RemoteShellGameTests.aRecipeGivesAShellOfADatapackChassis` (main suite, at 149,800 / z 1,200): the recipe is queued, the job
ends, the delivered item still carries the component, and it unfolds into the tripod. Fault check, caught: the recipe naming another chassis ("the delivered shell is of void_reclaimer:mech").

Riding along (idea i128, docs only): the `gametest` skill now says to fault a neighbour rule by swapping in another block, not by
breaking one.

Idea i081 struck as already done: `aSignalMapperShowsTheSeatAndTheRelays` now sets the level's other relays aside before it reads
the map, and `tools/gametest.sh main Relay` passes (18 tests, 2026-11-12), the run that used to fail.

## API: a milestone criterion names its parts (idea i075, first half, 2026-11-12)
The owner's yes to idea i075. `MilestoneCriteria.parts` looked inside the built-in `all_of` only, by class, so an addon's own
combining criterion (an `any_of`) hid what it held: its `items_made` items were never tracked and its `blocks_placed` count never
raised the placement cap. `api.milestone.MilestoneCriterion` now has `children()` (default: none), `all_of` returns its criteria
from it, and `parts` follows it. Nothing built in changes: `all_of` was the only combining criterion.

The idea's second half (a warning at load when `milestone_reached` names an unknown or later milestone) is not done and stays on
the approved list.

Tests: `ReplicatorLogicTest.partsLookInsideAnAddonsCombiningCriterion` (unit; it boots the game, so `./gradlew test`, not `fastTest`). Fault check, caught: `parts` looking inside `all_of` only, by class ("22 tests completed, 1 failed").

## CC item 2: the dock ends' GameTests (2026-11-12)
Tests only: the GameTest cases PR I's note (`approachDock`) left owed. No game code changed.

- **The rig takes a step.** `AeronauticsGameTests.approachDock(...)` has a second form with a step run first on every tick it watches (`DockRig`: the server, the station's name, the peripheral, the computer, the Helm, the ship). The rig now also keeps the script speaking after the station is gone.
- `aScriptsApproachDockIsRefusedByATakenCellAndGivenAgainDocks` (clamp powered): a block nothing bumps into (`structure_void`) stands in the station's plot where the block behind the bow would land. The command ends `refused` once, the Helm reads no command and is still the script's. The cell freed and the command given again in the same tick, while the clamp still remembers the refusal, the game bus hears `refused` then `docked`.
- `aScriptsApproachDockEndsWhenItsClampIsGone` (no signal): the station removed while the ship waits; `out_of_range` once, the script keeps the Helm.
- `aScriptsApproachDockEndsWhenItsClampTakesAnotherVessel` (no signal): a block of stone made a vessel in the cell at the clamp's face and docked by hand while the ship waits; `out_of_range` once, nothing told `docked` for the ship that still flies.
- `aDockAfterTheScriptEndedItsApproachIsNotToldAsTheCommandsEnd` (no signal): the waiting ship set with its bow in the cell; two ticks on, in one tick, `clearAutopilot()` and the clamp's `dock()` by hand. The clamp takes the ship and no end is told.
- `StationGameTests.aClampTellsOfAShipDockedAndLetGo` (the reviewer's assert): a ship docked by hand, with no Helm flying it in, is no autopilot command's end.

- **A fix to a test on `main`: `StationGameTests.aHelmShowsTheWayInToAClamp` runs in a batch of its own (`docking_range`).** For 12 ticks it sets the config `ship.dockingRange` to 1, which every Helm on the server reads. A script's `approachDock` in another test that stood during those ticks ended `out_of_range` at once, and its ship never moved: the first whole-suite run of this PR failed that way, the same test each time (`aDockAfterTheScriptEndedItsApproachIsNotToldAsTheCommandsEnd`). PR I's two tests on `main` share the rig and passed only by where they fall in the run. Tests of one batch run side by side; batches run one after another.
- **The rig's failures say how it stood**: whether the command was kept, what the Helm said then and at the end, the tick the command went and the ends told. That is how the cause above was read.

**Seen to fail:** 5 of 5 faults caught (`tools/fault.py`): a refusal that never ends the command; one that ends a command given a moment ago (the retry then reads `refused` twice and no `docked`); no `out_of_range` for a clamp that is gone; a command that keeps a clamp holding another vessel; `docked` told without asking the Helm's script. The assert in `StationGameTests` has no fault of its own: nothing in the code today can make it fail short of removing the whole attribution.

**Known limits** (of PR I's list, what is still not on a real ship): a station that is turned or moves, and a second clamp in range. The one-tick false `docked` for a pilot sitting down stays as it was.

## CC: `setMode` and `getModes` on the Holo Projector (approved idea i167, 2026-11-12)
A program can now choose any registered Holo Projector mode, an addon's too, the way `setSource` chooses a readout. Only the peripheral changed (`compat/cc/HoloPeripheral`): no saved data, no packet, nothing in `display/`.

- **`getModes()`**: every id in `void_reclaimer:holo_mode`, by the names `getMode()` gives (ours bare, an addon's by its whole id), sorted.
- **`setMode(mode[, subject])`**: a bare id means ours. A mode that is not registered is refused (`false, "unknown_mode"`), so a program cannot put a projector into the kept-and-does-nothing state of a removed addon's mode.
  - **An addon's mode** goes through `HoloProjector.show(mode, subject)`, the same call an addon's own code makes: the subject is handed over as it is and the mode's refresh runs at once. A subject longer than 256 characters is refused (`"bad_subject"`): it is saved with the block and sent to every client.
  - **Ours are set up as their own functions set them**: `"model"` needs a model id (`setModel`'s rule), `"globe"` a globe's name (`"unknown_globe"` otherwise), `"map"` takes `"network"` or nothing, and `"text"`, `"readout"`, `"body"` and `"ship"` take no subject (one given is dropped). `"readout"` keeps the chosen source and composes at once; `"text"` starts empty.
- `docs/CC_PERIPHERALS.md` has both rows; `docs/design/plans.md` ("Modes") and the `holo_mode` row of `docs/design/extension-points.md` say a program can choose one. The idea's line is gone from `docs/approved-ideas.md`.

**Tests:** `CCPeripheralGameTests.theHoloProjectorIsAPeripheral` (main): both functions are on the block; `getModes()` is the seven built-ins and the GameTest pack's `void_reclaimer_test:tally`; `setMode` for that mode with a subject (the mode, the subject and the first refresh's line), an unregistered id, a bare `tally`, a subject of 257 characters and of 256; each built-in with a good and a bad subject, by a bare and a whole id; the four with no subject drop one given.

**Seen to fail:** 9 of 9 faults caught (`tools/fault.py`): an unregistered mode taken; the subject not handed to an addon's mode; a subject kept by one of ours; the length limit off by one; `model` with no id taken; `globe` not checked; `map network` showing a plain map; `map` with any subject taken; `getModes` giving whole ids.

**Still owed in the game:** a real computer calling `setMode` (no addon mode exists outside the GameTest pack, so `setMode("globe", "earth")` and `getModes()` are what a player can try).

## Milestones: a warning at server start for a `milestone_reached` that cannot work (idea i075, second half, 2026-11-12)
The owner's yes to idea i075. A datapack's `milestone_reached` naming a milestone that does not exist (a typo) could never be
met, so the milestone behind it and every recipe it gates stayed locked with nothing said. `replicator.MilestoneChecks` now reads
every milestone as the server starts and warns once in the log for each `milestone_reached` that names an unknown milestone,
its own milestone, or one ordered after the milestone asking. It only logs: nothing is refused or changed, and saves load as before.

Tests: `ReplicatorLogicTest.aMilestoneThatWaitsForAnUnknownOrLaterOneIsReported` and `theBuiltInMilestonesWaitOnlyForEarlierOnes`
(unit; they boot the game, so `./gradlew test`, not `fastTest`). Fault check, caught: an unknown milestone read as the first one ("24 tests completed, 1 failed", the unknown-or-later test).

Not seen in a running server's log with a broken datapack: the listener itself (`ServerStartedEvent`) is two lines and has no test.

Riding along (idea i014, docs only): the `gametest` skill now says that a test for what Create carries uses a real pipe or funnel.
It went into the skill, not `CLAUDE.md`, by the "Where text goes" rule (how-to lives in a skill).

## Tests: the Backup Core waiting line aboard ships (approved idea i138, 2026-11-12)
The reviewer asked for four tests of the waiting line (`BackupCores.admit`). Two were already there (`BackupCoreGameTests.theLineJoinsInOrderAndAGoneCoreLeavesIt`: a gone waiting core leaves the line, two waiting cores are taken in order). This adds the two that need a ship. Tests only (`StationGameTests`, the aero suite).

- **`aWaitingBackupCoreKeepsItsPlaceWhileItsShipIsUnloaded`**: a core aboard a ship is put in line with room on the list while its ship is unloaded; offered the slot, it neither joins (nothing can be read there) nor leaves the line; once the ship is back it joins.
- **`aWaitingCoreDoesNotTakeTheSlotOfACoreBuiltIntoAStation`**: a full list, one of its cores on a station's hull, and a fourth core waiting. The station is assembled (a real Sable assembly) and set down again (`StationAssembly.disassemble`); 50 ticks after each, the moved core has its slot (aboard, then in the world) and the fourth still waits: `ADMIT_DELAY_TICKS` (40) covers both moves. Then a listed core is broken and the fourth joins.
- The idea's line is gone from `docs/approved-ideas.md`.

**Seen to fail:** 3 of 3 faults caught (`tools/fault.py`, each in `BackupCores`): `admit` not skipping a core aboard an unloaded ship ("the waiting core left the line while its ship was unloaded"); `ADMIT_DELAY_TICKS` at 0 ("built into the station: the core lost its slot; the fourth core is not waiting", so the wait is what keeps a moved core's slot); `admit` not stopping at a full list.

## Rule: only game code counts toward the full CI (owner, 2026-11-12)
The owner's answer of 2026-11-12: a merge that touches only tests (`gametest/`, `gametest_pack`, `src/test`), tools or docs no
longer counts toward the full CI after every fifth merge. `CLAUDE.md` rule 8, `HANDOFF.md` and `docs/testing.md` say so.

## Tests: no two GameTests clear the same blocks (the owner's yes of 2026-11-12)
- **`GameTestSpotsTest`** (a unit test, in `fastTest`) reads every class in `gametest/`, works out the cube each
  `inLoadedArea` and `inEntityTickingArea` call sets to air, and fails with the list when two tests' cubes share a block.
  It reads a `new BlockPos` of numbers, a local or a class constant holding one, and `east`, `offset` and the like on those:
  430 calls today. The 84 others (a method's parameter, a cloud's centre, another class's constant) it leaves out, and a
  second test fails if fewer than 400 are worked out or the ones left out pass a quarter of them, so the net cannot quietly
  catch less.
- **What may share a spot:** tests in batches of different names (they never run together), and restart tests (each runs
  alone on its own world). A helper that several tests call with one constant (`AsteroidGameTests.withRock`) counts as one
  test: those bodies clear, check and clean up within one tick.
- **It found 19 pairs, and 15 tests moved** to their own spots, each by a multiple of 16 blocks so nothing shifts within its
  chunk: eight in `CCPeripheralGameTests`, two in `HullGameTests`,
  and one each in `AsteroidGameTests`, `BackupCoreGameTests`, `MainWreckGameTests`, `MiningLaserGameTests` and
  `SchematicGameTests`. Six of the pairs stood on the very same block. None was failing: most bodies run within one tick, so sharing only bites once a test waits. All 15
  pass at their new spots.
- **Seen to fail:** on the 19 real pairs before the moves, and its own sample with two cubes one block apart, then touching.

## Tests: a dev run without CC: Tweaked starts (approved idea i191, 2026-11-12)
CC: Tweaked is optional, and a dev run without it died on start: outside production NeoForge loads every `@GameTestHolder` class and asks it for its methods, and a class with a CC type anywhere in it cannot be loaded with CC absent (`NoClassDefFoundError`, first seen 2026-11-07). Test infrastructure only; nothing a player runs changes, since production registers no GameTests.

- **`gametest/GameTestHolders`** and **`mixin/GameTestHoldersMixin`**: two redirects in NeoForge's `GameTestHooks.addGameTestMethods`, of the class load and of `getDeclaredMethods()`. A class of ours (`com.voidreclaimer.gametest.`) that fails on a CC class (`dan200/computercraft/`) while CC is not loaded registers no tests, and the log says "GameTests of X are not registered: they need CC: Tweaked, which is not loaded". With CC loaded, for any other missing class, or for another mod's holder, the error is thrown as before.
- **Both redirects are needed.** The first try guarded only `getDeclaredMethods()` and the run still died one line earlier: the class load itself fails when a CC type is in a catch clause (`LuaException`) or a field.
- **`-PwithoutCC`** (`build.gradle`) leaves CC off `localRuntime` for any Gradle run. `docs/testing.md` and `docs/debug-commands.md` have the command; `docs/design/ships-and-stations.md` ("Optional like JEI") says a dev run without CC starts. The idea's line is gone from `docs/approved-ideas.md`.
- **Seen working:** `./gradlew runGameTestServer -PwithoutCC -PgametestFilter=GameTestMemoryTests` started, logged nine classes left out (`AeronauticsGameTests`, `CCPeripheralGameTests`, `ClimateShieldGameTests`, `HeaterGameTests`, `LaunchComplexGameTests`, `MonolithGameTests`, `RelayGameTests`, `SectorGameTests`, `StationGameTests`) and ended "All 2 required tests passed"; with only the second redirect it ended with the error. With CC as usual, `CCPeripheralGameTests` registers and passes and no class is left out.
- **What a run without CC does not show:** the nine classes hold a large part of both suites, so it proves the mod starts and the other classes' tests run, not that those nine pass without CC. No client was started without CC.

**Tests:** `GameTestHoldersTest` (unit, in `fastTest`): the rule that decides a class is left out (`skips`): ours, a CC class by slashes or dots, CC absent; never with CC loaded, for another missing class, no class named, another mod's holder, or a package that only starts alike. The mixin has no automatic test, since every checked run has CC: after changing either class, run the command above by hand.

**Seen to fail:** 3 of 3 faults caught (`tools/fault.py`, unit): left out with CC loaded too; left out for any missing class; another package that starts alike taken for ours. And the run itself: with only the `getDeclaredMethods()` redirect the server died without CC.

**Correction to the `cc-dock-ends` entry** ("A guard for config set by a GameTest" under "Ideas for the owner"; it is folded into `PROGRESS.md`, which is not edited by hand, so the correction stands here): 58 GameTests set a config value, 44 in a batch of their own and 14 in the shared default batch; it said "two dozen GameTest classes ... most beside every other test of their batch". The 14 are listed for the owner in `~/Projects/reclaimer-scratch/config-set-shared-batch.md`.

## Tests: a watch of a ship's history that outlasts what the history keeps (approved idea i139, 2026-11-12)
`ShipHistory` keeps 40 ticks (`KEPT`). A test that read it once at its end lost a peak when its 20 watches took 42 game ticks under load (2026-11-06), and the fix then was to fold the history in by hand at every watch. Tests only; `ship/motion` is not touched.

- **`gametest/ShipWatch`**: `ShipWatch.of(ship, since)` copies the ship's samples from after game tick `since`, what the history still has of them at once and then every tick as it comes, until `close()` or until the ship is gone. `samples()` gives them oldest first. It is filled after every level tick from the history itself (`TestEventListeners.watchShips`, lowest priority, so after the history's own sample), which only the GameTest server has on its bus.
- **Where the idea put it:** the idea's text said `ShipHistory.watch(ship, since)`. It is a class of its own in `gametest/`, so nothing a player runs holds test state.
- **`ShipSpeedLimitGameTests.pushIntoPlate`** (the five push tests) reads the pushed deck's highest top and both decks' furthest tick through two watches, once, when its watches end; `highestTop` and `furthestInATick` take a watch's samples. The same ticks are read as before.
- The `gametest` skill says to use it.

**Tests:** `ShipWatchTest` (unit, in `fastTest`): only ticks after the start; overlapping reads add each tick once; 100 ticks through a history of 40; a tick sampled again replaces its first sample; a gap stays a gap. `ShipHistoryGameTests.aWatchHasEveryTickLongerThanTheHistoryKeeps` (main): a drifting deck watched for 60 ticks has every one, in order, where the history has 40, and a closed watch stays as it was.

**Seen to fail:** 4 of 4 faults caught (`tools/fault.py`): ticks from before the start taken; a tick sampled again kept twice; the watch not filled each tick ("40 samples over 60 game ticks"); a closed watch going on ("65 samples, 60 when it was closed").

## Datapacks: a warning at server start for an id that names nothing (i104)
- **`registry/DatapackChecks`**: as a server starts it looks up every id these entries name and warns once in the log for
  each that does not exist, with the entry and the field it is written in: a Replicator recipe's `category` and `milestone`,
  a fabricating recipe's `milestone`, a chassis's `size_class`, a space weather's `milestone`, `exposure` and effect types,
  a hint's `when`, `until` and `after`, a codex entry's `after` and `category`, a relic's `loot` and `prize`. For example:
  `Replicator recipe pack:drill names the milestone void_reclaimer:frist_dust in "milestone", which does not exist`.
  It only warns: the entry stays as loaded.
- **Our own data is clean.** `ExtensionGameTests.onlyTheTestPacksDanglingIdsAreFound` runs the check on the GameTest server
  and expects exactly the two ids the test pack leaves dangling on purpose (a hint's condition, a codex entry's category),
  so a typo in our own recipes or chassis now fails a test. `DatapackChecksTest` (unit) covers the line and the optional
  fields.
- **Seen to fail:** a typo put into a generated recipe's milestone was found by the GameTest (`tools/fault.py`).
- `docs/design/extension-points.md` has the list, and says a new id field joins the check.
- **Not seen in a real server log** (the GameTest server's log shows the two warnings).

## Debug: `fabricator unreadable <pos> [id|component]` (i192, the command)
- **The command** (`/void_reclaimer fabricator unreadable <pos> [id|component]`, beside `replicator unreadable`) gives the
  Fabricator at `pos` an item it can't read, kept with its output as a gone mod's would be: `id` (the default) is an item
  whose id names nothing, `component` a stick with a component that names nothing. It returns what the Fabricator now holds
  unread, and fails with "No Fabricator at ..." anywhere else. It is for looking at the unread count, the break warning and
  the save without removing a mod.
- `FabricatorBlockEntity.keepUnread` is public for it; `UnreadReadout.unreadableItem` makes the two saved items.
- **Test:** `FabricatorGameTests.theDebugCommandPlantsUnreadableItems` runs the command three ways (both kinds, and at a spot
  with no Fabricator), then makes the Fabricator read its unread list again: a saved apple planted beside them goes back to
  the output, the two planted items stay, counted and saved as planted. Seen to fail with the `id` item made readable.
- `docs/debug-commands.md` lists it.
- **Not seen in the game:** the command typed by hand, and the Fabricator's screen with a planted item.
- **Left of i192:** `link census` counting Fabricators' unread entries (`ItemCensus` is compared for equality in many link
  tests, so it wants a careful pass), and the strict "can't be read" rule written beside extensibility rule 9.

## Fabricator: the goggles say "N kept for a missing mod" (i141)
- **The line.** A Fabricator that keeps saved things it can't read (a job, a job's items or the output's items, from a mod
  that has gone) now says so on Create's goggles and in Jade, in yellow: "N kept for a missing mod". So a player sees why
  items seem gone before breaking it, which loses them. With none kept there is no line.
- **How the client knows.** The client is still sent none of the unread things. The update tag carries their count alone
  (`unread_held`, written only when above zero, never saved); `addMachineLines` shows the larger of that and
  `unreadHeld()`, so the server and the client build the same line. The Fabricator's own check every `SYNC_TICKS` sends
  the change.
- **Test:** `FabricatorGameTests.theGogglesSayWhatIsKeptForAMissingMod`: no line and no count with nothing kept; with two
  kept, the server's line says 2, the update tag holds no `unread_output`, and a block entity loaded from that tag holds
  nothing unread yet says 2; a save holds no count. Seen to fail with the count sent as 0, and with the unread things
  left in the update tag.
- `docs/design/replicator-and-tools.md` ("Saved jobs") says it.
- **Not seen in the game:** the line under real goggles and in Jade. `/void_reclaimer fabricator unreadable <pos>` shows it.

## `ShipMotion` forgets ships it no longer sees (i055)
- **What changed.** `body/ShipMotion` kept a gone ship's last poses for the whole session. `watch`, which each body runs
  every tick, now first drops every ship not seen within the 20-tick window (`forget`). Nothing reads poses that old, so
  speeds, spin and `history` are as before; only the map shrinks. It runs every tick and not at a world unload, so it
  needs no event and is the same on both sides.
- **A second case it closes.** The map is one per side for the session, keyed by ship id with game ticks. Poses from a
  world left in this session whose game time was ahead of the next world's are dropped at once: before, a ship with the
  same id there would have been measured against them.
- **Tests:** `ShipMotionTest.aShipNotSeenForTheWindowIsForgotten` (kept through 20 ticks, dropped at 21, the ship still
  near keeps its history) and `aShipSeenInAnotherWorldsFutureIsForgotten`. Both seen to fail with `forget` cut down to
  empty entries only. `aBodyKeepsTrackOfAShipBeforeTouchingIt` and four spin tests pass with it.
- **Not tested:** that `watch` calls `forget`; it needs Sable's lookup, so no unit test reaches it, and the server's map
  is shared by a whole GameTest run.

## Debug: `/vrphoto tooltip [item]` prints a tooltip as text (i132)
- **The command.** `/vrphoto tooltip` prints the tooltip of what the main hand holds; `/vrphoto tooltip <item>` that of any
  item written as `/give` takes it, components in brackets included. The lines are the ones the game would draw (other
  mods' lines, and the advanced ones when F3+H is on), numbered, in chat and in the log under `[tooltip]`; a blank line
  reads "(blank)" and a coloured line ends with its colour. An empty hand says "Nothing in the main hand". It does not
  enter photo mode. In the headless client: `tools/client-test/quick.sh cmd "/vrphoto tooltip"`, then grep the log.
- `client/debug/TooltipText` is the pure formatter (`TooltipTextTest`); `client/camera/PhotoScript` holds the command, with
  the other client debug commands. `docs/debug-commands.md` lists it (`DebugCommandsListedTest` failed until it did).
- **Seen in the headless client:** an empty hand, a held compass, `minecraft:diamond_sword` (six lines, the blank one and
  the colours said) and a stick with a custom name in brackets.

## GameTest failures say the game tick (i020, the first half)
- **The line.** After the game's own "NAME failed at X, Y, Z! ..." the log now has "NAME failed in game tick N, M ms into
  the test" (`gametest/TickReporter`, set as the reporter when the GameTest server is about to start, and nowhere else).
  It hands every call on to the game's own reporter first, so nothing that reads "failed at" changes.
- `tools/verify.sh` and `tools/ci-local.sh` print that line with the failure.
- **Tests:** `TickReporterTest` (the words). Seen in a real run: a test made to fail printed
  "thedebugcommandplantsunreadableitems failed in game tick 34, 379 ms into the test" under the game's line.
- **Left of i020:** a log line when a ship is assembled or removed. It needs a hook on Sable's side that we do not use
  yet; the line in `docs/approved-ideas.md` now says so.

## CC: every end of an autopilot command is told, with its cause (n1112l, 2026-11-12)
`HelmAutopilotEndedEvent`, and `vr_autopilot_done` to a computer listening to the Helm, were told only for a command's own end (`out_of_range`, `refused`, `docked` for `approachDock`). A script that lost its command to a pilot, to another computer or to its own crash heard nothing. Now every end is told once.

- **New reason words** (constants on the event, mirrored on `ship/Autopilot`):
  - `cleared`: the script ended the command (`clearAutopilot`), let go of the Helm (`clearInput`), or the match `matchVelocity` kept pace with was ended by hand (`clearMatchedVessel`, a `matchNearestVessel` that found none).
  - `replaced`: a command of another name from the same computer took its place, or another computer took the Helm, with a command or without (`setInput`, `setDampener`, `setRcsLock`).
  - `pilot`: a player took the chair.
  - `script_lost`: the computer was cut off, or silent past `helmScriptTimeout`.
  - `docked` now also for a clamp that takes the vessel under any command, not only `approachDock`'s own clamp.
- **A renewal is no end.** A command of the same name given again by the same computer goes on and tells nothing: scripts renew `faceDirection` and `holdPosition` that way, with new numbers, every few seconds.
- **Where they are posted** (`ship/HelmBlockEntity`): `tellEnded` from `scriptAutopilot`, the three input setters (`tellTaken`), `clearAutopilot`, `clearScript`, `dropPaceCommand`, `scriptLost` and the tick that idles a script which cannot fly. Each posts after the Helm's state is set, so a listener that reads the Helm sees it as it now is.
- **`ship/DockingAutopilots`** now follows every Helm under any command, keyed by ship and Helm block (it was one Helm a ship), and a command says it stands from the call that gives it (`scriptAutopilot`), not from the Helm's next tick: a clamp can take the vessel in between.
- `getShip()` on the event can be null: a Helm on no ship keeps a command and can have it ended.
- **Not told:** a command that goes with its Helm, the block broken, its chunk unloaded or the server stopped.
- Docs: `docs/CC_PERIPHERALS.md` (`vr_autopilot_done`), `docs/design/extension-points.md` (the event's row), `docs/design/ships-and-stations.md` ("The autopilot").

**Tests** (`AeronauticsGameTests`, aero suite):
- `aScriptsMatchVelocityKeepsPaceAndTellsOfItsEnd` now expects the five ends in order (`cleared`, `replaced` twice, `cleared` for the match ended by hand, `out_of_range`), on the bus and at the listening computer.
- `aDockAfterTheScriptEndedItsApproachIsNotToldAsTheCommandsEnd` now expects `approachDock cleared` and no `docked`.
- New: `aClampTakingAShipUnderAnotherCommandEndsThatCommandDocked` (X 365_000), `aPilotTakingTheSeatEndsAScriptsCommandAndTellsOfIt` (362_000), `aLostScriptsCommandIsToldAsEnded` (363_000), `aCommandGivenAgainGoesOnAndOneTakenAwayIsToldReplaced` (364_000).

- New after the review: `aClampTakingAShipThatHeldAWhileEndsItsHoldDocked` (367_000; the hold stands ten ticks before the dock, so only the Helm's tick has spoken for it) and `anotherComputersMatchVelocityKeepsItsMatchUntilAPilotSits` (368_000).

**Review** (the reviewer agent, Opus; nothing blocking). Three fixes came of it, two for bugs older than this change that it would now have told scripts of:
- Another computer's `matchVelocity()` answered true and lost its match in the same call (the takeover dropped it), so it ended `out_of_range` a tick later. The match is now set after the takeover.
- A pilot taking the seat from a script's `matchVelocity` left the match behind, so the pilot's dampener kept pace with the script's vessel. The match now goes with the command.
- A Helm that is gone (its vessel docked, its block broken) tells nothing more: a computer's call that still reaches the old block entity can no longer tell a second end after `docked`. No test covers this one (the test listener does not record an end with no ship).
- Docs made exact: where each reason is posted from, what stands after `replaced`, and that a vessel taken apart by something other than a clamp is not told.

**Seen to fail** (`tools/fault.py`, cold): ten faults, ten caught, and after the review three more, three caught: the tick speaking to `DockingAutopilots` for `approachDock` only (the held-a-while test: "the game bus was told [approachDock cleared]"), the match set before the takeover, and the match left behind under a pilot. No `pilot` tell from the tick; no `script_lost` tell; the same-name rule dropped both ways (every new command an end; no end for a command of another name); no tell when another computer takes the Helm; `DockingAutopilots` back to `approachDock` only; no word to `DockingAutopilots` from the call that gives a command (the first form of the dock test did not catch this one, the approach's own line was still fresh, so the test now ends the approach six ticks before the hold); no `cleared` from `clearAutopilot`, from `clearInput`, from a match ended by hand.

**In-game check still owed (client):** a real computer running `os.pullEvent("vr_autopilot_done")` while a player sits down at its Helm, and while its own program calls `clearAutopilot()`.

## Known issues
- Not covered by a test (the reviewer's list): `pilot` told from a script's own call while a pilot sits; a ship with two Helms taken by a clamp; a Helm on no ship (an end with no ship); a gone Helm telling nothing.
- `aLostScriptsCommandIsToldAsEnded`'s lost computer never listened, so "it hears nothing" is not checked there.

## The log says when a ship joins or leaves a level (i020, the second half)
- **The owner's answers (2026-11-12, the running page):** "Build the ship lines next", then "Also in the real game, at
  debug level".
- **The lines.** `[ships] ship 1a2b3c4d added to LEVEL in game tick N`, and `unloaded from` (still in the save) or
  `removed from` (gone for good) when it leaves (`ship/ShipLog`, started beside `Relays.init()`). They come from Sable's
  public observer (`SubLevelObserver`, the hook `link/Relays` already uses), so no new hook on Sable's side was needed.
- **At debug level, everywhere.** A player's `latest.log` stays quiet; `debug.log`, and every dev, GameTest and CI run
  (which log at debug level), have them. "Added" covers a ship newly assembled and one loaded from the save: the observer
  does not tell them apart.
- **Tests:** `ShipLogTest` (the words). Seen in a real GameTest run's log.
- i020 is done and off `docs/approved-ideas.md`.

## Debug: `/vrphoto layers` lists every HUD layer (i156)
- **The command.** `/vrphoto layers` prints every HUD layer of the next frame, ours, vanilla's and other mods', numbered in
  the order drawn, in chat and the log (`[layers]`), with "(hidden)" after one whose drawing was cancelled: by the client
  config's `hud.hiddenLayers`, by the goggles rule at a Helm, or by another mod. The ids are the ones `hiddenLayers` takes.
- **How.** `client/debug/LayerCensus` listens to NeoForge's layer event last of all, cancelled ones included, for one frame
  when asked, and prints at the frame's end. It reads no private field of the game. `lines` is pure (`LayerCensusTest`).
- `docs/debug-commands.md` lists it; `docs/design/ui.md` ("Hiding a layer") points to it.

## A throwing addon handler no longer breaks a crash or a push (i153)
- **What changed.** `ShipCrashEvent` (`ship/ShipCrash.breakBlock`) and `ShipPushedEvent` (both posts in `ship/ShipPush`) now
  go through `ShipEvents.ask`, as the ship layer's own events do: a handler that throws is logged once for each place it
  throws, and the block breaks, or the push goes on, as if no addon had answered. Before, the throw ended the server tick
  or the entity's tick it ran in.
- **`ShipEvents` stays in `ship/motion`.** The idea said to move it to `ship/` and make it public; it is public already and
  `station/` uses it from there, so nothing moved (the owner, 2026-11-12, the running page: keep it where it is).
- **Tests:** `ExtensionGameTests.aThrowingCrashListenerCostsOnlyItself` (a block whose listener throws breaks; one whose
  listener cancels stays; fault caught); `HeldPlayerGameTests.aMobsHardLandingPushesTheDeckByItsSize`, whose last cow's listener now
  throws and still pushes (fault caught). `ShipCrash.breakBlock` is public for the first.
- `docs/design/extension-points.md`: the two events' rows say it.
- **i061 (`debug shipspeed` reads as a crash) is off the list, unbuilt.** The "real stop only" rule answers it since
  2026-11-06: a ship whose speed is set breaks something only if it closes on it
  (`ShipCrashGameTests.aShipSpeedingAwayFromABlockBreaksNothing`), and a ship set flying into a block beside it really
  does hit it.

## List rows have names in the GUI debug list (i002)
- **What changed.** `quick.sh gui` and F6's `debug/gui.txt` listed a list row as a bare box, since a row draws itself and
  carries no message. A widget with no message is now listed by the title it gives the narrator, cut to 60 characters
  (`GuiLayout.name`, pure; `client/debug/GuiDebug.narrated` asks the widget). Every row on every screen gets it, rows
  written later too, with no change to any widget.
- **Not done as the idea worded it:** the rows' own messages stay empty. Each row already gives the narrator its own
  title (`RecipeRows`), so narration gained nothing from a message, and a row's content changes as the list scrolls.
- **Tests:** `GuiLayoutTest` (a button keeps its words, a row goes by its narration, a long one is cut). Seen in the
  headless client: the Replicator's rows read "Body Blueprint, 2 Metallic, 3 Silicate, 10 seconds. Desig..." and so on.

## CC: the position hold's numbers are server config (n1112l, 2026-11-12)
`holdPosition` and `approachDock` closed on their spot by five numbers fixed in code (`PositionHold.Rules.DEFAULT`). They are now the server's, in the `ship` section of the config:

- `helmHoldClosing` (1.0; 0.05 to 10): the speed asked for each block of distance left, blocks a second.
- `helmHoldTopSpeed` (8.0; 0.1 to 1,000): the most the hold ever asks for. `helmSpeedCap` still holds above it.
- `helmHoldBraking` (0.5; 0.05 to 1): the share of the thrusters' braking the approach counts on.
- `helmHoldArrived` (0.01; 0.001 to 1): how near its spot, in blocks along each axis, the vessel counts as there.
- `helmHoldDamping` (4; 0.5 to 64): how gently an axis with weak thrusters closes: for each block left, no faster than its weaker thrust over this.

The last two were first left in code; **the owner's answer of 2026-11-12, "Make arrival and damping config too"**, put them in.

The defaults are the old numbers, so nothing flies differently. `Autopilot` and `PositionHold` stay pure: the Helm's tick builds a `PositionHold.Rules` from `Config` (`Rules.of`) and hands it to the command on its `Autopilot.Situation` (a new last part, `hold`; the older constructors give the code's defaults). The damping's default is four times the dampener's ramp: a much lower value can swing a weak ship past its spot, and the config's tooltip says so.

Docs: `docs/design/ships-and-stations.md` (item 2, G), `docs/CC_PERIPHERALS.md` (`holdPosition`); the five config names and tooltips are generated (`en_us.json`).

**Tests:** unit `PositionHoldTest.aServersNumbersChangeHowTheHoldCloses` (all five numbers) and `theConfigsDefaultsAreTheCodesOwn`; GameTest `AeronauticsGameTests.theServersTopSpeedHoldsAScriptsHoldPositionDown` (aero, X 366_000, a batch of its own since it sets a config value every Helm reads).

**Seen to fail** (`tools/fault.py`): six faults, six caught (the last two for the arrival distance and the damping: `Rules.of` dropping each, the unit test). The Helm handing the autopilot the code's own numbers instead of the config's (the GameTest: "with the hold's top speed at 0.5 the ship went 5.69 blocks a second on its way"); `HoldPosition` ignoring the vessel's numbers; `ApproachDock` ignoring them; `Rules.of` dropping the braking share (the unit tests).

## Known issues
- No GameTest sets `helmHoldArrived` or `helmHoldDamping` in a running server: the Helm handing them over is one line beside the three that are tested, and the maths is in the unit test.

## Ctrl+Enter replicates the focused design (i173, 2026-11-12)
- **What:** on a focused row of the Replicator's design list, Ctrl+Enter (the keypad's Enter too) chooses the design and queues it, so a design can be found, chosen and made with the keyboard alone. Plain Enter still only chooses. A design that can't be queued (locked, queue full, too little dust, an input missing) is chosen and nothing is sent, so the detail box says why in amber.
- **How:** `RecipeRows.replicateKey` (pure, `RecipeRowsTest.ctrlEnterIsTheReplicateKey`); `ReplicatorScreen.RecipeRow.keyPressed`; the button's test moved to `canReplicate`, which the button and the key both ask. Client only.
- **Seen in the client:** `showcase kit`, R, Tab to the first row, Ctrl+Enter twice: the Body Blueprint row was chosen and the dust fell by two blueprints' cost (4 Metallic, 6 Silicate).

## Known issues
- Nothing on the screen or in the narrator names the key: the focused row still reads vanilla's "Press Enter to activate". A line for it needs a new lang key and a rule for naming a fixed key (`BoundKeysInTextTest`).

## Tools: the HUD sweep can keep the chat fresh (i157, 2026-11-12)
- **What:** `tools/client-test/quick.sh hud NAME [STATE] chat` clears the chat (F3+D) and says three lines before each size's shot, so all eight sizes on the sheet show where the chat sits. Without the word nothing changes. Tools and docs only.
- **Seen in the client:** `quick.sh hud chatcheck calm chat`: each of the eight frames shows the same three lines above the hotbar's left end.

## Docs: closing Ponder in the test client (i076, 2026-11-12)
- `quick.sh ponder` already closes its scene with Escape; the `client-test` skill now says to use `key Escape` and not `key e` by hand, since E closes Ponder and opens the inventory in one press. Nothing in the tool changed for this, so i076 is off the list.

## A flood of milestones shares one toast (i172, 2026-11-12)
- **What:** three or more milestones reached in one sync (a `showcase kit`, a command, an addon granting many) now show one toast, "N logs recovered", with the designs they brought together and the Replicator key, where each queued its own ten-second toast before. One or two keep a toast each. With no designs among them the toast reads "Press R to read them in the Codex." and R opens the Journal, as a single log-only toast does.
- **How:** `MilestoneToast(List)`, `MilestoneToast.batched` and `BATCH_FROM = 3`; `ClientReplicatorController.onSync` asks it. Two lang keys: `toast.void_reclaimer.logs`, `toast.void_reclaimer.read_all`. `MilestoneToastTextTest.aFloodOfMilestonesSharesOneToast`. Client only.
- **Seen in the client:** six milestones revoked, then `showcase kit`: one toast, "6 logs recovered. A new design. Press R to open the Replicator."

- **The owner's answers (2026-11-12, the running page):** a shared toast from three milestones on (it was written as four), and the toast gives the count only, no titles.

## Debug: `debug use <pos> [sneak]` (i174, 2026-11-12)
- **What:** `/void_reclaimer debug use <pos>` uses a block as the player would with what its main hand holds, on the face nearest its eyes, and `sneak` after it holds Shift for that use alone. It answers with the block, the face and the result. In zero-G Shift thrusts, so a sneak-use could not be checked with real keys.
- **How:** `debug/DebugUse` (the server's `useItemOn`, no reach check, Shift put back after); a row in `docs/debug-commands.md`.
- **Test:** `DebugReadoutGameTests.debugUseClicksABlockSneakingOrNot` at (199_700, 80, 0): with cobblestone in hand a plain use throws a lever, a sneaking one leaves it and places the block against it.

## Known issues
- Only the server's half of a use runs, so a block that opens a screen on the client alone shows nothing. None of ours does today as far as I know; the row in the command list says so.

## A miner's reach is outlined (i164, 2026-11-12)
- **What:** holding a Helper Drone item draws, round its own mine point and each placed miner's, a faint outline of where the drone looks for rock, so the player sees which rocks it will take.
- **How:** `LinkMarks.mineReach` gives the cube (`helper.mineRadius` blocks each way); `HelperDrone.findRock` walks it and `HelperLinksRenderer.links` draws it at 0.4 of the marks' own strength, so the drawing and the search can't drift apart. `LinkMarksTest.aMinersReachIsTheCubeRoundItsMinePoint`.

- **A box, not a sphere (the owner's answer of 2026-11-12):** the idea said a faint sphere, but the drone searches a cube (17 blocks wide at the default radius of 8), so the outline is that cube.
- **Seen in the client:** a Helper Drone item given with a mine point 12 blocks ahead (`/give @s void_reclaimer:helper_drone[void_reclaimer:helper_links={mine:[I;300,101,312]}]`) drew the faint box round the bright mark. A placed miner's box was not looked at.

## A debug lag for Replicator syncs (i187, 2026-11-12)
- **What:** `/vrphoto synclag <ms>` holds each Replicator sync back that long before the client sees it (0 to 10000 ms; 0 is off; no number reads it back), so the races a slow link makes on the Replicator screen can be tried by hand and in client tests.
- **How:** `ReplicatorSync.read` asks a client hook (`ReplicatorSync.clientDelay`, installed by `VoidReclaimerClient`); when the hook holds a sync, `read` gives NeoForge the old data back, and `client/debug/ReplicatorLag` sets the new data on the player itself and tells `ReplicatorData.clientSyncListener` on the client tick the delay runs out (so milestone toasts wait too). The queue is `client/debug/SyncLag`: first in, first out whatever the delay is changed to (`SyncLagTest`).
- **Never held:** a first sync, and a sync that finds no data on the client; either drops what waits, since it is newer and whole. Leaving the world turns the lag off.
- **Not delayed:** what the client sends, and every other sync (body, dust, inventory). Only the Replicator's data lags.
- A row in `docs/debug-commands.md`.
- **Seen in the client:** with `synclag 5000`, Ctrl+Enter on a Body Blueprint left the queue at 0/5; six seconds later it read 1/5 with the job under way.
- **The same PR** writes the full CI's result into `HANDOFF.md` (green on 9e5aa54b in 1157 s) and starts the merge counter again.

## One client reset point, and `/vrclient statics` (i102, part one, 2026-11-12)
- **What:** `client/ClientResets` is the one place client state that belongs to a world is emptied when the player leaves it. A client class registers its state from its static initializer (a name, a count, how to empty it); `ClientResetEvents` empties them all on logout and answers `/vrclient statics`, which lists each by name with how many things it holds.
- **On it now (six):** the test black hole and the station preview (their own logout handlers are gone), and four that were never cleared: the gravity previews a player switched on (kept by dimension and position, so another world's generator at the same spot showed its field), the launch streaks in the sky, the Cloud Scanner's shapes, and the dust meter's last amounts.
- **Tests:** `ClientResetsTest` (everything is emptied, one that throws stops nothing, a name registered twice is kept once). **Seen in the client:** `/vrclient statics` listed the six, with the dust meter holding 4 and the rest 0. **Not yet seen across two worlds:** the headless client has one world.
- **Left of i102:** relic marks, beacons, the Leave Shell confirm, pilot state, holo caches, the boot layer, the death screen's cards. Each needs a look at what it holds and when; one small PR an area. The line in `docs/approved-ideas.md` says so.

## Six more kinds of client state on the reset point (i102, part two, 2026-11-12)
- **What:** leaving a world now also empties the relic, wreck and ore marks on the HUD, the relic beacons in the sky, the Dust Sensor's echo and hum target, and the holo projector's ship meshes. None was cleared before: the marks went stale by game time, the beacons and meshes stayed until the next world's first payload or eight newer ships.
- **How:** each registers with `client/ClientResets` from its static initializer; `/vrclient statics` lists twelve kinds once a holo projector has drawn a ship. **Seen in the client:** eleven listed in a world with no projector, all 0 but the dust meter. Not seen across two worlds (the headless client has one).
- **Left of i102** (the line in `docs/approved-ideas.md`): the Leave Shell confirm, pilot and flight input state, the boot layer, the hint card, the death screen's cards, the signal map's texture.

## `quick.sh safe` (i133, 2026-11-12)
- **What:** `tools/client-test/quick.sh safe` puts the test player in creative mode at the arena scene, so a client check is not lost to whatever the copied `vrtest` world was left as. `start` itself is unchanged: checks that depend on where the world left the player keep working.
- **Seen in the client:** creative, standing in the arena. The world keeps the game mode when it saves, and the row says so.
- Rows in `docs/debug-commands.md` and the `client-test` skill.

## `quick.sh stop` waits for the client to go (2026-11-12)
- **What happened:** a test client closed its world and saved (09:12:52), then never exited; `stop` had returned at once, so a ship ran beside the half-dead JVM and it held 2 GB until it was killed by hand three minutes later. Seen once.
- **The fix:** `stop` now returns only when the client's process has gone, and kills it outright if it is still there 20 s after the close. The cause of the hang is not known: the log's last lines are ModernFix worker threads shutting down a minute apart.
- A row in `docs/debug-commands.md`.

## The Body tab's text buttons take the keyboard (i001, 2026-11-12)
- **What:** the area filters over the socket tree, [Remove], [Remove module], [Repair] and the chips (casing, trail, a blueprint's actions) are Tab stops now, on the Replicator's Body tab and in the assembly view. Enter does what a click does; the narrator reads the button's words; a ring shows where the keyboard is.
- **How:** `BodyPanel.press` adds the click region and gives the place one of 24 `TextSpot` widgets, as `spot` does for part places (UI 4.4f). Clicks still go to the regions.
- **Seen in the client:** Tab reached the "Arms" filter, Enter filtered the tree to the six arm sockets, and the chip kept its ring. `quick.sh gui` now names the chips instead of "body N". [Remove] and [Repair] were not pressed by key in the client.
- **Left of i001:** the colour swatches (they have no words to read).

## A game time per systems-online entry (i004, part one; 2026-11-12)
- `body/OnlineSystems.Entry` has a third field, `time`: the server's game time at the look that logged it (`SystemsLog.check`). Saved as `time`, synced as a var-long. An old save's entries read as 0 ("unknown"), and 0 is not written back, so an old log's file does not change.
- Which system an entry is never depends on its time: `has`, the "already logged" check and `systems forget` go by kind and id (`Entry.is`). `OnlineSystems.untimed()` gives the systems without times.
- `systems list` shows each entry's time, or "time not saved".
- Tests: `OnlineSystemsTest` (a new system takes the look's time and an old one keeps its own; an old save reads as unknown; times read back from the save and the synced copy; a negative time reads as unknown), `SystemsReadoutTest`, and `SystemsLogGameTests.eachSystemIsLoggedTheFirstTimeItComesOnline` now checks the times and that a rejoin and a death keep them. Fault check: logging with time 0 ended "Caught: 1 failed."
- No reviewer agent: the save change is one optional field with a default, covered by the old-save unit test.
- Not done (still i004 in `docs/approved-ideas.md`): the hints seen have no times, so the Journal's order is unchanged. Nothing a player sees changed in this PR, so there was no client check.

## A game time per hint seen (i004, part two; 2026-11-12)
- `hint/HintData` keeps, beside the ids seen, the game time each was seen at (`Hints.see`, so a hint marked seen without a card has one too). The save keeps the old `seen` list as it was and adds a `times` list in the same order; a log with no times saves exactly as before, and an old save's hints read as "unknown" (0). Forgetting a hint forgets its time. Synced with the ids.
- `hint list` shows the time of a seen hint when it has one.
- Tests: `HintDataTest` (a hint keeps its first time; times save beside the old list; an old save has none; a short or negative time list; the synced copy) and `HintGameTests.aHintShowsOnceAfterItsMilestone` checks the time. Fault check: marking seen with time 0.
- No reviewer agent: one optional list with a default, covered by the old-save unit tests.
- Left of i004: the Journal's order itself (client only, its own PR; the order is a row on the Running Decisions page, `n1112w-journal-timeline-order`).

## A decision-page skill and builder (i131; 2026-11-12)
- `.claude/skills/decision-page/SKILL.md`: when a page is due, what a row holds, the check for an earlier answer, how to publish a new page and the running one, and how to read and move answers. `HANDOFF.md`'s running-page rule points at it.
- `tools/decision-page/build.py` with `template.html`: `build` makes the page from a JSON file of rows and refuses rows that would lose an answer (an id used twice, under two options, two options with the same words); `extract` reads the rows back out of a published page, so no session depends on another's scratchpad; `answer` moves a row to the top of "Answered already".
- Tests: `tools/decision-page/test_build.py` (five), run by `tools/verify.sh` when the folder changes. Checked by hand: the live Running Decisions page (Version 37), extracted and built again, differs only in two places I changed on purpose (the answered list's sentence, and the jump link to it showing only when the list exists).
- Not done: the running page itself has not been republished from this tool yet; the next session that adds a row will be the first.

## The Journal reads as one timeline (i004, the last part; 2026-11-12)
- The Codex's Journal lists the milestones' logs first, as before, then the hints seen and the "Online: X" rows together by the game time each came at (`client/screen/JournalOrder`, pure; `ReplicatorScreen.logRows`). Rows from before times were saved come first in their old order, hints then systems, so an old save reads as it always did. The owner's answer on the Running Decisions page, row `n1112w-journal-timeline-order`: "Keep: hints and Online rows by time, milestone logs first".
- Tests: `JournalOrderTest` (one timeline; untimed rows first in their old order; rows of one time keep the order given).
- Seen in the client, on the old test world: all nine systems and five hints loaded as "time not saved"; after `systems forget Dev void_reclaimer:mech` and `hint reset Dev void_reclaimer:flight`, the Journal's last rows read "Online: Storm Scanner", "Online: Mech frame", "Hint: Thrusters online" (entries 47 to 49 of 49): the hint sits after the system that came before it.
- i004 is done and off `docs/approved-ideas.md`.

## The Body tab's colour swatches take the keyboard (i001, the last part; 2026-11-12)
- The swatches (a section's accent row with its no-accent swatch, and the body's Colour or Accent row) are text buttons like the chips: Tab and the arrows reach them, Enter picks the colour, and the narrator reads the row and the place, "Colour 3 of 8" or "Accent 3 of 8" (one new lang key, `narrator.void_reclaimer.body.colour`; the owner's answer on the Running Decisions page, row `n1112w-swatches-click-only`: "Colour N of M (one new lang key)"). The no-accent swatch reads "Accent: None", from two existing words. `BodyPanel.TEXT_SPOTS` went from 24 to 48 to hold them.
- Seen in the client: the eight body swatches listed as widgets; 22 Tabs put the ring on the third and Enter was pressed there. The ring covers the white "chosen" outline, so the shot does not prove the colour changed; a section's accent row was not looked at. The wording was changed from "Colour: colour 3 of 8" after that check and not looked at again.
- i001 is done and off `docs/approved-ideas.md`.

## A helper drone at work on a low battery says so (i165, 2026-11-12)
- `HelperStatus.WORKING_LOW`, added after the six older values so the synced bytes keep their meaning. `HelperStatus.of` takes a sixth flag, `low`: the battery is under `helper.homeBelow`, the level a drone leaves to charge at. It shows only on a drone at work; blocked, waiting, idle and a trip to charge read as before. A drone with somewhere to charge turns for home at that same level, so the mark is seen on a drone that found no Station Core or Charging Pad in `homeRange`.
- The mark reads "✓ Working, low" in caution amber (`HelperLinksRenderer`); new lang key `hud.void_reclaimer.helper.mark.working_low`.
- Tests: `LinkMarksTest.aLowBatteryShowsOnlyOnADroneAtWork`; `HelperDroneGameTests.aDronesLinksAndMarkAreSynced` sets a working drone's battery under the level and waits for the mark. Fault check (`low = false` in `HelperDrone.markNow`) ended "Caught: 1 failed."
- **Not seen in the game:** the amber "✓ Working, low" over a drone.

## The hint card is emptied on leaving a world (i102, one more piece, 2026-11-12)
- `client/hud/HintCardLayer` registers "hint card" with `client/ClientResets`: leaving a world drops the card on show, its split lines and the connection it came on. The card never showed in the next world (render checks the connection), but until the next hint it held the old connection, and with it the old level. The card also lets go of the connection when it ends by itself or the server ends it.
- `/vrclient statics` lists "hint card: 0" or "hint card: 1".
- No new test: the class needs the game client; `ClientResetsTest` covers the reset point. Seen in the headless client: "hint card: 0", then "hint card: 1" after `hint show Dev flight`. Not seen: the count going to 0 on leaving a world (the headless client has one world and a restart reads 0 anyway), nor at a card's own end (`hint reset` made the hint due again, so a new card came within the second).

## Full CI on faa391d4 (2026-11-12)
- `tools/ci-local.sh` on `main` at faa391d4: green in 1158 s, on the Omen. `HANDOFF.md` has the line and the counter is back at 0.

## The rule for agents' models (2026-11-12)
- The owner's rule, in `HANDOFF.md` under the standing rules: every agent, reviewers included, runs on Opus at high effort; only a hard issue may be escalated to Fable 5.2 at medium effort.

## The full CI runs every tenth game-code merge (owner, 2026-11-12)
- The owner's answer: "Every 10 is ok. That allows us to develop faster." `CLAUDE.md` rule 8, `HANDOFF.md`, `docs/testing.md` and `docs/machine.md` say so. As proposed with the question, a merge that touches saved data, chunk handling or a restart test still gets a full run straight away, whatever the count.
- The counter in `HANDOFF.md` is unchanged (0 since faa391d4).

## The boot layer, the signal map and the death screen's cards are emptied on leaving a world (i102, 2026-11-12)
- Three more kinds of client state on `client/ClientResets` (sixteen now):
  - `BootLayer`: the player watched, the frame, the sensors seen and a boot in play. A tick with no player already forgot them; leaving a world now does too.
  - `SignalMapperLayer`: the map's texture is released and the waiting map dropped. Before, a world joined within 100 ticks of the last map's game time could show the old world's map until its own came; "never heard" is now a time far before 0, not 0.
  - `DeathScreenCores`: the cards and the shells the server listed. Before, the shells from a death in one world could show as cards at the first death in the next, until the server sent that world's list.
- Seen in the headless client: `/vrclient statics` lists "boot: player watched and sensors seen: 2", "death screen cards and shells: 0", "signal map: 0".
- **Not seen:** any of the three emptied across two worlds (the headless client has one), and the signal map drawn again after its texture was released.
- Still open in i102: the Leave Shell confirm, pilot and flight input state.

## Input state is emptied on leaving a world, and a Leave Shell bug with it (i102, the last part, 2026-11-12)
- **A bug found and fixed:** `LeaveConfirm` counts by the player's tick count, which starts again in a new world. A first Leave Shell press left waiting in one world sat at a later tick than any press early in the next, and the check `tick - armedAt <= 60` then passed, so a single press could leave the shell. A press at an earlier tick than the armed one now counts as a first press, and leaving a world forgets the first press.
- Five more kinds of client state on `client/ClientResets` (twenty-one now): the Leave Shell first press, the heading last sent (`ClientFlightController`), the flight roll (`ClientFlightRoll`), the tether recall key held (`ClientTetherController`), and the pilot input last sent with the Helm readout (`ClientPilotController`: input equal to the last sent in the old world was not sent in the new one).
- Tests: `LeaveConfirmTest.aFirstPressFromALaterTickCountsForNothing` and `aResetForgetsTheFirstPress`. With the tick check taken out, the first failed (1 of 1698).
- Seen in the headless client: `/vrclient statics` lists the five, each 0.
- **Not seen:** any of them emptied across two worlds (the headless client has one).
- i102 is done and off `docs/approved-ideas.md`.

## The Anchor label over a distance number is gone (i184, 2026-11-12)
- Nothing to build: the shared label placer of 2026-11-11 (`HudKeepOut.label`) already fixed it, and the entry only waited for a shot. Shot now with `quick.sh hud anchorlabel marks`: at all eight GUI sizes the three Anchor labels ("Anchor Omega 112 b", "Algol Anchor 113 b", "Anchor Mintaka 113 b") stack a line apart, and none sits over another's distance. i184 is off `docs/approved-ideas.md`.
- Still as the known issue says: at GUI 427 x 240 the top label comes right up under Jade's box.

## The signal bars and map step down under our toasts (i162, 2026-11-12)
- A milestone toast (and a notice toast) drew over the signal map at the top right for its ten seconds. Now the whole top right corner (`HudCorners.topRight`: the signal bars and the map) starts under the lowest of our toasts on show, and comes back up when it has gone.
- How: each of our toasts says where its bottom edge is as it draws (`HudCorners.noteToast`, read from the toast's own pose, so no reach into vanilla's hidden toast list); the pure `client/hud/ToastClearance` keeps the lowest for a few frames (`ToastClearanceTest`, five tests). The marks' keep-out box follows, since it is read through the same pose. The state is on `ClientResets` ("toast clearance").
- Seen in the headless client at GUI 427 x 240: with a Signal Mapper fitted, the map sat at the top right; a granted milestone's toast came in and the map drew under it, whole.
- **Not seen:** two toasts at once, the corner at other GUI sizes or with HUD scale above the GUI scale, and the signal bars (the test player has no link).
- Known limits: vanilla's own toasts (advancements, recipes) say nothing and still draw over the corner; the corner steps at once, with no slide; on the smallest GUI a tall toast pushes the map past the screen's upper half.

## Body tab slots on the kit's 18 px slot (i074, 2026-11-12)
- `client/screen/BodyPanel.java`: `STEP` is 18. The mount row, the "Install" candidates grid and the "Queue in the Replicator"
  grid draw `Kit.slot` (18 px, item a pixel in), with the hover fill inside it.
- The mount row: the chosen mount's slot is lit; the mount in use keeps its accent rim, now around the 18 px slot.
- Seen in the client (GUI 427 x 240, Mech, Head socket, a sensor mount chosen): lit slot, kit slots in both grids,
  `quick.sh gui` reports no overlaps. i074 is off `docs/approved-ideas.md`.

## Known issues
- Not seen: the other seven GUI sizes, a grid wide enough to wrap (18 px loses about one slot a row), and the accent rim on
  the mount in use.

## A weak signal warns before the link is lost (i023, 2026-11-12)
- `link/SignalMath.weak(strength, below)`: under the line and still held; a lost signal (0) counts down instead.
- `client/hud/StaticLayer.java`: a steady amber "SIGNAL WEAK: n%" at the countdown's place while a link is weak. Client only:
  it reads `LINK_SIGNAL`, which the bars already use; no payload and no saved data, so no reviewer (the owner's answer).
- Client option `signalWarnBelow` (0.15, 0 to 1; 0 never warns), named in `ConfigNames`; lang key `hud.void_reclaimer.link.weak`.
- Test: `SignalMathTest.aWeakSignalIsUnderTheLineAndStillHeld`; with the "still held" check removed, "1704 tests completed, 1 failed".
- The owner chose "by signal strength" over a time ahead (2026-11-12). i023 is off `docs/approved-ideas.md`.

## Known issues
- Seen in the client only with the check forced on (a hot swap, since undone): the words, the colour and the place. Not seen
  at a real weak signal: in the test world the seat is at a station, the link held past 4,000 blocks and the edge was not
  found in the time; nor together with the static, or at other GUI sizes.
- At a station's seat the static band is narrower, so the warning's stretch of space there is short.

## The picker idea of i023's note, corrected (2026-11-12)
- Docs only. `signal-warn`'s note said a `link spawn` shell did not show in the seat's picker. The picker pages at eight rows
  (`ShellPickerScreen.ROWS_ON_A_PAGE`), so it was most likely on a later page; the idea in `PROGRESS.md` now says so.

## The picker correction, moved to where it belongs (2026-11-12)
- Docs only. `picker-note` (4745a177) edited `PROGRESS.md` by hand, which only the fold may write (the guard said so after
  the ship). That edit is taken back out here, word for word, and the correction is the idea below.

## The weak-signal warning sounds once (i023, the owner's answer of 2026-11-12)
- The owner's answers on the page: the line stays 15%, and "a soft tone once when it first shows".
- New `client/hud/WeakSignalTone.java` (pure): once as the warning comes up; armed again when the link ends, the signal is
  lost, or it comes back 0.1 clear of the line. Registered with `ClientResets` as "weak signal tone".
- `client/hud/StaticLayer.java` plays it: the prospector's ping at pitch 0.6 and volume 0.3.
- Tests: `WeakSignalToneTest` (five); with the "sounded" mark never set, "1709 tests completed, 3 failed".

## Known issues
- Not heard: the headless client has no ears, and the warning itself was only seen forced on. Needs the owner's ear at a
  real range edge.

## Jade's tooltip over the sensor lines: already built (i158, 2026-11-12)
- Docs only, nothing to build. `client/hud/JadeClearance` (a0a19674 and deb1972c, 2026-11-11) moves Jade's box under the top
  centre stack and every top piece that claimed its place, and shrinks a large one; it is registered from the Jade plugin.
  Read in the code, not looked at again in the client. i158 is off `docs/approved-ideas.md`.

## A landed hull on Earth never sleeps: found, not fixed (i119, 2026-11-12)
- Docs only. A GameTest written for i119, `RuinedEarthShipGameTests.aLandedHullSleepsOnEarth` (aero suite), drops a 2-block
  stone platform three blocks onto stone ground over ruined Earth and reads its speeds 300 ticks later.
- **It fails:** the hull lies on the ground (y 197.4) and is still awake, moving about 0.0006 blocks a second sideways.
- **With `WindDrift`'s push taken out it fails the same way** (about 0.003 a second, mostly downward), so the wind is not the
  only thing keeping it awake: a hull resting under gravity does not reach Sable's sleep either, or something of ours sets
  it going again each step.
- So over Earth `ShipRestedEvent` most likely never fires for a landed ship (CC's `vr_ship_rested` with it), and every landed
  ship is simulated for good.
- The failing test is not merged: it is commit 4e999b64 on branch `earth-rest`, to land
  with the fix.

## Known issues
- Landed ships on Earth stay awake (above). Not looked at yet: `ShipKeeper` (does it give a resting ship its speed back under
  gravity?), Sable's sleep threshold against gravity's jitter, and whether a longer wait (over 300 ticks) changes it.

## A landed hull on Earth never sleeps: the cause (i119, 2026-11-12)
Found, not fixed: the fix is a change to `ship/motion` and to how the wind treats ships, so it waits for the owner's go-ahead. The failing GameTest `RuinedEarthShipGameTests.aLandedHullSleepsOnEarth` (aero) stays on the local branch `earth-rest` (`e69c9721`) and lands with the fix.

**The cause is two things together; either alone keeps the hull awake.**

| Run (a 2-block stone platform dropped three blocks onto stone at 98,008, 200, 3,008) | Result |
|---|---|
| as the code is, 800 ticks | never still once; 0.001 to 0.01 b/s; sinks to y 197.413 (it should lie at 197.5) and creeps sideways |
| `WindDrift`'s push off | awake, about 0.003 b/s, mostly downward |
| `ShipKeeper` off, and keeper and wind both off | awake, no change: the keeper has no part in it |
| the precision corrector off (wind on) | awake, about 0.000004 b/s; lies at y 197.497 and does not sink |
| the corrector and the wind both off | **asleep 55 ticks after the drop, and stays so; the test passes** |

- **The precision corrector** (`ShipPrecision.correct`): it takes any gap between where the hull is and where its speed says it should be, if under its rounding allowance (32 rounding steps plus 0.01 blocks; at 98,000 blocks out that is about a quarter of a block), for rounding, and teleports the hull to close it. For a hull lying on ground under gravity the gap is the ground holding it up, so every step the corrector puts the hull back into the ground and the contact throws it out again: it jitters, sinks about 0.08 blocks and creeps sideways (0.13 blocks in 40 s). This is likely true of any ship pressed against something by a steady force, not only on Earth; only Earth was measured.
- **The wind** (`earth/WindDrift`): it adds a push to every Earth ship every tick, moving or not. The ground's friction cancels it, but a body that is pushed every tick is never put to sleep.
- So on Earth `ShipRestedEvent` never fires for a landed ship, and a landed ship costs physics time for as long as it is loaded.
- Not measured: a heavier or larger hull; a hull on a slope; the same drop inside a gravity field in deep space; whether a ship held by a Station Anchor on Earth sleeps.

## Reduce flashing also steadies Running Lights (i159, 2026-11-12)
- With the client option `hud.reduceFlashing` on, every body's Running Lights hold their pattern's brightest step instead of blinking (`Flashing.light`, `LightPattern.brightest()`; `BodyPartsLayer.accent`). A pattern comes from data, so a datapack's could strobe. Off, nothing changes. Client only: what other players or the server see is untouched.
- The option's tooltip, its config comment and `docs/design/ui.md` ("Config") say so.
- Test: `FlashingTest.lessFlashingHoldsRunningLightsAtTheirBrightest`.
- Not seen in the game: the lights held steady on a body. Unit-tested only.

## A crash bench (i152, 2026-11-12)
- `ShipCrashGameTests.shipCrashYawBench` (run by name: `tools/gametest.sh main shipCrashYawBench`, about 30 s; no full run or CI includes it): a 9 by 9 deck yawed 0, 10, 30 and 45 degrees, still or spinning at 90 degrees a second, flown at 8, 15, 22 and 30 blocks a second into a glass wall 13 long. It logs 32 `CRASHBENCH` lines (glass broken, speed kept) and checks nothing. Listed in `docs/debug-commands.md`.
- First numbers (glass broken of 13; a flat-on deck meets 9 at most):

| Yaw | 8 b/s | 15 b/s | 22 b/s | 30 b/s | spinning, 8 / 15 / 22 / 30 |
|---|---|---|---|---|---|
| 0 | 9 | 9 | 9 | 9 | 5 / 7 / 10 / 9 |
| 10 | 4 | 7 | 8 | 9 | 2 / 5 / 5 / 6 |
| 30 | 1 | 1 | 3 | 2 | 1 / 2 / 2 / 2 |
| 45 | 3 | 3 | 3 | 3 | 1 / 1 / 3 / 3 |

- In every case the deck ended nearly stopped (under 2.5 b/s along its way), at 30 b/s too.

## A debug command sets a Monolith's trust (i092, 2026-11-12)
- `/void_reclaimer debug village trust <0..100>`: the Data Monolith of the sector you're in has then stood as many days as reach that trust with the sectors healed now (`MonolithBlockEntity.debugStandFor`, `Trust.daysFor`), so the showcase can show a full eight-house village; `debug village hurry` then makes each house due. It only moves the saved "raised at" time back: no new saved field, and trust stays worked out as before.
- It can't go under what the healed sectors already give, and fails with a line when the Monolith isn't raised or trust per day is 0 in the config.
- Tests: `TrustTest.theDaysForATrustAreTheFewestThatReachIt`, `noDaysReachATrustWhenADayGivesNothing`; `MonolithGameTests.theVillageReadoutRaisesAndHurries` now asks for 40 more trust and checks it (seen to fail with the time not moved).
- Listed in `docs/debug-commands.md`. Not typed in a client: the command line itself was only compiled; its method is what the GameTest calls.

## Reduce flashing steadies only fast Running Lights (i159, the owner's answer, 2026-11-12)
- The owner chose "Only fast patterns (steps under a quarter second)": with `hud.reduceFlashing` on, a pattern whose steps are shorter than 0.25 s holds its brightest step (`Flashing.FAST_STEP_SECONDS`); a slower one blinks as ever. Of the built-in four that steadies Double Flash (0.1 s) and Pulse (0.2 s steps); the Beacon (1 s) blinks and Steady never did.
- The tooltip, config comment and `docs/design/ui.md` say so. Test: `FlashingTest.lessFlashingHoldsRunningLightsAtTheirBrightest` (a 0.25 s pattern still blinks).
- Not seen in the game.

## A landed hull on Earth sleeps (i119, the owner's choice, 2026-11-12)
- The owner chose the simple fix: the precision corrector (`ShipPrecision.correct`) and Earth's wind (`earth/WindDrift`) both leave alone a ship slower than 0.02 b/s (`ShipKinematics.HELD_SPEED`). The corrector takes such a ship's place as the truth; the wind skips it. A hull dropped onto Earth's ground now sleeps about 55 ticks after landing, so `ShipRestedEvent` fires there and a landed ship stops costing physics time. The cause is in "A landed hull on Earth never sleeps: the cause".
- Test: `RuinedEarthShipGameTests.aLandedHullSleepsOnEarth` (aero; 300 ticks). Seen to fail with either half taken out: the corrector's (awake at 0.004 b/s) and the wind's (awake at 0.000002 b/s). A 5-block iron platform slept too, in an experiment.
- `docs/design/ships-and-stations.md` (the precision corrector) and `docs/design/earth.md` (the wind) say so.

## Known issues
- What the owner accepted with it: a ship drifting slower than 0.02 b/s far from the origin is no longer corrected and may stall on rounding (the keeper still keeps a drift down to 0.005 b/s going); the wind never starts a ship that hangs perfectly still in the air.
- Not measured: `shipPrecisionBench` with the change (its slowest drift is 0.1 b/s, so it should read the same); a hull on a slope; a ship held by a Station Anchor on Earth. The reviewer agent read the diff before it shipped.
- **The keeper acts once on a deck at a wall.** `aSlowDriftStopsAtAWall` pushes a deck against a wall it touches (its old comment said half a block away). The hit leaves a reported drift of 0.0048 b/s that does not move it (0.00017 of 0.0095 blocks in 1.95 s) and a real spin of 0.0019 rad/s. Before, the corrector teleported that deck every step, so Sable never put it to sleep (i119 in small) and the keeper was never asked. Now Sable sleeps it, the keeper gives the leftover back once, and it stops for good about 3 s later, still at the wall. The test allows one such keep (`LEFTOVER_KEEPS`); with the keeper's steadiness rule taken out it fails with 7.
- Tried and not built: a keeper rule that gives back only motion the ship really covered (summed each step, at least half of speed x steady time). It passes every keeper test and withholds the false drift, but the spin is real, so the keeper still acts once.
- **From the reviewer (no blocker found):** the corrector's stand-down now also needs a spin under 0.02 rad/s (`HELD_SPIN`), so a ship turning in place far out is corrected as before. Left open: a hull drifting with the wind can be stranded when a lull takes it under 0.02 b/s (estimated likely within an hour of free drift, not measured); the wall test does not check what the keeper gave back, so one wrong give-back of the full drift would pass; `aLandedHullSleepsOnEarth` reads only the linear speed.

## `/vrphoto markers`: one fake mark of every kind on the HUD (i160, 2026-11-12)
- `client/hud/DebugMarkers` (a HUD layer after the real marker layers) draws 13 fake marks from the camera's look: a rock, an ore, two dust echoes, a station, the lost body, two relics, three wrecks (wreck, shell, home) and the gate, six in view and seven pinned to the edge. Each takes the colour and the lang key of its own layer (those colour constants lost their `private`; the ore's became `OreProspectorLayer.colour(Block)`, the sensor echo's `DustSensorLayer.ECHO_COLOUR`), goes through `ScreenProjection` and `HudKeepOut`, so its label stacks with the real ones. Client-only; nothing is sent or kept.
- `/vrphoto markers true|false` and the HUD sweep state `markers` (`tools/client-test/quick.sh hud NAME markers`). Listed in `docs/debug-commands.md` and `docs/design/ui.md`.
- Tests: `DebugMarkersTest` (every `MarkerShape.KINDS` has a fake mark, a kind with several has one in view and one at the edge, the spots sit where they say, a wreck shows all three variants).
- Seen in the game (headless client, `quick.sh hud markers markers`, all eight GUI sizes, then `/vrphoto markers false`): every shape and colour shows, six in view and the rest pinned to the edge, and the labels stack with the real ones of the test world (three Anchors and a lost body) with no two overlapping at any size, the smallest GUI (320x240) included. Off clears them all. The sweep script's `send` takes the client command as it takes the server ones.
- Fault-checked three ways (the gate's mark taken out, a faint echo moved from the edge into view, the home wreck turned into a shell): `DebugMarkersTest` caught each.

## Known issues
- In a crowded middle the placer stacks labels upward, so a label can sit a long way from its mark: at GUI 427x240 the GATE label stood four lines above its own mark, between the Home and echo labels. Real, not new (it is `HudKeepOut.label` doing its job), and the colour tells which mark a label is; if the owner wants a label to stay near its mark, that is a change to the placer, not here.
- The fake marks check the shapes, colours, label text and label stacking. They do not run each layer's own gating or label rule (for example the relic's label always goes under its mark in its own layer, over it for the others here).

## `/vrphoto screen NAME`: our screens with made-up data (i072, 2026-11-12)
- `client/debug/DebugScreens` and the client command `/vrphoto screen [NAME]` (in `PhotoScript`): opens one of our screens with made-up numbers, so a layout is looked at, shot and sized with no raised Monolith, no seat with shells and no scene to build first. With no name it lists them in chat and the log. Two screens in this first step, the two the idea names: `shell_picker` (eleven shells over two pages, one of every status, one in another dimension, no seat so it does not close itself) and `monolith` (a menu built with its client constructor and `setData`, every line at its widest, a tribute row, a Data Core in the archive).
- It is a picture and nothing else: the menu's container id (126) is above the 1 to 100 a server hands out, the client never makes it its own menu, so a click in it is turned down by the client with a warning in the log and reaches no real menu. A button that sends an order (the picker's) sends it for a shell that does not exist and the server turns it down, as it does anything a client sends. The command opens the screen on the next tick, after the chat screen has closed itself.
- Tests: `DebugScreensTest` (names are one word each and unique; the shell rows have every status, another dimension and more than one page; the Monolith's made-up numbers cover every data slot its menu holds, so a new slot fails until it has a number). Listed in `docs/debug-commands.md` and `docs/design/ui.md`.
- Seen in the game (headless client, 427x240 GUI): both open, `quick.sh gui` reads their buttons with no overlaps, and the shots read right for the Monolith.

## Known issues
- The tool found a real fault at once: the Shell Picker clips long rows at GUI 427x240. "Shell 5, 26500 blocks off: old copy, recover?" and "Shell 7, in void_reclaimer:ruined_earth: out of range" are wider than their 220 px button, and another dimension shows as its raw id. Next PR (`shell-picker-fit`).
- Only two screens have an opener so far; the others follow one PR each (the station screens, the Gravity Generator, the Artificial Mass, the Fabricator, the Probe, the Backup Core), then a test that fails for a screen class with no opener and no reason.
- The made-up Monolith shows one archive state (decoding). The other four lines ("no power to decode", "needs shards" and the rest) have not been shot.

## The Shell Picker's rows fit their buttons (2026-11-12)
- Found with `/vrphoto screen shell_picker` (i072) at GUI 427x240: "Shell 5, 26500 blocks off: old copy, recover?" and "Shell 7, in void_reclaimer:ruined_earth: out of range" were wider than their 220 px button, so the game showed their middle and cut both ends (and a shell in another dimension said its raw id).
- A row in another dimension now names it as the objectives list does (`dimension.<namespace>.<path>`: "Ruined Earth"), and a dimension no pack names stays as its id. "Shell %s, %s blocks off" is "Shell %s, %s blocks" (`screen.void_reclaimer.uplink.here`), and the three order buttons are 18 px, not 20, which gives the row 6 px more.
- Seen in the game: every row fits at 427x240, the widest one (an old copy 126,500 blocks off, six digits, now in the made-up list so the screen tool keeps showing it) with only a few pixels to spare. `DebugScreensTest` keeps that row in the list.

## Known issues
- A seven-digit distance would clip again. A shell that far (a million blocks) is not reachable in a normal game, so the row is left as it is; scaling long text down in `KitButton` would settle it for every screen and every language, and is a design call.

## Screen tool part 2: the station and block screens (2026-11-12, i072)
- `/vrphoto screen NAME` opens five more screens with made-up numbers: `station_core`, `station_anchor`, `gravity_generator`, `gravity_sphere` and `artificial_mass` (`client/debug/DebugScreens`). A tool, no game change: nothing in a real menu or block moves.
- **Station Core:** the chest on its last page, 512 slots over 19 pages, so "Chest: 512 slots, page 19 of 19" is the line shown; a long station name (cut with an ellipsis); 26 open slots, the 27th closed and holding something, which shows.
- **Station Anchor:** holding, a reserve of 98,765,432 of 100,000,000 FE (the config's largest capacity), an upkeep and the time it lasts, 128 slots over 5 pages, a closed slot that still holds something. Its numbers go in as the two 16-bit halves the menu reads (`StationAnchorMenu.low/high`).
- **Gravity Generator and Artificial Mass:** these screens read the block entity at the menu's place, which a picture has none of. Each now has a `picture(menu, inventory, title, blockEntity)` factory that hands it a made-up block entity standing in no world (the constructor that takes it stays private, so `Screen::new` in the menu registration still sees one constructor). `gravity_generator` is a box at the largest size and full push strength, `gravity_sphere` a point field (the shape button locked), `artificial_mass` 65% with gravity 100% pulling south. `ArtificialMassBlockEntity.GRAVITY` and `PULL_FACE`, the update tag's two keys, are public so the picture writes them as the server does.
- Seen in the game: all five opened at 427x240 and shot (`quick.sh shot`, `quick.sh gui`: no widget overlaps). The Core and the Artificial Mass screens fit. The pictures show three clips no widget check can, fixed in their own PR: the Anchor's reserve line, "98,765,432 / 100,000,000 FE", runs over the "Reserve" label when the capacity has nine digits (the config allows 100,000,000, the default is 100,000); the Anchor's "Chest: 128 slots, page 5 of 5" runs under the "<" page button from three-digit slot counts; the Generator's "Uses 1644 FE a tick" runs under the "Show field" button at four digits of use (a 64-block box).
- `DebugScreensTest`: the Core and the Anchor each have a number for every data slot their menu holds; the made-up chests are on their last page with a closed slot on it and a page count the menu agrees with; the Anchor's halves join back to the numbers meant, with a reserve that is neither empty nor full. Fault-checked, 4 of 4 caught (a missing data slot, a chest not on its last page, a capacity back at the default, a dropped high half).

## Known issues
- The Fabricator, Probe, Backup Core, Body Inventory, module wheel, assembly view and Replicator still have no opener (part 3), and no test yet fails for a new screen with no opener.
- A made-up screen's buttons do nothing (its menu id reaches no real menu), so a stepper does not change a value: each shot is one state. A sweep of states (empty reserve, switched off) would be one more entry each.

## The Station Anchor's and the Gravity Generator's lines fit (2026-11-12)
- Found with `/vrphoto screen` (i072) at GUI 427x240, all three drawn over something:
  - The Station Anchor's reserve line ran over its "Reserve" label when the capacity has nine digits ("98,765,432 / 100,000,000 FE" needs 139 of the 118 pixels the label leaves; the config allows a buffer of 100,000,000, the default is 100,000). It now says "98.8M / 100M FE" when the full numbers do not fit (`StationAnchorScreen.reserveAmount`, `compact`: whole under a million, then millions with a decimal under a hundred and without over), and the full numbers while they do.
  - The Anchor's "Chest: 128 slots, page 5 of 5" ran under the "<" page button, from any chest of more than one page. The paged line is "128 slots, page 5 of 5" (`screen.void_reclaimer.station_anchor.slots_paged`); a chest of one page still says "Chest: 3 slots".
  - The Generator's "Uses 1644 FE a tick" ran under the "Show field" button at four digits of use. Both block screens now say "Uses 1644 FE/t" (`screen.void_reclaimer.gravity_generator.use`, new); the goggles keep "FE a tick".
- Seen in the game: the Anchor at 98.8M of 100M with 128 slots over 5 pages, the box generator at 64 x 64 x 64 and the Artificial Mass block, each at 427x240; every line clear of its neighbours.
- `StationAnchorScreenTest` covers `compact` (under a million whole, one decimal under a hundred, none over, and 99,999,999 reads "100M", not "100.0M"). Fault-checked, 3 of 3 caught. Which form `reserveAmount` picks depends on the font, so it is judged in the picture.

## Known issues
- The Artificial Mass block's "Energy: 15000 / 20000 FE" line has no room for a buffer of eight or nine digits (the config allows 100,000,000) and would run past the frame as the Anchor's did; its picture uses the default buffer, so the screen tool does not show it. The same `compact` would fix it.

## The full CI runs its restart tests in two lanes (2026-11-12, i071)
- `tools/ci-local.sh` ran the 31 restart tests one after another: about 870 s of the last run's 1166 s (28 main and 3 Aeronautics ones, about 28 s each; the backlog said 22). Two runs in one checkout cannot share a world (`run`, `run-aero`), a lock and a log (`build/gametest-SUITE.*`), `killjvm` kills every JVM of the suite in that checkout, and ModDevGradle rewrites its run-config files in `build/moddev` for each filter. So the second lane is a second worktree, `reclaimer-ci2`, with its own `build/` and `run/`: the run makes it when it is missing, puts it on the commit, clears its worlds and compiles it (3 s from Gradle's build cache; a cold restart test there took 28 s) while the build and the GameTests run.
- `tools/ci-lanes.sh LANES LANE [WORKFLOW]` reads the restart tests from `build.yml` as before (the Aeronautics steps, then the main matrix) and prints a lane's share: every LANES-th test. Names with digits or an underscore are read too; before, the matrix regex stopped at a letter-only name, so a test called `aShell2Survives` would have been skipped without a word. A workflow that yields no main test now fails the run ("no main restart tests found") instead of running none.
- Lanes follow `tools/test-slots.sh`: two on the Omen (4 slots), one anywhere else, so the T14 runs as before. `VR_CI_LANES=1` runs them in a row, `VR_CI_LANES=3` adds `reclaimer-ci3` (up to the slots). A lane whose worktree cannot be made leaves every test to lane 1 with a `warn` line: a slower answer, not none. `step` prints a failure in one piece and names the worktree whose `build/ci-<step>.log` holds it; the restart phase ends with a line `N restart tests in L lane(s): Ts`.
- **Measured** (the full CI on this commit, the Omen, 2026-11-12): green in 824 s against 1166 s, with 0 failures and no flaky test. The restart phase took 542 s for 31 tests in 2 lanes (about 870 s in a row); build, tools, GameTests, datagen and Aeronautics took 282 s as before. A restart test took 30 to 37 s with two running at once, against 28 s alone, so two lanes run the phase 1.6 times as fast, not twice.
- Tested by `tools/test_ci_lanes.sh` (25 checks, run by `tools/verify.sh` when a CI tool changes): each of 1 to 12 lanes together hold every test once, the order, `--aero-only`, bad lanes, and the real `build.yml` (two lanes within one test of each other). Fault-checked with seven faults (the first index, both name patterns, `--aero-only`, the range check, the number check, the order): all caught.

## A GameTest server ends itself when it runs too long (2026-11-12, i031)
- A GameTest server whose wrapper was stopped or killed (a tool's timeout, a closed terminal) ran on outside `tools/gametest.sh`'s lock, holding the world's session lock and several cores, until someone found it. `GameTestWatchdog` (new, `gametest/`) is a daemon thread started by `GameTestPack.onCommonSetup`, inside its GameTest-server check, when the run has a limit: at the limit it prints `VR_WATCHDOG: the GameTest server ran N s without ending; thread dump, then halt` and every thread's stack, straight to file descriptor 2 (the game wraps `System.err` in its logger, and a server stuck inside logging would keep the dump), and halts with status 124, the one `timeout` gives. A second daemon thread halts after 15 s if the dump itself sticks (a collector storm may not reach a safepoint). Gradle reports it as `finished with non-zero exit value 124`.
- The limit is `-PgametestMaxSeconds` (`build.gradle`, both GameTest run configs; default 1800; 0 is none; not set for `-PgametestWarm`, which stays up on purpose). `tools/gametest.sh` passes its own bound plus 300 s (1200 for a normal run, 11100 for a `--tick-rate` run) and prints the `VR_WATCHDOG` line in its summary when it fired. CI's `tools/timed.sh 900` still ends a run first.
- The out-of-memory half of the idea was already done: `-XX:+ExitOnOutOfMemoryError` is on both run configs (PR #218).
- `GameTestWatchdogTest` (7 tests: the property's parsing, the limit to the second, a watch with a fake clock and sleep, an interrupted sleep ending the watch, no limit meaning no sleeping). Fault-checked with six faults (`>=` to `>`, no-limit guard in `expired` and in `watch`, the blank value, the negative check, the interrupt exit): all caught. The halt itself was run for real: `tools/heavy.sh ./gradlew runGameTestServer -PgametestMaxSeconds=25` printed the line and 509 stack lines, Gradle failed with exit value 124, and no JVM was left.

## Known issues
- The clock starts when the mod loads, 15 to 20 s after the wrapper's own, so the wrapper's bound plus 300 s leaves at least 280 s over; a server that is merely slow past the bound is ended too, not warned.
- The dump has no timestamp or logger prefix, as it bypasses the logger on purpose.

## A broken Uplink Seat stops charging the main body (2026-11-12, i116)
- Breaking the seat a link started from used to leave the main body charging at the seat's rate for as long as the mind stayed away. Now the charge ends at the moment the seat block goes: `UplinkSeatBlock.onRemove` tells the seat (`UplinkSeatBlockEntity.lost`), which writes the game time into the link (`Link.seatEnd`, saved as `seat_end`, default 0 = the seat stands, so a player file from before loads as it was). `SeatCharge.ticks(since, seatEnd, now)` counts to the earlier of the two, and `Links.charged` uses it at the wake. The link itself stays, so the player can still wake into the main body, with what it had charged.
- A ship that only takes the seat along does not end the charge for good. Assembling a ship around a seat (or taking it apart) removes the block and puts it back with the same id, which fires the same `onRemove`. The seat's own check (every 20 ticks, `serverTick`) calls `Links.seatFound`, which puts `seatEnd` back to 0, so the charge goes on as if it never left. Cost of a move: the seat's charge stops for at most a second, if the player wakes inside it.
- A seat broken before its link exists is told to the link when it is made. A pick is queued and runs at the end of the tick, and a shell in an unloaded place can make it wait up to 200 ticks (`ShellReach`), so a break in that time finds nobody linked from the seat. The pick's callback in `UplinkSeatBlockEntity.connect` asks `stands()`: nothing at the seat's place, or a seat there with another id, means it went, and `lost()` is called then. A place that is not loaded counts as standing (a seat asleep in an unloaded chunk has not gone, which also matches the rule for the charge of a seat in an unloaded chunk). `Links.seatLost` no longer refuses a second loss: the later loss is the more accurate one, since a seat that was found again and then lost anew is lost at the new time (`SeatCharge.lostAt` keeps a loss at game tick 0 from being read as "stands").
- Tests: `SeatChargeTest` (the count, a loss still to come, a loss before the link began, a loss never noted as 0), `LinkStateTest` (the field through a save, a save from before, `carriedTo` and `withShielded` keeping it), and five GameTests in `UplinkSeatGameTests`: `aBrokenSeatStopsChargingTheMainBody` (energy at the wake is the charge to the moment of the loss, not to the wake), `aSeatThatOnlyMovesKeepsChargingTheMainBody` (the seat's tag saved, the block removed, a new seat given the same id: the link says the seat stands again and the charge counts to the wake), `aNewSeatOnTheSpotDoesNotMendTheLoss` (another seat built on the spot has its own id and mends nothing), and `aSeatBrokenWhileTheLinkWaitsStopsChargingToo` and `aSeatReplacedWhileTheLinkWaitsStopsChargingToo` (the block goes in the tick of the pick, before the link exists, alone or with another seat built on its spot). Twelve faults were each caught: dropping the call in `onRemove`, dropping the heal, `min` to `max` in `SeatCharge.ticks`, the heal's filter flipped, the codec getter, the default of the field, both pass-throughs, dropping the pending-link check, its id check, the id filter in `occupant()`, and `lostAt` returning the time as it is. One guard is not tested: that a place that is not loaded counts as standing (a GameTest cannot unload a chunk it is standing in).
- Review: the reviewer agent read the change before the pending-link check was added. Its findings: the seat broken while the link waits (fixed here, with a test), tests for a fresh seat on the same spot and for the loss time at tick 0 (added), a crash bringing the charge back, Create contraptions, and copies sharing an id (all three under Known issues). The pending-link check and its tests came after and were not read by it again.
- Seen in the game: nothing. It runs on the server with no screen, and a real ship carrying a seat was not tried (the move is faked with the seat's own tag).

## Known issues
- A seat broken while its player is offline keeps charging: `occupant()` finds online players only, and the loss is told to nobody. A level-saved index of seat ids to positions would close it (see the ideas).
- A seat that disappears without `onRemove` keeps charging as before: an unloaded chunk (the seat is only asleep, which is right), a ship deleted with its seat aboard, a `/clone` over it.
- A crash can bring the charge back. The chunk (the seat gone) and the player file (the loss noted) are saved at different times, so a crash after the first and before the second leaves a link whose seat is gone and which says it stands, and nothing finds it out afterwards. Saving the player file at the loss (`Links.saveNow`) would narrow it, but that saves every player and `level.dat`, and a ship's move fires the same call.
- Copies of a seat share its id (`/clone`, a structure block, a creative pick-block), so a copy next to a broken seat mends the loss as if it were the seat that went. Seats are not meant to be copied; a fresh id on a copy would need a place to tell a copy from a move.
- A Create contraption that carries a seat may not fire `onRemove` as a ship does (from the review's memory of Create, not checked here). If it does not, the seat is not told it went and the charge goes on, as before this change.
- The link keeps the seat's range and signal after the seat is gone, as before; the question asked only about the charge.
- The player is told nothing when the seat goes. A line in chat ("the seat is gone, the main body charges no more") is a design call.

## `debug crash`: what the crash check made of a ship's last ticks (2026-11-12, i151)
- `/void_reclaimer debug crash [ship]` prints, for the ship nearest you or the one named (as `debug sweep` names them, tab completes), what `ShipCrash` looked at in its last 40 kept ticks, in chat and the log (`debug/CrashTrace`, the sibling of `SweepTrace`). Before this a crash that broke too much, too little or nothing could only be read from the glass left over. Per tick: the change of speed (speed and spin, as the check adds them), what the sweep of fast ships says it closed at and so what counts, the gate (`crash.safeSpeed`), then every hull block that lost more than the gate, with what it met (a world block or a block of a named ship), how fast it was closing on it before the tick and now, what the stop rule counts of that and what is left after the sweep's cap, and whether it counts as a contact; then the result: contacts, crash speed, mass, hardest block, how many blocks may break of how many were reached, and which broke. A block an addon refused to break is listed as "kept by an addon". A run of ticks that only changed a little is one line, and the last line totals the trace.
- It is made to serve i150 (the 0.25 stop share) and i113 (spin in the sweep): both need to see, for one real hit, what each hull block met and how much of its loss the rule counted. The two GameTests that stop a ship dead and bounce it at 200 b/s (`ShipCrashGameTests`, batch `ship_crash_fast`) now also read the trace back: it exists, it holds a contact, and the blocks it says broke are exactly the glass that is gone.
- Recording changes none of the check's arithmetic: `speed` is the same sum split in two, `stopAgainst` returns the closing before and now beside the loss it returned alone, and the contacts, the targets and the break are the ones as before (a break only reads the block before and after). The ring is memory only (`TRACES` in `ShipCrash`, cleared when the server stops), at most 16 ships, the least lately used going first.
- Tested by `CrashTraceTest` (12: the ring, the quiet-run folding, the line formats, the sweep's cap, the totals, the cap on printed blocks, a kept block) and the crash GameTests above. Fault-checked with 11 faults, all caught: the keep rule in `ShipCrash.look`, the broke/kept split, the contact count (the GameTests), and the ring size, the quiet rule, the sweep's cap, the printed-block cap, the kept total, the cap text both ways, and the "more hull blocks" line (the unit test). The first run missed the cap text (no test read it); `aStopTheSweepCutShortSaysBothNumbers` was added for it.

## Known issues
- A ship that was removed keeps its trace until 16 other ships have pushed it out; it is a few kilobytes, so left as it is.
- `crash.breaksBlocks` off means the check does not run, so there is nothing to print; the command says so.
- Not seen in a client yet: `debug crash` typed in a game was not tried; its lines are tested as text (`CrashTraceTest`) and read back in the GameTest, which is the same code the command prints.

## Six plain screens join `/vrphoto screen`, and a scan keeps the list whole (2026-11-12, i072)
- `/vrphoto screen NAME` (`client/debug/DebugScreens`) now also opens `replicator` (the first recipe tab), `journal` and `codex` (the Codex at its Journal, and where the player left it last), `body` (the Replicator's Body tab), `assembly` (the Assembly view) and `body_inventory` (the body's inventory screen, with its Break Down button). They need no block, so they show what the player really has: the recipes, logs, dust and body of whoever types the command, not made-up numbers (a made-up body would hide what a real one looks like). `/vrphoto screen` alone lists all thirteen.
- `DebugScreensTest.everyScreenHasAnOpenerOrAReasonItHasNone` reads the sources: every class under `client/` that extends `Screen` or `AbstractContainerScreen` (14 today) is made by `DebugScreens` (a `new X(` or an `X.picture(`) or has a reason in the test's `NO_OPENER` (5 today: the photo tool itself, the module wheel, the Backup Core, Fabricator and Probe screens). A new screen with neither fails the test and is named; a reason for a screen that has gone, or that has an opener now, or a blank one, fails it too. The list can no longer go stale by someone forgetting.
- Seen in the game (headless client, 427x240 GUI, a test player with `body preset @s mech full`, then a reset to the starter drone): all six open, `quick.sh gui` reports no overlaps on any, and the pictures show the real recipes, logs, the mech's 16 sockets, the 3D assembly with its sockets, and the body's 36 inventory slots beside the dust reserves. The Body tab and Assembly view also open on the starter drone (a body is never missing, so the fear of an empty one was empty). Nothing was logged but the usual startup noise.
- Seen on the way, not part of this change: `debug crash` typed in a client (i151's first sighting) printed "No ship in this level" a second after `scene ship` (the ship is still assembling) and then a real trace of the test ship: "1 tick kept ... changed 1.5 b/s, under the gate 5.0 ... 0 contacts".
- Fault-checked, 7 of 7 caught: an opener that no longer makes its screen, a reason list that is never consulted, a reason for a screen that is not there, a reason for a screen that has an opener, a blank reason, a scan that misses `AbstractContainerScreen` (so finds only 6), and an opener check that misses `picture` factories. Docs: the `screen` row of `docs/debug-commands.md` and the "Screens with made-up data" bullet of `docs/design/ui.md`.

## Known issues
- The Backup Core, Fabricator and Probe screens still cannot be opened by the command. Each closes itself on its first tick (Backup Core, unless the client level has one at its place) or reads its queue, pattern or chart from the block or the Probe's menu data. A `picture` factory and a way past that tick would open them: small for the Backup Core, medium for the Probe, large for the Fabricator (675 lines). `docs/approved-ideas.md` keeps the line for them.
- `codex` shows the tab the player left it on, so after `journal` it looks the same; the entry's text says so.

## Two api views stand in front of the body and the dust (2026-11-12, i189)
- The api package named four game classes, so an addon could not handle `BodyChangedEvent`, `BodyStatsEvent` or write a milestone criterion against the api jar alone. Two of the four now have an interface in front of them:
  - `api.body.BodyParts` (new): what is installed in a body, to read. `coreSocket()`, `core()`, `section(socket)`, `sections()`, `fittedModules()`, `hasInstalled(kind, test)`, `activeTool()`. `BodyData` implements it (an `@Override` on the seven methods it already had). `sections()` and `fittedModules()` hand out the body's own stacks, not copies, as `BodyData` always did; the javadoc says to read them and never change them.
  - `api.dust.DustView` (new): an amount per kind, to read. `get(kind)`, `most()`, `total()`, `kindsHeld()`, `anyKindFull(capacity)`, `amounts()` (unmodifiable). `DustData` implements it (its record accessors and five methods, now `@Override`).
  - `BodyChangedEvent` (`getPrevious`, `getCurrent`) and `BodyStatsEvent` (`getBody`) hand over `BodyParts`. `MilestoneContext` takes `DustView` for `dust` and `collected`, in every constructor and shorthand. The criteria, `MilestoneProgress` and `MilestoneWhy` read the same methods as before, through the view.
- `VoidReclaimerApi.API_VERSION` goes from 1 to 2, because signatures changed (its javadoc says when to raise it). An addon built against 1 no longer links (the method descriptors differ) and recompiles after two type names change if it reads only what the views have: `BodyParts` has no mounts, cosmetics or pending items, so a listener that read those still needs the game jar. `docs/design/extension-points.md`: the three rows that name the types, "now `2`" with a "Version 2" sentence, "The first four are in signatures" became "The first two" (`BodyStats` and `OnlineSystems.Kind`), and the `<!-- api-reaches -->` list lost `body.BodyData` and `dust.DustData` (`ApiReachesTest` keeps that list true).
- Nothing about saved data, packets or behaviour changed: `BodyData` and `DustData` keep their codecs, and no call site outside the api had to change.
- Tests: `DustViewTest` (6, unit): an addon-style `DustView` that says a different number from every method, with an empty `amounts()`, proves `DustCollected`, `DustKindsHeld` and `DustFull` (the criteria), the progress bar (`MilestoneProgress`) and the debug text (`MilestoneWhy`) all read through the view's own methods; a context keeps the views it was given; the game's `DustData` agrees with itself as a view. The extension GameTest `bodyStatsAndChangedEvents` now reads the body in both events only through `BodyParts` (new `BodySeen` in `TestEventListeners`) and checks that the change event shows one more module than before, a Storage module fitted, and the same body that `Bodies.data` returns, and that the stats event's body is the new one.
- Fault-checked: 17 of 17 caught. In the extension GameTest: the change event given the same body for before and after, the stats event given an empty body, `fittedModules()` returning nothing, and `hasInstalled` testing the opposite. In `DustViewTest`: a criterion reading `amounts().size()` for the kinds held, `most()` and `total()` swapped for `DustCollected`, `DustFull` reading `total()` for any kind and `most()` for one kind, the same three in `MilestoneProgress` and in `MilestoneWhy` (the progress and why checks were added for these), and `DustData.kindsHeld` off by one. `ApiVersionTest` (version 1 against the doc's 2) and `ApiReachesTest` (a `dust.DustData` named in `DustView` again). The one-kind `DustFull` fault survived the first `DustViewTest`, because the test's capacities (3 and 50) gave the same answer for `get()` (3) and `most()` (9); a capacity of 6 was added.
- Read by the reviewer agent (read-only): no defects. Four low notes, all fixed here: the "recompiles" claim holds only for a listener that reads just what the views have (no mounts, cosmetics or pending items on `BodyParts`); a change of look alone fires `BodyChangedEvent` with two bodies that read the same (said in the event's javadoc and doc row); `sections()` and `fittedModules()` throw on a change, only the stacks inside are the body's own (javadoc and Known issues); and the core-socket check in the GameTest proves only that `BodyParts` reads the player's body (a comment says so; the module counts prove it is the new one).
- Seen in a game: nothing to see; this is types and tests (no client run).

## Known issues
- `BodyStatsEvent` still hands out and takes `BodyStats`, and `SystemOnlineEvent` still names `OnlineSystems.Kind`, so an addon needs the game jar for those two. `ApiReachesTest` lists them.
- The workshop repo's `new-addon` skill (lines 40 to 42) still says four api types leak. It is the owner's repo and was not touched.
- `BodyParts.sections()` and `fittedModules()` are unmodifiable views (a change throws) over the body's own stacks, as `BodyData` gave them before. The stacks themselves could still be changed by an addon: read-only for them is a rule in the javadoc, not enforced. A body is immutable otherwise (`Bodies.store` replaces it), so a listener holding `getPrevious()` keeps seeing the old body.
- `BodyChangedEvent` also fires for a change of look, which `BodyParts` does not show: previous and current read the same then. The event's javadoc and its doc row say so.

## The Backup Core screen opens with made-up numbers (2026-11-12, i072 part 3, PR B)
- `/vrphoto screen backup_core` opens the Backup Core screen over a core that stands in no world: the name "Hadar Station Outer Core" (24 letters, the longest `setName` keeps, so the name box is as full as it gets), two of three charges and the sunlight bar at 60%. It is the 14th name, over the 10th of our 14 screens. The screens left with no opener are the photo tool, the module wheel, the Fabricator and the Probe.
- The screen closed itself on its first tick unless the client level held a core at its place within reach. `BackupCoreScreen.picture(core)` keeps the made-up core in a `shown` field, `core()` returns it, and `tick()` skips the reach test for it; the real screen reads the world as before. `DebugScreens.backupCore` builds the core with its setters and puts the sunlight progress in through the update tag, as the server sends it (there is no setter). That progress counts light-ticks (a full charge is the config's ticks times full sky light), which the first try got wrong: the bar stood at 4%, seen in a client. `backupCoreSunProgress` is now a small function with a unit test.
- The core stands where the player does, so the "dark" line under the bar is the sky light of that place; in the test world no line shows, since it is lit there. The Charge button's grey and its reason read the player's real dust, as in the game.
- Rename and Charge still send their orders, for a core that does not exist (its place is the player's), which the server turns down: it checks owner and distance. Charge clicked in a client: the picture stays open and the log shows nothing new.
- `DebugScreensTest`: the Backup Core's reason for having no opener is gone, so the scan now fails if the opener goes; the made-up name must be exactly `MAX_NAME_LENGTH` long; the progress must read 60% through `CoreCharging.fraction` for three tick counts; and, new, the `screen` row of `docs/debug-commands.md` must say every name `ENTRIES` has (the row was kept by hand).
- Docs: the `screen` row in `docs/debug-commands.md`, "Screens with made-up data" in `docs/design/ui.md`, and the (i072) line in `docs/approved-ideas.md`, narrowed to the Fabricator and Probe.
- Fault-checked: 8 of 8 caught, all by the unit tests in `DebugScreensTest`: the made-up name at 25 letters and at 10 (the name test), the sunlight progress without the light factor and at three quarters instead of three fifths (the progress test), the opener's `picture` call removed (the scan: no opener and no reason), the entry named with a space (the one-word names test), the Backup Core's reason for having no opener put back (the scan: "has an opener now"), and `backup_core` taken out of the doc row (the docs test).
- Seen in a game (the headless client at 427 x 240): the picture open for as long as I looked, the name filling its box, two of three charges, the bar at 60% (180 of 300 pixels in the shot), `gui` listing four widgets with "No overlaps", and the Charge button clicked with the picture staying open.

## Known issues
- The Fabricator and Probe screens still have no opener (`DebugScreensTest` names them). The Probe needs a made-up menu and chart view; the Fabricator is 675 lines.
- The picture shows one state: lit, two of three charges, a player who can afford a charge. The "dark" line, a full core (every charge, no bar) and a core the player cannot pay for have no picture of their own.
- A picture that closes itself (a faulted `tick()`) is client-only logic that no unit test reaches: the client check is what covers it, and it was not fault-run.
- An entry removed from `DebugScreens.ENTRIES` while its opener method stays is not caught (the scan reads the source, not the list).

## The Probe Launcher screen and its map open with made-up numbers (2026-11-12, i072 part 3, PR C)
- `/vrphoto screen probe` opens the Probe Launcher screen over a launcher that stands in no world, and `/vrphoto screen probe_map` the same with its Map open. They are the 15th and 16th names, over the 11th of our 14 screens. The screens left with no opener are the photo tool, the module wheel and the Fabricator.
- The launcher is made up at the world's far corner (-29995000, 319, 29995000) so every coordinate on its screen and its map has the most characters it can. Its aim is -29999999, 319, 29996000: nine characters in the X box, which is as wide as a box takes, and 5,098 blocks off, inside its reach. The reach is 6,250 blocks: 250 and 500 for each of its twelve coils, the default config's most. Its numbers are 256 RPM and 100% power; "Ready: 32767 s away" is the widest flight time a data slot carries (the launcher clamps to it too). The payload (a Relay), the casing and all twelve coils go into the menu's slots.
- `ProbeScreen.picture(menu, inventory, title, aimed, chart)`: the boxes hold the made-up aim in place of the launcher's own (the real screen reads it from the block at the menu's place, which is not there), and a given `chart` opens the map at once, as the server's answer to the Map button would. The map is made in the first `init()` and then let go, so a resize keeps what the player did with it, as the real screen does. The real screen is unchanged. `ProbeMenu.PAYLOAD_SLOT`, `CASING_SLOT` and `COILS_START` are public now, so the picture does not count slots by hand.
- The map is `ProbeChartPayload.of` with one mark of each kind inside the ring: a lit relay, a dark relay, a shell and a wreck, at offsets from the launcher in `DebugScreens.PROBE_MARKS`. The Map button of the picture cannot open it (the client leaves its own menu alone, so no answer comes), which is why it is a name of its own.
- `DebugScreensTest` (14 tests, 4 new): the Probe's reason for having no opener is gone, so the scan now fails if the opener goes; the made-up numbers fill every data slot of the menu, all fit the 16 bits a slot carries, say ready and not blind, and the reach is the ring's; the aim is nine characters in X and inside the reach; the map has one mark of every kind inside the ring and the launcher's place.
- Docs: the `screen` row in `docs/debug-commands.md` (`DebugScreensTest` keeps it listing every name), "Screens with made-up data" in `docs/design/ui.md`, and the (i072) line in `docs/approved-ideas.md`, narrowed to the Fabricator.
- Fault-checked: 14 of 14 by `DebugScreensTest`: a data slot left out, a status that is not ready, blind, a flight time over 16 bits, a menu reach unlike the ring's, an aim of eight characters, an aim out of reach, a mark outside the ring, a kind of mark missing, a map without the launcher's place, the opener gone, the old reason for having none back, and each of the two names missing from the docs row. Each was read as the intended assertion, not a compile error.
- Seen in a game (the headless client at 427 x 240): both pictures, `gui` listing seven widgets with "No overlaps", the three boxes and their labels, the status line in green, the four buttons, a payload, a casing and twelve coils in their frames, the map's ring, grid and four marks, and the widest hover line ("Relay, lit: -29992000, 29992800", about 155 of the map's 192 pixels). The Fire and Map buttons clicked with the picture staying open and the log clean. After the two entries were folded onto one factory call the launcher and the map were opened and looked at again.

## Known issues
- **The aim boxes show only the last five characters of a coordinate.** The picture shows it: the X box reads `99999` for -29999999 and the Z box `96000` for 29996000. A box is 38 pixels wide, 30 inside its border, which is five digits, and it scrolls to the end of what it holds, so the sign and the front digits are out of sight. Any coordinate of six characters or more (-10000 and below, 100000 and over) is cut, in the game too whenever a launcher far from the origin opens with its saved target. Not fixed here (the layout is the owner's); see the ideas.
- The Range line carries `(int) range()` in a 16-bit data slot. The default reach (6,250) fits, but the config lets the base reach go to 100,000 and each coil's to 100,000 more, which is 1,300,000 with twelve coils: over 32,767 the number would arrive wrapped. The flight-time line already clamps to `Short.MAX_VALUE` for this reason. Not verified in a game.
- The pictures were seen at 427 x 240 only: `quick.sh scale 4` printed nothing and left the scale at 3 in this run, so a smaller GUI (a map of 132 pixels, where the widest hover line may not fit) was not looked at.
- The Blind state (a heading in place of the boxes) and each of the six reasons the status line gives have no picture of their own; the picture shows ready.
- A fault in `ProbeScreen.picture` or in the first-`init` map is client-only logic that no unit test reaches: the client check covers it, and it was not fault-run.

## The art page's builder is in the repo, and a test checks every command it prints (2026-11-12, i188)
- `tools/art/art_page.py` and `tools/art/art_page.html` are the builder and the template that lived on the Omen in `~/Projects/reclaimer-scratch/artpage/` (`build.py`, `template.html`). `python3 tools/art/art_page.py OUT.html` writes the page from `docs/art/assets.csv`; the repo argument is gone (`rd_generate.REPO` knows where it is), so any session or the T14 can rebuild the page after `asset_list.py` changes the list.
- The page printed its commands from JavaScript, built from a section's name, while the builder checked a different thing (that the name picked the section's rows, by the tool's filter). The text of the commands in `META` was never printed, so it could say anything. Now the commands are built in Python (`commands(group)`, and `pick_command(kind, keys)` for rows a reader ticks) and the template prints what it is given (`g.all`, `g.need`, `CMDS.all`, `CMDS.need`), adding only the `--model-style` flag the reader picked. `META` lost its command text; the two sections with no command keep their reason in `NOTES`.
- `selection(rows, command)` reads a printed command the way `rd_generate.py` reads its own (`--group`, `--status`, `--asset`, `--phase`, `--method`, each as often as it comes; `--model-style` and `--dry-run` change no rows; any other flag is refused) and runs the tool's own `selected` over the rows. `mismatches` runs every command the page prints through it and says which picks other rows than the page counts for it: the whole list and the part still needing art, each section and its part still needing art, and every ticked row on its own (`--method KIND --asset KEY` must pick that row and nothing else). `render` calls it first, so a page whose command picks the wrong rows is never written.
- `tools/art/test_art_page.py` (17 tests, 1.3 s): the real list passes with no mismatches (nothing had drifted); the page builds from every row with no place left unfilled; every section has a `META` entry and every entry a section; the sections with a note print no command; every row's key picks only that row; the template still holds the pieces the check relies on and builds no command of its own; a wrong `ONLY_NEEDED` stops the build; `selection` reads the flags like the tool, refuses what it cannot read, and ignores the model style; the quoting gives the same words back; and made-up lists show each kind of drift being caught (a section name inside another name, a row the page counts that the tool never runs, a status read differently, commands typed into the page data, a key that is another row's asset name).
- `tools/verify.sh` runs the new test with the other art tests, and now also when `docs/art/` changes, so a change to the list that a command no longer matches fails the PR that makes it. The workflow file lists it too. `tools/art/README.md` has a section on the page; `HANDOFF.md`'s art-list line has the new command; the (i188) line of `docs/approved-ideas.md` is gone.
- Same page as before: the new build and the old print the same summary (541 rows, the same counts, $135.11 with Blocky, $89.44 with Blocky Lite); the page's `DATA` and animation rows are equal, its `GROUPS` equal apart from the two new keys, and `shell_quote` gives the same text as the template's `q()` for all 15 section names (checked in node). The script passes `node --check`.
- Fault-checked: 16 of 16 faults caught, each by the test meant for it, with a scratch runner (`tools/fault.py` has no mode for Python tests; the tree was clean afterwards): a `--status placeholder` command that forgets the missing rows, `needs()` counting only the exact status missing, `selection` ignoring `--status`, `selection` accepting an unknown flag, `render` skipping the check, `mismatches` skipping the ticked rows, a note section being run, `shell_quote` not escaping, the page data's commands not compared with `commands()`, `pick_command` dropping `--method`, `--model-style` an unknown flag, animation rows counted as hand work, and four in the template (the whole-list command built by the template again, its `RG` naming another script, the wrong command under "Only the N still needing art", and the all-rows command no longer from `CMDS`).

## Known issues
- The commands for rows a reader ticks are still built by the template's JavaScript (they depend on what is ticked). `pick_command` mirrors them: the test checks that every row's key picks only that row with its kind, and that the template still holds the same pieces (`RG + ' --method ' + kind + flags`, `' --asset ' + q(r.k)`). A change to the JavaScript that keeps those pieces but reorders or drops a flag would not be seen.
- The page's intro text has one command typed into its HTML ("One command covers most of the list": `--status placeholder --dry-run`). No test reads it.
- The page was not opened in a browser: what was checked is above (same data as the old build, the script's syntax, the quoting).

## The art page's own script is run in a test (2026-11-12, i188)
- `tools/art/art_page_dom.js` runs the page's script in node against a stub page and prints the commands it draws, each with the line above it ("All 66 rows · $3.00", "Only the 52 still needing art · $2.40"; none above the two for the whole list). `tools/art/test_art_page.py` builds the page from the real list, runs it, and checks that every command drawn (23 today) picks exactly as many rows as its line says, that the two for the whole list pick the rows with a job and those still needing art, and that the page draws the whole-list commands and the all-rows command of each section it runs.
- Why: the first PR (`art-page`) moved the commands' text into Python and checked it there, but the page still adds the `--model-style` flag, the line above each command and its count in JavaScript. A slip in the template could print `undefined`, or a count its command does not pick, and only running the script sees that. The test is skipped where node is not installed (this machine has it).
- `selection` now turns an argparse complaint (a flag with no value) into a ValueError, like its other refusals.
- `tools/art/README.md` says so.
- Fault-checked: 6 of 6 faults caught with a scratch runner (`tools/fault.py` has no mode for Python tests; the tree was clean afterwards), each by the test meant for it: the line above "Only the N still needing art" counting all the rows and the line above "All N rows" counting the rows still needing art (the two that only this test sees), no section drawing its commands, the style flag drawn with no value, the whole-list command for the rows still needing art drawing the all-rows command, and `selection` letting an argparse complaint through (a flag with no value, now two cases in the test that checks what it refuses).

## Known issues
- The stub page draws what the script writes when it loads. Clicks are not run (ticking rows, the style buttons, Copy), so the commands for ticked rows are still checked through `pick_command` (the first PR's note), not as the script builds them.
- The stub is not a browser: layout, the copy button and the saved choices (`localStorage`) are not looked at.

## The Fabricator screen opens with made-up data in /vrphoto screen (2026-11-12, i072 part 3, PR D)
- `/vrphoto screen fabricator` opens the Fabricator screen on its recipe list, and `fabricator_grid` on its Grid. They are the 17th and 18th names, over the 12th of our 14 screens, and the last screen the command could open: i072 is done. The two with no opener are the photo tool, which `/vrphoto` itself opens, and the module wheel, which closes itself unless the player holds the wheel key.
- `FabricatorScreen.picture(menu, inventory, title, pattern, jobs, showGrid)`. The screen read the block at its menu's place in four spots; they are now two helpers, `pattern()` and `jobs()`, the only two places it reads the block, and a picture hands them its own. A per-screen `gridOn` (set from the static `grid` that remembers the last choice) is what the screen draws by, so a picture never changes which one the next real Fabricator opens as; the toggle button still does, as it always did. `QUEUE_CELLS` (three rows of three) names the nine the screen draws, which the literal 9 did in five places.
- The picture: a queue as full as the config gives (`Queue 8/8` by default; the first try showed 9/8, a state no Fabricator can be in, since the config's range is 1 to 9), the front job 60% done on Forge Energy (36 of 60, powered, not waiting), a different result in every job with the counts a cell's corner number has to fit (a stack of 64 among them), five stacks in the output with four cells free, and on the Grid an iron pickaxe laid out (three ingots over two sticks, its name and result showing). The recipe list is the viewer's own, as the Replicator pictures show what the player really has.
- `DebugScreensTest` (17 tests, 3 new): the numbers fill every data slot the menu has; the front job is partway, on energy and not waiting, and every number fits the 16 bits of a data slot; the queue is as full as the config gives and never more than the nine cells; and the Fabricator's reason for having no opener is gone, so the scan now fails if the opener goes.
- Docs: the `screen` row of `docs/debug-commands.md` (a test keeps it listing every name), "Screens with made-up data" in `docs/design/ui.md`, and the (i072) line of `docs/approved-ideas.md`, which is gone.
- Fault-checked: 8 of 8 faults caught, each by the assertion meant for it (none by a compile error): a queue that ignores the config (nine jobs for eight places), the total missing from the numbers (caught by the data-slot test and the midway test), the front job at 0%, the front job waiting for room, the powered line off, the opener gone (the scan names `FabricatorScreen`), an entry name that is not one lower-case word, and the docs row without `fabricator_grid`.
- Seen in a game (the headless client at 427 x 240): both pictures, `gui` listing the widgets with "No overlaps" in each (the list's rows and scroll bar, the Grid's nine ghost cells, result, Make and Clear, and the eight job cells), the status column reading "Working: 60%" over "4x faster", and clicks on Make, a queue cell and the List toggle: the toggle switched the picture to the list, it stayed open each time, and the log stayed clean.

## Known issues
- The change to `FabricatorScreen` (`gridOn`, `pattern()`, `jobs()`, `picture`) is client-only logic that no unit test reaches: the client check covers it, and it was not fault-run.
- The pictures were seen at 427 x 240 only; a smaller GUI was not tried (the screen is 248 x 224, so it already fills 240 pixels of height).
- The recipe list is the real one, so what the picture shows changes with what the viewer carries and has unlocked.
- The idle state, the "Output full" line and an empty Grid have no picture.

## The backlog drops what the owner has answered (2026-11-12)
- `docs/approved-ideas.md`: (i022), the plain Mech preset, is gone: the owner chose "(c) the Mech chassis declares its basic body in data, core and all", and it landed (`79b8bdfd`, a Mk II core in the Mech's data). (i057), `scene ship` running dry, is gone: the owner's answer was "Leave it: debug charge is enough" (a row on the Running Decisions page, answered). (i047) loses its "wire-order replay test helper", which the owner answered "Drop it".
- Nothing else changed: a docs-only PR, so the merge counter does not move.

## Ship lights take a dye (2026-11-12, i008)
- A Hull Lamp or Light Strip right-clicked with a dye takes its color: one dye is used up unless the player has infinite materials (creative), a player who may not build (adventure) cannot dye it, the same dye again does nothing, and something that is no dye gives the right-click readout as before. The color is `ShipLightBlock.COLOR`, an `EnumProperty<DyeColor>` named `color` in the saved state, as the mod's other data names are (the first version said `colour`, a rename after merge would turn every dyed light white in existing worlds, and a reviewer caught it). It is white, the plain light, until dyed. It is a block-state property and not a block-entity field, so every client has it with the block, and the block entity (power, switch) is untouched. A world saved before it loads white: a state read without the property takes its default.
- Drawing: the lamp's and the strip's models carry tint index 0 (every face of the lamp, the top of the strip and not its hull-plate edges), and a block color handler in `VoidReclaimerClient` gives it the dye's color through the pure `hull/LightTint`: a dye's own color is dark (red is 0xB02E26), so a lit light's tint is the dye with 40% white mixed in, and a dark light shows the dye as it is. White is pure white (the first version used white dye's own 0xF9FFFE, which would have dimmed every existing light about 2%, and a reviewer caught that too). No new art: the existing textures are tinted. The generated block states are unchanged (the color is left out of the variants), so one model serves all sixteen dyes; only the four models and one lang line changed.
- CC: `getColor()` returns the dye's name (`white`, `light_blue`...) and `setColor(name)` dyes it for free, in any case and with spaces round the name; a name that is no dye is an error that names it and lists the sixteen. The goggles gain a "Colour: Red" line when it is not white.
- A pack can make another item a dye: NeoForge's `DyeColor.getColor` also reads the item tags `c:dyes/<color>`, so tagging an item `c:dyes/red` lets it dye a light. That is a free extension point, now in `docs/design/extension-points.md` with its test (the GameTest pack tags flint `c:dyes/green`). One quirk of NeoForge's: its loop stops before black, so an item tagged only `c:dyes/black` is not seen; vanilla's black dye works.
- Reviewed (the owner's rule for a change to saved data): nothing breaks an old world and nothing drops a light's color, and the client side is safe; the reviewer read the chunk path (`PalettedContainer`, `StateHolder.codec`) that fills in a missing property with its default. What it found, and what came of it: the property name (renamed to `color`), the old-save test checking only the structure-template path (it now checks the chunk codec, `BlockState.CODEC`, too), white not being white (fixed), faults that would have slipped through (three assertions added: what the same-dye click returns, adventure mode, and the tag), `mayBuild()` not being checked (now it is, as for a sign), `setColor` stricter than the Holo Projector's (now trims and lowercases), and the tag extension point (documented and tested). One suggestion could not be done: see Known issues.
- Tests: `aDyeColoursAShipLight` (survival, creative and adventure players through the game mode: the color, the dye used or not, the same dye again and what the click returns, a stick, the strip, and the light keeping its lit state, its block entity and its power), `anItemTaggedAsADyeDyesAShipLight`, `aLightSavedBeforeColoursLoadsWhite` (an old lamp's and strip's block-state tags read back white and as they were through `NbtUtils` and through the chunk codec, and a red one round-trips), `theShipLightIsAPeripheral` extended for `getColor` and `setColor`, and two unit tests: `LightTintTest` (8, the maths and white) and `LightModelsTest` (3, which read the generated models and block states: tint index 0 on the right faces and no color in the variants).
- Docs: `docs/CC_PERIPHERALS.md`, `docs/design/ships-and-stations.md` ("Done, PR 3 (lights)"), `docs/design/extension-points.md` (the dye tag), and the (i008) line of `docs/approved-ideas.md` is gone.
- Fault-checked: 20 of 20 faults caught on the final code, each by the assertion meant for it (none by a compile error): the dye never used up, a creative player's dye used up, the same dye used up again, a player who may not build dyeing, the same dye no longer falling through to the readout, any item treated as a dye, dyeing that resets the lit state, an old lamp reading red instead of white, the color saved under another name, `getColor` returning a fixed name, an error that does not list the dyes, a name with spaces and capitals refused, `setColor` doing nothing, the tag dropped from the GameTest pack's flint, the tint maths inverted and its white share set to zero, white dye tinting with its own colour, a tint index missing from one face of the lamp and a wrong one on the strip's top, and a block state that names the color. (The first 14, run on the first version before the review's changes, were all caught too.)
- Seen in a game (the headless client, with Sodium, ModernFix, FerriteCore and ImmediatelyFast loaded as in every dev run): sixteen dark lamps, sixteen lit lamps and sixteen lit strips, one of each dye, in three rows. Each dye reads as itself; the lit lamps read bright with their pale centre showing, the dark ones dim but still hued, and the strips take the color on their face with plain hull-plate edges. No model warning in the log. (Seen before the renames and the white fix: the rename changes no generated file, and the white fix changes one dye.)

## Known issues
- A lit black light reads mid grey: black dye is 0x1D1D21 and the lit tint mixes in 40% white. A lit light of any dye never reads darker than its dye.
- The tint and the models are client-side and generated: they were seen in the client and are read by two unit tests, not run by a GameTest. The goggles' "Colour:" line has no test, and neither has the color handler (a fault in which dye it asks for, or in registering it for only one of the two blocks, would pass every test).
- Not checked: how Sable stores a ship's blocks. The reviewer could not read it (nor may we), so a ship with a lamp saved before this change is not known to load white; a one-off load of an old world with a lit lamp on a ship would settle it. Our own code stores no numeric block-state ids, the rest of the world is vanilla's chunk path (which the test now covers), and no resource file names a light's properties.
- The color is not registered as a coloring property, which a client-only color change with no update flag (a Ponder scene, a client-side copy of a ship) would need to draw again: vanilla's `BlockColors.addColoringState` is private in 1.21.1. The server's update re-meshes as usual, so nothing shows in the game.
- A dye in the off hand never applies: the main hand's click is taken first and reads the light (the same as it was). A dyed light in a showcase that is built again turns white, since the builders place the default state.
- Not seen: a dyed light on a Sable ship or on a Create contraption (the tint handler asks only the block state, so it should draw the same). A dyed lamp in the inventory and in the hand is the plain one: the item has no tint.

## The full CI on 846e8833 is green in 841 s, and a built idea leaves the backlog (2026-11-12)
- The coloured lights PR (i008) added a block-state property to two existing blocks, which is a change to saved data: the owner's rule of 2026-11-12 runs the full CI straight after such a merge. It ran on `846e8833` on the Omen: the build and unit tests, the tool tests, datagen up to date, both GameTest suites with real chunk saves, and the restart tests in two lanes: green in 841 s. `HANDOFF.md` says so, and its merge counter is 0 again.
- The CI only makes fresh worlds, so no world saved before the change was loaded. What stands in for that is the lights GameTest that reads an old lamp's and strip's tags through `NbtUtils` and through the chunk codec (`BlockState.CODEC`). Not checked: how Sable stores a ship's blocks (the reviewer could not read it, nor may we).
- (i048), a readout of the Helm's steering, was already built as `debug helm` (`debug/HelmTrace`, commit `fff7e9af`): its line is gone from `docs/approved-ideas.md`.

## A Climate Shield pylon needs 512 SU per RPM (2026-11-12, i009, the owner's answer)
- The config default `earth.pylonStress` is 512 SU per RPM, up from 128. At a Quantum Receiver's 128 RPM a pylon needs 65,536 SU, so four pylons on one Receiver need exactly the 262,144 SU of a complete shell (`receiverMaxStress`), where 128 had let four pylons run on a quarter of one. The Dyson Sphere then matters until the last pylon, not only until the first sectors are healed. The comment on the config line says so.
- A world keeps what its config file says: the default reaches only a config that has no line for it yet, so an existing world's pylons need what they did unless its file is changed. (The T14's measure that raised the question: 125 trusses, 6.25% of the shell, gave a Receiver the 16,384 SU one pylon needed.)
- `ClimateShieldGameTests.fourPylonsNeedTheWholeStressOfACompleteShell` pins the relationship from the defaults: a pylon is 65,536 SU at the Receiver's RPM and four are the whole of `receiverMaxStress`. The existing pylon tests, which build a complete shell, pass unchanged.
- The config comment is the option's tooltip in the generated `en_us.json`, so that file changed too (`ConfigNamesTest` caught it when the ship ran `fastTest`).
- Docs: `docs/design/earth.md` (the pylon's charging bullet) and the (i009) line of `docs/approved-ideas.md`, which is gone.
- Fault-checked: 2 of 2 faults caught by the assertion meant for each: the default put back to 128 ("a pylon needs 65,536 SU at the Receiver's RPM, not 16384.0") and the Receiver's complete-shell stress halved ("four pylons need the whole of a complete shell: 262144.0 of 131072.0").

## Known issues
- Nothing was played to see how long a 512-stress pylon takes to charge a world's first Receiver: with a partial shell a Receiver gives stress in proportion to its trusses, so one pylon now needs a quarter of a complete shell before it turns at full speed (the default charge waits while the shaft is still).

## The made-up Backup Core in /vrphoto screen stands at the origin (2026-11-12, the owner's answer)
- `/vrphoto screen backup_core` made its core stand where the player does, so the "dark" line it can show was the real sky light of that place. The owner chose the other way: a fixed place, the origin, as the Artificial Mass picture's block has. `DebugScreens.BACKUP_CORE_AT` is `BlockPos.ZERO` and the opener uses it, so the picture is the same wherever the player is.
- What changes on screen: nothing in the test world (the origin is lit there, so no "dark" line shows, as before). Where the origin lies in a chunk that is not loaded, or underground, the line reads dark whatever the light is; the Backup Core note of the same day said so.
- `DebugScreensTest` (18 tests, 1 new) pins the place. The docs row of `docs/debug-commands.md` says the core stands at the origin.
- Fault-checked: 1 of 1 fault caught by the assertion meant for it: the place changed to (1, 0, 0) fails "a fixed place, as the Artificial Mass picture's block has".
- Seen in a game (the headless client at 427 x 240): the picture with the name `Hadar Station Outer Core`, two of three charges, the sunlight bar at 60%, Rename, Charge and Done, and `gui` listing four widgets with "No overlaps".

## Known issues
- The "dark" line is not seen by this picture in the test world (the origin is lit there), so that line still has no picture of its own: the earlier note's idea of a picture per state stands.

## The Diversified log is in the owner's chosen words (2026-11-12, i140, the owner's answer)
- Log 0004 said the Backup Core could hold the AI's pattern "as if the core were new", but the core now opens at First Dust, one step earlier, and First Structure already asks for one. The owner chose "Use my words": the log now reads "Two kinds of dust, and what they make together: variety enough to work with. A cell for the sun, a flask for the ice, a wheel to spin, a siphon for the cloud itself. The backup core can wait for something to protect." It names what Diversified opens (the Solar Core, the Electrolyzer, the Spinner and the Cloud Siphon) and no longer introduces the core.
- Only the lang text changed (`log.void_reclaimer.diversified.text` in `ModLangProvider`, and the generated `en_us.json`). The title, "Log 0004: Redundancy", is unchanged: nobody approved another.
- No test: it is wording, with no logic in it; `fastTest` passes.

## Known issues
- None.

## A body takes no melee, drowning or suffocation (2026-11-12, i028, the owner's answer)
- The vision says the only dangers are the environment and your own flying, but a player's body, a linked shell or the main one, still took melee, drowning and suffocation as any player does. The owner chose "Yes: only the environment and deliberate acts". `body/BodyHarm` makes every player's body invulnerable to the damage types in the new tag `#void_reclaimer:harmless_to_bodies`: `mob_attack`, `mob_attack_no_aggro`, `player_attack`, `drown` and `in_wall`. A pack edits the tag.
- It says so where vanilla asks whether a body can be hurt at all, NeoForge's `EntityInvulnerabilityCheckEvent`, and not by cancelling the hurt: the first version cancelled `LivingIncomingDamageEvent`, and the reviewer found that in this NeoForge a cancelled hurt leaves a damage container on the entity's stack for good (suffocation comes every tick, so a body stuck deep in rock leaked about 72,000 an hour, each keeping its damage source and so its attacker alive).
- The Danger list is untouched: a crash, a flare or a debris rock hurts as `fly_into_wall` (`BodyCrash`) or `magic`, which are not in the tag, and `/kill`, the void, lava and the rest still reach a body. The review read every damage use in the mod: nothing relies on the five types. A parked body was already immune (`BodyHost`).
- A body stuck in blocks is moved instead of left to suffocate: on the player's own tick, once a second, a body that is really stuck (`isInWall` and its box overlaps a block) goes to the nearest spot where its box fits and holds no liquid, within 3 blocks, and every fifth second within 8 (`BodyHarm.relieve`; the search, `nearest`, is pure: nearest by distance, the higher of two as near so a body in a floor comes up; the offsets are sorted once). Where there is none it stays, unharmed. It is not moved when it is carried (`CarriedEntities`), seated, held in a ship's frame (`Holds.isHeld`: that code lifts a body clear first and this would not), creative or spectating, a big body (one with hit boxes of its own: the flight rules, `ServerFlightHandler.checkOverlap`, already send one deep in blocks for two seconds back to where it was clear, and the full test run showed this move undoing that in `aBodyHeldDeepInAWallGoesBack`), or when a pack has taken `in_wall` out of the tag. A move clears the flight tracker, as other server moves do, so the speed check does not pull the body back.
- The tag is generated (`ModDamageTypeTagsProvider`, `data/void_reclaimer/tags/damage_type/harmless_to_bodies.json`) and is a new extension point, in `docs/design/extension-points.md`. `docs/design/plans.md`'s "Done, shells" says what a body takes now, and the (i028) line of `docs/approved-ideas.md` is gone.
- Reviewed (the project's rule for a change to gameplay logic): nothing in the mod relied on the tagged types, the event is registered correctly, and the extension-point rules are met. What it found, and what came of it: relocation was done in the wrong frame for a held body and broke the hold rules (now skipped for a held body, a carried one and a seated one); the leak above (the handler and the move were redone); two assertions that could never fail (the GameTest server has player-versus-player off, so a player's blow was refused before any rule was asked; and "the void still reaches a body" was always true after the crash line: both are rewritten, with pvp switched on for the test and the void and the crash checked apart); the cost for a big body (the offsets are sorted once and the wide look is every fifth second); a body that was not stuck could be moved (the move now checks it is); and the scope, which is every player's body and not only a linked shell (the docs say so).
- Tests: `BodyHarmTest` (6 unit tests: the search and the throttle) and `BodyHarmGameTests` (4): melee (a player's blow included), drowning and suffocation do nothing while the void and a crash (`fly_into_wall`) still hurt, a player's blow still hurts a mob, and a body that is not stuck is not moved; the GameTest pack adds the cactus to the tag and it does nothing while lava, which no tag names, still hurts; a body inside a block of stone takes no harm and is moved out within two seconds; and a seated body in stone is left where it is.
- Fault-checked: 14 of 14 faults caught on the final code, each by the assertion meant for it (none by a compile error): the invulnerability not set (a drowning hurts), `drown` taken out of the generated tag, the cactus taken out of the GameTest pack's tag, `player_attack` taken out of the tag (the first version could not have caught this: the test server had pvp off), the two guards that keep a body that is not stuck where it is both removed (it is moved up 45 blocks), the seated guard removed, the move finding no spot, the big-body guard removed (the Ship is moved 7 blocks, and the existing hold test `aBodyHeldDeepInAWallGoesBack` fails too), the look made every tick, the wide look never made, the height tie-break removed, distance replaced by the cube shell, the origin offered as a spot, and the radius one too wide.

## Known issues
- Not seen in a running game: the GameTests cover the damage, the move and the seated case. Not tried: a body stuck in a Sable ship's own blocks or held in a ship's frame (it is left alone by design), a Hypertube trip, and a player-built lava pool next to a stuck body (a spot holding liquid is skipped; no test).
- A big body stuck in a block that was placed on it is not moved (the flight rules only send back a body that was clear somewhere else), so it stays stuck, unharmed: as before, minus the suffocation.
- A drowning body still empties its air bar and shows bubbles once a second, for damage that cannot happen: the reviewer's idea of keeping the air full with `LivingBreatheEvent` is not built.
- The held-frame, carried, creative and flight-tracker guards have no test of their own (a held body needs a Sable ship).

## First Green: the Bio Engine opens with the first healed sector (2026-11-12, i043, the owner's answer)
- Nothing came after Earthfall for the Bio Engine, so only its price (120 carbon, 80 ice, 160 metallic, 120 silicate) held it back. A new milestone, First Green (`Milestones.FIRST_GREEN`, order 65), is reached when the first sector of ruined Earth is restored, by anyone (`SectorsRestored(1)`, the same criterion Restoration uses for all of them), and the Bio Engine's Replicator recipe waits on it instead of on Earthfall. Order 65 puts it after Dyson tier 3 (61) and before Restoration (70).
- The entry goes last in `Milestones`' table, after the schematics and relic logs, because those work their orders out from the table's size: put earlier, it moved every one of them up by one (all their generated files changed) for no reason.
- Data and text: the milestone's entry in `Milestones`, an advancement under Earthfall with the Bio Engine as its icon (`ModAdvancementProvider`), the recipe's milestone (`ModRecipeProvider`), and a title and a hint in `ModLangProvider` ("First Green", "Restore your first sector of ruined Earth"). No log text: nobody asked for story words for it.
- A world that has reached Earthfall but healed no sector loses the Bio Engine's recipe until its first sector is healed; a world that has healed one is unaffected (its milestone is reached on the next check).
- `SectorGameTests.theFirstSectorRestoredIsFirstGreenAndOpensTheBioEngine` (own batch): not reached with no sector, reached with one, Restoration not reached with one, and the Bio Engine's recipe names First Green. `docs/progression.md` has the row (7c), `tools/progression.py`'s order of play has it, and `docs/recipes.md` and the reachability list are regenerated.
- Fault-checked: 2 of 2 faults caught by the assertion meant for each, in the generated data the game reads (a milestone is read from its JSON at runtime, so a fault in `Milestones.java` would change nothing): First Green needing two sectors instead of one ("not reached with a sector restored"), and the Bio Engine's recipe put back on Earthfall ("the Bio Engine's recipe should wait on First Green").

## Known issues
- The Bio Engine's other uses (a body part, the ship tests that place one) read the block, not the recipe, so only making it in the Replicator is gated.

## A log when the first Monolith rises: "Standing" (2026-11-12, i068, the owner's answer)
- Nothing marked the first Monolith, though it is the first thing built on healed ground. The owner chose "Use my words and add the milestone": a new milestone, Standing (`Milestones.MONOLITH_RISEN`, order 66, after First Green), with a log in the words I proposed: "Log: Standing. Printed stone on ground that was ash. Nothing I carried up from the void; it stands because the ground allowed it. It will keep what I read, and whoever comes may read it too."
- How it is reached: by code, not by looking. A new criterion type, `never` (`MilestoneCriteria.Never`: never reached by looking, so a milestone that code grants with `Replicator.grant`), and `monolith/MonolithMilestone` listening to `MonolithRaisedEvent`: when a Data Monolith rises, every player on the server gets the milestone, with its toast and log. This avoids a new field on the public `MilestoneContext` (a criterion that reads "a Monolith has risen" would have needed one, and every older constructor kept). `never` is an extension point for addons too (`docs/design/extension-points.md`); the Objectives panel treats it as a discovery, as it does a schematic or a relic log, so it is not listed as a goal.
- Data and text: the milestone's entry in `Milestones`, an advancement under First Green with the Data Monolith as its icon (`ModAdvancementProvider`), a title ("Standing"), a hint and the log in `ModLangProvider`, a row in `docs/progression.md` (7d) and in `tools/progression.py`'s order of play. The (i068) line of `docs/approved-ideas.md` is gone.
- Tests: `NeverCriterionTest` (3 unit tests: never reached by looking, the milestone sits between First Green and Restoration and is a `never` one, and it is a discovery) and `MonolithGameTests.aMonolithRisingGivesEveryPlayerItsLog` (a check does not reach it, the raised event does, and a later check does not take it away). The existing `aMonolithRisesOnceItsShapeIsFilled` already proves the event fires when a shape is filled.
- Fault-checked: 8 of 8 faults caught, each by the assertion meant for it: the grant taken out of the handler ("a Monolith rose and the player did not get its log"); the generated milestone's type changed to `always` ("the generated milestone is missing from the registry, or is not a never one", in the data the game reads at runtime); `never` reached by looking ("reached by looking, before any Monolith rose" in the GameTest, and the unit test's own); `never` left out of the discoveries; the milestone ordered before First Green, at Restoration's order, and given another kind of criterion.

## Known issues
- A player offline when the first Monolith rises never gets the log. A world that already has a raised Monolith before this change does not give it either (nothing looks back).
- The log's words are the ones the owner approved, and not read in a running game.

## `link census` counts what a gone mod's items leave unread (2026-11-12, i143, i147)
- `ItemCensus` counted only what it could read. What a body (`BodyData.Unread`: sections, modules and handed-back items), the Replicator (a job's unread items, a whole job that can't be read, the output's unread items) and a body snapshot keep unread, because an item's mod is gone and the entry is kept as saved (extensibility rule 9), was left out, so a census before and after a mod was removed said nothing had changed while the items waited. Now each such stack is counted by its id behind `unread ` (`unread gone_mod:part`: 3), so it shows in a change by name.
- The rule, `ItemCensus.addUnread`: a saved compound with an `id` is one stack (its `count`, or 1 when the tag has none, as a stack of one is saved with no count), counted once whatever its components hold, as a readable stack is; anything else is looked through, so an entry (`{socket, item}`, `{mount, item}`) and a list of items both count and a socket or a mount counts nothing. For a job that can't be read as a whole it counts the `items` (what it took), as the census does for a readable job, and not what it makes. Such a job holds readable items too (cobblestone, say): they count as `unread minecraft:cobblestone`, which says what is true, that the whole job is kept as saved.
- Fabricators are not counted (the idea's i192 part): the census has never looked at a block's contents, readable or not, so that is a bigger step than counting unread entries.
- Tests: `ItemCensusTest` (7 new: a stack by id and a missing count as one, an entry's item counted once and not its socket or mount, an item's components not counted again, a list adding up, a job counting what it took and not what it makes, tags with no item counting nothing, and a change naming what a gone mod holds) and `ItemCensusGameTests.theCensusCountsWhatAGoneModLeavesUnread` (a body with a gone section, module and handed-back item, and the Replicator with a gone job item, a job that can't be read and a gone output item, through the real codecs: exact counts, and a job's results not counted).
- Docs: the `link census` row and its bullet in `docs/debug-commands.md`; the (i143) and (i147) lines of `docs/approved-ideas.md` are gone, and (i192) says the Fabricator part is still open.
- Fault-checked: 10 of 10 faults caught, each by the assertion meant for it: every unread stack counted as one (four became two); the `id` test removed (nothing counted); a stack looked through as well as counted (its components counted again, `unread minecraft:...`); a list not looked through (a list of items counted nothing; the first try of this fault did not compile, so it was redone as a list that counts only when empty); a job that can't be read counted whole (what it makes counted too); the mark changed (names read `? gone_mod:...`); and, in the GameTest, a body's unread sections, the Replicator's unread items, its jobs that can't be read, and a readable job's unread items each left out.

## Known issues
- Fabricators are not counted at all (i192).
- A saved tag with a count and no `id` names no item and is not counted.
- Not seen in a running game: the census is a command whose numbers the GameTest checks through the real codecs.

## The Charging Pad's Ponder scene shows a Helper Drone (2026-11-12, i077)
- `MachineScenes.drone(scene, at)` is the one shared way for a scene to show a Helper Drone (the idea's "one shared helper"): it makes a `HelperDrone` in the scene's fake level with `scene.world().createEntity`, placed with `moveTo` so its old position is its place too and it does not fly in from the origin. A drone's own `tick` returns at once off a `ServerLevel`, so none of its logic runs there: what a scene shows of it is where it hovers and its idle animation (GeckoLib).
- The Charging Pad scene has one hovering just over the pad from its first caption on, and that caption now points at the drone.
- Docs: "Ponder scenes" in `docs/design/machines-and-materials.md` says how to show a drone, and the (i077) line of `docs/approved-ideas.md` is gone.
- Seen in a game (the headless client, `quick.sh ponder void_reclaimer:charging_pad`, a shot every 3 seconds): the drone from the first caption to the last, the three captions as before, and nothing in the log from it.

## Known issues
- The change is client-only and visual: no test runs it, and it was not fault-run. The contact sheet is stills three seconds apart, so the idle animation is not seen moving.
- Only the Charging Pad's scene has a drone. The idea named the Station Core's scene and the drones' own scene as well: the station scene says nothing about drones, and the drones' own scene does not exist.

## The backlog records the owner's three unbuilt answers (2026-11-12)
- The owner answered the Running Decisions page. Three of the changes they chose are not built yet; the backlog (`docs/approved-ideas.md`) now says so beside each: (i044) a second core mount on the Titan's neck, a body and save change; (i010) printing as the Replicator charges, where what should change is unclear (a print already runs at the recharge rate once the buffer is empty, and the page has a question for it); and a new (i072) line for the working version of `/vrphoto screen`, a server command that opens a working screen on made-up data.
- The (i140) line is gone: the Diversified log is in the owner's words since 2ea62c6e, and the line that said it still introduced the Backup Core was left behind.
- Docs only: no code, no data.

## The full CI on 3e7b5b77 is green in 839 s (2026-11-12)
- Eight code merges since the last full CI (846e8833): the pylon stress default (1a69f47a), the Backup Core picture's place (ceb05854), Log 0004's words (2ea62c6e), shell damage (6773c493), First Green (3c55cedd), Standing (dec75574), the census of unread items (664c6493) and the Charging Pad's Ponder drone (f2e616a8). The run was on `3e7b5b77` on the Omen, started from the `reclaimer-w2` worktree at 20:03 to have one green result for the end of the stretch: the build and unit tests, the tool tests, both GameTest suites with real chunk saves (174 s and 76 s), datagen up to date, and the 31 main restart tests in two lanes (555 s). `HANDOFF.md` says so, and its merge counter is 0 again.
- Not checked: loading a world saved before these changes. The CI only makes fresh worlds, and none of the eight changes touches how a world is saved except the two new milestone keys (First Green and Standing), which an older save simply does not have yet.
- First Green moved the Bio Engine's recipe from Earthfall to its own milestone, and `docs/reachability.md` does not mention the Bio Engine, so it needed no new run of `tools/reachability.py`.

## First Green has a log, and a test keeps every milestone's words (2026-11-12)
- Found in the headless client while looking at Standing's log: the Codex Journal listed First Green with the raw keys `log.void_reclaimer.first_green.title` and `.text`, and its toast would have read the same. The First Green PR (3c55cedd) gave the milestone a name and a hint but no log, and every milestone writes one: the toast and the Journal read the lang keys `log.<ns>.<id>.title` and `.text` unless the milestone's data holds the words inline. All 37 built-in milestones had them except First Green. Its log is now a placeholder in the style of the Dyson tiers': "Log: First Green" and "[Placeholder, lore text pending.] The first sector of ruined Earth is restored: the Bio Engine can be made." It says what the milestone opens and tells no story.
- `MilestoneTextTest` (a unit test over the generated data and `en_us.json`) says every built-in milestone has its name, hint, log title and log text, unless its data holds the text inline (Awakening's log text does). Before the lang lines were generated it failed on exactly the two missing keys, and four faults were caught afterwards (each of First Green's four keys renamed in the lang file).
- Seen in the headless client, before the fix: Standing's toast ("Log: Standing", "Press R to read it in the Codex.") and its Journal entry with the owner's words, wrapped in the right-hand column at 427 x 240, and First Green's raw keys. The fixed row was not looked at again.

## `debug clamp` and `debug dock` read and drive the Docking Clamps (i111, i169; 2026-11-12)
- `debug clamp` (`debug/ClampsReadout`) lists every Docking Clamp loaded in the level you are in, nearest first: the ship it sits on ("on no ship" for one on none), where it is and which way it faces, how far, whether it is powered and its face clear, and what it last answered when empty. A clamp that holds a vessel gives its name, how many blocks, whether every held block lies in its own ship's plot (`OUTSIDE` when one does not: plot and world positions are the commonest mix-up of the ship code, i109) and whether it lets go when its power goes or on use. The clamp gained two read accessors for it, `dockedBlocks()` and `letsGoWithPower()`.
- `debug dock` (`debug/DockDebug`) is three commands. Seated at a Helm, `debug dock` prints the way in for that ship as a script's `getApproach()` reads it: the distance from the clamp's face, the closing speed, the drift, how far off a quarter turn and level it is against the clamp's tolerance, whether the clamp is powered with its face clear, whether it is ready, and why it last turned the ship away. `debug dock on` makes the clamp nearest the command's place dock what sits in front of it now, and `debug dock off` makes it let its ship go: the calls a script's `dock` and `release` make, with no redstone wired. That is the way round the test client's problem (the clamp's lever can't be reached from a Helm's seat, so "docked: the block goes", UI 5.3b, was never seen there). A clamp docked this way lets go on use, not when its power goes, as one a script docked does.
- Tests: `ClampsReadoutTest` and `DockDebugTest` (the words: empty, holding, a block outside its plot, on no ship, every status worded and distinct, nearest first, the approach's lines and its refusal), and two GameTests in `StationGameTests` that run the real commands through the dispatcher: `theClampReadoutFollowsADocking` (a real station and visitor: empty, then docked with all 3 blocks in the plot, then empty again) and `aClampOnNoShipSaysSoInTheReadout` (two clamps on no ship: the nearer is listed first and is the one `dock on` answers for). 15 faults, each breaking one assertion, were caught.
- Not run: `debug dock` seated at a Helm. Its words are tested; the wrapper takes the Helm's last readout the way `debug helm` takes its trace. The other half of i111, a speed-check counter (`/vr flight stats`), is still to build.

## `debug speedcheck` counts what the speed check makes of a flying player (i111; 2026-11-12)
- The server's speed check (`ServerFlightHandler.checkSpeed`: a one-second window, a pull back when the body moved more than its top speed allows) now records every check in the player's `FlightTracker` (`flight/SpeedCheckStats`; not saved; kept when the tracker forgets its window): how many checks ran, how many ended in a pull back, the passing check that came nearest the limit (the share of the distance allowed, with the numbers) and the last pull back. `debug speedcheck [player]` prints it. It is for the day a player says they were pulled back in legal flight: a pull back that went only a little over, or a closest pass near 100% with none, says the limit (the config's `speedCheckTolerance`) is too tight.
- How far a body may move is one formula now, `FlightPhysics.allowedDistance`, used by `exceedsSpeedLimit`, by the stats and by the warning in the log. The decision is unchanged: the old flight tests and `FlightPhysicsTest.speedLimitCheck` pass as they were.
- Tests: `SpeedCheckStatsTest` (6 tests), one in `FlightPhysicsTest` for the formula, and two GameTests that drive the real tick and the real command: `theSpeedCheckCountsLegalFlight` (a hundred ticks at top speed: 70 or more checks, none pulled back, the closest pass at the share the formula gives) and `theSpeedCheckCountsAPullBack` (a speed hack is one check and one pull back, kept after the tracker is cleared, and the command names the player by selector). 14 faults, each breaking one assertion or the decision itself, were caught.
- With this, i111 (debug readouts) is finished: `core list`, `link outboxes`, `debug clamp` and `debug speedcheck` are built.

## The Levitite Blend's JEI page says both ingredients go in together, and a test keeps every translation key the code names translated (i095; 2026-11-12)
- (i095): Create's heated mixing for the Levitite Blend (Pure Silicon Dust and Fine Carbon Powder) can't be fed one item at a time to a Basin: the dust alone melts into Liquid Silicon first, and that with the powder makes Silicon-Carbide Slurry instead. The owner approved "a recipe change, or a note in JEI"; this is the note, the smaller of the two. `VoidReclaimerJeiPlugin` adds an Information page to the Levitite Blend fluid (`jei.void_reclaimer.levitite_blend`), only when Aeronautics' fluid exists. Seen in the headless client with JEI: the fluid's page has the Information tab, and the words wrap inside its box. The recipe itself is Create's and is unchanged.
- `TranslationKeysTest` (a unit test over the source and the generated `en_us.json`): every translation key of ours (one with `void_reclaimer` in it) that the code names in full, in a `translatable("...")` call, is in the lang file. 473 are checked today, and it failed on exactly the new key before its lang line was generated. It does for keys in code what `MilestoneTextTest` does for milestones: a missing key shows raw to the player, as First Green's log did. Keys built by joining a prefix and an id are not checked by it, nor are keys named by a constant. Two faults caught (the key renamed in the lang file, and in the code).
- Not done: a recipe a hopper or funnel can feed (the other half of the idea) would change a chain that is Create's; the note stands in for it until the owner says.

## GameTests that set config have a batch of their own, and a test keeps it so (the T14's idea, the owner's yes of 2026-11-12)
- `GameTestConfigBatchTest` (a unit test over the GameTest sources): a `@GameTest` that calls `Config.X.set(...)`, directly or through a helper of its class, names a `batch`. The tests of a batch run side by side and most of the suite is in the default one, so a test that changes a value for its run changed it for every test beside it, a failure that comes and goes with what happens to share the batch. Restart tests (`...BeforeRestart`, `...AfterRestart`) and benches (`...Bench`, which run only when a term names them) are left out, and tests that set the same values may share a batch. A net, not a proof: config set through another class's helper, or through a name, is not seen. Its fixture tests keep the scan itself honest (a direct setter, a helper, a comment, a restart test, a bench).
- It found 11 tests in the default batch that change config: `theConfigSwitchesItOff` (acid drizzle off, now `acid_drizzle_off`), `debugHeldReadsAHold` and the two `SpinGravityGameTests` ones that switch held bodies on (`hold_bodies_on`), the two fast collector tests, which cut the drone's tank and speed up its collecting through a helper (`fastCollector`), the two `ShipResumeGameTests` ones that set cloud drag to 0 (`ship_resume_no_drag`), the starter dust switch (`starter_dust_off`) and the two `StationGameTests` ones that cut a station's block limit (`anchor_max_blocks`, `station_max_blocks`). Each group now runs in a batch of its own. Those 11 and the flat collector beside them were run in their suites (8 in the main one, 4 in the Aeronautics one) and pass.
- 7 faults caught: a batch taken off a direct setter and off one that sets through a helper, the bench and restart exemptions, the helper detection, the comment stripping and the batch detection.
- The rule is in `.claude/skills/gametest/SKILL.md`, under "Writing GameTests".

## The cleared-areas test reads `clearArea` too (the owner's yes of 2026-11-12)
- `GameTestSpotsTest` ("no two GameTests clear the same blocks") scanned only the two `NaniteGameTests` helpers, `inLoadedArea` and `inEntityTickingArea`. The Station and Aeronautics tests, the biggest part of the second suite, clear their ground with `AeronauticsGameTests.clearArea(server, level, pos)`, which empties 10 blocks each way round `pos`, and none of those were looked at. The scan now reads `clearArea` calls as cubes of 10 (the level it names; `space` is deep space, as a call that names none), and skips a helper's own declaration (`static void clearArea(...)`), which it used to count as a call it could not read.
- No clash turned up: the 65 or so `clearArea` spots it can read (one is left out, as before) are all apart. A new fixture test in the file keeps the reading honest (two calls in one test, an `east` step, a test in a batch and a level of its own).
- 5 faults caught: a real clash made between two Station tests of the default batch (`aStationCoreAssemblesItsHullAndNamesIt` moved onto `aStationSetsDownWhereItIsTurned`'s spot), the pattern without `clearArea`, the radius, the level name and the declaration skip. (The first try of the real clash used a pair in different batches, which never run together, and was rightly not caught.)
- `.claude/skills/gametest/SKILL.md` names the three calls.

## A Backup Core that waits for a slot says so, with its place in line (i137; 2026-11-12)
- A core that finds its owner's list full (an old save can hold more than three) waited off the list with only a chat line and `core list` to say so, so a player saw a core missing from the death screen with nothing on the core to explain it. Now the block says: its goggles and Jade lines read "Not on your list: waiting for a slot (place 1 in line), as 3 cores are listed" (gold, under its name), and are gone once it joins. The core works out its place once a second (`BackupCoreList.place`, `BackupCores.placeOf`), keeps it in `place` (saved, and sent in its update tag, where the client's goggles read it) and says nothing while its owner is offline.
- CC: the Backup Core's peripheral gains `isListed()` (on its owner's list, the cores the death screen offers), `isWaiting()` and `getWaitingPlace()` (counting from 1, 0 when it is not waiting); `docs/CC_PERIPHERALS.md` and `docs/design/replicator-and-tools.md` say so.
- Tests: `BackupCoreWaitingTest` (the place by the core's id, a listed core's 0, the next moving up), the existing `aFourthCoreWaitsAndJoinsWhenASlotFrees` GameTest now also waits for the place, reads the goggle lines, the update tag and the peripheral of the waiting core and of a listed one, and checks that it clears once the fourth core joins; `theSpawnAndTravelBlocksArePeripherals` checks the three new functions exist and answer for an unplaced core. 9 faults caught, from the place counted from 0 to the place missing from the update tag.
- Not seen in a running game: the line on a real client's goggles and Jade box (its words and colour are one line of lang and one style; `TranslationKeysTest` keeps the key translated).

## A Charging Pad holds enough to charge one drone: the buffer default is 6,000 FE (i012; 2026-11-12)
- The T14 measured that a pad's 4,000 FE won't fill one drone from where it goes home (20%) to where it goes back to work (90%): that trip costs about 5,600 FE, so a pad that is not fed, on a base the sun can't reach, gave up partway. `helper.padFeBuffer` now defaults to 6,000, the smallest round number that holds the whole trip at the defaults. A config file written before this keeps its 4,000 until its `padFeBuffer` line is deleted (the config's tooltip says "Default: 6000").
- `ChargingPadDefaultsTest` works the trip out from the other defaults (70% of a 2,400 battery is 1,680 charge, at 3 a tick for 560 ticks, at 10 Forge Energy a tick: 5,600) and says the buffer holds it. If someone changes one of those defaults, it fails and says what a pad should hold now. 3 faults caught (the buffer back to 4,000, the charge rate, the share a drone goes back to work at).

## The full CI on c27e16e1 is green in 846 s (2026-11-12)
- Six code merges since the last full CI (3e7b5b77): First Green's log (8578ac83), `debug clamp` and `debug dock` (cc2b38c2), `debug speedcheck` (faa788ad), the Levitite Blend's JEI note with the translation-key test (6fa43365), a waiting Backup Core's place in line (19b60e28) and the Charging Pad's 6,000 FE buffer (c27e16e1). Two merges of tests alone (the GameTest config batches, 02a83ef6, and the cleared-areas test reading `clearArea`, 0cdce239) do not count. The run was on `c27e16e1` on the Omen, started from the `reclaimer-w2` worktree at 21:29: the build and unit tests (20 s), the tool tests, both GameTest suites with real chunk saves (177 s and 76 s), datagen up to date, and the 31 main restart tests in two lanes (559 s). `HANDOFF.md` says so, and its merge counter is 0 again.
- The run was due straight away, not at ten merges: the waiting Backup Core's place in line (19b60e28) adds one saved field to the Backup Core block (`place`, written by `saveAdditional`, read as 0 when an older save has none). It is the only change among the six that touches saved data.
- Not checked: loading a world saved before these changes. The CI only makes fresh worlds; the one new saved field reads as 0 when it is missing (`tag.getInt`), and the speed-check counts live on a player attachment built without a codec, so they are never saved.

## `quick.sh start` and `window` refuse while a heavy job holds the machine's lock (i180; 2026-11-12)
- A test client started beside a verify, a GameTest run or the full CI ran the machine out of memory (`docs/machine.md`), and `quick.sh start` never looked at the lock `tools/heavy.sh` holds. It does now: `start` and `window` ask `quick.sh idle` first, before they compile anything, and stop with "a heavy job (tools/heavy.sh: a verify, GameTests, the full CI or a build) is running: start the client when it ends, or set VR_CLIENT_ANYWAY=1 to start it beside the job". `quick.sh idle` is also a command of its own (exit 0 when no heavy job runs, 1 when one does), listed in `docs/debug-commands.md` as `DebugCommandsListedTest` asks.
- Two ways round it, so the check cannot lock anyone out: a start inside `tools/heavy.sh` goes ahead (that tool sets `VR_HEAVY_HELD` and holds the lock itself, so the client would otherwise refuse its own caller), and so does `VR_CLIENT_ANYWAY=1` (`window` is the owner's own game in a real window).
- `tools/test_quick_idle.py` has six tests: a free lock is idle, a held one refuses and a released one does not, the two ways round it, the refusal saying how to go ahead, and `start` and `window` asking before their first `./gradlew`. It moves the lock with `VR_HEAVY_LOCK`, so it never depends on what the machine is doing, and it is a line in the build file's tool tests, so verify and the full CI run it. 10 of 10 faults caught, in a temp copy since `tools/fault.py` only drives Gradle tests: the check always passing, missing from `start`, missing from `window`, placed after the compile, ignoring `VR_HEAVY_HELD`, ignoring `VR_CLIENT_ANYWAY`, the refusal exiting 0, the refusal not saying how to go ahead, no `idle` command, and the lock path fixed.
- Half of the idea, on purpose: the other way round, a heavy job started beside a client that is already up still does not wait. `tools/heavy.sh` could wait for one as it does for the Android build, but a client left up overnight would then hold every verify and landing on the machine until someone stopped it. The idea named both ("a `heavy.sh --hold`, or `quick.sh` taking the lock until `stop`"); this is the half that cannot hold anything up forever. `docs/machine.md` says so.

## The owner's answers to the first five defaults of the evening (2026-11-12)
- Kept as built: First Green's placeholder log ("until I write one"), the Charging Pad's 6,000 FE buffer, and the waiting Backup Core's line (one answer, "As built"). A new row asks again with the line's width, since Jade draws its whole box smaller for a line of 79 characters; nothing changed.
- The Levitite Blend: "Also change the recipe so a hopper can feed it". Not built: our three silicon recipes (`liquid_silicon`, `silicon_carbide_slurry`, `levitite_blend`) share inputs and a Basin starts the first recipe that matches, so every change that makes the order of feeding not matter changes the silicon chain somewhere else. The ways I see are a row on the Running page (`n1112z-levitite-design`); the JEI note stands. The answer is in `docs/approved-ideas.md` so it is not asked again.
- The Titan's second core: "As proposed: add up, the weakest tier counts, an old Titan gets a Mk I core". Recorded in `docs/design/body.md` ("Two cores in a Titan") and on the backlog line (i044). Not built: a body and saved-data change (a neck core mount, `BodyStats` adding the cores, a Mk I core put in an old Titan's neck when it loads, the Core Kit's price) that wants a reviewer and a full CI straight after, too big to start at the end of a stretch.

## The Levitite Blend's JEI note says to put the powder in first, and two tests pin the two feeding orders (i095; 2026-11-12)
- The note added a few merges ago said Pure Silicon Dust and Fine Carbon Powder "have to go in together". That was too strong, and the owner's answer to it ("Also change the recipe so a hopper can feed it") made me measure. A throwaway GameTest fed a heated Basin one item at a time (8 and 40 ticks apart, a hopper's pace and a slow one): **the powder first, then the dust, makes 250 mB of Levitite Blend**, the same as both at once; **the dust first, then the powder, makes one Silicon-Carbide Slurry** instead (the dust alone melts into Liquid Silicon first). So a hopper line that keeps the Basin stocked with powder and meters the dust in after it already works today; only the other order goes wrong. The throwaway test was not kept.
- `jei.void_reclaimer.levitite_blend` now reads "Mixed in a heated Basin from Pure Silicon Dust and Fine Carbon Powder. Put the powder in first, or both together: fed the dust alone, the Basin melts it into Liquid Silicon, and that with the powder then makes Silicon-Carbide Slurry instead."
- Two GameTests in `BasinRigGameTests` keep the note true on the real heated Basin rig: `aHeatedBasinFedThePowderFirstMakesLevititeBlend` (powder, 8 ticks, dust: the blend is in the tank and no slurry came out beside it within the next 100 ticks) and `aHeatedBasinFedTheDustFirstMakesSlurryInstead` (dust, 40 ticks, powder: the slurry is in the Basin and no blend came out). They look the blend up from the recipe's own result, at the spots 217_500 and 217_700. If Create or a recipe change makes the order stop mattering, or matter the other way, a test fails and the note is the thing to correct. 3 of 3 faults caught: the two items fed in the wrong pair (both tests fail), the last check turned round (both fail, and say which product came out beside the other), and no gap between the items (the dust-first test fails, since the two at once make the blend).
- Not done: the recipe change the owner picked. Our three silicon recipes (`liquid_silicon`, `silicon_carbide_slurry`, `levitite_blend`) share inputs, and every change that makes the dust-first order work too changes the silicon chain somewhere else; the designs, each with its catch, are the Running page's row `n1112z-levitite-design`, which gained an option for exactly this step (keep the recipes, the note says powder first).

## `debug dock` says what the finder wants when it finds no clamp, and gives the configured range (found by using it; 2026-11-12)
- Seated at a test ship's Helm in the headless client (`scene ship`, `debug sit`), with a powered Docking Clamp placed 15 blocks away in the world, `debug dock` said "No Docking Clamp within 64 blocks of this Helm's ship" while `debug clamp` listed that clamp at 14.8 blocks. Each was true to the code, and the first one's words were wrong: the Helm's finder (`DockingApproach.nearestClamp`, which a script's `getApproach()` uses too) counts only a free clamp that stands on another vessel, so a clamp on no ship, on the Helm's own ship or already holding something is left out. The line also printed the default range, 64, not the configured `ship.dockingRange`, so a world with another range would have been told a wrong number. The readout was added earlier today (`debug clamp` and `debug dock`, cc2b38c2), so this is a defect in that change, found the first time it was used at a real Helm.
- It now reads "No free Docking Clamp on another vessel within N blocks of this Helm's ship (config ship.dockingRange); debug clamp says why a clamp is left out", with N the configured range. `DockDebug.noClamp(range)` builds the line and the command passes `Config.DOCKING_RANGE.get()`. `DockDebugTest` pins the words (they name a free clamp on another vessel) and that the range in them is the one passed (200 says 200). 2 of 2 faults caught: the old wording back, and the default range in place of the passed one. Not covered by a test: the command passing the configured value (one call). Not looked at again in the running game after the change.
- The first look at `debug dock` in a running game: both no-clamp paths (no clamp loaded in the level, and a clamp on no ship) read correctly at a real seated Helm. Not seen: a ready approach to a clamp on a station, and `debug dock on` docking a ship.

## Shell damage and the stuck-body move seen in a running game; the full CI's one WARN is a test's own case (i028; 2026-11-12)
- **Seen for the first time in a running game** (the headless test client on main 5ce9a90d, a real player in survival with 12 health; natural regeneration off for the second check):
  - `/damage @s 6` with `minecraft:mob_attack`, `minecraft:drown`, `minecraft:in_wall` and `minecraft:player_attack` each answered "Target is invulnerable to the given damage type", and Health stayed 12.0. `minecraft:magic`, which is not in `#void_reclaimer:harmless_to_bodies`, answered "Applied 6.0 damage" and Health went to 6.0. So the tag's kinds are refused in a real client and the rest still hurts, as the tests say.
  - A body standing in two stone blocks (`/execute at @s run fill ~ ~ ~ ~ ~1 ~ minecraft:stone`, "Successfully filled 2 block(s)") was moved out within 4 s, 1.18 blocks to the free side (z 19999.02 to 19997.84), and its Health read 12.0 before, 4 s after and 9 s after: no suffocation. A first run, with regeneration on and no reading at the start, moved the body 2.2 blocks and ended at 11.0 after the 6.0 the damage run had left; regeneration explains that, but only a starting reading would have proved it, so the controlled run is the one that counts.
  - Not seen: the exceptions (a body carried, seated, held in a ship's frame, creative or spectating), a big body, Earth, and the air bar while drowning (the row `n1112y-shell-harm` on the Running page offers keeping it full).
- **The full CI's Aeronautics log has one WARN that is not a fault.** `build/ci-aeronautics.log` has "A ship crossed the portal but could not be assembled on the far side at BlockPos{x=0, y=66, z=-6}" (from `ShipPortalTravel`). It is the test `ashipthefarsidecantassembletakesitspilotalong` (`ShipPortalGameTests`) forcing that path on purpose: it adds its ship's name to `UNASSEMBLED_FOR_TESTS`, and the line stands right before the test's own timing line in the log. Nothing to chase.

## A waiting Backup Core's goggles and Jade line is one short line (follow-up to i137; 2026-11-12, shipped 2026-11-13)
- The owner chose this wording on the Running page (`n1112z-waiting-line-width`, "Shorten", 2026-11-12 about 22:45), after first keeping the long line "As built" before its width was measured.
- The waiting line added a few merges ago, "Not on your list: waiting for a slot (place 1 in line), as 3 cores are listed", is 79 characters. That is the longest goggles or Jade line in the mod by 22 (the next is 57, the median 26). In the headless client a listed core's Jade box (its longest line, "Sunlight towards the next: 11%", 30 characters) is 550 pixels wide at GUI scale 3 on a 1280-wide window, so 79 characters, 2.6 times that line, would make a box about as wide as the whole window at that scale (worked out from that line's width, not measured); `OverlayFit` draws Jade's box smaller in whole steps when it passes half the GUI's width, and here that is the smallest step: looking at a waiting core would shrink the whole box, its other lines too. The owner has had lines shortened for this before (the Station Anchor's, `i1111-anchor-jade`).
- It now reads "Not on your list: place 1 in line for a slot" (46 characters, inside the 57 the others reach). It no longer says how many slots there are (3): `debug core list` and the Codex do. Changed: the lang line, the one translatable call (it stops passing the list's size), the GameTest's expected words (`aFourthCoreWaitsAndJoinsWhenASlotFrees`), and the words in `docs/design/replicator-and-tools.md`.
- Not seen in a running game: the waiting line itself. A fourth core could not be placed by hand in the headless client (a right-click on a core uses the core, so it cannot be placed against another's face, and the view did not follow `/tp` with a rotation), so a quarter of an hour went on getting three listed. The width above is measured from a listed core's box in the same client.

## tools/ship.sh refuses a branch with a commit by any address but the owner's noreply one (owner, 2026-11-13)
- One commit on main (d9025fec, 2026-11-12) carries the owner's personal address, and 113 commits since 2026-11-12 carry a second address: the Omen's global git identity, used by quick commits made outside `tools/ship.sh` (such as the merge counter's). The owner chose the noreply address only.
- `tools/ship.sh` now lists the branch's commits (`origin/main..HEAD`) after fetching and stops when any author or committer address differs from `99926166+voidien@users.noreply.github.com`, naming the commits and printing the rewrite that fixes them (`git rebase --exec 'git commit --amend --no-edit --reset-author'`). Its own commits and merges use the same address from one variable.
- `tools/test_ship.sh` ships a branch with a commit by another address: it stops, names the address and lands nothing; after the printed rewrite it lands. Checked that the test fails with the check taken out.
- Every Omen checkout now has the noreply address as its repository-local identity (`git config --local`, shared by the worktrees; the workshop repository too). The T14 was asked to do the same before its next commit. Commits already on main stay as they are: rewriting main's history was not asked for.

## PROGRESS.md's "Decisions pending" holds only what is open; the fold leaves out a bare "- None." (owner, 2026-11-13)
- The owner's answer on 2026-11-13 ("Fold skips + one prune"): the Running Decisions page is where open questions live. `PROGRESS.md`'s "Decisions pending" had 405 bullets from 2026-11-07 to 2026-11-12, every default of those stretches, nearly all answered on the page since.
- 394 of them, with their group lines, moved word for word to `docs/history/decisions-2026-11-07-to-12.md` (95 KB), as the defaults before 2026-11-07 went to `docs/history/decisions-accepted.md` on 2026-11-08. The six bullets of the four rows still open on the page stay (Log 0004's title, who gets the Standing log and its title and hint, the census's unread lines, the hovering drone in the Charging Pad's scene). The eleven bare "- None." lines are gone.
- `tools/progress_fold.py` leaves a note's bare "- None." (or "- None") out of the two lists; a "None:" with words after it stays. Two tests in `tools/test_progress_fold.py`; checked that the first fails with the filter taken out. `HANDOFF.md`'s running-page rule and `docs/progress/README.md` say so.

## tools/ship.sh moves the full CI's merge counter itself and says whether a full run is due (2026-11-13)
- The owner approved the suggestion of 2026-11-12: one early full run (14 minutes, on 3e7b5b77) came after eight game-code merges with no saved-data change, because the count and the rule were read by hand, and the counter was moved by a scratch script outside the repository (whose commits also carried the Omen's own git address).
- `tools/ci_due.py` reads the branch against `origin/main`: game code is `src/main` and `src/generated` less the GameTests and their pack. It prints one line: "Full CI: not due: 4 of 10 game-code merges, no saved-data, chunk or restart-test change.", "Full CI: due now: 10 of 10 game-code merges.", "Full CI: due now: this merge may touch saved data (StationCoreBlockEntity.java: ListTag)." (a word match on the changed lines, naming the file and the word, so a person decides), "... changes a restart test (RestartGameTests.java)." or "not due: no game code changed". With `--bump` it writes main's count plus one into `HANDOFF.md`, so a ship run again after a failure counts once.
- `tools/ship.sh` calls it after merging `main`, commits "HANDOFF: the merge counter" when the count moves, and repeats the line after the landing. `HANDOFF.md` says the count is never moved by hand now; the T14 was told.
- Tried on four past merges: the Station Core's 512 slots (cae09f8e, a new save list) reads "due now: saved data", the shell-damage rule, the coloured lights and the dock wording read "not due".
- Tests: `tools/test_ci_due.py` (9: game code counts, tests, tools and docs do not, the tenth is due, saved data and chunk words are due and named, a restart test is due though it is a test, a save word in a GameTest is not saved data, a second run counts once), and `tools/test_ship.sh` ships a game-code branch twice (the count moves once, the landing says "4 of 10") and a docs branch (it does not move). Checked that the ship test fails with `--bump` taken out. `tools/verify.sh` runs the new test with the ship tests.

## Levitite Blend from Silicon-Carbide Slurry on a heated Basin (2026-11-13)
- The owner's answer to row `n1112z-levitite-design` in the stretch briefing of 2026-11-13: "(a) only" (a heated Basin turns Silicon-Carbide Slurry into Levitite Blend; (b), Liquid Silicon taking two dust, is not wanted). This settles i095's recipe half, so its line leaves `docs/approved-ideas.md`.
- New recipe `create/air/levitite_blend_from_slurry` (`ModCreateRecipeProvider.air()`, `siliconChain` toggle): one Silicon-Carbide Slurry, heated mixing, 250 mB of `aeronautics:levitite_blend`, the same as the dust-and-powder recipe. Its id does not end in `levitite_blend`, which `BasinRigGameTests.levititeFed` uses to find the one dust-and-powder recipe.
- Measured, not assumed: a heated Basin fed the dust first melts it into Liquid Silicon, the powder makes slurry of that, and the same Basin then mixes the slurry into the blend, with no slurry left 100 ticks later. So a hopper's feeding order no longer matters.
- What changes elsewhere: slurry for Thermal Shielding Tiles and Silicon-Carbide Coating has to be mixed in an unheated Basin, Liquid Silicon piped in from a heated one, or the heat turns it into blend. The JEI note on the blend's page now says both orders work and to mix slurry for tiles and coatings without heat (was: put the powder in first). `docs/design/ships-and-stations.md` and `docs/design/machines-and-materials.md` say the same.
- Tests: `BasinRigGameTests.aHeatedBasinFedTheDustFirstMakesSlurryInstead` is now `aHeatedBasinFedTheDustFirstStillMakesLevititeBlend` (dust first, powder 40 ticks later: blend, and no slurry beside it); the powder-first test and `everyHeatedMixingRecipeRuns` (which now runs the new recipe too) pass. Fault-checked: with the recipe's input changed to Carbon Paste, the dust-first test fails with "no Levitite Blend after the powder and the dust".

## CC: a docked vessel's own computer hears `vr_autopilot_done ... docked` (2026-11-12)
A clamp that takes a vessel moves its blocks into the station. CC: Tweaked closes a computer whose block is removed and keeps no instance (`AbstractComputerBlockEntity.setRemoved` to `unload` to `ServerComputer.close`; the instance id is not saved), so the vessel's computer starts again in the station with its `listen()` gone, and the `docked` end of its command reached nobody. Now the end waits for it.

- **`ShipDockedEvent.getLanding(BlockPos inVessel)`** (`api.event`): where a block of the ship, by its old place in the ship's plot, is now in the station's. Null for a place that held no block of the ship. A new constructor takes the old places in the order of the blocks; the old constructor stands, and an event made with it answers null for every place. `station/DockingClampBlockEntity.dock()` posts with the new one (the one line changed in `station/`, agreed with reclaimer).
- **`HelmAutopilotEndedEvent.getMovedTo()`** (`api.event`): after `docked`, the Helm's block now, in the station's plot; null for every other end. A new constructor takes it; the old one stands. `ship/DockingAutopilots` fills it from `getLanding`.
- **`ListeningComputers.hold(level, pos, ticks, event, values...)`** (`compat/cc`): queues to the computers listening at the place, and with none there keeps the event for that many ticks; the first `listen()` for the place in time is handed it, once. Never saved; emptied when the server stops; entries past their time go at the next `hold`.
- **`CCEventBridge`** holds a `docked` end at `getMovedTo()` for `DOCKED_END_HELD_TICKS` (200 ticks, a constant). The old place is still queued to as before.
- Docs: `docs/CC_PERIPHERALS.md` (`approachDock()`, `vr_autopilot_done`), `docs/design/extension-points.md` (both events' rows), `docs/design/ships-and-stations.md` ("The autopilot", the owed game checks), `HelmPeripheral.approachDock`'s javadoc.

**Tests** (aero suite):
- `AeronauticsGameTests.aDockedVesselsComputerHearsOfTheDockWhenItListensAgain` (X 370_000): a script's `approachDock` docks; the end says where the Helm went, a Helm the clamp holds stands there, a computer that calls `listen()` on it 5 ticks later hears `vr_autopilot_done approachDock docked` once, and a second one a tick later hears nothing.
- `AeronauticsGameTests.aDockedEndIsNotKeptPastItsTime` (X 371_000): the same 202 ticks after the dock; it hears nothing.
- `StationGameTests.aClampTellsOfAShipDockedAndLetGo` (the event's extension test) now reads `getLanding` for each of the ship's three blocks and for a place that was none of them.

**Seen to fail** (`tools/fault.py`, cold): five faults, five caught: the clamp posting with the old constructor (the station test); `DockingAutopilots` passing no landing; `listen()` not taking the kept event off; an event past its time still handed over (the late test); the bridge never holding.

**In-game check still owed (client):** a real computer aboard a ship, its startup program calling `listen()` then `os.pullEvent("vr_autopilot_done")`, docked by `approachDock()`: it restarts in the station and prints `approachDock docked`.

## Known issues
- The test computers are stand-ins: no test restarts a real CC computer, so "a real startup finishes within 200 ticks" is the in-game check above, not a test.
- The kept end goes to the first computer that listens at the Helm's new place, whichever it is: one on a wired modem that reaches the docked Helm could take it before the vessel's own.
- A vessel let go again within the 10 seconds leaves the kept end at the place in the station's plot, where it lapses unheard.

## CC: `approachDock()` gives up after 30 seconds off a clamp that stays not ready (2026-11-12)
An `approachDock()` that came to a clamp which would not take the vessel (no redstone signal, its face blocked, the vessel not lined up) waited three blocks out for as long as the script kept the command, and the script heard nothing. Now the wait has an end, and the end has a word.

- **New reason word `not_ready`** (`HelmAutopilotEndedEvent.NOT_READY`, mirrored on `ship/Autopilot`): `approachDock` waited 600 ticks on end off its clamp and the clamp was never ready. Told on the game bus and as `vr_autopilot_done approachDock not_ready` to a listening computer. The script still has the Helm afterwards, as after `refused`.
- **What counts as waiting** (`Autopilot.ApproachDock.waiting`): a tick with the clamp not ready and the hull within 1 block (`WAITING_WITHIN`) of its waiting spot, three blocks out. A slow flight in is not counted.
- **The count** is the Helm's (`HelmBlockEntity.approachWaited`), handed to the command each tick as `Autopilot.Dock.waited`. A ready clamp sets it to 0; a new approach starts at 0; the same command given again (a renewal) keeps it. It is not saved: a command is never saved.
- **Order of ends** (`ApproachDock.ended`): `out_of_range`, then `refused`, then `not_ready`.
- `Autopilot.Dock` gained a last component `waited`; the old 7-argument constructor stands (waited 0).
- Docs: `docs/CC_PERIPHERALS.md` (`approachDock()`, `vr_autopilot_done`), `docs/design/extension-points.md` (the event's row), `docs/design/ships-and-stations.md` ("The autopilot", step I, the owed game checks), the javadoc of `HelmPeripheral.approachDock` and `CCEventBridge.AUTOPILOT_DONE`.

**Tests:**
- Unit, `AutopilotTest.approachDockGivesUpAfterWaitingThirtySecondsOffAClampThatWouldNotTakeIt`.
- GameTest (aero), `AeronauticsGameTests.aScriptsApproachDockGivesUpOnAClampThatStaysNotReady` (X 369_000): a ship flies to an unpowered clamp, waits, and after 30 seconds the bus and the listening computer are told `approachDock not_ready`. The `approachDock` rig now takes how long to watch (480 ticks as before; 800 here).

**Seen to fail** (`tools/fault.py`, cold): three faults, three caught: `ApproachDock.ended` never answering `not_ready` (the GameTest: "waiting from tick 18 off a clamp with no signal, the game bus was told []"; and the unit test), and the Helm never counting a waiting tick (the GameTest).

**In-game check still owed (client):** `approachDock()` from a real computer off an unpowered clamp, ending `not_ready` after 30 seconds.

## Known issues
- A vessel that hangs more than a block from its waiting spot for good (too little thrust to get there, pushed off by something) is never counted and waits without end, as before.
- No test covers the count returning to 0 when the clamp turns ready for a moment, or a renewal keeping the count; the unit test covers the end only.

## Two standing rules for player-facing text (2026-11-13)
- The owner's briefing of 2026-11-13 ("go with your suggestions") approved two rules, now in `HANDOFF.md`'s Tests bullet: text a player reads that states a rule gets a test of that rule in the same PR; and a PR that adds or changes such text is looked at in the test client (the `client-test` skill) before it merges.

## Debug: `core list` checks each row against the core really there (i111, 2026-11-12)
The `core list` part of idea i111. Under each row of a player's Backup Core list, listed or waiting, the command now says what is really at the row's place (`debug/CoreRows`): it matches the core there; the dimension is not on this server; the place is not loaded; no Backup Core is there; or the core differs, each difference named (another core's id, a row with no id, another owner or none, other charges, another name). It reads what is loaded and loads nothing. A core aboard an unloaded ship reads "not loaded".

- `command/ModCommands.listCores` prints the line under each row, as plain words like the other debug readouts (no lang key).
- Nothing in `core/` changed. Listed in `docs/debug-commands.md`.

**Tests:**
- Unit, `CoreRowsTest`: a match, the three places that cannot be read, each difference, a row with no id.
- GameTest, `BackupCoreGameTests.coreListSaysWhatIsReallyAtARowsPlace`: a placed core's row reads "matches the core there"; renamed through its saved tag, which tells no list, "DIFFERS" with the new name; given another owner the same way and removed, "NO Backup Core at that place" while the row stays.

**Seen to fail** (`tools/fault.py`, cold), 4 of 4 caught: a verdict that always matches; a core read as no core; no core read as a match (all three by the GameTest); the charges never compared (`CoreRowsTest`).

## Known issues
- The check never loads a chunk, so a row far away always reads "not loaded".

## A second core on the Titan's neck (i044, 2026-11-13)
- The owner's answer of 2026-11-12 (row `n1112z-titan-two-cores`, "As proposed"): the neck takes a second core, so the drive half has its own once it separates. Built as `docs/design/body.md`, "Two cores in a Titan", says; its line leaves `docs/approved-ideas.md`.
- `TITAN_NECK` has a core mount. `BodySplit` already moves modules by socket, and the drive half's core socket is the neck, so its core goes with it. `Bodies.preset(TITAN)` (the Titan shell, `/void_reclaimer body preset`, the showcase) puts a Mk IV on both.
- `BodyStats`: the cores' energy capacities and sunlight rates add up; the Dyson share is weighted by each core's sunlight, so two cores gain from the Sphere what each would alone; the core tier is the weakest core's; no core keeps the fallback store (100) and tier 0. For every body with one core nothing changes.
- `Links.split`: each half takes the share of the charge its store holds of both stores (was: the half's store over the whole's plus the half's, which counted the neck's core twice once it was in the whole).
- Saves: `BodyData` has a `format` field, always written (1). A body saved without it gets a Core Mk I on each empty core mount of a Titan neck (socket type `titan_neck`) once, as it loads: an old Titan's neck, or a separated drive half's, whose core socket is the neck. A mount that a gone mod's core still holds, kept as saved, is left for that core. No other section is filled (the T14's review): an empty core mount elsewhere, as on a datapack section with two, held nothing before cores added up, and a Mk I there would drop the body to tier 1. Network sync is unchanged. `Links.split` gives nothing, not NaN, when both stores are 0 (a datapack core). `docs/design/extension-points.md` says cores add up.
- The neck section is 1.6 lighter (3 to 1.4), a Core Mk IV's mass, so a whole Titan weighs what it did and keeps the owner's 12 s half turn (`TestScenesGameTests.theBuiltInBodiesTakeTheOwnersTimeToTurn` caught the extra core at 12.4 s).
- The Titan shell takes a Core Mk IV as an item beside its three sections (all four `link.shellPrices` settings): it unfolds with two cores. The fee already sits at the most a body holds, so the core goes in as an item, as the sections do.
- Tests: `BodyStatsTest.twoCoresAddUpAndTheWeakestSetsTheTier` and `twoCoresGainFromTheDysonSphereWhatEachWouldAlone`; GameTest `BodyGameTests.anOldTitanGetsACoreInItsNeckOnce` (old save: Mk I in the neck, written with the format; new save: an empty neck stays empty; a gone mod's core keeps its mount; two cores hold twice one; tier 1 after migration); `TitanSplitGameTests` checks the half's core and that each half keeps half a charge, and `aTitanWithAnEmptyNeckSeparatesOnTheFallbackStore` that a half with no core separates on the fallback store with each half keeping the same share; the migration test also checks that an empty core mount off a neck is not filled and that an old drive half gets its Mk I; `RemoteShellGameTests.theTitanShellTakesTheCoreSectionsAndAFeeABodyCanHold` checks the shell waits for the core.
- Seen in the test client (2026-11-13): a Titan preset's Body tab shows the neck's Core Mk IV mount beside its two tool mounts, no overlaps; the Remote Shell: Titan recipe shows its four items (Saucer, Neck, Bridge, Core Mk IV) in one row.

## Full CI green after the Titan's second core; two backlog lines were already done (2026-11-13)
- The full CI ran on `main` at d2f2219a (titan-neck-core, i044, which changed saved data, so it was due at once): green in 852 s on the Omen, every step `ok`. `HANDOFF.md`'s "last ran on" line names the run, and its counter is 1: the T14's i115 restart pair (fed4427c) landed after it, which makes the next full CI due at once; the T14 runs that one.
- The T14 found two "Build it" lines already done, and the Omen checked them: i109 (`Ships.inPlots`, `worldCentre` and `inWorld` are the helper; the Relay, the Tether Anchor and the Backup Core each have a test on a station) and i110 (the Relay, Monolith and Pylon re-note every second, the Backup Core relists itself once its owner is online, and the Spire re-notes in `onLoad`). Both lines leave `docs/approved-ideas.md`.

## Tests: a railgun restart pair for a crate that crashed beside a Catcher (i115, 2026-11-13)
Idea i115, "crate crashed beside a Catcher, Catcher then charged, reload". The pair is `RestartGameTests.aCrateThatCrashedBesideACatcherIsNotCaughtOnceItIsChargedBeforeRestart` and `...AfterRestart`, and it is in `build.yml`'s `restart:` list as `aCrateThatCrashedBesideACatcherIsNotCaughtOnceItIsCharged`. Tests only: no game code changed.

`aCrateThatCameDownIsNotCaughtAgain` already covers a crate that came down on an empty spot and a charged Catcher placed there afterwards. This one has the Catcher there when the crate arrives: it holds too little charge (`RailgunCatcherBlockEntity.take` refuses), so `RailgunFlights.arrive` crashes the crate above it, and only then is the Catcher charged. The level and its data are written, the JVM ends, and after the restart the flight is read back as on its way and arrives again. The Catcher, which came back charged, must not take the crate as well:
- Before: a Catcher with no charge is there; the crate comes down as one `CargoCrate` and the Catcher holds nothing; the Catcher is charged; everything is saved; `RestartTests.crash()`.
- After: the flight arrives again; there is still one crate (a load of 1) and the Catcher holds no diamonds, and it did come back charged (so it could have taken it).

**Seen to fail** (`tools/fault.py`, restart): two faults, two caught: the early return in `RailgunFlights.arrive` for a crate of the flight's id already there taken out (the After test: "the Catcher took it as well: 9 diamonds"), and the Catcher's charge check taken out of `take` (the Before test: it came down as 0 crates).

## Known issues
- The pair covers a Catcher that was short of charge. A Catcher that was full (`fits` false) takes the same path in `arrive`, and is not run separately.

## Helper drones never load a chunk to read a link (i117, 2026-11-13)
- The approved rule (i117): any block lookup a drone makes outside its own cell checks `isLoaded` first. The scans already did (`canFlyThrough`, `isRock`); two lookups did not:
  - taking and giving cargo read the link's inventory with `getCapability`, which reads the block and so loads, or generates, its chunk. Both now go through `HelperDrone.inventoryAt`, which is null for a chunk that is not loaded;
  - the dig particles read the rock whenever one was set, even after `isRock` had said it was gone or unloaded this tick. They now show only while `rockFound`.
- In practice a drone is next to the block when it does either, so the chunk is nearly always loaded: this closes the gap rather than fixing a seen bug.
- The rule, with the three tests that hold it, is in a new area file, `helper/CLAUDE.md`, and `CLAUDE.md`'s list of area files names it. `docs/design/plans.md` (the steering bullet) says a link's inventory is read the same way. Its line leaves `docs/approved-ideas.md`.
- Test: `HelperDroneGameTests.aDroneReadsNoInventoryInAChunkThatIsNotLoaded` (a chest in a loaded chunk is an inventory; a far chunk is none, and is still not loaded after looking).

## Test helpers that run a body pass only when the body says so (i015, 2026-11-13)
- The approved idea (i015): a helper that ran a test body and then passed the test (`.thenExecute(body).thenSucceed()`) passed as soon as the body returned. A body that waits for anything (a sequence, a delay) passed before its later checks ran, so it proved nothing; an early pump test passed under both of its faults that way.
- The two helpers that did it now hand the body a `done` that clears the test's blocks away and passes the test, and never pass it themselves:
  - `ClimateShieldGameTests.raised` (a pylon raised from the test pack's shape; three tests);
  - `MonolithGameTests.villageAt` (a raised Monolith with its village; six tests), through a small `VillageTest` interface, since a body now takes three arguments.
- A body that forgets `done` times out, so it fails instead of passing. Every body today checks everything before it returns, so each calls `done.run()` at its end, after any `finally` that puts the world back.
- The other helpers that run a body (`NaniteGameTests.inLoadedArea`, `LinkReachGameTests.farShell`, `LinkSignalGameTests.linked`) already leave passing to the body.
- The rule is in the `gametest` skill's list of traps. The i015 line leaves `docs/approved-ideas.md`.
- Fault check: a body whose last check waits two ticks and fails now fails the test (`aPylonTakesItsCellsThroughAnyStone`, `fault.py` exit 0).

## The item census counts what a Fabricator holds; "can't be read" is strict in rule 9 (i192, 2026-11-13)
- `ItemCensus.nearby` (and so `link census`) now also counts every Fabricator within range: what its queued jobs took (not what they make, as with the Replicator) and its output, with what it can't read by id behind `unread `: a job's unread paid items, a whole job that can't be read (its `paid` list), and the output's unread items. It goes over the chunks already loaded around the area with `getChunkNow`, so it never loads one. A Fabricator aboard a ship counts where the ship carries it, not where its plot is, through each ship's loaded plot chunks (`Ships.blocksOf`, as `DebugCharge.near` does); a plot block is never counted where it stands, so nothing counts twice (the T14's review).
- `FabricatorBlockEntity` gains `unreadJobs()` and `unreadOutput()`, copies of what it keeps as saved, for the census.
- `link census`'s second number now says "Nearby, lying or in a Fabricator" (lang and generated `en_us.json`), and `docs/debug-commands.md` says what is counted.
- `CLAUDE.md` extensibility rule 9 now states that "can't be read" is strict: an item with any component from a gone mod is kept whole as saved and never read without it (a default of the 2026-11-06 stretch, accepted; `docs/history/decisions-accepted.md`). Its line leaves `docs/approved-ideas.md`.
- Tests: `FabricatorGameTests.theItemCensusCountsWhatAFabricatorHolds` (queuing moves planks from body to job and the total stays; the job read back unreadable still counts its planks by id; two sticks and a gone mod's item in the output count; a census 640 blocks wide leaves a far chunk unloaded) and `theItemCensusCountsAFabricatorAboardAShip` (in a batch of its own: two sticks in the output of a Fabricator assembled onto a ship count beside the ship).
- Seen to fail (`tools/fault.py`, 3 of 3 caught): with Fabricators not counted, queuing showed `{minecraft:oak_planks=-2}`; with an unreadable job's `paid` skipped, the read-back job showed the same; with the unread output skipped, the output showed `{minecraft:stick=2}` alone.

## Docs: i129, i047 and i049 done, i112 waits (2026-11-13)
- **i129 is fixed** in the phone mod (`~/.claude/mods/phone`, outside this repo). `send` now returns its result as a plain string, so the call no longer fails after the message has gone out. Its two test assertions now read `result`. The mod's tests pass (11 of 11), and `claude plugin validate` passes with warnings. Struck from `docs/approved-ideas.md`. The PushNotification hook (about line 453) still returns an object. That is left alone: PushNotification is a built-in tool with its own result shape.
- **i047 was already built** on 2026-11-07, so its line goes: the Helm cap indicator (`PilotHudLayer`, "AT CAP"), turn speed on the assembly screen (`StatDelta.TurnLimits`), and rock out of `crash_proof` ("Rams shatter rock"). Its item 1, the "wire-order replay test helper", was never described anywhere and waits for you to say what it means (`docs/history/decisions-2026-11-07-to-12.md`).
- **i049 was already built:** 021bdfb7 ("CI: GameTests run once, with a thread dump on a hang") took the retry loops out of `build.yml`, as 11e6dbfc did for runData. Its line goes.
- **i112 is not built.** The T14's audit of the static per-player maps found no leak (see the line in `docs/approved-ideas.md`). The line stays, with the finding.

## An item given slot by slot keeps out of the tool hand and locked slots (i054, 2026-11-13)
- The approved idea (i054): NeoForge's `ItemHandlerHelper.giveItemToPlayer` fills the inventory slot by slot through `PlayerMainInvWrapper`, past `InventoryLockMixin` (which only covers `Inventory#add`), so it could fill the empty hand that holds a tool module, switching the tool off, and locked slots too. The idea said nothing of ours called it; two things did: scrapping an artifact gives its Void Alloy that way (`ArtifactUse`), and so does the debug artifact command.
- A new mixin, `PlayerInvLockMixin`, refuses an insert into a slot that `InventoryLock.keepsOut` names: a locked slot, or the empty selected hand while a tool is active and another open slot is empty. That is the choice `Inventory#add` makes, so the hand still takes an item when nothing else is free. It covers `giveItemToPlayer`, its preferred slot, and any addon that inserts through the player's item handler (`insertItem`). An addon that calls `setStackInSlot`, or asks `isItemValid` first, is not covered. `docs/design/extension-points.md` has a row for this.
- What no slot takes, `giveItemToPlayer` drops at the player, as it did when the inventory was full. A stack bigger than the open slots can hold drops its rest rather than filling the hand (the hand is passed over while another slot is empty, and it comes first); the player picks the rest up by `Inventory#add`, which may then use the hand.
- `docs/design/replicator-and-tools.md` (the tool-hand bullet) says so; `Salvage`'s comment no longer says `giveItemToPlayer` fills the hand. Its line leaves `docs/approved-ideas.md`.
- Test: `RelicSalvageGameTests.aGivenItemKeepsOutOfTheToolHandAndLockedSlots`. Asked for the hand, an item goes to the first open slot. With every open slot full, the hand takes it. With the hand full too, no locked slot takes it, not even one that already holds the same item, and it is dropped. The test waits for an entity-ticking area, because it looks up the dropped item. Fault-checked: with `keepsOut` narrowed to refuse only an empty locked slot, the test failed (the slot holding gold took a sixth).
- Reviewed by the T14 with the Opus reviewer (NeoForge 21.1.265 sources, every required dependency jar): no blockers. The two test fixes above, and the wording here, came from it. Its notes on behaviour, none of them bugs:
  - The "drops its rest" case only happens with a stack bigger than its maximum size, when the hand comes before the last free slot. Neither of our callers can hit it: `ArtifactUse` gives at most 3 Void Alloy, and the debug command gives 1 artifact.
  - With such an oversized stack, a simulated insert and a real one can disagree, because `keepsOut` reads the real inventory. The simulated one is never more optimistic, so nothing is lost, but it breaks the `IItemHandler` contract.
  - Through the whole capability (main, armor and offhand wrappers), a full unlocked area now sends an insert into the empty offhand or an armor slot, where before it went into locked slot 18. That is NeoForge's normal full-inventory behaviour, reached sooner. No required dependency uses the player capability.
  - Create's `ItemReturnInvWrapper` subclasses `PlayerMainInvWrapper` and calls `super`, so the toolbox equip path now respects locks. Its remainder goes back to the hotbar slot, so nothing is lost.
  - Cost: one `isLocked` per `insertItem`; the 36-slot loop runs only for the empty selected hand. No other mod's mixin names `PlayerMainInvWrapper`.

## Full CI green on 5bc06cf7 and on the T14's fed4427c (2026-11-13)
- The full CI ran on `main` at 5bc06cf7 (give-keeps-out, i054): green in 859 s on the Omen, all 37 steps `ok`, the 32 restart tests in two lanes in 569 s. `HANDOFF.md`'s "last ran on" line names it and sets the counter back to 0.
- The T14 ran the full CI on fed4427c (i115's railgun restart pair, which made it due at once): green in 1956 s, the 32 restart tests in one lane in 1250 s.

## CC: a `dock` program in every computer's ROM (i168, 2026-11-13)
- The approved idea (i168) was a sample Lua program that flies a ship into a clamp from `getApproach()`. `approachDock()` has since been built into the Helm, so the program uses it: `dock` gives the command, shows once a second how far out the vessel is, how fast it closes and what the clamp waits for (no redstone signal, its face taken, or lining up with the degrees), and says in words how it ended. Ctrl+T stops it with `clearAutopilot()`. An end that leaves this computer the Helm's script also says whether the Helm will hold the vessel or let it coast (`getOnScriptLoss()`).
- It renews the dead man's switch with `setDampener(true)`, never a second `approachDock()`: a renewal just after the command ended would start a new one. It renews only while `hasControl()`, so it never takes the Helm back from a pilot or another computer that just took it. The approach flies the dampener itself, so the renewal changes nothing.
- Files: `src/main/resources/data/computercraft/lua/rom/programs/dock.lua` and `help/dock.txt`. CC: Tweaked builds `/rom` from `data/computercraft/lua/rom` in every data pack (246 files of its own), so every computer has `dock` and `help dock`. Without CC: Tweaked the files are unused data.
- `docs/CC_PERIPHERALS.md` gains the `getApproach()` row it lacked, and a short section on `dock`. `docs/design/ships-and-stations.md` adds item J to the Helm's CC plan.
- Tests: `CCPeripheralGameTests.theDockProgramIsInEveryComputersRom` opens CC's own ROM mount (`ComputerCraftAPI.createResourceMount`) and finds `programs/dock.lua`, `help/dock.txt` and CC's `edit`. `DockProgramTest` (unit) reads the program: every `helm.` function it calls is a `@LuaFunction` in `HelmPeripheral`, it finds the Helm by `void_reclaimer:helm`, and its table of ends names every reason in `HelmAutopilotEndedEvent` and no other. The program's paths were run against a mock Helm in Lua 5.1, with `luac5.4 -p` for syntax: no Helm, no ship, docked, a pilot, no clamp, the command refused, not ready (lining up, and unpowered), Ctrl+T, an unknown end word, a pilot's end, the coast setting, and a lost hold on control.
- Results: the GameTest passed ("All 1 required tests passed"); `DockProgramTest` ran 4 tests, all green. Faults (`tools/fault.py`), each caught: `helm.clearAutopilot()` renamed to a function the Helm lacks (`everyHelmFunctionItCallsIsOne` failed), and the words for `docked` removed from the table of ends (`itHearsTheAutopilotsEndByItsRealNameAndReasons` failed). The ROM GameTest has no fault run: fault.py edits text in a file and cannot move one out of the ROM folder.

## tools/ship.sh refuses a model's name in a commit, the merge title or the body (i135, 2026-11-13)
- `tools/ship.sh` stops a branch when a commit on it, the merge title or the body names a model: a `Co-Authored-By:` line for Claude or Anthropic, or Claude followed by one of the four model family names. It prints the lines, each marked with its commit, `title:` or `body:`, and says how to take them out. A `Claude-Session:` line is fine. Nothing was merged or pushed when it stops. Main's last 400 commits carry no such line, so no branch is stopped that wasn't already against the rule.
- i135 asked that handoffs take the commit footer from `HANDOFF.md`, not from the harness's attribution reminder. The handoff mod (`~/.claude/mods/handoff`) is shared by every project and only asks the model to sum up the conversation, so it is left as it is. The guard catches the line whatever a handoff says.
- Tests: `tools/test_ship.sh` has a new case: a commit with a `Co-Authored-By:` line naming a made-up model stops the ship and shows the line, an amended commit with only `Claude-Session:` goes on, a body or a title naming a model stops it, and the clean branch lands. A body that only mentions the trailer in prose lands: the trailer must start a line. Faults, each caught: the refusal turned off (`if false`), the body left out of the scan, the title left out of the scan, and the pattern no longer anchored to the start of a line.

## `OnlineSystems.Kind` moves into the api as `api.body.SystemKind`; `API_VERSION` 3 (i189, 2026-11-13)
- `SystemOnlineEvent` named the game's `body.OnlineSystems.Kind`, so an addon built against the api jar alone could not call `kind()` on it. The enum moves into the api unchanged as `com.voidreclaimer.api.body.SystemKind` (`FRAME`, `SENSOR`, with its codec and stream codec): the same saved names (`frame`, `sensor`) and the same order on the wire, so saves and the sync read as before. The game's uses (`OnlineSystems`, `SystemsBoot`, `BootLayer`, the tests) name it there.
- `VoidReclaimerApi.API_VERSION` goes to 3, since an addon built against version 2 named the old type; it recompiles with that one name changed. `docs/design/extension-points.md` says so under "The api jar", drops `body.OnlineSystems` from the list `ApiReachesTest` keeps, and lists the fixed set under its new name. i189's line in `docs/approved-ideas.md` now leaves only `BodyStats`.
- Tests: `OnlineSystemsTest.aSystemKindKeepsItsSavedNameAndItsPlaceOnTheWire` (new) pins the names and the order; `ApiReachesTest` and `ApiVersionTest` check the docs against the code; the existing `SystemsLogGameTests` and `TestEventListeners.onSystemOnline` cover the event. All green: `SystemsLogGameTests` all 2 required tests passed; `OnlineSystemsTest` 10, `ApiReachesTest` 1, `ApiVersionTest` 1, `BootLogTest` 5, `SystemsReadoutTest` 3, no failures.
- Fault check (`tools/fault.py`): `SENSOR("sensor")` changed to `SENSOR("sensors")` in `SystemKind` was caught, failing `aSystemKindKeepsItsSavedNameAndItsPlaceOnTheWire` (and two older `OnlineSystemsTest` save tests).

## A probe whose payload can't be read waits, kept as saved (i118, probe half, 2026-11-13)
- `ProbeFlight` read its payload with a lenient `ItemStack.OPTIONAL_CODEC`, so an item from a mod that had gone (or a known item with a gone mod's component) read as empty: the flight counted as landed, held its chunk for a minute and ended, and the item was gone for good. The payload is now read as `Codec.either(ItemStack.OPTIONAL_CODEC, CompoundTag.CODEC)` under the same `payload` key: what can't be read is kept in the new `ProbeFlight.unread` as it was saved and written back unchanged, so saves made before and after read alike, and the item comes back when its mod does (extensibility rule 9).
- A flight that `waitsUnread()` is not `delivered()`. `ProbeFlights.step` lets it wait before anything else: it lands nothing, opens no further and takes no chunk ticket, so a probe can wait on a missing mod for as long as it takes and costs nothing loaded; once a minute it logs a warning naming its target. `debug probes` says "waiting: what it carries can't be read" and names the saved item id.
- The old seven-argument constructor stays for every caller. `docs/design/ships-and-stations.md` ("The Probe Launcher") and `docs/debug-commands.md` say so; i118's line in `docs/approved-ideas.md` now leaves only drone cargo.
- Test: `ProbeLauncherGameTests.aPayloadThatCannotBeReadWaitsKeptAsSaved` reads a flight whose payload is a gone mod's item, and one whose payload is a stick with a gone mod's component, checks each waits and writes its payload back as saved, then puts both in deep space, due, for 45 ticks: neither moves on nor loads its chunk. `tools/gametest.sh main ProbeLauncherGameTests`: all 20 required tests passed.
- Fault checks (`tools/fault.py`), each caught by the new test: the wait in `ProbeFlights.step` turned off (`if (false)`: "it moved on"); the getter writing nothing for an unread payload ("it was written back as null"); `delivered()` ignoring `unread` ("a gone mod's payload read as" delivered).
- Saved data: `ProbeFlight`'s codec (the level attachment `probe_flights`) changed, so the full CI is due; the T14 runs it after i019 and i186 land, on a head that includes this.

## A Helper Drone keeps a cargo it can't read, as saved (i118, drone half, 2026-11-13)
- `HelperDrone` read its `carried` stack with `ItemStack.parseOptional`, so an item from a mod that had gone (or a known item with a gone mod's component) read as empty and was lost at the next save. It is now kept as it was saved (`HelperDrone.unreadCargo`, written back under the same `carried` key), so saves before and after read alike, and it reads as an item again when its mod is back (extensibility rule 9).
- A drone with such a cargo counts as loaded (`loaded()` in place of `!carried.isEmpty()` for the ferry's and the miner's phases): a ferry takes nothing more from its source and waits at its destination, retrying, as it does when the destination is full; a miner drops what it digs beside the rock, as when it is full. Its status line says "Carrying N gone_mod:item", by the saved id, with the existing key.
- Taken back as an item (sneak-use, or knocked down), the stack rides on the item as the new data component `void_reclaimer:helper_cargo` (vanilla `CustomData`), and the drone carries it again when set down (`HelperDroneItem.release` calls the new `setCargo`). A readable cargo still drops as an item, as before.
- Docs: `docs/design/plans.md` (helper drones), `docs/design/extension-points.md` (the new component). i118 is done, so its line leaves `docs/approved-ideas.md`.
- Test: `HelperDroneGameTests.aCargoThatCannotBeReadIsKeptAsSaved` loads a ferry drone whose saved `carried` is a gone mod's item, checks it is kept and written back unchanged, that in 200 ticks the drone took none of the 20 stones at its source, that its item holds the stack, that the item set down by a player gives a drone carrying it, and that a stack that reads becomes an item again. `tools/gametest.sh main HelperDroneGameTests`: all 7 required tests passed.
- Faults caught (`tools/fault.py`, 3 of 3): the ferry's source taking stones beside an unread cargo ("it took 16 stones beside what it can't read"); `toItem` not setting `helper_cargo` ("its item holds null"); the save writing an empty tag in place of the unread one ("it was written back as {}").
- A saved-data change (the drone's `carried`), so the full CI is due after it lands.
- `docs/approved-ideas.md`: the i190 line goes too. Its hook was built before (`api.CarriedEntities`, 43574534): thruster flight and the server's checks stand down for a carried body, with Hypertubes' trip flag built in.

## The Replicator's jobs each have an id, so a cancel or a move names its own job (i186, 2026-11-13)
- `ReplicatorJob` gains `int id`, saved as "id" (left out when 0, `NO_ID`, so saves from before load as they are) and sent to the client. A new job's id is a random number no job in the queue holds (`ReplicatorLogic.freshId`, from `player.getRandom().nextInt()`): a counter would start again at 1 whenever the queue empties, so a stale click about a finished job could name a new one.
- A cancel or a move from the screen (`ReplicatorActionPayload`, a new `job` field) names the job's id as well as its place and recipe. The server acts on the job with that id wherever it is now, or does nothing when it is gone (`ReplicatorLogic.named`, `Replicator.cancel`/`move` with the id). The limit the review fix of 2026-11-06 left, that two jobs of one recipe side by side couldn't be told apart, is gone. A move whose job has moved up since (the job ahead finished) shifts its target by as many places, so the job lands where the player put it among the others. A job saved before ids is named by its place and recipe, as before; a click with an id never names one, and a click with no id never names a job that has one.
- The screen notes the job, not its recipe, for a drag and a keyboard move (`dragJob`, `movedJob`, `jobAt`).
- Review fixes (the T14's reviewer): a drag that spanned a sync was counted twice, since `from` was where the drag began and `to` was on the queue after the sync, and the server shifted the target again (grab C in [A,B,C,D,E], A finishes, drop below E: C landed before E; drop D on its own row: it jumped ahead). The screen now sends `from` as where the dragged job is in the queue it holds at the drop (`ReplicatorLogic.dragged`, pure, with the server's shift in `ReplicatorLogic.moveNamed`), sends nothing for a job dropped on its own row, gone or running, and shades and lifts the dragged job by its id. `named` now checks the recipe on the id path too, so a forged click with another job's id and its own recipe names nothing. A move's places are checked against the queue's size in `ReplicatorActionPayload.apply`, and the target's sum can't wrap round (`Math.clamp` on a long). `replicator unreadable` gives its job an id, and three GameTests skip a job ahead with the new `ReplicatorJob.withProgress`, which keeps its id and unread lists.
- The 300 ms pause after a cancel stays (`RecipeRows.CANCEL_GAP_MS`), though the idea said ids would make it unneeded: a double-click's second click, when the queue comes back between the two, lands on the job that moved up under the "x", which is a job of its own, and an id names it rightly. Only the pause tells it from a real second cancel.
- Docs: `docs/design/replicator-and-tools.md`, "Reorder". i186 leaves `docs/approved-ideas.md`.
- Tests: GameTest `ReplicatorGameTests.aCancelOrMoveNamesItsOwnJobWhereverTheQueueMovedIt` (replaces `aCancelOrMoveOnAQueueThatMovedOnDoesNothing`): distinct ids; a double-click's second click and a click with no recipe or no id do nothing; with two scaffolds side by side and the job ahead finished, a cancel sent before the queue moved up takes the scaffold the player clicked and not the other; a move sent before the queue moved up puts the job where the player put it; jobs saved without ids are named by place and recipe. `aGoneModsItemsWaitInTheReplicator` adds: a job's id survives a save and the trip to the client, and a job saved with no id reads as `NO_ID` (and no id is written for one). Unit tests in `ReplicatorLogicTest`: `everyQueuedJobHasItsOwnId`, `aFreshIdSkipsNoIdAndTakenIds`, `aClickNamesItsJobByIdWhereverItIsAndAnOldJobByPlaceAndRecipe` (now with an id whose recipe differs), and `aDragThatSpansASyncCountsTheQueueMovingOnce` (the reviewer's two cases, a gone or running job, a move landing after the queue moved on, a far target, and old jobs). All 18 Replicator GameTests and 28 unit tests pass after the review fixes. Faults (`tools/fault.py`), each caught: ids ignored in `named` (the unit test), the move's shift dropped (the GameTest), and `withId` left out of `queue` (the unit test: ids `[0, 0, 0]`); after the review: `dragged` sending where the drag began ("expected: <1> but was: <2>"), `named` without the recipe check ("expected: <-1> but was: <2>"), and the target's sum in plain int ("[2, 3, 4, 5]", wrapped round).
- Saved data and a payload change: the full CI runs after this merge (`tools/ci_due.py` doesn't see a codec-only change; said here so it runs anyway).

## Known issues
- A cancel in flight between a move's target and its source (both within one tick) shifts the move one place too far (the reviewer; rare).
- Two jobs saved with the same id (a corrupt or hand-edited save) are told apart only by order: `named` finds the first, so the second's "x" cancels the first. Renumbering duplicate and `NO_ID` jobs once on load would end it and retire the place-and-recipe path.
- The 300 ms pause is shorter than a 500 ms system double-click time, as before this change.

## Debug: `debug lookups` says who is answered with Sable's empty chunk (i019, 2026-11-13)
Idea i019, "a lookup trap". Sable's chunk lookup on the server (`ServerChunkCache.getChunk`) answers a look at a plot chunk that no plot holds with one shared `EmptyLevelChunk`, and the caller reads air from it: that is how a ship block entity's data once went to a chunk that was nowhere, and the one such bug found so far was found by luck. Vanilla never returns an `EmptyLevelChunk` on the server, so every empty answer is a plot lookup that missed. This names who asked.

- `mixin/ChunkLookupTrapMixin`: a `RETURN` inject on `getChunk(int, int, ChunkStatus, boolean)`. When `LookupTrap.armed()` and the answer is an `EmptyLevelChunk` (from the lookup's four-entry memory too), it calls `LookupTrap.caught`. Off, it reads one volatile flag.
- `debug/LookupTrap`: walks the stack (64 frames) and names the first frame that is not the lookup's own chain (`LookupTrap`, `ServerChunkCache`, `Level`, `BlockGetter`, `CollisionGetter`, `net.minecraft.world.level.chunk.`) and not the game's, as `Class.method:line`. A stack with only the game's frames names the first of those, marked "(the game alone)". A lookup the main thread runs again for another thread's caller (a `java.util.concurrent` frame) is left to that caller's own record. At most 64 callers are kept; the rest are counted. Each caller is one line: its kind, how often, and the first chunk.
- `MISSING`: no plot holds the chunk (a ship that is gone or not made yet: often harmless, always worth a name). `STALE`: a plot holds the chunk now but the lookup answered from memory anyway, so `LevelPlotMixin` did not empty the memory when it should have. It should never appear.
- Command `debug lookups` lists the callers (twelve lines in chat, all of them in the log), `on`, `off` and `clear` switch it. Listed in `docs/debug-commands.md`; `LookupTrap.Kind` is under "Fixed sets" in `docs/design/extension-points.md`.

Tests: `LookupTrapTest` (8 unit tests: caller choice, `kind`, the table); `LookupTrapGameTests.theCommandSwitchesTheTrapAndListsWhatItCaught`, which runs the real command (`on`, a list with one caller, `off`, `clear`) and reads its lines; and `LookupTrapGameTests.aLookupOfAPlotChunkNobodyHoldsNamesItsCaller`, which looks up a plot chunk no plot holds, off (nothing recorded), then on, twice from one method (one hit, `LookupTrapGameTests.look`, `MISSING`, count 2, the right chunk). No test makes `STALE` come out of a real lookup: that needs `LevelPlotMixin` disabled, so only `kind` is tested.

**Seen to fail** (`tools/fault.py`, eight faults, eight caught): the `EmptyLevelChunk` check inverted in the mixin (the GameTest: "recorded as []"); the `armed()` check taken out (the GameTest: "a trap that is off recorded [Hit[caller=...LookupTrapGameTests.look:45 ...]"); the chain skip taken out of `caller` (the GameTest, "the caller was named ...LookupTrap.caught:133", and five unit tests); `kind` always `MISSING` (the stale unit test); the "game alone" fallback returning null (its unit test); in the command, `on` that does not arm ("on said [Lookup trap off: ...]") and a plural that is always "s" ("1 callers").

## Known issues
- Only `getChunk` is trapped. `getChunkNow` returns the plot chunk or null (it never answers with the empty chunk), and `getChunkFuture` is not trapped.
- A lookup the main thread runs again as a task for another thread's caller is not recorded at that point (no caller to name); it is recorded when it returns to that caller.
- The plot-chunk scan in the GameTest starts at the far end of Sable's plot region (the last 64 plots), where ships are made last; a world where all of those held plots would fail the test with "no plot chunk without a plot".
- `tools/ci_due.py` names `LevelChunk` and `ChunkAccess` in this change as "chunk handling". The trap only reads the answer of the lookup and changes nothing, so this is a word match and not a change to chunk handling, but `tools/ship.sh` will say "Full CI: due now" for it; the GameTest and restart runs do go through the injected method.

## A Replicator job whose results are a gone mod's waits behind the others (i146, 2026-11-13)
- A job whose results are all a gone mod's, kept as saved (`ReplicatorJob.waitsForMod()`: no readable result, at least one unread one), no longer gives back what it took when it reaches the front. `ReplicatorLogic.tick` moves it behind every job that can be made (`ReplicatorLogic.waitBehind`, a stable split: each group keeps its order) and spends no work on that tick; the job keeps its dust, items and id, and finishes once its mod is back and the save reads its result again. When every job waits, nothing moves, so the queue doesn't churn each tick. A cancel still gives back what it took.
- A job that makes nothing at all (no result, readable or not) can never finish, so it is still given back at the front with its chat line (`Replicator.onPlayerTick`), as before.
- The queue's mark reads "Unreadable: waits for its mod" (was "Unreadable: given back"). The client is sent no unread results, so it can't tell the two kinds apart; the rare job that makes nothing at all shows the same words and is given back.
- `replicator unreadable <player>` now queues a job with one gone result (`UnreadReadout.unreadableItem(false)`), which waits behind the others until a cancel takes it away (`docs/debug-commands.md`).
- Docs: `docs/design/replicator-and-tools.md`, the queue paragraph and "Saved jobs". i146 leaves `docs/approved-ideas.md`.
- Tests: GameTest `ReplicatorGameTests.aJobFromAGoneModWaitsBehindTheOthers` (43_000.5, 80, 600.5): the gone job goes behind after one tick, the job behind it is made, the gone job stays with its unread result and what it took, and a cancel gives back 3 iron and 4 metallic dust. `anUnreadableJobGivesBackWhatItTook` (a job that makes nothing at all) still passes. Unit test `ReplicatorLogicTest.aJobWhoseResultsAreFromAGoneModWaitsBehindTheOthers`: the order after a tick, no work spent, two waiting jobs keep their order, all waiting or already behind moves nothing. 29 unit tests and 19 Replicator GameTests pass. Faults (`tools/fault.py`), each caught: `waitsForMod` returning false ("a gone mod's results: it waits"), `waitBehind` returning the queue unchanged ("expected: <[2, 3, 1]> but was: <[1, 2, 3]>"), and the tick's branch removed (the GameTest: "the waiting job didn't go behind").
- Saved data: no format change; what changes is how a saved queue with a gone mod's job behaves. It counts as one code merge since the full CI on 809c8262.

## Near a ghost, a click on a lever, a door or a Helm's top uses it again (i016, 2026-11-13)
- With the Nanite Swarm out and a ghost in reach, a right-click on a block went to the Swarm and printed unless the block had a block entity or a menu, so a lever, a door, a button, a trapdoor or the top of a Helm couldn't be used (the known issue of 2026-11-02 in `docs/history/progress-2026-11-01-to-06.md`). `GhostPrint.usedByHand(level, pos, state, ghost)` now decides: a block entity is used, a block in one of the ghost's own cells prints (a Monolith stone already printed has a use of its own, reaching its Monolith, so without this a held right-click on the rising structure would open the Monolith), and otherwise a block whose class has a use of its own is used. The client's `ClientNaniteController.printing` asks it, and still uses a block with a menu.
- "A use of its own": the block's class, or one between it and `Block`, declares `useWithoutItem` or `useItemOn`, found by parameter and return types (not by name, so it reads the same under any mappings) and remembered per class (`ClassValue`). An inherited use counts (a copper door's is `DoorBlock`'s).
- Docs: `docs/design/earth.md`, "Print mode". i016 leaves `docs/approved-ideas.md`; so does i056 (`ModuleStats` one field off the codec's limit), which `aabf5756` already solved by giving the utility specs a group of their own.
- Tests: GameTest `GhostPrintGameTests.aBlockThatDoesSomethingIsUsedNotPrinted` (no block placed; an unplaced Monolith's place and shape only): a lever, oak and copper doors, a button, a trapdoor, a crafting table, a chest, a Helm's top, the Data Monolith and a Monolith stone away from the ghost are used; stone, glass, planks and stairs print; in a ghost's cell a Monolith stone and a lever print and a chest is used; with no ghost a lever is used. All 7 GhostPrint GameTests pass. Faults (`tools/fault.py`), each caught: no block has a use ("Block{minecraft:lever} does something but would be printed over"), the ghost's cells not excepted ("a printed stone in the ghost would be used"), and only the block's own class read ("Block{minecraft:copper_door} does something but would be printed over").
- Not checked in the client: the change there is one call in `printing()`. In-game check: `scene` a Monolith ghost (or place a Data Monolith on healed ground), stand within 16 blocks with the Swarm out and an empty hand, place a lever and a door near it: a right-click flips the lever and opens the door; a right-click on stone or on a printed stone prints; sneak + right-click still builds by aim.

## Known issues
- A block that only answers some items (a cauldron, a flower pot, a Create block with no block entity) counts as used, so near a ghost an empty-handed click on it does nothing rather than print. Looking at the air or at another block prints, as before.

## A repeatable singleplayer crash test for the link (i029, 2026-11-13)
- `tools/client-test/crash_link.sh [body]` does what was done by hand when the link's `level.dat` write was fixed: in a new world `vrcrash` (made each run by `fresh_world.py` from vrtest's settings, creative) it spawns a shell (`mech` by default), saves the game with the player still home, links to the shell with `link force`, kills the game with `kill -9`, starts it again and checks with `link status` that the player wakes in the same shell. It prints both status lines and PASS or FAIL, exits 0, 1, or 2 when a step failed before the crash could be judged, and stops the game. Run it inside `tools/heavy.sh`; a run takes about 70 s.
- The save before the link matters: `fresh_world.py` takes the player out of `level.dat`, and with no player there singleplayer reads the player file, which the link's `saveAll` writes anyway, so the test would pass with the fix taken out. `save-all` is a dedicated server's command (in singleplayer it is "Unknown or incomplete command"), so the script presses Escape: the integrated server saves everything as the game pauses ("Saving and pausing game..." in the log, which the script waits for), then Escape closes the menu. A client still busy with the new shell once took 8 s to pause, so the script lets it settle for 2 s, waits up to 20 s for the save, and presses Escape a second time only if the first never paused; a game that never saves ends the run with exit 2, never a pass.
- New `quick.sh crash`: kills the game at once and returns once it and Gradle's `runClient` have gone, so the next `start` doesn't read the killed run's "BUILD FAILED".
- `quick.sh`'s help (any unknown command) printed lines 2 to 25 of the script, which cut off `hud` and `stop`; it now prints the whole header.
- Docs: `docs/debug-commands.md` (the `crash` row and a paragraph on `crash_link.sh`); i029 leaves `docs/approved-ideas.md`.
- Checked: a run passes (the player woke in the same shell after `kill -9`). With the `level.dat` write in `Links.saveNow` taken out (`if (false && host != null)`), it fails: "linked to 1f8aba5e-… before the crash; after it: In the main body". `DebugCommandsListedTest` passes. Tools only: no game code changed.

## Touching electric thrusters pass charge on, as ship lights do (i099, 2026-11-13)
- An RCS jet or an Ion Thruster needed a cable of its own: nothing passed Forge Energy from block to block but the ship lights. Now `ElectricThrusterBlockEntity.serverTick` has each electric thruster hand half of what it holds above a touching electric thruster (Ion or RCS, either way) on to it, every 10 ticks at an offset by its position, by the lights' own rule (`LightPower.share`: half the difference, never more than the other has room for, so charge only runs downhill). One cable to a cluster of jets now feeds them all; a gap breaks it. Nothing is saved that wasn't: each thruster keeps its own `energy`.
- Docs: `docs/design/ships-and-stations.md`, the RCS block's "Done" entry. i099 leaves `docs/approved-ideas.md`, and so does i006 (the three ship-block calls of 2026-11-04), which were all built long ago: lights share Forge Energy, redstone holds a light off, the plates are named "Plate".
- Tests: GameTest `ThrusterGameTests.touchingThrustersShareTheirCharge` (an RCS jet with a full buffer, a jet beside it, an Ion Thruster beyond that, and a jet past a gap, none firing, ticked by the level for 41 ticks): the second jet and the Ion Thruster get charge, the one past the gap none, and the three hold what the first had. Seen to fail (`tools/fault.py`, 3 of 3 caught): with no `share` call the second jet got nothing (`[2000, 0, 0, 0]`); sharing only RCS to RCS, the Ion Thruster got nothing (`[1000, 1000, 0, 0]`); with the giver keeping what it gave, charge was made (`[2000, 1875, 1375, 0]`).
- Not checked in the client: no picture changed. In-game check: on a ship, put four RCS jets in a cluster with a cable (or a Create Crafts & Additions connector) on one; the goggles on the others show their charge filling within a few seconds, and they fire from a Helm.

## The full CI on 809c8262: green (2026-11-13)
- The T14 ran `tools/ci-local.sh` on 809c8262 (i186's per-job ids, with i019's lookup trap and i118's probe and drone halves before it): all 37 steps green in 1938 s, finished 09:45 CST (build 34 s, tools 5 s, GameTests 470 s, datagen 14 s, Aeronautics 171 s, the aero restarts, then the 32 restart tests in one lane, 1244 s). `HANDOFF.md`'s full CI line names it, and "Code merges since" counts the game-code merges after it: i146, i016 and i099, so 3 (i029's crash test and the T14's ci-due-codec are tools only).

## No Uplink link from aboard a ship (i046, 2026-11-13)
- A body standing on a moving ship could link through its own Uplink Module and be left behind: the mirror stays where the body stood while the ship flies on. Only a passenger was refused, and silently. Now `BodyUplink.free` refuses whenever the body is aboard (`BodyUplink.aboard`: a passenger, held to a ship's deck by its pull or Mag Boots, or carried by Sable as it stands on one), and says why on the action bar: "Not aboard a vessel: the body would be left behind". A hold among the world's own blocks (`Holds.WORLD`) doesn't move, so it doesn't count. The picker key and a link from the picker both go through `free`.
- Docs: `docs/design/plans.md`, the Uplink module's "done" text. i046 leaves `docs/approved-ideas.md`. Lang: `message.void_reclaimer.uplink.aboard`.
- Tests: GameTest `UplinkModuleGameTests.aBodyAboardAShipCantLeaveThroughItsUplink` (a Ship body with an Uplink held to an assembled deck is aboard and its link is refused; released and held among the world's blocks, it is not aboard and links). Seen to fail (`tools/fault.py`, 2 of 2 caught): without the `aboard` check in `free`, "it left a body held to a ship's deck"; counting a hold among the world's blocks as aboard, "held among the world's own blocks, the body counted as aboard".
- Not checked in the client: the message is one action-bar line. In-game check: stand on a ship's deck in a Ship body with an Uplink Module, press the Uplink key: the action bar says the line and no picker opens; step off onto a station's blocks and it opens.

## A dim "ORBIT" line on the HUD while the orbit camera is on (i163, 2026-11-13)
- The orbit camera (O, a toggle) said ON or OFF on the action bar only as it switched, so a player who forgot it was on saw the mouse swing the camera and not turn the body, with nothing on screen to say why. Now `client/hud/OrbitHudLine` puts a dim "ORBIT: O to stop" (the bound key; just "ORBIT" where the room is short, `hud.void_reclaimer.orbit` and `.short`) at the top of the stack right of the hotbar while it is on (`OrbitCamera.isOn`). At the top, so the lines under it keep their places as it comes and goes. Free Look (held) shows nothing: letting go ends it.
- Docs: `docs/design/ui.md`, the orbit camera's key text and a "Orbit camera on" entry after "Gravity felt". i163 leaves `docs/approved-ideas.md`.
- Tests: none new; it is one client line with no logic of its own (`OrbitCamera.isOn` reads the toggle). Seen in the headless client (third person, the arena): the line shows right of the hotbar as the camera turns on and goes as it turns off, and `quick.sh hud` at the eight GUI sizes shows the whole line at six and just "ORBIT" at the two narrowest (GUI 427 and 320 wide), never over the hotbar. The test run's old `options.txt` still binds orbit to the middle button, so it read "ORBIT: Middle Button to stop": the key's name comes from the binding.

## Tools: `ci_due.py` counts a codec field as saved data (2026-11-13)
`tools/ci_due.py` decides whether a merge makes the full CI due by words on the changed lines: NBT words for saved data, ticket and chunk words for chunk handling. A change to a saved record that goes only through its codec has none of the NBT words, so it said "not due" twice in one day: i186 (a job's `id` added with `optionalFieldOf`) and i118's halves, and the person who ships had to remember it. Now `fieldOf` and `optionalFieldOf` on a changed line of game code count as saved data and name the file and the word ("this merge may touch saved data (ReplicatorJob.java: optionalFieldOf)").

- Measured before the change on the last 100 landings on `main`: the old words fired on 9; `optionalFieldOf` alone would have added 3 (the job id, `HintData`'s saved hint times, `OnlineSystems`' saved times), `fieldOf` as well a fourth (`api-system-kind`, which changed `OnlineSystems`' codec). All four are real save changes. Words such as `Codec.INT` or `ModAttachments.X` would have fired on 9 more, mostly screens and tones, so they are not in. A GameTest's own codec field does not count, as before (`gametest/` and its pack are left out).
- Tests (`python3 tools/test_ci_due.py`, 11 tests): `test_a_codec_field_is_saved_data` (both words, the counter still moves) and `test_a_codec_field_in_a_gametest_is_not_saved_data`.

**Seen to fail:** with the two words taken out of `SAVED`, `test_a_codec_field_is_saved_data` fails; put back, 11 of 11 pass.

Rode along: `tools/test_ship.sh` now unsets `GIT_AUTHOR_*`, `GIT_COMMITTER_*` and `CLAUDE_SESSION_URL`, as it already did `SHIP_FOLD`. A shipper that exports the owner's author (the T14's wrapper does) made the test's "another author" commit the owner's, so `tools/verify.sh` failed with "a branch with another author went on" whenever `tools/` changed. Seen to fail: with those variables set and the line taken out, the test fails with exactly that; with it in, `ok ship.sh`.

## Known issues
- A datapack content codec (a recipe or registry element codec that gains a field) also matches, though it is not saved data: the line is "may touch", a person decides, and the cost of a wrong "due" is one CI run that the owner's rule (2026-11-12) wanted after a save change anyway.

## Milestone toasts wait while a screen is open (i175, 2026-11-13)
- A milestone toast draws at the top right for its ten seconds, so one reached with a block screen open covered its right side: the Probe Launcher's Blind and Map buttons, the Fabricator's queue, the Codex Journal's text column (after `showcase kit` they kept coming for over half a minute). Now `client/input/ClientReplicatorController` hands each milestone toast to `client/screen/ToastWait`, which holds it while any screen but the chat is open and shows the held ones as it closes, in the order reached; the client tick lets them out. Leaving the world forgets them (`ClientResets`, "waiting toasts"). The batching of three or more into one toast is unchanged, and so is a toast going once the Replicator opens after it showed.
- Docs: `docs/design/ui.md`, the toasts paragraph. i175 leaves `docs/approved-ideas.md`.
- Tests: unit test `ToastWaitTest` (shown at once with no screen; held under one and shown in order, once, as it closes; a toast after the close comes after the held ones; leaving forgets them). Seen to fail (`tools/fault.py`, 2 of 2 caught): releasing under an open screen ("a toast showed over an open screen"), and keeping what was released ("a toast showed twice"). In the headless client: with the creative inventory open, `milestone grant @s void_reclaimer:relic_log_the_rain` showed no toast; on closing it, "Log: The Rain" came.

## `showcase what`, and the blocks hall named the right way round (i090, 2026-11-13)
- `/void_reclaimer showcase what` names the block the player looks at (within 32 blocks) in a gallery of the blocks hall, the fluids or the items archive, and lights its name yellow (`Tour.WHAT_LIT`) on the Holo Projector behind it; the other lines of that gallery's projectors go back to plain, so only the last block asked about stands out. `Exhibit.what(site, at)` (empty by default) is the hook; `Pedestals.what` finds the piece by its blocks or its plate and lights its line, a long name wrapped over two lines lit whole. `Tour.what(player, siteOf)` casts the ray, finds the exhibit whose room holds the block and says why when nothing is named (no block in reach, no exhibit there, an exhibit that names nothing there).
- **A bug found on the way:** every gallery's projectors said "Left to right:" but named their pieces right to left. A visitor stands at the front (north) looking south, so their left is east, and `Pedestals.place` put the first piece of a row at its west end. The rows now run east to west; nothing else about the layout changed. Every block hall gallery, the fluids and the items archive are laid out mirrored on their next build.
- Docs: `docs/debug-commands.md`, `docs/showcase/README.md`, `docs/showcase/blocks.md`. i090 leaves `docs/approved-ideas.md`; the i100 line there now says why it is not built.
- Tests: GameTest `ShowcaseBuilderGameTests.showcaseWhatNamesTheBlockLookedAt` builds the ores gallery through the real queue at (400 000, 600, 60 000), checks the first group is named east first, looks at its second ore (named, only its line lit), then at an ore of the next group (the first plain again, the new one lit), then at the sky (nothing named). With every exhibit's GameTest, 65 of 65 pass. Seen to fail (`tools/fault.py`, 3 of 3 caught): the old west-first rows ("a group is named from the visitor's left"), no colour on the lit line ("only its line is lit"), and not putting the other groups back ("the first is plain again").
- Not checked in the client: the yellow on a projector is the projectors' own line colour, already drawn for scripts.

## Debug: `debug screen NAME [pos]`, the working twin of `/vrphoto screen` (i072, 2026-11-13)
`/vrphoto screen` opens a picture of one of our screens on made-up numbers, built on the client with a container id the server never hands out, so none of its buttons or slots do anything. `debug screen` (`debug/DebugMenus`) is the server's version, the owner's choice of 2026-11-12: it places the real block (in air only: three blocks along the player's gaze, or at `<pos>`), fills it with made-up contents and opens its real menu, so every button, slot and order works as it does for a player. The block stays until it is broken. First slice, the blocks whose menu reads only its own block entity:

- `fabricator`: a queue as long as the config gives (to the nine cells the screen draws), the front job 60% done, five stacks in the output, an iron pickaxe laid out on the Grid and a full Forge Energy buffer, so its jobs really run. The jobs go in as a save would hand them over (the block entity has no way in for a job from outside its package, and a save is how every job arrives after a restart).
- `gravity_generator` (a box field at the largest size, push strength full) and `gravity_sphere` (a sphere pulling to itself), and `artificial_mass` (65%): left with no energy, so a field never moves the tester out of the menu's reach; `debug charge` switches them on.
- With no name it lists them; a taken place places nothing and says so (it never builds over a block); an unknown name lists the names.

Test: `DebugMenusGameTests.debugScreenPlacesTheRealBlockAndOpensItsRealMenu` (batch `debug_screen`): every name opens a menu with an id from 1 to 100 that is still valid on its own block, at the place given; the Fabricator holds the made-up queue, output, Grid and energy, and a shift-click on its screen's output slot empties the real output into the player's inventory; the gravity blocks have no energy; a taken place keeps its stone; an unknown name opens nothing. Docs: `docs/debug-commands.md` (a `debug screen` row, and the `/vrphoto screen` row points at it), `docs/approved-ideas.md` (the i072 line says what is built and what is left).

**Seen to fail** (`tools/fault.py`, 7 of 7 caught): building over a taken place, not opening the menu, no energy for the Fabricator, an empty queue, an empty output, no fill at all, and energy in a gravity block.

Left of i072 (not built): the screens that read a station, a seat or a shell (Station Core, Anchor, Monolith, Shell Picker) and the Probe Launcher, which need that scene built first; the Backup Core's screen has no menu at all.

## i036: a Holo Projector's readout pinned to one block (2026-11-13)
- A projector can be pinned to one block by its offset: CC `pin(x, y, z)`, `unpin()`, `getPin()`, and `/void_reclaimer holo <pos> pin <dx> <dy> <dz>` / `unpin`. Another block within `holo.sourceRange` (8); the projector itself or a block further off is refused (`false, "out_of_reach"`).
- Pinned, the machine kinds (`helm`, `thruster`, `siphon`, `electrolyzer`, `spinner`, `launch_complex`, `spire`, `backup_core`) read that block only and show nothing while it is not one they read, never the nearest instead; `device` reads the pinned block, any side, in place of the projector's neighbours. `clock`, `dyson`, `cloud`, `player` and an addon's kinds read as before.
- The offset is saved with the projector (`pin`, an int array of three; an old save has none) and sent with it, kept through every change of readout until `unpin()`, so it holds on a ship. A pin left past a lowered range reads nothing.
- Goggles and Jade: "Reads the block at x, y, z from it" under the readout's name.
- Code: `HoloProjectorBlockEntity.pinTo`, `unpin`, `pin`, `pinnable`, `readoutLines`; `ReadoutKinds.lines(kind, level, pos, pinned)` sets the pin only while one readout composes, so the `HoloReadout` API is unchanged; `HoloModes.READOUT` asks our own projector for its pinned lines; `HoloGoggles.lines` takes the pin; `compat/cc/HoloPeripheral`; `command/HoloCommand`.
- Tests: `HoloGameTests.aPinnedReadoutReadsOnlyItsBlockAndKeepsThePin` (refusals, the pinned core read at once, save and load, nothing once its block is gone, the pin kept through a change to `device`, which reads the pinned block, then back to the nearest), `HoloGogglesTest.aPinnedReadoutSaysWhichBlockItReads`.
- Docs: `docs/CC_PERIPHERALS.md`, `docs/debug-commands.md`, `docs/design/plans.md` (Readouts), `docs/design/extension-points.md` (`holo_readout`). `docs/approved-ideas.md`: i036 keeps only the globes' art; the stale i161 line goes, since one label placer for every marker layer was built on 2026-11-11 (1b11437e, `HudKeepOut.label`).
- Saves: a new optional field on the projector, so the full CI is due after this lands.

## Full CI green on 4a787913 (2026-11-13)
- `tools/ci-local.sh` on 4a787913 (i036's merge: the Holo Projector's saved `pin`, and `ReadoutKinds` reading a pinned block through its chunk) was green in 855 s on the Omen (restart tests in two lanes). It covers the T14's 6af5de31 (i072 slice 1) too. The T14's 18dea863 (i072 slice 2) landed after it, so `HANDOFF.md`'s counter reads 1.

## Debug: `debug screen` opens the Probe Launcher, the Station Core and the Station Anchor too (i072, 2026-11-13)
The second slice of `debug screen NAME [pos]` (`debug/DebugMenus`, the first landed as 6af5de31): three more blocks whose menu reads only its own block entity, each placed for real and opened as the server's menu, so every slot and button works.

- `probe`: a Relay in the payload slot, a casing, all twelve coils, a full buffer and its aim 3,000 blocks east and 2,000 south of the block. No shaft turns it, so its status line says no rotation until a Create shaft does (the real launcher's own rule; the picture of `/vrphoto screen` made its numbers up instead).
- `station_core` and `station_anchor`: a name as long as a station's goes, a dozen stacks (ten for the Anchor) in the chest and a gold ingot in slot 100, which a station of one block keeps closed, so the screen has to page to what a closed slot still holds. The Anchor's buffer is full. These are real stations: each registers as one while its block stands, so break the block when done.
- Left of i072: the Monolith (a village round it) and the Shell Picker (a seat with shells), which need that scene built, and the Backup Core, whose screen has no menu. Those stay pictures of `/vrphoto screen`.

Test: `DebugMenusGameTests.debugScreenPlacesTheRealBlockAndOpensItsRealMenu` now loops over all seven names and checks the launcher's coils, payload, casing, buffer and aim, the Core's name, first stack and far slot, and the Anchor's chest, far slot and buffer. Docs: the `debug screen` row of `docs/debug-commands.md` and the i072 line of `docs/approved-ideas.md`.

**Seen to fail** (`tools/fault.py`, 7 of 7 caught): no coils, no aim, no payload, no gold in the Core, no name for the Core, no energy in the Anchor and no gold in the Anchor's chest.

## Tools: `tools/client-test/helm_controls.sh`, the "Helm controls" client check (i120, 2026-11-13)
A script for the test client that does what the idea asked, in one command: builds `scene ship`, gives a stick, sits the player at the Helm (`debug sit`), presses Q for a second and E for a second, and prints one `ok` or `FAIL` line each for the scene, the seat, Q asking the Helm to roll one way and E the other (the "Wanted turn" roll in `debug helm`, read straight after each key), the stick still in the inventory (Q is vanilla's drop key) and no item dropped. It exits 1 if any failed and leaves `build/client-shots/helm-controls.png`. It runs beside a started client (`quick.sh start`), not through `quick.sh`; a row in `docs/debug-commands.md` says so.

**Seen to fail:** with Q swapped for W the Q line fails (the trace still held the roll from before); with two sticks given the inventory line fails. With the real keys all six lines are `ok`, on a client started from `origin/main` at 18dea863.

## i036: the pinned readout seen in the game (2026-11-13)
- Checked in the headless client at 16a5cefa: a Holo Projector at 0, 100, 3 showing `backup_core`, with Backup Cores at 3, 0, 0 and -2, 0, 0 from it. `holo 0 100 3 pin 3 0 0` showed the core's lines, and both the goggles and Jade said "Reads the block at 3, 0, 0 from it"; `pin 0 0 0` was refused in red with "Pin a block other than the projector, within the readout range.". With the pinned core broken the hologram went blank and did not move to the core at -2; after `unpin` it read that core and the goggles line went away.

## i036: a known limit of the readout pin (2026-11-13)
- Found reading the merged diff again: a Create contraption that turns a pinned Holo Projector and its block keeps the pin's offset unturned, so after a quarter turn the readout reads another block (or nothing). A Sable vessel is not affected: its plot turns as a whole. Written into `docs/design/plans.md` beside the pin; not fixed.

## i036: a contraption that turns a pinned Holo Projector turns its pin (2026-11-13)
- The projector implements Create's `TransformableBlockEntity`: when a contraption turns or mirrors it, the pin's offset becomes where the contraption puts the pinned block, seen from where it puts the projector (`applyWithoutOffset(pin) - applyWithoutOffset(0)`), so the readout keeps its block. Fixes the known limit written in 6fb949ea; `docs/design/plans.md` says so now.
- GameTest `aContraptionThatTurnsAPinnedProjectorTurnsItsPin` (X 132,500): each of the four turns about the up axis gives the offset vanilla's `BlockPos.rotate` gives; an unpinned projector stays unpinned.

## Tools: `helm_controls.sh` reads the Helm's trace while the key is held (i120 fix, 2026-11-13)
The script that landed as 6658a719 read `debug helm` straight after each key came up, and its sign check held only where the ship keeps spinning: on a ship whose RCS lock is on, the lock is already braking the spin the other way, so "Wanted turn now" says the opposite (the Omen's run: roll 1.00 with a spin of -76 after Q) and both roll checks failed. The T14's own test world has the lock off (the HUD says "RCS lock OFF"), which hid it, and which also explains the T14's earlier "keeps spinning" finding (the idea in this file's earlier note is corrected in "Ideas for the owner": not a bug).

Now each key is held for 3 s in the background and the trace is read in the middle of it, so what is read is what the key asks for (-1.00 for Q, +1.00 for E), lock on or off. All six lines are `ok` on the T14's lock-off world; the Omen's lock-on world was the one that failed before.

**Seen to fail:** the old script on a lock-on ship (the Omen's run, read from it); the fixed one with Q swapped for W fails its Q line, as the first version did.

## i036: a real Create bearing turns a pinned projector's pin (2026-11-13)
- GameTest `aBearingThatStopsAQuarterTurnOnTurnsThePin` (X 133,500) goes Create's own way rather than calling `transform` alone: a `BearingContraption` takes a pinned projector up with its saved data (`assemble`, `removeBlocksFromWorld`), and `addBlocksToWorld` puts it back a quarter turn on, as a bearing does when it stops. The pin comes back turned, as `BlockPos.rotate` turns it. It sets up the contraption's storage itself (`getStorage().initialize()`), which Create 6 does when the contraption's entity is made; without it, disassembly fails with "MountedStorageManager is uninitialized".
- `tools/fault.py` caught it: with the turn left out of `HoloProjectorBlockEntity.transform`, the bearing put the pin back at 3, 1, -2.
- Create 6.0.10's `Contraption.addBlocksToWorld` loads a block entity's data and then calls `StructureTransform.apply(BlockEntity)`, which calls `TransformableBlockEntity.transform`; checked in the jar, so the turned pin is the one kept.

## Tools: `helm_controls.sh` accepts the spin as well as the asked-for turn (i120, second fix, 2026-11-13)
Read while a key is held, the Helm's trace says two different things by the ship's RCS lock. With the lock off (the T14's test world) "Wanted turn now" is roll -1.00 or 1.00 for as long as the key is held. With the lock on (the Omen's world) the spin reaches its cap of 90 degrees a second about 0.6 s into the hold, and from then on the lock asks for nothing more, so "Wanted turn" reads 0.00 while the key is still held and "Real spin now" carries the roll (-90.0 for Q, +90.0 for E). The Omen measured it by hand and found the first fix (6658a719 read after the key; 7e2caa72 read during it) failing both roll lines there. Now either line passes: `Wanted turn now.*roll -1.00` or `Real spin now.*roll -[1-9]` for Q, and the mirror for E (the trace prints one line each, and `grep -E` matches any).

**Seen to fail:** with Q swapped for W the Q line still fails on the T14's lock-off world (the spin there is positive, so neither line matches); all six lines are `ok` on it with the real keys. The lock-on world that failed before is the Omen's; it re-runs the script there.

## The gametest skill: a real Create contraption in a test (2026-11-13)
- `.claude/skills/gametest/SKILL.md` gains how to take blocks up on a `BearingContraption` and put them back turned without an entity or a motor, and the one step Create 6 needs in between (`getStorage().initialize()`), as `HoloGameTests.aBearingThatStopsAQuarterTurnOnTurnsThePin` (ac9c3559) does.

## i036's turned pin, tried on a real bearing in the client (2026-11-13)
- At the arena (`quick.sh safe`, at a5ea76dc): a Creative Motor under a Mechanical Bearing facing up, a Holo Projector on it pinned with `/void_reclaimer holo 20003 206 20000 pin 2 0 0` (saved as `[I; 2, 0, 0]`). `debug use` on the bearing said "Used Mechanical Bearing ... on its west face: success" twice, but the bearing never assembled: `Running` stayed 0b and `Angle` 0.0 at `Speed` 16 from the motor, with no error saved or logged. So the turned pin is not yet seen in the game; the GameTest `aBearingThatStopsAQuarterTurnOnTurnsThePin` (ac9c3559) goes through Create's own assemble and disassemble instead.

## Docs: `debug use` on a Create bearing needs an empty hand (2026-11-13)
The Omen's check of i036's turned pin found `debug use` on a motor-driven Mechanical Bearing saying "success" while the bearing never assembled, where a real right-click did. Create 6.0.10's `MechanicalBearingBlock.useItemOn` (read with `javap`, not run in the game) acts only when the player may build, is not sneaking and the item passed in is empty; otherwise it skips the click. `debug use` passes the player's main-hand item, as its row says, so a hand that held anything would make the bearing skip, and the "success" could then come from the held item's own use. (Corrected the same day, after the Omen's check: the hand was empty in that try, so this rule is true but was not the cause there, and the gap is still unexplained; the Omen's note names one difference, the face `debug use` clicks, nearest the eyes, against a real click from eye height.) The `debug use` row now says it. Not tried in the game: the check to make is `/clear @s`, then `debug use <bearing>`.

## Docs: the turned pin was seen in the game (i036, 2026-11-13)
The Holo Projector's pin turning with its contraption (06410250, ac9c3559) was seen in the client, in the w8 test world's arena: a creative motor under a Mechanical Bearing facing up, with a projector pinned on top. A real right-click (`quick.sh use`, crosshair on the bearing) assembled it (Running, angle about 340); a second right-click stopped it half a turn on, and `/data get block 20003 206 20000 pin` went from `[I; 2, 0, 0]` to `[I; -2, 0, 0]`. The goggles line was not read. This corrects 4cfcb0e1's note, which said "not yet seen in the game" and "a real right-click was not tried". The T14's note (debug-use-empty-hand) explains why `debug use` skipped the bearing: Create's bearing acts only on an empty hand; the hand in that check was not cleared first, so it fits.

The T14's review of 06410250 found no blockers and left two notes, neither acted on:
1. `transform()` writes `pin` and calls `setChanged()`, while `setPin` also sends a block update and redraws the readout. If the goggles ever show the old offset after a bearing stops, switch `transform()` to `setPin`.
2. Only Y-axis turns are tested; turns about X and Z are not asserted.

## Docs: correction: the hand was empty when `debug use` skipped the bearing (i036, 2026-11-13)
60baffda's note (pin-turn-seen) says the hand in the Omen's `debug use` check "was not cleared first, so it fits" the T14's reason (8e5a136d: Create's bearing acts only on an empty hand). That sentence is wrong. In that check `/clear @s` had run first (it removed 2 items) and `data get entity @s SelectedItem` found nothing before the second `debug use`, which still said success without assembling the bearing. So the empty-hand rule is a real precondition worth its line in the `debug use` row, but it does not explain this gap, which is still open. Next check: run `debug use` with `/clear @s` again and read the server log for the bearing's `useItemOn` result; a real right-click (`quick.sh use`) assembles it.

## Tools: `ci_due.py` ignores NBT words in a debug command (2026-11-13)
`tools/ci_due.py` said "Full CI due: DebugMenus.java: CompoundTag" for i072's `debug screen`, which uses a `CompoundTag` only to fill a placed block through a save round trip and keeps nothing. Under `src/main/java/com/voidreclaimer/debug/` the loose NBT words (`CompoundTag`, `ListTag`, `NbtOps`, `NbtUtils`, `fieldOf`, `optionalFieldOf`) no longer count as saved data. The words that store something still do there (`SavedData`, `saveAdditional`, `loadAdditional`, `AttachmentType`), and the chunk words count everywhere, as before.

- Narrower than the idea ("leave `debug/` out"), taken alone: a debug command that really kept state would still make the full CI due.
- Tests (`python3 tools/test_ci_due.py`, 13 tests): `test_nbt_in_a_debug_command_is_not_saved_data` and `test_a_stored_word_in_a_debug_command_is_still_saved_data`.

**Seen to fail:** with the debug rule taken out of `hits`, `test_nbt_in_a_debug_command_is_not_saved_data` fails; put back, 13 of 13 pass.

## Docs: wording fix for the `debug use` empty-hand note (2026-11-13)
The note of 8e5a136d said the bearing gap with `debug use` was probably a precondition and not a bug. The Omen's check showed the hand was empty in that try, so the empty-hand rule stays true (it is in the `debug use` row) but is not the cause there; the entry in `PROGRESS.md` now says so and keeps the Omen's one named difference (the face clicked). Still unexplained; worth a look another time.

## Held bodies: the local player takes its hold up again when its ship arrives after the word (2026-11-13)
Known issue since held 1.9: a player who logs in held, before its vessel has reached its client, heard the server's word (`HeldStatePayload`) with no ship pose to place it by, so the client let go at once; the server still held the body and tells its own player nothing between a hold's changes (`afterServerTick` syncs trackers only), so the client stayed free beside a body the server held until the hold next changed. Now `Holds.applySync` keeps that word for the local player (`PendingHold`) and `Holds.placeOnClient` hands it back the first client tick the ship's pose is there, through the same `applySync`, which takes the hold up at the body's own place as for any hold the client hears. The word is dropped when the server lets go or sends a newer whole word, when the entity is not the local player any more, or after 600 ticks (30 s) of waiting.

- Tests: `PendingHoldTest` (5): kept until its ship is here and given back once; a word for another ship keeps waiting; cleared is not given back; a newer word replaces the older and restarts the wait; gives up after the wait.
- **Seen to fail (`tools/fault.py`):** with the give-up taken out, `aWordGivesUpWhenItsShipNeverComes` fails; with an older word kept over a newer, `aNewerWordReplacesTheOlderAndRestartsTheWait` fails.
- **Client check (the owner's "log out held on a 45° deck, log back in", on a flat `scene ship` deck):** stopped the game with the player standing held, started it again on the same world, and `quick.sh photo` showed "Client: holds player" and the server's "held in ship" together. The same with the retry call commented out: the client held in that try as well, so the vessel was on the client before the word on this machine (a software-rendered headless client on an integrated server) and **the bug was not reproduced**. This change is a guard for the slower order, seen by the unit tests only.
- Not touched: the other two `space/hold` known issues (a body resumed inside a block placed while it was away; a body deep in a world block pushed twice), each its own PR.

## Held bodies: a body held again from a save is lifted out of blocks built where it stood (2026-11-13)
Known issue since held 1.9: `Holds.waitForShip` put a body back at its saved feet without looking at its ship's blocks there, so a block built on that spot while its chunk was unloaded held it inside the block until it walked or was let go. Now, before `place`, `Holds.liftOutOfShip` stands the body's boxes (its one box, or a parked big body's several) at the saved feet among the ship's blocks and lifts them along the face's axis by the least `ResumeLift.clear` finds, in steps of a tenth of a block up to 4 blocks; a body that is clear is not moved, one more than 0.01 deep in a block counts as in it (a resting body is not always exactly flush), and one deeper than 4 blocks of blocks is left where it was, as before.

- Tests: `ResumeLiftTest` (6): flush on a deck is not lifted; barely sunk is left alone; half a block deep is lifted 0.5; a 3-block column is lifted over; a wall past the most is left; a sideways face lifts along its own axis. GameTest `HeldSaveGameTests.aSavedHeldPigIsLiftedOutOfABlockBuiltWhereItStood` (a pig saved standing on a deck, a stone block set where its feet were, the pig loaded again: held, with its feet on top of the block).
- **Seen to fail (`tools/fault.py`):** the unit tests with the tolerance taken to 1e-9 (`aBodyBarelySunkIntoItsDeckIsLeftAlone`) and with the search stopped at one block (`aBodyInATallColumnIsLiftedOverTheWholeOfIt`); the GameTest with the `liftOutOfShip` call taken out ("left inside the block built where it stood"). A lift too far is not caught by the GameTest: the pig falls back onto the block within its ten ticks, so only "not left inside" is tested there.
- Not touched: the held-at-login client case (landed as `PendingHold`), and the body deep in a world block pushed twice (its own PR).

## Blocks keep the items they can't read, as saved (extensibility rule 9, 2026-11-13)
Six blocks read their saved items with `ContainerHelper.loadAllItems` or `ItemStack.parseOptional`, which drop an item from a mod that has gone and read a known item with a gone mod's component stripped of it (the first fault below shows an iron pickaxe coming back without its component). Both losses were for good: the next save wrote the slot empty, or the stripped stack. Now:

- **`registry/SavedStacks`**, a shared helper (the block half of i144). `readWhole` reads a stack strictly, with `ItemStack.CODEC` and no partial result. `fill` puts saved entries into slots. A stack read whole goes in its own slot. If that slot is taken, it goes in the first empty slot that no kept stack was saved in. An entry that can't be read, or has no room, comes back as saved, slot and all. `loadItems` and `saveItems` do this for the `Items` list a container writes, with what was kept written after the rest.
- **Station Core:** both its plain slots (`Items`) and the slots past 256 (`more_items`) keep what they can't read, each in its own list.
- **Relic Locker** and the **Cargo Railgun's and Catcher's crate** (`RailgunEnd`): their `Items`.
- **Fabricator pattern:** a ghost it can't read is kept with its `Slot` until that cell is laid again or emptied. While one is kept, the pattern runs no recipe: read as an empty cell, it ran another recipe (the fault below matched the test pack's `fabricator/picker`).
- **Link Relay** and **Uplink Seat:** an ion shield that can't be read waits under the new key `kept_ion_shields`. If one is put in meanwhile, it takes the slot. A kept shield that can be read again goes into an empty slot at the next load.
- A slot that looks empty can be filled meanwhile. The kept stack then waits until it can be read and there is an empty slot for it, and it never goes into a slot another kept stack was saved in.
- `FabricatorBlockEntity.readWhole` now calls the shared one.
- **An entry that holds nothing** (an empty tag, air, a count under one) is let go rather than kept for ever.
- **Breaking one:** the Station Core and the Relic Locker drop, with their slots, what they kept that can be read by then (`SavedStacks.dropKept`); the Relay and the Uplink Seat add such shields to their drops (`IonShields.withUpgrade`, `IonShieldable.keptIonShields`). What still can't be read can't become an item and goes with the block, logged with how many. The railgun's spill sends what it kept with the rest of the crate, as saved, since a flight carries saved tags; launching sends only what it can read.
- **`clearContent` clears what is kept too,** in the Station Core, the Relic Locker and the railgun: Sable empties a block it has copied into a ship before it removes it, and the break would otherwise drop a second copy.
- **The client is never sent what is kept** (the reviewer's finding): the Relay's update tag leaves `kept_ion_shields` out, and the Fabricator's sends only the cells it can read, with `pattern_kept`, their count, so the client's `keepsPatternCells()` is true too and `FabricatorScreen` shows and queues no recipe while a cell is kept. Without it, every client update logged the kept stacks as a warning. The Uplink Seat sends no update tag.
- **A pattern ghost whose cell is taken stays kept** rather than move to another cell, which would lay out another recipe (`SavedStacks.loadItems(..., overflow false)`).

**Tests:** `KeptItemsGameTests` (10), at x 410,000 to 419,000. One per block (6): each loads a save holding a gone mod's item, a pickaxe with a gone mod's component and a readable stack that has lost its slot. It checks what reads, what is kept, and that the kept ones are written back whole. It then puts an item into a kept stack's slot and checks a save and a load keep both. The Station Core's also lets go of three entries that hold nothing; the pattern's checks the update tag and a ghost whose cell is taken. Four more break a block: a Relic Locker and a Station Core saved full drop the stack they had no room for, and nothing kept when emptied first; a Relay drops its kept shield and never sends it to the client; a railgun's spill carries its kept stacks whole.

**Seen to fail (`tools/fault.py`, 8 of 8 caught):**
- the lenient read (`ItemStack.parse`) fails all five container and shield tests, with the pickaxe read stripped;
- kept entries not written back fails four;
- overflow allowed into a kept stack's slot fails the three plain containers;
- a pattern with a kept cell allowed a recipe fails the pattern test;
- a laid cell that doesn't drop its kept ghost fails the pattern test;
- the Relay's and the Uplink Seat's kept shields not saved fail their tests;
- the Station Core's far slots not kept fail its test.

**Seen to fail after the review fixes (`tools/fault.py`, 11 of 11 caught):**
- entries that hold nothing not let go: the Station Core test writes back the count-0 stick, the empty tag and the air;
- the pattern loaded with overflow on fails the pattern test (the ghost over the taken cell moves);
- the pattern not rewritten in the update tag, and `pattern_kept` not read, each fail the pattern test's update-tag check;
- the Relic Locker's and the Station Core's `dropKept` calls removed each fail their break test;
- their `clearContent` not clearing what is kept each fail the emptied-first half of their break test;
- the Relay's update tag keeping `kept_ion_shields` fails the Relay break test;
- `IonShields.withUpgrade` not adding kept shields fails it too;
- the railgun's spill not adding its kept stacks fails the railgun break test.

## Known issues
- **Breaking one of these blocks loses what it keeps that still can't be read:** it can't drop as an item. It is logged, with how many. The Fabricator's unread output does the same, and its goggles say so first; these blocks' goggles don't (an idea below).
- **A Relic Locker given a loot table later** (a command) writes the loot table in place of its items and loses what it kept, as vanilla loses the items themselves then.
- No restart test: the tests go through `saveCustomOnly` and `loadCustomOnly`, the same `saveAdditional` and `loadAdditional` a chunk save calls. The railgun's spill sends its kept stacks in the same due row as the rest of the crate (`railgun/CLAUDE.md`), so no new save order: the restart tests of a spill cover it.
- Until `keep-unread-reads` lands, a crate spilled with a kept stack in it is opened with the lenient read (`CargoCrate.interact`), which strips a gone component, as every crate did before.
- Still lenient, next PR (`keep-unread-reads`): `RailgunFlights.readable`, `CargoCrate.interact`, `Wrecks.salvage`, `BodySnapshot.stacks` (a joined half's unreadable items are lost) and `IssuedParts.withoutIssued` read with `ItemStack.parseOptional`, which reads a stack stripped of a gone component.

## Docs: a baseline for the ship-cost bench, and how to name a bench (i088, 2026-11-13)
Ran six of `ShipCostBench`'s cases on the T14 (Ryzen 5 PRO 5650U, 12 threads, flat-out tick rate) at `main` 24147733, with `tools/gametest.sh main quietSpaceBench,aBigStationBench,aRockFieldBench,aShuttleThroughAFrameBench,aStationWithMachinesBench,everyHeavyCaseBench`. All six passed in about a minute. Each logs the last 200 ticks (`BENCH <case>:` in `build/gametest-main.log`); the tick time is the whole server tick, Sable physics runs 10 steps a tick in every case:

| Case | Ships, blocks | Tick mean / max (ms) | Sable physics mean / max (ms) | Ship layer mean (ms) |
|---|---|---|---|---|
| quiet | 0, 0 | 0.34 / 1.40 | 0.12 / 1.17 | 0.009 |
| station | 1, 5,736 | 0.61 / 32.90 | 0.12 / 0.89 | 0.022 |
| shuttle | 1, 176 | 0.74 / 8.35 | 0.23 / 7.28 | 0.033 |
| machines | 1, 173 | 0.97 / 3.58 | 0.17 / 2.08 | 0.040 |
| rocks | 40, 1,080 | 1.97 / 3.89 | 0.99 / 2.17 | 0.253 |
| all | 43, 7,165 | 3.35 / 6.99 | 1.21 / 2.58 | 0.415 |

What it shows: a station of 5,736 blocks costs a mean of 0.61 ms a tick, close to an empty world's 0.34, while forty small rocks cost most (0.25 ms in the ship layer and about 1 ms of physics for 1,080 blocks), probably because each is its own body (not checked). Everything at once stays near 3.4 ms of a 50 ms tick. The station's 32.9 ms maximum is a single tick in the window; its cause is not known (not looked into). One run, not an average, so the table is a rough baseline: a later run that moves a mean by more than about a third is worth a second look.

The bench filter's rule is now in the `tools/gametest.sh main bench` row: a term must be a bench method's exact name (or `bench` for all of them); a class name alone matches nothing, and the server stops with "No test functions were given!". I hit that first.

## Link and railgun reads keep what they can't read whole (extensibility rule 9, 2026-11-13)
`ItemStack.parseOptional` reads a known item with a gone mod's component stripped of it. Four paths handed such a stripped stack on, and the component was lost for good. They now read with `SavedStacks.readWhole` (strict):
- **`Wrecks.salvage`** and **`CargoCrate.interact`**: such a stack stays in the wreck or crate, whole, with what can't be read at all.
- **`RailgunFlights.readable`**: a Catcher doesn't take a crate holding such a stack. It comes down whole, as one with an unreadable item already did.
- **`BodySnapshot.stacks`** (a half joining the body): its items that can't be read whole were lost. They now wait as saved among the body's kept items (`BodyData.plusUnreadPending`), without their `Slot`.
- **`BodySnapshot.applyTo(ServerPlayer)`** (a mind moving into a body): `Inventory.load` dropped an unreadable item and stripped the rest. It is now given only the stacks that read whole. The others wait among the body's kept items as saved, and come back with their mod.
- `IssuedParts.withoutIssued` keeps its lenient read on purpose: it writes back the original tag, and the read only decides whether an issued starter part leaves a wreck, which it should.

**Tests:**
- new: `TitanSplitGameTests.aJoinKeepsWhatTheHalfCarriedThatItCantRead`, `CargoCrateGameTests.aCrateKeepsWhatItCantReadWhole` and `RailgunShotGameTests.aCatcherLetsACrateItCantReadFall`;
- extended: `LinkWreckGameTests.aWreckKeepsAGoneModsParts`, a stick with a gone component;
- renamed and extended: `LinkGameTests.aBadItemCostsThatItemAndNotTheRest` is now `aBadItemWaitsWithTheBodyAndTheRestComeThrough`.

The five classes pass: 60 of 60.

**Seen to fail (`tools/fault.py`, 7 of 7 caught):**
- the join without `plusUnreadPending`;
- `stacks` read leniently;
- `applyTo` loading every entry;
- `applyTo` not keeping the unread;
- the wreck, the crate and the flight each read leniently.

## Docs clean-up after the audit of 2026-11-13
The audit of 2026-11-13 (its calls and the owner's 13 answers: https://claude.ai/artifact/STtBuAoXGUd5GqvSmh1bFf) found lines that still said "not built" for built things, a `HANDOFF.md` state five days old, and approved ideas that were done or answered.

- **Design docs:** hover flight is built (`earth.md`); the Bodies line, the old Mass Driver blocks (the probe launcher, the railgun and the relics are built; the asteroid tug comes after black holes Phase 1) and the Climate Shield (`plans.md`); the integration, step 7b, the airship kit and walking on walls through held bodies (`ships-and-stations.md`); the Monolith log gate, which never existed, and steps 1, 2 and 4 of its list (`progression.md`).
- **`HANDOFF.md`, "Where things stand",** rewritten for 2026-11-13 and cut from about 9,800 characters to 3,400: next in the owner's order (G-force, click rewind, black holes Phase 1, the asteroid tug), what is built since 2026-11-08, the review, the owner's two pages and the full CI. Its old text, history now, is in `git show 17ac0bc0:HANDOFF.md`; every fact it held is also in a design doc, `PROGRESS.md` or the list below.
- **`docs/approved-ideas.md`:** i011 closed (the owner: no change, thrust stays along where the body looks); i059 removed (built: 6e8298da and dc8fee9c, both 2026-11-01); i034 cut to its event (its sector hold is built); i144 marked partly done by `SavedStacks`; the owner's audit answers beside i007, i040 and i088; i042 likely fixed by `ShipKeeper`; i010 moved to a new section, "Waiting on the owner", with the owner's answer ("leave it as it is until I say more"). i112 stays in Build it, as the owner answered.
- **`tools/progress_fold.py`** leaves out "None." without its dash too, and a fold drops the bare "None." lines already in "Ideas for the owner" and "Decisions pending" (about 20 in `PROGRESS.md` from older folds), so the next fold cleans them through the tool. Two new tests, each seen to fail with the change taken out.

## Known issues
- `HANDOFF.md`'s "The owner's standing rules" and the rest were not reread line by line in this pass.

## Held bodies: a body deeper in a world block than one push is pushed once by its claim (2026-11-13)
Known issue since the parked big body (2026-11-11): a held body deeper in a world block than one tick's push (`BodyBoxes.MOST_PUSH`, 0.25) was pushed twice on the server for a move claim, once in `Holds.acceptMove` (before it measures the claim, as the client pushed before it moved) and again inside the claim's own sweep (`worldSweep`, and `bigSweep` for a parked big body). The server's feet then ended a push further out than the client's claim, so the move was sent back every tick until the overlap was worked off. A sweep that is a claim (`claim` true, set only by `acceptMove`) now skips its own push; the client's own sweeps and the server's walk of a test player (claim false) still push once.

- Test: `HeldPlayerGameTests.aHeldPlayerDeeperInAWorldBlockThanOnePushIsPushedOneTicksPushByItsClaim` (0.4 deep in a world block; a claim one push, 0.25, out is taken as it came, nothing sent back). The class passes whole (30 tests).
- **Seen to fail (`tools/fault.py`):** with the claim's own push put back in `worldSweep`, the test fails ("a body deeper than one push was pushed more than its client pushed it").
- The parked big body's path (`bigSweep`) has the same change with no test of its own: the shared GameTest covers the single box only. A Shuttle on a moving ship meeting an asteroid would be the test.
- Third of the three `space/hold` known issues the Omen listed: the login case (`PendingHold`) and the resume inside a block (`ResumeLift`) landed earlier today.

## Two fixes from the parked client check (2026-11-13)
The two fixes on `forge/parked/client-check` (2026-11-01), parked "before moving machines" with no reason given; the audit of 2026-11-13 found them never landed.

- **Helper drones flew tail first** (5462fb12): the mining probe model's nose is its +Z, so `HelperDroneRenderer` turns it half round, as the Drone's rig spec already does (`body_rigs/drone.json`, `"yaw": 180`).
- **The launch muzzle was the tower top, not the gun's mouth** (from e279eff3): `LaunchPad.muzzle` is now where the model's barrel ends at full wind-up, 10.95 blocks up and 7.39 past the pad's centre (`MUZZLE_HEIGHT`, the new `MUZZLE_FORWARD`), so the launch smoke, sound and sky streak leave from the barrel (payloads leave as events, not as flying entities). `LaunchPadTest.theMuzzleIsTheMouthOfTheModelsGunAtFullWindUp` works the mouth out of `mass_driver.geo.json` and the wind-up angle (`LaunchAnimation.WINDUP_DEGREES`). The parked commit's other change, the test scene's motor speed, is on `main` another way (`Config.MASS_DRIVER_MIN_RPM`).

**Tests:** `LaunchPadTest` (the new model test, and the muzzle's place updated); the launch GameTests.

## Known issues
- Neither has been looked at in a client since 2026-11-01: the drone's nose and the smoke at the barrel's mouth want a look with `tools/client-test/quick.sh`.

## 2026-11-13: the Module Wheel moves off Left Alt (audit)
The audit found that Left Alt was two keys away from a Helm: the body's Free Look (`fly_free_look`, built 2026-11-09) and the Module Wheel. `KeyDefaultsTest.KNOWN` listed the share as meant ("the wheel's screen stops the free look"), but that is the bug: on any body with tool mounts, holding Left Alt opened the wheel, and its open screen stopped the free look (`OrbitState.swings` lets go while a screen is open), so free look never worked on those bodies.
- `ModKeyMappings.MODULE_WHEEL` defaults to the key under Esc (`GLFW_KEY_GRAVE_ACCENT`). Free Look keeps Left Alt, as in Space Engineers and as the owner's answer of 2026-11-09 has it. Every letter A to Z is already ours or vanilla's, and vanilla binds nothing to the grave key; the other mods' defaults were not checked one by one (NeoForge's Controls screen marks a clash red).
- The `fly_free_look + module_wheel` row is gone from `KeyDefaultsTest.KNOWN`, so the test now fails if the two share a key again.
- Comments in `ModKeyMappings`, `SeatKeyContext` and `ClientBodyController`, and the texts in `docs/design/ui.md` ("Keys"), `docs/design/body.md` ("Modules") and `docs/PLAYTEST.md`, now name the new key. The Codex's key tables read the binding, so they follow on their own.
- A world played before keeps whatever its `options.txt` saved: a player who had the wheel on Left Alt still has it there until they rebind it (Controls, or the Codex's Controls chip).

In-game check: on a body with a tool mount, hold Left Alt in flight. The view swings and the wheel stays shut. Hold the key under Esc and the wheel opens; let go and it picks the hovered tool.

## 2026-11-13: a README (the audit's answer: write it)
`README.md` at the root, for a player or a pack maker: what the mod is, the Minecraft and NeoForge versions, the required and optional mods with the version ranges the generated `neoforge.mods.toml` asks for (checked against it on 2026-11-13), the performance mods it is tested with (and Iris not), recommended settings (Jade's box), how to build from source, and the licence (`mod_license` in `gradle.properties`: All Rights Reserved).

The version table is copied by hand. When a dependency range changes in `build.gradle`, the README's table changes in the same PR (`docs/toolchain.md` already has to).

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
