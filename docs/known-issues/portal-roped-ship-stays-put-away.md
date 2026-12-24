area: Ships and stations (Sable, Aeronautics, the ship layer)

A ship put away at Earth's gate that is roped or otherwise joined to a hull several chunks off turns back every ship whose landing spot touches its box, even where no block of it is in the way, until somebody goes to the gate. Sable loads such a ship only when the hulls joined to it can load too, and what a turned-back ship keeps loaded (`ShipPortalTravel.holdFarSide`) covers the touched ship's box alone. A fix: take in the boxes of the ships in `SubLevelData.dependencies()`. (third review of `portal-ship-in-the-way`, 2026-12-24)
