area: Black holes
status: open
checked: 2026-12-19

A hovering guest whose connection drops (or whose client hangs over about 3 s) while their vessel flies on is written down aboard nothing and never carried: the logout's last report counts only if the server still has the guest in that vessel's frame (`CrewAway.java` about 471, `ShipFrame.ship`), and the server drops the frame once the vessel passes `flight.shipFrameRange` (48 blocks, 64 with the dampener) from the frozen guest, about 3 s at 15.7 b/s, well before a keepalive timeout (15-30 s). The same at the half-second quiet for a vessel over about 96 b/s. Fix: when `byLastReport` holds, look the vessel up by the UUID the report names, not the current frame (review of rejoin-disarm, 2026-12-19). (`rejoin-quiet-past-frame-range`, 2026-12-19)
