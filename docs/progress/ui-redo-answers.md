## Docs: the UI redo's answers and plan (2026-12-02)
From row(s): n1202k-ui-backdrop, n1202k-ui-hud-opacity, n1202k-ui-art-kit, n1202k-ui-palette, n1202k-ui-font, n1202k-ui-terminal-tabs, n1202k-ui-terminal-key, n1202k-ui-production, n1202k-ui-catalogue, n1202k-ui-naming, n1202k-ui-gestures, n1202k-ui-machine-standard, n1202k-ui-machine-menus, n1202k-ui-hud-layout, n1202k-ui-hud-modes, n1202k-ui-hud-editor, n1202k-ui-size-class-hud, n1202k-ui-first-look (the "UI Redo Calls" page, all 18 answered on 2026-12-02)
- **What changed:** the owner asked to redo the whole UI in the Space Engineers style (transparency, machine input and output layout, menu systems). An audit of every surface (63 shots, SE research, the code) was published as a proposal page, and its 18 questions were answered: 15 as recommended, 3 changed (a full SE terminal with Control Panel and Info/GPS tabs; I, not E, opens Inventory, and K opens the terminal; the first look grows to the Matter Extractor and the first HUD cluster).
  - `docs/design/ui.md`: a new section "Redo (2026-12)" at the top, with each answer, the plan up to the first look and after it, and the risks every redo PR watches. It wins over the older sections where they disagree.
  - `HANDOFF.md`: "Next" names the UI redo and that its first look waits on the owner's go.
  - Five follow-up rows went on the same page (`n1202k-ui-cp-scope`, `n1202k-ui-cp-rows`, `n1202k-ui-item-transport`, `n1202k-ui-gps`, `n1202k-ui-prospector-key`): what the Control Panel and Info/GPS hold, item transport, and the Ore Prospector's new key. None of them holds up the first look.
- **Tests:** none: docs only.
- **Not seen in a client:** docs only, nothing a player sees.

## Ideas for the owner
- None.

## Decisions pending (for the owner)
- None.
