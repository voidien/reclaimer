## UI 4.2e: the Codex's Controls lists every key (2026-11-07)
- Plan step 4.2, the owner's answer of 2026-11-07 on the decisions page ("Controls: Movement first, in our words": "Keep as built" and "List every key, even for pages not open yet").
- Controls keeps Movement first and each open page's keys under its title, then adds "Other keys": the keys of the pages not open yet, in page order, and then our own key mappings (the `key.categories.void_reclaimer` category) that no page lists. Each shows once, and a key an open page already shows isn't repeated (`CodexView.otherKeys`).
- **Tests:** `CodexViewTest.otherKeysListsEveryKeyNoOpenPageShowsOnceEach`.
- **In-game checklist:** with few milestones (`milestone revoke` or a new world), open the Codex's Controls: Movement, the open pages' keys, then "Other keys" with the rest, such as the Signal Map's key. Grant every milestone: "Other keys" shrinks to the keys no page lists, or goes.

## Decisions pending (for the owner)
- **The keys of pages not open yet sit under one "Other keys" heading** (made without the owner), not under their pages' titles: Systems doesn't list those pages, so their titles stay unread too. Our keys that no page lists go under the same heading.
