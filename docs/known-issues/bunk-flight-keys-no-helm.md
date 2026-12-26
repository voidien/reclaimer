area: Ships and stations (Sable, Aeronautics, the ship layer)
checked: 2026-12-25

In a Bunk (`bunk-lie-down`, 2026-12-25) `CrewControls.refuses` is true, so a flight-setting key answers "No Helm on this vessel to fly it by" instead of nothing. A fix leaves `HelmSeat.inBunk()` out of it. (`bunk-flight-keys-no-helm`, 2026-12-25)
