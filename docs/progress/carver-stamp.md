## 2026-12-22: the Plate Carver copies a carved block and stamps it elsewhere (`carver-stamp`)
- Two more settings on the carver's wheel (the owner's answer of 2026-12-22: "copy a carved block and stamp it elsewhere"). Set to copy, a click remembers the carved block and sets the carver to stamp.
- Set to stamp, a click cuts a plain block down to the same pieces, and the rest comes back into the tool. A sneaking click builds the whole block again in the place beside, out of the same blocks.
- It turns with you: what stood away from you as you copied stands away from you as you stamp. The outline shows what goes or comes first.
- A stamp is paid in full or not at all: pieces from the tool first, then one plain block of each kind it is short of, taken apart.
- The wheel's Stamp cell shows the block it remembers. A copy of a gone mod's block is kept but can't be built.
- Tests: `CarveBrushTest.aStampStandsToTheLookAsTheCopyDid`, `PlateCarverGameTests.aCopiedBlockIsStampedAsItWasSeen`, and the thousand random clicks now copy and stamp as well.
- 7 planted faults, all caught.
- Client look: the copy and stamp places on the wheel. The stamp's was blank until a block is copied; `look-touches` gives it an outline.
- Known issues: none.

Decisions pending (for the owner):
- n1222k-carver-stamp: how a stamp works. Default: it stamps only a plain block or an empty place, never over another carved block, and remembers one copy at a time.
