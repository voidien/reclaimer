package com.voidreclaimer.fabricator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.Test;

/** The Fabricator's "no recipe" line names how an item is made elsewhere (the owner's Build it, n1220c-idea-planner-recipe-type). */
class MadeByTest {
    private static ResourceLocation id(String id) {
        return ResourceLocation.parse(id);
    }

    @Test
    void aRecipeTypeReadsAsWords() {
        assertEquals("Item Application", MadeBy.words("item_application"));
        assertEquals("Sequenced Assembly", MadeBy.words("sequenced_assembly"));
        assertEquals("Smelting", MadeBy.words("smelting"));
    }

    @Test
    void craftingIsNamedOnlyWhenNothingElseMakesIt() {
        assertEquals(Optional.of(id("create:item_application")), MadeBy.pick(List.of(id("minecraft:crafting"), id("create:item_application"))),
                "the Fabricator runs crafting, so a crafting recipe for an item it lacks is one it can't run: the other way first");
        assertEquals(Optional.of(id("create:mixing")), MadeBy.pick(List.of(id("create:pressing"), id("create:mixing"))), "by id, so it is the same each time");
        assertEquals(Optional.of(id("minecraft:crafting")), MadeBy.pick(List.of(id("minecraft:crafting"))));
        assertTrue(MadeBy.pick(List.of()).isEmpty());
    }

    private static TranslatableContents line(boolean listed, Optional<String> route) {
        // An id that can't be parsed is named as typed, so no registry is read.
        TreePlanner.Result why = new TreePlanner.Result.NoPattern("not an id!", 3);
        return (TranslatableContents) Fabricator.cannotText(why, item -> listed, item -> route).getContents();
    }

    @Test
    void theNoRecipeLineNamesTheWayWhenOneIsKnown() {
        TranslatableContents named = line(false, Optional.of("Item Application (Create)"));
        assertEquals(Fabricator.TREE_MADE_BY, named.getKey());
        assertEquals("Item Application (Create)", named.getArgs()[2]);
        assertEquals(Fabricator.TREE_NOT_MADE, line(false, Optional.empty()).getKey(), "nothing makes it: the old line");
        assertEquals(Fabricator.TREE_NO_PATTERN, line(true, Optional.of("Mixing (Create)")).getKey(), "a listed recipe makes it: the star's line");
    }
}
