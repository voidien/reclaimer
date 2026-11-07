## UI 4.2d: Systems is the Codex's first chip (2026-11-07)
- Plan step 4.2, the owner's answer of 2026-11-07 on the decisions page ("Three chips: Journal, Systems, Controls": "Systems first").
- The Codex tab's chips now read Systems, Journal, Controls, and the Codex opens on Systems until another chip is chosen (it remembers the last one for the session, as before). A log's toast still opens the Journal: `ReplicatorScreen.Start.JOURNAL` picks it whatever was last.
- **Tests:** `CodexViewTest.systemsIsTheFirstChip` (the chip order and the page it opens on).
- **In-game checklist:** in a new session, open the Codex tab: Systems is lit, leftmost. Reach a milestone with only a log (`milestone grant`) and press R while its toast shows: the Journal opens.

## Decisions pending (for the owner)
- **The Codex opens on Systems** (made without the owner) the first time in a session, as the first chip; after that on the last chip chosen, as before.
