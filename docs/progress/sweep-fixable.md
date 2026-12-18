## Tools: the known-issue sweep lists only the fixable ones (2026-12-18, sweep-fixable)

The owner's Build it on n1217q-idea-sweep-fixable: two triage agents had read every open issue to find the fixable ones.

- `python3 tools/known_issues.py --sweep --fixable [AREA]`: the sweep as before, less an issue with a `waits:` field and an issue naming a page row (`n1213a-...`, `t1123b-...`) that `docs/history/running-decisions-answered.md` does not hold yet; the first line counts each kind skipped. A row named by a cut prefix (`n1203g-cp2-`) counts as answered when an answered row starts with it.
- On today's list: 168 fixable of 171 open; 3 name an open row.
- Test: `test_sweep_fixable_also_skips_an_issue_that_waits_or_names_a_row_not_yet_answered` (`tools/test_known_issues.py`); faults: the `waits:` skip, the answered check, and the archive left unread (3 of 3 caught).

Not seen in a client: a tool only.
Left: an issue whose text names an answered row only in passing ("as n1201a's answer said") reads fixable, which is right; one that waits on an owner's row only in words, with no row id, still reads fixable.

## Decisions pending (for the owner)
- None.
