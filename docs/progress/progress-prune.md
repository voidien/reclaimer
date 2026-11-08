## PROGRESS.md pruned (2026-11-08)
The owner's ask: prune `PROGRESS.md`, losing nothing. It went from 967 KB to 287 KB. First the 31 waiting notes were folded in. Then:
- Entries folded before 2026-11-07 moved word for word to `docs/history/progress-2026-10.md` (28-31 Oct) and `docs/history/progress-2026-11-01-to-06.md`, in their old order, Known issues included.
- 109 "Decisions pending" first committed before 2026-11-07 moved to `docs/history/decisions-accepted.md`. The owner's answer: a default logged before 11-07 and never overruled counts as accepted. Each line was dated by the first commit that added its text (`git log -S`), not by the fold that moved it.
- 196 decisions from 11-07 and 11-08 stay open, and so do the entries from 11-07 on, the "Phases" list and the closing "Known issues".
- A sorted line-by-line check showed every old line in one of the four files.
- `CLAUDE.md`'s pointer now names `docs/history/`.

## Ideas for the owner
- **A second pass over the 196 open decisions (2026-11-08):** most from 11-07 before 15:58 were probably on the 61-call page you answered then ("keep as built" for all but nine). Matching each one to that page's ids would move most of them to `docs/history/decisions-accepted.md`.
