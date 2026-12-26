area: Ships and stations (Sable, Aeronautics, the ship layer)
checked: 2026-12-25

At a login in a Bunk (`bunk-lie-down`, 2026-12-25), `HelmSeat.inBunk()` reads the block on the client, so until its chunk is there the Bunk counts as a Helm: the pilot HUD and a wrong hint for a moment. Read from the code, not seen. (`bunk-login-counts-as-helm`, 2026-12-25)
