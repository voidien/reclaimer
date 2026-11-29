## link status says a seat link's charge and where its seat is (a debug aid, decided alone, 2026-11-29)
- **What changed:** what a link made from an Uplink Seat held of its seat (`since`, `seatEnd`, the rate it charges at) could be read only in the player file, and whether the seat still stood only by walking to it. `link status <player>` now adds two lines for such a link (`debug/SeatLinkReadout`): "Linked from Uplink Seat 1a2b3c4d, which stands: it has charged the main body for 12.0 s so far, 0.50 energy a second (6.00 at most, as far as its store holds)", or "..., lost 3.0 s ago: it charged the main body for 9.0 s, ..., and charges it no more", with "its Ion Shield Upgrade is on" when the link says so; then "The seat is at X Y Z, by the main body", "No seat with its id is within 3 blocks of the main body (a ship may have taken it along: ...)" or that the main body's chunk is not loaded. The link keeps the seat's id but not its place, so the seat is looked for by the main body. Built from the idea "A debug readout for a link" in "Ideas for the owner" (it carries no id, so no Closes line: it can leave the list by hand at the next prune).
- **The rate is the real one:** `Links.seatChargePerSecond` is the rate `Links.charged` gives the main body as it wakes, moved out of it unchanged so the readout reads the same number.
- **Left:** "at most" is the rate times the time: the main body's store caps the real charge, and the readout doesn't open the saved body to say how full it is.
- **Saved data:** none; read only.
- **Where:** `debug/SeatLinkReadout`, `link/Links` (`seatChargePerSecond`), `command/ModCommands` (`linkStatus`); the `link status` row of `docs/debug-commands.md`; one sentence in `docs/design/plans.md` (the seat's charge).
- **Tests:** `SeatLinkReadoutTest` (standing and found, lost and charged only to the loss, a loss still to come counted as standing and an unloaded chunk said); GameTest `UplinkSeatGameTests.linkStatusSaysTheSeatItsChargeAndWhereItIs` links a player from a seat, reads `link status` through the command, breaks the seat and reads it again. The seat charge tests (`aSeatChargesTheMainBody`, `aSeatAtAStationChargesFaster` and the rest of `UplinkSeatGameTests`) cover the moved rate.
- **Decided alone:** row `n1129c-da-debug-seat-link` (a debug aid, the standing yes for read-only debug commands and the decide-and-log trial).
- Not seen in a client: a debug command's chat lines, read in the GameTest.

## Ideas for the owner
- None new.

## Decisions pending (for the owner)
- None.
