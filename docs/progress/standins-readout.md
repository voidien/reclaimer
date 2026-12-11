## Debug: /vrclient standins names the modules drawn as the stand-in box (2026-12-11, standins-readout)

- From the debug-tools backlog's "The rest" (n1201c-standin-debug, the owner's Later of 2026-12-01: "`debug` names the fitted parts that draw the stand-in shape"), under the briefing's read-only Laters: `/vrclient standins` (`client/debug/StandInCheck`) lists the modules fitted on your body that draw the plain stand-in box because the art has no model for them yet (`ModuleStandIn`), each with its mount ("core/sensor 1"), its item and the box's colour, after a line counting them against all the fitted modules. In chat and in the log (`[standins]`). `BodyPartsLayer.drawsStandIn` is the renderer's own test, so the readout and the drawing agree. Client only, as the models are; listed in `docs/debug-commands.md`.
- Tests: `StandInCheckTest` (new, 3).
- Seen to fail: `tools/fault.py`, 4 of 4 caught: every module named, a modelled one too; the mount counted from 0; the colour cut to four digits; nothing said with no module fitted.
- Not seen in a client: a debug readout in chat, its lines covered by `StandInCheckTest`; to be looked at in the stretch's batch.
- Known issues: none.
- Ref: `standins-readout`.

## Decisions pending (for the owner)
- n1211w-da-standins-client: the stand-in readout is a client command, `/vrclient standins`, rather than a line under the server's `debug`, as only the client knows which models the art has. (Decided alone: a debug aid.)
