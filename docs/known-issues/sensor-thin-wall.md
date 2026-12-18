area: Ships and stations (Sable, Aeronautics, the ship layer)
status: open
checked: 2026-12-17
reachable: yes

A ship camera's SENSOR picture (`client/render/camera/SensorPicture`, `cam-stylized`) samples the world every fourth block on a grid fixed in the world, so a one-block-thick world wall whose coordinate is off that grid does not show at all (the look's stone wall at z 19970 did not); rock and asteroids are thick enough, and a vessel's own blocks are sampled every second block. A finer sample costs more than the benchmark's 0.5 ms an update; a wall check along each sampled column would not (cam-stylized, 2026-12-17)
