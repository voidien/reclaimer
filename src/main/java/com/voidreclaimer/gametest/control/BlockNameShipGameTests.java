package com.voidreclaimer.gametest.control;

import com.voidreclaimer.core.BackupCoreBlockEntity;
import com.voidreclaimer.core.BackupCoreList;
import com.voidreclaimer.core.BackupCores;
import com.voidreclaimer.gametest.PlotTicks;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.gametest.ships.AeronauticsGameTests;
import com.voidreclaimer.gametest.ships.StationGameTests;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.station.GravityGeneratorBlockEntity;
import com.voidreclaimer.station.StationAssembly;
import com.voidreclaimer.station.StationCoreBlockEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Block names through a ship's assembly and back ({@code cp-names-kept}): Sable copies each block entity's saved data, its components
 * with it. Part of the Aeronautics suite; the rest of the names' tests are {@code BlockNameGameTests}.
 */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class BlockNameShipGameTests {
    private BlockNameShipGameTests() {}

    /**
     * A named Gravity Generator and a Backup Core its owner placed from a named item, built into a station: aboard, and set down in the
     * world again, both keep their names, and the core keeps its row's name on its owner's respawn list (Sable's removal of the old
     * block does not rename it). Other mods' blocks renamed through {@code BlockNames} (block-names-api), a vanilla bell and a Create depot,
     * which keep the name among their components, keep it too: Sable moves block entities with {@code saveWithFullMetadata} and
     * {@code loadWithComponents}.
     */
    @GameTest(template = "empty", timeoutTicks = 500)
    public static void aNamedBlockBuiltIntoAStationAndSetDownKeepsItsName(GameTestHelper helper) {
        BlockPos pos = new BlockPos(779_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = TestPlayers.deepSpace(helper);
        space.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            AeronauticsGameTests.clearArea(server, space, pos);
            int x = pos.getX(), y = pos.getY(), z = pos.getZ();
            AeronauticsGameTests.command(server, space, pos, "setblock " + x + " " + y + " " + z + " void_reclaimer:station_core[facing=north]");
            AeronauticsGameTests.command(server, space, pos, "fill " + x + " " + y + " " + (z + 1) + " " + x + " " + y + " " + (z + 3) + " minecraft:stone");
            BlockPos generator = pos.offset(0, 1, 2);
            BlockPos backup = pos.offset(0, 1, 3);
            space.setBlock(generator, ModBlocks.GRAVITY_GENERATOR.get().defaultBlockState(), 3);
            space.getBlockEntity(generator).applyComponentsFromItemStack(BlockNameGameTests.named(ModBlocks.GRAVITY_GENERATOR.get().asItem(), "Ballast"));
            space.setBlock(pos.offset(0, 1, 1), net.minecraft.world.level.block.Blocks.BELL.defaultBlockState(), 3);
            space.setBlock(pos.offset(0, -1, 2), com.simibubi.create.AllBlocks.DEPOT.get().defaultBlockState(), 3);
            com.voidreclaimer.control.BlockNames.rename(space.getBlockEntity(pos.offset(0, 1, 1)), "Chime", null);
            com.voidreclaimer.control.BlockNames.rename(space.getBlockEntity(pos.offset(0, -1, 2)), "Tray", null);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, x + 0.5, y + 3, z + 0.5);
            BlockNameGameTests.place(player, backup, BlockNameGameTests.named(ModBlocks.BACKUP_CORE.get().asItem(), "Lifeboat"));
            StationCoreBlockEntity core = (StationCoreBlockEntity) space.getBlockEntity(pos);
            core.setStationName("Named Hull");
            helper.assertTrue(StationAssembly.assemble(core) == StationAssembly.Result.ASSEMBLED, "assembly failed");
            // A core that moved lists itself again on its first tick its owner is online, once the station's new plot ticks (PlotTicks).
            PlotTicks.whenAboardTicks(helper, () -> StationGameTests.shipNamed(space, "Named Hull"), 10, () -> {
                StationCoreBlockEntity moved = StationGameTests.coreOf(space, "Named Hull");
                List<String> problems = new ArrayList<>();
                if (moved == null || moved.ship() == null) {
                    TestPlayers.remove(player);
                    AeronauticsGameTests.clearArea(server, space, pos);
                    helper.fail("no assembled core named Named Hull");
                    return;
                }
                List<BlockPos> aboard = StationAssembly.blocksOf(space, moved.ship());
                names(player, space, aboard, "aboard", problems);
                StationAssembly.Result result = StationAssembly.disassemble(moved);
                helper.runAfterDelay(10, () -> {
                    List<BlockPos> down = new ArrayList<>();
                    BlockPos.betweenClosed(pos.offset(-6, -6, -6), pos.offset(6, 6, 10)).forEach(p -> down.add(p.immutable()));
                    names(player, space, down, "set down", problems);
                    if (result != StationAssembly.Result.DISASSEMBLED) {
                        StationGameTests.remove(server, space, pos, "Named Hull");
                        problems.add("setting down: " + result);
                    }
                    TestPlayers.remove(player);
                    AeronauticsGameTests.clearArea(server, space, pos);
                    helper.assertTrue(problems.isEmpty(), String.join("; ", problems));
                    helper.succeed();
                });
            });
        });
    }

    /** The names of the Gravity Generator and Backup Core among {@code cells}, and the core's row on {@code player}'s list. */
    private static void names(ServerPlayer player, ServerLevel space, List<BlockPos> cells, String where, List<String> problems) {
        Component ballast = null;
        String lifeboat = null;
        String listed = null;
        String chime = null;
        String tray = null;
        for (BlockPos at : cells) {
            if (space.getBlockEntity(at) instanceof net.minecraft.world.level.block.entity.BellBlockEntity bell) {
                chime = com.voidreclaimer.control.BlockNames.name(bell);
            } else if (space.getBlockEntity(at) instanceof com.simibubi.create.content.logistics.depot.DepotBlockEntity depot) {
                tray = com.voidreclaimer.control.BlockNames.name(depot);
            }
            if (space.getBlockEntity(at) instanceof GravityGeneratorBlockEntity generator) {
                ballast = generator.components().get(DataComponents.CUSTOM_NAME);
            } else if (space.getBlockEntity(at) instanceof BackupCoreBlockEntity core) {
                lifeboat = core.name();
                BlockPos here = at;
                listed = BackupCores.list(player).cores().stream().filter(entry -> entry.pos().pos().equals(here))
                        .map(BackupCoreList.Entry::name).findFirst().orElse("not listed");
            }
        }
        if (!"Chime".equals(chime) || !"Tray".equals(tray)) {
            problems.add(where + ", the bell is named " + chime + " and the depot " + tray);
        }
        if (ballast == null || !"Ballast".equals(ballast.getString())) {
            problems.add(where + ", the generator is named " + ballast);
        }
        if (!"Lifeboat".equals(lifeboat) || !"Lifeboat".equals(listed)) {
            problems.add(where + ", the Backup Core is named " + lifeboat + " and listed as " + listed);
        }
    }
}
