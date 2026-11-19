## 2026-11-19: two more held-body known issues rechecked from the code
Two `docs/known-issues.md` lines were marked "not rechecked": a held body's eyes and box (Held bodies 2.5), and the turn within a tick (Fix: a gravity drive cut out at 30 b/s). On 2026-11-19 both were read against the code on main, and both are still true. Docs only.

The eyes and box, all three points:

- **`getEyeY()` is not hooked:** `HeldEntityMixin` changes `getEyePosition` (both forms), not `getEyeY`.
- **The eyes and box follow `logicalPose`:** nothing in `space/hold` or `HeldEntityMixin` reads `renderPose`.
- **Some entities keep an upright box when held:** the box is set at the head of `Entity.makeBoundingBox`. Vanilla's own overrides in `Shulker`, `Interaction` and `AbstractWindCharge` don't call that method, so the hook never runs for them.

The turn within a tick, both points:
- **A vessel's own field doesn't follow its turn within the tick:** `MassPull.lag` makes up only for how far the vessel has moved since its fields were placed. Its javadoc says "A turn within the tick is let go".
- **Held bodies and mobs aboard read the fields once a tick:** `GravityFields.fields` places them once a game tick.

Not seen in a client: docs only, nothing in the game changes.
