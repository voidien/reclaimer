package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.core.BackupCoreBlockEntity;
import com.voidreclaimer.link.RelayBlockEntity;
import com.voidreclaimer.probe.ProbeLauncherBlockEntity;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Create's goggles on our blocks: the lines carry the state, and the client is sent what they need. (The Heater and Charging Pad are in HeaterGameTests, the Shield Pylon and Quantum Receiver in ClimateShieldGameTests.) */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public class GogglesGameTests {
    private static String text(java.util.List<Component> lines) {
        return lines.stream().map(Component::getString).toList().toString();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void theGogglesReadTheRelayAndTheBackupCore(GameTestHelper helper) {
        BlockPos pos = new BlockPos(219_000, 300, 8);
        NaniteGameTests.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, ModBlocks.RELAY.get().defaultBlockState(), 3);
            level.setBlock(pos.east(), ModBlocks.BACKUP_CORE.get().defaultBlockState(), 3);
            RelayBlockEntity relay = (RelayBlockEntity) level.getBlockEntity(pos);
            BackupCoreBlockEntity core = (BackupCoreBlockEntity) level.getBlockEntity(pos.east());
            helper.startSequence()
                    .thenExecuteAfter(2, () -> {
                        helper.assertTrue(text(relay.goggleLines()).contains("Dark"), "an unpowered relay's goggle lines: " + text(relay.goggleLines()));
                        level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, null).receiveEnergy(relay.energyCapacity(), false);
                    })
                    .thenWaitUntil(() -> helper.assertTrue(relay.isLit(), "the relay never lit"))
                    .thenExecute(() -> {
                        helper.assertTrue(text(relay.goggleLines()).contains("Online"), "a powered relay's goggle lines: " + text(relay.goggleLines()));
                        var tag = relay.getUpdateTag(level.registryAccess());
                        helper.assertTrue(tag.contains("energy"), "the client is not sent the relay's power");
                        helper.assertTrue(tag.getDouble("range") > 0 && tag.getDouble("range") == relay.range(), "the client is not sent the relay's reach: " + tag);
                        helper.assertTrue(text(core.goggleLines()).contains("Charges: " + core.charges() + " of 3"), "the core's goggle lines: " + text(core.goggleLines()));
                        java.util.List<Component> tooltip = new java.util.ArrayList<>();
                        helper.assertTrue(core.addToGoggleTooltip(tooltip, false) && !tooltip.isEmpty(), "the core's goggle tooltip is empty");
                    })
                    .thenExecute(() -> {
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                        level.setBlock(pos.east(), Blocks.AIR.defaultBlockState(), 3);
                    })
                    .thenSucceed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void theGogglesReadTheProbeLauncher(GameTestHelper helper) {
        BlockPos pos = new BlockPos(219_040, 300, 8);
        NaniteGameTests.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, ModBlocks.PROBE_LAUNCHER.get().defaultBlockState(), 3);
            ProbeLauncherBlockEntity launcher = (ProbeLauncherBlockEntity) level.getBlockEntity(pos);
            BlockPos aim = pos.east(50);
            helper.startSequence()
                    .thenExecuteAfter(2, () -> {
                        String lines = ClimateShieldGameTests.goggles(launcher::addMachineLines);
                        helper.assertTrue(lines.contains("Needs a payload") && lines.contains("Range: " + (long) launcher.range() + " blocks, with 0 coils"), "a bare launcher's goggles: " + lines);
                        var tag = launcher.getUpdateTag(level.registryAccess());
                        helper.assertTrue(tag.getInt("status") == 1, "the client is not told why it can't fire: " + tag);
                        launcher.payload().setStackInSlot(0, new ItemStack(ModItems.RELAY.get()));
                        launcher.casings().setStackInSlot(0, new ItemStack(ModItems.PROBE_CASING.get()));
                        launcher.setTarget(aim);
                    })
                    .thenExecute(() -> {
                        String lines = ClimateShieldGameTests.goggles(launcher::addMachineLines);
                        helper.assertTrue(lines.contains("The shaft is too slow") && lines.contains("Aimed at " + aim.getX() + " " + aim.getY() + " " + aim.getZ()),
                                "an aimed launcher with no shaft: " + lines);
                        helper.assertTrue(launcher.getUpdateTag(level.registryAccess()).getInt("status") == 5, "the client is told " + launcher.getUpdateTag(level.registryAccess()).getInt("status"));
                        launcher.setBlind(true);
                        helper.assertTrue(ClimateShieldGameTests.goggles(launcher::addMachineLines).contains("Fires blind"), "a blind launcher's goggles: " + ClimateShieldGameTests.goggles(launcher::addMachineLines));
                    })
                    .thenExecute(() -> level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3))
                    .thenSucceed();
        });
    }
}
