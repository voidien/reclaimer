## 2026-11-19: the held body's eyes and box, rechecked from the code
The `docs/known-issues.md` line about a held body's eyes and box (Held bodies 2.5) was marked "not rechecked". On 2026-11-19 it was read against the code on main, and all three points are still true. Docs only.

- **`getEyeY()` is not hooked:** `HeldEntityMixin` changes `getEyePosition` (both forms), not `getEyeY`.
- **The eyes and box follow `logicalPose`:** nothing in `space/hold` or `HeldEntityMixin` reads `renderPose`.
- **Some entities keep an upright box when held:** the box is set at the head of `Entity.makeBoundingBox`. Vanilla's own overrides in `Shulker`, `Interaction` and `AbstractWindCharge` don't call that method, so the hook never runs for them.

Not seen in a client: docs only, nothing in the game changes.
