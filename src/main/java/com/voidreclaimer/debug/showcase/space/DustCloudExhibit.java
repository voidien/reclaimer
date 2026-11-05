package com.voidreclaimer.debug.showcase.space;

import com.voidreclaimer.debug.showcase.Exhibit;
import com.voidreclaimer.debug.showcase.Footprint;
import com.voidreclaimer.debug.showcase.Labels;
import com.voidreclaimer.debug.showcase.Plan;
import com.voidreclaimer.debug.showcase.ShowcaseGrid;
import com.voidreclaimer.debug.showcase.Site;
import com.voidreclaimer.debug.showcase.Wing;
import com.voidreclaimer.display.HoloProjectorBlockEntity;
import com.voidreclaimer.dust.DustCloud;
import com.voidreclaimer.dust.DustField;
import com.voidreclaimer.registry.ModItems;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * The middle of the nearest dust cloud, which is invisible: a lamp marks it and a screen says its kind and density, read from the same
 * {@link DustField} the drag and the dust come from. It stands where the world put the cloud, not at its slot, and falls back to the slot
 * when no cloud is within {@value #REACH} blocks.
 */
public final class DustCloudExhibit implements Exhibit {
    public static final DustCloudExhibit INSTANCE = new DustCloudExhibit();
    /** How far from its slot it looks for a cloud. */
    static final int REACH = 4_000;
    private static final Footprint BOUNDS = new Footprint(-11, -4, -12, 10, 12, 11);
    /** Where the marker stands, and the screen on it. */
    private static final BlockPos MARKER = BlockPos.ZERO;
    private static final BlockPos SCREEN = new BlockPos(0, 1, 0);
    static final String NO_CLOUD = "No dust cloud within " + REACH + " blocks,";

    private DustCloudExhibit() {}

    @Override
    public String id() {
        return "dust_cloud";
    }

    @Override
    public Wing wing() {
        return Wing.SPACE;
    }

    @Override
    public int slot() {
        return 2;
    }

    @Override
    public Footprint bounds() {
        return BOUNDS;
    }

    @Override
    public BlockPos anchor(ServerLevel level, BlockPos slotAnchor) {
        DustField field = DustField.of(level);
        return field == null ? slotAnchor : choose(field, level, slotAnchor).map(cloud -> BlockPos.containing(cloud.center())).orElse(slotAnchor);
    }

    /** {@link #choose(DustField, BlockPos, int, int)} with the room inside {@code level}'s height. */
    private static Optional<DustCloud> choose(DustField field, ServerLevel level, BlockPos from) {
        return choose(field, from, level.getMinBuildHeight() - BOUNDS.minY() + 1, level.getMaxBuildHeight() - BOUNDS.maxY() - 2);
    }

    /**
     * The cloud nearest {@code from} whose middle lies between {@code lowest} and {@code highest} and outside the showcase's own rows, so
     * standing in it clears no other exhibit; empty if none is within {@value #REACH} blocks. Pure, and the same for one world every time.
     */
    static Optional<DustCloud> choose(DustField field, BlockPos from, int lowest, int highest) {
        Vec3 here = Vec3.atCenterOf(from);
        return field.cloudsAround(here, REACH).stream()
                .filter(cloud -> cloud.center().y >= lowest && cloud.center().y <= highest)
                .filter(cloud -> cloud.center().distanceTo(here) <= REACH && !inShowcase(cloud.center()))
                .min(Comparator.comparingDouble((DustCloud cloud) -> cloud.center().distanceToSqr(here))
                        .thenComparingDouble(cloud -> cloud.center().x).thenComparingDouble(cloud -> cloud.center().z));
    }

    /** Whether {@code at} lies among the showcase's rows in a world, with room to spare. */
    static boolean inShowcase(Vec3 at) {
        BlockPos origin = ShowcaseGrid.WORLD.origin();
        int spare = 64;
        int slots = 64;
        return at.x >= origin.getX() - spare && at.x <= origin.getX() + ShowcaseGrid.FIRST_SLOT + ShowcaseGrid.SLOT_PITCH * slots + spare
                && at.z >= origin.getZ() - ShowcaseGrid.HALF_DEPTH - spare
                && at.z <= origin.getZ() + ShowcaseGrid.ROW_PITCH * (Wing.values().length - 1) + ShowcaseGrid.HALF_DEPTH + spare
                && at.y >= origin.getY() - ShowcaseGrid.BELOW - spare && at.y <= origin.getY() + ShowcaseGrid.ABOVE + spare;
    }

    @Override
    public List<String> label() {
        return List.of("A dust cloud: invisible, found by its drag",
                "This stands at the middle of the nearest one",
                "Inside, flying drags and dust gathers itself",
                "The Dust Sensor shows a cloud's extent and",
                "density on the HUD; a Cloud Collector",
                "gathers its dust faster",
                "The screen on the lamp says what this one is");
    }

    @Override
    public List<ItemStack> supplies(ServerLevel level) {
        return List.of(new ItemStack(ModItems.DUST_SENSOR.get()), new ItemStack(ModItems.CLOUD_COLLECTOR.get()));
    }

    @Override
    public void plan(Site site, Plan plan) {
        plan.floor(BOUNDS.maxX(), -BOUNDS.minZ() - 1);
        plan.block(MARKER, Blocks.SEA_LANTERN.defaultBlockState());
        plan.then("say what the cloud is", at -> {
            HoloProjectorBlockEntity holo = Labels.projector(at, at.at(SCREEN));
            holo.setLines(facts(at.level(), at.anchor()));
            holo.setBillboard(true);
        });
    }

    /** What the screen says of the cloud at {@code at}, or that there is none. */
    static List<String> facts(ServerLevel level, BlockPos at) {
        DustField field = DustField.of(level);
        DustField.Sample sample = field == null ? DustField.Sample.NONE : field.sample(Vec3.atCenterOf(at));
        DustCloud cloud = sample.cloud();
        if (cloud == null || !sample.inCloud()) {
            return List.of(NO_CLOUD, "so this stands at its slot instead");
        }
        List<String> lines = new ArrayList<>();
        lines.add("The middle of a " + name(cloud.kind()) + " dust cloud");
        lines.add("Radius " + Math.round(cloud.radius()) + " blocks, at most " + percent(cloud.intensity()) + " dense");
        lines.add("Density here: " + percent(sample.density()));
        lines.add("At " + at.getX() + " " + at.getY() + " " + at.getZ());
        return lines;
    }

    private static String percent(double share) {
        return Math.round(share * 100) + "%";
    }

    /** A dust kind's plain name, from its id: {@code void_reclaimer:metallic} is metallic. */
    static String name(ResourceLocation kind) {
        return kind.getPath().replace('_', ' ').toLowerCase(Locale.ROOT);
    }

    @Override
    public List<String> check(Site site) {
        List<String> problems = new ArrayList<>();
        ServerLevel level = site.level();
        if (!level.getBlockState(site.at(MARKER)).is(Blocks.SEA_LANTERN)) {
            problems.add("no lamp at the cloud's middle");
        }
        List<String> said = level.getBlockEntity(site.at(SCREEN)) instanceof HoloProjectorBlockEntity holo
                ? holo.display().lines().stream().map(line -> line.text()).toList() : null;
        if (said == null || said.isEmpty()) {
            problems.add("no screen on the lamp");
            return problems;
        }
        @Nullable DustField field = DustField.of(level);
        BlockPos anchor = site.anchor();
        boolean inCloud = field != null && field.sample(Vec3.atCenterOf(anchor)).inCloud();
        // It stands at a cloud's middle, or at its slot because none was in reach: from its slot, none still is.
        boolean atMiddle = field != null && field.cloudsAround(Vec3.atCenterOf(anchor), 0).stream()
                .anyMatch(cloud -> BlockPos.containing(cloud.center()).equals(anchor));
        if (field != null && !atMiddle && choose(field, level, anchor).isPresent()) {
            problems.add("it stands at no cloud's middle, yet a cloud lies within " + REACH + " blocks of " + anchor.toShortString());
        }
        if (!inCloud && !said.get(0).equals(NO_CLOUD)) {
            problems.add("it stands outside every cloud, yet its screen says: " + said.get(0));
        }
        if (inCloud && !said.get(0).startsWith("The middle of a")) {
            problems.add("it stands in a cloud, yet its screen says: " + said.get(0));
        }
        return problems;
    }
}
