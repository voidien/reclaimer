## The Body Blueprint is a tag
- **Why:** a rule break the repository review found (extensibility rule 3: game logic asks a tag, not a specific item). `BodyActionPayload` and the Body tab (`BodyPanel`) looked for the Body Blueprint by item.
- **Done:** item tag `#void_reclaimer:body_blueprints` (`ModTags.BODY_BLUEPRINTS`, the Body Blueprint by datagen), asked through `Blueprints.isBlueprint`. The payload's server half is public as `BodyActionPayload.applyBlueprint`, as other payloads' `apply` are, so a GameTest can call it. Rows in `docs/design/extension-points.md` and `docs/design/body.md`.
- **Test:** `BodyGameTests.anyItemInTheBlueprintTagHoldsADesign`: the GameTest pack adds Paper to the tag; Save writes a design onto Paper and not onto a Stick.
- **Fault checked:** `Blueprints.isBlueprint` back to the Body Blueprint by item: caught ("Paper is in the tag but held no design").
