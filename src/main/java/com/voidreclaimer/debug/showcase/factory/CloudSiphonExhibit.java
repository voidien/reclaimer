package com.voidreclaimer.debug.showcase.factory;

import com.voidreclaimer.Config;
import com.voidreclaimer.debug.showcase.Placed;
import com.voidreclaimer.debug.showcase.Plan;
import com.voidreclaimer.debug.showcase.ShowcaseGrid;
import com.voidreclaimer.debug.showcase.Site;
import com.voidreclaimer.debug.showcase.Wing;
import com.voidreclaimer.display.HoloProjectorBlockEntity;
import com.voidreclaimer.dust.DustField;
import com.voidreclaimer.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * The Cloud Siphon, built inside the nearest dense dust cloud ({@link DenseSpot}) rather than in its slot, since out of a cloud it makes
 * nothing: away from the cloud's middle, where the deep space wing's {@code dust_cloud} stands, and outside the showcase's rows, as that
 * exhibit keeps out of them too. With no dense cloud in reach it stands in its slot, and its projector says so.
 */
final class CloudSiphonExhibit extends FactoryExhibit {
    /** How far from its slot it looks for a cloud. */
    static final double REACH = 3_000;
    /** The siphon in its rig, and the projector beside the rig, from the rig's corner. */
    private static final BlockPos SIPHON = new BlockPos(2, 2, 2);
    private static final BlockPos PROJECTOR = new BlockPos(5, 0, 2);

    CloudSiphonExhibit() {
        super("cloud_siphon", 2);
    }

    @Override
    public BlockPos anchor(ServerLevel level, BlockPos slotAnchor) {
        return spot(level, slotAnchor).map(at -> at.subtract(CORNER.offset(SIPHON))).orElse(slotAnchor);
    }

    /** Where the siphon itself goes: the densest spot of the nearest dense cloud, if one is in reach. */
    static Optional<BlockPos> spot(ServerLevel level, BlockPos slotAnchor) {
        DustField field = DustField.of(level);
        if (field == null) {
            return Optional.empty();
        }
        // Room for the exhibit below and above the siphon, whatever the level's height.
        int minY = level.getMinBuildHeight() - ROOM.minY() + SIPHON.getY() + 1;
        int maxY = level.getMaxBuildHeight() - ROOM.maxY() + SIPHON.getY() - 1;
        return DenseSpot.find(field, Vec3.atCenterOf(slotAnchor), REACH, Config.SIPHON_MIN_DENSITY.get(), minY, maxY, CloudSiphonExhibit::inShowcase);
    }

    /** Whether the siphon at {@code at} would stand among the showcase's rows in a world, where its room would clear other exhibits. */
    static boolean inShowcase(BlockPos at) {
        BlockPos origin = ShowcaseGrid.WORLD.origin();
        int spare = 64;
        return at.getX() >= origin.getX() - spare && at.getX() <= origin.getX() + ShowcaseGrid.FIRST_SLOT + ShowcaseGrid.SLOT_PITCH * 64 + spare
                && at.getZ() >= origin.getZ() - ShowcaseGrid.HALF_DEPTH - spare
                && at.getZ() <= origin.getZ() + ShowcaseGrid.ROW_PITCH * (Wing.values().length - 1) + ShowcaseGrid.HALF_DEPTH + spare
                && at.getY() >= origin.getY() - ShowcaseGrid.BELOW - spare && at.getY() <= origin.getY() + ShowcaseGrid.ABOVE + spare;
    }

    @Override
    public List<String> label() {
        return List.of(
                "Cloud Siphon: a dust cloud into raw items",
                "It stands in the dense cloud nearest its slot;",
                "the projector beside it reads it.",
                "Scroll the creative motor up to 64 RPM",
                "Raw items come out into the chest below it.",
                "Fit the chest's Dust Sensor to see the cloud.");
    }

    @Override
    public List<ItemStack> supplies(ServerLevel level) {
        return List.of(new ItemStack(ModItems.DUST_SENSOR.get()));
    }

    @Override
    List<Placed> layout(Site site) {
        List<Placed> blocks = new ArrayList<>(RigParts.of(site, "cloud_siphon", CORNER));
        blocks.add(RigExhibit.projector(CORNER.offset(PROJECTOR)));
        return blocks;
    }

    @Override
    void finish(Site site, Plan plan) {
        plan.then("set its projector", here -> {
            if (!(here.level().getBlockEntity(here.at(CORNER.offset(PROJECTOR))) instanceof HoloProjectorBlockEntity holo)) {
                return;
            }
            holo.setBillboard(true);
            if (inCloud(here)) {
                holo.setSource(com.voidreclaimer.VoidReclaimer.id("siphon"));
            } else {
                holo.setLines(List.of("No dense dust cloud in reach:", "this siphon makes nothing here."));
            }
        });
    }

    /** Whether the siphon stands where a cloud is dense enough for it. */
    private static boolean inCloud(Site site) {
        DustField field = DustField.of(site.level());
        return field != null && field.sample(Vec3.atCenterOf(site.at(CORNER.offset(SIPHON)))).density() >= Config.SIPHON_MIN_DENSITY.get();
    }

    @Override
    List<String> problems(Site site) {
        return inCloud(site) ? List.of() : List.of("the siphon has no dense cloud here, at " + site.at(CORNER.offset(SIPHON)).toShortString());
    }
}
