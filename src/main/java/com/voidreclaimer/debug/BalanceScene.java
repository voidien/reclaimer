package com.voidreclaimer.debug;

import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.ChemicalThrusterBlock;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * The test scene {@code balance}, for the HUD Link Mk II's balance view (docs/design/ui.md, "The balance view"; the {@code balance-view}
 * PR): a flat iron deck, {@link #HALF} blocks each side of its middle, with a balanced pair of Chemical Thrusters set in its east and west
 * edges, both pushing south (each misses the centre on its own, amber, but their combined line runs through it: green), one more in its
 * north-east corner pushing up, far off the centre (its own line amber, the up way's combined line red), and one in the middle of its
 * south edge pushing north through the centre (white, and green combined), so every colour shows. Every thruster lies in the deck's plane, so the
 * centre stays in it. You float over the deck looking down at it, within reach, so the view shows this ship; turn the view on with its
 * key (unbound) and a Mk II in your core ({@code body hudlink @s fit void_reclaimer:hud_link_mk2}). Building again replaces it.
 */
public final class BalanceScene {
    public static final String PREFIX = "Balance ";
    /** The deck's half size: 7 x 7 blocks. */
    public static final int HALF = 3;

    private BalanceScene() {}

    /** Builds the deck with its middle at {@code origin}; returns where to look from. */
    public static TestScenes.View build(ServerLevel level, BlockPos origin) {
        remove(level, origin);
        for (BlockPos at : BlockPos.betweenClosed(origin.offset(-HALF, 0, -HALF), origin.offset(HALF, 0, HALF))) {
            level.setBlock(at, Blocks.IRON_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        // Facing north, a Chemical Thruster pushes south; facing down, it pushes up.
        level.setBlock(origin.east(HALF), thruster(Direction.NORTH), Block.UPDATE_CLIENTS);
        level.setBlock(origin.west(HALF), thruster(Direction.NORTH), Block.UPDATE_CLIENTS);
        level.setBlock(origin.offset(HALF, 0, -HALF), thruster(Direction.DOWN), Block.UPDATE_CLIENTS);
        // And one along the keel, pushing north straight through the centre: its own line white.
        level.setBlock(origin.south(HALF), thruster(Direction.SOUTH), Block.UPDATE_CLIENTS);
        var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(origin, level, 256, null);
        ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(level, origin, gathered.blocks(), gathered.boundingBox());
        if (ship != null) {
            ship.setName(PREFIX + "deck");
        }
        // Over the deck's south half, looking north and down at it: the deck's top within a survival player's reach.
        return new TestScenes.View(Vec3.atBottomCenterOf(origin).add(0, 1.4, 3.0), 180f, 40f);
    }

    public static void remove(ServerLevel level, BlockPos origin) {
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        for (ServerSubLevel ship : ships(level)) {
            container.removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
        }
        for (BlockPos at : BlockPos.betweenClosed(origin.offset(-HALF - 1, -1, -HALF - 1), origin.offset(HALF + 1, 1, HALF + 1))) {
            if (!level.getBlockState(at).isAir()) {
                level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    }

    /** The ships the scene built. */
    public static List<ServerSubLevel> ships(ServerLevel level) {
        return SubLevelContainer.getContainer(level).getAllSubLevels().stream()
                .filter(ship -> ship instanceof ServerSubLevel && !ship.isRemoved() && ship.getName() != null && ship.getName().startsWith(PREFIX))
                .map(ship -> (ServerSubLevel) ship).toList();
    }

    private static net.minecraft.world.level.block.state.BlockState thruster(Direction facing) {
        return ModBlocks.CHEMICAL_THRUSTER.get().defaultBlockState().setValue(ChemicalThrusterBlock.FACING, facing);
    }
}
