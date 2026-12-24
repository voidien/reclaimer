area: Ships and stations (Sable, Aeronautics, the ship layer)

When a Docking Clamp on another vessel is broken while it holds a ship, the ship is let go one tick later (`DockingClampBlockEntity.releaseAsItGoes`). A Helm or Registry Plate of the held ship that takes its once-a-second look in that very tick finds no clamp, takes the host's number, and the ship then gets a new number and an empty log. About one break in twenty. Fix: have the look skip a ship a clamp is letting go. (review of `hull-lettering`, 2026-12-24)
