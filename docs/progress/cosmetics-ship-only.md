## Cosmetics are for a Ship: done
- The Drone, Mech, Shuttle and Titan are drawn as one whole model, so Brass Trim and the Cogwheel Crown had nowhere to show. They now refuse both at install, and the Body tab says why on hover. A Ship takes them.
- It is data: the tag `#void_reclaimer:modules/trim` and the chassis field `"trim": false`, so a pack's chassis takes trim unless it says otherwise. Running Lights are not trim and work on every body.
- A body that wore one before this keeps it until a section changes, when it goes back to the inventory.
- **Tests:** `onlyAShipWearsTrim`, fault-checked. **Seen in a client:** on a Drone's cosmetic mount Brass Trim is greyed out and says why, and Running Lights still say "Click to install".
