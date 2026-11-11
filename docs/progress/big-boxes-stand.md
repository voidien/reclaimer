## Big bodies aboard, 6.1a: their boxes stood in a frame (2026-11-10)
The owner's answers on the page "Next Phase Calls 11-10d" (2 of 19): Phase 6 goes first, then G4; build on, the owner flies when they can. This is the first PR of Phase 6. It changes nothing in the game.

- **Finished:** `space/hold/BigBoxes` (pure). `stand` places a big body's hit boxes in a frame's own coordinates: upright along the frame's up, turned about it by the body's yaw there, never pitched or rolled. On a floor it is the turn the body flies level with. `fits` says whether a body stood so is whole inside a field and clear of blocks (touching a deck counts as clear, `CLEAR` 0.0001).
- **Tests:** `BigBoxesTest` (6). Faults caught: the frame's turn left out; the field check left out; the block check left out.
- **Files planned for the rest of 6.1** (rule 2, the owner being away): `Holds.eligible` and `decide` (a parked Frigate or Shuttle), `Holds.sweep` and `worldBox` (several boxes), `HeldMovePayload` only if the body's yaw has to cross, `docs/design/hit-boxes.md`, GameTests in `HeldBodyGameTests`.
- **Known issues:** nothing calls it yet. No in-game check is possible until 6.1b.

## Decisions pending (for the owner)
- **Phase 6's open questions are still on the page** (https://claude.ai/artifact/9EjUAwnE57oHEWoAnEJX76: `big-which`, `big-move`, `big-fit`, `big-tilt`, `ring-slow`). Until answered, 6.1 is built on each one's first option: Frigate and Shuttle first, the Titan last; legged bodies walk, the others park and ride; held only when the body fits whole; flat on decks and plane fields first. Each is a small rule in `Holds` or `BigBoxes` and can be changed.
