## Relics: wrecks in deep space
- One wreck in every 2,000-block square, worked out from the world seed alone (`relic/RelicField`), so nothing is saved and a chunk needs to ask only about its own region. They lie within 160 blocks of spawn's height and never within 400 blocks of spawn.
- Designs are a datapack registry, `void_reclaimer:relic`, and two shapes ship with it: a hollow ship with a deck, bulkheads, seats, engines and fins, and an AI's shell with arms ending in sensor dishes. A design's palette says what each part is made of, so a small wreck has no core by leaving it out, and the two "unclear" designs put an AI's parts on a ship's frame and the reverse.
- Random damage tears holes through a wreck and scatters the rest, and never touches lockers or a core. At the built-in 35%, about 55% of a ship is left.
- Wrecks are written after the rock, so one can lie inside an asteroid.
- Debug: `/void_reclaimer relic near` and `relic build <design>`.
- **Seen in a client:** a transport, an ark and an overseer, built by command. A wreck in a generated chunk is tested headless, and not yet flown to.
- **Decided alone:** the ten designs and their sizes, medium from 2,500 blocks out, large from 6,000, huge from 12,000, and two "unclear" designs. The lockers hold only scrap and metal for now.
