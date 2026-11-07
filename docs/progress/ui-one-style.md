## UI 4.3a: one set of text colours, purple out of the Monolith and Probe (2026-11-07)
- The first half of plan step 4.3 (one style). Twelve screens each kept their own text, dim and accent colours (five greys, three light blues, a purple and three reds); they now take one set from `client/screen/Kit`: `TEXT`, `DIM`, `ACCENT` (the light AI cyan), `OK`, `CAUTION` and `CRITICAL`, as in the style guide (`docs/design/ui.md`).
- Purple is gone: the Monolith's and the Probe Launcher's titles are the light cyan, the Probe chart's range ring the kit's cyan, and a held Blueprint's wanted sockets in the assembly view white (as the new-design dot). The body's paint palette still offers purple: that is the player's choice.
- Red now means only empty or broken: no power (the Replicator's "paused"), a part worn past use, a queued job that can't be read back. A warning the player can act on is amber: too little dust for a recipe, an overloaded frame, a rule the body breaks, a worn part that still works, the cancel × under the mouse, a worse stat in the assembly view.
- The Backup Core's sunlight bar is cyan (energy), not yellow; the respawn cards' names no longer dim when not chosen (the rim says which is chosen).
- Tests: `KitColoursTest` (2: every text colour reads at 4.5:1 or better on the panel's middle, the inset and a row; no screen keeps its own `TEXT`, `DIM`, `ACCENT` or `WARN`, or the retired purple). Faults caught: the status red as the text colour (2.68:1); a Monolith with its own purple `TEXT`.
- Seen in a client (1280x720, GUI 3): the Replicator (short costs amber, Queue in light cyan), the inventory, the Probe Launcher (light cyan title) and its chart (cyan ring).
- **In-game checklist:** press R: costs you can't pay show amber, not red. Place a Probe Launcher (`/setblock ~ ~ ~2 void_reclaimer:probe_launcher`), open it: the title is light cyan; press Map: the ring is cyan.

## Known issues
- The Monolith screen was not opened in the client (it needs a finished village structure); its change is the same three constants as the others.
- `KitButton`'s label colours are unchanged (the button sprite has its own lit and rest shades).

## Decisions pending (for the owner)
- **Critical text is a lighter red, `#F27270`** (made without the owner): the status red `#C8363B` reads at 2.7:1 on the plum, too dark for text; it stays for fills and marks.
- **Worse stats in the assembly view are amber, not red** (made without the owner): a worse stat isn't broken, and red is kept for empty or broken.
- **A held Blueprint's wanted sockets are white** (made without the owner), was purple; amber would read as wear, which tints the same markers.
- **The Backup Core's sunlight bar is cyan** (made without the owner), was yellow: the style guide makes energy cyan.
