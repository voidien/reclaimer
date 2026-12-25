## 2026-12-25: a Crew Locker, a Medicine Cabinet and a Cargo Crate hold items (`usable-storage`)
The owner's answer of 2026-12-25: these pieces store items, with a peripheral, and keep them when the ship moves, jumps or docks. It replaces the 2026-12-24 answer that a crate is a look only.
- A right-click opens the game's own chest screen: two rows of nine in a Crew Locker, one row in a Medicine Cabinet and in a Cargo Crate. Create's wrench turns a locker or a cabinet and does not open it: `FloorPieceBlock` and `FacePieceBlock` hand a wrench's click on, so it also turns an Airlock Panel instead of pressing it (`aWrenchTurnsAPieceThatAnswersAClick`).
- Hoppers, funnels and pipes reach them from every side, a comparator reads how full they are, and CC's inventory functions list and move what they hold.
- A Fabricator aboard counts them as storage (`#void_reclaimer:linked_storage`).
- What they hold goes with them aboard a ship or a station and back, once. Broken, they drop it. A stack of a mod that is gone is kept as saved and goes with the block's own item.
- Tests: `StowageGameTests`, three in `RemovalPathsGameTests`, two in `KeptItemsGameTests`, three holders in `StationGameTests`.
- Client look: 2026-12-25, a Crew Locker, a Medicine Cabinet and a Cargo Crate against a wall, and the locker's screen with its two rows.

## Decisions pending (for the owner)
- (n1225q-stowage-slots) **How much do they hold?** Crew Locker 18 stacks, Medicine Cabinet and Cargo Crate 9 each (taken) / a crate 27, as a chest / all 9. They are cheap: one print gives four lockers, or eight crates.
- (n1225q-stowage-hoppers) **May hoppers and pipes reach them?** Yes, as any chest (taken) / hands and computers only.
- (n1225q-stowage-fabricator) **Does a Fabricator use what is in them?** Yes, as in a Relic Locker (taken) / no, they are for people.
- (n1225q-stowage-far) **Can they be opened from afar?** No, a computer can read them (taken) / yes, on the far screen list as the Station Core.
