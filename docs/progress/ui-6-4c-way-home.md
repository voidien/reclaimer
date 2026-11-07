## UI 6.4c: a marker for the way home on Earth (2026-11-07)
- Plan step 6.4c, with `reclaimer`'s rulings of 2026-11-07: on ruined Earth, an edge marker points at the return gate to deep space.
- **The marker** (`client/hud/WayHomeLayer`, layer `void_reclaimer:way_home`): the gate's two posts, "‖" (`MarkerShape.GATE`, a shape of its own in `KINDS`), in the accent colour (`Kit.ACCENT`, the owner's answer of 2026-11-07), labelled "GATE n b", pinned to the screen edge in the gate's direction and kept clear of the HUD's top pieces through `HudKeepOut`, as the death and station markers are. It shows once the gate stands and not within 16 blocks of it. It points at the middle of the gate's opening. It can be hidden by id (`hud.hiddenLayers`, whose comment and `ui.md` list name it).
- **The gate reaches the client:** the `portal_links` attachment of the Earth level is now synced to every client in it (`PortalLinks.STREAM_CODEC`: the gate, and the exit the way back leaves by). Before, only the server had it.
- Tests: unit `PortalLinksSyncTest` (2: nothing, and the gate and exit whole, round trip with nothing left over), `WayHomeLayerTest` (2: no gate, no marker; the middle of the opening), and `MarkerShapeTest`, which now covers the gate's shape (its own, centred, clear of its label).
- **In-game checklist:** go down through an Atmospheric Portal (the return gate is built where you land), fly 30 blocks away: a pale cyan "‖" with "GATE n b" points back at it, at the screen's edge when the gate is behind you. Within 16 blocks it goes. In deep space it never shows.

## Decisions pending (for the owner)
- **The way home looks like "‖", labelled "GATE n b"** (`reclaimer`'s shape and words, made without the owner; the colour is the owner's answer of 2026-11-07, the accent colour): the triangle is taken by wrecks, shells and home in deep space.
- **Hidden within 16 blocks of the gate** (made without the owner), as a station is within 24 and a wreck within 8.
