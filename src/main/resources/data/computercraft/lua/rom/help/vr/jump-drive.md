# Jump Drive

A ship block that charges with Forge Energy for a jump (jump drive PR 3), and starts its vessel's jump (PR 4b). It takes power from any side and gives none back. The drives aboard one vessel pool their charge; a drive on no vessel is a pool of one. A computer jumps to the places the drive's owner knows (the player who placed it, while they are online: their marks, which are their waypoints, then the places they have been near): a drive placed by a machine, or one whose owner is away, knows none.

- `getEnergy()`, `getEnergyCapacity()`: Forge Energy this drive holds, and the most it holds
- `getChargeRate()`: the most it takes in a tick
- `getVesselEnergy()`, `getVesselCapacity()`: what the drives aboard its vessel hold together, and the most they hold
- `getDrives()`: how many drives are aboard its vessel, this one included
- `getPlaces()`: the owner's places, marks first: a list of tables with `name`, `kind` (`"mark"`, or a known place's kind such as `"void_reclaimer:relay"` or `"void_reclaimer:station"`), `dimension`, `x`, `y`, `z`, and aboard a vessel `distance`, `cost` (FE, for the mass of the vessel and every hull joined to it) and `reason`, missing when a jump there could start now
- `canJump(name [, options])`: `true`, or `false` and why a jump to the owner's place `name` (a mark first, then a known place, ignoring case) could not start now: `not_deep_space`, `no_vessel`, `unknown_place`, `no_drive`, `spooling` (so is a hull joined to it), `resting` (its last spool was cancelled less than a spool's length ago), `catching_up` (the vessel woke behind and its orbit catch-up has not moved it yet: a few seconds at most), `other_dimension`, `too_far` (past the range at the Dyson tier reached), `holding` (a Mag Clamp locked, a tug holding or a Docking Clamp keeping a rock aboard, or a clamp or tug of another vessel holding this one; the same of any hull joined to it), `tied` (a swivel bearing, rope, spring or docking connector aboard, or aboard a hull joined to it, ends on a block of the world or on a hull not loaded, and `options.force` is not true), `too_long` (the vessel, with what is joined to it, reaches past about 104 blocks from its middle), `in_pull`, `target_in_pull` (a black hole's pull), `not_charged`, `station` (a station would go along, or is the vessel itself, and `options.station` is not true). `options` as `jump` reads them
- `jump(name [, options])`: starts the vessel spooling for a jump there: `true`, or `false` and why, as `canJump` says, or `cancelled` when an addon refused it. The jump comes once the spool is done (config `jump.spoolTicks`, 10 s) and the far end shows a clear spot. `options` is a table: `station = true` lets it take a station along, `force = true` lets it break the joints that tie the vessel to blocks of the world, as it jumps (their items drop; one tied to a hull not loaded is refused still). Without them such a jump is refused, `station` or `tied`: a computer never moves a station or breaks a joint unasked
- `cancel()`: stops the vessel's spool; nothing was paid. Whether it had one
- `getSpool()`: the vessel's spool, `place` and `ticksLeft` (0 once it waits only for the far end), or nothing
- `listen()`, `stopListening()`: starts and ends this computer's events from the drive (see "Events" at the top)

Events, after `listen()`:

- `vr_jump_spooling`: the place's name, the seconds to the jump, its cost in FE; the vessel started spooling, by a computer or a pilot
- `vr_jump_stopped`: the place's name, why: `cancelled`, `no_vessel`, `not_charged` (the charge drained), `in_pull`, `holding`, `no_clear_spot`, `far_end_not_loaded` or another reason of `canJump`; the spool ended with no jump; nothing was paid
- `vr_jumped`: the place's name, the blocks it went, the FE it paid; the vessel jumped

```lua
-- Jumps to a mark once the drives hold enough, then says how it went.
local drive = peripheral.find("void_reclaimer:jump_drive")
drive.listen()
while true do
  local ok, why = drive.canJump("Home")
  if ok then break end
  print("Waiting: " .. why)
  sleep(5)
end
drive.jump("Home")
local event, _, place, a, b = os.pullEvent()
while event ~= "vr_jumped" and event ~= "vr_jump_stopped" do
  event, _, place, a, b = os.pullEvent()
end
print(event == "vr_jumped" and ("Jumped " .. math.floor(a) .. " blocks to " .. place) or ("Stopped: " .. a))
```
