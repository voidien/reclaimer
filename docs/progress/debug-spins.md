## `/vrphoto spins`: each nearby vessel's spin as the server sent it beside the poses' (2026-11-19)

The approved idea `n1119f-debug-spins` (the owner, 2026-11-19, the ideas page): spin gravity has been synced from the server since today, and only a server-side GameTest checked it.

- `client/ClientShipSpins`: `/vrphoto spins` (registered beside `/vrphoto fields` in `ClientGravityFields`). For each vessel within 72 blocks (`SpinSync.NEAR` + `KEEP`) that the server sent a spin for, or whose poses this game sees turning faster than the spin gravity threshold: the server's spin and the poses' (`ShipMotion.spin`), each in rad/s about its axis with the point it turns on in the world, and the pull each gives at the player (`SpinFields.fromSent`, `fromPoses`). Then which one flight reads and the spin throw flight feels (`SpinFields.pull`). In chat and the log (`[spins]`).
- Test: `ClientShipSpinsTest.spinsSaysEachVesselsSpinAsTheServerSentItAndAsThePosesShowIt` (a vessel both sent and seen, one seen with none sent, one sent that this game hasn't got, a still spin, the header).
- Seen to fail: 6 of 6 faults caught, by hand through the `fastTest` filter: the two pulls swapped, the still threshold raised, the unplaced centre placed, the reach without `KEEP`, the axis not normalised, the none-sent test reading the poses.
- Not looked at in a client: the readings come from the same `SpinFields` functions flight uses, and only the text is unit-tested.
- Docs: `docs/debug-commands.md` (the `spins` row); `docs/approved-ideas.md` drops the row.
