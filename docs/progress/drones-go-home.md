## Low drones fly off to charge: done
- Below 20% a Helper Drone leaves its job for the nearest Station Core or Charging Pad with power within 128 blocks, stops inside its reach and goes back at 90%. The job keeps its phase and cargo and takes up where it left off.
- It isn't a new phase in each job, as the plan had it: a trip sits on top of the job, so `Ferry`, `Mining` and `Collecting` don't change, and nothing new is saved. A drone that loads low just sets off again.
- If the pad runs dry, unloads or is broken, the drone goes back to work. With nowhere to charge it works on as before, slowing down.
- **Tests:** `aLowDroneGoesToAPadAndBackToItsJob`, `aLowDroneWithNowhereToGoKeepsWorking`, `aLowDroneStopsAtAStationCore`, `HomeTripTest`, five faults caught.
- **Not seen in a client:** the tests fly a real drone on a real server, but nobody has watched one.
