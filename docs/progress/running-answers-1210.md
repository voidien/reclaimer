# Running page: the 12-10 answers archived; old pending bullets moved as kept

- The owner answered all 155 open rows of the Running Decisions page on 2026-12-10: 151 as recommended (Keep or Later), `n1210n-idea-row-of-factory` changed to Build it (branch `control-row-of`), `n1210n-q-drone-ship-ids-on-item` Follow-up (branch `drone-ship-ids-on-item`), `n1210n-q-dev-sodium` Load it (branch `dev-sodium`), `n1210n-sw-light-gradle-not-heavy` Dropped. Every answered line moved word for word to `docs/history/running-decisions-answered.md` (`build.py trim ... all`); the page keeps no open rows.
- `progress_fold.py --move-answered` moved the 10 "Decisions pending" bullets whose rows are answered.
- `n1210n-q-stale-pending-bullets` ("Move them as kept"): the 20 bullets dated 11-18 to 12-02 whose row ids are on no page and in no archive moved word for word to `docs/history/decisions-pending-answered.md` under one heading naming the row. This was the one hand edit of `PROGRESS.md`, as the owner's answer asked; the guard's warning was read.
- The fold still does not fit: "Decisions pending" would be 58,167 characters against 45,000, because 142 bullets in the waiting notes carry no row id (about 30,900 characters), so the fold cannot see that their rows are answered. The notes wait as files.

## Ideas for the owner
- (n1210n-idea-pending-bullet-ids) A "Decisions pending" bullet in a note gets its Running page row id when the row is made, and `progress_fold.py --check` refuses a new one without it, as it does for ideas: then an answered row's bullets always leave at the fold and the cap stops blocking it.

## Decisions pending (for the owner)
- None.

Known issues: none.
Not seen in a client: docs only.
