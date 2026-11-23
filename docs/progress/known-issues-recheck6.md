
## Twenty-nine known issues in "Body", "Ships and stations" and "Held bodies" read against today's code (2026-11-23, `known-issues-recheck6`)
Sixth step of the known-issues sweep of `docs/known-issues.md` (after `known-issues-recheck` to `known-issues-recheck5`). Nothing in the game changed.

The lines of the G-force and body section (63 to 74, 82) and of "Ships and stations" (the Station Anchor, Core, hull, blueprint, tug, jump, Replicator and First Green lines, 84 to 130) with no date of 2026-11-23 and a claim the code can show were split between two read-only agents, asked what the code does today and not whether the line is right, with file and line for each claim. Line 32 ("Held bodies", a walk-speed window) waited for `world-sweep-step` and was read by hand. I spot-checked the verdicts that changed a line: `crash.wearsFirst` (off by default, 5002525f4) and `aCrashTakesAFreshBodysHealthAtOnce`, 228fa3314 for the Colossus, `GForceMeter.onTeleport` and `aTeleportReadsNothing`, `hud.gogglesAtHelm` in `ClientConfig` (d81725980), `Jumps.cancel` setting `RESTS` (b0a0f2261), the missing `canTurn` in `StationAnchorScreen`, and Sable 2.0.6's `ServerLevelPlot.BLOCK_STATE_CODEC` read with `javap`.

- **Still so, 22 lines (dated, text kept; 68 gains a clause):** the bunched moves of the G-force meter (64), horse, llama and camel mounts, a big body stuck in a block (now said for a Ship, Shuttle or Titan; a Colossus is moved out since 228fa3314), the one-dock rule and the dock's format, an undock's throw and its missing event, a dock's frame and a dock off a deck, the speed a dock compares, the culling margin, the helm's turn at the cap, the Anchor's step-count price, its chest's slots, a spectator's page on the Core chest, the collecting flag and the Sable jars (now Propulsion's too), a Hull Battery's share, the Schematic's hand, the tug's yaw, creative and fire, repair and refund prices, the respawn spot, the Bio Engine's gate, and the walk-speed window of held moves (line 32).
- **Changed, 6 lines:**
  - 63: only a `/tp` of a ship reads as flight; a `/tp` of the body itself is caught by `GForceMeter.onTeleport`.
  - 65 and 66: by default a crash takes health at once and wears nothing (`crash.wearsFirst` off since 5002525f4), so the owed-health and wear claims hold only with it on; a winch pull's G-force is held to what the body's own flight can read.
  - 84: the goggles readout at the Helm has a client option, `hud.gogglesAtHelm`, since d81725980.
  - 100: Sable's plot reads a ship's blocks with the chunk codec, so an old lamp should load white; still no test loads one through Sable.
  - 112: a cancelled spool now rests a spool's length (b0a0f2261, `JumpRefusal.RESTING`), so a start-and-cancel loop holds the far end only part of the time; a spool stopped by any other refusal sets no rest.
- **Cannot tell from code, 1 line (noted):** line 129 (once, a kit queued nothing). The server shows a message for every refusal, so it points at the client or a lost packet; kits queue in the tests. The third claim of line 67 (a mob landing on a Sable deck) depends on how Sable lands entities.

Seen to fail: nothing to fail, docs only.

Client look: not applicable, nothing built.

## Ideas for the owner
From the agents' reads; none built.
- (t1123b-gforce-refused-hurt-test) **A GameTest where a listener cancels the `fly_into_wall` hurt in `GForceBodyHarm.pay`.** It would pin the "a refused hurt is lost" line, which no test shows.
- (t1123b-dock-on-deck-test) **A GameTest that undocks a Drone from a Mech parked on a `HeldDecks` deck.** No GameTest docks or undocks on a deck, so the line about the frame and the hold is read from code only.
- (t1123b-body-format-guard) **Log, or refuse, a body saved with a `FORMAT` newer than the game's.** `BodyData` reads `docked` only since format 2 and nothing guards a newer one; a saved format, so the owner's call.
- (t1123b-colossus-stuck-test) **A GameTest for a Colossus stuck in a placed block**, which is moved out by its vanilla box since 228fa3314 and has no test.
- (t1123b-ship-stuck-in-blocks) **A Ship, Shuttle or Titan stuck in a placed block cannot be freed:** `checkOverlap` sends it back to where it last stood clear, the same spot, and `BodyHarm.relieve` skips it. An owner question: free it by the nearest clear spot, or leave it as the line says.
- (t1123b-helm-cap-turn-test) **A `ThrustAllocatorTest` case with a nonzero turn at the cap.** Every cap test passes no turn, so the turn on top of the capped keys is untested.
- (t1123b-gforce-ship-tp-event) **Nothing hears a ship's teleport,** so the bodies it carries read the jump as flight (line 63). A `Sable` hook or a check in `GForceTrack` for a carried body's whole-ship move.
- (t1123b-anchor-moved-missed-test) **An aero GameTest that writes an `AnchorMissed` line, copies the Anchor's block entity with `saveWithFullMetadata` to another place and sets the old one to air**, which would show the lost line (line 93) cheaply.
- (t1123b-anchor-spectator-pages) **The Station Anchor's chest screen draws a spectator's page buttons as active** (`StationAnchorScreen.render`), while the server drops their presses; reusing `StationCoreScreen.canTurn` there is a one-line fix (84c630671 did it for the Core). Changes what a player sees.
- (t1123b-old-lamp-sable-test) **An aero GameTest that writes an old-format lamp into a ship's saved plot tag and reloads it**, to close the Sable part of line 100.
- (t1123b-jump-rest-on-stop) **Only `Jumps.cancel` sets a rest; `stop` does not,** so a spool stopped by a Mag Clamp or a tug taking hold can start again at once (and `RESTS` is not saved). If the owner wants the loader fully shut, put the rest in `stop`.
- (t1123b-replicate-press-log) **A debug log line when the Replicate button is pressed while `canReplicate` is false, or when a `QUEUE` payload arrives,** so a silent kit (line 129) shows which side dropped it.
- (t1123b-anchor-step-count-test) **A GameTest that runs one held station's steady push at two physics-step counts per tick** and compares the reserve it costs; the line says the price changes with the steps, which is read from the code.
