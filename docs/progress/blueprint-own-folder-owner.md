## Blueprints: another player's blueprint is asked of the server even when the client has a file of that name (2026-11-30)
- **What changed:** Create's client shows a deployed schematic from its own `schematics/` folder, and the blueprint hologram (`client/render/BlueprintHolograms.load`) let it do so whenever a file of the blueprint's name was there, whoever made the blueprint, so a LAN guest holding the host's "tower.nbt" saw their own "tower.nbt" instead. Now only the player's own blueprint (its `create:schematic_owner` is the player's name) is left to Create's folder; another player's blueprint of the same name is asked of the server, which sends its owner's file, as for one the folder lacks. A name the folder would refuse is still never asked for. The known issue L112 is narrowed to its other half (a blueprint over 1,000,000 bytes is not sent); `docs/design/ships-and-stations.md` ("Showing it") says so.
- **Tests:** unit `BlueprintOwnFolderTest` (4): the own blueprint whose file is there is read from the folder; another player's of the same name is asked for; a file not there is asked for whoever made it; a name outside the folder is never asked for.
- **Fault checks (`tools/fault.py`):** FAULTS_RESULT
- Not seen in a client: no text or drawing changed, and the case needs two players (a LAN guest).

## Decisions pending (for the owner)
- None.
