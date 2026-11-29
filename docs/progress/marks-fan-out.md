## marks-fan-out: marks on one spot stand side by side (2026-11-28)

The known-issues sweep (the owner, 2026-11-28), L186. Three or more marks on one spot (an ore in a rock, a wreck and a relic behind it, or several things pinned to one stretch of the screen's edge) drew their shapes on top of each other, and only their labels stepped apart.

- **`KeepOut.apart`** (pure): a mark that touches one drawn before it this frame (within `MARK_APART`, a mark's 7 px and two clear, across and up and down) goes to the free spot nearest it along its row, right before left at a tie, kept on the screen; one with no free spot in its row stays. The nearest free spot is always a step from a mark or at the screen's edge, so only those are tried.
- **`HudKeepOut.mark`**: the top pieces' clear, then `apart` against every mark drawn this frame, whichever layer drew it; the list is emptied each frame, and the layers draw in the same order every frame, so a mark keeps its place. Every layer that marks a thing uses it (wrecks, stations, relics, ores, rocks, the death mark, dust echoes, black holes, the way home, `debug markers`). Prograde and a docking target keep their true place (flight instruments); a Gravimeter's label for a hole already marked stays by that mark.
- **`debug markers`** (`/vrphoto markers`): three fake marks on one spot (an ore, a wreck and a relic) to show it.
- Known issues: L186 deleted.
- **Tests.** `KeepOutTest`: three marks on one spot stand at 200, 209 and 191; a free mark stays and one at the screen's right edge goes inward; and a seeded property test, 5,000 crowded frames of up to eight marks on screens 200 to 600 wide, where no mark touches one before it or leaves the screen.

Faults caught: 1 of 1. `KeepOut.apart` keeping every mark where it lands (`if (true) return x;`) fails all three `KeepOutTest` tests (a mark 9 px off, a touching pair in frame 2, the second mark at 200 not 209).

Client look: `hud-marks-fan.png` over eight screen sizes; the wreck, ore and small relic marks at (24, 10) stand side by side above their labels at every scale, none on top of another.

## Decisions pending (for the owner)
- None.
