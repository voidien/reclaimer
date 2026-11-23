## The Replicator's Collect button says when the inventory is full (2026-11-22, the Omen)
Client only, one screen. Found in the survival run: with every open slot full (a Mech has 27, and a Drone's old parts take a third), "Collect output" did nothing and said nothing, and I took it for a missed click twice.

- `ReplicatorScreen.noRoomFor`: there is output, no open slot is empty and none holds the same item with room. While that is so the button reads "Inventory full" (`replicator.void_reclaimer.collect.full`) and is greyed, as Replicate is when a design can't be queued; when a slot opens it reads "Collect output" again. The two questions are the inventory's own (`getFreeSlot`, `getSlotWithRemainingSpace`), which `InventoryLockMixin` already answers for the body's locked rows, so the button agrees with what the server's add would do.
- No test: the check is those two questions and nothing else. Seen in the client instead (below).
- Not here: a Fabricator's output slots, where a shift-click with no room is vanilla's silent no.

**Client look (the Omen, 2026-11-22, world `vrstar1`, a Mech with 27 open slots):** with all 27 full and an Oak Log in the output the button read "Inventory full", greyed; with one slot freed it read "Collect output", and a press moved the log. A stack that fits an existing stack never reaches the output at all (four Carbon Flakes joined the two held). A trap for whoever repeats the look: `/give` past a full inventory leaves the rest floating beside the body, and they refill any slot that opens.

Closes: n1122b-collect-full-says-so
