## Docs: HUD Link Mk II and AR, the design and plan (2026-12-15, mk2-ar-design)
- `docs/design/ui.md`, "HUD Link Mk II and AR": the owner's 12 AR answers (`n1215a-ar-*`) and the stretch briefing's go, written as the spec the PRs build from: the `hud_link_mk2` item and the `#void_reclaimer:ar_links` tag, the global `ar` (groups in three frames, nine shape kinds, look and click events), the limits, reach and lifetime, drawing, and the plan of PRs. Sharing on public channels waits for the HUD's channels.
- Not seen in a client: docs only.

## Decisions pending (for the owner)
- Decided alone (`n1215j-da-ar-names`): the API's names: `ar.isReady`, `getLimits`, `setGroup` (one call makes or changes a group, so it moves, turns and scales it), `removeGroup`, `clear`, `add` (a shape as a table with `kind`), `remove`; options `frame`, `anchor`, `vessel`, `x, y, z`, `yaw, pitch, roll`, `scale`; shape fields `colour`, `alpha`, `through`, `interact`. Few functions, one shape table, as `hud`'s style.
- Decided alone (`n1215j-da-ar-events`): `ar_look, group, name` (and `ar_look` with no names on leaving), `ar_click, group, name` on a use (right-click), which then goes no further; only shapes with `interact = true` send them, so a plain scene costs no look checks.
- Decided alone (`n1215j-da-ar-triangles`): each kind counts as fixed triangles against the 8,192 (box, line, block 12; arrow 24; cylinder 64; sphere 192; text, item 2; a mesh its own).
- Decided alone (`n1215j-da-ar-kinds-fixed`): the shape kinds are a fixed enum, since each needs drawing code; `mesh` covers any other shape.
- Decided alone (`n1215j-da-ar-share-later`): AR is shown only to the placer until the HUD's public channels are built; then sharing lands with them.
- Taken alone, a recipe (`n1215j-ar-mk2-recipe`, the page's recommendation of `n1215b-recipe`): the Mk II costs the Mk I, two circuits and the Vessel Sensor's dust cost, 60 s, at Expansion; a placeholder price.
