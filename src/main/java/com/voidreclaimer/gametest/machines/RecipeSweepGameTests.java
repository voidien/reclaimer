package com.voidreclaimer.gametest.machines;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModRecipeTypes;
import com.voidreclaimer.replicator.Milestones;
import com.voidreclaimer.replicator.ReplicatorRecipe;
import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.RegistryAccess;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Every Replicator recipe works, not just the ones that make a body part. Each is made the way a survival player makes it: unlock
 * it, pay the dust and items, finish the job, take what comes out. This says nothing about whether a player can reach a recipe:
 * the test hands over what it costs.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RecipeSweepGameTests {
    private RecipeSweepGameTests() {}

    /** What a recipe should have put in the inventory and hasn't, or null. */
    private static String missing(ServerPlayer player, ReplicatorRecipe recipe) {
        Set<Item> kinds = new LinkedHashSet<>();
        recipe.results().forEach(result -> kinds.add(result.getItem()));
        for (Item item : kinds) {
            int held = player.getInventory().countItem(item);
            if (held != recipe.count(item)) {
                return "delivered " + held + " of " + recipe.count(item) + " " + item;
            }
        }
        return null;
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void everyReplicatorRecipeDelivers(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 194_000.5, 80, 0.5);
        try {
            List<RecipeHolder<ReplicatorRecipe>> recipes = player.server.getRecipeManager().getAllRecipesFor(ModRecipeTypes.REPLICATOR.get()).stream()
                    .sorted(Comparator.comparing(holder -> holder.id().toString()))
                    .toList();
            helper.assertTrue(recipes.size() >= 190, "only " + recipes.size() + " recipes loaded");
            List<String> problems = new ArrayList<>();
            for (RecipeHolder<ReplicatorRecipe> holder : recipes) {
                String error = ObtainabilityGameTests.craft(player, holder);
                if (error == null) {
                    error = missing(player, holder.value());
                }
                if (error != null) {
                    problems.add(holder.id().getPath() + ": " + error);
                }
            }
            helper.assertTrue(problems.isEmpty(), problems.size() + " of " + recipes.size() + " recipes failed:\n" + String.join("\n", problems));
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /**
     * Every recipe file reads, names a milestone and a tab that exist, and costs what a body can hold. This covers the files the
     * sweep above can't reach: a setting of {@code link.shellPrices} keeps only its own shells loaded.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void everyReplicatorRecipeFileIsValid(GameTestHelper helper) throws IOException, URISyntaxException {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 195_000.5, 80, 0.5);
        try {
            float capacity = ObtainabilityGameTests.biggestCapacity(player);
            RegistryAccess access = player.registryAccess();
            RegistryOps<com.google.gson.JsonElement> ops = RegistryOps.create(JsonOps.INSTANCE, access);
            Path root = Path.of(VoidReclaimer.class.getResource("/data/" + VoidReclaimer.MOD_ID + "/recipe").toURI()).resolve("replicator");
            List<String> problems = new ArrayList<>();
            int checked = 0;
            try (var files = Files.walk(root)) {
                for (Path file : files.filter(f -> f.toString().endsWith(".json")).toList()) {
                    checked++;
                    String name = root.relativize(file).toString();
                    var parsed = ReplicatorRecipe.CODEC.codec().parse(ops, JsonParser.parseString(Files.readString(file)));
                    if (parsed.error().isPresent()) {
                        problems.add(name + ": " + parsed.error().get().message());
                        continue;
                    }
                    ReplicatorRecipe recipe = parsed.getOrThrow();
                    if (recipe.results().stream().anyMatch(ItemStack::isEmpty)) {
                        problems.add(name + ": makes nothing");
                    }
                    if (Milestones.get(access, recipe.milestone()) == null) {
                        problems.add(name + ": no milestone " + recipe.milestone().location());
                    }
                    if (!access.registryOrThrow(VoidReclaimerRegistries.REPLICATOR_CATEGORY).containsKey(recipe.category())) {
                        problems.add(name + ": no tab " + recipe.category().location());
                    }
                    recipe.cost().amounts().forEach((kind, amount) -> {
                        if (amount > capacity) {
                            problems.add(name + ": costs " + amount + " " + kind.getPath() + " and the biggest body holds " + capacity);
                        }
                    });
                }
            }
            helper.assertTrue(checked >= 200, "only " + checked + " recipe files found");
            helper.assertTrue(problems.isEmpty(), String.join("\n", problems));
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }
}
