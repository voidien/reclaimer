## Debug: `systems list|forget|clear` (idea i003, 2026-11-12)

The owner's yes to idea i003. The log of systems that came online (`online_systems`, the Codex's Journal rows) could only be read in the
Journal and only grew by fitting parts. Three commands under `/void_reclaimer systems`:

- `list <player>`: the log, oldest first, kind and id on each line (`debug/SystemsReadout`). Returns the count.
- `forget <player> <id>`: takes every entry with that id out, frame or sensor (`OnlineSystems.without`), and sends the log to the player.
  The server's next look, about a second later, logs it again if the body still has it, and fires `SystemOnlineEvent` again. It fails
  with a message when the log has no such id. Ids in the log are suggested.
- `clear <player>`: empties the log; the next look logs the body's frame and sensors again.

No saved data changes shape: the commands store an `OnlineSystems` the codec already writes.

Tests: `OnlineSystemsTest.forgettingAnIdTakesItsEntriesAndKeepsTheOrderOfTheRest`, `SystemsReadoutTest` (3),
`SystemsLogGameTests.theSystemsCommandsForgetAndClearTheLog` (main suite, at 405,000). Fault checks, both caught by the GameTest: `clear` storing the log as it was ("clear left ..."), and
`without` keeping every entry ("forgetting a logged id returned 0").

Not seen in the game: whether the HUD's boot plays again after a `forget` or `clear`. The boot is played by the client watching the
body (`BootLayer`), so it may not; the Journal's rows and the event do follow the log.

## Decisions pending (for the owner)

- **`systems forget` takes an id alone, not a kind and an id.** A size class and a sensor item with the same id would both go. Default
  taken: the id alone, as it is less to type and no built-in id is shared. Say if you want `forget <player> frame|sensor <id>`.
