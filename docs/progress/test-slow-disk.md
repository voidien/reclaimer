## 2026-12-23: the tests wait out a slow disk (`test-slow-disk`)
- The full CI of 4e9255152 went red on `LifterGameTests.aMoveCutInTwoIsSettledAtLogin`: "not lifted". The Lifter lifts a block only once the chunk and the player are on the disk, and gives up after 250 ms so the server never hangs. The runner's disk took longer ("Chunks were not on the disk after 250 ms" one line before), so the Lifter rightly refused, and the test took that for a fault.
- On the GameTest server the wait is now 20 seconds (`WorldWrites.waitMs`, set in `GameTestPack`), for every test that lifts a block or hands a body over. In the game it stays 250 ms.
- Tests only: no numbers, saves or networking changed.
- Seen to fail: with the wait set to 0 in the tests, `aMoveCutInTwoIsSettledAtLogin` fails with the same message as in CI.
- Not seen in a client: nothing in the game changed.
