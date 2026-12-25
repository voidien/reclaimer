## 2026-12-24: a passenger who floats over the deck keeps the ship's speed on Earth (`earth-float-speed`)
The owner's answer of 2026-12-24 (n1224p-earth-slide): "Give it to people in the air only".
- **Was** (known issue `earth-passenger-starts-at-rest`, deleted): one who had stood on the deck comes out on Earth floating just over it, and was given the ship's frame with no speed, so they slid up to about 2 blocks aft before their dampener had caught up.
- **Now** they are given the ship's speed as well, as in deep space. One the deck carries again by the time their client answers is given nothing, as before: with the speed on top they slid off the bow when the pilot braked (`portal-stand-earth`). That carry ends once the ship brakes (`crossing-coast-ends`), which is why the speed could come back.
- `RejoinPlace.frameAfterCrossing` is gone: nothing used it any more.
- Left: the server may count one as on the deck while their own client has them float 0.9 blocks over it ("on the deck already" in its log); they still get nothing and slide a little.
- Test: `ShipPortalGameTests.aPassengerOverTheDeckKeepsTheShipsSpeedOnEarth`. FAULTS PENDING
Client look: PENDING
