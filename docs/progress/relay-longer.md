## 2026-12-22: the Relay is a long antenna mast (`relay-longer`)
- The Relay's 3D model is drawn again after the owner's note on it ("Longer, more space like"): a thin four-rod boom two blocks tall on a low foot, a big brass-lipped dish near the top with its feed on a stalk and its electronics behind, a small copper dish lower down that looks the other way, and a lamp between two needles as its head. The lamp and both dish feeds are cyan while the Relay has power and dark glass while it has none.
- Art only: outline, collision, light, states, name and recipe are as they were. The model reaches the full height a block model may (32 pixels); the one before reached 20.5. It stays in its own column, so the blocks beside it are not touched. A block set on top of a Relay stands in the mast's upper half, as with the Quantum Receiver's dish (row n1222y-q-relay-tall).
- In the inventory the whole mast shows, drawn smaller (`display.gui` in the model). It is 78 cubes; the one before was 60.
- Chosen from four designs graded side by side near, far and as an icon: a dish mast, four phased panels, a stack of hoops, an umbrella dish (row n1222y-q-relay-design).
- The spec is `tools/art/models/specs/block/_relay.js`. `runData` was not run: the block state and the item model only name `block/relay` and `block/relay_lit`, whose names did not change, so it should write nothing.
- Tests: `RelayModelTest` (the mast stays in its own column; dark and lit are the same shape), each seen to fail with `tools/fault.py`; `test_models.js` seen to fail on the old files; `fastTest`.
- Not seen in a client (nor in the hand or in an item frame, where it stands taller than before): drawn only by the kit's own renderer from the exported files, from the front, back and side, at game distance and as an icon.
- Known issues: none.

## Decisions pending (for the owner)
- (n1222y-q-relay-design) The Relay is the dish mast, of four designs drawn: keep it, or take the phased panels, the hoop stack or the umbrella dish.
- (n1222y-q-relay-tall) The mast is two blocks tall while the block is one, and always points up, so something built on top of a Relay stands in it: keep it, or a mast one block tall.
