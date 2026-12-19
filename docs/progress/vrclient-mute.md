## Tools: vrclient-mute, a client that stays connected but goes quiet (2026-12-19, vrclient-mute)

The owner's Build it on `n1218m-idea-vrclient-mute` (a dropped connection could only be tried by pulling a cable; holdack holds back only teleport confirmations).
- Closes: n1218m-idea-vrclient-mute
- `/vrclient mute <ticks>|off` (`client/debug/Mute`): for that many client ticks (at most 2400) the client's own connection drops everything but the keepalive, pong, chat and commands (`MuteFilter`), through `ClientMuteMixin` at the head of `Connection.send`, only on the connection that sends to the server. Dropped, not held; leaving a world ends it (`ClientResets`).
- Listed in `docs/debug-commands.md`.

Tests: `MuteFilterTest` (the keepalive and a command pass; moves, input and a swing do not). Faults: 2 in `~/Projects/reclaimer-audit/solo-1219b/vrclient-mute/faults.txt`. There is no GameTest: the mute is in the client, which the GameTest server has none of.

Not seen in a client: yet to be tried with `mp.sh` (a guest muted past the frame range); left for the stretch's client batch.

Known issues: none.

## Decisions pending (for the owner)
- (n1219b-da-mute-lets-chat) Decided alone (a debug tool): a muted client still sends chat and commands, so a test can drive the server meanwhile; everything else is dropped, not held. Undo: drop chat too.
