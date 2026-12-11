## UI: the gravity circle beside the gravity felt (2026-12-11, gravity-circle)

- The UI redo's gravity circle (docs/design/ui.md, "Redo (2026-12)"; the 12-02 audit: Space Engineers' circle at the bottom right that is empty in zero g and fills from the down side). The gravity felt row in the stack right of the hotbar now starts with a 9 px ring (`client/hud/GravityCircle`), in the row's own height so no stack grows, then the numbers: "GRAV 0.2 g", or the new short form "0.2 g" where that does not fit beside the circle (62 px at GUI 320). The ring fills in the accent cyan from the side the pull points to on the screen (`HeldDownMark.of`, the held down mark's math, from the camera's vectors with their roll): a share of its width equal to the pull in g, at least 15% so a weak pull still shows its way, all of it from 1 g. Where the pull points nearly into the screen, the fill grows from the middle (its area that share), dim where it points behind the camera.
- Not in this PR: the held down mark moving into the circle's place (the audit's next step), and the circle's velocity mark.
- Tests: `GravityCircleTest` (5 cases, one seeded over 3,000 ways and strengths: nothing outside the circle fills, a stronger pull keeps every pixel, under half full every filled pixel lies on the pull's side; a pull down the screen fills the bottom; ahead, the middle disc's area is the fill's share; the ring is the edge). Faults: 5 of 5 caught (the fill halved, the fill from the wrong side, pixels past the circle, no least fill, the middle disc's area squared).
- Client look: see below.
- Known issues: none.
- Ref: owner's 12-02 UI redo; audit `~/Projects/reclaimer-audit/ui-1202/audit-1202.json`, "Gravity circle with velocity marker".

## Decisions pending (for the owner)
- n1211n-da-gravity-circle: the gravity felt row starts with a 9 px ring that fills in cyan from the pull's side on the screen, a share of its width equal to the pull in g (at least 15%, all from 1 g); ahead or behind, from the middle. (Decided alone: layout; the fill's scale is a display choice, not a balance number.)
- n1211n-da-gravity-short: where "GRAV 0.2 g" does not fit beside the circle, "0.2 g". (Decided alone: wording.)
