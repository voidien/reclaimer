package com.voidreclaimer.gametest.world;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.asteroid.IceCaches;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.registry.ModMaterials;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** What a cache's locker holds when opened, rolled straight from its loot table with fixed seeds, so a run never differs from the last. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CacheLootGameTests {
    private CacheLootGameTests() {}

    private static final int ROLLS = 400;

    /**
     * An ice cave's cache (cave-cache-loot, row n1209c-cache-loot): every opening gives a medium wreck's stores, and about one in four
     * also gives Void Alloy or a schematic, each of the two seen.
     */
    @GameTest(template = "empty")
    public static void anIceCacheSometimesHoldsVoidAlloyOrASchematic(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int rare = 0;
        boolean alloy = false;
        boolean schematic = false;
        for (int seed = 0; seed < ROLLS; seed++) {
            List<ItemStack> given = roll(level, IceCaches.LOOT, seed);
            boolean withAlloy = given.stream().anyMatch(stack -> stack.is(ModMaterials.VOID_ALLOY.get()));
            boolean withSchematic = given.stream().anyMatch(stack -> stack.is(ModItems.SCHEMATIC.get()));
            long stores = given.stream().filter(stack -> !stack.is(ModMaterials.VOID_ALLOY.get()) && !stack.is(ModItems.SCHEMATIC.get())).count();
            helper.assertTrue(stores >= 3, "an ice cache gave only " + stores + " stacks of stores: " + given);
            alloy |= withAlloy;
            schematic |= withSchematic;
            rare += withAlloy || withSchematic ? 1 : 0;
        }
        helper.assertTrue(alloy, "no ice cache in " + ROLLS + " gave Void Alloy");
        helper.assertTrue(schematic, "no ice cache in " + ROLLS + " gave a schematic");
        helper.assertTrue(rare >= ROLLS * 0.17 && rare <= ROLLS * 0.33, rare + " of " + ROLLS + " ice caches gave Void Alloy or a schematic, not about a quarter");
        helper.succeed();
    }

    /**
     * A crawlspace's cache (crawlspace-cache-richer, the owner's "Richer" on row n1208j-cache-loot): every opening gives 3 to 4 stacks of
     * plates, circuits, a motor or a power cell, both counts seen, and about two in five also give a schematic.
     */
    @GameTest(template = "empty")
    public static void aCrawlspaceCacheHoldsThreeOrFourStacksAndASchematicTwoInFive(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        java.util.Set<net.minecraft.world.item.Item> goods = java.util.Set.of(ModMaterials.PLATE.get(), ModMaterials.CIRCUIT.get(),
                ModMaterials.MOTOR.get(), ModMaterials.POWER_CELL.get());
        int schematics = 0;
        boolean three = false;
        boolean four = false;
        for (int seed = 0; seed < ROLLS; seed++) {
            List<ItemStack> given = roll(level, com.voidreclaimer.relic.BuiltinRelics.CACHE_LOOT, seed);
            long stacks = given.stream().filter(stack -> goods.contains(stack.getItem())).count();
            helper.assertTrue(stacks == 3 || stacks == 4, "a crawlspace cache gave " + stacks + " stacks of components: " + given);
            three |= stacks == 3;
            four |= stacks == 4;
            schematics += given.stream().anyMatch(stack -> stack.is(ModItems.SCHEMATIC.get())) ? 1 : 0;
        }
        helper.assertTrue(three && four, "the crawlspace caches never gave " + (three ? "4" : "3") + " stacks");
        helper.assertTrue(schematics >= ROLLS * 0.3 && schematics <= ROLLS * 0.5, schematics + " of " + ROLLS + " crawlspace caches gave a schematic, not about two in five");
        helper.succeed();
    }

    /**
     * One roll of {@code table} for the {@code index}-th seed. The seeds are spread by a mixing hash: vanilla's legacy random gives nearly
     * the same first draws for seeds 0, 1, 2 and on, so a pool's roll count (its first draw) came out the same for all 400 of them and the
     * crawlspace test saw only 4 stacks (cache-loot-seeds). Never 0, which would roll from the world's own random sequence.
     */
    static List<ItemStack> roll(ServerLevel level, ResourceKey<LootTable> table, long index) {
        LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.ZERO).create(LootContextParamSets.CHEST);
        return level.getServer().reloadableRegistries().getLootTable(table).getRandomItems(params, spread(index));
    }

    static long spread(long index) {
        long h = (index + 1) * 0x9E3779B97F4A7C15L;
        h ^= h >>> 31;
        h *= 0xBF58476D1CE4E5B9L;
        h ^= h >>> 29;
        return h == 0 ? 1 : h;
    }
}
