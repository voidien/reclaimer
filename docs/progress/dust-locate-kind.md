## `dust locate <kind>` finds the nearest cloud of one dust kind (2026-11-24, `dust-locate-kind`)
The owner's "Build it" on the idea `n1123q-dust-locate-kind` (the Running page, 2026-11-24), relayed by the Omen and read in the page's answers.
- Closes: n1123q-dust-locate-kind
  - Closed idea, word for word: (n1123q-dust-locate-kind) **A debug command for the nearest cloud of one kind.** `dust locate` names the nearest cloud of any kind. `dust locate <kind>` would have told this replay how far Metallic and Ice really were in its seed, and would let a test or a note measure a start's worst case over many seeds.
- `ModCommands`: `dust locate`, `dust locate <range>` as before; now also `dust locate <kind>` and `dust locate <kind> <range>` (operators only, like every `dust` command). The kinds are the registry's (`DustKinds.all`, with tab completion), a bare name is ours as `dust set` reads it, a name no kind has is refused with `dust.unknown_kind`, and a kind with no cloud in range says so by name (`dust.locate.none_kind`, one lang key). It asks `DustField.sight` for the nearest cloud whose kind is the one wanted, the predicate overload the sensor pulse already uses. A number goes to the range, a name to the kind: Brigadier tries the number first.
- `dustKind` is the one reading of a typed kind, now shared by `dust set`.
- `DustLocateGameTests` (two GameTests, no block touched): every registered kind's answer is the field's own nearest cloud of that kind, and at least one differs from the nearest of any kind; a bare name, a range after the kind and a range short of the cloud answer as the field does; a name no kind has answers 0.
- `docs/debug-commands.md` lists the new forms.

Seen to fail: three faults were caught by `DustLocateGameTests` (`tools/fault.py`): the kind ignored (the predicate dropped: Metallic said 713, the nearest Metallic cloud is 1,865 away); a bare name no longer read as ours (`metallic` said 0, the full name 1,865); the range after a kind ignored (a range of 932 said 1,865). A name no kind has answers 0 whether it is refused or searched for, so the refusal's own message is not pinned by a test (output is read by no test).

Not seen in a client: a console command; no client look.
