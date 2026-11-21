## Saving a one-block vessel says "1 block" (2026-11-21, `plural-ship-blueprint-saved`)
Player-read wording, part of the owner's "Start on polishing the content in the mod". Using an Empty Schematic on a vessel of one block said "Saved this vessel's 1 blocks as blueprint ...". Now it says "Saved this vessel's 1 block as blueprint ...". Nothing is saved or sent differently.
- **`ShipBlueprints.savedKey(blocks)`** chooses the new `ship_blueprint.saved_one` line for one block and `ship_blueprint.saved` otherwise; `ShipBlueprints.use` uses it. Both lines are given the count and then the file, so the singular names the file by position (`%2$s`). The lang file is generated: `ModLangProvider` and `en_us.json` carry the one new key.
- **Tests:** `ShipBlueprintsTextTest` (new, unit): the key for one, two and many blocks, and that both lines are in the lang file, the singular saying "1 block" and the plural taking the count.

Seen to fail (`tools/fault.py`, 2026-11-21): 2 of 2 caught. The one-block choice turned off in `savedKey`; and the singular line in the lang file put back to "1 blocks". What no test sees: that `use` passes the saved block count to `savedKey` (one line, read in review); `use` needs a Sable vessel and a player, which no unit test builds.
Not seen in a client: an action-bar line, read through its key and the lang file in the unit test.
