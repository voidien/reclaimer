## Helm speed cap: a taper and a held key
- A key's push now fades out over the last few blocks a second under the cap, so a ship eases up to it rather than hitting it, and `aHeldKeyStopsAtTheSpeedCap` holds the throttle down against it. The cap tests restore the config after their batch, so one that fails can't leave every later ship in the run capped at 1.
