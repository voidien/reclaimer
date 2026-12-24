## 2026-12-24: the thruster plume test no longer depends on the second it starts in (`plume-test-phase`)
- **The red CI run on be268353f** (51652832637): `aFiringThrustersPlumeIsSentToWhoSeesIt` read `[0, 5]` where it allowed no 0. A thruster also tells who sees it about its charge once a second, with the plume it had the tick before; a test that started on the tick before a whole second got that word first, rightly saying the plume was still out. The mod was right, the test was not.
- The test now always starts on that tick and asks for exactly `[0, 5]`, so it runs the same way every time.
- Not seen in a client: a test alone.
