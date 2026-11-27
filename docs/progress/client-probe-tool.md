## client-probe-tool: a read-only look inside the running test client (2026-11-27)

The owner's "Build it" on row `n1127a-client-probe-tool`. Replay finding 69 (an addon's storm pushing a flying Mech) was found in the end by a hand-made Java agent attached to the running client; that agent is now a tool.

- `tools/client-test/probe.sh read PATH...` prints values from the client's JVM: `mc` or `some.Class#staticMember`, then fields and no-argument methods joined by dots, private ones too.
- `probe.sh watch PATH SECONDS [THREAD]` waits for the value to change and prints the client's main thread just before and just after, six times, then the frames seen most often around a change. This is what named the storm: the frame that writes a value nothing of ours writes.
- `probe.sh threads` lists the JVM's threads.
- `tools/client-test/probe/ClientProbe.java` is the agent and `Attach.java` loads it; the script compiles them once per version of the source into the temp folder and names the agent class after the source's hash, because a JVM keeps an agent class it has loaded.
- `tools/test_client_probe.sh` runs all three modes against a small stand-in JVM (no game); `tools/verify.sh` runs it when the probe changes.
- Listed in `docs/debug-commands.md` ("Scripts") and named in the `client-test` skill. Tools only: no game code.

Client look: against the running test client (a copy of the save), `probe.sh threads` listed its threads, `probe.sh read mc.player.getDeltaMovement mc.player.tickCount` printed `(0.0, 0.0, 0.0)` and `137`, and `probe.sh watch mc.player.tickCount 2` printed each change (`264 -> 265`) with the render thread's stack before it and the most common frames at the end.

Faults caught: 2 of 2, by the tool's own test (`tools/test_client_probe.sh`, 9 of 9 green before).

Known issues: a method in a path is called on the probe's thread while the game runs, so a getter with a side effect is the caller's to avoid; the script says so.
