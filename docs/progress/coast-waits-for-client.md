## 2026-12-24: a client that stalls right after a portal does not lose its place aboard (`coast-waits-for-client`)
From a review of the portal passenger fixes, by reading the code; not seen in a run.
- **The fault:** a passenger floating aboard gets the ship's speed after a crossing, and that coast ends early when the ship changes speed (`crossing-coast-ends`). A client that stalled for a second took the coast, its end and vanilla's absolute resend of the teleport in one go: the end had set the frame's speed to nothing, so the resend left the body at rest in a flying hull, up to about 12 blocks behind at 20 blocks a second.
- **The fix:** the coast does not end while that client has a teleport to answer (`RejoinPlace.followsAgain`), and a body already in a ship's frame keeps the frame's speed when the coast ends (`ShipFrame.keep`), for any other teleport in the same go.
- Relief's count of looks at a passenger behind their ship (`relief-allows-lag`) starts again once it has moved them, and wherever it does not look (seated, held, coasting after a portal): it used to stay at its limit, so the wait worked once and a lift followed every second.
- The log names one more outcome of a crossing: a floating passenger something else carries gets nothing.
- `docs/known-issues/hitch-frame-speed.md` says up to what speed its fixed part holds.
- Tests: `ShipPortalGameTests.aFloatingPassengersFrameStopsWithTheShipAfterACrossing` and `BoxedReliefGameTests.aPassengerBehindTheirShipIsNotMoved`, both longer. Faults (`tools/fault.py`): 4 of 4 caught.
Not seen in a client: a stall right after a crossing needs a tool that freezes a client, which there is none of yet (an idea for the owner).
