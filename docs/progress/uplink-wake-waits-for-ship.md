## 2026-12-22: A body woken from a far Uplink link stands on its ship when the ship loads a moment later (`uplink-wake-waits-for-ship`)
- A main body left on a parked ship through its own Uplink, whose ship has turned since, was stood on the deck only if the ship was loaded in the tick of the wake. After a link to a shell past the view distance it is not: the ship comes in with its chunks a moment later, and the body stood upright as the world is, in the hull of a ship turned over. Now the wake waits for the ship and does then what it would have done at once.
- `BodyUplink.standAboard` keeps the woken body in a `PlayerCache` when its ship is not there, and `standOnceLoaded` asks again each tick from `onRide`. The rest of the wake is unchanged and shared (`stand`), so a body off its spot is still left alone. The decision is `BodyUplink.afterWake`, which is `SavedHold.step` (a held body waiting for its ship) with the wake's own `ON_SPOT`, so no new number: it waits up to `SavedHold.WAIT_UNLOADED` ticks and gives up when the ship is gone for good or the body has moved, died, linked again, changed dimension or been held, seated or carried.
- Nothing is saved. An addon's hold listener that throws while the body is stood is logged, as it is for a shell taken over (`Links.standOnItsShip`), so it can't stop the server's tick.
- `link status` says of a vessel not loaded that the body waits and is stood on the deck once it is.
- Tests: `WakeOnSpotTest` (the decision, two tests), `UplinkModuleGameTests.aBodyWokenBeforeItsShipIsLoadedStandsOnItsDeckOnceItIs` (a real unload and reload of a ship turned over, `VesselReloads`, the wake between the two). FAULTS_RESULT
- Not tested in the game: the reasons to give up other than in the unit test, and the listener that throws while the body waits.
- Not seen in a client: the wake runs on the server; a real client's own move before the ship comes in ends the wait.
- Known issues: L126 narrowed. A body that moves, or whose player logs out, before its ship is loaded stays upright as it woke.

## Decisions pending (for the owner)
- (n1221q-da-uplink-wake-wait) A body woken before its ship is loaded waits for it as long as a held body does (`SavedHold.WAIT_UNLOADED`, 600 ticks), and is left as it woke once it has moved 0.05 blocks, the wake's own line. Default taken: both numbers reused, none new.
