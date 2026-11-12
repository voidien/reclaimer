## Body tab slots on the kit's 18 px slot (i074, 2026-11-12)

- `client/screen/BodyPanel.java`: `STEP` is 18. The mount row, the "Install" candidates grid and the "Queue in the Replicator"
  grid draw `Kit.slot` (18 px, item a pixel in), with the hover fill inside it.
- The mount row: the chosen mount's slot is lit; the mount in use keeps its accent rim, now around the 18 px slot.
- Seen in the client (GUI 427 x 240, Mech, Head socket, a sensor mount chosen): lit slot, kit slots in both grids,
  `quick.sh gui` reports no overlaps. i074 is off `docs/approved-ideas.md`.

## Known issues

- Not seen: the other seven GUI sizes, a grid wide enough to wrap (18 px loses about one slot a row), and the accent rim on
  the mount in use.

## Decisions pending (for the owner)

- **i074, the mount row's states on the kit's slot.** Taken alone: lit for the chosen mount, the hover fill inside the slot,
  the accent rim kept for the mount in use. The other way: keep the mount row's flat squares and use the kit's slot only in
  the grids.
