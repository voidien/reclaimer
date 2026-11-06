## UI 1.2: the milestone toast says what to do (2026-11-06)
The second step of the UI plan (`docs/design/ui.md`). The toast for a reached milestone said "New log entry" and the log's title on vanilla's advancement sprite, and left the player to guess where to look. It now says what the milestone brought and the bound key that opens it.
- **The card:** a new `Kit.card` (the kit's plum in a steel rim and a dark outline, with a cyan bar down the left), 180 px wide, growing with its text: the log title in cyan, then "+4 new designs. Press R to open the Replicator.", "A new design. Press R …" or, for a milestone with no designs (relic logs, Dyson tiers 1 and 4, paints, the shield's thanks), "Press R to read it in the Logs." The key is a keybind component, so it names the key as bound. The count is the client's Replicator recipes with that milestone, so a datapack's own designs count. The 1.3 hint card will use the same `Kit.card`.
- **It goes when it has done its job:** opening the Replicator after the toast showed hides it; otherwise it stays 10 s (was 6) times the Notification Time option. A toast that arrives while the Replicator is open stays its full time.
- **R goes where the toast points:** while a log-only toast waits (and no design toast), the Replicator key opens the Logs tab (`ClientReplicatorController.start`).
- `toast.void_reclaimer.log` ("New log entry") is gone; `toast.void_reclaimer.design`, `.designs` and `.read` replace it.
- **`MilestoneToastTextTest`:** which line for 0, 1 and N designs, the Replicator key as the argument, each line's placeholders matching its arguments (count before key), the design count per milestone, and the card's height growing with wrapped lines.

**Test checklist (client):**
1. A fresh survival world: the boot toast reads "Log 0001: Boot" (cyan) over "+4 new designs. Press R to open the Replicator." on the kit card, at GUI scales 1 to 4. Press R: the Recipes tab opens and the toast slides away.
2. `/void_reclaimer milestone grant @s void_reclaimer:starship`: a toast counts Starship's designs. Wait 10 s without opening anything: it goes.
3. Grant a milestone with no designs (`... schematic_ark_white` has one; `... shield_thanks` has none): "Press R to read it in the Logs."; R opens the Logs tab.
4. With the Replicator open, grant a milestone: the toast shows over the screen for its full 10 s.
5. Rebind Open Replicator to O in Controls; the next toast says O.
6. Accessibility, Notification Time 2x: the toast stays 20 s.
