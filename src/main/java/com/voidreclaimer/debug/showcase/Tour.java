package com.voidreclaimer.debug.showcase;

import com.voidreclaimer.debug.TestScenes;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import javax.annotation.Nullable;
import com.voidreclaimer.VoidReclaimer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Getting about the showcase: to an exhibit, or the next or last one in the catalog's order from the one the player is nearest. */
public final class Tour {
    /** The framed view looks from the north and a little east, down at the exhibit. */
    static final float FRAME_YAW = 25f;
    static final float FRAME_PITCH = 25f;

    private Tour() {}

    /** The exhibit nearest {@code player} in their dimension, by where it was built (or would be); the hub if none is. */
    public static Exhibit nearest(ServerPlayer player) {
        return Showcase.all().stream().filter(exhibit -> exhibit.dimension() == player.level().dimension())
                .min(Comparator.comparingDouble(exhibit -> {
                    Site site = site(player, exhibit);
                    return site == null ? Double.MAX_VALUE : site.anchor().distSqr(player.blockPosition());
                }))
                .orElse(HubExhibit.INSTANCE);
    }

    /** The exhibit {@code step} after the nearest in catalog order, wrapping round. */
    public static Exhibit step(ServerPlayer player, int step) {
        List<Exhibit> all = Showcase.all();
        int at = all.indexOf(nearest(player));
        return all.get(Math.floorMod(at + step, all.size()));
    }

    /** The colour a gallery's projector names the piece last asked about in ({@code showcase what}). */
    public static final int WHAT_LIT = 0xFFD54A;

    /** How far {@code showcase what} looks. */
    public static final double WHAT_REACH = 32;

    /** What {@code showcase what} tells the player: a name, or why there is none. */
    public record Answer(boolean named, String text) {}

    /**
     * The block {@code player} looks at, within {@link #WHAT_REACH}: what the exhibit whose room it is in calls it, lit on that exhibit's
     * label ({@link Exhibit#what}). {@code siteOf} says where each exhibit stands (null: nowhere).
     */
    public static Answer what(ServerPlayer player, Function<Exhibit, Site> siteOf) {
        HitResult hit = player.pick(WHAT_REACH, 1f, false);
        if (!(hit instanceof BlockHitResult block) || hit.getType() != HitResult.Type.BLOCK) {
            return new Answer(false, "look at a block on show, within " + (int) WHAT_REACH + " blocks");
        }
        BlockPos at = block.getBlockPos();
        for (Exhibit exhibit : Showcase.all()) {
            if (exhibit.dimension() != player.level().dimension()) {
                continue;
            }
            Site site = siteOf.apply(exhibit);
            if (site == null || site.level() != player.level() || !site.bounds().isInside(at)) {
                continue;
            }
            return exhibit.what(site, at)
                    .map(name -> new Answer(true, name + " (" + exhibit.id() + ", lit on its label)"))
                    .orElseGet(() -> new Answer(false, "the " + exhibit.id() + " exhibit names nothing at " + at.toShortString()
                            + "; showcase tour " + exhibit.id() + " reads its label"));
        }
        return new Answer(false, "no exhibit stands at " + at.toShortString());
    }

    /** Where {@code exhibit} stands for {@code player}: where it was built if it was, else where it would be. */
    @Nullable
    public static Site site(ServerPlayer player, Exhibit exhibit) {
        return site(player.getServer(), exhibit, player.getUUID());
    }

    /** Where {@code exhibit} stands: where it was built if it was, else where it would be. */
    @Nullable
    public static Site site(net.minecraft.server.MinecraftServer server, Exhibit exhibit, @Nullable java.util.UUID owner) {
        Optional<ShowcaseState.Built> built = ShowcaseState.of(server).of(exhibit.id());
        Site planned = Showcase.site(server, exhibit, ShowcaseGrid.WORLD, owner, Set.of());
        if (planned == null) {
            return null;
        }
        return built.map(b -> new Site(planned.level(), b.anchor(), exhibit, owner, Set.of())).orElse(planned);
    }

    /** Where to see {@code site}'s exhibit from: its own view if it chose one, else one framed round what it built. */
    public static TestScenes.View view(Site site) {
        if (choosesItsView(site.exhibit())) {
            return site.exhibit().view(site);
        }
        return frame(site).map(Tour::framed).orElseGet(() -> site.exhibit().view(site));
    }

    private static boolean choosesItsView(Exhibit exhibit) {
        try {
            return exhibit.getClass().getMethod("view", Site.class).getDeclaringClass() != Exhibit.class;
        } catch (NoSuchMethodException e) {
            return false;
        }
    }

