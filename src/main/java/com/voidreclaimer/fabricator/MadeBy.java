package com.voidreclaimer.fabricator;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;

/**
 * How an item the Fabricator can't make is made elsewhere, for the tree's "no recipe" line (the owner's Build it of 2026-12-20, Running
 * page row n1220c-idea-planner-recipe-type): the recipe type of a recipe in the game that makes it, as "Item Application (Create)". The
 * survival playthrough of 2026-12-20 searched for a Fabricator row for Andesite Casing that does not exist; the line now names the route.
 * Read from the recipe manager the side has (the server's, or the client's synced copy), so it works without JEI. The choice and the
 * words are pure, for the unit test.
 */
public final class MadeBy {
    /** The crafting type: the Fabricator runs these, so a crafting recipe for an item it lacks is one it can't run, named last. */
    static final ResourceLocation CRAFTING = ResourceLocation.withDefaultNamespace("crafting");

    private MadeBy() {}

    /** The recipe types that make {@code itemId} in {@code level}'s recipes, by id; empty when nothing makes it. */
    public static Set<ResourceLocation> types(Level level, String itemId) {
        Set<ResourceLocation> types = new TreeSet<>();
        for (RecipeHolder<?> holder : level.getRecipeManager().getRecipes()) {
            Recipe<?> recipe = holder.value();
            try {
                if (itemId.equals(TreeRecipes.idOf(recipe.getResultItem(level.registryAccess())))) {
                    ResourceLocation type = BuiltInRegistries.RECIPE_TYPE.getKey(recipe.getType());
                    if (type != null) {
                        types.add(type);
                    }
                }
            } catch (RuntimeException e) {
                // A recipe whose result can't be read here (another mod's special recipe) names no route.
            }
        }
        return types;
    }

    /** The type to name: the first by id that is not crafting, or crafting when it is the only one. */
    static Optional<ResourceLocation> pick(Collection<ResourceLocation> types) {
        List<ResourceLocation> sorted = new ArrayList<>(types);
        sorted.sort(Comparator.<ResourceLocation, Boolean>comparing(CRAFTING::equals).thenComparing(ResourceLocation::toString));
        return sorted.stream().findFirst();
    }

    /** A recipe type's id path in words: "item_application" reads "Item Application". */
    static String words(String path) {
        StringBuilder out = new StringBuilder();
        for (String word : path.split("[_/]+")) {
            if (word.isEmpty()) {
                continue;
            }
            if (!out.isEmpty()) {
                out.append(' ');
            }
            out.append(word.substring(0, 1).toUpperCase(Locale.ROOT)).append(word.substring(1));
        }
        return out.toString();
    }

    /** The mod's name as its mod list gives it, or its namespace when no loaded mod has it. */
    static String modName(String namespace) {
        return net.neoforged.fml.ModList.get().getModContainerById(namespace).map(mod -> mod.getModInfo().getDisplayName()).orElse(namespace);
    }

    /** The route in words, "Item Application (Create)", for {@code itemId} in {@code level}; empty when no recipe makes it. */
    public static Optional<String> route(Level level, String itemId) {
        return pick(types(level, itemId)).map(type -> words(type.getPath()) + " (" + modName(type.getNamespace()) + ")");
    }
}
