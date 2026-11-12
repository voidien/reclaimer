## List rows have names in the GUI debug list (i002)

- **What changed.** `quick.sh gui` and F6's `debug/gui.txt` listed a list row as a bare box, since a row draws itself and
  carries no message. A widget with no message is now listed by the title it gives the narrator, cut to 60 characters
  (`GuiLayout.name`, pure; `client/debug/GuiDebug.narrated` asks the widget). Every row on every screen gets it, rows
  written later too, with no change to any widget.
- **Not done as the idea worded it:** the rows' own messages stay empty. Each row already gives the narrator its own
  title (`RecipeRows`), so narration gained nothing from a message, and a row's content changes as the list scrolls.
- **Tests:** `GuiLayoutTest` (a button keeps its words, a row goes by its narration, a long one is cut). Seen in the
  headless client: the Replicator's rows read "Body Blueprint, 2 Metallic, 3 Silicate, 10 seconds. Desig..." and so on.
