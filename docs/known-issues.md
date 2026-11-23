# Known issues

The open known issues of Void Reclaimer, by area. One line per issue.

- **A PR that fixes one** deletes its line here and says so in its `docs/progress/<slug>.md` note.
- **A new known issue** goes in the PR's progress note as before, and also as a line here, in its area.
- Each line ends with where it came from: the entry's title or slug and its date. "(not rechecked)" means it was not checked against the code or git in the triage below and may already be gone (none is left since 2026-11-23: each was read against the code and now says what it showed). "(accepted)" means the source says it was left as built on purpose; it stays listed so nobody takes it for a new bug.

**How this file was made.** Triaged on 2026-11-18 (`b1116-known-issues`) from `PROGRESS.md`: its 209 `## Known issues` sections, its 13 `### Known issues` sections, the `**Known issues:**` bullets inside entries from 2026-11-06 on, its closing "Known issues" list after "Phases", and the unfolded notes in `docs/progress/` (block wear, 2026-11-18). About 560 source bullets were read. Each was checked against the code, git and later entries where a couple of greps could settle it. Result: **189 open** (168 issues by area, and 21 things still to look at in a running game), **119 fixed since** (listed at the end), and about 250 dropped as noise: "None", a record that something was checked or fixed, a duplicate, a note on how a test was written, or behaviour as designed. The archive (`docs/history/progress-*.md`, entries to 2026-11-06) is not in this pass; that is a later pass.

## World, flight and dust

- The Dust Sensor's scanner outlines (`client/render/CloudScannerRenderer`) look up the clouds around the camera every frame (`DustField.cloudsAround`); only their shapes are cached. Checked 2026-11-23, still so. (UI 2.5a, 2026-11-07)
- Without the starter nebula (the default) a world can spawn far from any Silicate cloud, and Scaffold needs silicate, so the start may mean a long flight: the game rule `voidReclaimerStarterNebula` defaults to false in `StarterNebula.RULE`, and the replicator's Scaffold recipe costs 8 silicate (checked 2026-11-19). Revisit after play-testing. (Phases list)
- Thruster trails are drawn only for the local player: only `ClientBodyController.spawnTrail(LocalPlayer)` makes them (checked 2026-11-19). (Phases list)
- A cross-dimension `/tp` that the lock cancels still prints vanilla's "Teleported ..." line: `DimensionLock` cancels `EntityTravelToDimensionEvent`, and vanilla's `TeleportCommand` sends its line whatever `teleportTo` returned (checked 2026-11-19; a fix needs a mixin into the command). (Phases list)
- Opening a world shows vanilla's "Worlds using Experimental Settings" warning (the datapack dimension); no mixin hides it. Harmless. (Phases list)
- Modded falling blocks that don't extend `FallingBlock` still detach; the falling entity floats and drops as an item after 30 s. `FallingBlockMixin` holds only `FallingBlock.tick` (checked 2026-11-19). (Phases list)
- A stalactite held in zero-G (`PointedDripstoneMixin`) does not fall when a Gravity Generator lights under it later: `HeldFalling` keeps only falling blocks. It falls when its roof is next disturbed under gravity. (dripstone-zero-g, 2026-11-19)
- Free Look turns about the world's up, so with a rolled view it swings at an angle to the screen; it also works on foot and on a deck, which may want narrowing. (checked 2026-11-23, still so: `OrbitCamera.onCameraAngles` adds the offset to the world's yaw and pitch and `FlightCamera` puts the body's roll on top; `FLY_FREE_LOOK` is in `SeatKeyContext.BODY`, active whenever the player is not piloting.) (Camera: Free Look, 2026-11-09)
- In a big body the roll keys add to the mouse's turn, so rolling and turning together can reach the three-tick lead, where the mouse waits for the body. (checked 2026-11-23, still so: the roll keys turn the view by `rollPerTick` in `ClientFlightRoll`, capped at the body's turn rate and outside `CraftTurn`; only the mouse is refused past `LEAD_TICKS` = 3, so together they can run at about twice the rate the body follows.) (Flight: the mouse turns a big body, 2026-11-09)
- Nothing in play tells the kind of a far rock: redstone is only in large Metallic and Carbon rocks and iron only in Metallic ones, and six `asteroid locate large` answers up to 2,400 blocks apart were Silicate five times (idea `n1123d-rock-kinds-afar`). (playtest-belt-line, 2026-11-23)
- One solar flare takes a Mech in the open from 20 health to about 6, after a 10 s warning; a second straight after would kill it. The owner's number to keep or change (idea `n1123d-flare-harm`). (playtest-belt-line, 2026-11-23)

## Held bodies, gravity and Mag Boots (`space/hold`, gravity fields)

