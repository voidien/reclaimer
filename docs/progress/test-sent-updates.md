## Tests: a GameTest sees the block-entity updates a test player is sent (2026-12-09, test-sent-updates)

- From n1209e-idea-sent-updates (the owner, "Build it", 2026-12-09).
- `TestPlayers.blockEntityUpdates(player, pos)`: keeps the tag of every block-entity update (`ClientboundBlockEntityDataPacket`) the server sends a test player for one block, until `stopRecording`, beside `record` and `recordPackets`. So a test sees that an update really goes out when a block changes, not only what `getUpdateTag` would hold (a `setChanged()` alone sends nothing). It refuses a player out of view of the block or a chunk not loaded, and takes the chunk off the player's waiting list: a test player acknowledges no chunk batch, so a chunk loaded after its first batch would never count as sent, and the server sends a chunk's changes only to those it has sent the chunk (seen: the fault below).
- The `gametest` skill names it (beside "A menu opened with `player.openMenu`").
- Tests: `SentUpdatesGameTests.aTestPlayerIsSentABlocksUpdateWhenItChanges`: a sign's placing and its text change each send one update holding the text, a sign only marked changed sends none, nothing more while left alone, a sign in a chunk loaded after the player came is sent too, and a player 25 chunks off is refused.
- Seen to fail (`tools/fault.py`, 3 of 3 caught on the final test, baseline green): the waiting-list step dropped ("a sign placed in a chunk loaded after the player came was sent []"; not caught by the first version of the test, whose chunk loaded before the player came, so that case was added), the block's place not matched ("the sign's placing sent []"), the view check dropped ("a player 25 chunks off was not refused").
- Known issues: none.

## Decisions pending
- n1209m-da-sent-updates-chunk: the helper takes the block's chunk off the test player's waiting list (as if sent) rather than having test players acknowledge chunk batches, so no other test's player starts being sent chunks.
