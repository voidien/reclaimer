## held-eyes-block-screen: a held body whose eyes in its frame are in a block sees that block's screen (2026-11-28)

The known-issues sweep of 2026-11-28 (the owner's briefing: worst-first, one branch each). Vanilla's in-a-block screen (the block's texture over the whole view) looks for its block at a body's world-upright eyes. Since held-ceiling-screen (2026-11-19) `HeldCamera` cancelled that screen for a held body whose eyes in its frame were clear, which fixed a Mech on a ceiling seeing the ceiling's iron; but a cancel can only hide, so a held body whose eyes in its frame were in a block saw no screen when its world-upright eyes were clear.

- **`Holds.eyeBlock` (new):** vanilla's own look (`ScreenEffectRenderer.getOverlayBlock`: eight points, 0.8 of the body's width across and a tenth of its scale along up, the first drawn, view-blocking block) at the eyes in the frame, along the frame's up (or the box's up off its face's axis), in the frame's coordinates. Empty when those eyes are clear; null when the body is not held. `Holds.hidesBlockScreen` now reads it.
- **`mixin/ScreenEffectRendererMixin` (new, client):** `getOverlayBlock`'s answer for a held player is `eyeBlock`'s, so it sees the block its frame eyes are in and nothing when they are clear. `HeldCamera`'s cancel of the screen is gone.
- **Test.** `HeldWorldGameTests.aPlayerWhoseEyesInItsFrameAreInABlockSeesThatBlock`: a Mech held face down on a ceiling one block thick, its world-upright eyes in the air above and its frame eyes in a stone hung below, sees that stone; let go, it is vanilla's. `aPlayerOnAWorldCeilingSeesTheRoomBelow` still holds by the same function.
- The known issue (Held bodies; `docs/known-issues/L63.md`) is deleted. `docs/design/ships-and-stations.md`, Phase 2.5, says how the screen goes.

Faults caught: 1 of 1, after green baselines. `Holds.eyeBlock` answering no block where the eyes in the frame are in one (`Optional.empty()`): the new test failed with "a body whose eyes in its frame are in the stone does not see it", and `aPlayerOnAWorldCeilingSeesTheRoomBelow` with "a body whose eyes are in the stone lost its screen".

Client look: LOOK.

## Decisions pending (for the owner)
- None.
