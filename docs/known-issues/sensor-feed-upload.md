area: Ships and stations (Sable, Aeronautics, the ship layer)
status: open
checked: 2026-12-18
reachable: yes

A ship camera's SENSOR picture that changes every update (a moving ship or camera) still costs about the cameras' 0.5 ms budget an update in the test client (0.49 to 0.53 ms, by how the rate is counted; a still picture is not uploaded and costs 0.28 to 0.32 ms). About 0.2 ms of it is the texture upload, `glTexSubImage2D` from the CPU's memory, even into the texture not drawn from; the test client renders on Mesa's llvmpipe, where such an upload waits on the GL thread, so a real graphics card likely pays far less. A pixel buffer object for the upload would take it off the frame. (sensor-feed-budget, 2026-12-18)
