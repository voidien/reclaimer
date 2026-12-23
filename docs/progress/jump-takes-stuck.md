## 2026-12-22: A jump takes along what a Create sticker holds (`jump-takes-stuck`)
- A Create sticker holds a hull with a joint that Sable's list of joined hulls leaves out, so a jump left that hull behind with the joint stretched over the whole way. `ship/jump/JoinedHulls` now looks for the stickers itself: one aboard the vessel, one aboard a hull beside it, and what is joined to those in turn. They go with the jump, by the owner's yes for joined hulls (`n1221j-q-jump-joined-hulls`).
- A sticker that holds a block of the world, or one of the world's that holds the vessel, refuses the jump as a rope or a bearing there does. The refusal's line names stickers too.
- An orbit's catch-up asks the same question, so a vessel with something stuck to it stays where it woke, as a roped one does.
- A launched plunger needs nothing: Simulated takes it away once its two ends are out of its reach, and its pull is the same at any distance past 12 blocks (read in its classes, not tried in the game).
- Known issues: `jump-leaves-stuck-hulls` is fixed.
- Tests: `JumpChainGameTests`: `aJumpTakesAHullItsStickerHolds`, `aJumpTakesAHullStuckToTheVessel`, `aStickerOnTheWorldRefusesAJump` (that one also has a third hull roped to the stuck one). The rigs' hulls are now found by place and not by what the mod says is joined.
- Seen to fail: 4 of 4 faults, each by its own message: hulls stuck by a sticker or by glue left out of the jump (both tests), the sticker on the world not looked at, the place it is tied at forgotten, and the third hull's rope not followed.
- Not seen in a client: the refusal's longer line on the action bar.

## Decisions pending (for the owner)
- (n1222z-da-jump-sticker) A jump takes along what a Create sticker holds, and a sticker on a block of the world refuses it, as with a rope. Default taken: the rule you approved for joined hulls, for stickers too. The other choice: the sticker lets go and the hull stays.
