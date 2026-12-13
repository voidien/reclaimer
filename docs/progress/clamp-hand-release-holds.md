## Ships: a powered Docking Clamp let go by hand stays let go (2026-12-13, clamp-hand-release-holds)
The owner's report (2026-12-13): the base scene's docked vessel could not be undocked by hand. A powered clamp docks whatever touches its face at every look (5 ticks), so a sneak-use release, or a computer's `release()`, was undone a moment later while the power stayed on (the scene's dockmaster keeps it powered). The owner's answer, asked in chat: "stays released".
- `station/DockingClampBlockEntity`: a release while the clamp is powered sets `heldOff` (saved as `held_off`); the power then takes no ship until it goes off (the next look clears it) or nothing touches the face any more (the look finds no visitor there and clears it). A docking asked for (sneak-use on an empty clamp, `dock()` from a computer or a script's `approachDock` (`HelmBlockEntity.scriptApproachDock` calls the clamp's `dockingAsked()`; the xhigh review found it stalled at the face before)) ends it. The search for the ship at the face is one method now (`touching`), used by `dock()` and the look.
- Applies to a computer's `release()` as well as sneak-use: the same undoing hit both (`docs/CC_PERIPHERALS.md`, the design doc).
- Tests: `StationGameTests.aPoweredClampLetGoByHandDoesNotTakeTheShipBack` (released while powered, still let go 20 ticks on and `heldOff`; the ship moved clear, the hold ends). Faults: 2 of 2 caught (the hold not set on a powered release: "the powered clamp took the ship back after a release by hand"; the hold never ending: "the hold did not end once the ship was clear of the face").
- Review (xhigh), left for a follow-up:
  - A pilot flying in by hand to a held clamp sees the approach as ready, but has to back off a cell for the hold to clear.
  - The goggles and `debug clamp` say "Empty: power it to dock" on a held, powered clamp, with no word of the hold.
  - Untested: the power-off way out, `dock()` ending the hold, the `held_off` save key, and `dockingAsked()` from `approachDock`.
  - A power-off shorter than one look (5 ticks) does not end the hold.
  - The hold refuses any ship at the face, not only the one released.
- Not seen in a client: the base scene's release button (being built in `scene-base-ship-door`) will show it.

## Decisions pending (for the owner)
- (n1213a-da-clamp-hand-release-computer) The hold after a release on a powered clamp applies to a computer's `release()` too, not only sneak-use, and it is saved with the clamp; a docking asked for ends it. Undo: sneak-use only.
