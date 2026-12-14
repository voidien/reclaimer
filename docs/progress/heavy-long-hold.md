## Tools: `heavy.sh --queue` names a long hold and the light lane (2026-12-14, heavy-long-hold)
- The owner's "Build it" on `n1213c-idea-heavy-long-hold`. A 35-minute client sweep held the heavy lock on 12-13 while builders' small checks waited behind it, one for 70 minutes. `tools/heavy.sh --queue` now prints `long hold: past 15m00s; …` under the holder's lines once the holder has held the lock longer than `VR_HEAVY_LONG_HOLD` seconds (900), naming `tools/light.sh ./gradlew compileJava compileTestJava fastTest`, so whoever looks at the queue can run a small branch's compile and fastTest there instead of waiting. Of the idea's two options, the warning was built; client scripts got no time cap, since `camcheck.sh` and the looks already stop at their own waits.
- Tests: `tools/test_heavy.sh`: a hold under the limit says nothing about its length; with `VR_HEAVY_LONG_HOLD=1`, the line comes right under the holder's guess line. Seen to fail: with the old `heavy.sh` back, the second check fails (0 lines).
- Not seen in a client: no player text.

## Decisions pending (for the owner)
- (n1214a-da-heavy-long-hold) Of the idea's two options, the long-hold line in `heavy.sh --queue` was built, at 15 minutes; client scripts got no time cap. Keep or Undo it.
