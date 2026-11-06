## UI 1.1: text names the bound keys (2026-11-06)
The first step of the UI plan (`docs/design/ui.md`, new in this PR, with the style guide and the owner's answers on the audit and plan pages). Every line that named a fixed key now names it as the player has it bound, so a rebind or an AZERTY keyboard reads right.
- **The boot log** (`log.void_reclaimer.awakening.text`): "press %s to open the replicator", filled by a keybind component that the built-in Awakening milestone gives in its `log_text` (`replicator/Milestones.builtin`). No new field: a milestone's texts were already components, so a datapack names a key the same way.
- **The Helm and Tether Anchor descriptions** in the Replicator: the recipes give their description with keybind arguments (`ModRecipeProvider.replicatorNamingKeys`): WASD, Space/Shift, roll, pitch, yaw and Free Look for the Helm; Tether Recall for the anchor.
- **The Helm's Ponder scene** passes the bound keys' names (`MachineScenes.boundKeys`; Ponder fills its text with `String.format`).
- **The falling warning** on the HUD names the jump key, in capitals.
- **The Photo Mode key** is called "Photo Mode"; its own fixed keys were already listed in `docs/debug-commands.md`.
- **`BoundKeysInTextTest`** fails any lang line naming a bare key (press/hold + a letter, WASD, Space/Shift, Q/E, Left Alt, arrow keys, middle mouse; "Shift-click" in a screen and "right-click"/"sneak-use" stay), any built-in recipe description or milestone text whose lang line has placeholders the data doesn't fill, and any keybind argument that names no key mapping.
- **Not changed:** the debug showcase's signs (`debug/showcase`) still say "WASD", "Q/E" and "Hold G": they are a builder's tool, not the player's text.

**Test checklist (client):**
1. A fresh survival world: R, Logs tab, "Log 0001: Boot" ends "press R to open the replicator". Rebind Open Replicator to P in Controls; the log says P.
2. Controls: the Photo Mode key reads "Photo Mode".
3. `/void_reclaimer milestone grant @s void_reclaimer:starship` and `... first_structure`: the Replicator's Helm row's description names W A S D, Space, Left Shift, Q/E, the arrows and Left Alt; the Tether Anchor's names G.
4. Ponder on a Helm (hold W over it in JEI or the inventory): the second text names WASD, Space/Left Shift and Q/E, the last Left Alt.
5. As a Mech, walk off a ledge: "FALLING: SPACE FOR THRUSTERS".

## Decisions pending (for the owner)
- **Locked recipes, spoilers (UI plan, 2026-11-06):** the plan page's answer is "Show all, as now" (changed three times there), but in the chat briefing you picked "Next milestone only, the rest folded". I followed the page: step 1.5 keeps every locked row visible with its condition and only adds new-unlock marks. Folding later rows into "N more designs later" is a small change if you meant the chat answer.
- **Answered: the Helm's dismount** (the pending line "vanilla sneak-to-dismount; Shift is heave-down only while another axis is held", from "Helm, part 1"): on the plan page you chose a Leave Seat key on Backspace, with Shift always heave-down. It is built in UI step 5.1; the old line goes at the next fold.
