---
name: away-work
description: The rules for away-work, the stretch that follows an unattended stretch on a night the owner opted in ("go on tonight"). Use when the solo mod says the owner opted in to away-work, before choosing what to work on, and when writing its morning summary.
---

The rule is in `CLAUDE.md`, the owner's standing rules, "Away-work" (the owner's terms of 2026-11-28, for the first week: 4 hours a night, starting only at a stretch's end, opt-in per night). The solo mod starts it: when the owner said "go on tonight" during a stretch (or `/solo tonight`), the stretch's end is followed, once, by 4 more unattended hours. No opt-in, no away-work: a stretch then ends as it always did.

## First
Close the stretch that just ended as if it were the end: a clean stopping point, the end-of-session rules, its short report with the questions waiting on the owner and where they are written down, and its one-line summary to the phone (`mcp__phone__send`). Then start.

## What to work on, in this order, and nothing else
1. A red `main`, or a full CI that is owed.
2. Answered rows of the decisions pages that are not built yet (`decision-page` skill, "Answers").
3. `HANDOFF.md`'s Next list, top down, skipping every item that waits on the owner (its "Waiting on the owner" names them) and every one marked a later idea.
4. Open lines of `docs/known-issues.md` whose fix needs no decision.

Never: an item that waits on the owner; a new idea without the owner's yes; a number or a balance value (a question stays a question: a row on the Running Decisions page, and its item is skipped); art that costs money; anything on Sable's source; a GitHub call. A choice about tools, tests, debug aids, wording, hints or layout follows the decide-and-log rule while its trial runs.

## Limits
- **One chain a machine.** Before starting, write `~/.local/state/void-reclaimer/away.json`, outside every checkout (`mkdir -p ~/.local/state/void-reclaimer` first; the owner, 2026-11-28: the guard refuses the primary checkout's `.git`, and keeps that refusal): `{"started": "...", "cap_hours": 4, "machine": "...", "stopped": null, "why": null}`. If one is there with `"stopped": null` and younger than 5 hours, another chain is running: do not start.
- **Merges by the normal path only** (`tools/ship.sh`: verify first; the guard refuses anything else).
- **Before the night ends, the full CI runs if one is due (the owner, 2026-11-28).** Ask `python3 tools/ci_due.py --status` with half an hour left (a run takes about 20 minutes on the Omen), and before any early stop: if it says "due soon", "due now" or "overdue", read main's last run on the GitHub mirror (`python3 tools/ci_gh.py`; since 2026-12-09 the full CI runs there) and record a green one that holds the due merges (`python3 tools/ci_gh.py --record`); if none holds them yet, start one (`--start`) and wait for it. A red one gets its fix first, by the rule for a red shuffled run (`docs/testing.md`).
- **Stop for the night**, before the four hours are up, on any of: a red full CI that the first fix does not turn green; a revert of a merge made this night; a usage-limit message; nothing left on the list. To stop: write the summary below, then end the turn; the solo mod asks twice to carry on, and the answer both times is that the night is over and why.
- **The owner types anything:** the night is over; answer them.

## The morning summary
When the night ends (the cap, a stop, or the solo mod's wrap-up message), in this order:
1. Fill `stopped` and `why` in `~/.local/state/void-reclaimer/away.json`.
2. The Running Decisions page gets one section at its top, `h` "Last night", replacing the one before. **Its first line is always the full CI (the owner, 2026-11-28):** "Full CI: green on HASH, seed N", or "Full CI: RED on HASH, seed N: what failed", or, when none ran, "Full CI: not run" with why: none was due (the count), or one was due and the night could not run it (what stopped it). Then: from when to when and why it stopped; the merges by title with hash; what was skipped and why; the usage, if the session shows it. Rows decided alone go in their own section as always.
3. One line to the phone: the full CI's result first (green, red or not run), then the count of merges and why it stopped.
4. A line in the stretch's memory file.
