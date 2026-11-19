## 2026-11-18: the Helm's computer counts its vessel's wear (block wear PR 8a)
The first part of PR 8, `wear-readout`.

- `blockwear/WearCensus` (new) counts a vessel's blocks that wear by stage (whole, worn, damaged, failing), keeps the places of the worn ones, and counts its ghosts by block.
  - It reads the vessel's loaded plot chunks only (`StationAssembly.blocksOf`), so counting loads nothing.
  - One look serves whoever asks within the age they allow: the repair drone takes one up to 100 ticks old (as before), a computer or a display one up to 20 ticks (`WearCensus.READOUT_TICKS`). A script asking every tick reads a big ship once a second.
  - The ghosts are counted through `Ghosts.of`, so a filled place's ghost is dropped first, as everywhere else.
- `helper/RepairWork` now takes its worn blocks from that look, not a scan of its own, so a drone and a computer on one ship read it once between them.
- The Helm's computer method `getWear()` (`compat/cc/HelmPeripheral`, `docs/CC_PERIPHERALS.md`): `whole`, `worn`, `damaged`, `failing`, `ghosts`, and `missing`, the ghosts by block id. Nil for a Helm on no vessel.
- GameTest `WearReadoutGameTests.theHelmsComputerCountsItsVesselsBlocksByWearAndItsGhosts`:
  - A Helm standing alone reads nil.
  - Built into a vessel with hull plating one whole, one worn, one damaged and two failing, and an iron block, it counts them. One failing hull broken off leaves a ghost, counted under its block id.
  - A block worn further reads as before within the second and as worn a second later.
  - The two failing blocks hang off the iron alone: breaking the inner one of a row split the vessel in two, and the piece that left took its block.
- Checks:
  - The GameTest and `HelperRepairGameTests` pass.
  - Faults, 6 of 6 caught:
    - every block counted whole;
    - no ghosts counted;
    - a look taken every time (the second read changed);
    - a look never taken again (the read a second later was stale);
    - an empty table, not nil, for a Helm on no vessel;
    - no worn blocks given to the repair drone (`HelperRepairGameTests`).
- Docs: `docs/design/plans.md` (PR 8 in four parts, 8a done), `docs/CC_PERIPHERALS.md`.

Not seen in a client: it adds no text a player reads, only a computer's table.

## Decisions pending (for the owner)
- **`getWear()` gives counts and the ghosts by block id, not a list of places** (Running row `n1118c-wear-cc-shape`). The counts say how a vessel stands, and the blocks wanted are what a repair script stocks. A list of every worn place could be thousands of rows. The other ways: a list of places too, capped; or counts only.
- **A computer reads a vessel's wear at most once a second** (Running row `n1118c-wear-cc-pace`). A script asking every tick would otherwise read a big ship's every block 20 times a second. The other ways: every tick; or every 5 seconds, as the repair drone does.
