package com.voidreclaimer.debug.showcase.factory;

import com.voidreclaimer.debug.showcase.Placed;
import com.voidreclaimer.debug.showcase.Plan;
import com.voidreclaimer.debug.showcase.Site;
import com.voidreclaimer.display.HoloProjectorBlockEntity;
import com.voidreclaimer.registry.ModBlocks;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A machine exhibit built from a Ponder rig ({@code tools/ponder_structures.py}), with some of its blocks swapped and a few added: a
 * hopper and chest that feed it, as items don't fall in deep space, a pump, a projector. Places are from the rig's lowest corner.
 */
final class RigExhibit extends FactoryExhibit {
    private final String rig;
    private final List<String> label;
    private final Function<Site, Map<BlockPos, BlockState>> swap;
    private final Function<Site, List<Placed>> extra;
    private final Function<ServerLevel, List<ItemStack>> supplies;
    private final BiConsumer<Site, Plan> finish;

    RigExhibit(String id, int slot, String rig, List<String> label, Function<Site, Map<BlockPos, BlockState>> swap, Function<Site, List<Placed>> extra,
               Function<ServerLevel, List<ItemStack>> supplies, BiConsumer<Site, Plan> finish) {
        super(id, slot);
        this.rig = rig;
        this.label = List.copyOf(label);
        this.swap = swap;
        this.extra = extra;
        this.supplies = supplies;
        this.finish = finish;
    }

    /** The rig as it is, with {@code extra} beside it. */
    RigExhibit(String id, int slot, String rig, List<String> label, Function<Site, List<Placed>> extra, Function<ServerLevel, List<ItemStack>> supplies) {
        this(id, slot, rig, label, site -> Map.of(), extra, supplies, (site, plan) -> {});
    }

    @Override
    public List<String> label() {
        return label;
    }

    @Override
    public List<ItemStack> supplies(ServerLevel level) {
        return supplies.apply(level);
    }

    @Override
    List<Placed> layout(Site site) {
        List<Placed> blocks = new ArrayList<>(RigParts.of(site, rig, CORNER, swap.apply(site)));
        for (Placed placed : extra.apply(site)) {
            blocks.add(new Placed(CORNER.offset(placed.at()), placed.state(), placed.tag()));
        }
        return blocks;
    }

    @Override
    void finish(Site site, Plan plan) {
        finish.accept(site, plan);
    }

    /** No blocks beside the rig. */
    static List<Placed> none(Site site) {
        return List.of();
    }

    /** A hopper at {@code at} pointing {@code facing}, under a chest it empties: how a visitor feeds a machine in deep space. */
    static List<Placed> feeder(BlockPos at, Direction facing) {
        return List.of(new Placed(at, Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, facing)),
                new Placed(at.above(), Blocks.CHEST.defaultBlockState()));
    }

    /** A Holo Projector at {@code at}, set by {@link #readout} once it stands. */
    static Placed projector(BlockPos at) {
        return new Placed(at, ModBlocks.HOLO_PROJECTOR.get().defaultBlockState());
    }

    /** Sets the projector at {@code at} from the rig's corner to show a readout of the machine nearest it. */
    static void readout(Site site, Plan plan, BlockPos at, String source) {
        plan.then("set its projector to " + source, here -> {
            if (here.level().getBlockEntity(here.at(CORNER.offset(at))) instanceof HoloProjectorBlockEntity holo) {
                holo.setSource(com.voidreclaimer.VoidReclaimer.id(source));
                holo.setBillboard(true);
            }
        });
    }
}
