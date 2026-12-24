area: Ships and stations (Sable, Aeronautics, the ship layer)
checked: 2026-12-24
reachable: yes

**One who quits in a Create seat aboard may come back standing, not seated:** for a player it tracks to a vessel (one who stood on the deck and then sat down), Sable writes a place of its own into the player's save and, as the save is read, takes the vehicle out of it before `ship/SeatBack.atLoad` looks for the seat. So no wait for the seat is made: they come back aboard, at their place on the vessel, but on their feet. Nothing is lost. A fix: write the seat down at the logout, as `SeatBack.BESIDE` does for a contraption's rider. Found by the review of `quit-on-contraption`, read in the code, not tried in a game; test players are not tracked by Sable, so `aPlayerInACreateSeatThatFlewOnSitsInItAgainAtLogin` does not see it. (`seat-back-tracked-rider-stands`, 2026-12-24)
