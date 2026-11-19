## 2026-11-19: a scrapped or landed shell that can't be saved logs what really happens
**What:** a known issue from "Fix: a scrapped or killed shell stays a wreck" (2026-11-11): when a body could not be saved, `Links.saved` logged "so <player> stays where they are" for every caller, which is true of a move and wrong for a scrap or a newly landed shell, where no one moves.

**Built:** `Links.saved` takes the line to log. A move keeps the old line. A scrapped shell's wreck (`Links.salvaged`) logs "A wreck could not be saved, so <player>'s outbox does not hold it as a wreck", and a shell put in the world from no one's hand (`Links.landed`) logs "A shell could not be saved, so <player>'s new shell has no copy in the outbox". Nothing else changes: a failed save still leaves the outbox as it was.

**Also:** the known-issues line about the test client's player drifting 1.4 b/s in `vrtest` now says it was not seen in the 2026-11-19 client looks (0.0 b/s, dampener on, about twenty minutes); the line goes if it stays away.

**Tests:** none new: only the words of an error log changed, on a path a test reaches only by breaking a body's save. The build and the fast tests pass.

Not seen in a client: a server log line on a save that fails.
