## Far list rows follow their machine into a ship and back, and keep its last name (far-rows-follow)

Control Panel plan PR 54, 2026-12-10. Saved data, server. The owner's answers `cp-pin-identity` and `cp-unloaded-rows`.

## What was built
- `link/FarScreens.Row` gains three optional fields: `id` (the machine's stable id, `control/BlockIdentity`), `name` (its own name when last seen, `control/BlockNames`, cut at `NAME_CHARS`, 32, an empty one read as none) and `last_world` (where it was in the world when last seen aboard a ship; empty in the normal world). Each is read leniently: missing or unreadable, it reads as none and the row is kept. `FarScreens.row(place)` and `FarScreens.seen(from, now)` (a row seen again, maybe at a new place, keeping its spot in the list; one machine keeps one row, by place and by id).
- `link/FarScreenPlaces`: a joining row gets its machine's id (`BlockIdentity.idOf`) and name whenever its chunk is loaded. `checked` resolves each row: one with an id is looked up through `control/BlockFinder` first (at its place, else round its last world point, in the world or in a loaded ship; loaded chunks only), so a listed machine a ship is assembled round keeps its row at its place in the plot, and set down, the row follows it back. Not found, a row is read at its place as before: an unloaded chunk keeps it, a loaded one with no far-screens machine (or another ship in its plot) drops it, a machine there keeps it and takes that machine's id. A removed ship's lingering plot is read for its kind only, never given an id. `note` follows a row already at the place first, so a machine set where a listed one stood before a ship took it up does not take that machine's row.
- The kept name is not shown anywhere yet: it is there for the unloaded rows of `cp-unloaded-rows` (a later plan PR).
- `docs/design/plans.md`, "Far machine screens", says so.

## Tests
- `FarScreensTest`: the id, name and last world point round-trip, and a row saved without them (or with none) reads with none and writes none; a bad id or name reads as none, keeping the row, and a long name is cut; `seen` keeps the spot, drops a second row holding the id or standing at the new place, and joins a new row last; `with` keeps the id, name and last world point.
- `FarRowsFollowGameTests` (aero): a renamed, listed Fabricator on a station's deck is assembled: its row is at its place in the plot, aboard that ship, with the same id and name and a last world point at the old place, and it opens from afar there; set down, the row is back in the world with no ship. A row whose Fabricator is broken still drops. An unloaded row with an id, a name and a last world point is kept as it is, and checking the list loads no chunk at either place.
- Restart pair `aFarRowsIdAndNameOutliveARestart` (main; `tools/restart-batch.txt`, the `restart:` matrix in `.github/workflows/build.yml`): a far row's id and name come back after a stop and start, the id still the block's own.
- `tools/fault.py`, eight faults, all caught (`/home/void/Projects/reclaimer-audit/solo-1210/faults-far-rows-follow.txt`): no `BlockFinder` look-up (the row drops on assembly); no last world point (the row stays behind on set-down); no name kept; a gone machine's row kept; an unloaded row read (dropped); `seen` not dropping a second row with the id; a strict name field (a bad name loses the row); the name not read back (the restart pair).

Saved data: the full CI comes forward (workflow rule 8).

## Where the plan differed
- The plan named two new fields (id, name). A third, `last_world`, was needed: a ship set down leaves its plot behind, so the row's place in the plot no longer tells where to look, and `BlockFinder` searches round the last world point (`HudMarks.Pin` keeps the same field for the same reason).
- `tools/restart-batch.txt` and the matrix got the pair as the plan said; `FarRowsFollowGameTests` is in the Aeronautics suite (station assembly), not main.

## Decisions pending (for the owner)
- A row keeps a third saved field, `last_world`, the machine's world point when last seen aboard a ship, so the row can follow a ship that is set down (still a question: saved data; built the recommended way).
- A ship that flies more than `BlockFinder.REACH` (16 blocks) after its far list was last checked and is then set down leaves its row behind: the row stays on the removed ship's plot until a loaded chunk shows it empty or another ship there, then drops (still a question: gameplay rule; checking each ship's rows as it is set down would close it).
- A machine swapped at a listed place (broken and another set there) keeps the row and the row takes the new machine's id, as rows did before ids, rather than dropping (decided alone: no effect a player sees beyond what was there before).
- The kept name is cut at 32 characters, a block name's own limit (decided alone: implementation detail).

Not seen in a client: no text, screen or drawing changes; the kept name is not shown yet.
