## The Asteroid Tug takes rocks of up to 8,000 blocks (2026-11-13)
The owner's answer on the Running page (`n1113z-tug-cap`, "8,000"), after the bench (`bigRockTowBench`) towed rocks of 512 to 8,000 blocks with no slip and no cost worth measuring: `asteroids.tugMostBlocks` is now 8,000 by default (was 500), and the tug's Replicator description says "about 8,000 blocks". A world whose config file already holds 500 keeps it. Test: `TugDescriptionTest` (the description names the config's default; a fault setting the default back to 500 was caught). Seen in the test client: the row's tooltip reads "no more than about 8,000 blocks".

## Ideas for the owner
- **The Replicator's description box cuts a long description** after four lines with no way to scroll it (the Asteroid Tug's stops at "if it is no more"); only hovering the row shows the whole text. A scroll on the box, or a smaller font there, would let it be read where it sits. Seen while checking the tug's new number, 2026-11-13.

## Decisions pending (for the owner)
- None.
