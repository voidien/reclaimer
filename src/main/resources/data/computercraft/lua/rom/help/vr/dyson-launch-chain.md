# Dyson launch chain

The Launch Complex fires on its own once wound up; a program can assemble or set it down but cannot make it launch, as a player cannot either.

- Launch Controller: `isAssembled()`; whether the ring is complete and the pad filled
- : `assemble()`; assembles the complex: `assembled`, `already_assembled`, `ring_incomplete`, `blocked` or `failed`
- : `disassemble()`; sets it down: `disassembled`, `not_assembled` or `failed`
- : `getProgress()`; wind-up of the next launch, 0 to 1
- : `getLaunches()`; payloads this complex has fired
- : `getSpeed()`; shaft speed in RPM
- : `hasPayload()`; whether a payload is loaded
- : `getItems()`; its two payload slots: `{ [slot] = { name, count } }`
- : `getSphere()`; the Dyson Sphere (below)
- : `listen()`, `stopListening()`; starts and ends this computer's events from it (see "Events" at the top)
- Kinetic Drive Base (old, inert): `isAssembled()`; whether the Payload Chamber and Barrel Nozzle sit on top of it
- : `getProgress()`; wind-up of the next launch, 0 to 1
- : `getLaunches()`; payloads this driver has fired
- : `getSpeed()`; shaft speed in RPM
- : `hasPayload()`; whether the chamber above holds a payload
- : `getSphere()`; the Dyson Sphere (below)
- Payload Chamber: `getItems()`; its slots: `{ [slot] = { name, count } }`
- Sub-Light Quantum Receiver: `getSpeed()`; the speed it turns the network at (RPM), 0 before any truss is launched
- : `getStressCapacity()`; the stress capacity it adds, in SU
- : `getSphere()`; the Dyson Sphere (below)

The Launch Controller's events, after `listen()`:

- `vr_launch`: the payload as `{name, count}`; how many satellites and how many trusses it counted for (both 0 when something stopped the launch from counting, the payload still used up, and both 0 too for a Cargo Relay, which never counts in the swarm: a script tells the two apart only by the payload's name for now); the mass driver fires a payload

`getSphere()` returns `{ satellites, trusses, shellTotal, tier, shellProgress, sunlight, satellitesLaunched, satellitesWorn }`: the
live satellites, the trusses launched, the sky tier
(0 to 4; it never falls as satellites wear), how much of the shell is built (0 to 1), how much of the star's light still reaches deep
space (1 to 0), every satellite ever launched, and those that wore out (the config `dyson.satelliteLifeTicks` after their launch).

```lua
local driver = peripheral.find("void_reclaimer:kinetic_drive_base")
local s = driver.getSphere()
print(("tier %d, shell %.0f%%"):format(s.tier, s.shellProgress * 100))
```
