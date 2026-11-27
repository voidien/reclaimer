## codex-belt-click: the Codex's Machines page says what a click on a belt does (2026-11-27)

The owner's answer on row `n1127f-block-on-belt-rides` of the Running Decisions page ("Build it: the Codex's belt page says a click puts the stack on the belt and a sneak-click places the block"; I had recommended Later). In the replay 39 rock in the hand, clicked on a belt to set a block against it, all went onto the belt and rode off: Create's own rule, which nothing of ours said.

- The Codex has no page for belts alone, so the line is on its Machines page (`codex.void_reclaimer.machines.text`), after the Basin's: "A use on a belt puts what I hold onto it, the whole stack, a stack of blocks too: to set a block against a belt I sneak-use, and an empty hand takes a stack back off."
- `ModLangProvider` and the generated `en_us.json`; `docs/design/machines-and-materials.md` ("Feeding Create's machines by hand", Belts too).

Faults caught: 1 of 1 (datagen, "sneak-use" turned to "use" in the provider: "Caught: 1 files differ in src/generated", `en_us.json`).

Seen in the client (`vrtest`, Diversified granted, `/vrphoto screen codex`, Systems, Machines, scrolled to the end; a 640 x 360 GUI): the sentence reads whole between the Basin's and the Solar Tracker's, six lines, nothing cut, and the page still ends inside its scroll.

Known issues: none new.
