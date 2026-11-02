## The Cargo Railgun fires
- A redstone signal or a computer fires all a railgun holds, for 20,000 FE with a minute's wait, at 100 blocks a second. A Catcher with 10,000 FE and room takes the lot.
- With no Catcher, no power or too little room, the crate comes down whole over the Catcher as a Cargo Crate, and whoever linked the railgun is told where.
- Taking an end away now leaves what it held in a crate, not on the floor.
- `debug railguns` and `debug railguns hurry` are new, and so are `RailgunFiredEvent` and `RailgunArrivedEvent`.
- **Decided alone:** all the numbers; a crash loses nothing, which T14 flagged for the owner.
- **Known gaps:** a crash after a catch can double a crate until the next save, which is safer than losing one. A Catcher on a ship is found where the card read it, so a ship that has moved far is not found.
