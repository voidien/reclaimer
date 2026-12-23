## 2026-12-23: a wired plate shares its power evenly (`wired-plate-shares`)
- A Wired Hull Plate or Wired Conduit gives each light, Relay or machine it touches an equal share of the power it has (the owner's Build it on n1222z-idea-wired-plate-shares). Until now the first was filled before the next got any, so with little power some lights stayed dark for minutes.
- What one has no room for goes to the others. The plates it touches still come first and Hull Batteries last.
- Tests: `WirePowerTest` (equal shares, the rate, leftovers, a trickle in turn), `HullGameTests.aWiredPlateGivesEachLampItTouchesAnEqualShare` (five lamps round one plate).
- Seen to fail: `tools/fault.py`, 5 of 5 caught (3 by unit tests, 2 by GameTests).
- Not seen in a client: only numbers change, and the test reads the lamps lit.
- Known issues: none.

Decisions pending (for the owner):
- None.
