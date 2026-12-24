## 2026-12-24: a passenger who floats over the deck on Earth stays with the ship (`crossing-keeps-frame`)
- **Found in the two-player runs of 2026-12-24:** a passenger who stood on the deck in deep space came out on Earth a hand over it, held up by their thrusters. Sable counts them on nothing until they touch the deck, and the crossing had ended the ship's frame, so when the ship flew on, or left again later, they stayed where they were.
- Now they keep the ship's frame past the portal until they first steer or touch the deck (`RejoinPlace.frameAfterCrossing`, `ShipFrame.keep`), so the dampener follows the ship as it does in space. They are still sent none of the ship's speed (`portal-stand-earth`: that slid them off when the pilot braked).
- `AddSpeedPayload.Frame` says whether the frame coasts at first (a catch-up's does, this one does not).
- Tests: `ShipPortalGameTests.aPassengerStandingOnTheDeckIsLeftToTheDeckOnEarth` now also asks for the frame and what the client is told; `AddSpeedPayloadTest.aFrameAloneArrivesWithNoCoast`. Seen to fail with 4 faults.
Client look: PENDING
- **The network version is 27:** a server and its players need the same new pack; an older one is refused at the login instead of kicked at the first crossing.
