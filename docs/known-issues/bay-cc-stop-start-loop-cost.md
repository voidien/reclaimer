area: Ships and stations (Sable, Aeronautics, the ship layer)
status: open
checked: 2026-12-19

A script looping stop() and start() takes the copy afresh at every start (two walks of up to 50,000 blocks and a copy saved) and fires Taken and LetGo each time; CC's budget bounds it, a short cooldown would close it. (`bay-cc-stop-start-loop-cost`, 2026-12-19)
