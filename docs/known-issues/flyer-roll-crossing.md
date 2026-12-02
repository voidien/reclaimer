area: Still to look at in a running game

A flyer's roll through a portal crossing, its ship tilted and turned by the gate, has never been seen in a client: the client's state is unit tested (`flight/CrossingRoll`, `CrossingRollTest`) and the server's turns told by GameTests, but the glue in `ClientFlightRoll` (the payload's handler, `serverMoved` from `ClientServerMovedMixin`, setting the yaw and roll) has no test, and no scene puts a flyer on thrusters aboard a crossing ship (idea n1202c-scene-portal-flyer would). (flyer-roll-crossing, 2026-12-02) (`flyer-roll-crossing`, 2026-12-02)
