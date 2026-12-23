## 2026-12-23: a broken Carved Block keeps pieces it can't read (`carved-keeps-unread`)
- Known issue `carved-unread-lost-when-broken`: pieces a damaged or edited save made unreadable were kept while the block stood, and lost when it was broken; the item left could not be put down.
- The item carries them as they were saved (`kept_unread`, as a Station Core's does), can be put down, and the block keeps them again; pieces that can be read again by then come back. An explosion always leaves such a block's item.
- The item's tooltip is the shared one, "Keeps 1 stack(s) for a missing mod".
- Tests: `CarvedBlockGameTests.aGoneModsPiecesAreKeptAndAPrintPaysForWholeBlocks`.
- Seen to fail (`tools/fault.py`, 3 of 3 caught): the block entity not handing its unread pieces to the item; the item with only unread pieces not put down; the pieces not read back from the item.
- Not seen in a client: only a damaged save shows it.
- Known issues: none new.
