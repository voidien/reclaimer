package com.voidreclaimer.debug.showcase.factory;

import com.voidreclaimer.debug.showcase.Placed;
import com.voidreclaimer.debug.showcase.Site;
import com.voidreclaimer.debug.showcase.Supplies;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModMaterials;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.core.Direction;

/**
 * The Steam Turbine (2026-11-08): on two shafts to a stressometer, as the trackers of {@link SolarExhibit} are, with a chest over a
 * hopper feeding it. Idle until a visitor puts the ice and Carbon Flakes from the supply chest into the chest on top.
 */
final class SteamTurbineExhibit extends FactoryExhibit {
    static final BlockPos TURBINE = new BlockPos(-3, 0, 0);

    SteamTurbineExhibit() {
        super("steam_turbine", 19);
    }

    @Override
    public List<String> label() {
        return List.of(
                "Steam Turbine: rotation from ice and fuel",
                "Put the ice and Carbon Flakes from the",
                "supply chest in the chest on top: the",
                "hopper feeds both. It melts the ice and",
                "burns the flakes to boil it: 64 RPM and",
                "4,096 SU while it boils.",
                "The stressometer reads it; goggles show",
                "its water and fuel.");
    }

    @Override
    public List<ItemStack> supplies(ServerLevel level) {
        return List.of(new ItemStack(ModMaterials.RAW_ICE_SHARDS.get(), 64), new ItemStack(ModMaterials.CARBON_FLAKES.get(), 32),
                Supplies.of("create:goggles", 1));
    }

    @Override
    List<Placed> layout(Site site) {
        List<Placed> blocks = new ArrayList<>();
        SolarExhibit.line(blocks, TURBINE, ModBlocks.STEAM_TURBINE.get());
        blocks.add(new Placed(TURBINE.above(), Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.DOWN)));
        blocks.add(new Placed(TURBINE.above(2), Blocks.CHEST.defaultBlockState()));
        return blocks;
    }
}
