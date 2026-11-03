## The Cargo Railgun fires
- A redstone signal or a computer fires all a railgun holds, for 20,000 FE with a minute's wait, at 100 blocks a second. A Catcher with 10,000 FE and room takes the lot.
- With no Catcher, no power or too little room, the crate comes down whole over the Catcher as a Cargo Crate, and whoever linked the railgun is told where.
- Taking an end away now leaves what it held in a crate, not on the floor.
- `debug railguns` and `debug railguns hurry` are new, and so are `RailgunFiredEvent` and `RailgunArrivedEvent`.
- **Decided alone:** all the numbers; a crash loses nothing, which T14 flagged for the owner.
- **The review's findings, fixed here:** breaking an end now goes through a flight, a flight stays until it is safe, a Catcher remembers what it caught, a refused crate waits in its flight, an arrival waits for its chunk's entities, a creative body with a full pack no longer eats a crate, and a gun placed on a signal waits for the next one.
- **Known gaps:** a crash before a fired gun's chunk saves gives the gun back full with its flight still going, which doubles the crate. A crate that came down and was emptied by hand can come again if a crash follows inside about five minutes. A Catcher on a ship is found where the card read it, so a ship that has moved far is not found. `/kill` removes a crate.
