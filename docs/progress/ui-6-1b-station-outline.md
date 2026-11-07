## UI 6.1b: a station shows what it would gather before it assembles (2026-11-07)
- The second half of UI 6.1. Before, a sneak-use on a Station Core or Anchor assembled at once, and a failure said only "something is in the way" or "too many blocks".
- Now the first sneak-use previews, and a second one on the same heart within 10 seconds does it (the Break Down pattern):
  - an action-bar line says what it would do and how to go ahead ("Gathers 412 blocks, up to 2000. Shift + Right Button again to assemble.", with the player's own keys), or what stops it: how many blocks are in the way and where the nearest is from where you look ("3 blocks are in the way of the landing; the nearest is 4 blocks below you."), how far off level, how many would be outside the world and on which side, or that more than the limit are connected;
  - an outline for 10 seconds: the outer edges of what would be gathered, or of the landing, in cyan (seams between flat faces left out, so a wall reads as one panel), the bounds fainter, and each block in the way, or where the count stopped, as an amber box crossed on every face.
- The second step checks again, so it assembles whatever is connected at that moment. A failed preview arms nothing. A use on another heart previews that one instead. The preview remembers which job it showed: if the heart was assembled or set down in between (by CC, say), the next use previews again rather than doing the other job unseen (`reclaimer`'s review). CC `assemble()` still acts at once.
- Code: `station/Silhouette` (pure: outer edges, joined along their lines), `station/Bearing` (pure: the way and distance in words), `station/PreviewArming` (who previewed which heart until when; forgotten on logout and server stop), `network/StationPreviewPayload` (server to client; at most 65,536 cells, beyond that only the bounds; `CLEAR` takes it away), `client/render/StationPreviewRenderer` (depth-tested lines after entities, corners taken from the camera in doubles; gone with a new level or a logout). The goggles line and the Anchor's status lines name the keys and the two steps.
- Tests: `SilhouetteTest` (7), `BearingTest` (4), `PreviewArmingTest` (6); GameTest `aSneakUsePreviewsThenAssembles` (Aeronautics suite): the first use sends a 4-cell outline and arms, another heart, a failed preview, a preview of the other job and a run-out one don't go ahead, the second use assembles and clears the outline, and the words for a blocked landing.
- **In-game checklist:** build a Station Anchor into a few blocks, sneak-use it: a cyan outline round the blocks and "Gathers N blocks, up to 2000…". Sneak-use again within 10 s: it assembles and the outline goes. Wait past 10 s instead: the outline goes and the next sneak-use previews again. Put a block where the station would land and sneak-use the assembled station: the landing is outlined with the block in amber, crossed, and the line says where it is.

- **Not yet seen in a client** (T14, 2026-11-07): the outline and the action-bar line are covered by the GameTests and unit tests, not by a look. In zero-G Shift thrusts down, so a scripted sneak-use (`quick.sh` with Shift held) drifts off the core before the click, even standing on a barrier. Check the checklist above by hand, or inside a Gravity Generator's field where Shift may sneak.

## Decisions pending (for the owner)
Made by `reclaimer` (the UI owner) without the owner, 2026-11-07:
- **Two steps for a sneak-use** on a station heart, preview then act, 10 seconds apart at most; a failed preview has no second step; CC `assemble()` stays immediate.
- **The outline:** cyan silhouette and bounds, problems amber with a cross, never red, no blinking.
- **The words** (above): plain, no colour names, the player's keys.
Made by this session:
- **Depth-tested lines**, so the outline hides behind blocks like a block outline; the problems are boxed slightly larger so they show at the surface.
- **Direction words** from the way the nearest problem lies most against where the player faces, and up or down against the world.
- **The outline's 10 seconds run on the wall clock**, the arming on game time: after an Esc pause the outline can be gone while the second step still works. It never shows longer than it stays armed, so it stays (`reclaimer`'s review agreed).
- **A hull past 65,536 cells** (only with the config raised past its default of 50,000) shows only its bounds.

## Ideas for the owner
- A `debug use <pos> [sneak]` command that does a use (or sneak-use) of a block from the server as the calling player: a scripted sneak-use can't work in zero-G, where Shift thrusts down, so any sneak-use check (station hearts, Docking Clamp, Break Down) needs it to be seen in the test client.
