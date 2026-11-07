## UI 4.2i: change keys inside the Codex (2026-11-07)
- Plan step 4.2, the owner's answer of 2026-11-07 on the decisions page ("Change Keys opens vanilla's Key Binds": "Edit keys inside the Codex").
- On the Codex's Controls, every key row now changes its key in place. Hovering a row highlights it and says "Click to change this key, then press the new one. Esc keeps the old one." A click selects it and its key reads "> Press a key <". The next key pressed becomes its key, saved to the options at once (`Options.setKey`, then `KeyMapping.resetMapping`). The middle and side mouse buttons bind too; a left click elsewhere or on the same row, a right click, or Esc gives up and keeps the old key. While a row waits, every key goes to it first, so R and E bind rather than switch tabs, and Esc doesn't close the screen. Changing chips stops the wait.
- A key changed here is bound alone: one that had Ctrl, Shift or Alt with it loses that. Change Keys stays on Controls and opens vanilla's Key Binds, for other mods' keys and for keys with a modifier.
- **Tests:** `CodexViewTest.aClickFindsTheControlsRowUnderIt`, `onlyTheMiddleAndSideButtonsBindAKey`.
- **In-game checklist:** Codex, Controls: hover "Toggle Signal Map": the row lights with the hint. Click it: "> Press a key <". Press P: the row reads P, and P opens the map in the world. Click it again and press Esc: still P, and the screen stays open. Click it, then press the middle mouse button: "Middle Button". Rebind it to M afterwards.

## Decisions pending (for the owner)
- **Keys are bound alone, without Ctrl, Shift or Alt** (made without the owner); modifier combinations stay in vanilla's Key Binds, which Change Keys still opens.
- **Left and right click don't bind** (made without the owner): left chooses another row and right gives up, so a stray click never binds a key to a mouse button; the middle and side buttons do bind.
