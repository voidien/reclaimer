package com.voidreclaimer.gametest.world;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.relic.RelicField;
import com.voidreclaimer.relic.Relics;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Ship wrecks stand their heavy parts inside them (IDEA-008, {@code heavy_parts}); the earlier minds' wrecks hold none. Builds, places nothing. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HeavyPartsInWrecksGameTests {
    private HeavyPartsInWrecksGameTests() {}

    private static Relics.Entry design(MinecraftServer server, String name) {
        return Relics.designs(server.registryAccess()).stream().filter(entry -> entry.id().equals(VoidReclaimer.id(name))).findFirst().orElseThrow();
    }

    private static List<BlockState> heavy(List<Relics.Placed> placed) {
        return placed.stream().map(Relics.Placed::state).filter(state -> state.is(ModBlocks.HEAVY_SALVAGE)).toList();
    }

    @GameTest(template = "empty")
    public static void aShipWreckHoldsItsHeavyPartsTheSameEveryTime(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        for (long seed = 1; seed <= 5; seed++) {
            RelicField.Spot spot = new RelicField.Spot(0, 0, new BlockPos(500, 200, 500), seed * 7_919L, (int) seed);
            Relics.Entry ark = design(server, "ark");
            List<Relics.Placed> first = Relics.build(server, spot, ark);
            List<BlockState> parts = heavy(first);
            helper.assertTrue(parts.size() == 2 && parts.get(0).is(ModBlocks.ENGINE_ASSEMBLY.get()) && parts.get(1).is(ModBlocks.REACTOR_HOUSING.get()),
                    "an ark of seed " + seed + " holds " + parts);
            List<BlockPos> where = first.stream().filter(block -> block.state().is(ModBlocks.HEAVY_SALVAGE)).map(Relics.Placed::at).toList();
            List<BlockPos> again = Relics.build(server, spot, ark).stream().filter(block -> block.state().is(ModBlocks.HEAVY_SALVAGE)).map(Relics.Placed::at).toList();
            helper.assertTrue(where.equals(again), "the same seed put them elsewhere: " + where + " then " + again);
            long at = first.stream().filter(block -> where.contains(block.at())).count();
            helper.assertTrue(at == where.size(), "a heavy part shares its block with the hull");
            helper.assertTrue(heavy(Relics.build(server, spot, design(server, "transport"))).size() == 1, "a transport holds no engine");
            helper.assertTrue(heavy(Relics.build(server, spot, design(server, "skiff"))).isEmpty(), "a skiff holds a heavy part");
            for (String mind : List.of("probe", "node", "overseer", "great_mind", "hulk")) {
                helper.assertTrue(heavy(Relics.build(server, spot, design(server, mind))).isEmpty(), "the earlier minds' " + mind + " holds a heavy part");
            }
        }
        helper.succeed();
    }
}
