## Replay finding 59 checked: the Depot's drop was not lost, it fell to the near rock (2026-11-26, `replay-1125f`)
Docs only: a correction to `replay-1125e`, whose finding 59 said a Depot mined beside a water source left no drop, unconfirmed.
- **Checked in a copy of the save** (deleted after): a Depot under the water source, mined by the Harvester twice, its drop read every half second. The drop starts at rest in the cell (drops stay put), the water that flows into the cell carries it down 10 blocks in 2 seconds, and below the water the near rock's gravity takes it 30 blocks in 2 seconds to the rock's surface, where it lies.
- **So nothing vanishes.** The Depot I fetched from that rock in the replay was the washing Depot itself. No known issue.
- **What a player meets:** a machine mined out from under water is gone from sight in two seconds, and nothing says where it went. Idea `n1126a-depot-drop-by-water` now asks only whether that wants a word.
- The full CI of the stretch ran on the Omen: green on `ffa4bae47` in 1,194 s.
