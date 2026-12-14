## Debug: camcheck abort says what it saw; a death no longer stalls a sweep (2026-12-14, `camcheck-sweep-setup`)
Of the last full `/vrclient camcheck sweep`'s 62 non-passing runs, 37 were the harness's own setup failing, each a bare "never held standing" or "never seated" with nothing to say why. A case aboard now watches its wait (`CamCheckMath.SetupWatch`), and its ABORTED line says what it waited for and what it saw: the ticks waited; how many the body was held, standing, with a look, or seated; and the last tick's state (the body's height, place and thrusters, what held it and the frame's up, what it rode, the nearest ship the client knows, how far off and how far its up is tilted). A body that dies mid-run (the ring's rim in survival) used to leave the death screen up, which stopped every later case. Now its case ends ABORTED ("the body died"), the body is respawned as the screen's button does, and the run goes on.

- Tests: `CamCheckMathTest.anAbortSaysWhatItWaitedForAndWhatItSaw` (the watch's counts and words). The death handling is client-only and was seen in the client. Seen to fail: `tools/fault.py`, the standing count taken from every held tick instead of only the standing ones.
- Client look: ~/Projects/reclaimer-audit/solo-1213b/camera-harness/diag1.log. A Titan passed ship-spin three times in a row. In survival, `/kill @s` during `turn` gave "turn: ABORTED, the body died during the case (after its setup): respawned, and the run goes on", and `roll` then ran and passed.
- Left: the root causes of the Titan's held aborts and the lost passenger seat, in their own PRs.

## Decisions pending (for the owner)
- None.
