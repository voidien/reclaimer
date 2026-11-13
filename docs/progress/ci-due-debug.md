## Tools: `ci_due.py` ignores NBT words in a debug command (2026-11-13)
`tools/ci_due.py` said "Full CI due: DebugMenus.java: CompoundTag" for i072's `debug screen`, which uses a `CompoundTag` only to fill a placed block through a save round trip and keeps nothing. Under `src/main/java/com/voidreclaimer/debug/` the loose NBT words (`CompoundTag`, `ListTag`, `NbtOps`, `NbtUtils`, `fieldOf`, `optionalFieldOf`) no longer count as saved data. The words that store something still do there (`SavedData`, `saveAdditional`, `loadAdditional`, `AttachmentType`), and the chunk words count everywhere, as before.

- Narrower than the idea ("leave `debug/` out"), taken alone: a debug command that really kept state would still make the full CI due.
- Tests (`python3 tools/test_ci_due.py`, 13 tests): `test_nbt_in_a_debug_command_is_not_saved_data` and `test_a_stored_word_in_a_debug_command_is_still_saved_data`.

**Seen to fail:** with the debug rule taken out of `hits`, `test_nbt_in_a_debug_command_is_not_saved_data` fails; put back, 13 of 13 pass.

## Decisions pending (for the owner)
- **`ci_due.py` and `debug/` (2026-11-13, the T14):** the idea in "Ideas for the owner" said to leave `debug/` out of the saved-data words. Default taken alone: leave out only the loose NBT words there, keep the words that store something (`SavedData`, `saveAdditional`, `loadAdditional`, `AttachmentType`) and the chunk words. Easy to widen or revert: one regular expression in `tools/ci_due.py`.
