## A test that a join never mixes two bodies' parts (2026-11-19)

The approved idea `n1119k-join-mix-test` (the owner, 2026-11-19, the ideas page): `BodySplit.canJoin` checks only that the two bodies share no socket and don't both hold a docked body, and the Titan's join and docking both lean on it.

- `src/test/java/com/voidreclaimer/body/BodySplitTest.java`, a pure unit test (vanilla items stand in for parts, one item per body, so each part's owner can be told from the part):
  - `aTitansHalfComesBackBesideItsDockedMechWithNothingMixed`: a frame with a docked Mech whose sockets have the half's names; after the join every section and module is its owner's, the Mech is docked unchanged and none of its parts are in the frame, from either side of the join.
  - `aJoinIsRefusedWhereAPartOrADockedBodyWouldBeLost`: a shared socket, or a docked body on both sides, is refused; a half that brings the only docked body joins.
  - `randomJoinsNeverMixParts`: 2,000 random pairs (seed 1119), a third with a docked body on either side using the same socket names; `canJoin` is exactly "no shared socket, not both docked", and every pair it lets through joins with nothing lost, overwritten or mixed (sections, modules, what is waiting, the docked body).
- `build.gradle`: `fastTest` leaves it out, as it does `BodyDockedTest`: it needs Minecraft's bootstrap, which runs under `test` only.
- No game code changed. Modules are not checked by `canJoin` apart from sections; the test builds bodies whose modules sit on their own sections, as `BodyRules` keeps them, so a module on a socket its body has no section on is not tried.
- Seen to fail: 6 of 6 faults caught with `tools/fault.py` (unit), each failing 2 tests: `canJoin` without the docked check, `canJoin` without the socket check, `join` keeping only the frame's docked body (the half's Mech lost), `join` putting the docked bodies' sections into the frame, `join` dropping the half's modules, `join` dropping what the half had waiting.
- Not seen in a client: a unit test only.
- Docs: `docs/design/body.md` (the modular body plan line names the test); `docs/approved-ideas.md` drops the row.

## Ideas for the owner

- None.
