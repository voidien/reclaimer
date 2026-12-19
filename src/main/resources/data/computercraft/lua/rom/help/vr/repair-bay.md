# Repair Bay

Whether the bay is formed, and why not. Its work (`getWork`, `start`, `stop`, `vr_repair_done`) comes with the bay's repairs.

- `getStatus()`: a table: `formed` (boolean; it stays as it was while part of the frame is not loaded), `status`: `formed`, `open` (a gap in the frame, or no box round the bay), `too_small`, `too_big`, `unloaded` (part of the frame is not loaded) or `on_ship` (built aboard a vessel, where a bay does not form), and once formed `holding` (the one vessel wholly inside the box, held still until its pilot or Helm script thrusts), `crowded` (two or more vessels inside: none is held) or `let_go` (the one inside was let go, and is held again only after it leaves the box and comes back); `minSide` and `maxSide` (blocks a side, counting the frame); with a box, `size` (`x`, `y`, `z`) and its corners `min` and `max`; with a gap or a cell not loaded, `at` (`x`, `y`, `z`); holding, `vessel` (its name, `""` for an unnamed one)
