## 2026-12-21: A Mag Clamp says its state on the goggles (`mag-clamp-goggles`)

Found by reading the code in the known-issues sweep.

- A Mag Clamp that pulled nothing told why only to a right-click, for a moment. Engineer's Goggles showed nothing over it, and Jade only its energy.
- The goggles now say what the click says (off, locked on, pulling, not enough energy, nothing in front of its face and so on), in gold when something is wrong, and its power under it. Jade shows the same line. A stalled pull has a shorter line there: "The pull brings it no closer: turn it off and on".
- The client is sent the status and the power once a second at most, and only when they have changed. The status is not saved, as before.
- What a clamp does, and what a click says, are as before.
- Docs: `docs/design/ships-and-stations.md`, the Mag Clamp.
- Test: `MagClampGameTests.aMagClampWithoutEnergyPullsNothing` loads what a client is sent and reads its lines.
- A row on the Running page (decided alone, yours to undo): `n1221n-da-mag-clamp-goggles`.

Not seen in a client: the test reads the lines; they show where every other block's goggle lines do.
