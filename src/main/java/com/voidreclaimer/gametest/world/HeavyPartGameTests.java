package com.voidreclaimer.gametest.world;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.registry.ModMaterials;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The three heavy parts (IDEA-008, rows n1207c-heavy-what, -heavy-gives and -heavy-carry): only the Heavy Salvage Tool cuts one free, and
 * what it held drops where it stood.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HeavyPartGameTests {
    private HeavyPartGameTests() {}

    /** Each heavy part: the Salvage Tool can't break it; the Heavy Salvage Tool cuts it free, and its components drop where it stood. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void onlyTheHeavyCutterFreesAHeavyPartAndItsGoodsDropWhereItStood(GameTestHelper helper) {
        BlockPos at = new BlockPos(212_800, 300, 4_000);
        TestAreas.inEntityTickingArea(helper, at, 1, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 1.5, at.getY(), at.getZ() + 0.5);
            try {
                List<Block> parts = List.of(ModBlocks.ENGINE_ASSEMBLY.get(), ModBlocks.REACTOR_HOUSING.get(), ModBlocks.CARGO_CRANE.get());
                List<Item> goods = List.of(ModMaterials.POWER_CELL.get(), ModMaterials.SUPERCONDUCTOR.get(), ModMaterials.MOTOR.get());
                for (int i = 0; i < parts.size(); i++) {
                    Block part = parts.get(i);
                    BlockPos spot = at.offset(0, 0, i * 3);
                    AABB around = new AABB(spot).inflate(1.0);
                    space.getEntitiesOfClass(ItemEntity.class, around.inflate(4.0)).forEach(ItemEntity::discard);
                    space.setBlock(spot, part.defaultBlockState(), 3);
                    helper.assertTrue(part.defaultBlockState().is(ModBlocks.HEAVY_SALVAGE), part + " isn't a heavy part");
                    HeavySalvageGameTests.mechWith(helper, player, ModItems.SALVAGE_TOOL.get());
                    helper.assertTrue(!player.gameMode.destroyBlock(spot) && space.getBlockState(spot).is(part), "the Salvage Tool broke " + part);
                    HeavySalvageGameTests.mechWith(helper, player, ModItems.HEAVY_SALVAGE_TOOL.get());
                    helper.assertTrue(player.gameMode.destroyBlock(spot) && space.getBlockState(spot).isAir(), "the Heavy Salvage Tool didn't cut " + part + " free");
                    List<ItemEntity> dropped = space.getEntitiesOfClass(ItemEntity.class, around);
                    Item good = goods.get(i);
                    helper.assertTrue(dropped.stream().anyMatch(item -> item.getItem().is(good)), part + " gave no " + good + " where it stood: " + dropped);
                    helper.assertTrue(dropped.stream().noneMatch(item -> item.getItem().is(part.asItem())), part + " dropped itself");
                    dropped.forEach(ItemEntity::discard);
                }
                helper.succeed();
            } finally {
                for (int i = 0; i < 3; i++) {
                    space.setBlock(at.offset(0, 0, i * 3), Blocks.AIR.defaultBlockState(), 3);
                }
                TestPlayers.remove(player);
            }
        });
    }
}