    /**
     * The box round what an exhibit built: its blocks above its floor (not the label and chest at its front), its entities and its
     * ships. Empty if it built nothing there.
     */
    public static Optional<AABB> frame(Site site) {
        ServerLevel level = site.level();
        BoundingBox room = site.bounds();
        int front = site.anchor().getZ() + site.exhibit().bounds().minZ() + 3;
        double[] min = {Double.MAX_VALUE, Double.MAX_VALUE, Double.MAX_VALUE};
        double[] max = {-Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE};
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int cx = room.minX() >> 4; cx <= room.maxX() >> 4; cx++) {
            for (int cz = room.minZ() >> 4; cz <= room.maxZ() >> 4; cz++) {
                LevelChunk chunk = level.getChunk(cx, cz);
                for (int sy = Math.max(room.minY(), site.anchor().getY()) >> 4; sy <= room.maxY() >> 4; sy++) {
                    int index = level.getSectionIndexFromSectionY(sy);
                    if (index < 0 || index >= chunk.getSections().length || chunk.getSection(index).hasOnlyAir()) {
                        continue;
                    }
                    for (int i = 0; i < 4096; i++) {
                        at.set((cx << 4) + (i & 15), (sy << 4) + (i >> 8 & 15), (cz << 4) + (i >> 4 & 15));
                        if (room.isInside(at) && at.getY() >= site.anchor().getY() && at.getZ() > front && !level.getBlockState(at).isAir()) {
                            grow(min, max, new AABB(at));
                        }
                    }
                }
            }
        }
        for (Entity entity : level.getEntitiesOfClass(Entity.class, AABB.of(room), e -> e.getTags().contains(Plan.TAG))) {
            grow(min, max, entity.getBoundingBox());
        }
        String name = ShowcaseBuilder.SHIP_PREFIX + site.exhibit().id();
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container != null) {
            for (Object any : container.getAllSubLevels()) {
                if (any instanceof ServerSubLevel ship && !ship.isRemoved() && ship.getName() != null
                        && (ship.getName().equals(name) || ship.getName().startsWith(name + " "))) {
                    for (BlockPos block : com.voidreclaimer.station.StationAssembly.blocksOf(level, ship)) {
                        Vec3 worldAt = ship.logicalPose().transformPosition(Vec3.atCenterOf(block));
                        grow(min, max, new AABB(worldAt, worldAt).inflate(0.5));
                    }
                }
            }
        }
        if (min[0] > max[0]) {
            return Optional.empty();
        }
        return Optional.of(new AABB(min[0], min[1], min[2], max[0], max[1], max[2]));
    }

    private static void grow(double[] min, double[] max, AABB box) {
        min[0] = Math.min(min[0], box.minX);
        min[1] = Math.min(min[1], box.minY);
        min[2] = Math.min(min[2], box.minZ);
        max[0] = Math.max(max[0], box.maxX);
        max[1] = Math.max(max[1], box.maxY);
        max[2] = Math.max(max[2], box.maxZ);
    }

    /** A camera that fits {@code box}: from the north and a little east, looking down at its middle. */
    static TestScenes.View framed(AABB box) {
        Vec3 centre = box.getCenter();
        double radius = 0.5 * Math.sqrt(box.getXsize() * box.getXsize() + box.getYsize() * box.getYsize() + box.getZsize() * box.getZsize());
        double distance = Math.max(8.0, radius * 1.5 + 3.0);
        float yaw = FRAME_YAW;
        float pitch = FRAME_PITCH;
        double yawRad = Math.toRadians(yaw);
        double pitchRad = Math.toRadians(pitch);
        Vec3 forward = new Vec3(-Math.sin(yawRad) * Math.cos(pitchRad), -Math.sin(pitchRad), Math.cos(yawRad) * Math.cos(pitchRad));
        Vec3 eye = centre.subtract(forward.scale(distance));
        // The view's place is where the player stands: their eyes are 1.6 above it at most, little at a body's size.
        return new TestScenes.View(eye, yaw, pitch);
    }

    /** Takes {@code player} to {@code exhibit}'s view and reads them its label. False if its level isn't there. */
    public static boolean go(ServerPlayer player, Exhibit exhibit) {
        Site site = site(player, exhibit);
        if (site == null) {
            return false;
        }
        TestScenes.View view = view(site);
        VoidReclaimer.LOGGER.info(String.format(java.util.Locale.ROOT, "Showcase view %s: %.1f %.1f %.1f %.0f %.0f", exhibit.id(), view.at().x, view.at().y,
                view.at().z, view.yaw(), view.pitch()));
        ServerLevel level = site.level();
        player.teleportTo(level, view.at().x, view.at().y, view.at().z, view.yaw(), view.pitch());
        boolean built = ShowcaseState.of(player.getServer()).of(exhibit.id()).isPresent();
        player.sendSystemMessage(Component.literal("Showcase: " + exhibit.id() + " (" + exhibit.wing().title() + ")" + (built ? "" : ", not built yet")));
        for (String line : exhibit.label()) {
            player.sendSystemMessage(Component.literal("  " + line));
        }
        return true;
    }
}
