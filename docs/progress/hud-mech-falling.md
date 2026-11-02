## The HUD says when a body is falling: done
- Past 8 blocks a second down, the flight HUD says FALLING in red, not HOVER. A Mech that walks off a ledge has its thrusters off and had no line at all: it now says FALLING: SPACE FOR THRUSTERS.
- **Tests:** `FlightPhysicsTest.onlyAFastDescentIsAFall`. **Seen in a client:** a Mech dropped on Ruined Earth: the line sits centred above the hotbar, and Space fired the thrusters.
