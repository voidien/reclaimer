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
