## Ideas for the owner
- (n1117d-clamp-cc-event) **A CC event for the Mag Clamp, `vr_mag_locked` and `vr_mag_let_go` (with the reason)**, beside the game-bus events built in `mag-clamp-events`. A docking script could then wait for the lock instead of polling `getStatus`, as the Cargo Railgun's `listen()` lets a script wait for a shot.
- (n1117d-drone-recall-key) **After drone takeover: a key in a drone body that sends it home to its Charging Pad as you leave it**, so a drone flown far off with a low battery is not left to drift. It would reuse the drone's own home trip (`helper/HomeTrip`).
