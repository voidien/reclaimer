# Debug tools backlog

The approved debug and development-speed tools that are not built yet, ranked for the next debug-tool stretch (the owner, 2026-12-02: "keep the list that's made from this for future debug tool stretches"). Made from a read-only review of every open line of `docs/approved-ideas.md` on 2026-12-02 (three finders and a selector: 123 candidates). Every entry is approved: a "Build it" or a "Later" answer, cited with its line there.

- **Find a tool first:** `python3 tools/debug_lookup.py <what you want to do>` searches `docs/debug-commands.md` and this file, and names a planned tool here as "not built yet" before anyone writes throwaway code for it.
- **Keep it current:** a PR that builds an entry names its id in its note's `Closes:` line (the fold strikes it in `docs/approved-ideas.md`) and deletes its line here. A new approved tool idea joins "The rest". A debug-tool stretch starts from "Next".

## Built on 2026-12-02

All twelve picked tools were built and landed on 2026-12-02 (each row is in `docs/debug-commands.md`, each note in `PROGRESS.md`): `perf-sweep.sh` (n1201e-perf-sweep-tool, n1201d-framecost-baseline), `jfr.sh` (n1202b-client-jfr-tool), the screens' ticks and the Replicator's background in `/vrclient framecost` (n1201g-framecost-screen-ticks, n1201g-framecost-screen-background), the parked bench in `tools/bench.sh` (n1201d-bench-parked-baseline), unit and tool faults in `tools/light.sh` (n1201c-heavy-light-lane), `heavy.sh`'s job log and guesses (n1201g-heavy-job-log), `known_issues.py --stale` (n1201c-ki-stale-check, n1130g-ki-name-check, t1123b-ki-stale-lines), `quick.sh hud`'s state word (t1120e-hud-state-word), `debug tickcost`'s rows by type (n1201d-tickcost-per-blockentity, n1201f-entity-tick-cost), `debug held`'s brought and placed lines (n1201d-debug-held-brought, n1201g-held-placed-readout; n1124e-debug-held-jammed is left: see its line below), `debug section watch` (n1201g-section-watch) and `debug helm`'s cap line (n1201d-debug-helm-cap, n1201d-debug-helm-turn-held). The lookup (`tools/debug_lookup.py`) and this list landed the same day.

## Built on 2026-12-09

