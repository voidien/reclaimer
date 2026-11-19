## Gravity sync: a field on a vessel the client hasn't got comes with the vessel's place (2026-11-19)

The owner's answer of 2026-11-19 on the Running page (row `n1119f-grav-unseen-vessel`, as recommended): "Send the vessel's place too". Before, a field on a vessel the client had no `SubLevel` for (one far off with a long reach) was left out on that client: `GravityFields.placed` placed each sent field by the client's own view of its vessel, and it had none.

- `GravitySync.Far` (new record, with its stream codec): a vessel's id and its pose (position, orientation, rotation point, scale).
  - The server's list now carries, beside the fields, the place of each vessel with a field in it whose middle is not surely among the chunks the player is sent: `GravitySync.FAR_MARGIN` (2) chunks inside its view, the 3 x 3 round it at least (`surelyHas`, from `ServerPlayer.getChunkTrackingView`).
  - A chunk just come into the view is sent a little later, and its vessels after that, so near the edge the place goes too. A game that has the vessel goes by its own view of it, so an extra place costs only bytes.
- Resent only when it matters (`GravitySync.farMoved`):
  - a far vessel's place goes again once it has moved `GravitySync.FAR_MOVE` (0.25 blocks) from the place last sent;
  - or it has turned enough that a field's middle moves that much: `FAR_TURN` (1 degree) at most, less on a big vessel whose field lies far from the point it turns on (`turnEnough`, `lever`);
  - or the set of far vessels changed.
  - The turn is read the same whichever sign the orientation is written with, and from orientations a hair off unit length.
  - A still vessel is sent once.
- `GravityFieldsPayload` is now `(fields, far)`. `client/ClientGravityFields` keeps the far places with the list and drops them with it; `GravityFields.poseOf` places a field by the client's own pose of its vessel first, and by the sent place only when it has none (installed from `VoidReclaimerClient` as `GravityFields.clientFarPose`).
- Tests: `GravitySyncTest.aFarVesselsPlaceIsItsPose`, `aFarVesselIsSentAgainOnlyOnceItHasMovedOrTurnedEnough`, `aFarVesselsTurnCountsByHowFarItsFieldLiesFromTheTurnAndNotByHowTheTurnIsWritten`; `GravityFieldsPlaceTest.aFieldOnAVesselThisGameHasNotGotIsPlacedByThePlaceTheServerSent`; `GravityFieldsPayloadTest` round-trips the far places; GameTest `GravityGameTests.aFieldOnAFarVesselComesWithTheVesselsPlace` (a ship with a generator of reach 8, a test player 68 blocks east, outside its 2-chunk view: the place is sent, not again while the ship is still for 10 ticks, again after a 3-block move, not after two creeps of a tenth of a block a tick but again after the third, and not at all once the player stands beside the ship). Every wait in it only asserts, so a timeout fails it rather than throwing on a removed ship, and a new `@AfterBatch` of `gravity_on_a_ship` takes away its player and both of the batch's ships whatever happened.
- Reviewed (an independent reviewer, as a networking change). Applied from it:
  - the margin inside the view;
  - the turn by the field's lever;
  - the orientation's sign and length;
  - the test's waits, the creep step and the batch's clean-up;
  - the docs below.
  Not applied, and why:
  - Its finding that Sable's client may hold a vessel out of view and stop moving it can't be checked without a client. It is a new known issue.
- Docs:
  - `docs/design/world-and-dust.md` ("Gravity sync");
  - `docs/debug-commands.md` (`/vrphoto fields`);
  - `docs/design/plans.md` (PR 1's review note (a)).
- Known issues: this PR deletes the line about a vessel the client hasn't got, and adds the unchecked one above.
- Ideas from the review (for the owner, in the stretch report):
  - `/vrphoto fields` saying, for each vessel, whether its field was placed by the game's own view, by the sent place (and how far apart the two are), or left out.
  - A client message naming the vessels in the server's list it has no ship for, so the server sends the places of exactly those.
  - Speed and spin sent with the place, so a client runs a far vessel on between sends.
  - The shared per-player "near" sender (row `n1119i-near-sender`): fields, spins and now places make three.

Seen to fail (`tools/fault.py`, 7 of 7 caught):
- No far vessel's place sent: the GameTest's first wait failed with only the field sent.
- The last place stored every tick, even without a send: it failed at the creep step, after 0.3 blocks crept with no new place sent.
- No moved place sent again: it failed at the 3-block move.
- The sent place ignored on a client: `GravityFieldsPlaceTest` failed, the field had no pose.
- The lever ignored: `aFarVesselsTurnCountsBy...` failed at half a degree with a field 100 blocks out.
- No division by the orientations' lengths: it failed on the turn a hair short of unit length.
- No `Math.abs` on the dot product: it failed on the same turn with the other sign.

Not seen in a client: the sent place is used only for a vessel the game hasn't got. That takes a render distance of 2 to 4, or a generator 80 or more blocks off its vessel's middle. The look that would settle the review's unchecked point is in the new known issue: `/vrphoto fields` saying which pose placed each field. It is listed as an idea, not built.
