## 2026-12-24: a showcase carrier built of the hull pieces (`showcase-carrier`)
A new exhibit in the ships row (`ship_carrier`, slot 9): a flyable carrier with a hangar in the bow, a crew room and a bridge for two, and a
shuttle of the pad's size waiting in front of the shut door. It is the first place where the hull pieces, the Hangar Cradles, the Crew Station
and the ship lights stand together on one vessel. `showcase build ship_carrier`, then `showcase tour ship_carrier`.

- **How it is built:** `debug/showcase/ships/CarrierLayout` holds the blocks, `CarrierExhibit` the plan and the check. The hull goes down a tick
  before what hangs on it. The builder places blocks without looking beside them, so one step then joins the cradles, name plates and engine
  housings and sizes the door.
- **Power:** the hull's edges are one net of Wired Hull Plate, so one Creative Energy block in the crew room feeds everything.
- **Tests:** `showcase_ship_carrier` (Aeronautics suite) builds it twice: every block of the carrier and the shuttle in its place and none besides (`ShipRigs.builtOf`), one pad of 25 cradles, a door that knows its height,
  every power user on the wired net, nothing charged. Seen to fail: FAULTS PENDING.
Client look: PENDING
- Decided alone (a debug aid): the exhibit itself, its look and its slot.
- The green full CI of 733a3baf7 is recorded here too.
