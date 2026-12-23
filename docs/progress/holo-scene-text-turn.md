## CC: the Holo Projector scene's text on a turned ship (2026-12-23, `holo-scene-text-turn`)

- The known issue `display-holo-3` said that text in a projector's scene leans while its ship is turned. Reading how a ship's block entities are drawn shows it does not: Sable puts the ship's turn on the pose stack, and the text takes only its place from that pose and its turn from the camera. The issue is closed.
- That sum moved out of `ArRenderer.drawLayer` into `HoloTransform.facingText`, unchanged, so a test can hold it.
- Tests: `HoloRenderMathTest.aScenesTextFacesTheCameraOnATurnedShip`, seen to fail with `tools/fault.py` (the ship's turn put on the text: caught).
- Not seen in a client: nothing drawn changed.
- Known issues: none.
