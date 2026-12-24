# Ideas for the owner: answered or built, moved

Ideas from "Ideas for the owner" in `PROGRESS.md` that the owner answered No (or Keep, Leave it and the like), that were built, or
that are on `docs/approved-ideas.md` already, moved here word for word by `python3 tools/progress_fold.py --prune-ideas` (the owner,
2026-11-30, n1201a-n-ideas-prune; the list's own rule: an entry leaves once answered or built), newest move first, each with the
answer under it. Ideas answered Build it or Later went to `docs/approved-ideas.md` instead. Older prunes:
`ideas-answered-2026-11-15.md` and `ideas-pruned-2026-11-16.md`. Grep for an idea's id or words.

## Moved 2026-12-23: 2 idea(s)

### Built

- (n1223d-idea-fault-group) **`tools/fault.py --group` keeps two faults of one source file out of the same run.** In `pin-set-down` one fault broke the test of another, which then counted as caught for the wrong reason, and running it again alone cost about 10 minutes. (section: tooling)
  - *Moved 2026-12-23 from "Ideas for the owner":* the owner's answer on the Running page (`n1223d-idea-fault-group`): Test faults that share a file run apart: **Build it** Built in fault-group-files (4ad858517).

### Answered otherwise (Keep, Leave it and the like)

- (n1223d-idea-body-fitted) **A read-only `body fitted <player>` command**, printing each mount with its socket, index and module: a look must read back what it fitted, and today that is parsed from `/data get`. This look's first run guessed socket names and indexes wrong for 7 of 8 modules.
  - *Moved 2026-12-23 from "Ideas for the owner":* the owner's answer on the Running page (`n1223d-idea-body-fitted`): A command lists what is on a body: **Keep** Kept as built.

## Moved 2026-12-21: 1 idea(s)

### Built

- (n1220c-idea-replicator-search-rank) The Replicator's search could use the same `RecipeRows.searchRank` before its unlocked-then-time order: today "shaft" there lists designs by build time, so an exact name can sit under longer ones. A one-line sort change with the same unit test.
  - *Moved 2026-12-21 from "Ideas for the owner":* the owner's answer on the Running page (`n1220c-idea-replicator-search-rank`): The same exact-name-first order in the Replicator's search: **Build it** Built the same night: replicator-search-rank (row n1220d-da-replicator-search-rank).

## Moved 2026-12-19: 1 idea(s)

### Built

- (n1219b-idea-look-narrow) **`tools/ship.sh`'s look check could shoot only the screens a branch can change.** detail-box-repeat changed one method of `ReplicatorScreen` and the text of its detail box, yet the check shot all 135 looks (about 16 minutes, the whole machine held), of which one is the Replicator's. When every file `tools/look_guard.py due` names is one screen class with a `/vrphoto screen` twin (and nothing shared, such as `CutLines` or a HUD class), the ship could pass that screen's name as `look-regress.sh check PATTERN`, which exists already, and run the whole set on any other change. It would cut such ships by about 12 minutes; the risk is a screen class that draws another's parts, so the map from class to look names would be a short written list, with the full check its fallback. Later recommended: it is a tool, and the full check is the safe default.
  - *Moved 2026-12-19 from "Ideas for the owner":* the owner's answer on the Running page (`n1219b-idea-look-narrow`): The ship's look check could shoot only the screen a branch changes: **Build it** Built in look-narrow: `tools/look_guard.py narrow`; a ship whose client files are all listed screens shoots only their looks.

## Moved 2026-12-19: 1 idea(s)

### Built

- (n1219b-idea-bay-needs-cc) **A Repair Bay's "needs" list in CC: every block and item the work still wants.** `getStatus` names only the first lack; a list would let a CC program fetch the lot at once. From the copy-saved review. Later recommended: the bay works without it.
  - *Moved 2026-12-19 from "Ideas for the owner":* the owner's answer on the Running page (`n1219b-idea-bay-needs-cc`): A Repair Bay's "needs" list in CC: every block and item the work still wants: **Build it** Built in bay-needs-cc (9c48d5794): the Repair Bay's `getNeeds()`.

## Moved 2026-12-18: 1 idea(s)

### Built

- (n1217j-idea-camfeeds-scene) **A `scene cameras` perf scene:** a ship with a camera and a joined screen plus four more screens and cameras, built in one command, so the feeds' cost is one `perf-sweep` row and the next camera PRs get their client look in seconds (this look took about 15 hand-typed commands, and a joined screen set by `setblock` cuts itself apart in two ticks unless placed with one `fill`). (section: ships)
  - *Moved 2026-12-18 from "Ideas for the owner":* the owner's answer on the Running page (`n1217j-idea-camfeeds-scene`): Idea: a scene cameras command that builds a camera test in one go: **Build it (recommended)** Queued: built after the camera plan's PRs.; built: named in 2aed411c2 Merge scene-cameras: Debug: scene-cameras

## Moved 2026-12-16: 1 idea(s)

### Built

- (n1215l-idea-fault-file-separator) **`tools/fault.py --file` names a missing `--` line.** A faults file with two faults on consecutive lines and no `--` between them is read as one fault, and fault.py prints only its usage text with no error; it cost a whole heavy-queue slot twice this stretch (display-holo's ship and the display-events-world builder). It could split on each line that starts a new target, or say "a -- line is missing before line N". Why later: a tool change; saves a heavy run each time a faults file is written by hand. (section: tests)
  - *Moved 2026-12-16 from "Ideas for the owner":* built as tools/fault.py --check, run by ship.sh (dd695d3f7)

## Moved 2026-12-13: 1 idea(s)

### Built

- (n1212c-idea-jumps-wait-while-behind) **A Jump Drive waits while its vessel is still catching up.** A vessel that jumps during an orbit catch-up's short wait leaves an arriving guest behind (the jump disarms them; `docs/known-issues/catch-up-jump-leaves-guest.md`). One check, a jump refusing or waiting while `ShipCatchUp.isBehind`, closes that last way. (the `carried-frame-turn` review)
  - *Moved 2026-12-13 from "Ideas for the owner":* the owner's answer on the Running page (`n1212c-idea-jumps-wait-while-behind`): A Jump Drive waits while its vessel is still catching up: **Build it** A go: being built in solo 12-13a (jumps-wait-while-behind).; built: named in 7b30185d8 Merge jumps-wait-while-behind: Ships: jumps-wait-while-behind

## Moved 2026-12-12: 1 idea(s)

### Built

- (n1212c-idea-carried-frame-tests) **One GameTest class for carried frames:** `aDimensionChangeEndsACarriedFrame` and `aCarriedGuestWhoSteersKeepsTheVesselsFrameWithinRange` sit in `DimensionLockGameTests`; a class of their own would let `tools/gametest.sh main CarriedFrame` run every carried-frame test the next time the rule changes (the builder's idea).
  - *Moved 2026-12-12 from "Ideas for the owner":* the owner's answer on the Running page (`n1212c-idea-carried-frame-tests`): One GameTest class for carried frames: **Build it** Being built in solo 12-12c.; built: named in fe0cc21e0 Merge carried-frame-tests: Tests: carried-frame-tests

## Moved 2026-12-12: 3 idea(s)

### Built

- (n1212b-idea-owed-looks-tool) **A check that lists the owed client looks:** a `tools/` check listing the notes that say "Not seen in a client" whose slug has no later "Client look" line, so the owed-looks list comes without a hand audit, and `tools/ship.sh` could name the owed looks at a stretch's end (an explorer's idea, 12-12). (section: tooling)
  - *Moved 2026-12-12 from "Ideas for the owner":* the owner's answer on the Running page (`n1212b-idea-owed-looks-tool`): A check that lists the owed client looks: **Build it** Building it in the 12-12c stretch.; built: named in 821cd26de Merge owed-looks-tool: Tests & debug tools: owed-looks-tool
- (n1212c-idea-heldecks-column) **A test helper that builds a ship of given blocks at exact cells:** From the relief-when-boxed builder: every relief or collision test against a hull bends `HeldDecks.build` into a column through its extra-blocks callback. A one-call helper (`HeldDecks.column(space, pos, height)`, a ship lined up with world cells) would make those scenes quick to write. Test-only. (section: tooling)
  - *Moved 2026-12-12 from "Ideas for the owner":* the owner's answer on the Running page (`n1212c-idea-heldecks-column`): A test helper that builds a ship of given blocks at exact cells: **Build it** A go: built in the rest of solo 12-12c (the owner extended it).; built: named in fe6cab2ef Merge heldecks-column: Tests: heldecks-column
- (n1212c-idea-orbit-scene-helm) **`scene orbit hole aboard` starts you at the deck's Helm:** From the orbit-ship builder: standing on the deck, the body drifted off it within 45 s, so a look had to shoot within seconds of the scene being built. Starting at the Helm keeps the player aboard for as long as the look takes. (section: tooling)
  - *Moved 2026-12-12 from "Ideas for the owner":* the owner's answer on the Running page (`n1212c-idea-orbit-scene-helm`): `scene orbit hole aboard` starts you at the deck's Helm: **Build it** A go: built in the rest of solo 12-12c (the owner extended it).; built: named in 21cc623d0 Merge orbit-scene-helm: Debug: orbit-scene-helm

## Moved 2026-12-05: 1 idea(s)

### Built

- (n1126e-sneak-key-in-flight) **One rule for the sneak in flight.** Each fix so far names its case (a block in hand, a tagged block). The cases left (an entity, an item's own sneaking use) could all go by one rule: the server takes "thrust down held" for the sneak on any use. It would make every sneaking use work in flight at once, at the price that a player sinking past a machine with Shift held gets the sneaking use where today it gets the plain one.
  - *Moved 2026-12-05 from "Ideas for the owner":* the owner's answer on the Running page (`n1126e-sneak-key-in-flight`): A released Helper Drone cannot be taken back, and its item cannot set a collect point in flight: **Fix the Helper Drone's two uses (recommended) Note: Answered in the briefing of 2026-11-26 16:02: take all recommended.** Built by the Omen (`05b6651dd`): a click on a Helper Drone is the hand's and never the tool's, so its status line is in reach and a sneaking click takes it back; with thrust down held a flying body takes it back, links its item to a block without opening the block (item tag `#void_reclaimer:sneak_use`) and sets its collect point in the air. A test was seen to fail three ways. Seen with real keys in a copy of the save: the collect point set, the drone released and taken back (clip `drone-sneak-in-flight.mp4`); the status line was not seen. The shell's scrap and the Body Blueprint's save-over are untouched (idea `n1126f-sneak-helper-for-shell-and-blueprint`).

## Moved 2026-12-03: 1 idea(s)

### Answered otherwise (Keep, Leave it and the like)

- (n1202g-portal-refusal-stops) **A design question: should the Atmospheric Portal stop or push back a vessel it refuses?** Today a refused vessel (joined by a tug or clamp, too big, docked) drifts on through the lit pane and out the other side with its crew. A player who reads "turned back" sees the ship sail on through the portal.
  - *Moved 2026-12-03 from "Ideas for the owner":* the owner's answer on the Running page (`n1202g-portal-refusal-stops`): **Keep: it drifts on, refused (recommended)**

## Moved 2026-12-02: 3 idea(s)

### Built

- (n1201d-bench-energy-receivers) **A bench of panels and plates each beside a machine that takes energy** (say a layer of panels over a layer of Charging Pads, or plates beside Ship Lights): the two energy benches have only air and their own kind beside each block, so neither measures the case the cache is for, and this change shows no gain on them. It would say whether the cache earns its keep, and catch a regression later.
  - *Moved 2026-12-02 from "Ideas for the owner":* the owner's answer on the Running page (`n1201d-bench-energy-receivers`): **Build it**; built: named in 3497fd7a9 Merge bench-energy-receivers: bench-energy-receivers: a bench of Solar Panels over Charging Pads and Wired Plates over Hull Lamps, cache measured
- (n1201d-hull-battery-capcache) **Move the Hull Battery's push to `NeighbourEnergy` too**, if the bench above shows a gain: it asks every side that holds no battery or plate each tick, as the panel did.
  - *Moved 2026-12-02 from "Ideas for the owner":* the owner's answer on the Running page (`n1201d-hull-battery-capcache`): **Build it**; built: named in f02f4aedb Merge hull-battery-capcache: hull-battery-capcache: the Hull Battery asks NeighbourEnergy's cache for its neighbours' energy handles

### Answered otherwise (Keep, Leave it and the like)

- (n1124f-casing-word) **Say how an Andesite Casing is made.** Nothing in the game does, and the first press needs one. A Codex line on the "Rock and ore" page, or a Fabricator recipe (an Oak Log and an Andesite Alloy) so the search finds it.
  - *Moved 2026-12-02 from "Ideas for the owner":* the owner's answer on the Running page (`n1124f-casing-word`): Idea: say how an Andesite Casing is made: ** Note: Can we add log stripping to one of our tools or something so we don't need an axe** Your note is built another way (`e04089585`, your briefing answer of 11-25): with the Matter Harvester picked, a plain right-click on a log strips it, so a casing needs no axe. Nothing of ours says yet how a casing is made: that is the idea `n1125a-casing-word-left`, Later by default.

## Moved 2026-12-01: 5 idea(s)

### Built

- (n1201d-gametest-log-prev) **`tools/gametest.sh` keeps the previous log as `build/gametest-main.log.prev`**, so bench numbers survive a fault run in the same heavy ticket (a fault run overwrote them once here). (The same helper.)
  - *Moved 2026-12-01 from "Ideas for the owner":* built by gametest-sh-aids (99fde256b), the owner's go in chat 12-01
- (n1201d-gametest-restart-filter) **`tools/gametest.sh` names the restart tests a filter matched** when it exits 3, and points to `tools/restart-test.sh`: a filter naming a restart-test pair exited 3 though every test it ran passed. (The helper of falling-block-spot.)
  - *Moved 2026-12-01 from "Ideas for the owner":* built by gametest-sh-aids (99fde256b), the owner's go in chat 12-01
- (n1201f-held-server-bit) **The server marks a hold word it placed.** A bit on `HeldStatePayload` ("placed by the server"), set in `hold()` when the server started the hold on a body it moved itself (`standOn`, `parkInPlaceOf`, a scene, the hold rule within a tick or two of `Holds.teleported` or a pull-back), and `applySync` takes the payload's feet and speed when it is set. Deterministic, covers both wake cases, and a GameTest can assert the bit and fault-check it. From the review.
  - *Moved 2026-12-01 from "Ideas for the owner":* the owner's answer on the Running page (`n1201f-held-server-bit`): **Build it (recommended)**; built: named in 2c64fa2b6 Merge held-server-bit: held-server-bit: the server marks a hold word it placed, so the client takes its feet and speed
- (n1201d-debug-syncs) **A read-only `debug syncs`.** A count each second of the attachment syncs sent, by attachment (a mixin at the head of `AttachmentSync.syncEntityUpdate`), would show this kind of cost in a game without a bench.
  - *Moved 2026-12-01 from "Ideas for the owner":* built by debug-syncs (ff649acb0), the owner's go in chat 12-01
- (n1201d-debug-syncs-bytes) **Let `debug syncs` show the bytes sent by attachment too.** A shell's body goes to every player tracking it, so its size matters more than its count (the reviewer's idea).
  - *Moved 2026-12-01 from "Ideas for the owner":* built by debug-syncs (ff649acb0), the owner's go in chat 12-01

## Moved 2026-12-01: 28 idea(s)

### Built

- **Count issued parts (2026-11-07, from the T14's review):** a `debug issued <player>` command, or a line in `body get`, counting issued parts in the body and inventory, to test the starter-parts rule without reading stacks by hand.
  - *Moved 2026-12-01 from "Ideas for the owner":* built: `debug issued [player]` (ModCommands, literal("issued"), 6bce83801, 2026-11-16; PROGRESS.md says so on 11-16)
- **The CC Helm peripheral could report the cap:** `speedCap` is in the readout now, so a `getSpeedCap()` or an `atCap` field would be one line.
  - *Moved 2026-12-01 from "Ideas for the owner":* built: `getSpeedCap` in HelmPeripheral, tested in AeronauticsGameTests (the 11-30 audit, finding 31)
- **Tests leak unnamed fracture pieces** (2026-11-09): `anAddonCanKeepARockWhole` (X 92,400) leaves a broken-off piece behind. Harmless today, but `nameShip`'s taken-name check would catch it only if it were named. A shared `removeAllNear(pos, r)` cleanup for fracture tests would stop it.
  - *Moved 2026-12-01 from "Ideas for the owner":* built: `fracture-cleanup` (a6f990524), "fracture tests leave no broken-off piece behind"
- From the reviewer agent (2026-11-11): a `debug landing` readout (each push's fall, speed, surface, impulse and the deck's speed change); the air ticks beside the fall in `HoldReadout`; a GameTest that adds up what a held player pushes into a deck over a climb-and-drop loop, which should come to about nothing.
  - *Moved 2026-12-01 from "Ideas for the owner":* built: `debug landing` (literal("landing"), b029b1883, "debug landing lists a deck's last hard landings")
- (n1122b-spinner-by-hand) **The Spinner could take graphite from a hand and give its thread to an empty one** (2026-11-22, the Omen, the survival run), as the Heater and the Steam Turbine take what a hand holds. Today it needs a Hopper on it and another under it for one item.
  - *Moved 2026-12-01 from "Ideas for the owner":* the owner's answer on the Running page (`n1122b-spinner-by-hand`): The Spinner takes nothing from a hand: **Build it: graphite in by hand, thread out to an empty hand (recommended)** Built (spinner-by-hand, 29cc1d4e8). Its small choices are the row n1123a-spinner-hand-choices.
- (n1122b-spout-bucket) **Say that a Spout fills by pipe, or let a bucket fill it** (2026-11-22, the Omen, the survival run): the Quartz Wafer is the one step of the four chains that needs fluid moved, and a bucket of Liquid Silicon is a dead end. A line on the bucket and in the casting scene, or our own right-click on a Spout.
  - *Moved 2026-12-01 from "Ideas for the owner":* the owner's answer on the Running page (`n1122b-spout-bucket`): Liquid Silicon and the Spout: a bucket does nothing: **Let a bucket fill a Spout by hand** Built (spout-bucket, c471b5eba): a full bucket clicked on a Spout pours in, an empty one takes the fluid back. Its small choices are the row n1123a-spout-bucket-choices.
- (n1122b-feed-by-hopper-hint) **A first-machine hint: "nothing falls out here"** (2026-11-22, the Omen, the survival run): one line when the first Create machine is made, saying machines are fed by Hopper, funnel or hand and that a Depot takes items on its top. It would have saved the hour I spent dropping shards on Crushing Wheels.
  - *Moved 2026-12-01 from "Ideas for the owner":* the owner's answer on the Running page (`n1122b-feed-by-hopper-hint`): A hint that nothing falls into a machine out here: **Build it: one hint card at the first Create machine (recommended)** Built (feed-hint, fe599ea93): a one-time card "Nothing falls here" when the first fed machine reaches the inventory. Its small choices are the row n1123a-feed-hint-choices.
- (n1124f-heater-fuel-life) **Let a piece of Carbon Flakes burn longer in the Heater.** 40 s a piece today; 80 s (1,600 ticks) is what Create's Blaze Burner gets from coal. One config number, `heater.fuelTicks`.
  - *Moved 2026-12-01 from "Ideas for the owner":* the owner's answer on the Running page (`n1124f-heater-fuel-life`): **Build it: 80 seconds a piece**; built: named in 741544450 Merge heater-fuel-80: heater-answers: 80 seconds a piece, and a block in hand is set against a Heater
- (n1124f-heater-place-against) **A block used on a Heater while sneaking is set against it,** as on any vanilla container (the same ask as n1124f-fabricator-sneak-place); first check whether it already is, since only a plain use was tried.
  - *Moved 2026-12-01 from "Ideas for the owner":* the owner's answer on the Running page (`n1124f-heater-place-against`): **Build it: a plain use with a block in hand sets the block; an empty hand shows the status**; built: named in 741544450 Merge heater-fuel-80: heater-answers: 80 seconds a piece, and a block in hand is set against a Heater
- (n1124f-pocket-relief) **Free a Mech that is let go inside a dug pocket.** Three times in one sitting the replay's Mech could not leave a pocket it had mined, and only `/tp` freed it. The server's relief should free it and did not in play; a client check would say why. If the cause is the rule, the T14's two candidates are relief for a walled-in body whose eyes are clear, or a release lift longer than 1.5 blocks; both change how held bodies feel, so neither is built.
  - *Moved 2026-12-01 from "Ideas for the owner":* the owner's answer on the Running page (`n1124f-pocket-relief`): **Build it: find the cause in a client check, fix it if it is a plain bug (recommended)**; built: named in 1c124cd7c Merge pocket-cause: pocket-cause: why a Mech let go in a dug pocket cannot leave
- (n1124f-fabricator-sneak-place) **A sneak-use with a block on the Fabricator sets the block against it,** as on any vanilla container; today it opens the Fabricator, and a floating Fabricator is the one block a new player has to build from.
  - *Moved 2026-12-01 from "Ideas for the owner":* the owner's answer on the Running page (`n1124f-fabricator-sneak-place`): **Build it**; built: named in 55578c56a Merge flight-sneak-place: flight-sneak-place: a flying body holding Shift sets a block against a Fabricator
- (n1125d-debug-look-read-only) **A `debug look` that only reports.** `debug look X Y Z` turns the view, owns the controls for about a second, and cannot turn a held body all the way. `debug anchor` with no position already names the block under the crosshair without turning; a plain `debug look` with no position that does the same (block, face, distance, whether the picked tool reaches) would make replay checks faster. A tool for me, not the game. Not built.
  - *Moved 2026-12-01 from "Ideas for the owner":* the owner's answer on the Running page (`n1125d-debug-look-read-only`): **Build it (recommended)**; built: named in bcfa93dba Merge debug-look-report: debug-look-report
- (n1128p-dock-readout) **A read-only `link docks <player>`** listing each dock a body keeps (frame id, kept health and charge, the frame's tether and effects): a dock's saved state can be read now only through a restart test or the player file. From the reviewer.
  - *Moved 2026-12-01 from "Ideas for the owner":* the owner's answer on the Running page (`n1128p-dock-readout`): **Build it**; built: named in 40ec1c727 Merge dock-readout: dock-readout: a read-only link docks <player>, a dock's kept health, charge, tether and effects (L76 follow-up, the owner's answer n1128p-dock-readout)
- (n1128p-snapshot-unread-effects) **`BodySnapshot.applyTo(ServerPlayer)` drops an effect `MobEffectInstance.load` can't read** (an effect of a mod that has gone), where a parked shell keeps it as saved: a gap in rule 9 and a known-issue candidate. From the reviewer.
  - *Moved 2026-12-01 from "Ideas for the owner":* the owner's answer on the Running page (`n1128p-snapshot-unread-effects`): **Build it**; built: named in 93df2ec16 Merge snapshot-unread-effects: snapshot-unread-effects: a body put on keeps an effect no mod can read, and its next snapshot takes it along (the owner's Build it, n1128p-snapshot-unread-effects)
- (n1128p-anchor-removed-offline) **`Tether.onAnchorRemoved` frees only the players online**, so a shell or a dock clipped to an anchor that is broken keeps a stale clip until it is recalled. From the reviewer.
  - *Moved 2026-12-01 from "Ideas for the owner":* the owner's answer on the Running page (`n1128p-anchor-removed-offline`): **Build it**; built: named in 66ea91d1d Merge anchor-removed-offline: anchor-removed-offline: a broken tether anchor frees the shells and docked frames clipped to it, not only the players online (the owner's Build it, n1128p-anchor-removed-offline)
- (n1128t-debug-hold-letgo) A read-only `debug hold letgo`: for the held body under you, the lift each box set would ask for (its real box, its own boxes, both) and the gap it would get. The reviewer's blocking finding would have been one command away. Later recommended.
  - *Moved 2026-12-01 from "Ideas for the owner":* the owner's answer on the Running page (`n1128t-debug-hold-letgo`): **Build it**; built: named in 2f73301b8 Merge t14-tmp-87: debug-held-letgo: debug held letgo says what letting a held body go would lift it by
- (n1128t-letgo-angle-sweep) A GameTest sweep over deck angles (0°, 20°, 45°, 90°) for each built-in body that parks (Ship, Shuttle, Titan), asserting both box sets are clear once let go. Later recommended.
  - *Moved 2026-12-01 from "Ideas for the owner":* the owner's answer on the Running page (`n1128t-letgo-angle-sweep`): **Build it**; built: named in 2c0893dd7 Merge t14-tmp-89: letgo-angle-sweep: test only: each parking body let go off decks at four angles is clear of them
- (n1129b-held-deck-coords) **Sync and claim a world hold's feet in the deck's coordinates while it stands on one**, so a player rides a fast or bobbing deck with no corrections, each side placing it by its own copy of the deck's pose, as a ship-frame hold already is: it would close known issue `held-rides-deck` (networking, so not built alone).
  - *Moved 2026-12-01 from "Ideas for the owner":* the owner's answer on the Running page (`n1129b-held-deck-coords`): **Build it**; built: named in 56c9fb578 Merge held-rides-deck: held-rides-deck: a body held to the world's blocks rides a moving deck by its speed, and keeps that speed leaving it (the owner's answer n1128f-world-hold-on-deck)
- (n1128q-debug-unreadable-block) **A read-only `debug unreadable <pos>`**, as `fabricator unreadable` is, for any block that keeps stacks it can't read (Station Core, Relic Locker, railgun), with a second form for what a held item carries: the tooltip's client look, and every later part of L134, would need one command, not a hand-made save. From the reviewer.
  - *Moved 2026-12-01 from "Ideas for the owner":* the owner's answer on the Running page (`n1128q-debug-unreadable-block`): **Build it**; built: named in 5d8a39439 Merge debug-unreadable: debug-unreadable: a read-only debug unreadable <pos> and hand, what a block keeps as saved and what its item carries (L134 follow-up, the owner's answer n1128q-debug-unreadable-block)
- (n1128q-print-keeps-components) **Any print that places a block from an item without the item's components** (the Swarm's refill, a schematic print, a later printer) skips items with saved contents: ours now skips a kept-unread one, but an Electrolyzer or Greenhouse item carrying its tanks would be paid as a plain one and its fluid lost. A rule for `docs/design/extension-points.md` and a known-issue candidate. From the reviewer.
  - *Moved 2026-12-01 from "Ideas for the owner":* the owner's answer on the Running page (`n1128q-print-keeps-components`): **Build it**; built: named in a1ca65dbb Merge pays-as-plain: pays-as-plain: a print never pays with an item that carries contents, SavedStacks.pays for every print (the owner's answers n1128q-pays-as-plain, n1128q-print-keeps-components)

### Answered otherwise (Keep, Leave it and the like)

- (n1123d-flare-harm) **Is a flare's harm right?** 14 of a Mech's 20 health for one flare in the open, with 10 s of warning. Recommended: keep, since cover is cheap, but it is the owner's number.
  - *Moved 2026-12-01 from "Ideas for the owner":* the owner's answer on the Running page (`n1123d-flare-harm`): A solar flare's harm: **Keep: about 14 of a Mech's 20 health in the open (recommended)** Kept as built.
- (n1123c-cast-wants-a-mold) **Cast a wafer only when asked.** The Spout casting onto any empty Depot eats silicon meant for a fill. A mold item on the Depot, or a mode on the Spout, would make casting a choice.
  - *Moved 2026-12-01 from "Ideas for the owner":* the owner's answer on the Running page (`n1123c-cast-wants-a-mold`): The Spout casts a wafer onto any empty Depot: **Keep: it casts onto any empty Depot (recommended)** Kept as built.
- (n1123m-earthfall-alive) **Should a fatal fall count as Earthfall?** The milestone is "set foot in Ruined Earth", and the body that sets foot at 70 blocks a second dies doing it. Giving it at the first landing the body survives would make the milestone mean an arrival; keeping it as it is means a first death still opens the Earth designs.
  - *Moved 2026-12-01 from "Ideas for the owner":* the owner's answer on the Running page (`n1123m-earthfall-alive`): Earthfall was earned by the fall that killed the body: **Keep: any landing counts, a fatal one too (recommended)** Kept as built.
- (t1123d-crate-black-hole-tag) **Drop the Cargo Crate from `#void_reclaimer:black_hole_ignores`, so a black hole takes a crate with its cargo like any item.** The tag's reason in the datagen comment is that a removal would leave railgun rows behind. `CargoCrate.remove` already forgets the crate's `CrateList` row on any destroying removal (`CargoCrateGameTests` tests that), so that reason looks weaker than the comment says. Today the edge leaves a crate alone loose and aboard, so a crate that flies into a black hole passes through it. If it is dropped, the new test case turns round (a crate is taken and its row is gone), so it is one line to change. Not built: it is the owner's call and a change in what a black hole is.
  - *Moved 2026-12-01 from "Ideas for the owner":* the owner's answer on the Running page (`t1123d-crate-black-hole-tag`): The T14: should a black hole take a Cargo Crate?: **Keep: a black hole leaves a Cargo Crate alone (recommended)** Kept as built.
- (t1124a-t14-two-gametest-slots) **Let the T14 run two GameTest servers at once, during a full CI only.** Why: the T14's slots are one (`tools/test-slots.sh`), so its full CI is 3,518 s with 2,220 s of restart tests in one lane; two lanes (the code is in `tools/ci-local.sh` already) would bring a CI to about 40 minutes. Not built: the owner's call on the machine, and a client or a second server beside a CI would slow it (the main GameTest step took 1,526 s on the first CI after a reboot and 823 s on the second; a cold cache after the reboot is the likely cause, not shown).
  - *Moved 2026-12-01 from "Ideas for the owner":* the owner's answer on the Running page (`t1124a-t14-two-gametest-slots`): **Keep: one GameTest server at a time on the T14 (recommended)**
- (n1124f-view-rolled-look) **The free-flight mouse turns in the body's rolled frame.** After a rock has held the Mech at a lean, the roll stays (27 degrees in the photo facts), and a mouse move to the right also pitches the view. If that is meant (the SE handling), nothing to do; if not, level the roll on letting go.
  - *Moved 2026-12-01 from "Ideas for the owner":* the owner's answer on the Running page (`n1124f-view-rolled-look`): **It is meant: close this**
- (n1126a-depot-drop-by-water) **Check finding 59 in a copy of the save** (mine a Depot beside a water source, twice) before anything is built or filed.
  - *Moved 2026-12-01 from "Ideas for the owner":* the owner's answer on the Running page (`n1126a-depot-drop-by-water`): **Leave it (recommended)**
- (n1127c-replay-death-restored) **Play the death and recovery from the kept save in a sitting of its own.** The default.
  - *Moved 2026-12-01 from "Ideas for the owner":* the owner's answer on the Running page (`n1127c-replay-death-restored`): **Keep: the restore stands, and a later sitting plays the death and recovery from the kept save (recommended)**
