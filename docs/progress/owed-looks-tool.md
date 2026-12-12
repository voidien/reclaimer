## Tests & debug tools: a check that lists the owed client looks (2026-12-12, owed-looks-tool)
The owner's "Build it" on `n1212b-idea-owed-looks-tool` (2026-12-12). Closes: n1212b-idea-owed-looks-tool

- `python3 tools/owed_looks.py [--since YYYY-MM-DD]`: the merges whose note says "Not seen in a client" for a reason with something to see, and no later "Client look" naming them, oldest first, each with the line that owes it. It reads `PROGRESS.md`'s entries and the unfolded `docs/progress/*.md` notes, so a stretch's batch look starts from a list rather than a hand audit. On main at the time: 46 since 2026-12-01, 48 in all (the older ones are archived in `docs/history/`, which it does not read).
- How it reads: a "Not seen in a client" line owes a look for the known slugs it names in backticks before its first colon (or its own entry's when it names none); a "Client look" line pays it the same way; later entries win, and within one entry a not-seen beats a look (a part left unseen). A reason that says there is nothing to see (a tool, docs, a test, the server alone, a page, no text) owes none: a heuristic, so the list is a start, not a gate.
- Tests: `tools/test_owed_looks.py` (7 tests), run by `tools/verify.sh` when the tool changes; faults by hand: a later look not paying (2 failed), the nothing-to-see filter off (3 failed).
- Listed in `docs/debug-commands.md`.
- Not seen in a client: a tool's text.

Known issues: none.

## Decisions pending (for the owner)
- (n1212c-da-owed-looks-tool) The owed-looks list is a heuristic read of the notes' wording, printed for a person to read, not a check that fails a ship or verify; `tools/ship.sh` does not call it yet. Decided alone (a tool).
