## 2026-11-19: the Replicate key is a binding, named on the Replicate button
**What:** the Known Issue Calls page's row `n1118g-ctrl-enter`, taken as recommended by the briefing of 2026-11-19 (https://claude.ai/artifact/Wr9yGgiGqx4TZduyFwVy5f): Ctrl+Enter replicated the focused design, but nothing on screen or in the narrator named it, and text may only name a key the player can rebind.
- Closes the known issue "Ctrl+Enter replicates the focused design, but nothing on screen or in the narrator names the key".

**Built:**
- A binding, Replicate (on a design) (`key.void_reclaimer.replicate`), Ctrl+Enter at first, in the screen context. On a focused design row in the Replicator it chooses the design and queues it, as before. While it is still Ctrl+Enter, Ctrl and the keypad's Enter work too; once rebound, only the new key does.
- The Replicate button has a tooltip, which the narrator reads: "Makes the chosen design. On a design in the list, [key] chooses and makes it in one go.", the key as bound. The Codex's Controls page lists the binding with the rest.
- Docs: `docs/design/ui.md`, the Replicator's recipe rows.

**Tests:** `RecipeRowsTest.theReplicateBindingQueuesAndCtrlKeypadEnterOnlyWhileItIsUnchanged`; `BoundKeysInTextTest` holds the tooltip to a bound key.

Seen to fail (`tools/fault.py`, 2 of 2 caught): only the binding's own press counted ("Ctrl and the keypad's Enter while it is Ctrl+Enter"); the keypad's Enter kept after a rebind ("not once the player bound another key").

Client look (2026-11-19, the stretch's client pass): the Replicate button's tooltip reads "Makes the chosen design. On a design in the list, CTRL + Enter chooses and makes it in one go."; one click on Body Blueprint only chose it (the queue unchanged), Ctrl+Enter then queued it (a second queue row), and the Salvage Tool the same. A row the dust can't pay for (Mechanical Drill, no Carbon) queues nothing.
