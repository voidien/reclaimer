## 2026-11-19: the landing-pull known issue rechecked from the code
The `docs/known-issues.md` line from landing-pull (2026-11-11) was marked "not rechecked". On 2026-11-19 it was read against the code on main, and both of its points are still true. Docs only.

- **A hold made again in mid-air counts the speed gained under the first field as brought in.** `Holds.hold` makes a new `Hold` at each field entry. For a mob, its `enteredDown` is the body's speed down the field at that moment. A player's starts at -1 and is set from its first claim (`acceptMove`). Nothing keeps what an earlier hold on the same ship had. On landing, `fallAndStep` pushes the deck with at most that `enteredDown`, so speed gained under a first field and carried across a gap still pushes.
- **A body faster than drag allows is counted at its full speed.** No drag limit is applied. A player's first claim is capped only at `Handling.maxSpeed() * 1.5`, and a mob's speed isn't capped at all.

Not seen in a client: docs only, nothing in the game changes.
