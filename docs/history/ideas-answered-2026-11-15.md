# Ideas the owner answered, 2026-11-15

Bullets moved word for word out of `PROGRESS.md`'s "Ideas for the owner" on 2026-11-15, once the owner had answered them on the Running Decisions page (https://claude.ai/artifact/EY2yTJvHqEq237x8wKzPzs) and each was built that day or listed in `docs/approved-ideas.md`.

- **The Monolith and Shell Picker debug screens are still pictures** (i072's rest): a working one needs a village round a Monolith and a seat with saved shells, which `debug scene` could build. Not built.
- **A hand-resolved relanding can lose a counter bump:** when `land.sh` refuses a branch over `HANDOFF.md`, the recipe takes main's file and bumps it with `ci_due.py --bump`; done by hand once on 2026-11-14 the bump was missed. `land.sh` could do the bump itself.
- **`KitButton` could scale a label down to fit** (a seven-digit distance in the Shell Picker clips; so would a long word in another language): one fix for every screen, but a design call, so not built.
- **`debug held` could say what holds a body:** a field, the Mag Boots or the spin (the known issue "A hold by the spin cannot be told from a field's"). It needs the hold rule in `space/hold` to report why it holds, so it waits for an attended session.
- **The goggles' and Jade's energy line for the Artificial Mass block is ungrouped** ("15000 / 20000 FE") while its screen now says "15,000": `EnergyText.grouped` would match them.
- **i072 is built:** `debug screen NAME` opens a working screen on made-up data, and `debug screen clear` takes the block away (the T14's). Its line in `docs/approved-ideas.md` can go once you close it on the Running page.
- **The death screen could hide the HUD's marks:** on the death screen a black hole's mark label ("Black hole 15458 b") sat under the AI's line. The screen is translucent, as vanilla's is, so the marks show through; hiding the mark layers while it is up would keep the line clear. A small client change, not built.
- **A client command that opens JEI's recipes for an exact item id** (say `/vrphoto jei void_reclaimer:hull_plating`, through JEI's runtime API): `jei_shots.py` types an item's name and takes JEI's first match, so three of its 26 shots show another item that shares the words (jei-shots-coords). With the command each shot would be the right one, and a check could open any recipe without the mouse. Not built: a new tool.
