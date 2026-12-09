package com.voidreclaimer.gametest.world;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.relic.RelicDesign;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModMaterials;
import com.voidreclaimer.relic.BuiltinRelics;
import com.voidreclaimer.relic.RelicField;
import com.voidreclaimer.relic.Relics;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The earlier minds' Dyson ruins (dyson-ruins): their unfinished swarm's dead satellites and truss pieces, and their failed shell's plates. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DysonRuinGameTests {
    private DysonRuinGameTests() {}

    private record Ruin(String name, double from, double to, Block shell, int shells, ResourceKey<LootTable> prize, Set<Item> parts) {}

    /**
     * Each ruin is a built-in earlier mind's design drawn from its template, lying where its story puts it (the swarm's pieces in a band
     * nearer home, the shell's plates far out), whole at damage 0 with its look and one locker, and that locker's prize, rolled 40 times,
     * gives the parts it was built from and nothing else: never a finished payload.
     */
    @GameTest(template = "empty")
    public static void eachRuinGeneratesWholeAndSalvagesToDysonParts(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<Relics.Entry> designs = Relics.designs(level.registryAccess());
        List<Ruin> ruins = List.of(
                new Ruin("dead_satellite", BuiltinRelics.SWARM_FROM, BuiltinRelics.SWARM_TO, ModBlocks.RELIC_ARRAY.get(), 32, BuiltinRelics.DYSON_SATELLITE_PRIZE,
                        Set.of(ModMaterials.HIGH_EFFICIENCY_SOLAR_CELL.get(), ModMaterials.CARBON_COMPOSITE_PLATE.get(), ModMaterials.HIGH_OUTPUT_SOLAR_SAIL.get())),
                new Ruin("truss_piece", BuiltinRelics.SWARM_FROM, BuiltinRelics.SWARM_TO, ModBlocks.RELIC_CASING.get(), 52, BuiltinRelics.DYSON_TRUSS_PRIZE,
                        Set.of(ModMaterials.MICRO_ALLOY_SHEET.get(), ModMaterials.THERMAL_SHIELDING_TILE.get(), ModMaterials.ZERO_G_PRECISION_FRAME.get())),
                new Ruin("shell_plate", BuiltinRelics.SHELL_FROM, RelicDesign.ANY_DISTANCE, ModBlocks.RELIC_HULL.get(), 76, BuiltinRelics.DYSON_SHELL_PRIZE,
                        Set.of(ModMaterials.THERMAL_SHIELDING_TILE.get(), ModMaterials.MICRO_ALLOY_SHEET.get())));
        for (Ruin ruin : ruins) {
            Relics.Entry entry = designs.stream().filter(design -> design.id().equals(VoidReclaimer.id(ruin.name()))).findFirst().orElse(null);
            helper.assertTrue(entry != null, "no design " + ruin.name());
            RelicDesign design = entry.design();
            helper.assertTrue(design.kind().equals(Relics.MIND), ruin.name() + " is not an earlier mind's");
            helper.assertTrue(design.liesAt(ruin.from() + 1) && !design.liesAt(ruin.from() - 1)
                    && (ruin.to() == RelicDesign.ANY_DISTANCE || design.liesAt(ruin.to() - 1) && !design.liesAt(ruin.to() + 1)),
                    ruin.name() + " does not lie from " + ruin.from() + " to " + ruin.to());
            helper.assertTrue(design.prize().equals(Optional.of(ruin.prize())), ruin.name() + "'s prize is " + design.prize());
            Relics.Entry whole = new Relics.Entry(entry.id(), new RelicDesign(design.dimension(), design.kind(), design.weight(), design.minDistance(),
                    design.maxDistance(), 0f, design.loot(), design.prize(), design.palette(), design.shape()));
            List<Relics.Placed> blocks = Relics.build(level.getServer(), new RelicField.Spot(0, 0, new BlockPos(202_600, 300, 8), 5L, 1), whole);
            long shells = blocks.stream().filter(block -> block.state().is(ruin.shell())).count();
            long lockers = blocks.stream().filter(block -> block.state().is(ModBlocks.RELIC_LOCKER.get())).count();
            helper.assertTrue(shells == ruin.shells(), ruin.name() + " has " + shells + " of " + ruin.shell() + ", not " + ruin.shells());
            helper.assertTrue(lockers == 1, ruin.name() + " has " + lockers + " lockers, not one");

            Map<Item, Integer> given = roll(level, ruin.prize(), 40);
            helper.assertTrue(given.keySet().equals(ruin.parts()), ruin.name() + "'s locker gave " + given + ", not its parts " + ruin.parts());
            helper.assertTrue(!given.containsKey(ModMaterials.DYSON_SWARM_SATELLITE_PAYLOAD.get()) && !given.containsKey(ModMaterials.DYSON_SHELL_TRUSS_MODULE.get()),
                    ruin.name() + "'s locker gave a finished payload");
        }
        helper.succeed();
    }

    /** What {@code rolls} rolls of a table give, by item, with fixed seeds so a run never differs from the last. */
    private static Map<Item, Integer> roll(ServerLevel level, ResourceKey<LootTable> table, int rolls) {
        LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.ZERO).create(LootContextParamSets.CHEST);
        LootTable loot = level.getServer().reloadableRegistries().getLootTable(table);
        Map<Item, Integer> given = new HashMap<>();
        for (int seed = 0; seed < rolls; seed++) {
            for (ItemStack stack : loot.getRandomItems(params, seed)) {
                given.merge(stack.getItem(), stack.getCount(), Integer::sum);
            }
        }
        return given;
    }
}
