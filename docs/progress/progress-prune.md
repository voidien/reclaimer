## PROGRESS.md's "Decisions pending" holds only what is open; the fold leaves out a bare "- None." (owner, 2026-11-13)
- The owner's answer on 2026-11-13 ("Fold skips + one prune"): the Running Decisions page is where open questions live. `PROGRESS.md`'s "Decisions pending" had 405 bullets from 2026-11-07 to 2026-11-12, every default of those stretches, nearly all answered on the page since.
- 394 of them, with their group lines, moved word for word to `docs/history/decisions-2026-11-07-to-12.md` (95 KB), as the defaults before 2026-11-07 went to `docs/history/decisions-accepted.md` on 2026-11-08. The six bullets of the four rows still open on the page stay (Log 0004's title, who gets the Standing log and its title and hint, the census's unread lines, the hovering drone in the Charging Pad's scene). The eleven bare "- None." lines are gone.
- `tools/progress_fold.py` leaves a note's bare "- None." (or "- None") out of the two lists; a "None:" with words after it stays. Two tests in `tools/test_progress_fold.py`; checked that the first fails with the filter taken out. `HANDOFF.md`'s running-page rule and `docs/progress/README.md` say so.

## Decisions pending (for the owner)
- None.
