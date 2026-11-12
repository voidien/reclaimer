## The signal bars and map step down under our toasts (i162, 2026-11-12)

- A milestone toast (and a notice toast) drew over the signal map at the top right for its ten seconds. Now the whole top right corner (`HudCorners.topRight`: the signal bars and the map) starts under the lowest of our toasts on show, and comes back up when it has gone.
- How: each of our toasts says where its bottom edge is as it draws (`HudCorners.noteToast`, read from the toast's own pose, so no reach into vanilla's hidden toast list); the pure `client/hud/ToastClearance` keeps the lowest for a few frames (`ToastClearanceTest`, five tests). The marks' keep-out box follows, since it is read through the same pose. The state is on `ClientResets` ("toast clearance").
- Seen in the headless client at GUI 427 x 240: with a Signal Mapper fitted, the map sat at the top right; a granted milestone's toast came in and the map drew under it, whole.
- **Not seen:** two toasts at once, the corner at other GUI sizes or with HUD scale above the GUI scale, and the signal bars (the test player has no link).
- Known limits: vanilla's own toasts (advancements, recipes) say nothing and still draw over the corner; the corner steps at once, with no slide; on the smallest GUI a tall toast pushes the map past the screen's upper half.

## Decisions pending (for the owner)

- **Toasts over the signal map (i162): the map moves, not the toast.** Default taken, as I recommended on 2026-11-12: the corner steps down under our toasts. The other way was to draw the toast under the map. Also yours: whether the step should slide rather than jump.
