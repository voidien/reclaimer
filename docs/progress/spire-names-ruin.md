## A Spire in a restored sector says where the ruined ground begins (2026-11-23, spire-names-ruin)
**Asked by:** the owner's answer on the Running page, 2026-11-23 19:29, row `n1123n-sector-edge-shown`: "Build it: the Spire, used with an empty hand, also names the way and distance to the nearest unrestored ground" (as recommended).

**Why:** a Genesis Pulse turns its whole 256-block sector to grass, to a straight edge, and leaves no Ashen Slag in it at any depth. Each later pulse needs 16 slag for its slurry, so the player goes to the sector's edge for it: 20 blocks from the playtest's tower, up to 128 from one in a sector's middle. Nothing named the edge; in the playtest it was found by probing with commands.

**Built:** a tower in a restored sector, used with an empty hand, says "This sector is restored. Unrestored ground: 20 blocks east" on the action bar, where it said "This sector is already restored. Raise a tower in another one." The distance is level, from the tower's centre to the nearest column of any sector not yet restored, and the way is one of eight by the compass (north is -z, east +x, as on the game's map). A restored neighbour is passed over for the next nearest. With all 16 sectors restored it says "Every sector is restored: no ruined ground is left." `earth/UnrestoredGround` (pure) finds it; `SpireBlockEntity.line` words it.

**Defaults taken alone (on the Running page, `n1123o-spire-ruin-choices`):**
- Only a tower in a restored sector says it. Over unrestored ground the ruin is underfoot, and the tower's line is about its charge or what it lacks, as before.
- The new line takes the place of "Raise a tower in another one": the action bar holds one line, and the way to the ruin is where the next tower goes too.
- Measured from the tower's centre, not from the player: the same number for everyone, and the one the tower's sector is read from.
- Eight ways ("north-east"), not degrees or coordinates.
- The goggles, Jade and the computer's peripheral are unchanged (a computer still reads `sector_restored`).

**Tests:** `UnrestoredGroundTest` (the nearest edge and its distance; a restored neighbour passed over; the way across a corner; none on a whole planet; the eight ways) and `SectorGameTests.aTowerInARestoredSectorSaysWhereTheRuinBegins` (a real tower in sector 13 clicked by a player: "30 blocks east" with only its own sector restored, the way north past a restored sector 14, the all-restored line, and its old line over unrestored ground).

Client look: (2026-11-23, a copy of the playtest world `vrstar1`, the tower at -20 70 480 in restored sector 13, used through `debug use`) the action bar read "This sector is restored. Unrestored ground: 20 blocks east", whole, on one line above the hotbar. The playtest had found the first slag at x 0, 20 blocks east of this tower. With three lines of chat up, the chat covers the line's left half, as it does every action bar line (in the known issues for the arrival). The same look showed `receiver-named-early`'s card for the first time in a client: "One truss in orbit" with its two sentences on three rows, in a world that already had its trusses.

Seen to fail: four faults, four caught (unrestored sectors skipped in place of restored ones; north and south swapped; the block's old line: "the tower said [message.void_reclaimer.spire.sector_restored]"; the distance from the Spire block and not the tower's centre: 145 where 143 was due).

**Ideas for the owner:**
- (n1123o-spire-ruin-peripheral) the Spire's computer peripheral could give the same answer (`getNearestUnrestored()`: blocks and way, or x and z), so a script can send a drone or a rover for slag.

**Known issues:** none.

- Closes: n1123n-sector-edge-shown
