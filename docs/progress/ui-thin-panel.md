## UI redo, step 3: kit 3's thin see-through panel, on the Replicator (2026-12-02)
From row(s): n1202k-ui-art-kit (a new thin "kit 3": a 1 px andesite rim, brass corner studs, a translucent middle; placeholders first), n1202k-ui-backdrop (panels 80% solid by default, with a slider); the plan: `docs/design/ui.md`, "Redo (2026-12)", step 3
- **What changed:** the Replicator is drawn in kit 3: a thin frame round a see-through middle, its boxes see-through panes, so the world shows through the whole screen. The other screens keep kit 2 until their own step.
  - `Kit.panel` (new, the same arguments as `Kit.frame`): a fill of `Kit.HUD_GROUND` as solid as the screen opacity says, under the thin frame `kit/thin_panel` (new placeholder sprite, a 12 px nine-slice with a 4 px border: a 1 px dark outline, a 1 px andesite rim `Kit.ANDESITE` `#5B6166` and brass studs in the corners). `Kit.thinMargin` (8 px where there is room) replaces `Kit.margin` for it.
  - `Kit.pane` (new): kit 3's inset, the same ground again at the screen opacity (a darker well) in an andesite edge.
  - Client config `hud.screenOpacityPercent` (new, 0 to 100, 80 by default, "Screen opacity" in the config screen): how solid the panels and panes are. `client/screen/ScreenOpacity` holds the arithmetic and the default.
  - `Contrast.over`: a colour with alpha drawn over a solid one, for checking what text sits on.
  - `Kit.Framed.frameAreas()` (new, by default the one `frameArea()`): JEI keeps clear of every area a screen lists, for screens drawn in several panels later. The nine container screens that implement `Framed` are unchanged.
  - `ReplicatorScreen`: `Kit.panel` and `Kit.pane` in place of `Kit.frame` and `Kit.inset`; JEI's area follows the thinner margin.
- **Tests:** `ScreenOpacityTest` (new, 3): 80% is alpha 204; the colour kept, 0 clear and 100 solid, clamped outside; `Contrast.over`. `KitColoursTest.everyTextColourReadsOnAPaneOfASeeThroughPanelOverTheBrightestBackdrop` (new): every text colour reads (4.5:1, the red 2.5:1) on a pane over a panel at the default opacity over the brightest stand-in, a sun, under the tint. Client unit tests, `ConfigNamesTest` and `FrameCostCoveredTest` pass.
- **Faults: 4 of 4 caught** (`tools/fault.py`, each failure read): the opacity always solid; the default dropped to 30% (`ACCENT` read at 3.91:1 over the sun); `Contrast.over` drawing below over top; the ground made light (`OK` read at 3.22:1).
- **Client look:** the Replicator at GUI scale 3 over the world and over `/vrclient backdrop sun` (`quick.sh shot thin-world`, `thin-sun`): the thin frame with its studs, the middle see-through (dark slate over space, a lighter slate over the sun), the panes as darker wells, all text readable. The buttons and tabs are still kit 2's (step 4).
- **Placeholder art:** `textures/gui/sprites/kit/thin_panel.png` (12 x 12, drawn to the style guide), for the owner's Retro Diffusion kit 3 art at the same size; its row is in the art list (`tools/art/asset_list.py`, `kit3_thin_panel`, with an RD prompt).

## Ideas for the owner
- None.

## Decisions pending (for the owner)
- (n1202k-da-thin-pane-look) **A pane on a kit 3 panel is the same dark ground again at the screen opacity, in a 1 px andesite edge, with no colour of its own.** I decided this alone (screen look, the decide-and-log trial). Why: two layers of the same see-through ground make a darker well where text sits, which keeps every text colour readable over a sun at the default opacity, with no new colour in the palette.
- (n1202k-screen-opacity-key) **The screen opacity slider is the client config's `hud.screenOpacityPercent`, beside the HUD's `backgroundOpacityPercent`, named "Screen opacity".** A default I took (config, so a question, not decided alone): it sits next to the HUD's opacity in the config screen, a whole percent so the screen gives a slider, as that one does. Recommended: keep.
