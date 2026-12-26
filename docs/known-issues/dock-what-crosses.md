area: Ships and stations (Sable, Aeronautics, the ship layer)
status: blocked
waits: the owner's row n1226d-da-dock-tanks-join
checked: 2026-12-25

A docked vessel can leave with less fuel than it came with, or more, where one of its Strapped Fuel Tanks stands end to end with one of the station's while docked: the two are one tank then (`hull/StrappedTankBlockEntity.row`), and the first fill or drain of either shares all of it evenly over the pieces of both. Nothing is made or lost, and with no fill or drain each piece keeps what it had. Whether a docked vessel's tank should stay a tank of its own is the owner's to say; `DockCrossingGameTests.strappedTanksDrainedWhileDockedPartWithEvenSharesAndNoneIsLost` states what happens today. (`dock-what-crosses`, 2026-12-25)
