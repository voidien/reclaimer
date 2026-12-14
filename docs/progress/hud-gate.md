## HUD: pieces wait for the HUD Link (2026-12-14, hud-gate)
- PR 4 of the HUD Link plan (`docs/design/ui.md`, "HUD Link"; the owner's rule of 2026-12-14: "there is no waypoint system or not a complete HUD until you can unlock this"). Until a working core of the body carries a HUD Link, the HUD shows only health, energy, the dust meter, the hints and boot, the danger warnings and every fitted sensor's own display; the rest waits.
- `client/hud/HudGate`: the table of every HUD screen piece (shown, waits, or a cluster in part) and of every line inside the clusters, and `complete()`, from the local player's synced body (`HudLink.fitted`), worked out again only when the synced body changes, so the render path does not allocate (the review's warning on a docked body). `HiddenLayers.hides` asks `HudGate.waits`, so a waiting layer is cancelled as a hidden one is (the pinned objective's and the clusters' clear-ups included); the body's cluster leaves out the flight readouts (the flight line still shows when it warns) and the tool line, and the vessel's cluster the pilot's rows and the gravity felt. At a Helm before the Link the body's own black hole row warns in the pilot's rows' place.
- The table, in `docs/design/ui.md` under "HUD Link" (`HudGateTest` holds it):

| Piece (HUD screen id) | Before the Link |
|---|---|
| `player_health` (health), `food_level` (energy cells), `dust_meter` | Shown |
| `hint`, `boot` | Shown |
| `falling` (FALLING), `g_force_edge`, `link_static` | Shown: warnings and effects |
| `dust_sensor`, `gravimeter`, `ore_prospector`, `relic_scanner`, `signal_mapper`, `swarm_status`, `wreck_finder`, `rock_markers` | Shown: a fitted sensor's own display |
| `top_centre` | Shown: every line is a warning or a sensor's |
| `bottom_left` | In part: the flight line only when it warns; dampener/hover, speed, speed limit, afterburner and the tool line wait; the dust meter and the warning band show |
| `right_of_hotbar` | In part: the pilot's rows and the gravity felt wait; the ring-stop warning and the orbit camera's line show |
| `toggle_icons`, `held_down`, `pilot`, `flight` (nose marker) | Waits |
| `prograde`, `docking`, `orbit_burn`, `planetary_grid` | Waits |
| `death_marker`, `black_hole_marks`, `station_markers`, `pinned_blocks`, `way_home` | Waits |
| `pinned_objective`, `signal_bars`, `experience_bar` (capacity bar) | Waits |
| Vanilla's own and other mods' layers | Never gated |

- Config `hud.needsLink` (main config, new section `hud`, true by default): false shows the whole HUD from the start. It is in the main config, which `ConfigSync` already sends every player who does not own the world (login and reload), so the client obeys the server's switch, not its own file's; no payload, and the network protocol stays as it was.
- The HUD screen (Shift+F6): a waiting piece reads "Locked" with the tip "Needs a HUD Link: fit one in your body's core to show this.", and its button does nothing; a cluster with waiting lines adds "Some of its lines need a HUD Link." to its tip. The HUD modes (F6) and `hud.hiddenLayers` act on what shows, as before.
- Debug: `/vrclient hudgate` (`client/debug/HudGateCheck`): the switch and whose value it is, whether the core carries a Link as the client sees it, and what waits (`docs/debug-commands.md`).
- No hint for a Link carried but not fitted: hints are the server's (`hint/`, a condition type per trigger), so it would be a new hint condition and server rule; left for `hud-link-fit` or later (row n1214f-da-gate-hint).
- CC: none.
- Tests: `HudGateTest` (every screen piece on exactly one side; the waiting pieces and the in-part clusters are the owner's list; the meters, hints, warnings and sensors never wait, vanilla's and other mods' never gated; a waiting piece shows once complete; each cluster line decided; complete with a Link or the switch off; the debug report), `ConfigSyncGameTests.theHudLinkSwitchIsSentWithTheServersConfig` (the config sent to players carries `hud.needsLink` with the server's live value). That a synced body counts its Link is `hud-link-item`'s `HudLinkGameTests`; no GameTest drives `HudGate.complete()` itself, which reads the client's player.
- Client look: in the test client, a Mech with the full preset in the arena (shots in `~/Projects/reclaimer-audit/cc-owner-thrusters-1214/hud-gate/`). With no Link (`hud-before-after.png`, top; `cluster-fly-before-after.png`, left): health, the energy cells, the dust meter, the warning band's THRUSTERS OFF, the Dust Sensor's top line and the hint card; no pinned objective, no toggle icons, no tool line, no capacity bar, and flying, no speed or dampener lines. After `body hudlink Dev fit` (bottom; right): the First Dust objective, the toggle icons, the Mechanical Drill line, the capacity bar and, flying, the speed and DAMPENER lines are back, laid out as before. Shift+F6 with no Link (`hud-screen-locked.png`, `hud-screen-tip.png`): the waiting pieces read a dim "Locked" and the tip "Needs a HUD Link: fit one in your body's core to show this."; the rest still Shown. `/vrclient hudgate` listed the same pieces. The gate only takes pieces away, so the crowded layout with the Link is main's.

