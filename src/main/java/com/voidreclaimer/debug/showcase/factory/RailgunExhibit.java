package com.voidreclaimer.debug.showcase.factory;

import com.voidreclaimer.debug.showcase.Footprint;
import com.voidreclaimer.debug.showcase.Placed;
import com.voidreclaimer.debug.showcase.Site;
import com.voidreclaimer.debug.showcase.Supplies;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.registry.ModMaterials;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

/**
 * The Cargo Railgun and its Catcher, laid out as in their Ponder rig but set across the room from each other, so a shot has somewhere to
 * go. Unlinked and unpowered: the Sensor Card, power and cargo are in the chest.
 */
final class RailgunExhibit extends FactoryExhibit {
    private static final Footprint ROOM = new Footprint(-24, -2, -12, 23, 12, 12);
    /** The rig's lowest corner: the gun at the west end of the room. */
    private static final BlockPos RIG = new BlockPos(-20, 0, -2);
    /** Where the Catcher stands in the rig, and where it stands here. */
    private static final BlockPos RIG_CATCHER = new BlockPos(4, 1, 2);
    static final BlockPos CATCHER = new BlockPos(18, 1, 0);

    RailgunExhibit() {
        super("cargo_railgun", 6);
    }

    @Override
    public Footprint bounds() {
        return ROOM;
    }

    @Override
    public List<String> label() {
        return List.of(
                "Cargo Railgun: fires a crate to its Catcher",
                "Use the Sensor Card on the Catcher (east),",
                "then on the gun (west).",
                "Set a creative energy block by each end.",
                "Right-click the gun and put the items in.",
                "Flip the lever by the gun to fire: the crate",
                "lands in the Catcher's slots.");
    }

    @Override
    public List<ItemStack> supplies(ServerLevel level) {
        return List.of(new ItemStack(ModItems.SENSOR_CARD.get()), Supplies.creativeEnergy(2),
                new ItemStack(ModMaterials.RAW_ICE_SHARDS.get(), 64), new ItemStack(ModMaterials.CARBON_FLAKES.get(), 64),
                new ItemStack(ModMaterials.SILICON_GRIT.get(), 64), new ItemStack(ModMaterials.METALLIC_GRAINS.get(), 64));
    }

    @Override
    List<Placed> layout(Site site) {
        java.util.HashMap<BlockPos, net.minecraft.world.level.block.state.BlockState> swap = new java.util.HashMap<>();
        swap.put(RIG_CATCHER, null);
        List<Placed> blocks = new ArrayList<>(RigParts.of(site, "cargo_railgun", RIG, swap));
        blocks.add(new Placed(CATCHER.below(), Blocks.SMOOTH_STONE.defaultBlockState()));
        blocks.add(new Placed(CATCHER, RigParts.stateAt(site, "cargo_railgun", RIG_CATCHER)));
        return blocks;
    }
}
