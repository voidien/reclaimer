## 2026-12-22: A hose pulley pours and drains dust pools, kind and all (`hose-pulley-kind`)
- A Create hose pulley fed with dust pours it as pools of that kind, filling the lowest free place its hose reaches first, as it does with water, and drains pools back up as their own kind (the owner's answer on row n1221i-dust-pour-hose). Before, it did neither.
- Nothing is made or lost: a pool is one bucket (10 dust) both ways. A pulley whose tank holds another kind takes no pool up and no other kind in until its tank is empty; pools of different kinds may stand side by side. The kind lasts in the pulley's tank through a save, one no pack knows too.
- The places where Create swallows a fluid or draws it from nothing are closed for dust only: a lake past its size limit, `bottomlessFluidMode`, `fluidFillPlaceFluidSourceBlocks` off, and a hose out past the world's floor.
- A pool with no kind (a `/setblock`) gives nothing and stays. A broken pulley loses what its tank holds, up to 15 dust, as with every fluid; that is Create's own.
- Built as four small mixins on Create's pulley and `dust/DustHose`; no code of Create's is copied.
- Tests: `DustHoseGameTests` (four: both ways across a save, several kinds with another in the hose, Create's limits, a real pump from a Dust Tank); they replace the test that a pulley did neither. Seen to fail (`tools/fault.py`): a pulley that treats dust as an endless fluid and makes some, and one that looks for the hose's own kind only.
- Not seen in a client: nothing new is drawn; the pools are the ones an open pipe pours, and the hose is Create's.
- Known issues: none.

## Decisions pending (for the owner)
- (n1222y-da-hose-limits) Decided alone: dust is never bottomless for a hose pulley and is never swallowed by a big lake of it, whatever Create's config says, since either would make or lose dust.
