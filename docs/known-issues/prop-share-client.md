area: Ships and stations (Sable, Aeronautics, the ship layer)
status: open
checked: 2026-12-14
reachable: yes

An Airship Propeller a computer holds at a share of its push (`setPower`, `setPowerNormalized`) shows its full thrust on the goggles: the share is set on the server and read by Sable's physics tick and CC there, but it is not sent to the client, whose copy of the propeller keeps a share of 1, so Aeronautics' goggle line, which reads `getThrust()` on the client, does not scale (`setPower(0)` still shows full thrust). The push itself is right. The fix is the share in the propeller's client packet (`write`/`read` with `clientPacket`) and a `sendData()` when it changes, with a test that the client copy follows; left for its own PR (the review of cc-gyro-propeller, 2026-12-14) (`prop-share-client`, 2026-12-14)
