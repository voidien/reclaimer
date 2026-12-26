# Bunk

Type `void_reclaimer:bunk`, the same of either half of a bed. Read-only: a computer puts nobody to bed and gets nobody up.

- `getOccupant()`: the name of whoever lies in it, or nil
- `isCharging()`: whether it charged that body at its last look, about a second ago: only aboard a vessel, with power, at the Helm's rate (config `ship.helmCharge`)
