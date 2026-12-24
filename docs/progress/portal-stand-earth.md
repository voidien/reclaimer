## 2026-12-24: a passenger standing on the deck is not slid off it on Earth (`portal-stand-earth`)
- **Fixed, a fault of `portal-standing-crew` from an hour earlier:** a passenger who stood on the deck was given the ship's speed on the far side everywhere. On Earth the pull sets them down on the deck again and the deck carries them, so they had that speed twice, and slid 8 to 13 blocks, off the bow, as the pilot braked. Now only one who hovered is given it there; where nothing pulls (deep space away from a Gravity Generator) one who stood still is (`ShipPortalTravel.cross`).
- Found in the two-player run with two real clients on the pack of b283fbe4d, in both of its rounds.
- Tests: `ShipPortalGameTests.aPassengerStandingOnTheDeckIsLeftToTheDeckOnEarth`, and `aPassengerStandingOnTheDeckKeepsTheShipsSpeedInSpace` as before.
CLIENT
