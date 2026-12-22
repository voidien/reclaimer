## 2026-12-22: Remote control, a full Charging Pad takes a body over from an empty one (`pad-trickle`)
- A body standing on two Charging Pads kept the one that charged it first, even when that pad was empty but for a trickle (20 FE a second is 2 energy), and the full pad beside it gave nothing. Now a block whose power ran short of its charge gives way to one that gives more (`BodyCharge.Now.open`). The same goes for a Helm and a pad.
- It is still one block at a time, but for the second a full pad takes over in. Two trickling pads don't take turns: the one that gives less is not let in. A small charge that only filled the body up is not short of power, so it holds the body as before.
- Tests: `BodyChargeTest.aBlockShortOfPowerGivesWayOnlyToOneThatGivesMore`; `PadBodyGameTests.aFullPadTakesABodyOverFromOneDownToATrickle` (a Mech shell astride two pads).
- Seen to fail: FAULTS_RESULT
- Not seen in a client: nothing drawn changed.
- Known issues: none new; `pad-charges-body` is fixed.
