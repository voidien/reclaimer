## Debug: unread counts for a body and a Replicator (2026-11-12)
The owner's yes to ideas i142 and i148 (`docs/approved-ideas.md`, "Debug tools"); both struck there.
- `/void_reclaimer body get <player>` adds a line: how many saved sections, modules and handed-back items the body keeps that can't be read ("Unread parts kept: 3 (1 section, 2 modules, 0 items to hand back); a missing addon?", or "none").
- `/void_reclaimer replicator unread <player>`: the same for the Replicator's queued jobs and output items; it returns the count.
- Both lines come from `debug/UnreadReadout`, plain functions of the unread lists.
- Listed in `docs/debug-commands.md`.
- Tests: `UnreadReadoutTest` (three unit tests). No GameTest: the commands only print these lines.
