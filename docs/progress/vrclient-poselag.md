## Debug tools: vrclient-poselag, this client's ship poses held back N ticks (2026-12-18, vrclient-poselag)

The owner's Later on `n1201f-vrclient-poselag`, built from the debug-tools backlog (the standing yes for debug tools).
- **`/vrclient poselag <ticks>`** (`client/debug/PoseLag`, 0 to 40, 0 the default and off; with no number it says the lag in force): holds this client's copy of every ship's pose back that many ticks, so held-on-a-fast-deck bugs (the 30 deck) show on any deck in a test client. The seam is the one place the client takes a ship's new pose: Sable's `ClientSubLevel.tick` setting its logical pose from its snapshot interpolator (`mixin/ClientSubLevelPoseLagMixin`, a `@ModifyArg` on that `Pose3d.set`, in the client list). Drawing (the render pose lerps from the last logical pose), held bodies (`Holds.pose`) and the client's collision all read the late pose. No server, save or network code is touched.
- The delay is `client/debug/PoseLagBuffer`, no game classes: each ship's last N+1 poses (copied, as Sable reuses its running pose), the oldest given; a ship seen for fewer updates gives its oldest; a ship not updated in a client tick is dropped (not while paused); 0 forgets every pose. Leaving a world turns it off (`ClientResets`, listed in `/vrclient statics`). Its tick is timed (`FrameCost.POSE_LAG_TICK`).
- Docs: its row in `docs/debug-commands.md`; the backlog line is gone.
- Test: `PoseLagBufferTest` (off passes the pose through; N updates back; fewer updates give the oldest; a gone ship is dropped and starts fresh; the cap held, 0 forgets).
- Faults caught: 5 of 5 (off still delaying, one pose too few kept, the running pose kept without a copy, a gone ship kept, the cap not held). A sixth, a shortened lag keeping its old poses until the next update, was not caught because nothing can see it: that trim was redundant (the update trims) and is gone.
- Not seen in a client: a heavy job held the queue when it was ready, and a test client beside it risks this machine's memory; the switch is a debug aid, its first use on a moving deck is its look.
- Left: nothing.

## Decisions pending (for the owner)
- (n1218h-da-plag-seam) The delay sits on the client's logical pose (a mixin into Sable's `ClientSubLevel.tick`), not only the drawn pose, so held bodies and collision see the late deck as a slow link would. Debug tool, decided alone.
- (n1218h-da-plag-cap) The cap is 40 ticks (two seconds), as the task suggested; a longer lag is no test of a real link. Debug tool, decided alone.
- (n1218h-da-plag-reset) Leaving a world turns the lag off, so a forgotten switch never follows you into the next world. Debug tool, decided alone.
