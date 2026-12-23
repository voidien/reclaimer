## 2026-12-23: the HUD Link Mk II marks the vessels and loose rocks near you (`vessel-contacts`)
- The third piece of the Mk II's navigation (`docs/design/ui.md`, "HUD Link Mk II: navigation"; the page rows `n1215b-contacts-what`, `-rocks`, `-show` and `-range`): the nearest five vessels and loose rocks within 256 blocks, as "Vessel 120 b, closing 4.2", green, amber under 30 seconds to impact and red under 10. What will hit comes first.
- Client only, from what the game already sends: no saves, networking or gameplay. `client/hud/ContactLayer` and `Contact`; `InteriorSpeedLimit.isRock` is public now, for both to agree on what a loose rock is.
- Left: what of the page's contacts is not in this slice is listed in the design doc (names, wider range, dust, pins, a body's alarm).
- Tests: `ContactTest` (5), and the gate and piece lists.
- Seen to fail: 4 of 4 faults (the speed read off one tick; closing and opening swapped; a pass well clear taken for a hit; a small rock on its way left out).
- Client look: seen on 2026-12-23 with one vessel: "Vessel 66 b" when still, "closing 1.4" as it came and "opening 0.5" as it left, and no mark right beside it. In the disc's look a vessel closing at 10.7 b/s was red. Amber was not seen.
- Known issues: none.

## Decisions pending (for the owner)
- (n1223c-da-vessel-contacts) A contact says "Vessel" or "Rock", never a name, until vessels can name themselves; five at most; a loose rock counts from 8 blocks across.
