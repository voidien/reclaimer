## HUD: top-centre lines wrap onto two rows at most (2026-11-11)
The owner's answer on the running decisions page (`n1111c-top-wrap`): two rows at most, not three.
- `HudPiece.centredIn` wraps a weather or Ore Prospector line onto a second centred row; a line that would need a third is cut with "..." as before the wrap (`HudPiece.MAX_CENTRED_ROWS`). Right of the hotbar a line still wraps onto three (`MAX_ROWS`): the answer was about the top centre.
- Unit test `HudShortFormsTest.aTopCentreLineWrapsOntoTwoRowsAtMostAndIsCutPastThat`, fault-checked.
- Docs, riding along: the owner's Colossus answers (the size class above the Mech) in `docs/design/body.md`, `docs/design/hit-boxes.md` and the build order in `docs/design/plans.md`. No code: it is built after the approved work.
- `HANDOFF.md`: code merges since full CI: 3.

## Decisions pending (for the owner)
- **Colossus, one box at scale 5.** One vanilla box is 3 x 3 x 9 blocks and never turns or pitches: the arms pass through walls and a Colossus flying nose-down is longer than its box. The Mech has the same gaps, too small to see. Default: one box, as answered. Alternatives: a few boxes along the model as the big bodies have, or one box plus boxes for the arms only. On the running decisions page (`n1111h-colossus-box`).
