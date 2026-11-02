## Artifacts in recipes and Blueprints: two faults from the T14's review
- The Replicator took an artifact as an ingredient, even with a plain part further along the pack. It now never spends one, and only `titan_neck` and `titan_bridge` were exposed so far.
- A Blueprint said it had an artifact in the pack and then reported it missing, because it counted by item and looked by exact match. Used sections had the same split. It now looks by item: a plain part first, then a used one, then an artifact.
