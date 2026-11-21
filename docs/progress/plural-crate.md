## A Cargo Crate says "You took 1 stack" (2026-11-21, `plural-crate`)
Player-read wording, part of the owner's "Start on polishing the content in the mod". Taking from a crate told the player "You took 1 stacks from the crate, and 1 are left." with two counts that each had to agree with their noun or verb. Now it says "You took 1 stack from the crate. Left in it: 1." and, for more, "You took 3 stacks from the crate. Left in it: 5." Nothing is saved or sent differently.
- **`CargoCrateText.taken(taken, left)`** (a class of its own: `CargoCrate` is an entity, which a unit test cannot load without starting the game) builds the line and chooses the new `crate.taken_one` key for one stack. The count left no longer takes a verb ("Left in it: N"), so there is nothing for it to disagree with; the singular line reads it as `%2$s`.
- The plural line's wording changed with it (it was "and %s are left"), as the same sentence could not stay for a count of one. The lang file is generated: `ModLangProvider` and `en_us.json` carry the changed key and the new one.
- **Tests:** `CargoCrateTextTest` (new, unit): the key and the arguments for one stack, none and many. `TranslationKeysTest` checks the keys are in the lang file.

Seen to fail (`tools/fault.py`, 2026-11-21): 3 of 3 caught. The one-stack choice turned off; the two keys swapped; and the count left out of the arguments. What no test sees: that `CargoCrate` passes `taken` and `items.size()` to `CargoCrateText.taken` (one line, read in review).

Not seen in a client: a line on the action bar, read through its key and arguments in the unit test.
