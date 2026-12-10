## Control Panel: Grid part 2c, Create Crafts & Additions' wires as grid joins (2026-12-10, `grid-joins-createaddition`, plan PR 57)
- `compat/createaddition/WireNodeJoin`, registered as `void_reclaimer:createaddition/wire_node` in `control/GridJoins`: a wire node (a connector, or any block entity that is an `IWireNode`) is joined to the node at the other end of each of its wires, so a machine beside a connector wired to a station's connector across a gap is on the station's grid. `IWireNode.getNodePos(i)` (Crafts & Additions 1.7.2) is absolute: its `LocalNode` keeps the end relative and adds the node's place back (checked with `javap -c`, as the plan asked); an empty slot gives null and is skipped.
- Where the plan differed: the test is in `GridJoinGameTests` (beside the chain conveyor's, sharing its helpers), not a new `GridAddonJoinGameTests`; the join is a lambda, since `GridJoin.of` takes a block entity class and `IWireNode` is an interface.
- `docs/design/extension-points.md`'s `grid_join` row names both of ours (and the chain's frogports, from grid-joins-fix); `docs/design/structure.md` lists `compat/createaddition/`.
- Tests (aero): `GridJoinGameTests.aWireJoinsAMachineAcrossAGap` (two small connectors wired across five blocks: the chest beside the far one is listed, a chest alone in the gap is not).
- Fault checks (`tools/fault.py`): see the PR body.
- Not seen in a client: no text a player reads.

## Decisions pending (for the owner)
- (Decided alone: implementation detail.) Every `IWireNode` counts, not only the connectors: an accumulator or any wire node Crafts & Additions adds is a wire's end as well.
- QUESTION `n1210n-q-wire-join-id` (an id addons can name): the join is registered as `void_reclaimer:createaddition/wire_node`, in the form of `create/chain_conveyor` (the other mod's namespace, then what it joins). Recommended as built.
