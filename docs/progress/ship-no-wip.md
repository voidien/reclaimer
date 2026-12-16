## Tools: `tools/ship.sh` refuses a branch with unfinished commits (ship-no-wip)
- A branch commit whose subject starts `WIP`, `fixup!` or `squash!` (any case; merges are not read) stops the ship before anything is merged or pushed. It names each one and says how to squash (with the stray-deletions look after `git reset --soft`). Three `WIP:` commits reached main on 2026-12-15 from a parked branch landed unsquashed.
- Tests: `tools/test_ship.sh` (a `WIP:` and a `fixup!` commit are both named and refused; squashed into "Wipe the slate: ..." the branch lands). 4 of 4 faults caught.
- Not seen in a client: a tool only.

## Decisions pending (for the owner)
- Decided alone, yours to undo (n1215m-da-ship-no-wip): a refusal, not a warning, and only for these three subject marks.
