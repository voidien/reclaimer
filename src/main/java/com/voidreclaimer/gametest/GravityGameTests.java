package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.space.GravityMode;
import com.voidreclaimer.station.GravityGeneratorBlock;
import com.voidreclaimer.station.GravityGeneratorBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Gravity Generator block: its power, its redstone switch, and its settings. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class GravityGameTests {
    private GravityGameTests() {}

    private static GravityGeneratorBlockEntity place(ServerLevel level, BlockPos pos) {
        level.setBlock(pos.east(), Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(pos, ModBlocks.GRAVITY_GENERATOR.get().defaultBlockState(), 3);
        return (GravityGeneratorBlockEntity) level.getBlockEntity(pos);
    }

    private static String readout(GravityGeneratorBlockEntity generator) {
        return ((TranslatableContents) generator.readout().getContents()).getKey();
    }

    /** With no energy it is dark; with some it lights, spends it at its rate, and goes dark again when it runs out. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aGravityGeneratorRunsOnPowerAndGoesDarkWithout(GameTestHelper helper) {
        BlockPos pos = new BlockPos(290_000, 80, 0);
        NaniteGameTests.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            GravityGeneratorBlockEntity generator = place(level, pos);
            int use = generator.energyPerTick();
            helper.runAfterDelay(5, () -> {
                helper.assertTrue(!generator.isLit() && readout(generator).endsWith(".dark"), "a generator with no energy runs: " + readout(generator));
                generator.energy().receiveEnergy(use * 40, false);
                int given = generator.storedEnergy();
                helper.runAfterDelay(10, () -> {
                    helper.assertTrue(generator.isLit() && readout(generator).endsWith(".on"), "it did not light on " + given + " FE");
                    helper.assertTrue(generator.storedEnergy() <= given - use * 5 && generator.storedEnergy() >= given - use * 12,
                            "it used " + (given - generator.storedEnergy()) + " FE in 10 ticks at " + use + " FE/t");
                    helper.runAfterDelay(40, () -> {
                        helper.assertTrue(!generator.isLit(), "it still runs with " + generator.storedEnergy() + " FE left");
                        level.removeBlock(pos, false);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /** A redstone signal switches a running generator off, and it comes back when the signal goes. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void redstoneSwitchesAGravityGeneratorOff(GameTestHelper helper) {
        BlockPos pos = new BlockPos(290_200, 80, 0);
        NaniteGameTests.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            GravityGeneratorBlockEntity generator = place(level, pos);
            generator.energy().receiveEnergy(generator.energyCapacity(), false);
            helper.runAfterDelay(5, () -> {
                helper.assertTrue(generator.isLit(), "it did not light with a full buffer");
                level.setBlock(pos.east(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
                helper.runAfterDelay(5, () -> {
                    helper.assertTrue(generator.isPowered() && !generator.isLit(), "a signal left it on: powered " + generator.isPowered());
                    helper.assertTrue(readout(generator).endsWith(".switched_off"), "the readout says " + readout(generator));
                    int held = generator.storedEnergy();
                    helper.runAfterDelay(10, () -> {
                        helper.assertTrue(generator.storedEnergy() == held, "switched off, it still used energy: " + held + " then " + generator.storedEnergy());
                        level.setBlock(pos.east(), Blocks.AIR.defaultBlockState(), 3);
                        helper.runAfterDelay(5, () -> {
                            helper.assertTrue(!generator.isPowered() && generator.isLit(), "it did not come back on when the signal went");
                            level.removeBlock(pos, false);
                            helper.succeed();
                        });
                    });
                });
            });
        });
    }

    /** It goes on the face it is placed against; a sneak-click steps its radius, a wrench swaps its mode, and a bigger field costs more. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aGravityGeneratorIsSetByHand(GameTestHelper helper) {
        BlockPos pos = new BlockPos(290_400, 80, 0);
        NaniteGameTests.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 2.5, pos.getY(), pos.getZ() + 0.5);
            ItemStack item = new ItemStack(ModItems.GRAVITY_GENERATOR.get());
            player.setItemInHand(InteractionHand.MAIN_HAND, item);
            BlockHitResult onWall = new BlockHitResult(Vec3.atCenterOf(pos.west()).add(0.5, 0, 0), Direction.EAST, pos.west(), false);
            BlockState placed = ModBlocks.GRAVITY_GENERATOR.get().getStateForPlacement(new BlockPlaceContext(player, InteractionHand.MAIN_HAND, item, onWall));
            helper.assertTrue(placed != null && placed.getValue(GravityGeneratorBlock.FACING) == Direction.EAST,
                    "placed against a wall's east face it faces " + (placed == null ? null : placed.getValue(GravityGeneratorBlock.FACING)));

            GravityGeneratorBlockEntity generator = place(level, pos);
            helper.assertTrue(generator.mode() == GravityMode.PLANE && generator.radius() == GravityGeneratorBlockEntity.DEFAULT_RADIUS && generator.strength() == 1.0,
                    "a new generator is " + generator.mode() + ", radius " + generator.radius() + ", strength " + generator.strength());
            int small = generator.energyPerTick();
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            player.setShiftKeyDown(true);
            BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
            level.getBlockState(pos).useWithoutItem(level, player, hit);
            helper.assertTrue(generator.radius() == 24, "a sneak-click stepped the radius to " + generator.radius());
            helper.assertTrue(generator.energyPerTick() > small, "a bigger field costs " + generator.energyPerTick() + " FE/t, a smaller " + small);
            player.setShiftKeyDown(false);
            level.getBlockState(pos).useWithoutItem(level, player, hit);
            helper.assertTrue(generator.radius() == 24, "a plain click changed the radius to " + generator.radius());

            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(com.simibubi.create.AllItems.WRENCH.get()));
            BlockState state = level.getBlockState(pos);
            ((GravityGeneratorBlock) state.getBlock()).onWrenched(state, new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
            helper.assertTrue(generator.mode() == GravityMode.POINT, "a wrench left the mode " + generator.mode());
            helper.assertTrue(level.getBlockState(pos).getValue(GravityGeneratorBlock.FACING) == Direction.UP, "a wrench turned the block");
            level.removeBlock(pos, false);
            helper.succeed();
        });
    }

    /** Its mode, radius and strength last through a save, and reach the client, which moves its own player by them. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aGravityGeneratorKeepsItsSettings(GameTestHelper helper) {
        BlockPos pos = new BlockPos(290_600, 80, 0);
        NaniteGameTests.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            GravityGeneratorBlockEntity generator = place(level, pos);
            generator.setMode(GravityMode.POINT);
            int radius = generator.setRadius(40);
            double strength = generator.setStrength(0.5);
            generator.energy().receiveEnergy(1234, false);
            helper.assertTrue(radius == 40 && strength == 0.5, "set to radius " + radius + ", strength " + strength);
            helper.assertTrue(generator.setRadius(10_000) == GravityGeneratorBlockEntity.maxRadius() && generator.setStrength(-1) == 0.0,
                    "out-of-range settings were kept: radius " + generator.radius() + ", strength " + generator.strength());
            generator.setRadius(40);
            generator.setStrength(0.5);
            BlockState state = level.getBlockState(pos);
            for (var tag : java.util.List.of(generator.saveWithoutMetadata(level.registryAccess()), generator.getUpdateTag(level.registryAccess()))) {
                GravityGeneratorBlockEntity again = new GravityGeneratorBlockEntity(pos, state);
                again.loadWithComponents(tag, level.registryAccess());
                helper.assertTrue(again.mode() == GravityMode.POINT && again.radius() == 40 && again.strength() == 0.5 && again.storedEnergy() == 1234,
                        "a copy read " + again.mode() + ", radius " + again.radius() + ", strength " + again.strength() + ", " + again.storedEnergy() + " FE from " + tag);
            }
            net.minecraft.nbt.CompoundTag odd = generator.saveWithoutMetadata(level.registryAccess());
            odd.putString("mode", "sideways");
            GravityGeneratorBlockEntity unknown = new GravityGeneratorBlockEntity(pos, state);
            unknown.loadWithComponents(odd, level.registryAccess());
            helper.assertTrue(unknown.mode() == GravityMode.PLANE && unknown.radius() == 40, "an unknown saved mode read as " + unknown.mode());
            level.removeBlock(pos, false);
            helper.succeed();
        });
    }
}
