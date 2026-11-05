## Showcase, PR 0c: the command, the hub, the tour and the kit
- `/void_reclaimer showcase build|tour|list|kit|cancel` (`command/ShowcaseCommand`): exhibit and wing names are arguments, so a new exhibit adds no command word. Messages are plain text.
- `Showcase`: the catalog, hub first then each wing by slot, from each wing's own list (`BlocksWing`, `FactoryWing`, `ShipsWing`, `BodiesWing`, `SpaceWing`, `EarthGates`, `EarthVillage`; empty for now), checking ids are unique and no two exhibits share a slot.
- `HubExhibit`: a lit plate west of every row with how to get about and a directory of every wing's exhibits, made from the catalog as it is built.
- `Tour`: next and prev from the exhibit nearest the player, across dimensions; reads the label in chat; refuses while linked to a shell.
- `ShowcaseKit` (the owner's answer: the player's choice): a full body, Mech unless named, every milestone at once, dust and energy filled. It writes no world data.
- `Exhibit.slotAnchor(grid)`, so the hub and Earth's exhibits stand where they should; labels are drawn 1.5 times as big.
- Every exhibit gets a GameTest without anyone writing one: `ShowcaseExhibitGameTests` (and `ShowcaseAeroGameTests` for Sable exhibits) builds it twice through the real queue and checks its label, its chest, that every creative motor is stopped, its own `check()`, and that the second build is the same, with no second ship or entity (`ShowcaseChecks`).
- Docs: `docs/showcase/README.md` (commands, where things are, how to add an exhibit), a page per wing that `ExhibitsListedTest` checks, the commands in `docs/debug-commands.md`, a line in `CLAUDE.md`.
- Tests: `showcase_hub` (generated), `ShowcaseBuilderGameTests.theKitUnlocksEverything`, `ExhibitsListedTest`. Fault-checked on a kit that unlocks nothing and missing labels. Seen in the client: the hub built and toured to.
