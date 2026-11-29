## `debug held` says which deck a body held to the world's blocks rides (a debug aid, decided alone, 2026-11-29)
- **What changed:** for a body held to the world's blocks, `debug held` gains a line after its standing line: the ship's deck it stood on after its last move, which it rides since `held-rides-deck`, and how far that deck carried it last tick (the carry the world's blocks let through, which it keeps as speed on leaving the deck), or, off a deck in the air, the deck's speed it keeps apart from its own until it lands (`Hold.inherited`), or "on no ship's deck". For a player the server's line says "on no ship's deck the server notes (a player's client rides its own)": a player's client moves it on its own copy of the ship, so the server never notes a deck for it, and a plain "on no ship's deck" would mislead. The T14's idea from its review of `t14-tmp-84`, built under the standing yes for read-only debug commands. Before it, which deck a world-held body rode could be read only in the GameTest.
- **Reads only:** it reads the hold the server keeps and changes nothing.
- **Saved data:** none changed.
- **Where:** `space/hold/HoldReadout` (`deck`), `docs/debug-commands.md` (`debug held`).
- **Tests:** `HeldWorldGameTests.aBodyHeldToTheWorldRidesAMovingDeck` now also reads `debug held`'s deck line: after the fast start the pig "rides the deck of" its ship with a carry, and in the air after its hop it is "off a deck, keeping its speed".
- **Rebuilt on the reworked `held-rides-deck`** (the deck's speed kept in the air moved to `Hold.inherited`), so its air line reads that.
- Not seen in a client: the only new text is a debug command's output.
- Closes: n1129b-debug-held-deck

## Ideas for the owner
- None new.

## Decisions pending (for the owner)
- **The deck line in `debug held`**, its wording, is mine (a debug aid, decided alone): row `n1129b-da-debug-held-deck` on the Running page (it was idea row `n1129b-debug-held-deck`).
