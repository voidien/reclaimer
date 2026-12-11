## Docs: the Orbital Computer's plan, from the owner's answers (2026-12-11, orbit-computer-plan)

- The owner answered all 11 rows of the Orbit Instrument Calls page (`n1211b-orb-*`, https://claude.ai/artifact/9FFUtquUhv75e8ZiHDTmGv) on 2026-12-11, 6 as recommended and 5 changed: an upgrade of the Gravimeter itself named the Orbital Computer, all five readouts, round black holes and giant rocks, and it reads the ship you ride or your body. The plan, the readings taken and eight PRs: `docs/design/plans.md`, "Black holes and the Matter Extractor", "The Orbital Computer". Nothing is built: it waits for a go.
- The owner's note on giant rocks is answered in the plan: big rocks already pull a body, and a ship with a lit Artificial Mass, so both can circle one today.
- Not seen in a client: docs only.
- Known issues: none new.
- Ref: `orbit-computer-plan`.

## Ideas for the owner
- (n1211b-idea-rock-wells) **Gravity wells for orbits round rocks.** The owner's note on the Orbit Instrument page: "Can we eventually have big enough asteroid, or create a gravity well on an asteroid to make it orbit?" A body can circle a big rock today (natural gravity, 0.2 g out to 1.5 times its size), and a ship only with a lit Artificial Mass aboard; a point-mode Gravity Generator pulls out to 64 blocks. A stronger well (a block that gives a rock an inverse-square pull, so orbits are ellipses as round a black hole) would make rock orbits a thing to fly. (section: blackholes)

## Decisions pending (for the owner)
- n1211b-orbq-form: "no new item" is read as the Gravimeter showing the readout itself, nothing saved; the other reading is an upgrade saved on a Gravimeter.
- n1211b-orbq-whom: "the ship you ride, else your body" with "ships only, at the Helm" is read as the first, the Helm's seat being one way to ride.
- n1211b-orbq-energy: the draw while it shows is a new config number, `blackHoles.orbitalComputerEnergy`, 0.2 a second.
- n1211b-orbq-ship-burn: a ship's burn hint gives the speed to add and the mark, no burn time (its thrust is not modelled).
