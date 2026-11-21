## The Fabricator's goggles say "1 item to take" (2026-11-21, `plural-fabricator-output`)
Player-read wording, part of the owner's "Start on polishing the content in the mod". Engineer's Goggles and Jade told a player a Fabricator held "1 items to take" when a single item waited in its output. Now it says "1 item to take". Nothing is saved or sent differently.
- **`Fabricator.outputKey(items)`** chooses the new `fabricator.output_one` line for one item and `fabricator.output` otherwise; `FabricatorBlockEntity.addMachineLines` uses it. It is the pattern of `holo.text_one` in `HoloGoggles`. The lang file is generated: `ModLangProvider` and `en_us.json` carry the one new key.
- **Tests:** `FabricatorOutputLangTest` (new, unit): the key for one, two and sixty-four items, and that both lines are in the lang file, the singular naming no count and the plural taking one.

Seen to fail (`tools/fault.py`, 2026-11-21): 2 of 2 caught. The one-item choice turned off; and the singular line's text put back to "1 items to take". What no test sees: that `addMachineLines` passes the waiting count to `outputKey` (one line, read in review); no GameTest reads the goggles lines.

Not seen in a client: a goggles line, read through its key and the lang file in the unit test.