From "Next", under the owner's standing yes for read-only debug tools: `debug far held` (t1128a-far-held-debug) and `debug spires claims` (t1128a-spire-claims-debug), both in debug-claims-held; n1201g-randomtick-in-wear was found built already on 2026-12-03 (`debug blockwear`'s random tick line, row n1203e-da-blockwear-random-tick). Also `debug signalwords` (debug-signal-words, lane G's idea n1209m-idea-signal-words-preview, not from this list). From "The rest", under the same standing yes (read-only debug commands and test helpers): `debug unreadable hand` on a Body Blueprint (n1201c-unreadable-blueprint), `debug rockdust` (n1201d-debug-rockdust), the quick-check line of `debug sunlight` (n1201d-debug-sunlight-says-quick), `AeronauticsGameTests.assertUntracked` (n1130t-sable-tracks-helper), the load grace in `debug anchor` (n1201d-anchor-grace-debug), the inner band in `debug blackhole` (n1201d-debug-blackhole-band), the respawn spot in `core list` (n1130y-core-list-spot) and the relay line in `link shells` (n1116z-range-mark-shells), each in its own PR of that name.

## Built on 2026-12-10

From "The rest": the known-issue fields `status:`, `waits:` and `checked:` and `python3 tools/known_issues.py --sweep` (n1130y-ki-waits-line, n1201c-ki-status-line, n1130y-ki-checked-age; `ki-fields`).

## Built on 2026-12-11

From "The rest", under the owner's standing yes: `/vrclient standins`, the fitted modules that draw the stand-in box (n1201c-standin-debug; `standins-readout`).
From "The rest", under the owner's standing yes: `tools/heavy.sh --queue` shows a path in a session's folder under `/tmp/claude-*` as `.../` and its file name (n1201g-job-short-scratch-path; `queue-short-paths`).
From "The rest", under the owner's standing yes: `link dockgate <player>`, why a body's dock into a parked frame is refused, by the dock's own gate (n1120f-dock-readout; `dock-readout`).
From "The rest", under the owner's standing yes: `link status <player>` says what a wake now would do with a body left aboard: the vessel's tilt, whether the body is on its spot, and whether it stays upright, is stood on the deck or is set down how far, by the wake's own rule (n1201d-link-status-wake; `link-status-wake`).

From "The rest": `LinkState.Place` can be loaded before `LinkState`, its codec no longer one of `LinkState`'s statics (n1129c-linkstate-init-cycle; `linkstate-init-cycle`).
From "The rest", under the owner's standing yes: `/vrphoto fields` says what placed each of the server's gravity fields (n1127d-photo-fields-pose; `fields-pose`).

## Next (the selector's order)

- (n1124e-debug-held-jammed) **debug held says "jammed (no face)".** Left out of held-readout-lines on 2026-12-02: `TurnedSweep.Swept` does not say a jam was its answer, so it needs the jam bit first (idea n1202i-held-jam-bit, a space/hold change: set where the sweep gives up), then the line is one more in `HoldReadout`.
- n1201c-tickcost-all-handlers (line 451): ~40 handler classes, collides with any PR touching them; land alone
- n1201d-rest-audit (line 473) and n1128f-debug-bodymove + n1124e-debug-sweep-contacts (419, 421): useful held/collision aids but they record in the parked-sweep and body-collision hot paths and touch ModCommands
- n1201g-restart-hint-from-game (line 336): VR_FILTER_RESTART from the filter-check mixin; small, but gametest.sh's source grep already works
- n1201c-ship-tool-writes (line 224): ship.sh accepts the progress_fold history-writing modes; it loosens a ship.sh guard, so say so first
- n1201c-ci-jar-commit (308): guards rather than speed-ups

## The rest, by size and risk

Each: what it does, the task it speeds, its size and risk, what it touches, and its approval.

- (i130) **Decisions mod warns about a page it won't watch.** On publish, warn when a page has db but no watched collection or SECTIONS list. Speeds: Building decision pages; a page once silently went unwatched. Size: small; risk: tool-only (outside the repo); touches: ~/.claude/mods/decisions/hooks/register.ts. Approved: Under a heading '## Build it,Later,No' / 'Workflow and tools', line 781: the answer is unclear (the heading looks ...
- (n1116z-ap-free-speed-debug) **'Free speed this second' in debug helm: what the Helm gave or took outside the thrusters.** Records the speed the Helm's take-off or snap rules add or remove apart from thrust, summed over the last second, and shows it in debug helm beside the thruster arrows. Speeds: Helm and autopilot debugging (the free braking the reviewer's sim found), which recurs with each Helm or CC autopilot change. Size: small to medium; risk: read-only readout, but it adds a counter inside the Helm's ...; touches: the Helm block entity or steering class under ship/, debug/HelmTrace.java, docs/debug-commands.md. Approved: Later, Ships and stations, line 181 (the n1116z-ap Later bundle; answered Later (recommended), ...
- (n1120z-flight-tick-helper) **A test helper that runs one client flight tick on a server player.** Runs the client-side flight step (ThrusterFlight and the landing, step-up and slide code) on a test player, so those tests need no hand-built moves. Speeds: Flight and hold tests are among the most-touched; each writes its move by hand. Size: medium (needs the flight step free of ...; risk: test-only, but it touches the logical client and server ...; touches: flight/ (a seam), gametest/ helper. Approved: Later, Tests and CI, line 279, open
- (n1130b-link-state-watch) **A GameTest-server-only check that the link state did not change between a move's last read and its write.** Watches LinkState writes on the GameTest server and logs or fails naming the event that fired between a read and the write. Speeds: Finds a recurring class of link race in the full set without looking for it. Size: medium; risk: test-only, but it hooks link/ save-state code (link/ has ...; touches: link/Links or LinkState, gametest/. Approved: Later, Tests and CI, line 298, open
- (n1130y-gametest-speed-check) **A GameTest hook that runs ServerFlightHandler's speed check on test players.** A test-only hook that puts a teleported test player's moves through the server's speed validation, so a carry or catch-up kick that would trip it fails a test. Speeds: Catches a class of real-client-only failures before a client look. Size: medium; risk: test-only hook in networking validation code ...; touches: flight/ServerFlightHandler, TestEventListeners or a gametest hook. Approved: Later, Tests and CI, line 302, open
- (n1201c-pending-ids) **Give every Decisions-pending bullet a row id.** Backfill ids on Decisions-pending bullets so they leave on their own once answered. Speeds: Page-answer moves; 84 pending bullets, 62 without ids per the note. Size: medium (docs-only backfill, matching ...; risk: tool-only (docs); touches: PROGRESS.md (docs-only PR), possibly the Running page. Approved: Moved from Ideas for the owner on 2026-12-01, Later (recommended), line 609
- (n1201c-save-page-answers) **Save other pages' answers into the same dump for the prune.** Dump answers of the 11-19 ideas page and other pages into the --answers dir that ideas_built.py and progress_fold --prune-ideas read, clearing most of 90 open ids. Speeds: Idea prunes at each stretch close. Size: medium; risk: tool-only; touches: tools/ideas_built.py, tools/progress_fold.py, docs/history. Approved: Moved from Ideas for the owner on 2026-12-01, Later (recommended), line 613 Done for the 11-19 ideas page (2026-12-18, the fold-1218d PR): its 77 answers saved by `export_answers` to `~/Projects/reclaimer-audit/solo-1218/answers-1119/`, and `--prune-ideas` on that folder moved the 15 ideas still listed (all Later) to `docs/approved-ideas.md`; no other page with answered ideas is left (the brainstorm pages of 12-15 are unanswered; the Running page's answers are archived).
- (n1129h-counted-forced-chunks) **Forced chunks counted per test (a shared helper that only unforces when the last holder lets go).** A helper that ref-counts forced chunks across a batch's tests, so one test's release doesn't unforce another's, and a timed-out test's chunks are freed. Speeds: Removes a flake source in batches where tests share chunks. Size: large (a helper plus migrating 64 ...; risk: test-only; touches: many gametest/*.java files. Approved: Later, Tests and CI, line 292, open
- (t1125e-batch-the-crashers) **Run the 40 crash tests in groups of five (full CI to about 30 minutes).** A crash() that waits for its group's last first half, so five restart pairs share one crash and restart. Speeds: The full CI: 1,600 s of it is these tests, and the full CI runs every tenth code merge and on every red. Size: large; risk: test-only, but risky (an autosave landing in the wait); it ...; touches: gametest/RestartTests, tools/restart-batch.sh, tools/ci-local.sh. Approved: Later, Tests and CI, line 284, open; the owner's answer was 'the 14 only', so the grouping waits
- (n1129m-debug-jump-margin) **debug shipjump marks Jumps.riders as carried, not the tight hull box.** Have debug/ShipJump use Jumps.riders(box) for GForceMeter.carried, with a GameTest that a pig on a flat deck's top survives a debug jump. Speeds: The debug jump is how jumps are tried in a client; a false G-force kill on the top face corrupts that check. Size: small; risk: debug-command fix plus a GameTest (the debug jump teleports ...; touches: debug/ShipJump.java, a GameTest in gametest/. Approved: ## Later, ### Debug tools, line 433: Later (recommended), moved 2026-12-01 Checked 2026-12-18 (not built): a loose pig standing on a flat deck's top face is not taken along by `debug shipjump` (it moved 0.00 blocks) and its meter read 0.0 g, with the tight box as it is; a held one rides its hold (`aShortJumpIsNoGForceForAPigHeldOnTheDeck`). No case was found that the wider box would change, so no test could be seen to fail; build it only once one is.
- (n1201d-blocksof-name) **Rename Ships.blocksOf (it lists block entities only), or add Ships.solidBlocksOf beside it.** Renames blocksOf to blockEntitiesOf (or adds solidBlocksOf for a hull's blocks) and reads each of its ten GameTest callers. Speeds: Stops tests that prove nothing (one passed a whole review round on an iron deck). Size: small to medium (a refactor across ...; risk: test helper rename; main-code callers too ...; touches: ship/Ships.java and its callers in gametest/ and debug/. Approved: Later, Ships and stations, line 258, open
- (i069) **A Forgejo Actions runner on the Omen or the T14.** forgejo-runner running .github/workflows/build.yml, so CI runs by itself again. Speeds: Takes the full-CI chore off the sessions. Size: medium; risk: machine setup outside the repo; touches: the machine, .github/workflows/build.yml. Approved: Later, Workflow and tools, line 372, open

## Already built, or not a tool (found by the review)

- n1201e-perf-held-client-tick (line 671): struck through, built 2026-12-02 in held-client-tick-cost
- n1201g-section-watch: built 2026-12-02 in debug-section-watch (`debug section watch`; its note's Closes line strikes it at the fold)
- Base of n1201g-syncs-initial/holder: debug syncs exists (ff649acb0, SyncCount + AttachmentSyncCountMixin)
- Base of n1201g-randomtick-count: debug randomtick readout exists (6a9c83dfd); the watch counter is open
- Base of n1201g-held-rest-probe-push: debug held already shows the move sweep's rest (held-rest-readout a2b983bd7)
- Base of n1201d-queue-android-wait / n1201g-job-short-scratch-path: heavy.sh --queue and waiting lines naming the job exist (d6b84275c, 713b17d35)
- Base of the scene ideas: scene orbit aboard|shell [30|60|120] exists (322b3263a); its take, wake and body-check variants are built (wake: `scene orbit aboard wake`)
- Excluded as not dev tools (perf work, measurements, gameplay or docs): n1201d-framecost-body-bones, n1202b-perf-body-host-render, n1201e-perf-iris-hatch, n1202b-accent-share-buffer, n1201d-cloud-send-cost and n1202b-framecost-photo-slow (owner-GPU measurements), n1202a-panel-tick-round3, ...
- n1201d-tickcost-client-thread (line 471): covered by /vrclient framecost since framecost-more (c461cd530), which times the common entity/player/level tick handlers on the client's own thread ('... on the client'), and framecost-held-travel (aacbcfaeb)
- n1202e-seat-readout-end (line 497): debug/SeatLinkReadout (b00aac976, 11-29) already prints seatEnd ('lost N s ago') and whether the seat is found ('The seat is at ...' or 'No seat with its id is within N blocks'); only a look exactly at link.from() would be new
- n1130y-unreadable-no-room (line 437): debug unreadable <pos> already prints each kept entry as 'reads now (it waits for room)' apart from its can't-be-read reason, and the head counts 'N it can't read now' (DebugUnreadable.java lines 78-87, since df15bb5aa); a possible gap is only for keys with no ...
- n1201c-debug-randomtick (line 445 area, struck): built 2026-12-01 as debug randomtick (6a9c83dfd)
- Drones and machines lines 507-532 other than n1116z-range-mark-shells are gameplay, balance, UI, CC or extension-point items, not debug tools (relay marks in the picker, holds-note-shells, relay-graph-once perf, scout chain balance, drone hop, unreadable home, pad missing() CC call, Heater, wreck ...
- n1201d-heavy-queue-flag (Later, line 400): tools/heavy.sh --queue already shows the holder and the queue without joining it (heavy.sh lines 26, 45, 211; heavy-queue-lines 713b17d35). The line is still open in approved-ideas.md and can be struck.
- All open-looking Debug tools under Build it are struck as Built: framecost screens and common ticks (framecost-more 58cd62e70), fault-full-line, status-shows-queue and wait-line-names-job (heavy-queue-lines), tickcost-held-and-jump (5b88fcc71), held-rest-readout, debug-randomtick, plus the older ...
- Build it, Workflow and tools and UI and HUD: every line is struck as Built (stretch-status, ideas_built, fault tools, pseudo locale, ci result file and others).
- n1201c-heavy-light-lane is half built: tools/light.sh runs gradle compile and fastTest beside heavy jobs. Unit-only fault and tool-test runs are left (kept as a candidate).
- n1116z-ideas-built-dates is half built: ideas_built.py counts answered short ids. Dating a line by its id for name matches is left (kept as a candidate).
- n1201g-framecost-mining-events is built (2026-12-10, framecost-mining-events): the break speed and harvest check handlers (Drilling, Modules, ZeroGMining, HeavySalvage) and the six item tooltip handlers are timed, and FrameCostCoveredTest now holds those events to a probe.
- n1201d-portal-frames-left-lit is half built: the takeDownFrame helper exists and 3 of 16 tests use it (kept as a candidate).
- Held by the owner's answers, build nothing: i021 (load test chunks up front, line 114) and n1117a-turn-chain-fuzz (line 116).
- Not tools (left out): i089 is the owner's own frame-rate look. n1202b-held-hosts-after-scene is a look with the existing /vrclient statics. t1119g-attachment-wipe-doc is docs only. The pure coverage tests are not dev-speed tools: n1118c-split-test, t1119f-bad-entry-test, n1124f-fan-rig-pulling, ...

## Left out by the selector, and why

- n1201d-heavy-queue-flag (line 400): built (heavy.sh --queue, 713b17d35); the line can be struck
- n1201d-tickcost-client-thread (471), n1202e-seat-readout-end (497), n1130y-unreadable-no-room (437), n1201c-debug-randomtick, n1201e-perf-held-client-tick (671): already built per the finders
- i069 Forgejo runner (line 372): needs the owner's forge token and the open agent-user row n1128c
- t1125e-batch-the-crashers (line 284): large and risky, and the owner's answer was 'the 14 only'; ask again before building
- n1129h-counted-forced-chunks (line 292): large, migrates 64 GameTest files, collides with everything
- n1120z-flight-tick-helper (279) and n1130y-gametest-speed-check (302): touch the flight client/server split and the server's speed validation (networking)
- n1130b-link-state-watch (line 298): hooks link/ saved state
- n1116z-ap-free-speed-debug (line 181): adds a counter inside the Helm's flight tick and shares HelmTrace with the helm-cap pick
- n1201d-blocksof-name (line 258): a refactor across main and test callers, not a tool
- i021 and n1117a-turn-chain-fuzz: held by the owner's answers
- Pure coverage tests and docs items (i089, n1202b-held-hosts-after-scene, t1119g-attachment-wipe-doc, n1118c-split-test and the like): not dev-speed tools
