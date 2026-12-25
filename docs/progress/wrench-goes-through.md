## 2026-12-25: Create's wrench turns a Strapped Fuel Tank, a Probe Launcher and a Shield Pylon (`wrench-goes-through`)
- Before, the wrench's click was the block's own: the tank and the pylon read out and the launcher opened, so a pylon set down with its shaft the wrong way had to be broken. The new test found the pylon. Found while fixing the same in the Medicine Cabinet (`usable-storage`).
- `everyBlockAWrenchTurnsLetsTheWrenchThrough` asks every block of ours that is an `IWrenchable`, so a new block that opens on a click can't bring it back.
- A tank turned out of a row keeps what its own piece held, as pieces with different fluids do: each piece holds its share (`StrappedTankBlockEntity`), and the ends are worked out anew by `updateShape`.
- Not seen in a client: it is a click that turns a block, told by GameTests.
