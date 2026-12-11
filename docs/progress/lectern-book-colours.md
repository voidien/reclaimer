## Fix: a kitted lectern lifts the book's own dark words (2026-12-11, lectern-book-colours)

- Known issue `vkit-lectern-book-colours` (2026-12-03): on a kitted lectern a written book's own coloured words kept their colour, since a style colour never passes through the `drawString` colour argument that turns vanilla's black into `Kit.TEXT`, so dark blue, dark grey or black words read poorly on the kit's dark panel. `BookViewScreenKitMixin` gets a second `@ModifyArg` on each page line's `drawString`, its `FormattedCharSequence`, which wraps the line and gives each word with a style colour `VanillaKitLayout.bookWord`: kept when it reads on `Kit.HUD_GROUND` (`Contrast.READABLE`, 4.5), else mixed toward `Kit.TEXT` until it does, as a dark label is (`labelColour`). Only on a lectern the kit drew this frame; a book read from the hand is vanilla's.
- Tests: `VanillaKitLayoutTest.theBooksOwnDarkWordsAreLiftedUntilTheyRead` (dark blue, dark grey, black and dark red lifted until they read; aqua and yellow kept); faults 2 of 2 caught.
- Client look: `/vrphoto screen vanilla_lectern middle` at 1280 x 720 (GUI 3): the made-up book's dark blue word reads as a lighter blue on the kit's panel, its gold word keeps its gold (`lec2-book`).
- Known issues: the known issue's file is deleted.

## Decisions pending (for the owner)
- n1211u-da-lectern-dark-words: on a kitted lectern, a book's own dark coloured words are lifted toward the kit's text colour until they read on the dark panel, rather than kept as the author coloured them; bright colours are kept. (Decided alone: screen look; a client-only fix of a known issue.)
