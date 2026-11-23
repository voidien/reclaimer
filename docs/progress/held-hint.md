## A hint card: an empty Deployer or Spout holds the belt (2026-11-23, held-hint)
**Asked by:** the owner's answer on the Running page, 2026-11-23, row `n1123j-held-hint`: "Build it: a hint card, once, with the first Deployer or Spout" (as recommended).

**Why:** on a belt, a Deployer with nothing in its hand holds whatever comes under it, and so does a Spout with nothing in its tank. It is Create's rule and neither machine shows it. In the playtest's fifth and sixth legs the truss line stood still three times this way (`playtest-truss-line`, `playtest-after-lattice`), and it happens the moment any station on a line uses its last item.

**Built:** a tenth one-time hint, `belt_hold`. Title "An empty machine holds the belt"; text "A Deployer with nothing in its hand holds what comes under it on a belt, and so does a Spout with nothing in its tank." It comes the first time the inventory holds a Deployer or a Spout, after the `feeding` card ("Nothing falls here"), which the same machines bring: one card at a time, this one next. Like every hint it is kept in the Codex's Journal.

**Extension points:** the hint condition `void_reclaimer:holds_belt_holder` and the item tag `#void_reclaimer:belt_holders` (Create's Deployer and Spout), both in `docs/design/extension-points.md`. A pack that adds its own machine of this kind adds it to the tag.

**Defaults taken alone (on the Running page, `n1123k-hint-choices`):**
- The title, which the row did not give.
- Order 90: after `feeding` (80), so the card about feeding comes first.
- It comes when the machine reaches the inventory, as `feeding` does, not when it is placed.

**Tests:** `HintGameTests.theFirstDeployerOrSpoutBringsItsHint` (a Basin does not bring it; a Deployer does and it is remembered; a Spout does).

Client look: a survival player given a Spout, with `feeding` and `belt_hold` unseen: "Nothing falls here" came first, and when it went (about 20 s) the new card came by itself, the title in cyan and the text on three lines, whole, above the hotbar. `hint list` then read both as seen.

**Known issues:** none.

- Closes: n1123j-held-hint

Seen to fail: three faults, three caught (the hint's condition swapped for the feeding one in the generated hint: "a Basin brought" it; the Spout swapped out of the generated tag; the condition made always false).
