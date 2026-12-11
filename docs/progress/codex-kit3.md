## UI: the Codex in kit 3 (2026-12-11)

- The UI redo's step "the Codex and the Journal", its Codex part (`client/screen/CodexView`): Systems' list and page and the Controls table sit in kit 3's panes (`Kit.pane`), no longer the older kit's plum insets, as the Production's and the Journal's panes do.
- Headings are pane headers (`PaneHeader.title`: dim capitals over a 1 px andesite rule): the category headings in Systems' list (cut with "...", whole under the mouse), the "Keys" heading on a page and the Controls table's headings. `CodexView.headingY` puts the rule on its row's last line, so it never touches the row under it in rows 10, 11 or 17 px tall. A 1 px andesite rule closes the chosen page's header (its icon and accent title) above the scrolling text.
- Rows, scroll bars, chips and buttons are as they were (the chips and buttons were already `KitButton` in the thin look). Layout and behaviour are unchanged. All translucency comes from each fill's own alpha (`Kit.pane`). No `setShaderColor` is used.
- The Journal was already on its own panes (`ui-journal`) with an OBJECTIVES pane header, so the step's structural work is done. What is left: the Journal's open-entry title, and the Systems page's title, keep the accent colour as document titles.
- Tests: `CodexViewTest.aHeadingsRuleStaysInItsOwnRow`. Fault-checked: when `headingY` returns the row's top, the test fails ("the rule in a row 17 tall").
- Client look: Systems, Controls and Journal at GUI scale 2 (420 wide panel) and 3 (320) (`~/Projects/reclaimer-audit/ui-redo-1211/codex-kit3-look.sh`, shots `build/client-shots/codex-kit3-*`). The panes and headers read cleanly, and no rule touches a row.
- Known issues: none.
- Ref: `codex-kit3`.

## Decisions pending (for the owner)
- (n1211c-da-codex-headings) The Codex's headings (Systems' categories, a page's "Keys" and the Controls table's) changed from accent-coloured text to kit 3 pane headers in dim capitals over an andesite rule. This matches every other kit 3 pane header.
- (n1211c-da-codex-page-rule) A 1 px andesite rule now runs under the chosen Systems page's icon and title, splitting the fixed header from the text that scrolls under it, as a pane header's rule does.
