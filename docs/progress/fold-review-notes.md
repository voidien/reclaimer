## 2026-11-18: the fold keeps a note's "Seen to fail" and "Reviewer" paragraphs in its entry (p1116-fold-review-notes)
Approved idea p1116-fold-review-notes (the owner, 2026-11-16, the Prune Agent Ideas page), one of the stretch's tools items.

- `tools/progress_fold.py`: a paragraph in either list (`## Ideas for the owner`, `## Decisions pending`) that starts with `Seen to fail`, `Faults caught`, `Faults seen to fail`, `Faults (`, `Reviewer` or `Review (`, bare, bold or as a bullet, goes to the end of the note's own entry: a bullet with its lines up to the next bullet or blank line, a bare label line with everything up to the next blank line. An idea that only names the reviewer stays in the list. A note with no entry keeps it there, said on stderr.
- Tests: `tools/test_progress_fold.py`, class `Reports` (four tests). Seen to fail, 3 of 3 caught (patched in memory: the move left out, the label matching "The reviewer", nothing taken from a list).
- Docs: `docs/progress/README.md` ("Reports stay in the entry"), `docs/approved-ideas.md` (this item built; p1116-solo-ask-timeout marked done, as the owner set `askUserQuestionTimeout` to 10m on 2026-11-17, Running row `n1116z-ask-timeout-setting`; b1116-prune-lists marked built, done on 2026-11-16 by `prune-owner-lists`, 1f69d4974).

Not seen in a client: tools only.
