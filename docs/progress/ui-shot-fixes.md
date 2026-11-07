## UI fixes from the 7 November screenshots (2026-11-07)
- Four of the six problems found while taking the UI screenshots (https://claude.ai/artifact/NSmqq4p5QKf2qHwB6SP9s3), all client-side:
  - **The milestone tab opens at its start.** Vanilla centres a tab on its whole tree, and ours opened on empty space. `AdvancementTabStartMixin` sets the first scroll for our tabs only, from `client/screen/MilestoneTabStart` (the root at the left edge, halfway down a tall tree; vanilla's centre when the tree fits).
  - **Background opacity is a slider.** NeoForge's config screen gives a slider only to whole-number options with fewer than 256 steps, so the option is now `hud.backgroundOpacityPercent`, 0 to 100. A new key: an old `backgroundOpacity = 1.0` was read as 1 percent when the key was kept, which made the backgrounds nearly clear.
  - **"W A S D" no longer splits across lines** in the flight and Helm hints: the four keys are joined by non-breaking spaces, which the game's line breaker never breaks at, and `assets/minecraft/font/default.json` adds a 4 px space for U+00A0 (the vanilla font had no glyph for it).
  - **The hint card is drawn above the chat**, so a long chat line runs behind the card instead of across its text, and the card hides while the chat is open.
- Tests: `MilestoneTabStartTest` (3). Fault caught: the tab's scroll set back to vanilla's centre. All 1215 unit tests pass.
- Seen in a client (1280x720): the tab opens with the core icon at the left, vertically centred; the opacity slider reads 100 and the old key left the config file; the Helm card reads "W A S D push it along my view," on one line; a long chat line is cut off behind the card; with the chat open the card is gone.
- **In-game checklist:** press L and open the Void Reclaimer tab: its first milestone is in view at the left. Mods, Void Reclaimer, Config, Client, HUD: "HUD background opacity" is a slider at 100. Sit at a Helm (`/void_reclaimer scene ship`, `/void_reclaimer debug sit`, `/void_reclaimer hint show @s helm`) and say a long line in chat.

## Known issues
- At a Helm, chat lines cross the vessel name, heading and pitch rows beside the attitude box (left of the hotbar); seen at 1280x720, GUI 2. For the next PR, with the other HUD overlaps.
- Still open from the screenshots, for the next PR: Jade's box at the top centre draws over the dust readout and signal; marker labels (WRECK) sit on the dust meter at the top left.

## Decisions pending (for the owner)
- **The card over the chat** (made without the owner): the card wins while both show (it lasts about 30 seconds; chat stays readable with T), and it hides while the chat is open. It also now draws above the F3 screen.
- **A space glyph for U+00A0 in the game's default font** (made without the owner): any text with a non-breaking space now shows a 4 px space, the width of a normal one, instead of nothing. Only our two hints use it.
- **The opacity option's new key** (made without the owner): a value set under the old key since last night is dropped and starts again at 100.
