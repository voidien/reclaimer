## Debug: the play-test recorder writes teleports, and the report leaves their snaps out (2026-12-11, record-teleports)

The owner's yes of 2026-12-11 to "any similar debug tool" for the multiplayer play test of 12-12/13. In the `mp.sh` rehearsal a console `/tp` looked in the report exactly like a lag snap plus a "moved too quickly" pull back; ops teleporting people at the play test would have filled the report with false snaps.

- `debug record` (`debug/PlaytestRecorder`) writes a `teleport` line for every deliberate server move of a player: `mixin/PlaytestTeleportMixin` reads at the head of `ServerGamePacketListenerImpl.teleport(DDDFFSet)`, which every server-side move goes through (vanilla's commands, `ServerPlayer.teleportTo`, a dimension change, a respawn, our own moves). The line has `cause` (command, debug_scene, portal, respawn, hold, correction, other), `site` (the innermost caller, such as `TeleportCommand.performTeleport`), `dim`, `from`, `to` and `distance`. The cause is read from the call's stack (`debug/PlaytestTeleports`, pure, by class and method names; NeoForge runs on Mojang's names), only while a recording runs. Vanilla's own pull backs (`handleMovePlayer`, written as `pullback` already), a join and moves that go nowhere (a wake, a mount) are left out. In a respawn the connection still holds the dead body, so `from` is where the player died.
- `tools/playtest_report.py`: a snap whose sample gap holds a teleport (within 1 s either side) and a pull back within 1 s of one, each with a gap within 8 blocks plus a tenth of the teleport's distance (the snap's last speed allowed for), hang on the nearest such teleport: the player's lines say "N more line up with a teleport", and a new `teleports:` line counts them by cause and lists each with its site, distance, landing and what it explains. A `correction` teleport (our flight check pulling a stuck body out) explains nothing.
- Read only: no save, packet or gameplay change; the lines go through the existing `PlaytestWriter` queue, never written on the server thread.

Tests:
- `PlaytestTeleportsTest` (5 unit): a `/tp`, a `/tp` to another dimension, a debug scene run by command, respawn, hold, correction, portal, other, and vanilla's pull back and a join left out.
- `PlaytestRecordGameTests.aTeleportCommandIsRecordedAsATeleport`: a console `execute in ... run tp` of a test player writes a command teleport line with its site and landing.
- `tools/test_playtest_report.py`: two new tests, a teleport that explains a snap and a pull back (and a correction that does not), and one too far in distance or time that explains nothing.

Not seen in a client: no player text.

## Decisions pending (for the owner)
- `n1211w-da-tp-correction` (decided alone, yours to undo): our flight check's pull-out of a stuck body (`ServerFlightHandler.pullBack`) is written as a teleport with cause `correction`, and the report does not excuse a snap or pull back beside it. Why: it is a correction a player feels, the kind of thing the report is for.
- `n1211w-da-tp-stack` (decided alone, yours to undo): the cause is read from the teleport call's stack (a `StackWalker` of up to 96 frames, only while recording; the innermost frame that names a cause decides, so a debug scene run by command is a scene, and a measuring wrapper further out cannot take over) rather than from NeoForge's `EntityTeleportEvent`, which covers only `/tp`, pearls and chorus fruit. Why: one read spot covers every move, ours included, with no hook in each caller.
- `n1211w-da-tp-match` (decided alone, yours to undo): a snap or pull back is a teleport's when within 1 s of it and its gap within 8 blocks plus a tenth of the teleport's distance (plus the snap's last speed over its seconds). Why: a console tp's pull back has the teleport's own gap; a lag snap beside it rarely matches.

