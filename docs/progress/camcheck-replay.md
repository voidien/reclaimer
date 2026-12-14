## Debug: `/vrclient camcheck record` and `replay` (2026-12-14, `camcheck-replay`)
The owner's Build it on `n1213a-idea-camcheck-replay`: every scripted camera case passes, so the Helm lag the owner saw must come from a real mouse. `/vrclient camcheck record start|stop` records the player's own mouse (each frame's cursor move, by time) and keys (each tick) to `void_reclaimer/camcheck/recordings/<date-time>.txt` (`client/debug/CamCheckRecorder`, the file in `debug/CamCheckRecording`), and `/vrclient camcheck replay <file>` plays it back as a case through camcheck's own frame checks, PASS/WARN line and CSV: at a Helm when recorded at one (seated as the `helm` case seats it, unless already seated), else free on thrusters. Only `client/debug/` and camcheck's own command were touched; camera behaviour is not.

- Tests: `CamCheckRecordingTest` (the file round trip, the cursor played by time once each, refusal by line). Seen to fail with `tools/fault.py`.
- Client look: ~/Projects/reclaimer-audit/solo-1213b/debug-ideas/replay-proof.log (a short Helm-seated mouse move recorded with XTest, replayed through the checks).

## Decisions pending (for the owner)
- (n1213c-da-camcheck-replay) The cursor is recorded per frame and replayed by time (each move once, at the first replay frame past its time), the keys per tick; a seat other than a Helm's is replayed free on thrusters, and the recording stops itself at 5 minutes.
