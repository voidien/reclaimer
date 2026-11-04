package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.core.BackupCoreBlockEntity;
import com.voidreclaimer.link.RelayBlockEntity;
import com.voidreclaimer.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Create's goggles on our blocks: the lines carry the state, and the client is sent what they need. (The Heater and Charging Pad are in HeaterGameTests.) */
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
}
