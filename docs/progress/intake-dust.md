## 2026-12-25: an Intake scoops dust (`intake-dust`)
The owner's answer of 2026-12-25: an Intake gathers a little dust into a tank it touches while a ship flies through a dust cloud, at a low rate.
- Flown mouth first through a cloud it puts 0.02 dust a block, at full density, into a tank beside it (`dust.intakeScoop`; a body gathers 0.1). The block it lies on is asked first, then the other sides but the mouth's. A Dust Tank takes it as dust, any fluid tank as the dust fluid.
- It looks once a second. Sideways and backwards count for nothing, and so does a jump. A solid block before the mouth covers it.
- It holds nothing and saves nothing. The dust counts toward no milestone, as none taken from a tank does.
- Goggles and Jade say the kind and the rate, or what it lacks. Peripheral `intake`: `getStatus`, `getRate`, `getKind`, `hasTank`. No screen, so no far screen.
- Tests: `IntakeScoopTest`, `IntakeGameTests`, `CCPeripheralGameTests.theIntakeIsAPeripheral`.
- Not seen in a client: an Intake at work; its lines are in the GameTest `anIntakeSaysWhatItLacks`.

## Decisions pending (for the owner)
- (n1225q-intake-rate) **Is the Intake's rate right?** 0.02 dust a block, a fifth of a body's, so 0.2 a second at 10 blocks a second in the thickest dust (taken) / half that / as much as a body. Each Intake on a ship scoops on its own.
- (n1225q-intake-covered) **Must an Intake's mouth be open?** Yes, a solid block before it stops it (taken) / no.
- (n1225q-intake-comet) **Does an Intake scoop Comet Dust from a comet's tail?** No, clouds only (taken) / yes.
