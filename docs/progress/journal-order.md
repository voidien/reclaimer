## The Journal reads as one timeline (i004, the last part; 2026-11-12)

- The Codex's Journal lists the milestones' logs first, as before, then the hints seen and the "Online: X" rows together by the game time each came at (`client/screen/JournalOrder`, pure; `ReplicatorScreen.logRows`). Rows from before times were saved come first in their old order, hints then systems, so an old save reads as it always did. The owner's answer on the Running Decisions page, row `n1112w-journal-timeline-order`: "Keep: hints and Online rows by time, milestone logs first".
- Tests: `JournalOrderTest` (one timeline; untimed rows first in their old order; rows of one time keep the order given).
- Seen in the client, on the old test world: all nine systems and five hints loaded as "time not saved"; after `systems forget Dev void_reclaimer:mech` and `hint reset Dev void_reclaimer:flight`, the Journal's last rows read "Online: Storm Scanner", "Online: Mech frame", "Hint: Thrusters online" (entries 47 to 49 of 49): the hint sits after the system that came before it.
- i004 is done and off `docs/approved-ideas.md`.
