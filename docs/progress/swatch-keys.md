## The Body tab's colour swatches take the keyboard (i001, the last part; 2026-11-12)

- The swatches (a section's accent row with its no-accent swatch, and the body's Colour or Accent row) are text buttons like the chips: Tab and the arrows reach them, Enter picks the colour, and the narrator reads the row and the place, "Colour 3 of 8" or "Accent 3 of 8" (one new lang key, `narrator.void_reclaimer.body.colour`; the owner's answer on the Running Decisions page, row `n1112w-swatches-click-only`: "Colour N of M (one new lang key)"). The no-accent swatch reads "Accent: None", from two existing words. `BodyPanel.TEXT_SPOTS` went from 24 to 48 to hold them.
- Seen in the client: the eight body swatches listed as widgets; 22 Tabs put the ring on the third and Enter was pressed there. The ring covers the white "chosen" outline, so the shot does not prove the colour changed; a section's accent row was not looked at. The wording was changed from "Colour: colour 3 of 8" after that check and not looked at again.
- i001 is done and off `docs/approved-ideas.md`.

## Ideas for the owner

- **A chosen swatch that has the keyboard's ring shows only the ring** (the cyan ring sits where the white "chosen" outline is). A second, inner outline for "chosen" would show both.
