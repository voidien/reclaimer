## 2026-12-24: a passenger who floats over the deck keeps the ship's speed on Earth (`earth-float-speed`)
The owner's answer of 2026-12-24 (n1224p-earth-slide): "Give it to people in the air only".
- **Was:** one who had stood on the deck comes out on Earth floating just over it, and was given the ship's frame with no speed, so they slid up to about 2 blocks aft before their dampener had caught up.
- **Now** they are given the ship's speed as well, as in deep space, if they fly there. That carry ends once the ship brakes (`crossing-coast-ends`), which is why the speed could come back.
- **Not given:** one the deck carries again by the time their client answers, as before: with the speed on top they slid off the bow when the pilot braked (`portal-stand-earth`). Nor one who stood on the deck and walks on Earth (a Diver, a Mech, a body with no thrust): the deck has them again at once, though the server may not know it yet. They keep the frame alone, as before. A review found that case before it landed.
- Left (known issue `earth-passenger-starts-at-rest`, narrowed): the server may count one as on the deck while their own client has them float 0.9 blocks over it; they still get nothing and slide a little.
- Tests: `ShipPortalGameTests.aPassengerOverTheDeckKeepsTheShipsSpeedOnEarth` and `aWalkerFromTheDeckIsNotSentTheShipsSpeedOnEarth`. Seen to fail: the frame alone for all who stood, the speed given to one the deck carries, and to a Diver, at the crossing and as their client answers.
Client look: PENDING
