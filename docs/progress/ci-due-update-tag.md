## `tools/ci_due.py` skips a block entity's client-sync methods (2026-11-23, `ci-due-update-tag`)
Built from the owner's answer of 2026-11-23 on the Running page: idea `t1122b-ci-due-update-tag`, "Build it (recommended)".

On 2026-11-22 the `late-machine-goggles` merge added `getUpdateTag` to the Payload Chamber (it returns `saveCustomOnly`, so a client can show the contents), and the word `CompoundTag` in its signature made `tools/ship.sh` print "Full CI: due now". The save format had not changed (`saveAdditional` and `loadAdditional` were untouched), and the Omen ran the 23 minutes of the full CI anyway, as the rule says.

- **The check** (`tools/ci_due.py`): a changed line inside a block entity's `getUpdateTag` or `handleUpdateTag` is not read for saved-data words; what those methods send a client is never kept. The method is found by its declaration (`public` or `protected`, the name and a `(`, one line) and runs to the first line that closes it at the declaration's own indentation; a one-line method is its own line. A removed line is looked for in the old file's methods and an added one in the new file's, by the line numbers of the diff's hunks (`-U0`), so a method the branch adds, one it takes out and one it only changes are all read. Chunk words (`LevelChunk` and the rest) still count inside them: they say nothing about saving, and a chunk change is its own reason for the full CI. The rest of the file counts as before, so a changed `saveAdditional` beside a changed `getUpdateTag` is still "may touch saved data".
- **Tests.** `tools/test_ci_due.py` gains 8 (35 in all): a new `getUpdateTag` is "not due: 4 of 10 game-code merges" (the Payload Chamber's case, which names `CompoundTag` and so was due before); a changed line in both `getUpdateTag` and `handleUpdateTag`; a removed line in one; a line after an inner block of one (the method's own closing brace, not the first brace); a one-line method; a changed `saveAdditional` beside a changed sync method (still saved data); a chunk word inside one (still chunk handling); a `CompoundTag` between two sync methods (still saved data).

- Closes: t1122b-ci-due-update-tag

Seen to fail (`tools/fault.py "tool python3 tools/test_ci_due.py"`, 2026-11-23): 5 of 5 caught after one test was added. The first run caught 4 of 5: the end of a method taken as the first line that ends in a brace, not the one at the declaration's indentation, passed (no test had an inner block), so `test_a_line_after_an_inner_block_of_a_sync_method_is_not_saved_data` was added, and that fault then failed it. The baseline run was green first.
- The skip removed (the saved-word search runs in sync methods again): 11 tests fail, the new ones among them.
- A removed line numbered as an added one (the old and new line numbers swapped): 5 fail.
- A method's end taken as the first line ending in a brace: the inner-block test fails ("due now: this merge may touch saved data (Chamber.java: CompoundTag").
- A method read as running to the end of the file: 3 fail (the `CompoundTag` between two sync methods among them).
- Only `getUpdateTag` recognised, not `handleUpdateTag`: 3 fail.

Client look: not applicable, a tool with no player text.

## Decisions pending (for the owner)
- `t1123a-ci-sync-choices` (default taken: **only `getUpdateTag` and `handleUpdateTag`, and chunk words still count in them**). The idea named those two methods; a block entity's `getUpdatePacket` and `onDataPacket` are also client-sync (a packet, not a save), and none has changed in a merge yet, so they are not added. If the owner wants them too, it is one more name in `SYNC_METHOD`, with a test.
