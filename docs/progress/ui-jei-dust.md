## UI 4.6a: JEI's Replicator category draws real dust icons (2026-11-07)
- Plan step 4.6, JEI follows the Replicator, part a of four (b: locked recipes hidden until unlocked; c: lookups from Fabricator rows and Body parts; d: the Monolith's button inside its panel). Audit finding C10.
- **Costs:** JEI's Replicator category draws each cost as the kind's own icon (`DustIcons`, as on the Replicator's rows) and its amount, where it drew a plain coloured square.
- **Tooltip:** hovering a cost's icon or number shows the Replicator's own line, "Metallic: 36 held, 10 needed" (`replicator.void_reclaimer.cost_tooltip`), with the dust the player holds now. The gap between two costs shows nothing, as in the Replicator.
- **Category icon:** the four dust kinds' icons in a 2x2 square (the first four in kind order, scaled to 16 px). It was the Dust Sensor's item, which suggested the sensor makes things; the Replicator is built in and has no item.
- No unit test: the change is drawing and a hover inside JEI's category, and the JEI API is not on the unit test classpath. Checked in the client instead.
- In the client (vrtest): the Codex, Systems, Flight, Recipes opened the Thruster's Replicator recipe with the metallic and silicate icons, "10" and "5". Hovering them showed "Metallic: 36 held, 10 needed" and "Silicate: 36 held, 5 needed"; the gap between showed nothing. The category tab showed the four-dust square.
- **In-game checklist:** open any Replicator recipe in JEI (the Codex's Recipes button, or R on a thruster). The costs have dust icons; hover each for held and needed; JEI's category tab shows the four dust icons.

## Decisions pending (for the owner)
- **The category's icon is the four dust kinds in a square** (made without the owner). Other choices were the Replicator's tab icon or a drawn "AI core" glyph; the dust square says what the Replicator eats and needs no new art.
- **The JEI tooltip reuses the Replicator's line** "Kind: N held, M needed" (made without the owner), so the two read the same.
