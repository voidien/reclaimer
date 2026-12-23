area: UI and HUD
status: narrowing
checked: 2026-12-23

A HUD pin or a far-list row aboard a ship is lost when the ship flies more than 16 blocks and is set down while its player is off the server, and the server also stops before that player is back: where a set-down ship's blocks went (`control/SetDowns`) is kept for the session only. Only a guest in multiplayer can meet it, as a player on the server has their pins read once a second. Fix: save the moves with the level (a new optional saved field). (`block-identity`, 2026-12-09, narrowed by `pin-set-down`)
