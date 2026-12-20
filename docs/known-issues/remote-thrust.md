area: World, flight and dust
checked: 2026-12-20

Another player's exhaust trail (`client/render/body/RemoteExhaust`) comes from the middle of its body, not its thruster mounts (those are probed only for the local player's own model), and its direction uses that player's look without its roll (`FLIGHT_ROLL` is the owner's client's alone), so a rolled player's strafe or up trail points along its unrolled axes. Cosmetic (`remote-thrust`, 2026-12-20). (`remote-thrust`, 2026-12-20)
