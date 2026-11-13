## Tools: `ci_due.py` counts a codec field as saved data (2026-11-13)
`tools/ci_due.py` decides whether a merge makes the full CI due by words on the changed lines: NBT words for saved data, ticket and chunk words for chunk handling. A change to a saved record that goes only through its codec has none of the NBT words, so it said "not due" twice in one day: i186 (a job's `id` added with `optionalFieldOf`) and i118's halves, and the person who ships had to remember it. Now `fieldOf` and `optionalFieldOf` on a changed line of game code count as saved data and name the file and the word ("this merge may touch saved data (ReplicatorJob.java: optionalFieldOf)").

- Measured before the change on the last 100 landings on `main`: the old words fired on 9; `optionalFieldOf` alone would have added 3 (the job id, `HintData`'s saved hint times, `OnlineSystems`' saved times), `fieldOf` as well a fourth (`api-system-kind`, which changed `OnlineSystems`' codec). All four are real save changes. Words such as `Codec.INT` or `ModAttachments.X` would have fired on 9 more, mostly screens and tones, so they are not in. A GameTest's own codec field does not count, as before (`gametest/` and its pack are left out).
- Tests (`python3 tools/test_ci_due.py`, 11 tests): `test_a_codec_field_is_saved_data` (both words, the counter still moves) and `test_a_codec_field_in_a_gametest_is_not_saved_data`.

**Seen to fail:** with the two words taken out of `SAVED`, `test_a_codec_field_is_saved_data` fails; put back, 11 of 11 pass.

Rode along: `tools/test_ship.sh` now unsets `GIT_AUTHOR_*`, `GIT_COMMITTER_*` and `CLAUDE_SESSION_URL`, as it already did `SHIP_FOLD`. A shipper that exports the owner's author (the T14's wrapper does) made the test's "another author" commit the owner's, so `tools/verify.sh` failed with "a branch with another author went on" whenever `tools/` changed. Seen to fail: with those variables set and the line taken out, the test fails with exactly that; with it in, `ok ship.sh`.

## Known issues
- A datapack content codec (a recipe or registry element codec that gains a field) also matches, though it is not saved data: the line is "may touch", a person decides, and the cost of a wrong "due" is one CI run that the owner's rule (2026-11-12) wanted after a save change anyway.
