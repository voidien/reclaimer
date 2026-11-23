## A unit test for the Helm's speed cap with a turn asked (2026-11-23, `helm-cap-turn-test`)
Built from the known issue "Helm cap: the turn keys and mouse are not held back" (`docs/known-issues.md`, the Helm), the stretch's known-issues sweep (idea `t1123b-helm-cap-turn-test`, from the recheck of line 82 in `known-issues-recheck6`: every cap test of `ThrustAllocatorTest` passed `NO_TURN`). A test only: no game code is changed.

- **The test.** `ThrustAllocatorTest.atTheCapTheKeysAddNothingToWhatAYawTurnAlreadyPushesAlongTheDrift`. A ship with two stern engines a block either side of the middle (either one yaws the ship as it pushes forward) and a small bow jet flies at the cap (100) on a drift of (80, 0, -60) with the forward key held. With no turn the engines are mostly shut (`capShare` under 0.5). With a yaw turn of 0.3, 1 and -1 asked, `capShare` is asked with that turn; the push along the drift of the throttles for the held keys plus the turn must not be more than the turn's alone (and the turn alone does push along the drift: 1.8 and 6.0 here, which is the known issue itself, the turn is not held back).
- **What it leaves.** The known issue stays as it is: a turn that needs a main engine still gains a little over the cap. The test pins only that the keys do not add to it; it does not pin the turn's own push, so a later fix that holds the turn back needs no test change.

**Result.** The test passes (`tools/light.sh ./gradlew fastTest --tests ...ThrustAllocatorTest`, 2026-11-23). No game code is changed and no finding comes of it.

Seen to fail: `ThrustAllocator.alongWith` given an empty turn in place of `turn` (so `capShare` ignores the turn, as the old tests did): the test fails, "the keys added to the turn's push along the drift at yaw 0.3: 2.1 over 1.8" (the other tests stay green, the source restored from a copy and `git status` clean of it).

Client look: not applicable, a unit test of the thruster allocator; no screen, model or text is changed.

- Closes: t1123b-helm-cap-turn-test
