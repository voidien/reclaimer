## Vanilla's New Recipes toast is hidden (2026-11-23, recipe-toast)

**Asked by:** the owner's Build it on the Running page, 2026-11-22, idea `n1121h-recipe-toast` (its line leaves `docs/approved-ideas.md` here).

**Built:** the game's own "New Recipes Unlocked!" toast no longer shows (`client/screen/RecipeToasts`, on NeoForge's `ToastAddEvent`). The recipes are still unlocked in vanilla's recipe book; only the toast is dropped. The client config's `hud.recipeToasts` ("New Recipes toast", off) shows it again. `docs/design/ui.md` says so beside the toast rules.

**Defaults taken alone (on the Running page, `n1123b-recipe-toast-choices`):**
- Hidden everywhere, not only on the torso swap: any pickup can set it off, and the AI never has a recipe book to look in.
- A client option brings it back, for a pack that adds a crafting table worth the toast.
- The recipes are still unlocked on the server: nothing a pack or another mod reads has changed.
- Vanilla's other toasts (advancements, the tutorial's) are left alone.

**Tests:** `RecipeToastsTest` (the recipe toast is dropped unless the option shows it; no other toast is).

**Not seen in a client:** the toast's absence on the Drone to Mech swap; looked for in the day's playtest (see its note).

Seen to fail: two faults, two caught (the option to show it ignored; every toast dropped).
