## UI 7.1a: the Ship size class shows as Frigate (2026-11-07)
- The owner's call on the plan page (2026-11-06): the size class's display name is **Frigate**; its id `ship` stays. Display text only: item and recipe ids (`ship_keel`, `ship_shell`, `ship_core_kit`), the size class and chassis ids, saves and datapacks are untouched.
- `datagen/ModLangProvider`: "Remote Shell: Frigate", "Frigate Core Kit", "Frigate Keel", "Frigate Bow", "Frigate Bridge", "Frigate Wing", the socket "Frigate keel", the chassis and size names, the Frigate pieces' descriptions and tooltips, the cosmetics' tooltips, the Core Mk III, Uplink Module, Gyro Stabiliser and Ion Drive descriptions, the trim message, the Starship log's "frigate-sized body". 38 lines.
- `ClientConfig` cockpitCamera comment (the config screen's tooltip): "a big body (Frigate, Shuttle, Titan)".
- The showcase's holo labels: the Ship shell and Shuttle shell exhibits, the Earth gate, the test starship.
- `docs/design/body.md` ("Size classes"), `docs/design/ui.md` (the plan line).
- Not changed: ships built from blocks (7.1b makes them "vessels"), story ships in the relic logs, debug output (`ShipOverlay`, `/void_reclaimer ship ...`), code comments, the Starship milestone's name.
- **In-game checklist:** open the Replicator: the Frigate pieces read "Frigate Keel" and so on, and "Remote Shell: Frigate"; `/void_reclaimer showcase kit ship` then the Body tab: the chassis reads "Frigate".

## Decisions pending (for the owner)
- **What reads Frigate** (made without the owner): every text naming the size class or its pieces, including item names ("Frigate Keel", "Remote Shell: Frigate", "Frigate Core Kit"). The pieces with no "Ship" in their names (Hull Segment, Engine Nacelle, Hardpoint and the rest) keep them.
- **The Starship milestone keeps its name** ("Starship", the milestone that opens the Frigate's drafts); its log now says "a frigate-sized body".
