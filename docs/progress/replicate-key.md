## Ctrl+Enter replicates the focused design (i173, 2026-11-12)

- **What:** on a focused row of the Replicator's design list, Ctrl+Enter (the keypad's Enter too) chooses the design and queues it, so a design can be found, chosen and made with the keyboard alone. Plain Enter still only chooses. A design that can't be queued (locked, queue full, too little dust, an input missing) is chosen and nothing is sent, so the detail box says why in amber.
- **How:** `RecipeRows.replicateKey` (pure, `RecipeRowsTest.ctrlEnterIsTheReplicateKey`); `ReplicatorScreen.RecipeRow.keyPressed`; the button's test moved to `canReplicate`, which the button and the key both ask. Client only.
- **Seen in the client:** `showcase kit`, R, Tab to the first row, Ctrl+Enter twice: the Body Blueprint row was chosen and the dust fell by two blueprints' cost (4 Metallic, 6 Silicate).

## Known issues

- Nothing on the screen or in the narrator names the key: the focused row still reads vanilla's "Press Enter to activate". A line for it needs a new lang key and a rule for naming a fixed key (`BoundKeysInTextTest`).

## Decisions pending (for the owner)

- **The Replicate key is Ctrl+Enter, not R.** The idea offered both; R already opens and closes the Replicator, so R on a row would make closing the screen depend on where the focus is. Say if you want another key, or a rebindable one.

## Ideas for the owner

- Name the Replicate key where the player looks: in the Codex's Controls page, or as a small "Ctrl+Enter" hint beside the Replicate button when the keyboard was the last input.
