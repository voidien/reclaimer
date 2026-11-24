## A ci-reset PR that stops on HANDOFF.md is made again on a fresh main (2026-11-24, `ci-reset-redo-doc`)
From the second full CI of the stretch of 2026-11-23: the script that wrote and shipped its ci-reset PR waited for the heavy lock behind another ship; in that time main moved HANDOFF.md's counter line, `tools/ship.sh` stopped with "These need a person to merge: HANDOFF.md", and nobody read the log until the morning, so the count read 8 where it was 4.
- `docs/testing.md` ("Setting the count back") now says what to do: drop the checkout, branch from `origin/main` again, run `tools/ci_reset.py` again and ship at once; never hand-merge. The redo of 2026-11-24 (`58630228e`) took two minutes.

Seen to fail: a docs-only change; the failure is the one named above, read in `reclaimer-scratch/ci5-reset.log` (SHIP EXIT 1) and redone as above.

Not seen in a client: a docs line, no client look.
