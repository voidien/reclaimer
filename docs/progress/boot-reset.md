## The boot layer, the signal map and the death screen's cards are emptied on leaving a world (i102, 2026-11-12)

- Three more kinds of client state on `client/ClientResets` (sixteen now):
  - `BootLayer`: the player watched, the frame, the sensors seen and a boot in play. A tick with no player already forgot them; leaving a world now does too.
  - `SignalMapperLayer`: the map's texture is released and the waiting map dropped. Before, a world joined within 100 ticks of the last map's game time could show the old world's map until its own came; "never heard" is now a time far before 0, not 0.
  - `DeathScreenCores`: the cards and the shells the server listed. Before, the shells from a death in one world could show as cards at the first death in the next, until the server sent that world's list.
- Seen in the headless client: `/vrclient statics` lists "boot: player watched and sensors seen: 2", "death screen cards and shells: 0", "signal map: 0".
- **Not seen:** any of the three emptied across two worlds (the headless client has one), and the signal map drawn again after its texture was released.
- Still open in i102: the Leave Shell confirm, pilot and flight input state.
