## 2026-12-22: Every module in turn on a body (`fit-modules`)
- `/void_reclaimer body fit <player> modules list|next|all` does for every module of ours what `unmodelled` does for those with no model: names each and its mount, steps through them one at a time and puts the body back, or fits all that find a free mount. It is how the new module models are looked at on a body. Row n1221q-da-fit-modules.
- `next` starts from the first again when the last call stepped through the other list.
- Tests: `UnmodelledFitGameTests` (both) go through every module now, so they still test something once each module has a model; `UnmodelledFitTest` as before.
- Seen to fail (`tools/fault.py`): `next` never moving on, `next` carrying its place over to another list, `modules` leaving out those with a model, `all` fitting two on one mount, `next` not putting back what a mount held.
- Not seen in a client: chat lines only, checked by the GameTests.
- Known issues: none.

## Decisions pending (for the owner)
- (n1221q-da-fit-modules) The debug command that fits modules in turn can go through all of them, not only those with no model.
