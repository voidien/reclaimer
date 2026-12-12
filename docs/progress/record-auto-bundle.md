## Debug: autorecord writes the server bundle on its own (2026-12-12, record-auto-bundle)

- Under the owner's standing yes to play-test data tools for the multiplayer play test of 12-12/13: the server's play-test bundle (`debug record bundle`) was written only by hand, so an operator who forgot the command lost the easiest copy to send. With `-Dvoid_reclaimer.record=true` (`PlaytestRecorder.PROPERTY`), a recording's stop now writes it: `debug record stop` adds a line naming the zip and the server log says when it is written; the server's stop (`onServerStopping`) writes it after the recorder has closed its files and waits for it, at most `PlaytestServerBundle.STOP_WAIT_MS` (60 s), also for a bundle already being written, since its thread dies with the JVM. A failure there is caught and logged and never breaks the stop. No recording running, no bundle: a `stop` and then the server's stop make one. Without the property nothing changes.
- `PlaytestRecorder.stopAndBundle(server, reason, wait, done)`; `PlaytestServerBundle.begin` (shared by the command and the automatic one, which still refuses a second bundle while one is written), `auto`, `await`, `begun` (a count for tests).
- `docs/PLAYTEST.md` §10: the operator's line says the zip is made for them with autorecord on. `docs/debug-commands.md`: the `debug record` and `debug record bundle` rows.
- Tests: `PlaytestAutoBundleGameTests.anAutorecordStopMakesOneServerBundleAndAPlainStopNone` (own batch; sets and restores the JVM property): property off, a stop makes no bundle; property on, `record stop` makes one whose zip exists and is not empty; a second `record stop` and the server stop's path with nothing recording make none.
- Not seen in a client: a server-side file. Not run on a dedicated server's real stop: the stop path is the same method the test calls, with `wait`.
- Ref: `record-auto-bundle`.

## Decisions pending (for the owner)
- (n1211w-da-record-auto-bundle-when) with autorecord on, the bundle is made when a running recording stops, by `debug record stop` or the server's stop, and only then (no recording running, no bundle); a debug tool's behaviour, decided alone.
- (n1211w-da-record-auto-bundle-wait) the server's stop waits at most 60 s for the bundle (and for one already being written), then logs a warning and goes on; the stop command does not wait (its zip is written on its own thread, as the hand-made one); decided alone.
- (n1211w-da-record-auto-bundle-busy) a bundle already being written when a recording stops is not followed by a second one (logged); decided alone.
