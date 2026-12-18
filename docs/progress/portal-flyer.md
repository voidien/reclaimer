## Tools: portal-flyer, the scene `portal_flyer`: a rolled Mech flyer over a tilted ship drifting into a lit portal (2026-12-18, portal-flyer)

- `/void_reclaimer scene portal_flyer` (`debug/PortalFlyerScene`, idea n1202c-scene-portal-flyer): `portal`'s lit portal and ship at a spot of its own, the ship pitched 20° bow down, the player over the deck's stern corner made a Mech-class flyer on thrusters with the dampener off, looking south along the deck, its roll 30° as the server hears it; as the ship starts to drift (5 s) the flyer is given its speed. `PortalScene`'s portal-and-ship build is shared (`litWithShip`); its own scene is unchanged. Its ships are named `Flyer portal ship`, so neither portal scene takes the other's away.
- `/vrclient flyroll <degrees>` (`client/debug/FlyRoll`): sets the client's own flight roll, which no server command can (the roll is the client's, unsynced); the scene's chat names it.
- Stopped short of: a crossing as crew is not forced. The scene builds the state only; whether the game takes a drifting flyer as the ship's crew (Sable tracking it, or a hold, which a flyer never has) is gameplay, untouched: `debug portal why` says at the time. The known issue `flyer-roll-crossing` stays open and now says how to look.
- Docs: `docs/debug-commands.md` (the scene in the scene rows, the `/vrclient flyroll` row), `docs/known-issues/flyer-roll-crossing.md` (how to see it now), the backlog line removed from `docs/debug-tools-backlog.md`.
- Tests: `TestScenesGameTests.thePortalFlyerSceneRollsAMechOverATiltedDeck` (tilt, portal lit and ahead, feet on the deck in its frame, Mech class, thrusters, dampener, roll and heard roll, the push), seen to fail with faults in `faults.txt`.
- Not seen in a client: the scene and `/vrclient flyroll` were built and tested on the server only; the first client look is the crossing the known issue asks for.
- Old wording: none.
- Left: the client look itself (known issue flyer-roll-crossing).

## Decisions pending (for the owner)
- (n1218h-da-pflyer-body) The scene makes your body a basic Mech (`body preset @s mech`) when it is of another size class, and says so: the scene needs a Mech-class flyer; a body already Mech-class is kept. Debug aid, decided alone.
- (n1218h-da-pflyer-settings) The scene switches your thrusters on and your inertial dampener off (creative thrusters on in creative) in your own flight settings, and says so: with the dampener on the flyer brakes in the world and the ship slides out from under it. Debug aid, decided alone.
- (n1218h-da-pflyer-push) As the ship starts to drift the flyer is given its speed (1 block a second south), so it drifts over the deck with it; the crossing itself is left to the game. Debug aid, decided alone.
- (n1218h-da-pflyer-roll) The client's roll is set by a new client command, `/vrclient flyroll <degrees>`, named in the scene's chat, rather than a new server-to-client payload: no networking change for a debug scene. Debug aid, decided alone.
- (n1218h-da-pflyer-tilt) The ship's 20° is a pitch, bow down (as `aTiltedShipsCrewTurnsWithItsHull`'s), not a roll. Debug aid, decided alone.
