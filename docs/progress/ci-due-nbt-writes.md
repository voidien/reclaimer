## Tools: `ci_due.py` counts a hand-written save's keys as saved data (2026-11-29)
- **What changed:** a tool fix (decided alone, the trial's rule; row `n1129k-da-ci-due-nbt-writes`). `tools/ci_due.py` judged saved data by type names on the changed lines (`CompoundTag`, `SavedData`, `fieldOf` and the like). On 2026-11-29 two saved keys went in with none on their lines: `ShipSpeeds`' `tick` (bb4ffc3e7) and `kept` (2dc17c93e), written `tag.putLong(...)` and read with `Tag.TAG_LONG`. Nothing said a full run was due soon; one was run after each anyway. It now also counts the NBT write and read words: `putLong` and its kin, `getLong`, `getUUID`, `hasUUID`, and the `TAG_` kinds. Generic getters such as `getInt` and `getString` stay out, since main code uses them for other things. A payload's, a debug command's or client code's keys still do not count (`NOT_KEPT`), nor a sync method's.
- **Tests:** `tools/test_ci_due.py` 41 of 41, two new:
  - `test_a_key_a_hand_written_save_writes_or_reads_is_saved_data`: a `putLong` line and a `TAG_LONG` line are due soon;
  - `test_a_key_a_payload_writes_is_not_saved_data`.
- **Fault check:** by hand, the new words taken out of `SAVED`: the new test fails ("not due: 4 of 10 game-code merges, no saved-data" for the putLong line).

## Decisions pending (for the owner)
- None.
