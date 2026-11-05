# Showcase: Earth

The exhibits of this wing ([README](README.md)). `ExhibitsListedTest` fails if an exhibit has no row here.

| Slot | Id | Span | Shows | Supplies |
|---|---|---|---|---|
| 0 | `earth_gate` | 1 | An Atmospheric Portal frame in deep space (12 by 6 inside), built and left unlit; its build makes sure Earth has its return gate and points the way back here | 2 Portal Igniters |
| 1 | `earth_return_gate` | - | On Earth, a label beside the return gate (the game's own, built by `PortalTravel.ensureGate`), on a strip of levelled ground south of it; nothing is built over the gate | none |
| 2 | `earth_spire` | - | On Earth, a Terraforming Spire with its Scaffold tower assembled by `SpireAssembly`, in the middle of sector 9 (or the first ruined sector once 9 is healed: a rebuild moves it and says so); its creative motor stopped, nothing loaded | the cost of one pulse: a catalyst core, Purified Water and Bio-Nutrient Slurry buckets, goggles |
| 3 | `earth_village` | - | On Earth, sector 10 healed chunk by chunk as a Spire heals it, a Data Monolith raised in its middle, powered once while its villagers build their houses (as many as trust allows) and come to them, then left dark; the sky moves to "healing" with it. Climate Shield pylons can't be shown: they need all 16 sectors healed | creative energy block, Planetary Grid |
| 4 | `earth_airship` | - | On Earth, in sector 10 north of the village: an airship of our kit (Airship Envelope balloon over an Aeronautics Hot Air Burner, Gondola Hull deck, two Airship Propellers and a Bio Engine on stopped creative motors, a Helm), assembled by Sable and resting on a slag cradle; the burner's lever off, the engine dry | 4 Bio-Nutrient Slurry buckets, a fluid tank, pump, pipes and creative motor to fuel the engine |

Earth's exhibits stand at their own spots on the planet, not in the grid. The showcase clears an exhibit's whole room, ground and all, so each puts the planet's own ground back first (`EarthGround`: stone under three layers of slag, healed where its sector is), levelled under a tower or a label. Views stand on the ground: Earth has gravity and fall damage. Their GameTests are `ShowcaseEarthGameTests`, in a batch of their own, as they change what is one value for the planet (the sector map, the portal links) and put it back.
