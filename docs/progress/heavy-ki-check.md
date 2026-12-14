## Tools: heavy.sh --checks checks the known-issues list before a ticket (2026-12-14, heavy-ki-check)
- The owner's "Build it" on `n1214h-idea-heavy-known-issues`: `tools/heavy.sh --checks` now runs `python3 tools/known_issues.py --check` before it takes a ticket, and refuses (status 2, with the command that rebuilds the list) when `docs/known-issues.md` is out of step with `docs/known-issues/`. Before, a known-issue file without the rebuilt list failed `tools/verify.sh` only after the fault checks had run, and the second verify cost about 6 minutes more (the hud-link-old-worlds builder).
- Tests: three new checks in `tools/test_heavy.sh` (a stale list is refused, runs no step and takes no ticket; a list in step goes on to the steps), both faults caught.

## Decisions pending (for the owner)
- Decided alone (`n1214i-da-heavy-ki-before-ticket`): the check runs before the ticket, not as the batch's first step as the idea said, so a stale list fails in a second with no wait in the queue.
