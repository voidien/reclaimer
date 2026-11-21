## module-swap-words: a filled mount says a module there swaps (2026-11-21)
Found in the first hour's second client pass (a fresh survival world, 1280 x 720 at GUI scale 3): after the first Dust Sensor went into the Sensor Dome's mount, the Body tab still read "Install Sensor module: Nothing matching in your inventory." and offered a Dust Sensor to queue in the Replicator, as if it had not gone in, though the player had no Carbon left to make one. A module put on a filled mount swaps with the one there (`Bodies.installModule` hands the old one back), so a filled mount now heads its list "Swap in another Sensor module:", says "No other one in your inventory." when there is none, and offers no design to queue (`BodyPanel`, lang `body.void_reclaimer.swap_module`, `no_other_parts`). The heading now wraps to the panel's width, as the line under it did: the longer one reached the frame. An empty mount, and a socket's sections, read as before. No unit test: drawing only.
- Client look: (a fresh survival world, 1280 x 720 at GUI scale 3) with the Dust Sensor in, "Swap in another Sensor module:" over two rows and "No other one in your inventory.", no design to queue; with it taken off, "Install Sensor module:" and the sensor from the inventory, as before.

## Decisions pending

## Ideas for the owner
