## Tooling: a known issue says whether a player can reach it (2026-12-13, known-issue-reachable)
The owner's Build it on n1213a-idea-known-issue-reachable (from the jump review: `catch-up-jump-leaves-guest` came from a test that called the carry directly, past the jump rules, and a build, a GameTest and a CC name went on it).
- `tools/known_issues.py`: a fourth optional field under an issue file's area line, `reachable: ` and `yes`, `no` or `unchecked`; any other word is refused with the file named; the built list shows it last in the tail, "(reachable in play: no)"; `--new` takes `--reachable WORD`.
- `docs/known-issues/_layout.md` (and so the list's header): what the field means and when to write it (an issue a test found by calling the code directly).
- Tests: `tools/test_known_issues.py`, `test_reachable_says_whether_a_player_can_get_there`.
- Seen to fail: `tools/fault.py` with `~/Projects/reclaimer-audit/solo-1213a/known-issue-reachable/faults.txt` (the word check and the tail each dropped).
- Ref: `known-issue-reachable`.

## Decisions pending (for the owner)
- (n1213a-idea-known-issue-reachable) Built as answered (Build it): the field's words are yes, no and unchecked.
