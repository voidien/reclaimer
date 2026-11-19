## An Uplink body off the deck when its link is made rides no ship (2026-11-19)
A test the Uplink's review left owed (`docs/known-issues.md`, the Uplink line): the check that a body left through its own Uplink still stands on the ship when the link is made (`BodyUplink.standsOn`, from `leftOn` in the link's callback) was tested only by itself.

- New GameTest `UplinkModuleGameTests.aBodyOffTheDeckWhenTheLinkIsMadeIsLeftOnNoShip`: a body held to a parked deck asks for a link and, in the same tick, is let go and moved 8 blocks over the deck; the link is made at the end of the tick from where the body went, and notes no ship. The known-issues clause now says only the far shell's chunk wait is not driven (it calls the same callback later).

Seen to fail: with `leftOn` noting the ship whether or not the body stands on it, the test failed ("a body that went off the deck before the link was made was left on the ship").

Not seen in a client: a test-only change.
