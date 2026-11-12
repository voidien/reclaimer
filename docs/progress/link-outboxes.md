## Debug: `link outboxes <player>` (idea i030, 2026-11-12)

The owner's yes to idea i030. The outbox logic (`link/Outboxes`: one look a session, a rebuild when the shell is missing, the copy
ending after two saves) could only be followed in the log. `/void_reclaimer link outboxes <player>` prints one line for each outbox:
the shell's id (first 8 characters), its epoch, "a wreck" when it was one, saved once or not, looked at this session or not, whether
its chunk's entities are loaded, whether the shell is in the loaded world and at which epoch (or "an older copy"), and where.

It reads only: `Outboxes.rows(player)` loads no chunk and changes no state. No saved data changes.

Tests: `OutboxesReadoutTest` (3), `LinkOutboxGameTests.theOutboxReadoutSeesTheShellComeAndGo` (main suite, at 79,950). Fault check, caught:
a row that reads a missing shell as there ("a discarded shell reads ...").
