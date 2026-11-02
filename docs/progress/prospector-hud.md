## Ore Prospector, part 2: the marker and the ping
- Each ore is a dot on the HUD in its map colour, and the nearest eight carry a name and distance. A ping follows the nearest and quickens from every 3 seconds to every 0.4 as you close in.
- **Decided alone:** dots for every ore and labels for the nearest eight, the ping's speed and pitch, and a client config to turn it off, since a rich field would otherwise ping all the time.
- **Placeholder:** the ping is a vanilla note block behind our own sound event, `prospector_ping`.
- **Seen in a real client,** with Sodium and the other performance mods: at a silicate giant it marked rich rock, gold, zinc and copper, and Void Alloy at 103 m through the rock, each in its own colour, with the "Prospector ping" subtitle. Taking the sensor out cleared the marks and the ping at once.
