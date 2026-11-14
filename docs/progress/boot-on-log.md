## 2026-11-13: The boot plays when the log of systems online grows (`BootLayer`, i005)
From the approved list (i005, the review of 2026-11-07): the boot played at a new frame or a sensor not fitted before in this session, while the Journal's row is written the first time ever, so two sensors fitted at once booted once and logged twice, and a sensor fitted again in a later session booted with no row.

- **`BootLayer`** now watches the server's log of systems online (`ModAttachments.ONLINE_SYSTEMS`, synced to its player) and boots when it grows: for a new frame if there is one among the new entries, else the newest (`SystemsBoot.grown`, pure). Nothing at the first look (joining, coming back, changing dimension), when the whole log arrives at once. A frame or sensor had before comes back quietly in any session.
- What it names comes from the log entry (`BootLayer.name`): "Mech frame", the sensor's name, or the bare id for one no pack has any more. An addon's sensor with no line of its own still boots (it is logged) but gets no Journal row, as before.
- **Tests:** unit `SystemsBootTest` (nothing at the first look; nothing when the log didn't grow, or lost an entry; each new entry boots once; a frame wins; of two sensors the newest).
- **Fault checks (`tools/fault.py`, 2 of 2 caught):** booting at the first look (`nothingBootsAtTheFirstLook` fails); the newest entry always winning ("a new frame brings its parts"). Not seen in the test client: the boot's look is unchanged, only when it plays.
- Docs: `docs/design/ui.md` ("Systems online"), `docs/approved-ideas.md`.
