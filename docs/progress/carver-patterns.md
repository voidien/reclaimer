## 2026-12-23: the Plate Carver remembers several patterns to stamp (`carver-patterns`)
- The carver now keeps up to 8 copied blocks, not one (the owner's answer on row n1222k-carver-stamp: "Several patterns to pick from"). Stamping over a carved block stays refused.
- A copy is added and is the one it stamps. A block it has already gets no second place: it is picked, and stands as you saw it this time.
- When it is full, its oldest pattern is forgotten, and the message says so. The one you were stamping with is never the one that goes.
- The wheel shows the patterns as small pictures left of Copy and Stamp. Click one to stamp it, right-click it to forget it. A line under the wheel says so.
- The tooltip says how many it remembers.
- A carver from an older save keeps the one pattern it had. A pattern with a gone mod's block is kept and can't be stamped, as before.
- What is sent to the client is much smaller: eight patterns of 128 different blocks each are under 6,000 bytes. A Carved Block's item is sent the same way.
- The server checks each click on the wheel: the carver in hand, that the pattern is there, and that the player saw as many as there are.
- Tests: `CarvePatternsTest`, `CarveWheelScreenTest`, `PlateCarverGameTests.aCarverStampsThePatternPicked`, `aCarverSavedWithOnePatternKeepsIt` and `aFullCarverIsSmallToSend`; the thousand random clicks copy and stamp several patterns too.
- A carving said to be of more than 128 blocks is refused before any is read (found in review: a made-up packet could have used up the server's memory).
- 8 of 8 faults caught.
- Client look: the wheel with three and with eight patterns at GUI scale 2 and 3, on 2026-12-23. Every picture is clear and nothing overlaps.
- Not seen in a client: the hint line and the tooltip line.
- Known issues: none.

Decisions pending (for the owner):
- n1223a-carver-patterns-kept: how many patterns a carver keeps. Default: 8. A ninth pushes out the oldest, never the one picked so far, and says so.
- n1223a-carver-patterns-again: copying a block it already has, from another side. Default: it keeps its one place and turns to how you saw it last.
- n1223a-carver-patterns-forget: forgetting the pattern it stamps. Default: the next one in the list takes its place, and the carver stays set to stamp.
