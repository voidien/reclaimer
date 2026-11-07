## UI 4.2h: Esc in Ponder returns to the Codex (2026-11-07)
- Plan step 4.2, the owner's answer of 2026-11-07 on the decisions page ("Esc in Ponder closes everything": "Make Esc return to the Codex (patches Create)").
- Esc in a Ponder scene opened from the Codex's Ponder button now reopens the Codex, on the page it was on, instead of closing every screen. It goes straight back, past any scenes opened from the first one (Backspace and Ponder's back arrow still step back one at a time).
- No patch to Create: `client/screen/PonderReturn` handles `ScreenEvent.KeyPressed.Pre` on Ponder's screens (`NavigatableSimiScreen`). When Ponder's screen history (`ScreenOpener`) holds the Replicator screen, it cancels the key, empties the history as Ponder's own close does, and opens that screen again. Ponder opened anywhere else (the W key over an item, Create's own screens) keeps its Esc.
- No unit test: a key on a screen, checked in the client.
- **In-game checklist:** Codex, Systems, Machines, Ponder: the scene opens. Press Esc: the Codex is back on Machines. Open Ponder again, click a tag or a linked scene, press Esc: the Codex again. Hold W over a Create item in the inventory to open Ponder there and press Esc: every screen closes, as before.

## Decisions pending (for the owner)
- **Esc goes straight back to the Codex** (made without the owner), past any scenes opened from the first, rather than one scene back: Backspace already steps back.