## Decisions pending (for the owner)
- (n1214f-da-gate-toggles) The body's toggle icons (thrusters, dampener, orbit camera, black hole marks) wait for the Link. Why: they are a readout of switches, not a meter or a warning, and the rule says everything else waits. Keep or Undo it.
- (n1214f-da-gate-flight-warning) Before the Link the flight line still shows when it warns (THRUSTERS OFFLINE for no power, no thrusters, falling, falling fast, too heavy); the dampener or hover line, the speed, the speed limit and the afterburner wait. Why: low energy and falling are danger warnings, which the rule keeps. Keep or Undo it.
- (n1214f-da-gate-orbital-panel) The Orbital Computer's panel in the warning band shows without the Link, while the orbit-burn mark waits. Why: the panel is the Gravimeter's upgrade, a fitted sensor's own display, and it carries a warning; the burn mark is on the owner's list. Keep or Undo it.
- (n1214f-da-gate-gravity) The gravity felt (GRAV 0.2 g, and DOWN or BOOTS while a frame holds the body) waits; the ring-stop warning shows. Why: the gravity row is a readout; the ring stop is a danger warning. Keep or Undo it.
- (n1214f-da-gate-orbit-camera) The orbit camera's "ORBIT: O to stop" line shows without the Link. Why: it says why the mouse swings the camera, a hint about a key a new player may press by chance. Keep or Undo it.
- (n1214f-da-gate-helm-black-hole) At a Helm before the Link the pilot's rows wait and the body's own black hole row shows in the warning band in their place. Why: the black hole's pull is a danger warning, and the pilot's rows are a readout on the owner's list. Keep or Undo it.
- (n1214f-da-gate-rocks) The rock marks show without the Link, the watch drones' marks of rocks on course for a pad as well as the Storm Scanner's. Why: both are danger warnings, in one layer. Keep or Undo it.
- (n1214f-da-gate-locked) The HUD screen shows a waiting piece as "Locked" with the tip "Needs a HUD Link: fit one in your body's core to show this.", and its button can't be pressed. Why: the button is 52 px wide, too narrow for "Needs a HUD Link"; the tip carries it. Keep or Undo it.
- (n1214f-da-gate-creative) The gate holds in every game mode, creative and spectator too. Why: the owner's rule names no exception; `hud.needsLink` false or the debug command fits a Link for testing. Keep or Undo it.
- (n1214f-da-gate-drone-body) While the player flies a drone body (whose own core takes no Link) the HUD waits, as for any body without a Link. Why: the gate reads the body the player is in. Keep or Undo it.
- (n1214f-da-gate-hint) No hint for a Link carried but not fitted. Why: hints are the server's, each from a hint condition, so it needs a new server rule; the Body tab's socket (`hud-link-fit`) is where a player meets it. Keep or Undo it.
- (n1214f-da-gate-debug) `/vrclient hudgate`, read only. Why: says why a piece is missing without reading pixels. Keep or Undo it.
