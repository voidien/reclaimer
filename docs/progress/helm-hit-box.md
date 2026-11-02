## The whole chair answers a click: done
- A right-click anywhere on the Helm's chair now sits you in it, not only on its base. The chair is nearly two blocks tall, and a look only reaches the blocks it passes through, so the block above holds an invisible top with no collision, no item and no drops (`ship/HelmTopBlock`).
- Bodies still only meet the old base, a seated pilot's look goes through the chair, and mining the top mines the chair. A Helm grows its top within a second wherever the block above is air, so chairs in old saves get one, and any block can take its place.
- No CC peripheral: the top has no state or actions.
- **Tests:** `HelmChairGameTests`, fault-checked. **Seen in a client:** on the test ship, a click on the back of the chair seated a Drone. Seated, three seconds of mining left the chair whole. A Drone and a Mech flew through the top with no change of speed or line, and the old base still stops a body at Helm height.