- Where an addon cancels `BodyHoldEvent.Enter`, a Mech resting on such a wall counts as disengaged but is not held; untested in the game. Checked 2026-11-23, still so. (Held bodies 2.9c, 2026-11-08)
- A grounded held player slid on the client once (an "outside" push folded into the frame's velocity); not reproduced. If it comes back, the logging mixin on `Entity.setDeltaMovement` in that entry finds the writer. (Held bodies 2.6, 2026-11-08)
- While orbiting in a frame, the roll is worked out from whichever yaw the event had when `HeldCamera` ran; the order against `OrbitCamera` is not fixed: both listen to `ComputeCameraAngles` at the default priority (checked 2026-11-19). (Held bodies 2.3, 2026-11-08)
- `getEyeY()` is not hooked (a turned frame has no single y); the eyes and box use `logicalPose`, not the client's `renderPose`, so the crosshair is a fraction of a tick behind on a fast-turning deck; entities that override `makeBoundingBox` (shulkers, interaction entities, wind charges) keep an upright box when held. Checked 2026-11-19: `HeldEntityMixin` hooks `getEyePosition` and `Entity.makeBoundingBox` only, the overrides in `Shulker`, `Interaction` and `AbstractWindCharge` never call it, and nothing in `space/hold` reads `renderPose`. (Held bodies 2.5, 2026-11-08)
- Held mobs don't climb ladders (only a player's walk runs the climb: `Holds.climbing` is asked only from `climbSweep`, a player's), and no climb sound or pose plays (checked 2026-11-19). Checked 2026-11-23, still so. (Held bodies 2.8b, 2026-11-08)
- A walk-speed window against the body's stats, like the flight check, would be stronger than the bank on a moving deck. (Held bodies 2.4, 2026-11-08)
- Leaning over 40 degrees toward a step, a body does not step but slides up the edge; the step where the world's blocks are beside a deck (`Holds.worldSweep`) is untested; the extra sweeps are not measured with many held mobs; no sneak edge stop off the axis. Checked 2026-11-23, still so. (Held bodies: a leaning body climbs a step, 2026-11-10)
- Leaving a cube's east face with Space held for 3 s, a Mech went 2 blocks along the face's up and 29 along the world's; cause not looked into. (Checked 2026-11-23: the code does not show it. At take-off the roll is set toward the frame's up (`ClientFlightRoll.rollToward`) and a big body's thrust follows its heading; one path gives world-up thrust, with `SHIP_VIEW_ROLL` off the roll stays 0 and the heading turns to the world's up at the body's rate (`BodyTurning`), and whether that setting was off in the run is not known.) (Held bodies: two camera fixes, 2026-11-10)
- A ship's blocks do not stop a body held in the world's frame: a ship landing beside a walker passes through it (`Holds.worldNear` is empty for the world frame; a "ships near" pass is needed). Checked 2026-11-23, still so. (Held bodies 3.3, 2026-11-10)
- On a cube a body leans up to 45 degrees at an edge; the owner's "level with the block you stand on" question is still open, for after a flight in the game. (Held bodies 3.3 part three, 2026-11-10)
- A parked big body's eyes, wall check, lift clear at release and boots pull go by its one small entity box (`Holds.eyes`, `inWall`, `liftClear`, `bootsPull`). Checked 2026-11-23, still so. (Held bodies 6.1b part one, 2026-11-11)
- A parked body's boxes are built several times a tick on the server (`Bodies.view`, `BigBoxes.stand`); build them once per move. `Holds.bigBody` builds them anew at each of its five calls (checked 2026-11-19). Checked 2026-11-23, still so. (Held bodies 6.1b part one, 2026-11-11)
- A parked body let go with its thrusters off snaps to its view; `BodyTurning.at` (nose mark, photo camera) still answers by the view while parked; the heading uses this tick's pose, so it can differ by a tick's turn on a fast-spinning ship. Checked 2026-11-23, still so. (park-heading, 2026-11-11)
- Mag Boots: a boots hold taken again from the disk whose block went while unloaded holds on for 2 s; a jump is missed if three or more claims land in one tick; past 45 degrees of tilt a free body is taken on a side face; boots take a body only feet first and never wrap round a hull's edge. (Mag Boots 4.1b, 2026-11-10)
- A body whose thrusters are off loses the switch, and flies again, when its Mag Boots module comes out or its section breaks. (Mag Boots 4.2, 2026-11-10)
- With `gravity.holdBodies` false a pushing field only pushes; nothing stands under it unless the generator hangs from a ceiling. (Gravity Generator G1, 2026-11-10) (accepted)
- Spin gravity: "inside its bounds" is Sable's world-aligned box, so a loose item just outside a tilted spinning ship is pushed too; each pulled entity asks Sable for ships every tick, not measured on a busy world. (Spin gravity 5.1, 2026-11-10)
- Not checked in a client: whether Sable's client keeps moving a vessel it still holds once the vessel is out of its view. If it holds one and stops moving it, flight places that vessel's field by the stale pose, because a game's own view of a vessel always wins over the place the server sent (`GravityFields.poseOf`). `/vrphoto fields` can't show which pose placed a field yet. (grav-far-pose, 2026-11-19, from its review)
- Items, XP orbs, falling blocks and cargo crates in a gravity field more than 64 blocks past its reach from the player are not pulled on its client, which has only the fields the server sent: they hang or drift there and are put right by the server about once a second (items are shown out to 96 blocks, crates to 160). Seen only, the server moves them true (`ZeroGravity.update`, `CargoCrate.tick`). Checked 2026-11-23, still so. (grav-sync-use, 2026-11-19)
- A body let go in a hard-spinning ship is taken again the next tick; a body taken at rest slides round the rim against the spin like a treadmill. (Spin gravity 5.2b, 2026-11-10) (accepted)
- In the square test ring a body comes to rest in a corner 37 degrees off the face's up and creeps toward the face's middle; `debug held` reads 0.018 to 0.038 b/t into the floor while it stands still. Owner's default: left as built. (ring-slow, 2026-11-10)
- The ring's spin once read 1.35 rad/s against 1.5; not reproduced with a held Mech, so unexplained. Seen beside it on 2026-11-16: a ship set to 3 rad/s with a seated pilot fell to about 2.1 rad/s, and the HUD read 6.8 g at 2 rad/s. (ring-slow, 2026-11-10; debug-held-spin, 2026-11-16)
- A pig let go on a deck turning at 0.3 rad/s is kicked (0.05 b/t off its speed); it looks like the release lift meeting a faster deck. (Spin gravity: the owner's numbers, 2026-11-10)
- At `massKilograms` 1,000 a test deck hit the speed limit in a tick and a second later `MassPull.pushed` read zero though both blocks were lit; not explained. (G4 part two, 2026-11-11)
- A gravity drive has no top speed of its own; only the ships' speed limit stops it (Space Engineers is the same). (G4 part two, 2026-11-11) (accepted)
- A turn within the tick is not made up for, so a very fast-spinning vessel reads its own field a tick's turn off; held bodies and mobs aboard read fields once a tick too. Checked 2026-11-19: `MassPull.lag` makes up for a vessel's move since its fields were placed, not its turn (its javadoc: "A turn within the tick is let go"), and `GravityFields.fields` places them once a game tick. (Fix: a gravity drive cut out at 30 b/s, 2026-11-11)
- Natural gravity: the pull changes up to 5 s after a block goes, in steps of 1/128; a rock nobody is near is not measured; a partly loaded giant reads low; a rock whose middle is outside the world's height never weakens; ice that melts to water counts as still there. (gravity-mined, 2026-11-10) (accepted)
- A 500-block rock and a giant pull with the same flat strength: `NaturalGravity` gives every body `Rules.strength`, scaled only by the share of it left unmined (checked 2026-11-19). (Natural gravity 3.4 part two, 2026-11-10)
- `GravityFields.fields(level)` still builds every field once a game tick, on the first ask; only the asking is by place (checked 2026-11-19). (Held bodies 3.4 part one, 2026-11-10)
- Mob landings: items, helper drones and armour stands push no deck; an addon listener written before 2026-11-11 that calls `getPlayer()` without a null check throws in a mob's tick; a landing pushes at full strength on slime or hay; a rider's mass is not counted. (Ships: a mob's hard landing pushes the deck, 2026-11-11)
- A hold made again in mid-air on the same ship counts the speed gained under its first field as brought in, so two fields with a gap (or a deck field beside a wall field) are a ledge drive again; a body faster than drag allows is counted at its full speed: each field entry makes a fresh `Hold` (`Holds.hold`), whose `enteredDown` is the body's speed in the frame at that moment with nothing kept from an earlier hold, and a player's first claim caps it only at 1.5 times its body's top speed (checked 2026-11-19). Checked 2026-11-23, still so. (landing-pull, 2026-11-11)
- A held body whose eyes in its frame are in a block gets vanilla's in-a-block screen only where vanilla's world-upright eyes are in one too (`Holds.hidesBlockScreen` only hides it); with those clear it sees no screen. Checked 2026-11-23, still so. (held-ceiling-screen, 2026-11-19)

## Body (`body/`, rendering, G-force, wear)

- `Socket.required` decides nothing in the game code: besides its codec, its one read, `BuiltinBodies` building the Colossus's arm sockets, only copies it into a new `Socket` (checked 2026-11-23). (Fix: a missing section empties its child sockets, 2026-11-08)
- G-force: a ship that stops from over 320 b/s in one tick reads nothing for its seated or held bodies (`GForceTrack.JUMP` takes it for a teleport), and a `/tp` shorter than that reads as flight. (G-force 3a, 2026-11-13)
- G-force: a held player's meter is blind for a few ticks round a server hitch (bunched moves). (G-force 3a, 2026-11-13)
- G-force: a hurt that something refuses is lost; owed health has no cap and can land in one hurt after a grace. Health a crash owes waits out vanilla's grace and is lost if the game stops then (the `G_FORCE` attachment is not saved). (G-force 3a and 3c, 2026-11-13)
- Any bump over 2.4 b/s now wears a body a little (the owner's 30 g); a winch pull may now wear one too (unverified). Neither tried in the game. (G-force 3c, 2026-11-13)
- G-force on mobs: horses, donkeys, mules, llamas and camels get no landing cover (they skip `LivingFallEvent`); a mount a player steers feels none; a mob landing on a Sable deck may read as G-force. The first two checked 2026-11-19: vanilla's `AbstractHorse.causeFallDamage` (camels take it) and `Llama`'s own never call NeoForge's `onLivingFall`, and `GForceMeter.movedHere` leaves out whatever a player's client steers. (G-force 3b, 2026-11-13)
- A big body stuck in a block placed on it is not moved out (unharmed, but stuck). (A body takes no melee, drowning or suffocation, i028, 2026-11-12)
- Docking: one body docks into one frame for now, no chains (a Drone in a Mech in a Frigate); the save holds them, `Docks` refuses them (`ONE_DOCK`). The Running page row `n1120a-dock-chains`. (dock-server, 2026-11-20)
- Docking: an older jar of the mod ignores a docked body (save format 2) and drops it at its next save. (dock-server, 2026-11-20)
- Docking: the escape pod throws the docked body clear by setting its speed from the server, which the client's own flight may soften; an escape has no `Undock` event before it, so an addon cannot stop one (it can call off the death itself, first in line). (dock-escape, 2026-11-20)
- Docking: a frame's effects and tether state are not kept through a dock; the two take the frame's yaw and pitch by a teleport, not its body heading; an undock on a deck puts the frame back where the two stood with no hold, as a Titan's split does (untested on a deck). (dock-server, 2026-11-20)
- Docking: the speed check reads the player's last five server ticks (`FlightTracker.motion`) and the frame's last tick, so a server hitch that bunches a client's moves can refuse a dock once. (dock-server, 2026-11-20)
- A big body is culled by its box grown by 0.5, so a Colossus's arm piece (about a block past its box) is dropped at a frame's side the moment the box leaves the view; seen in the test client at fov 70, not met in flight (the camera centres on the box); the fix is a client mixin on `Entity#getBoundingBoxForCulling`, left to the owner (`t1120e-body-cull-box`). (arm-culling, 2026-11-20)

## Ships and stations (Sable, Aeronautics, the ship layer)

- In vrui1 the scene ship kept rolling at the Helm with the RCS lock on and no roll key held, its RCS at full throttle, after hitting other ships. Not looked into. (Checked 2026-11-23: the code does not show it. With the lock on and no roll key the torque asked is against the measured roll spin (`AimController`, `HelmBlockEntity`), and no path asks for roll the same way as the spin; full RCS throttle only means the spin was at least one tick's authority, and why it never stopped, whether contact, too little authority or a sign in the allocator, is not visible.) (UI 5.2b, 2026-11-07)
- A ship's corner that clips a block by under half a block can pass without breaking it (the look starts from hull block centres). Checked 2026-11-23, still so: `ShipCrash` looks from `Vec3.atCenterOf` of each hull block, a point look every half block (`solidAt`), and `aSpinningShipsEdgeStillBreaks` now puts the arm's tip 0.4 of a block inside the glass, so the clip case itself has no test. (Fix: aSpinningShipsEdgeStillBreaks, 2026-11-07) (accepted)
- A fragment slab can wedge in its pit when the piece spins across the pit's way out; cutting the slab one block narrower would fix it. Checked 2026-11-23, still so: `Fracture.carve` leaves out only the ring that has rock beside its way out, the piece is sent with no spin of its own, and `aFragmentDrilledAgainBreaksOffAPieceOfItsOwn` spins the rock about the pit's own axis only. (Click rewind PR 4, 2026-11-13)
- Helm: at a full pitch request the main engines still open about a sixth on the holds rig; a ship whose only pitch is its engines pitches over under thrust if their push misses its middle. (Checked 2026-11-23, still so: `ThrustAllocator.throttles` has not changed since the fix the line came from, 2e672450f; an engine with any lever still opens in proportion, and an engine that is the only pitch counts in full. The "sixth" was measured in play, not worked out from the code.) (Helm holds fix 2, 2026-11-10)
- Helm cap: the turn keys and mouse are not held back, so a ship that turns with its main engines gains a little over the cap: `ThrustAllocator.capShare` scales only the move keys, and the turn goes through the allocator in full, with and without them (checked 2026-11-19). (Helm cap, 2026-11-10)
- The pilot HUD has no row for the matched vessel or the parking hold; a parked vessel that moves walks its thrusters every tick; Ctrl+Z beside other mods' Ctrl bindings is untried. The first two checked 2026-11-19: the pilot HUD has no match or park line, and a parked vessel skips `Ships.thrustersOf` only while at rest (`HelmBlockEntity`'s tick). Checked again 2026-11-23: the first two are still so; Ctrl+Z needs a run. (SE handling step 3, 2026-11-09)
- At the Helm the goggles readout gives way, so a pilot can't read a block through goggles from the chair; no config switch. (HUD: the goggles readout gives way at the Helm, 2026-11-10) (accepted)
- Create Propulsion at the Helm: full force is learned, not known, so a thruster counts as 0 for turns and the autopilot until it has fired steadily; a thruster merged into another's multiblock while flown is never given back; two Helms on one vessel fight over the thrusters; a Helm copied with its data gives back whatever stands at the old offsets; the holds don't allow for spooling and swing on a light vessel. Checked 2026-11-23, the code still reads so: a learned force is kept in memory only and `maxForce` is 0 until the input has held for `STEADY_TICKS`; `dropGone` unstamps a part merged into another's multiblock and gives it nothing back; a Helm's list is offsets and modes with no ship id to check against. Two Helms fight only after a chunk load sets a thruster back to `NORMAL`, since `take` skips one in `PERIPHERAL`. (i100, 2026-11-16)
- `PropulsionMultiblockDeadManMixin` has never been seen to fail (no test flies a multiblock), and the stamp's `PERIPHERAL` check is untested. Checked 2026-11-23, still so: the mixin hooks `ThrusterBlockEntity`'s physics tick and no test builds a multiblock; the dead-man tests either fly creative thrusters or call `dropGone`, `lapsed` and `deadMan` by hand, and the `PERIPHERAL` check is exercised only on its true path (`theDeadManLeavesAThrusterInAGoneShipsPlotAlone`). (The dead-man timeout, 2026-11-16)
- Ship precision keeper (i119): a ship drifting under 0.02 b/s far out is no longer corrected and may stall on rounding; the wind never starts a still ship; a hull drifting with the wind may be stranded in a lull (estimated within an hour, not measured). Not measured: `shipPrecisionBench`, a hull on a slope, an Anchor-held ship on Earth. The keeper acts once on a deck at a wall (`LEFTOVER_KEEPS`). Checked 2026-11-23, still so: `HELD_SPEED` (0.02) and `HELD_SPIN` skip a still ship in `ShipPrecision`, `WindDrift` skips a still one, and no test covers a hull on a slope or an Anchor-held ship; the lull estimate cannot be told from code. (A landed hull on Earth sleeps, 2026-11-12)
- Station Anchor: a held station is stopped after the physics step that moved it, so each hit shifts it a step and it is never put back. Checked 2026-11-23, still so: `AnchorHold.hold` runs after the physics step and only takes speed away (`addLinearAndAngularVelocity`), and no place is kept to put the station back to (`tookHoldAt` feeds only the debug line). (Station Anchor A2 part one, 2026-11-12)
- Station Anchor: thrusters firing on a held station burn its reserve a little, and the price changes with the physics steps per tick. (A2 part one, 2026-11-12) (accepted)
- If Sable unloads the Anchor's own chunk while its ship stays loaded, the hold ends with no let-go event (not seen; Sable's side not read). Checked 2026-11-23, still so: `onChunkUnloaded` only calls `AnchorHold.remove`, so no `ShipLetGoEvent` goes out; Sable's side is not read. (A2 part one, 2026-11-12)
- The Anchor's chest: a pipe, hopper or CC sees all 128 slots (closed ones refuse); a shift-click from the inventory fills only the page shown. The item capability is the whole `chest()`, and `PagedChestMenu.quickMoveStack` moves into the page's slots (checked 2026-11-19). (A2 part two, 2026-11-12)
- A break that cuts a station in two: Sable splits the vessel by itself, and only the part that stays the original vessel keeps the station's user data; the piece has none. Which part stays the original is Sable's choice, not the larger (measured 2026-11-19). The heart's part is the station afterwards (`StationSplit`, within one 20-tick refresh of the station lists, `t1119d-station-split-heart`): a heart on a vessel that is no station, whose id a loaded station names with no heart of that id aboard, marks its vessel; the part left behind stays a station too (an Anchor holds any station), with a mark naming a heart that is not aboard. Until that refresh an Anchor on the piece reads "Can't hold: not its station"; on a split with a heart on each part, the heart that did not assemble the station stays "not its station" on a piece. `StationGameTests.aHeartOnAPieceSableSplitsOffStillHasItsStation` and `AnchorHoldGameTests.aHeartCutOffFromItsStationMakesItsOwnVesselTheStation` pin it. Checked 2026-11-23: `StationSplit` is unchanged and both tests exist; which part Sable keeps stays Sable's choice. (Station Anchor: its own station, 2026-11-12; split-pin, split-heart, 2026-11-19)
- Station Anchor: when Sable moves an Anchor (it copies the block entity and sets the old place to air, as a Docking Clamp does when it merges a vessel into a station), `StationAnchorBlock.onRemove` takes back the pending offline line at the old place while the told marks travel on to the new one, so an owner who is away is told nothing of that Anchor. Rare; read in the code, not seen. (reviewer of `anchor-offline`, 2026-11-19)
- Station Anchor: if `Ships.shipAt` finds no ship on an Anchor's first tick after its chunk loads, `warn` reads it as set down and takes back its pending offline line, and since `hadCharge` is not saved a reserve that was already empty never writes it again. Not seen: it needs the ship to load after the Anchor's block entity ticks, which Sable's side was not read for. A restart test (`anAnchorsMissedLineOutlivesACrash`, 2026-11-19) saved a line, crashed and reloaded, and the line was still there 40 ticks after the ship came back, so on the GameTest server the ship was found at the Anchor's first tick (or the Anchor did not tick before it). Checked 2026-11-23, still so, and the code reads the same for the event: `held` is saved, so on that first tick `tell` sends `ShipLetGoEvent` for the saved ship (no ship found, `now` is null) and `ShipAnchoredEvent` again once the ship is found; not seen either. (reviewer of `anchor-offline`, 2026-11-19)
- Shared upkeep: an Anchor that runs empty stops sharing at its next tick. Checked 2026-11-23, still so: `holds()` is read live (`hold && stored > 0`), so a sharing Anchor stops counting at its next look and the station is short by one tick's part at most. (Two Anchors share one upkeep, 2026-11-12)
- Station Core chest: a Core placed when the start was 27 slots has 11 closed until its station passes 176 blocks. Checked 2026-11-23, still so: `AnchorRules.chestSlots` takes the open slots from the config and the station's size alone, and nothing records the size a Core started at. (core-chest-512, 2026-11-12)
- Station Core chest: a spectator sees only page 1. (core-spectator-pages, 2026-11-15) (accepted)
- A save from this build opened by an older build loses what a Core holds past slot 27. Checked 2026-11-23, still so: slots under `PLAIN_SLOTS` (256) are saved the old way and the rest under `MORE_ITEMS`, so a 27-slot build keeps only slots 0 to 26. (Station Core: its chest grows, 2026-11-12) (accepted)
- While an item's components are collected the Core hands out a copy of its first 256 slots (a flag on the block entity, set and cleared inside `collectImplicitComponents`). Checked 2026-11-19 in Sable 2.0.6, Aeronautics 1.3.2 and Simulated 1.3.2: no class of the three names `collectComponents` or `collectImplicitComponents`, and Sable's assembly (`SubLevelAssemblyHelper`) copies a block entity with `saveWithFullMetadata`, which writes the components it holds and collects none. So it is set only by what collects a block's item (loot that copies components, pick-block) on the thread that breaks or picks the block; another mod that collects off the server thread is not known. (core-chest-512, 2026-11-12)
- Ship lights: whether a lamp saved on a ship before the dye change loads white is unknown (Sable's block storage not read); a showcase rebuilt turns dyed lights white; the colour handler has no test. (Ship lights take a dye, i008, 2026-11-12)
- A Hull Battery low on charge fills its run of plates only to its own share (5% charge holds the plates at 5%). (Hull Battery, 2026-11-14) (accepted)
- Sunlight: the ray stops at the first block, so a world block between a panel and a hull (a glass roof) hides the hull; the body's charging has the same rule. Checked 2026-11-23, still so: `Ships.hullOverhead` counts only a first hit that is a ship block, so a world roof stops the ray, and `EnergyTicker` has the same rule. (A ship overhead shades panels, 2026-11-08)
- Blueprints: the file is saved in Create's `schematics/uploaded/<player>/`, so Create's Schematic Table (which lists the client's `schematics/`) does not show it; the server sends it to the client's memory only. Create's `maxSchematics` and `maxTotalSchematicSize` are not applied. Checked 2026-11-23, still so: the file is saved under Create's `schematics/uploaded/<owner>/`, the client holds it in memory only, and no code mentions `maxSchematics` or `maxTotalSchematicSize`. (Blueprints PR 1, 2026-11-15; blueprint-hologram, 2026-11-16)
- Blueprints: Create shows the deployed hologram only while the Schematic is in the main hand, and the Swarm needs an empty main hand. (Blueprints PR 3, 2026-11-15) (accepted)
- Blueprints: printing onto or from a ship's plot comes later (`BlueprintPrinterBlockEntity` returns `ON_A_VESSEL`, checked). The printer pays only while `fabricator.storageLinks` is on. Checked 2026-11-23, still so. (Blueprint Printer, 2026-11-15)
- Blueprints: a file of the same name (any owner) in the client's own `schematics/` wins over the server's unless the server sent one this session; a blueprint over 1,000,000 bytes is not sent (Create shows only its box). Checked 2026-11-23: the size part is still so (`MAX_BYTES` 1,000,000, a template with only its box then); the own-folder part reads the name alone (`inOwnFolder`), whatever the owner. (blueprint-hologram, 2026-11-16)
- Blueprints: the Swarm's one-block outline still shows near an unfinished schematic; a lever or door a schematic printed is used by a click, not printed on. The ships'-plot part of `inReach` and `use` is untested. Checked 2026-11-23, still so: `ghostTarget` stops drawing for a ghost or `GhostAim` in reach and not for `SchematicPrint.inReach`, a schematic has no cells so a lever is used and not printed on, and no test puts a schematic in a plot and calls `inReach` or `use`. (swarm-schematic-click, schematic-in-reach, 2026-11-16)
- Asteroid tug: a rock grabbed off centre makes the ship yaw as it pushes (the Helm's autopilot is not told of the rock); a creative player is kept from breaking a held rock too; fire and explosions are not counted as mining. (Asteroid tug PRs 1 and 2, 2026-11-13) (accepted)
- Asteroid tug: a station through the Atmospheric Portal leaves a kept rock behind; a rock removed for good while its tug or clamp is unloaded is not heard; a tug whose ship is set down keeps waiting; a ship built onto a let-go or kept rock keeps the rock's name, so a tug could take it; how Sable treats a joint with one side unloaded is not known. (Checked 2026-11-23: the first four are still so (the portal refuses only a clamp that `isDocked()`, which a kept rock is not, and the far clamp then drops the rock as lost while the rock stays in the old level, `ShipPortalTravel`, `DockingClampBlockEntity`; `TowedRocks` sets "gone" only for a rock still in `HELD` or `KEPT`, which unloading empties; `holdAgain` returns when its ship is not there; a rock is known by its name alone, `RockJoints.ROCK_NAME`); the fifth is not shown by the code, which drops the joint on unload and makes it again after a load.) (Asteroid tug PRs 4, review fixes, 2026-11-13)
- Mag Clamp: no GameTest flies a Helm with working thrusters against a pull, nor an Anchor-held station's pull, two clamps on one pair, the held-aboard skip or the stall rule; a target asleep in Sable may not wake; the reach line ignores the world's blocks, so a clamp can aim through rock (the stall rule stops it paying after 5 s). Checked 2026-11-23, still so: `MagClampGameTests` has none of the cases named, the pull is `applyImpulseAtPoint` with no explicit wake (Sable's side is not read), the reach line stops only at its own hull and ignores the world's blocks, and the stall rule is 20 looks of 5 ticks. (The Mag Clamp part 2, 2026-11-16)
- Jump drive: a jump due with no clear spot found runs the whole search again at each look (every 10 ticks, up to 20 times by default), each spot a scan of the margin-grown box in every section that is not all air: a Titan-size hull in a crowded field could read many blocks in one tick. Not measured. Checked 2026-11-23, still so: a look every `LOOK_TICKS` (10) until `givesUpAt` (`farEndTicks`, 200), each running the whole `JumpClear.find` again, and no timing of it exists. (jump-go, 2026-11-20)
- Jump drive: a spool starts and cancels at no cost, so it can hold any known place's far end loaded for nothing (`n1120v-jump-spool-loader`, the owner's call). (jump-go, 2026-11-20)
- Jump drive: whether Sable has loaded the vessels stored in a far end the spool just loaded, before the clear-spot search reads their boxes, is not seen; the spool's 10 s gives it time. Checked 2026-11-23: `JumpClear.clear` reads `getAllSubLevels` as they are and the only wait is `spoolTicks`; whether Sable has loaded the stored vessels by then cannot be told from code, and no test stores a vessel at the far end. (jump-go, 2026-11-20)

## Remote control and helper drones (`link/`, `helper/`)

- A body flown through a link, lost while the main body in the link can't be read, stays standing at 1 health: `Links.onDeath` cancels the death and queues a wake, which refuses (`HOME_UNREADABLE`), so every hit does it again, a black hole's edge too. Not new: since stuck-drone-body a stuck drone body's player can hop into a shell, which keeps the same trap. Checked 2026-11-23, still so: `Links.onDeath` cancels the death, sets health to 1 and queues the move, `wake` returns `HOME_UNREADABLE` while the home snapshot is unreadable, and a hop to a shell stays allowed from a drone body (only a hop to another drone is refused). (found by the review of stuck-drone-body, 2026-11-21; idea n1121b-lost-unreadable-home).
- A shell's wreck rebuilt from its outbox after a crash drifts (`Outboxes.rebuild` calls `Wrecks.setDrifting`), though a scrapped shell's wreck otherwise stays still. Checked 2026-11-23, still so. (Fix: a scrapped or killed shell stays a wreck, 2026-11-11)
- Uplink Seat: a seat broken while its player is offline keeps charging (`occupant()` finds online players only); a seat gone without `onRemove` (ship deleted, `/clone`, maybe a Create contraption) keeps charging; a crash between the chunk save and the player file save can bring the charge back; copies of a seat share its id; the link keeps the seat's range and signal; the player is told nothing. Checked 2026-11-23, still so: `occupant()` searches online players only, `seatEnd` lives in the player's attachment while the seat's id is in its block's data, and `seatLost` changes only `seatEnd`; the crash case cannot be seen in code. (A broken Uplink Seat, i116, 2026-11-12)
- A body left on a parked ship through its Uplink rides it, but only its feet do: it keeps the facing it had when it left, so after the ship turns it wakes facing another way along the deck, and after the ship rolls or pitches it wakes standing up as the world is, not as the deck is (a big body on a ship turned over may wake in its hull; holding it to the deck again on waking would fix both). It wakes at rest, so a deck moving fast slides away under it. A link already open when this landed has no ship noted and stays where it was; a ship removed for good, or one rebuilt on the far side of the Atmospheric Portal (a new id), leaves the body at its last spot. That the body still stands on the ship when the link is made is tested through a link made at the end of its tick, not one that waits for a far shell's chunks. Checked 2026-11-23, still so: `carriedTo` keeps the yaw and pitch it had, `arrive` is a plain `teleportTo` at rest, and a ship that is gone or has a new id ends the ride. (A body left on a parked ship rides it, 2026-11-19, and its review)
- Drone takeover: an old copy a crash left on disk, in a chunk kept loaded, can work for up to a second before its owner's file is read (`DroneRows.stale`); a drone picked up just before a crash comes back beside the item; a seat's reach reads a row's place, which catches up with a working drone once a second, when it has left its chunk (`DroneRows.moved`, since drone-picker 2c part 1, 2026-11-17). Checked 2026-11-23: the old-copy and pickup claims are still so (`stale` is false while the owner is offline, so an old copy works for as long as its owner is away); the seat's reach changed as written. (Drone takeover PR 2b, 2026-11-17)

## Replicator, nanites and tools (`replicator/`, `nanite/`, `core/`, `salvage/`)

- Replicator jobs: a cancel in flight between a move's target and source (one tick) shifts the move one place too far; two jobs saved with the same id are told apart only by order; the 300 ms pause is shorter than a 500 ms double-click. Checked 2026-11-23, still so: `moveNamed` moves to `to + at - from`, `named` returns the first job with the id, and `CANCEL_GAP_MS` is 300. (Replicator jobs have ids, i186, 2026-11-13)
- Repair and salvage price from the cheapest recipe (`Wear.repairCost`, `Salvage.refundFor`), so a repriced part repairs for less dust and refunds less; until a Fabricator stands, the component price shown is one a new body can't pay. (Component reprice of the early tiers, 2026-11-16) (accepted)
- Blocks that keep items they can't read lose them when broken (logged; the Cargo Railgun's crate now carries them on whole, `aBrokenRailgunSendsWhatItKeptInItsCrate`; their goggles don't say so, the Fabricator's and the Blueprint Printer's do); a Relic Locker given a loot table later writes it over what it kept; no restart test (the tests use `saveCustomOnly`). Checked 2026-11-23: the Station Core, Relic Locker and Blueprint Printer still log them lost, a Relic Locker with a loot table still writes it over what it kept, and no restart test covers it; the Relay's and Uplink Seat's break paths were not traced. (Blocks keep the items they can't read, 2026-11-13)
- Respawn at a core uses the first free two-block spot next to it (`Tether.freeSpotNear`: above, then the sides, then below) without checking it is dark or enclosed (checked 2026-11-19). (Phases list)
- Once, queueing a kit did nothing (no job, no dust, no message) while single items queued; gone after a restart. Watch for it. (Phases list)
- The Bio Engine is gated only where the Replicator makes it; its other uses read the block. (First Green, i043, 2026-11-12) (accepted)
- The Fabricator's row for a recipe that takes a tag ("1 x Plate (you have 4)") counts every stand-in and does not say which item it will take; our own item is spent first since `pay-order` (idea `n1123d-pay-says-which`). (pay-order, 2026-11-23)
- A crafting job in the Fabricator (a vanilla or Create crafting recipe that takes a tag) picks its items by its own rule, not by the tag's order as our own recipes do. (pay-order, 2026-11-23)

## Machines and materials

- From afar, a container at the far end of a long Storage Link Cable run may stand outside the chunks the far screen keeps loaded, so it is not counted. Nothing is lost. (Far machine screens, the Fabricator from afar, 2026-11-17)
- The Storage Link Cable is not waterloggable (checked), and the containers on it are not exposed to CC (a computer uses the Fabricator's `getStorage()`). (Storage Link Cable, 2026-11-16)
- The Empty Schematic's Fabricator price is a placeholder. (Blueprints PR 2, 2026-11-15)
- Probe Launcher: the X and Z aim boxes show eight characters whole, so a coordinate past 9,999,999 either way (beyond the HUD's too-far-out line) still loses its sign while not being typed; `/vrphoto screen probe`'s made-up aim, -29,999,999, shows so. (probe-aim-boxes, 2026-11-18)
- A world saved before `tracker-load-capacity` (2026-11-23) keeps the stress its Solar Tracker networks had gained, one tracker's worth for each load of the world, until each tracker is picked up and placed again. (playtest-dyson-tier1, 2026-11-23)
- A block cannot be placed in open space: a right-click with Scaffold at nothing does nothing, so a build has to grow out from a rock or a machine, and the Scaffold's text does not say so (the owner's Later, `n1121b-place-in-space`; a second way: set it at arm's length). (playtest-dyson-tier1, 2026-11-23)
- The Spout casts a Quartz Wafer whenever its Depot is empty and it holds 250 mB of Liquid Silicon, so taking a half-made assembly off the Depot with an empty hand casts the silicon meant for its fill; a click with an item in hand swaps and keeps the Depot full (idea `n1123c-cast-wants-a-mold`). (playtest-dyson-tier1, 2026-11-23)
- A click on the middle of a Basin's side, or on a Deployer's filter slot, sets Create's filter and leaves the item in the hand, with nothing to say why; a Basin takes the item from its rim (idea `n1123c-filter-slot-hint`). (playtest-dyson-tier1, 2026-11-23)
- An assembled Launch Controller is hard to find: from the pad's side the camera is inside the model and Jade says "Launch Pad"; it is reached from behind, beside its shaft (idea `n1123c-pad-click-loads`). (playtest-dyson-tier1, 2026-11-23)
- `docs/recipes.md` gives a recipe that takes components at its price with them (the Launch Controller: 64/41/20/60 with 2 circuits and a power cell) and not its price for dust alone (90/65/20/70). (playtest-dyson-tier1, 2026-11-23)
- A belt cannot be fed by hand in deep space: Create's belt takes no item from a click, and an item let go over one is pushed out and drifts off for good, so a line starts from a container with a funnel; nothing of ours says so (idea `n1123d-belt-hand-feed`). (playtest-belt-line, 2026-11-23)
- A belt cannot reach the Launch Controller: its four sides are two ring blocks, the pad and its shaft, and nothing falls into its top; a funnel on the belt's last tile into a Hopper, into a second Hopper on the controller, works (idea `n1123d-controller-belt-input`). (playtest-belt-line, 2026-11-23)
- A Mechanical Mixer needs 30 RPM and a Solar Tracker gives 16: on a tracker alone it stands still and only goggles say why; a Large Cogwheel diagonal to it doubles the speed, and nothing of ours says so (idea `n1123d-mixer-speed-hint`). (playtest-belt-line, 2026-11-23)

## Black holes

- A body floating inside a ship the pull speeds up lags it: `ShipMotion.speedAt` averages 20 ticks, so at three edge radii it is about 5 b/s toward the far wall. Fix with Phase 5's orbit work. `ShipMotion.speedAt` still averages `LONG_TICKS` = 20 (checked 2026-11-19). (Black holes pull bodies, 2026-11-14)
- The framed path (a body in a ship's frame falls with the ship) has no GameTest. (Black holes pull bodies, 2026-11-14)
- Mobs, helper drones and parked shells are not pulled (items and storm rocks are, since `bh-pull-loose`), and their G-force meters leave the pull out: `BlackHoleGravity.pullLoose` pulls only what `#void_reclaimer:pulled_by_black_holes` names, and `GForceMeter` counts the pull for players alone (checked 2026-11-19). (Black holes pull bodies, 2026-11-14)
- When a vessel is taken every entity in the level is looked through, not only those near it. (bh-edge-aboard, 2026-11-14)
- A shell whose wake fails stays in the shell inside the edge, and the edge asks again and logs every tick (only on a broken save). (bh-edge-cross, 2026-11-14)
- The edge is judged at a body's or vessel's middle, so a Titan or a long ship is taken while its far end is still outside. (bh-edge-cross, bh-edge-ships, 2026-11-14)
- A player logged out aboard is not taken with the vessel: they come back where it was, with no ship. (bh-edge-ships, 2026-11-14)
- A Backup Core aboard a vessel that docks away (joins another ship) while its owner is offline: whether its block goes through `onRemove`, which writes the place down for the owner's next login (`CoresGone`), is not checked (Sable's side), so the entry may stay on the list. An owner who never returns keeps a small `CoresGone` row. Checked 2026-11-23: the only removal is still `CoresGone.without(owner)` at login; whether a docked-away block reaches `onRemove` is Sable's side, not shown by the code. (core-gone-offline, 2026-11-19)
- Railgun crates pass through a black hole (`#void_reclaimer:black_hole_ignores`): taking one needs the railgun's own removal path. (bh-edge-loose, 2026-11-14) (accepted)
- An entity in a ship's plot that the edge leaves alone has no GameTest (a plot lies where Sable puts it). (bh-edge-loose, 2026-11-14)
- Sable does split a vessel when a block in its middle breaks (seen in the wear drone test), so the inner band can cut through a hull with a narrow neck facing the hole; the tests tear from one end. No HUD row warns of the band: nothing under `client/` reads the tides (checked 2026-11-19). (A black hole's inner band, 2026-11-14)
- A datapack that sets every black hole kind's weight to 0 (or a region config change) makes every black hole vanish, found or not, its pull and edge with it. (Black holes Phase 3 PR 1, 2026-11-14)

## Block wear

- The restart test covers worn blocks in the world, not a vessel's blocks saved by Sable; a vessel taken apart again is not tested. (Block wear PR 1, 2026-11-17)
- Random ticks aboard a Sable vessel are not tested (whether Sable's plots random-tick is not checked). (Block wear PR 3a, 2026-11-17)
- Ghosts: a block that pops off when its support breaks (a torch, a door's top half) leaves no ghost; a ship through the Atmospheric Portal is a new vessel, so its ghosts stay behind; whether Sable's split keeps the vessel's id on the main hull is not measured; `Ghosts.of` reads every ghost of a vessel per call. Checked 2026-11-23: still so for the pop-offs, the portal and `Ghosts.of`; the Sable split is not shown by the code. (wear-ghosts, block wear PR 6a, 2026-11-18)
- `debug shipspeed` sets a vessel's speed in one tick, which reads as G: 200 blocks a second at once is 125 g for a tick, a load of 3.1 g, under `blockWear.gLimit` alone, but two such sets close together wear its blocks. (wear-g, 2026-11-18)
- G-force wear's "furthest" is from the centre of mass, not the spin's axis: on a spinning vessel a block far along the axis wears before one on the rim that feels more. (wear-g, 2026-11-18, accepted)
- A vessel's G-force load is not saved: one unloaded mid-turn starts again at none. (wear-g, 2026-11-18)
- The wear readout names a missing block from its id, so a Hull Plate reads "Hull plating": its lines are English made on the server, which knows no block's name (Running row `n1118c-wear-holo-lines`). (drone-waiting-for, 2026-11-18, seen in a client)

## CC: Tweaked

- An idle Helm (no pilot, script or parking hold) looks at no thruster, so `getThrusterCount`, `getTranslation`, `getRotation` and `getSupplies` read 0 until something flies it (a `fuel-gauge` beside an empty chair says none aboard); `getAcceleration` works its number out when asked, and velocity and spin are read each tick. Left for later by the owner's answer `t1117c-helm-count-unflown` ("leave the Helm as it is, the script asks again"); a patch that works them out when asked is drafted (Running Decisions row `n1119a-idle-helm-supplies`). (idle-helm-velocity, 2026-11-19)
- A docked vessel's kept `docked` end goes to the first computer listening at the Helm's new place (one on a wired modem could take it); a vessel let go again within 10 s leaves it to lapse unheard. (CC: a docked vessel hears `vr_autopilot_done`, 2026-11-12)
- `approachDock()`: a vessel that hangs more than a block from its waiting spot for good is never counted and waits without end. (CC: approachDock gives up after 30 s, 2026-11-12)

## Earth (`earth/`, `terraform/`)

- A crash can lose a Spire's sector claim: a level attachment saves only at an autosave or stop, so a pulse paid after the last autosave in a chunk that then unloaded has no claim after a crash, and a second tower there pays too. (Spire: a pulse holds its sector by a saved claim, the reviewer's finding 3, 2026-11-12)

## UI and HUD

- Three or more marks on one spot stack their labels, and the marks themselves still sit on top of each other. (HUD: marker labels keep apart, 2026-11-11)
- A label pushed under Jade's box at GUI 427 and 320 wide can land on Create's goggles tooltip, and a mark's label ("WRECK 97269 b") can sit on the goggles readout at small GUIs. (Checked 2026-11-23: labels still avoid only the claimed boxes (`HudKeepOut`: top centre, Jade, the pinned objective, the dust meter, the signal bars and map) and nothing claims Create's goggles box; `GogglesFit` only shrinks the readout, and Jade's box no longer drops to mid-screen since 2026-11-21, so the first case may be rarer. Only a test client shows whether either still happens.) (HUD: labels under Jade's box; the top-centre stack, 2026-11-11)
- In a crowded middle the placer stacks labels upward, so a label can stand far from its mark (GATE four lines up at 427 x 240). Keeping labels near their marks is a placer change. (`/vrphoto markers`, i160, 2026-11-12)
- The goggles readout's real size is not known, so a short readout shrinks on a small GUI as a long one does; Jade's own auto scale multiplies with ours. (HUD: goggles and Jade shrink, 2026-11-11)
- At 320 x 240 vanilla's one-row action bar meets the docking block under the crosshair near a clamp; `HudSlotsTest` allows that one row. Checked 2026-11-23, still so. (The action bar keeps off the HUD, 2026-11-14)
- The flight HUD right of the hotbar overlaps the first-person hand area slightly. Seen 2026-11-19 (`quick.sh hud`, a full Mech and a Drone holding a pickaxe, both with vanilla's first-person hand): only at GUI 480x270 and smaller do the speed and dampener lines reach the held item's handle; they are drawn over it and stay readable. (Phases list)
- All our sounds are placeholders (vanilla sounds) until the owner's audio, and none was heard in testing (the headless client has no audio): volume and pitch, the weak-signal warning and the Climate Shield's low-power sound want an ear. (Phases list; UI 6.5c, 2026-11-07; i023, 2026-11-12)
- A tool held on rock past its reach does nothing and says nothing: a Mech's hand reaches 5.5 blocks and the Mining Laser 16, the only cue is vanilla's block outline, and the Prospector's mark gives the distance to the ore, not to the face (idea `n1123d-out-of-reach-cue`). (playtest-belt-line, 2026-11-23)
- Two Ore Prospector labels sit on top of each other when their marks are close (Zinc and Quartz at one rock). (playtest-belt-line, 2026-11-23)
- The Dyson objective's bar counts tiers, not launches: "Dyson Sphere tier 1 of 2" stands at half with 1 satellite of 51, and "tier 2 of 3" reads 67% with no truss launched (idea `n1123d-objective-bar-launches`). (playtest-belt-line, 2026-11-23)

## Extension points and API

- An addon's tool module can't see the client's aim: `ToolModuleType.use` gets only `onBlock`, and `Modules.aim` is outside the api package. (Click rewind PR 2, 2026-11-13)
- `BodyParts.sections()` and `fittedModules()` are unmodifiable views over the body's own stacks; an addon could still change a stack (read-only is a javadoc rule). (Two api views, i189, 2026-11-12) (accepted)
- The workshop repo's `new-addon` skill (lines 40 to 42) still says four api types leak; none do now (`ApiReachesTest`). The owner's repo, not touched. (Two api views, i189, 2026-11-12)

## Tests and tools (GameTest harness, CI, scripts)

- The warm GameTest server does not reset statics with no stop listener, saved level data or a test's own statics, and a ship from an earlier run can live one tick; confirm a warm failure cold. (The warm server resets what a stop resets, 2026-11-11)
- The test client's player drifts about 1.4 b/s in `vrtest` whatever the dampener says; not explained. `debug still` hides it. Not seen on 2026-11-19: a fresh client in `vrtest` (w13), dampener on, read 0.0 b/s through about twenty minutes of looks; if it stays away, this line goes. (HUD: Jade's box shrinks; `debug still`, 2026-11-11)
- `quick.sh scale N` leaves JEI's item list where it was until the screen reopens, and `quick.sh scale 4` does nothing at 1280 x 720. (UI 4.2b, 2026-11-07; Probe screen, 2026-11-12)
- A level has one attractor, so a GameTest that sets one must stay beyond its reach (160 blocks for edge 8) from every other test. (A test black hole, 2026-11-08)
- `tools/fault.py`: in a chain of six faults the last passed as if the code were good, and was caught when run alone; cause not found. Until it is, a fault not caught in a chain is run again alone. Checked 2026-11-23, still open: the stale `.pyc` drop for tools, the no-fault baseline run and the datagen kind came in since the look of 2026-11-19, and none is about a fault missed in a chain. (A black hole's inner band, 2026-11-14. Not reproduced 2026-11-19: three unit faults in a row on one file, `core/RespawnCards.java`, were all caught; the fault missed on 2026-11-14 was a GameTest fault following another on its file, so the cause may lie in the GameTest path.)
- `debug use <pos>` runs only the server's half of a use, so a screen opened on the client alone shows nothing. (i174, 2026-11-12)
- `debug lookups` traps only `getChunk` (not `getChunkFuture`); a lookup re-run on the main thread for another thread is recorded only on return; its GameTest scans from the far end of Sable's plot region. (i019, 2026-11-13)
- `tools/ci_due.py` matches by words: `LevelChunk`/`ChunkAccess` named in a change and a datapack codec gaining a field both read as "due". (i019; ci_due counts a codec field, 2026-11-13) (accepted)
- Sable unloads a ship whose bounding box (axis-aligned in the world, so a turning ring's grows as it turns, to 1.41 times its half size; widened by a block) reaches a chunk that is not in block-ticking range. A spin-gravity ring about 90 blocks out to the end of a docked vessel has a box 114 to 115 blocks out a second after it docks (measured by the GameTest) and 127 at its widest, eight chunks: the `bigring` scene is unloaded, frozen, once it has turned far enough if fewer than eight chunks round its middle are loaded. Its GameTest lost the ring sixteen ticks after the last dock with six chunks forced and all of them loaded, and forces eight. The small ring's box, worked out and not measured, is about 71 blocks out at its widest, five chunks. Not seen in a client, where the player's simulation distance is usually more. (`big-ring`, 2026-11-23)
- `/vrphoto screen` pictures show one state each and their buttons do nothing. Every state a line is known for has a look since 2026-11-20 (`/vrphoto screen NAME STATE`, `vrphoto-state`, `known-state-looks-2`): the Backup Core's dark, full, short-of-dust and no-room lines, the Probe's Blind state and its six reasons, the Fabricator's idle and "Output full" lines and its empty Grid, and the Monolith's archive lines. (Screen tool parts 1 to 3, i072, 2026-11-12)
- The art page: commands for ticked rows are built by the template's JavaScript (mirrored by `pick_command`, so a reordered flag would not be seen); the intro's typed command is untested; the page was not opened in a browser. (The art page's builder, i188, 2026-11-12)
- The Aeronautics thruster tests that sometimes failed with a ship that never moved may or may not be cured; their failure message now shows the thruster's state. Watch. (Phases list)
- The railgun restart pair covers a Catcher short of charge, not a full one (`fits` false), which takes the same path. (A railgun restart pair, i115, 2026-11-13)
- A config file written before a default changed keeps the old value, since NeoForge leaves a value already in the file: the spin numbers (2026-11-10), `coreChestSlots` and `coreChestMaxSlots` (2026-11-12), `veinRicherMost` (2026-11-16), `dockReach` and `dockMostSpeed` (2026-11-21). The owner's run directory may have old ones. Since config-stale (n1118c-config-stale) the log names each such value with a warning when the file loads, and `ConfigStale.changed` lists the old defaults. (scene boots; core-chest-512; richer veins, n1116v-amount)
- A Mech's camera sits about 3.2 blocks above its feet and moves with pitch, while the server's eye anchor is at 1.94: `execute anchored eyes ... facing` aims about 1.3 low and a `/tp` pitch is guesswork, so click with `debug use`. `/vrphoto shot` enters photo mode: keys sent after it move the photo camera until `/vrphoto exit` (idea `n1123c-debug-look`). (playtest-dyson-tier1, 2026-11-23)

## Still to look at in a running game

Not bugs: things built and tested but never seen, felt or heard in a client. Each closes with a look (`tools/client-test/quick.sh`, the `client-test` skill, `docs/debug-commands.md`).

- The mouse's feel in a Shuttle and a Titan, and the third-person view. (Flight: the mouse turns a big body, 2026-11-09)
- A lap walked round an asteroid: the camera should not hitch at a rock's edge (`keepLook`'s client side has no test). (The player's lap round an asteroid, 2026-11-11)
- A crew member standing on a hull through the portal lands on loose blocks under Earth's gravity. (A ship the far side can't assemble, 2026-11-11)
- How long a 512-stress pylon takes to charge a world's first Receiver. (i009, 2026-11-12)
- A body's Hypertube trip: Create: Hypertubes is not in the dev run (`compat/hypertube` is soft compat), so it can't be looked at in the test client. (i028, 2026-11-12)
- A survival run with nothing stood in by command: hand-placed rigs, the brass chain mixed and pressed, redstone found. (survival-run-starship, 2026-11-22)

## Fixed since (for the record)

Each line: the issue, then what fixed it.

### World, flight, HUD and screens
- The top centre band ignored the map at the top right: `top-centre-wrap` (b892f8b34).
- The top left corner assumed the four built-in dust kinds: "The top left corner fits a datapack's extra dust kinds" (2026-11-15).
- Markers of different kinds put labels over each other: `hud-labels-apart` (7b8e7ce6d).
- Jade's box drew over the dust readout; WRECK labels sat on the dust meter: `ui-hud-keepout` (b51db3bc5).
- Marker labels drew over Jade's box at small GUIs: `labels-clear-of-jade` (21ef19e89).
- The tool module's name was cut right of the hotbar: `tool-name-short` (4a2a96b32).
- The assembly view's change box ran past the view's edge: `change-box-stacks` (fd38b9454).
- The inventory's empty band under the tab bar: `ui-kit-panels` (f73259587).
- JEI's Fabricator category drew dust costs as plain squares: 7969eb98e (`DustCostRow`).
- Coming back from JEI, the Body tab lost its chosen socket: `BodyPanel.keepPlace` (2026-11-08).
- The Monolith screen was never opened in a client: `/vrphoto screen monolith`.
- A long action-bar line ran across the pilot HUD: `action-bar-clearance` (04269f864).
- The milestone toast was never caught on screen: seen in the busy-HUD sweep (2026-11-15).
- Box tests used JOML's broken `Quaterniond.rotationX`: `fix-joml-rotation-x` (b1fa0851d).
- The Shell Picker clipped long rows and showed raw dimension ids: `shell-picker-fit` (9d985c268).
- Most screens had no `/vrphoto screen` opener, and nothing failed for a new one: the screen tool PRs (i072) and `DebugScreensTest.everyScreenHasAnOpenerOrAReasonItHasNone`.
- An entry taken out of `DebugScreens.ENTRIES` was not caught: `debug-screens-entries` (87cc650c7).
- The Artificial Mass energy line ran past its frame: `mass-energy-fit` (d393de7e7).
- The Artificial Mass screen did not show the gravity it stands in, and its line was never looked at: `mass-screen-direction` (5d1cd2699), seen 2026-11-15.
- `debug crash` was never typed in a game: seen 2026-11-15.
- The Probe Launcher's Range data slot could wrap past 32,767: 22528e9b1 (`ProbeMath.slotRange`).
- The Probe Launcher's pictures were seen at 427 x 240 only: client checks of 2026-11-15 at eight sizes.
- `/vr dust locate` (and the hum, pulse and EDGE marker) measured clouds in the field's own space near a black hole: `bh3-bend-edge` (61d38c235), `bh3-bend-hum` (6c60441e7), `dust-locate-seen` (c71f2cc57).
- The death screen line and black hole HUD rows were never looked at: seen 2026-11-14 and 2026-11-15.
- A seven-digit shell distance would clip its Shell Picker row: the rows are `KitButton`s, which shrink a long label to three quarters and then cut it with a tooltip (the owner's answer of 2026-11-15, idea 5; checked 2026-11-18).

### Body, flight and held bodies
- A big body's hit boxes did not roll: `heading-roll-boxes` (68c9a4793).
- The body model did not roll in third person: `body-model-roll` (4b75de7b3).
- Landing or sitting dropped the roll at once: `flight-settle`, held bodies 2.11 (f0681c555).
- The plain Mech preset's Mk I core couldn't run its tier 2 limbs: the Mech chassis declares its basic body in data (79b8bdfd, i022).
- The client heard its exact up only when its hold started: the client works out its own up (2026-11-08, `held-exact-up.md`).
- A body resumed inside a block placed while it was away: `held-resume-in-block` (9dd7b239a, `ResumeLift`).
- A held player could be free on its own client at login: `held-login-self` (17ac0bc0a, `PendingHold`).
- A held body deep in a world block was pushed twice per claim: `held-push-once` (64ba3d714).
- Raycasts started at the world-upright eye on a wall: `held-eye-box`, held bodies 2.5 (e06dbc779).
- The camera drew the world-upright view in a frame: `held-camera`, held bodies 2.3 (291af151f).
- A Mech held after flying stayed a flyer: `held-engage-frame`, held bodies 2.9c (e08e6a718).
- A leaning body's draw, crosshair and look went by the axis: held bodies 3.2d part 2 (2026-11-09).
- `liftClear` off the axis and the turned-square wall check had no tests: `lift-off-axis` (0b64f1206), `wall-check-turned` (a37df3c93).
- A Mech half a block over the floor was not taken by its boots: `boots-pull-in` (ca3831883).
- No test of the field-to-boots handover or the drain: `boots-handover` (6f9a09cd0).
- A parked big body's heading and flying boxes did not follow its frame: `park-heading` (fcef55619).
- No GameTest of a body at a field's edge (`parkLift`): a test of 2026-11-15.
- Spin gravity: a body on thrusters did not feel it: `spin-gravity-client` (0b90cbd3a).
- Spin gravity: nothing was held by it: `spin-gravity-hold` (6b42ac5ea).
- Spin gravity was never seen in a client, and no command spun a ship: `scene-boots` (23cf72378), `debug-spin` (f3d2ab347).
- A spin's hold could not be told from a field's in `debug held`: `debug-held-spin-look` (14e9f3f73).
- A rock mined hollow still pulled, and no HUD line showed gravity: `gravity-mined` (3432024ff), `hollow-rock-ends` (47dac8714), the GRAV line (held bodies 3.4 part three).
- Gravity was set when an entity joined a level, not by place: gravity fields by place (held bodies 3.4).
- A mob walking off a ledge in a ship drove it: `landing-pull` (3c283e6cb).
- No test of a braking mob or a `BodyHost`'s mass: the tests of 2026-11-15.
- No test that a fall from rest only wakes the deck: `held-drop-loop` (0c46e98c4).
- Sand standing in zero-G stayed held when a field lit round it, and the full CI went red on it: `falling-retick` (70edb9d9d); the full CI has been green since (9020874e0, f401429c0, df63daaa1, b4c0891cc).
- A body's stuck-in-blocks guards (held frame, carried, creative, flight record) had no tests: `BodyHarmGameTests`, `body-harm-held-test` (eb69f15b1).
- The HUD turned red on a crash spike G-force did not harm: `gforce-crash`, G-force 3c (424949e0d).
- The Colossus at scale 5 had not been seen in a client (its model, the Assembly view, the third-person camera): its model in the T14's `t14-ui-sweep-1120`, the rest in `colossus-camera-look` (2026-11-20).

### Gravity blocks and stations
- A sneaking wrench no longer picked the Gravity Generator up: the wrench no longer swaps the shape (2026-11-15, `aScreenSetsTheGenerator`).
- The debug gravity overlay drew a box field as a sphere: 2026-11-14.
- No GameTest drove the generator's CC box functions: `theGravityGeneratorIsAPeripheral` (2026-11-15); the wrench half is moot.
- No readout showed what pulls a vessel: `mass-goggles-cost` (f2faaa780), the goggles give the pull's direction.
- The Artificial Mass block was not an extension point: `mass-api` (76abbf66a, `api.gravity.PulledMass`).
- `ourScreensStayOpenAboardAStation` lacked the gravity blocks and the Anchor: 2026-11-15.
- The Anchor's reserve and switch showed only through CC; its status line went to the action bar; the page text was tight: Station Anchor A2 part three (2026-11-12).
- The Anchor's "Holding" state was never seen: `anchor-title-fit` (e816588b5).
- The Anchor's amber line ignored `station.anchorLowReserve`: 2026-11-15.
- The Anchor's low-reserve toast said seconds only: `anchor-toast-time` (790a8ecb9).
- A station's cut name was shown whole nowhere on its screen: 2026-11-15.
- No restart test for the Anchor's reserve and switch: `anchor-restart` (a8647f055).
- No test of a broken Anchor, a station set down, two Anchors, or the upkeep over the limit: `anchor-broken-test` (e1d705ff1), `anchor-over-limit-test` (adc2c1f8a).
- Helper Drones were never tested at the Anchor's chest: `drone-anchor-chest` (4db22791f).
- An Anchor held any ship, then a station lost its hold when its assembling Anchor broke: "Station Anchor: it holds any station" (2026-11-12, `StationAssembly.isStation`).
- The Station Core's page buttons drew live for a spectator: `core-spectator-pages` (3a57f2fdc).
- The Station Core dropped unknown ids from `more_items` on load: `keep-unread-items` (0b8b95ccf, `SavedStacks`).
- Link and railgun reads were lenient (`keep-unread-reads`): d438c04bf.
- A wired plate sent the client nothing (goggles read 0 FE): `plate-goggles-sync` (879d8b3f8).
- Every wired plate of one height stepped on the same tick: `step-phase-spread` (13273b095).
- The goggles' "Colour:" line of a ship light had no test: `HullGameTests.aDyeColoursAShipLight` (2026-11-14).
- A panel under a ship's hull read full sky light: "A ship overhead shades panels and trackers" (2026-11-08).
- The Helm's holds did not always settle: Helm holds fixes 1 to 3 (2026-11-10).
- The Helm's goggles and readout left Propulsion's thrusters out: `propulsion-goggles` (b18d8eafe), `propulsion-readout` (382efa1a4).
- A taken Propulsion thruster kept its last input while its Helm stopped: `dead-man` (33b946fda).
- The Titan's join put the whole at the saucer's feet, into the deck: `titan-join-place` (123cb8912).

### Ships, tugs, blueprints and black holes
- A towed rock could be mined, and the tug told no event: `asteroid-tug-mining` (8171d1d3c).
- A rock or kept rock whose ship was removed held its tug or clamp for ever: `tug-gone-rocks` (b660ce633).
- No test dug a held rock with a turtle: `turtle-towed-rock` (7dc22fa63).
- A rock on a ship turned over 10 degrees could not be docked: Asteroid tug PR 4 (a clamp keeps it as a ship).
- No event when a clamp kept or let go of a rock: `RockKeptEvent` (2026-11-13, n1113z-clamp-keep-event).
- Through the portal a tug or clamp kept its rock's id: `tug-portal-rocks` (a4994c72b).
- `RockTowEvent.LetGo` could not say why: `tug-letgo-reason` (5da1633ea).
- Create's client took every click with a schematic, so the printer could not be loaded by hand: `blueprint-printer-click` (dcbee704d).
- The printer read done near unloaded cells, and "no power" when done: `printer-done-unpowered` (a64db7b49).
- The Empty Schematic could not be made in space: `empty-schematic-recipe` (7d3a808e2).
- The Swarm printed only from a click in empty space: `swarm-schematic-click` (3636ede78).
- The first deployed schematic carried was the one printed: `schematic-in-reach` (ebb375242).
- A schematic whose file was gone was read on every use: `schematic-gone-file` (a24d887cb).
- The Shield Pylon's Ponder scene had no pump: `pylon-pump` (b494cbbfc).
- Nanites, ghost prints and fragments were not rewound on a fast ship: `click-rewind-nanites` (83b4f58c6), `click-rewind-ghosts` (22d5ac235), `click-rewind-fragments` (ed810d017).
- The Swarm's outline aboard a ship was drawn at plot coordinates: the fix of 2026-11-14 (through the ship's pose).
- A print from off a fast ship measured reach with no rewind: `print-rewind` (53ade76f8).
- Near a ghost, a block that answers only some items counted as used: `ghost-click-tags` (2b6c6f519, block tags decide).
- The black hole edge took nothing, killed no body, and the HUD marked no point of no return: `bh-edge` (fdc2e5b65), `bh-edge-cross` (a527f432a), `bh-edge-ships` (61bb842a1), `bh-edge-loose` (249120ce3), `client/hud/BlackHoleHudLine`.
- Things aboard a vessel were judged by their own crossing, and parked shells, mobs and items aboard were left behind: `bh-edge-aboard` (6fc359fa9).
- Loose items and storm rocks were not pulled: `bh-pull-loose` (829caa6d0).
- A body away from a Helm had no warning, and the no-return line was the starter Drone's: the body's black hole row (2026-11-14), `bh-pilot-no-return` (d96babc45).
- Dust clouds did not bend toward a black hole: `bh3-dust-bend` (c14b6b581).
- An item on a vessel's deck and the mount, mirror and carried cases had no edge tests: `anItemOnAVesselsDeckIsLeftToItsVessel`, `whatTheEdgeLeavesAloneIsNotTaken` (2026-11-14).
- The relay map on a ship was drawn in world axes: 2026-11-14.
- The client drew every ship as a gold dot over a contact map: `HoloDisplay.takesClientDots` (2026-11-14).
- No test that a vessel holding others is green on a real contact map: `contact-map-holding` (5980e9573).
- Block wear had no worn art, and nothing in play wore a block: block wear PRs 2, 3 and 4a to 4d (2026-11-17, 2026-11-18).

### Remote control, CC and Earth
- `link census` did not count Fabricators: `census-fabricators` (67b1afe6f, i192).
- No test drove a lost shell's wake across two dimensions with an item job: `lost-shell-visited` (d5573e2e1).
- The test computers were stand-ins, never a real CC restart: `real-dock-restart` (2adab61e4).
- n1112l's untested ends (`pilot` from a script's own call, two Helms by a clamp, a Helm on no ship, a gone Helm): the tests of 2026-11-15.
- No GameTest set `helmHoldArrived` or `helmHoldDamping` live: `hold-numbers-live` (175a5db5a).
- `approachDock()`'s count reset and renewal, `refused`, `out_of_range`, a turned or drifting station, a command cleared a tick before, and a second clamp in range had no tests: the dock tests of 2026-11-14 and 2026-11-15 (`cleared-before-dock` 607947856, `station-turned-dock` db2e4c9fd, `second-clamp` 4fbee278e).
- A Spire pulsing in an unloaded chunk was not seen, so a second tower could pay: `spire-sector-claim` (88e0bd2ed).
- No GameTest of a chunk unload taking a tower off the Planetary Grid: `spire-chunk-unload` (a54e8e02c).
- Helper drones serving chests on ships or in another dimension was an open call: answered and built 2026-11-13 (`helper/ShipLink`; links keep their dimension, `docs/design/plans.md`).

### Tests and tools
- `removingTheShipUnseatsThePilotInTheWorld` failed once: a run starts with no ships from the last one (2026-11-09).
- `tools/gametest.sh` warned "did not exit within 40 s" on healthy runs: the limit is 60 s (i025).
- The Aeronautics suite's JVM crashes: explained in `docs/machine.md` (faulty RAM on the old PC).
- The api leaked `BodyData`, `BodyStats`, `DustData` and `OnlineSystems.Kind`: i189's api views, then c70d3bbfe (`BodyStats` into the api) and `api.body.SystemKind`; `ApiReachesTest` lists none.
- The two refunds after a failed `pool.take` in `StorageCrafting.craft` and `queueTree` had no test: `FabricatorComputerEnergyGameTests.aJobRefusedAtItsItemsGivesTheEnergyAndTheDustBack` (9100e1708, 2026-11-14) covers both; the line was found stale on 2026-11-19.
