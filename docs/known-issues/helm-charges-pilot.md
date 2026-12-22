area: Ships and stations (Sable, Aeronautics, the ship layer)
status: open
checked: 2026-12-22
reachable: yes

The Helm's goggles say "No power to charge a pilot" whenever its buffer is empty (`HelmBlockEntity.goggles`), also where the config makes that untrue: with `ship.helmChargeFePerEnergy` at 0 an empty Helm charges its pilot for free, and with `ship.helmCharge` at 0 no Helm charges anyone. Neither is a default. The fix: show it only while both are above 0. (`helm-charges-pilot`, 2026-12-22)
