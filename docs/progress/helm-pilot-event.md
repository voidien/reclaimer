## CC item 2, PR D: `HelmPilotEvent` (2026-11-11)

The event of our own that the Helm's pilot-override CC events need first (CLAUDE.md "Extensibility", rule 4; `docs/design/ships-and-stations.md`, CC: Tweaked track, item 2, "The plan").

- **`api.event.HelmPilotEvent.Seated` and `.Left`** (told only): a player took a Helm's chair, or the one who sat there is gone from it. Each carries the level, the Helm's block, its ship's id (null on no ship) and the player's id and name. Posted from the Helm's own tick (`HelmBlockEntity.tellOfPilot`), so within a tick of the change; one pilot giving way to another in a tick is a `Left`, then a `Seated`.
- **The Helm saves whom it last told of** (`told_pilot`, `told_pilot_name`; new, optional): a Helm is written out and read back when its vessel docks or is let go, with its pilot still seated, and must not tell of them again; and a pilot seated when the server stops is told of as gone when the Helm next loads.
- Row in `docs/design/extension-points.md`; `TestEventListeners.HELM_PILOTS` records the events of Helms on ships named `vr_test_...`.

**Test:** `AeronauticsGameTests.aHelmTellsOfItsPilot` (aero): told once when a pilot sits, with their id, name, the Helm and the level; not again when the Helm is read back from what it saved with the pilot seated; told once when they get up, and the Helm forgets them.

**Not yet:** the CC events `vr_pilot_seated` and `vr_pilot_left` (PR E, on `CCEventBridge`).
