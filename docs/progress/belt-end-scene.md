## belt-end-scene: a Ponder scene on what catches the items at a belt's end (2026-11-27)

The owner's answer of 2026-11-27 (row `n1127a-belt-end-catch`: "Build it", a Ponder scene). In the replay a first belt line lost all it made, and the catch took an hour and three wrong tries (findings 78 and 81).

- `belt_end`, "Catching What a Belt Carries", on Create's Andesite Funnel and Mechanical Belt: a chest past the end catches nothing and the item hangs loose; a funnel in the cell past the end takes nothing and the item waits on the belt; a funnel over the belt's last block on a chest one block up fills the chest; a sneak-use sets the funnel on the chest's face, in flight too.
- A new small scene, not a line in `payload_line`: that scene's last line already shows a funnel over a belt's end, and a player with a funnel in hand never opens the payload's scene.
- Structure `ponder/belt_end.nbt` (`tools/ponder_structures.py`); the scene moves its items by script. Its claims are `BeltEndCatchGameTests` (merged earlier).
- `docs/ponder-catalog.md` and `docs/design/machines-and-materials.md`: the scene's row and paragraph.

Client look: the scene played from the Andesite Funnel (its seventh scene): the item rides the belt, goes on past the chest and hangs over it; with the funnel past the end it waits on the belt's last block; with the funnel over the last block it goes in, three times. All four lines read. The first draft put items on the belt itself and none showed (a belt from a structure with no saved data carries nothing in Ponder's level), and its text boxes covered the belt's end; both changed.

No fault check: a scene's script has no test of its own; `PonderCatalogTest` and `BoundKeysInTextTest` read its row and its words (the second refused a line naming the Shift key).

Known issues: none.
