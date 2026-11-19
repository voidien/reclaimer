## The hop-from-a-drone restart test waits for the old copies (2026-11-19)
The full CI on bcb0d21f7 (the Omen, 1314 s) was red on one step, `restart-aHopFromADroneOutlivesACrash`: "the shell's old copy is still there beside the link", 10 ticks into the AfterRestart half. A race in the test, not in the game. After the crash the drone's old copy loads from disk with the same id as the drone the outbox makes again, so the test's wait for "the drone made again" was met by the old copy at once; 5 ticks later the shell's old copy had not yet had its own check, which comes once a second (`BodyHost`'s stale check, every 20 of its ticks), and so was still there. Every other step was green: build, tools, both GameTest suites, datagen, the bench and 49 of 50 restart tests.

- `DroneHopGameTests.aHopFromADroneOutlivesACrashAfterRestart` now waits for the drone at the link's number (the one made again, not the old copy) and then for the shell's old copy to go, instead of asserting a set number of ticks after the first drone it sees. The checks after (one drone, its stack, the wake, the gold) are as before.

Seen to fail: with the old copy's removal taken out (`BodyHost.tick`'s `Links.replaced` check never true), the AfterRestart half failed on its timeout with "the shell's old copy is still there beside the link".

Not seen in a client: a test-only change.
