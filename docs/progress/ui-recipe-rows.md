## UI 4.4a: the Replicator's recipe rows answer the keyboard and the narrator (2026-11-07)
- The plan's 4.4, keyboard and narration, part a: the Replicator's recipe rows. The queue, the logs, the body tree, the parts and the Fabricator list are still to come.
- **The rows are widgets now** (`ReplicatorScreen.RecipeRow`, one over each of the five shown rows; the screen still draws them). Tab reaches them after the category chips, and the arrows move between them. The AI's cyan rings the row the keyboard reached; a mouse click selects as before, with no ring and no click sound. Down from the last row scrolls the list on, and up from the first back (`RecipeRows.scrollAfter`). Enter or Space chooses the design, as a click does.
- **The narrator reads a row**, in the test's example: "Mechanical Drill. New design, 10 Metallic, 4 Ice, 6 seconds. Design 3 of 12", then vanilla's "Press Enter to activate" while it has the focus (our own texts may not name a fixed key, `BoundKeysInTextTest`). A locked row reads "Locked." and its milestone hint, never the "???" it shows (`RecipeRows.narration`, pure). The lang keys are `narrator.void_reclaimer.recipe.*`.
- **Tests:** `RecipeRowsTest` (3): a design row's words in order, a locked row's hint instead of "???", and the arrows scrolling only past the shown ends and never past either end of the list. Fault-checked with `tools/fault.py` in one run: the scroll at the last row removed, and a locked row reading "???"; both caught.
- **Seen in the client:** Tab put the ring on the third row; four Downs moved to the last row and then scrolled the list two designs on; Enter chose Nanite Swarm (its description showed); a mouse click chose Charging Pad with no ring. The narrator's speech wasn't heard: the headless client has no speech engine, so the unit test is what checks its words.

## Decisions pending (for the owner)
- **Focus and choice stay apart** (made without the owner): the arrows move the focus, and Enter (or a click) chooses the design that Replicate makes. The other choice was arrows choosing as they go, as vanilla's lists do, which would change the detail box at every key press.
- **Where the row is comes last** in what the narrator reads, so the design's name comes first (made without the owner).

## Ideas for the owner
- The Replicator could take a **Replicate key** (Ctrl+Enter or R on a focused row), so a design can be found, chosen and made with the keyboard alone. Today Tab has to go on to the Replicate button.
