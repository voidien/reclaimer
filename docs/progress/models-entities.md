## 2026-12-22: Models for the Helm, the Spire, the drone, the crate and the rocks (`models-entities`)
- The Helm's chair is a new model on the same 13 bones, so its animations play as before. A model kit spec can now say `home: "block"`, for a block entity whose files live under `geo/block`.
- The Terraforming Spire's tower has its real model. Its collars turn at rest, its crown opens while it charges and beats through a pulse; it stood still before. A client already knew both from the goggles' readings, so nothing new is sent, and the look follows within about half a second.
- The Helper Drone has a model of its own in place of the Mining Probe's at half size: four fans, a claw and a tank. The crate in its claw shows while it has a load and the claw opens on its way to one; the tank shows while it collects dust. A client reads the load from the drone's phase, so a load of fluid shows as the crate too, and a miner that delivered and has no rock left keeps its crate while it waits. The Drone body and the Holo Projector still use the Mining Probe.
- A cargo crate out in the world is a crate, no longer a small Railgun Catcher. It tumbles while it moves and rights itself once it has stopped.
- A debris storm's rocks are two stones, a stubby and a long one, in place of a cobblestone item. They tumble, and show at full brightness wherever they fly, as the item did: a rock must be seen coming. Which stone and how it turns come from the entity id; each is drawn from a mesh worked out once (`client/render/StillMesh`), with no GeckoLib entity per rock.
- Each comes with its spec (`tools/art/models/specs/entity/`), made with the model kit; the owner's answer of 2026-12-22 was "All the good ones in". One commit each, so any can be taken out again.
- Tests: `RenderBoxFitTest` now measures turned bones and every animation, and the Spire's box covers its opened crown; `FerryTest` and `MiningTest` follow every way through a job's phases and compare the load a client works out with the real one; `DebrisRockLookTest` compares the rocks' meshes with their models, and checks their faces' light, that they are bright in the dark, that both stones fly and that each turns. Each was seen to fail. `GeoModelLoadTest` loads each model, `test_models.js` compares each with its spec.
- Not seen in a client: looked at together on one run before the merge (row n1221q-q-models-in).
- Known issues: none.

## Decisions pending (for the owner)
- (n1221q-q-models-in) These models went in as graded ready; tick any that should come out or change.
