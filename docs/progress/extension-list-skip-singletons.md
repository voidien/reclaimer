## Tests: the extension list skips singleton enums (2026-12-06, extension-list-skip-singletons)
- The owner's Build-it `n1205f-idea-extension-list-skip-singletons`: `ExtensionPointsListedTest.everyEnumIsAFixedSet` skips an enum whose one constant is `INSTANCE` (the usual Java singleton, such as a Jade provider), so a new one needs no line under "Fixed sets"; a Jade provider enum had cost names-jade a whole ship run. An enum with `INSTANCE` and any other constant is still checked.
- The test also checks the skip finds the Jade providers `MachineLines` and `WearLine`, so a skip that stops matching fails. Fault: the singleton pattern broken, caught (1 of 1).
- `extension-points.md`: the Jade providers' line says the test skips them.
- Decisions pending: None.
