## The Charging Pad's Ponder scene shows a Helper Drone (2026-11-12, i077)
- `MachineScenes.drone(scene, at)` is the one shared way for a scene to show a Helper Drone (the idea's "one shared helper"): it makes a `HelperDrone` in the scene's fake level with `scene.world().createEntity`, placed with `moveTo` so its old position is its place too and it does not fly in from the origin. A drone's own `tick` returns at once off a `ServerLevel`, so none of its logic runs there: what a scene shows of it is where it hovers and its idle animation (GeckoLib).
- The Charging Pad scene has one hovering just over the pad from its first caption on, and that caption now points at the drone.
- Docs: "Ponder scenes" in `docs/design/machines-and-materials.md` says how to show a drone, and the (i077) line of `docs/approved-ideas.md` is gone.
- Seen in a game (the headless client, `quick.sh ponder void_reclaimer:charging_pad`, a shot every 3 seconds): the drone from the first caption to the last, the three captions as before, and nothing in the log from it.

## Decisions pending (for the owner)
- **The drone only hovers.** Default taken: it stands over the pad for the whole scene. A drone that flies in, docks and shows a charge would say more about the pad, and needs the scene to drive its position (`modifyEntity`) and a charging mark; the helper is where that would go.

## Known issues
- The change is client-only and visual: no test runs it, and it was not fault-run. The contact sheet is stills three seconds apart, so the idle animation is not seen moving.
- Only the Charging Pad's scene has a drone. The idea named the Station Core's scene and the drones' own scene as well: the station scene says nothing about drones, and the drones' own scene does not exist.

## Ideas for the owner
- **A Ponder scene of the drones' own** (what a Helper Drone does: ferry, collect, mine, and how a Relay, a pad and a Station Core keep it going), using the shared helper.
