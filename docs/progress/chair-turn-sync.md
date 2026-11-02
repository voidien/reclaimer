## The chair stays turned for a client that arrives late: done
- Found in the first real-client crossing: a pilot who came through a portal seated had the back of the chair filling the screen, until they stood up and sat down again. The turn was a one-off animation sent when the pilot sat, which a client not yet holding that Helm never got. The same held for a relog in the chair.
- The Helm now sends whether the chair is turned with its block entity data, and the animation follows that. Nothing is added to the save: the turn is worked out from who sits there, every tick.
- **Tests:** `theChairsTurnGoesOutWithTheHelm`, fault-checked. **Seen in a client:** a seated Drone through the gate and back, and a relog in the chair: a clear view each time.
