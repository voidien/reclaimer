## UI 6.5c, the owner's answer: "Shield Up" (2026-11-07)
- The owner's answer of 2026-11-07 on the decisions page (https://claude.ai/artifact/CMS2fv2ALcGZQ365tAcaLG, `shield-title`): the Climate Shield's title is **"Shield Up"**, with the same subtitle. The title's lang text changes from "Climate Shield"; the key and `ClimateShield.announceTo` stay. `HudShortFormsTest` still checks that both fit a GUI 320 wide.
- The subtitle now reads **"The storms are over."** (it was "is up. The storms are over.", written to follow "Climate Shield").
- Docs: `docs/design/earth.md` (the 6.5c line) and the `announceTo` comment.
- Seen in the client: "Shield Up" over "The storms are over." after `/void_reclaimer debug shield down`, then `up`, on Earth.
- **In-game checklist:** `/execute in void_reclaimer:ruined_earth run tp @s 100 150 100` (creative), `/void_reclaimer debug shield down`, then `/void_reclaimer debug shield up`: "Shield Up" over "The storms are over.".

## Decisions pending (for the owner)
- **The subtitle drops "is up."** (made without the owner): "the same subtitle" kept as written would read "Shield Up" over "is up. The storms are over.", which says "up" twice and starts mid-sentence. It is now "The storms are over.". If you meant it word for word, it is one lang line in `ModLangProvider`.
