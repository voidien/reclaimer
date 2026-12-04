package com.voidreclaimer.gametest.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.cc.StorageLinkCablePeripheral;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModBlocks;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.PeripheralCapability;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Storage Link Cable is a peripheral CC finds through the block capability: {@code getNetwork()} says how many cables its run has, which
 * containers touch it and which Fabricators read it, each as an offset from the cable.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CCStorageLinkCableGameTests {
    private CCStorageLinkCableGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aStorageLinkCableTellsAComputerWhatItsRunReaches(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos pos = new BlockPos(289_600, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 4, () -> {
            space.setBlock(pos, ModBlocks.FABRICATOR.get().defaultBlockState(), 2);
            space.setBlock(pos.east(1), ModBlocks.STORAGE_LINK_CABLE.get().defaultBlockState(), 2);
            space.setBlock(pos.east(2), ModBlocks.STORAGE_LINK_CABLE.get().defaultBlockState(), 2);
            space.setBlock(pos.east(3), Blocks.CHEST.defaultBlockState(), 2);
            space.setBlock(pos.east(2).north(), Blocks.FURNACE.defaultBlockState(), 2);
            var found = space.getCapability(PeripheralCapability.get(), pos.east(1), Direction.UP);
            helper.assertTrue(found instanceof StorageLinkCablePeripheral && "void_reclaimer:storage_link_cable".equals(found.getType()),
                    "CC finds no Storage Link Cable peripheral at " + pos.east(1) + ": " + found);
            helper.assertTrue(Arrays.stream(StorageLinkCablePeripheral.class.getMethods())
                    .anyMatch(m -> m.getName().equals("getNetwork") && m.isAnnotationPresent(LuaFunction.class)), "getNetwork is not a Lua function");
            Map<String, Object> network = ((StorageLinkCablePeripheral) found).getNetwork();
            helper.assertTrue(Integer.valueOf(2).equals(network.get("cables")) && Boolean.FALSE.equals(network.get("truncated"))
                    && Boolean.TRUE.equals(network.get("linking")), "the run is 2 cables, not cut, linking: " + network);
            List<?> storage = (List<?>) network.get("storage");
            helper.assertTrue(storage.size() == 1 && storage.get(0) instanceof Map<?, ?> chest && "minecraft:chest".equals(chest.get("block"))
                    && Integer.valueOf(2).equals(chest.get("dx")) && Integer.valueOf(0).equals(chest.get("dy")) && Integer.valueOf(0).equals(chest.get("dz"))
                    && chest.get("slots") instanceof Integer slots && slots == 27,
                    "one chest 2 blocks east of the cable with 27 slots, and no furnace: " + storage);
            List<?> readers = (List<?>) network.get("readers");
            helper.assertTrue(readers.size() == 1 && readers.get(0) instanceof Map<?, ?> reader && "void_reclaimer:fabricator".equals(reader.get("block"))
                    && Integer.valueOf(-1).equals(reader.get("dx")), "one Fabricator 1 block west of the cable: " + readers);
            for (BlockPos at : List.of(pos, pos.east(1), pos.east(2), pos.east(3), pos.east(2).north())) {
                space.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
            }
            helper.succeed();
        });
    }
}
