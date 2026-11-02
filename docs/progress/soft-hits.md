## A light ship gives way
- A crash into a ship now costs what the body really loses: of the speed the two closed at, about the ship's share of the two masses (`ShipPushMath.bodyLoses`). A light ship gives way and hurts little, and a heavy one is still like hitting a wall.
- An off-centre hit turns a ship less: `ships.bodyPushSpin`, 0.25, is the share that acts where the hit lands, and the rest goes through the middle. One hit had spun a light ship at 422 degrees a second.
- One hit gives a ship at most `ships.bodyPushMost`, 0.25, of the speed the two closed at. Only light ships reach that limit, so a hard landing no longer throws a balloon, and pushing a heavy ship is unchanged.
- **Decided alone:** both numbers are first guesses, in config.
