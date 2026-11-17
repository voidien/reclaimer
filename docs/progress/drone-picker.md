## 2026-11-17: drone takeover 2c, part 1: your drones on the picker
The owner's answers `n1117g-drone-numbers` and `n1117g-drone-death-list` (2026-11-17, both as recommended) are built here. The hop to and from a drone is the next PR.
- **At a seat, and with the Uplink key from your main body,** the picker now offers your helper drones beside your shells. A drone's row reads "Drone 2, 64 blocks" (or "Drone 2, in Ruined Earth"), with its signal, as a shell's does. A pick links you to the drone, the way the takeover (2b) does by id.
  - In code: `Signal.rows` no longer skips drone rows, and `ShellRow` gained a `drone` flag. The row codec is written out by hand, since `StreamCodec.composite` takes at most six fields.
- **One numbering:** drones and shells are numbered together, in the order they went on the list. A shell listed after an older drone moved up by one, once, when this landed.
- **The death screen offers shells only** (`Links.deathRows`), and keeps their numbers, so a shell has the same number there as at a seat. A drone named by a client as the death screen's choice counts as no choice (`Links.chooseWake`). `Links.wakeChoice` reads the choice back, for tests.
- **The hop picker (the Uplink key inside a shell) still leaves drones out,** keeping the numbers, until the hop to a drone is built. Today a hop to a drone would be refused as "not a shell".
- **A working drone's row follows it.** Once a second, when the drone has left the chunk its row names, the row moves to where it is (`DroneRows.moved`, which already did this for a put-back drone's outbox). Before, the row moved only at a level save, every 5 minutes. A link by id looks for the drone only in the 3 by 3 chunks round its row's place (`ShellReach`), so a drone at work would have been "not found".
- `/vrphoto screen shell_picker` shows one drone row, number 8, among its made-up rows.
- GameTest `aDroneIsNumberedAmongTheShellsButNotOfferedAfterADeath` (`DroneRowsGameTests`) checks:
  - one numbering, shell, drone, shell;
  - the drone flag;
  - the death list's shells and their numbers;
  - the death choice refusing a drone;
  - the hop rows leaving out the drone and the worn shell;
  - the rows' wire codec;
  - the row following a drone 20 blocks off.
- `anOwnedDroneIsListedUntilItIsPickedUpOrKnockedDown` now expects the seat to offer both drones, as drones.
- Seen to fail (`tools/fault.py`, 7 of 7 caught):
  - drone rows skipped again;
  - drones taking no number;
  - the death list keeping drones;
  - the death choice taking a drone;
  - the hop rows keeping drones;
  - the codec dropping the flag;
  - the row not following.
  The filtered run of the link and drone GameTests passed, 63 of 63.
- Not seen in a client: the picker's "Drone 8, 64 blocks" line (`/vrphoto screen shell_picker` shows it). The line uses the same layout as a shell's row; PR 4 gives drone rows their icon.

## Decisions pending (for the owner)
- (n1117h-drone-numbers-gap) **A drone picked up or destroyed takes its row off the list, so every row after it moves up by one number.** A shell's row stays for good, gone or not, so a shell never does this. Default: as built, since the takeover's rules about old copies depend on a removed drone's row being gone (`DroneRows`). The other choice is to leave a "gone" row for a drone too, so numbers never move. The cost: the list grows by one row for every drone ever picked up, and the old-copy rules need another look and a review.
