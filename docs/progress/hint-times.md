## A game time per hint seen (i004, part two; 2026-11-12)

- `hint/HintData` keeps, beside the ids seen, the game time each was seen at (`Hints.see`, so a hint marked seen without a card has one too). The save keeps the old `seen` list as it was and adds a `times` list in the same order; a log with no times saves exactly as before, and an old save's hints read as "unknown" (0). Forgetting a hint forgets its time. Synced with the ids.
- `hint list` shows the time of a seen hint when it has one.
- Tests: `HintDataTest` (a hint keeps its first time; times save beside the old list; an old save has none; a short or negative time list; the synced copy) and `HintGameTests.aHintShowsOnceAfterItsMilestone` checks the time. Fault check: marking seen with time 0.
- No reviewer agent: one optional list with a default, covered by the old-save unit tests.
- Left of i004: the Journal's order itself (client only, its own PR; the order is a row on the Running Decisions page, `n1112w-journal-timeline-order`).
