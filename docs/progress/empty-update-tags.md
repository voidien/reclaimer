## 2026-12-23: every block that empties tells its client (`empty-update-tags`)
- A client skips a block's update when there is nothing in it, so a block that empties goes on showing what it held until its chunk is sent again. The Dust Tank, the Hull Camera and the Cover Frame each did this once and were mended one by one. One test now asks it of every block of ours that sends updates, and any block added later is asked too.
- It named two more, both mended: pooled dust and the Carved Block. Neither could be seen in play today, as each is taken away when the last of it goes. They would have shown it as soon as something emptied one in place, such as a pack or a command.
- Tests: `SentUpdatesGameTests.aBlockWithNothingInItStillTellsItsClient`.
- Tests pass (13 of 13 in a filtered run), and 2 of 2 faults on purpose were caught: each of the two blocks sending nothing again.
- Not seen in a client: nothing a player sees changes.
- Known issues: none.

Decisions pending (for the owner):
- n1222k-da-empty-update-test: one test over all our blocks, and not one for each block. Decided alone (a test).
