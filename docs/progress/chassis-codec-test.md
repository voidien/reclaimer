## Tests: the chassis codec refuses a basic body that does not fit (idea i123, 2026-11-12)

The owner's yes to idea i123. `Chassis.CODEC` refuses a `basic_body` with a section for a socket the chassis lacks, and one with nothing
in its core socket, but nothing tested either check: reading the item stacks needs the game's registries, so it has to be a GameTest.

`BodyGameTests.aChassisRefusesABasicBodyThatDoesNotFitIt` (main suite) writes the Mech's chassis to JSON, reads it back unchanged,
then reads it with an extra section and with the core socket's section removed, and checks each error names its cause.

Test only: no game code changes. Fault checks, both caught: each of the two checks switched off ("... gave: no error").
