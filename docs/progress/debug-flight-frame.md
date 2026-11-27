## debug-flight-frame: `debug flight` and the photo facts print the ship frame a body flies in (2026-11-26)

A debug aid only, for replay finding 69 (row `n1126h-thrust-one-way-crawl`, its recommended option, built under the stretch's brief "fix what the replay finds" so the next sighting names its cause; the row stays open). For 20 minutes thrust one way crawled and the other way doubled, as a ship frame going about 6 b/s would make it; a rejoin ended it, and nothing printed the frame.

- `ShipFrame.readout` (wording in `describe`, pure): the ship this side flies the body relative to, how far off it is, its speed where the body is, and the ship Sable counts the body as on (which `ShipFrame.aboard` takes at any distance).
- `debug flight` ends with "Ship frame, as the server has it: ...; in that frame the body moves at N b/s". Flight is the client's, so the photo facts gained `Client: flies in ...; moving N b/s in it` (`PhotoDebug.clientLines`). `docs/debug-commands.md` says to take a photo before a `/tp` or a rejoin when thrust crawls one way.
- Tests: `ShipFrameTest.theReadoutNamesTheFrameAndTheShipSableCountsTheBodyOn`, and the line of a body alone in space in `FlightReportGameTests`.

Client look: in world `vrtest`, a Mech alone: `debug flight` ended "Ship frame, as the server has it: no ship's frame; Sable counts the body as on no ship; in that frame the body moves at 0.0 b/s", and the photo facts read "Client: flies in no ship's frame; Sable counts the body as on no ship; moving 0.00 b/s in it". At the Helm of the `ship` scene (`debug sit`): the server said "the frame of Test Ship, 0.0 blocks away, going 0.0 b/s where the body is; Sable counts the body as on no ship", the client "the frame of Test Ship, ...; Sable counts the body as on Test Ship". So at a Helm the two sides already differ on the ship Sable counts the body as on: the client has one where the server has none, which is the kind of client-only state finding 69 points at.

Known issues: no test reads the line of a body that has a frame, and none the client's line.
