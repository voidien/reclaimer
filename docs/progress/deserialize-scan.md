## Tests: no new `deserializeNBT` call unless listed (2026-12-10, `deserialize-scan`)
- `DeserializeNbtScanTest` counts the `deserializeNBT(` calls (not declarations or comments) in each file under `src/main/java/com/voidreclaimer` and fails unless its allow list names the file with that count. An item handler's `deserializeNBT` skips a stack it can't read (an item of a mod gone) and the next save loses it; block entities load through `SavedStacks.loadHandler`, which keeps it (CLAUDE.md "Extensibility" rule 9). A listed file whose calls went fails too, so the list only shrinks. A source check, in `fastTest`.
- Today's two: `registry/SavedStacks.java` (the safe reader itself, which hands the handler a cleaned tag) and `fabricator/FabricatorBlockEntity.java` (its output reads whole, then `unreadableInOutput` keeps from the same tag what was skipped).
- Fault check (`tools/fault.py "unit *DeserializeNbtScanTest"`), 3 of 3 caught: a second call in the Fabricator, the call gone from `SavedStacks`, and a new one in `GreenhouseBlockEntity.loadAdditional`.
- Closes: n1201c-deserialize-scan
- Not seen in a client: a unit test only.

## Decisions pending (for the owner)
- (Decided alone: tests.) The scan covers every source file, not only block entities: an entity or attachment that calls `deserializeNBT` loses a stack the same way, and a file that needs one is listed with why.
- (Decided alone: tests.) The Fabricator's output stays listed rather than moved to `loadHandler` here: it already keeps what it skips, and moving it touches saved data, for its own PR.
