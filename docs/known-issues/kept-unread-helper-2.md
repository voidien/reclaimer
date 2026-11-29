area: Extension points and API

A Blueprint Printer whose saved `schematic` is not a compound (a save hand-edited, or written by another version) keeps it as saved (`loadAdditional` keeps any tag), but its `keptLists()` holds only a compound, so broken it neither drops it nor has its item carry it, while `drops()` logs that its own item carries it: the tag is lost. It was so before the helper, with the same `instanceof`. A fix lets the printer's list hold any tag, as `ModCodecs.entriesOf` does for the Fabricator (kept-unread-helper, 2026-11-29)
