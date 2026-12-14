## Docs: the morning's builds and answers, and the pack at protocol 11 (2026-12-14, page-answers-1214c)
- The six "Build it" rows of the owner's 12-14 answers all landed: station-marks-own (23ab27a38), rejoin-hull-place (f4e552961, with the review's must-fix), guard-worktree-q (0b7f416e7, then reclaimer-guard 0.9.3 in 4b2d21cf3 so it installs), heavy-long-hold (ce73eb396), camcheck-sweep-filter (796b8c0f6) and camcheck-parked (1b1fde9e2). Their rows and the six answered since (5 kept, plus the station-mark sharing answer) are in `docs/history/running-decisions-answered.md`.
- The play-test pack is rebuilt from 1b1fde9e2 at protocol 11 (`~/Projects/reclaimer-audit/solo-1212c/pack-1213/`; the b6321a2 pack is in `old-b6321a2/`). `HANDOFF.md`'s pack line says so, its tip to log out seated on a black-hole deck goes (rejoin-hull-place), and the two branches leave its parked list.
- Station-mark sharing, the owner's answer to `n1213c-q-station-marks-sharing` ("A per-station list the builder edits at the Core"), had its design questions asked in the session: the builder picks from the players online on the Core's screen, the builder (or an op) edits it, and CC gets `share` and `unshare` too. The question of what the list gives went unanswered, so it takes the recommended choice: only the mark. It is `HANDOFF.md`'s "Build next".
- The full CI's green run on GitHub, f4e552961 (1,200 s, seed 4108669590), is recorded (`tools/ci_gh.py --record`).
- Not seen in a client: no player text.

## Decisions pending (for the owner)
- (n1214b-q-station-share-gives) What being on a station's list gives went unanswered, so the build takes the recommended choice: only the mark, with screens, drone charging and perks unchanged.
