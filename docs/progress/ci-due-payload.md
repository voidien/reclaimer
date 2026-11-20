## `tools/ci_due.py` stops reading network payloads and client code as saved data (2026-11-19)

The approved idea `n1117j-ci-due-payload` (the owner, 2026-11-19, the ideas page), with `n1117k-new-block-far` riding along (a skill's text only).

- `tools/ci_due.py`: code in `network/` and `client/` now counts only the words that store something (`SavedData`, `saveAdditional`, `loadAdditional`, `AttachmentType`), as `debug/` already did: a payload carries a `CompoundTag` and a screen reads one, and neither keeps it, so a payload's tag no longer says "Full CI: due now". A due-now line for saved data, chunk handling or a restart test now says the count too ("...; 4 of 10 game-code merges)."), so the count is not lost from a ship's output on those merges.
- `.claude/skills/new-block/SKILL.md`: a new block with a screen is asked whether it is a far screen host, with the contract (the `#void_reclaimer:far_screens` tag, `FarScreenHost`, `FarScreenMenu`, controls only from afar) and a GameTest that opens it from afar.
- Tests: `tools/test_ci_due.py` (27, three new: a payload's and a screen's NBT is not saved data, a stored word in a payload still is, and a restart test's line says the count; the due-now checks now expect the count after the word).
- Seen to fail: 6 of 6 faults caught by hand (`tools/ci_due.py` changed, the tests run, the file put back): `network/` and `client/` both cut from the rule, `client/` cut, `network/` cut, the rule cut for `debug/` too, the count left out of the saved-data line, the count left out of the restart-test line.
- Not seen in a client: tools and a skill only.
- Docs: `docs/debug-commands.md` (the `ci_due.py` row); `docs/approved-ideas.md` drops both rows.
