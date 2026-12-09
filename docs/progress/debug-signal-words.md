## Tooling: debug signalwords, a signal's broken words at any closeness (2026-12-09, debug-signal-words)

- Lane G's idea n1209m-idea-signal-words-preview, built under the owner's standing yes for read-only debug commands. `/void_reclaimer debug signalwords <kind> [closeness]` prints a signal kind's fragment as the Signal Map shows it at that closeness (0 at the Relic Scanner's range, 1 on the wreck), or at 0, 0.25, 0.5, 0.75 and 1 with none given, so the words of `hud.void_reclaimer.signal_words.*` can be tuned without flying to a wreck. A bare kind is ours; a kind with no lang line says so. Read only.
- It calls the game's own fill-in: `SignalWords` moved from `client/hud` to `relic/` (pure, no client code), so the server command and the HUD share it; its new `key(signal)` gives the lang key to both. `SignalWordsTest` moved with it.
- Tests: `SignalWordsReadoutGameTests.debugSignalWordsSaysTheWordsAsHeard` (the far words at 0, the whole line at 1, the map's own words at 0.5, five steps with none, and a kind with no words).
- Seen to fail (`tools/fault.py`, 4 of 4 caught): the closeness turned round; a kind with no lang line not refused; three steps instead of five; a bare kind not taken as ours.
- Docs: `docs/debug-commands.md` (Readouts), `docs/design/ui.md` (the class's new path).
- Not seen in a client: a debug command's chat output, and `SignalMapperLayer` only takes the moved class and its key function (no change on the HUD); no player text changed.
- Known issues: none.

## Decisions pending (for the owner)

- (n1209m-da-signal-words-cmd) Tooling: `debug signalwords` built under the standing yes, a server command reading the server's language (en_us on a dedicated server, the chosen one in singleplayer); `SignalWords` moved to `relic/` so it is shared, not copied.
