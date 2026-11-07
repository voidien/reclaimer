## UI 4.6a answer: JEI's Replicator category wears the AI core glyph (2026-11-07)
- The owner's answer of 2026-11-07 on the decisions page ("JEI category icon": "The Replicator tab's own icon", "A drawn AI core glyph (new art)"). Part 2 of two: part 1 (merge dcc9f8a4) drew the glyph on the Replicator's Codex page.
- **The icon:** JEI's Replicator category shows the AI core glyph (`BuiltinCodex.AI_CORE`, the same sprite as the Codex page) instead of the four dust kinds in a square. The Replicator is built into the AI and has no item, so the glyph is its mark wherever it appears.
- Code: `compat/jei/ReplicatorJeiCategory`: `AiCoreIcon`, a 16 by 16 `IDrawable` that draws the sprite with blending on, replaces `DustKindsIcon`.
- **Tests:** none new: it only draws, and `CodexEntryTest.theBuiltInPagesAreWhole` already checks the glyph's PNG is in our assets. Client-checked: the glyph on the Replicator category's tab in JEI's recipe view.
- **In-game checklist:** open the Codex on Systems, choose Tools and press Recipes (or press R over any Replicator recipe): JEI's Replicator tab shows the cyan ring glyph.

## Decisions pending (for the owner)
- **The JEI icon is the same placeholder glyph** as the Codex page (made without the owner); it changes with the art when Retro Diffusion draws the real one.
