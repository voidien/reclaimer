package com.voidreclaimer.gametest.held;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.space.GravityFields;
import com.voidreclaimer.station.GravityGeneratorBlockEntity;
import com.voidreclaimer.station.GravityGeneratorMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.game.ServerboundContainerButtonClickPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Gravity Generator's own switch: off, a powered generator stays dark, draws nothing and has no field; a redstone signal still keeps a
 * switched-on one dark; the switch is saved, and a generator saved before it loads as on. The screen's switch flips it through the menu,
 * only for a player who may still use the block.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class GeneratorSwitchGameTests {
    private GeneratorSwitchGameTests() {}

    /** Where the restart pair's generator stands. */
    private static final BlockPos RESTART_SPOT = new BlockPos(295_800, 80, -4_000);

    private static GravityGeneratorBlockEntity place(ServerLevel level, BlockPos pos) {
        level.setBlock(pos.east(), Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(pos, ModBlocks.GRAVITY_GENERATOR.get().defaultBlockState(), 3);
        return (GravityGeneratorBlockEntity) level.getBlockEntity(pos);
    }

    /** The key of the goggles' line that says whether it runs, and why not. */
    private static String goggleState(GravityGeneratorBlockEntity generator) {
        Component line = generator.goggleLines().get(1);
        return ((TranslatableContents) line.getContents()).getKey();
    }

    private static String readout(GravityGeneratorBlockEntity generator) {
        return ((TranslatableContents) generator.readout().getContents()).getKey();
    }

    /** Whether the level has a field standing at the generator. */
    private static boolean hasField(ServerLevel level, BlockPos pos) {
        Vec3 middle = Vec3.atCenterOf(pos);
        return GravityFields.fields(level).stream().anyMatch(field -> field.centre().distanceTo(middle) < 1.0);
    }

    /**
     * A running generator switched off goes dark at once and its field goes; with a full buffer and no signal it stays dark, uses no
     * energy, and its goggles and readout say it is switched off. Switched on again it lights and its field is back.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aSwitchedOffGeneratorStaysDarkWithPower(GameTestHelper helper) {
        BlockPos pos = new BlockPos(295_200, 80, -4_000);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            GravityGeneratorBlockEntity generator = place(level, pos);
            generator.energy().receiveEnergy(generator.energyCapacity(), false);
            helper.runAfterDelay(5, () -> {
                helper.assertTrue(generator.isOn() && generator.isLit() && hasField(level, pos), "a new, powered generator is not running: lit "
                        + generator.isLit() + ", on " + generator.isOn());
                generator.setOn(false);
                helper.assertTrue(!generator.isLit() && generator.made() == null, "switched off, it is still lit");
                helper.assertTrue(!hasField(level, pos), "switched off, its field still stands");
                generator.energy().receiveEnergy(generator.energyCapacity(), false);
                int held = generator.storedEnergy();
                helper.runAfterDelay(10, () -> {
                    helper.assertTrue(!generator.isLit() && !hasField(level, pos), "switched off with " + generator.storedEnergy() + " FE and no signal, it lit again");
                    helper.assertTrue(generator.storedEnergy() == held, "switched off, it used energy: " + held + " then " + generator.storedEnergy());
                    helper.assertTrue(goggleState(generator).endsWith(".switched_off_by_switch"), "the goggles say " + goggleState(generator));
                    helper.assertTrue(readout(generator).endsWith(".switched_off_by_switch"), "the readout says " + readout(generator));
                    generator.setOn(true);
                    helper.runAfterDelay(5, () -> {
                        helper.assertTrue(generator.isLit() && hasField(level, pos), "switched on again with power, it stayed dark");
                        helper.assertTrue(goggleState(generator).endsWith(".on"), "running, the goggles say " + goggleState(generator));
                        level.removeBlock(pos, false);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /** A redstone signal overrides the switch: switched on under a signal, a powered generator stays dark, and the goggles name redstone. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void redstoneOverridesTheGeneratorsSwitch(GameTestHelper helper) {
        BlockPos pos = new BlockPos(295_400, 80, -4_000);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            GravityGeneratorBlockEntity generator = place(level, pos);
            generator.setOn(false);
            generator.energy().receiveEnergy(generator.energyCapacity(), false);
            level.setBlock(pos.east(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
            helper.runAfterDelay(5, () -> {
                helper.assertTrue(generator.isPowered(), "the redstone block gives no signal");
                // Off by both, the goggles name redstone, which would keep it dark even switched on.
                helper.assertTrue(goggleState(generator).endsWith(".switched_off"), "off by both, the goggles say " + goggleState(generator));
                generator.setOn(true);
                int held = generator.storedEnergy();
                helper.runAfterDelay(10, () -> {
                    helper.assertTrue(generator.isOn() && !generator.isLit() && !hasField(level, pos), "switched on under a signal, it lit");
                    helper.assertTrue(generator.storedEnergy() == held, "switched on under a signal, it used energy: " + held + " then " + generator.storedEnergy());
                    helper.assertTrue(goggleState(generator).endsWith(".switched_off"), "under a signal the goggles say " + goggleState(generator));
                    level.setBlock(pos.east(), Blocks.AIR.defaultBlockState(), 3);
                    helper.runAfterDelay(5, () -> {
                        helper.assertTrue(generator.isLit() && hasField(level, pos), "the signal gone, a switched-on generator stayed dark");
                        level.removeBlock(pos, false);
                        helper.succeed();
                    });
                });
            });
        });
    }

    /** A player by the generator with its screen open, the menu the server holds as its open one. */
    private static ServerPlayer openBy(GameTestHelper helper, GravityGeneratorBlockEntity generator) {
        BlockPos pos = generator.getBlockPos();
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 2.5);
        player.openMenu(generator);
        helper.assertTrue(player.containerMenu instanceof GravityGeneratorMenu, "the generator's screen did not open: " + player.containerMenu);
        return player;
    }

    private static GravityGeneratorMenu menu(ServerPlayer player) {
        return (GravityGeneratorMenu) player.containerMenu;
    }

    /** The screen's switch pressed as a client sends it, through the server's own handling, which checks the player may still use the block. */
    private static void pressSwitch(ServerPlayer player) {
        player.connection.handleContainerButtonClick(new ServerboundContainerButtonClickPacket(player.containerMenu.containerId, GravityGeneratorMenu.SWITCH));
    }

    /**
     * The screen's switch, pressed by a player at the block, switches a running generator off and on again, and the menu's number says so;
     * pressed by a player who has gone out of reach, it does nothing.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theScreensSwitchWorksTheGeneratorOnlyWithinReach(GameTestHelper helper) {
        BlockPos pos = new BlockPos(295_100, 80, -4_000);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            GravityGeneratorBlockEntity generator = place(level, pos);
            generator.energy().receiveEnergy(generator.energyCapacity(), false);
            ServerPlayer player = openBy(helper, generator);
            helper.runAfterDelay(5, () -> {
                helper.assertTrue(generator.isLit() && menu(player).isOn(), "a new, powered generator is not running: lit " + generator.isLit()
                        + ", the menu says on " + menu(player).isOn());
                pressSwitch(player);
                helper.assertTrue(!generator.isOn() && !generator.isLit() && !hasField(level, pos), "the screen's switch left it on: on "
                        + generator.isOn() + ", lit " + generator.isLit());
                helper.assertTrue(!menu(player).isOn(), "switched off, the menu's number still says on");
                pressSwitch(player);
                helper.runAfterDelay(5, () -> {
                    helper.assertTrue(generator.isOn() && menu(player).isOn(), "pressed again, the switch stayed off");
                    helper.assertTrue(generator.isLit() && hasField(level, pos), "switched on again by the screen with power, it stayed dark");
                    // Out of reach the server refuses the press, as a client may still send one before its screen closes.
                    player.teleportTo(level, pos.getX() + 40.5, pos.getY(), pos.getZ() + 0.5, 0f, 0f);
                    pressSwitch(player);
                    boolean refused = generator.isOn() && generator.isLit();
                    TestPlayers.remove(player);
                    level.removeBlock(pos, false);
                    helper.assertTrue(refused, "a player 40 blocks off switched it off through the screen");
                    helper.succeed();
                });
            });
        });
    }

    /** The switch's tooltip states it: switched on by the screen under a redstone signal, a powered generator stays dark and uses nothing. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theScreensSwitchNeverOverridesRedstone(GameTestHelper helper) {
        BlockPos pos = new BlockPos(295_300, 80, -4_000);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            GravityGeneratorBlockEntity generator = place(level, pos);
            generator.setOn(false);
            generator.energy().receiveEnergy(generator.energyCapacity(), false);
            level.setBlock(pos.east(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
            ServerPlayer player = openBy(helper, generator);
            helper.runAfterDelay(5, () -> {
                helper.assertTrue(generator.isPowered(), "the redstone block gives no signal");
                pressSwitch(player);
                int held = generator.storedEnergy();
                helper.runAfterDelay(10, () -> {
                    boolean on = generator.isOn() && menu(player).isOn();
                    boolean dark = !generator.isLit() && !hasField(level, pos);
                    int left = generator.storedEnergy();
                    TestPlayers.remove(player);
                    level.setBlock(pos.east(), Blocks.AIR.defaultBlockState(), 3);
                    level.removeBlock(pos, false);
                    helper.assertTrue(on, "the screen's switch did not switch it on");
                    helper.assertTrue(dark, "switched on by the screen under a redstone signal, it lit");
                    helper.assertTrue(left == held, "switched on under a signal, it used energy: " + held + " then " + left);
                    helper.succeed();
                });
            });
        });
    }

    /** The switch is saved: a switched-off generator loads off, and a tag from before the switch, without it, loads as on. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void anOldGeneratorWithoutTheSwitchLoadsAsOn(GameTestHelper helper) {
        BlockPos pos = new BlockPos(295_600, 80, -4_000);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            GravityGeneratorBlockEntity generator = place(level, pos);
            var registries = level.registryAccess();
            generator.setOn(false);
            CompoundTag saved = generator.saveWithoutMetadata(registries);
            generator.setOn(true);
            generator.loadWithComponents(saved, registries);
            helper.assertTrue(!generator.isOn(), "a switched-off generator loaded as on from " + saved);
            CompoundTag old = saved.copy();
            old.remove("on");
            generator.loadWithComponents(old, registries);
            helper.assertTrue(generator.isOn(), "a generator saved before the switch loaded as off from " + old);
            level.removeBlock(pos, false);
            helper.succeed();
        });
    }

    /** A switched-off generator with a full buffer, and the server stops and saves. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aSwitchedOffGeneratorOutlivesARestartBeforeRestart(GameTestHelper helper) {
        TestAreas.inLoadedArea(helper, RESTART_SPOT, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            GravityGeneratorBlockEntity generator = place(level, RESTART_SPOT);
            generator.energy().receiveEnergy(generator.energyCapacity(), false);
            generator.setOn(false);
            helper.runAfterDelay(5, () -> {
                helper.assertTrue(!generator.isOn() && !generator.isLit() && !hasField(level, RESTART_SPOT), "before the stop it runs");
                helper.succeed();
            });
        });
    }

    /** After the restart it is still switched off: dark with its power kept and no field, and switched on it lights. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aSwitchedOffGeneratorOutlivesARestartAfterRestart(GameTestHelper helper) {
        ServerLevel level = TestPlayers.deepSpace(helper);
        // Not inLoadedArea, which clears the blocks round the spot.
        level.setChunkForced(RESTART_SPOT.getX() >> 4, RESTART_SPOT.getZ() >> 4, true);
        TestAreas.waitTicking(helper, level, RESTART_SPOT, 0, () -> {
            if (!(level.getBlockEntity(RESTART_SPOT) instanceof GravityGeneratorBlockEntity generator)) {
                helper.fail("no Gravity Generator came back at " + RESTART_SPOT + ": " + level.getBlockState(RESTART_SPOT));
                return;
            }
            int held = generator.storedEnergy();
            helper.runAfterDelay(10, () -> {
                boolean off = !generator.isOn();
                boolean dark = !generator.isLit() && !hasField(level, RESTART_SPOT);
                int left = generator.storedEnergy();
                generator.setOn(true);
                helper.runAfterDelay(5, () -> {
                    boolean lit = generator.isLit() && hasField(level, RESTART_SPOT);
                    level.removeBlock(RESTART_SPOT, false);
                    helper.assertTrue(off, "after the restart its switch is on");
                    helper.assertTrue(dark, "after the restart it runs, or its field stands");
                    helper.assertTrue(held > 0 && left == held, "after the restart it held " + held + " FE, then " + left);
                    helper.assertTrue(lit, "switched on after the restart with " + left + " FE, it stayed dark");
                    helper.succeed();
                });
            });
        });
    }
}
