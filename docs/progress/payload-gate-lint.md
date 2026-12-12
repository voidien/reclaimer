## Tests: every client-to-server payload is gated or says why not (2026-12-12, payload-gate-lint)

- `PayloadGatesTest` (a `fastTest` unit test) reads `ModPayloads` and lists all 41 `playToServer` payloads. Each must reach a gate token in its server handler or a method of the same file the handler calls straight (`ImpactReports`' per-tick gate, `ControlSettingPayload.spend`, or an `AskLimit` / `AskLimit.Budget` field's `ask` / `take` in a file that declares one), or be listed in the test's `NO_GATE` with a one-line reason. It fails naming the payload for a new ungated, unlisted one, for a listed one that is now gated, and for a listed one no longer registered. 8 are gated (BodyCrash, BodyPush, RenameBlock, PinBlock, ControlSetting, AskFarScreens, AskControlRows, AskBlockName); 33 are listed, each reason written after reading its handler (menu `stillValid`, reach checks, cooldowns, codec caps, the player's own state). `AskJumpListPayload` is listed, not gated: its answer is built from the asker's own marks and cores, a drive only within `DRIVE_REACH`.
- One looks unguarded: `BlueprintFilePayload` reads and sends up to 1 MB per ask with no limit (known issue `blueprint-file-ask-unlimited`, listed as `UNGUARDED`). Not fixed here.
- Not seen in a client: no text a player reads.
- Closes: n1212b-idea-payload-gate-lint
- Tests: `PayloadGatesTest` (2 tests); `tools/fault.py`: 4 of 4 faults caught (AskBlockName's limit taken out, BodyCrash's ImpactReports gate taken out, a playToClient payload registered as playToServer, a listed payload no longer registered).
- Ref: `payload-gate-lint`.

## Decisions pending (for the owner)
- (n1212c-da-payload-gate-lint) A test, decided alone: what counts as a gate token (ImpactReports, the shared `spend` write budget, an AskLimit's `ask` or a Budget's `take`, in the handler or a same-file method it calls straight; a cooldown or check in another file is a listed reason instead), and that the lint is a `fastTest` unit test reading the source. Options: Keep (recommended) / Undo it.
