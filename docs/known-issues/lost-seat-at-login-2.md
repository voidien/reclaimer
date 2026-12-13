area: Remote control and helper drones (`link/`, `helper/`)

Only a black hole's take marks a seat lost for a player who is away (`SeatsAway`): a seat broken some other way while its player is away (another LAN player breaks it) is still not told at their login, and their wake may go to its last place. A seat a ship only moves is removed and found again too, and the found-again check needs the player online, so a mark at any removal would wrongly lose a moved seat. (lost-seat-at-login, 2026-12-12) (`lost-seat-at-login`, 2026-12-12)
