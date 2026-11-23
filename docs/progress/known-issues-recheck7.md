
## Twenty-four known issues in the CC, HUD, api and test-tool sections read against today's code (2026-11-23, `known-issues-recheck7`)
Seventh and last step of the known-issues sweep of `docs/known-issues.md` (after `known-issues-recheck` to `known-issues-recheck6`). Nothing in the game changed.

The lines of the CC: Tweaked, HUD, api, test-tool and config sections (177 to 219 of the file as it was this morning) with no date of 2026-11-23 and a claim the code can show were split between two read-only agents, asked what the code does today and not whether the line is right, with file and line for each claim. The lines written today (`pay-order`, `playtest-*`, `big-ring`) and the section "Still to look at in a running game", which needs a game, were left out. I spot-checked the verdicts that changed a line: `WarmRuns.onBegin` and its three users (801bf35a7), the parked-at-rest branch of `HelmBlockEntity`'s tick that reads 0 thrusters, the old and new value of each default named under the config line (`git show` of 9c167d0b7, 98e35f375, 20e4493fc, e4d3bdf2c, 44c69492d, e92293850, 17832e330, f5dca71c2 and c9e8eb88b against `Config`), the two `ci_due.py` narrowings (1718a07f4, 4ffccdd90), `DebugScreens`' `FAKE_ID` and its class comment, and the text `test_the_template_prints_what_python_built_and_builds_nothing_itself` pins in the art page's template.

- **Still so, 17 lines (dated, text kept):** the idle Helm's zero counts, the docked end's listener and its 10 s lapse, `approachDock()` waiting without end, the Spire claim lost in a crash, the label stacks and the far label, the goggles' size and Jade, the placeholder sounds, the addon tool module's aim, the api's unmodifiable views, the one attractor of a level, `debug use`'s server half, the lookup trap's `getChunk`, `ci_due.py`'s words (with two narrowings since: 1718a07f4 and 4ffccdd90), the thruster tests' failure log, the railgun restart pair's uncharged Catcher, and `/vrphoto scale`.
- **Changed, 4 lines:**
  - 206: a test can register a reset that runs as each warm run begins, `WarmRuns.onBegin` (801bf35a7), so the line says "unless it registers" it.
  - 215: the `/vrphoto screen` buttons do not "do nothing": clicks in the made-up menus reach no real menu, but an order button still sends its order (the server turns it down), and the `replicator`, `journal`, `codex` and `body` entries open the real screen on the player's real state, whose buttons act. It was so from the first commit; the line was loose.
  - 216: a test does pin the template's `--method` and `--asset` text, so "a reordered flag would not be seen" was wrong; what no test sees is the script running.
  - 219: the listed defaults are exactly what `ConfigStale.changed` holds, but twelve more options' defaults changed since 2026-11-10 and an old file keeps them with no warning (listed on the line).
- **Cannot tell from code, 3 lines (noted):** whether the flight HUD's stack overlaps the first-person hand (192, an on-screen fact), the workshop repo's `new-addon` skill (202, not in this checkout; the api half holds), and the test client's 1.4 b/s drift (207, a client-run fact).

Seen to fail: nothing to fail, docs only.

Client look: not applicable, nothing built.

## Ideas for the owner
From the agents' reads; none built.
- (t1123b-config-stale-fill) **Put the eleven numeric defaults of line 219 into `ConfigStale.changed`.** The recheck2 idea `t1123b-config-stale-pair` (a test pairing each changed default with `ConfigStale`) now has its first list: `massFeBase`, `massFePerMass`, `padFeBuffer`, `pylonStress`, both `heightRange`, `tugMostBlocks`, `vesselSpeed`, `dustCollectorTurtleScoop`, `cableBlocks` and `crashStageStep`; `wearsFirst` is a boolean, which `Changed` takes no type for. Game code, and a log warning for an old file, so the owner's call.
- (t1123b-idle-helm-parked-rest) **When the drafted patch `n1119a-idle-helm-supplies` lands, it should cover the parked-at-rest branch of `HelmBlockEntity`'s tick too**, which also reads 0 thrusters, or a parked vessel keeps it.
- (t1123b-undock-autopilot-done) **`CCEventBridge.onShipUndocked` could move a held `vr_autopilot_done` from the docked Helm's place to its new place**, about ten lines, closing the "lapses unheard" half of line 178; it holds `vr_undocked` there already.
- (t1123b-approach-dock-off-spot) **Count the ticks off the waiting spot, or give the approach one overall cap** (line 179): one line in `ApproachDock.counted`, and `aClampThatTurnsReadyForAMomentStartsTheWaitAgain` would show the change. It changes what a script sees, so the owner's call.
- (t1123b-warm-statics-scan) **A unit scan of `gametest/` for mutable static fields in a class that registers no `WarmRuns.onBegin`**, to catch the next test that leaves a static behind between warm runs (line 206).
- (t1123b-vrphoto-scale-got) **`/vrphoto scale` could print the scale it got** (`mc.getWindow().getGuiScale()`), so `quick.sh scale 4` at 1280 x 720 says "got 3" and not nothing; reopening the screen after the resize may also refresh JEI (untried).
- (t1123b-art-page-seeded-storage) **Let `art_page_dom.js` seed its stub `localStorage` with a few `artSel` keys**, so the node run draws the ticked-row commands and `PageScript` can check them with `selection()`.
- (t1123b-lookup-trap-chunk-future) **A second `@Inject` on `getChunkFuture` handing its result to `LookupTrap`** would cover lookups made off the main thread; only worth it if a missed caller ever turns up.
