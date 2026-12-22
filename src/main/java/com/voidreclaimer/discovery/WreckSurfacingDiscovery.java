package com.voidreclaimer.discovery;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.api.discovery.Discovery;
import com.voidreclaimer.api.discovery.DiscoveryRun;
import com.voidreclaimer.api.discovery.DiscoveryType;
import com.voidreclaimer.dust.DustField;
import com.voidreclaimer.registry.ModCodecs;
import com.voidreclaimer.relic.Relics;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * The {@code wreck_surfacing} type (exploration plan, item 9): a relic wreck hidden in a dust cloud comes to light as the cloud thins. The
 * run's spot is the centre of the nearest cloud within {@code search} blocks of a player (where the player was, with none). As it starts it
 * picks its design as a rogue wreck does ({@link RogueWreckDiscovery#choose}); once an eligible player is within {@code build_distance} of
 * the spot, and every block of the wreck would land on air in a loaded chunk, the wreck is built there (or, with rock in the way, at the
 * nearest of {@link #places} with room) with its loot and lifted into a Sable
 * body named {@link #NAME} that does not move, so it stays after the run as any rogue wreck does and the Relic Scanner hears it. While the
 * run lasts the cloud thins round the spot ({@link WreckSurfacings}), read from the level's synced discoveries on both sides.
 *
 * @param radius        how far from the spot the cloud thins, in blocks; nothing at this distance
 * @param thinTo        what the cloud's density is multiplied by at the spot, at the thinning's deepest
 * @param rampSeconds   how long the cloud takes to thin at the start, and to come back at the end
 * @param search        how far from the player the cloud may be
 * @param buildDistance how near a player must be to the spot for the wreck to be built
 * @param mostLength    the longest design that may surface, by its shape's {@code max_length}
 * @param design        the one design it surfaces as, else any short enough
 */
public record WreckSurfacingDiscovery(double radius, double thinTo, int rampSeconds, double search, double buildDistance, int mostLength,
                                      Optional<ResourceLocation> design) implements DiscoveryType.Settings, WreckRun {
    /** The name of a surfaced wreck's Sable body. */
    public static final String NAME = "void_reclaimer:surfaced_wreck";
    /** The state's key for how many of {@link #places} have been found blocked so far. */
    static final String BLOCKED = "blocked";
    public static final WreckSurfacingDiscovery DEFAULT = new WreckSurfacingDiscovery(96.0, 0.3, 300, 512.0, 160.0, 40, Optional.empty());

    public static final MapCodec<WreckSurfacingDiscovery> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.doubleRange(1.0, 4096.0).optionalFieldOf("radius", DEFAULT.radius()).forGetter(WreckSurfacingDiscovery::radius),
            Codec.doubleRange(0.0, 1.0).optionalFieldOf("thin_to", DEFAULT.thinTo()).forGetter(WreckSurfacingDiscovery::thinTo),
            Codec.intRange(0, 86_400).optionalFieldOf("ramp_seconds", DEFAULT.rampSeconds()).forGetter(WreckSurfacingDiscovery::rampSeconds),
            Codec.doubleRange(0.0, 4096.0).optionalFieldOf("search", DEFAULT.search()).forGetter(WreckSurfacingDiscovery::search),
            Codec.doubleRange(1.0, 10_000.0).optionalFieldOf("build_distance", DEFAULT.buildDistance()).forGetter(WreckSurfacingDiscovery::buildDistance),
            Codec.intRange(1, 512).optionalFieldOf("most_length", DEFAULT.mostLength()).forGetter(WreckSurfacingDiscovery::mostLength),
            ModCodecs.ID.optionalFieldOf("design").forGetter(WreckSurfacingDiscovery::design)
    ).apply(instance, WreckSurfacingDiscovery::new));

    @Override
    public DiscoveryType type() {
        return BuiltinDiscoveryTypes.WRECK_SURFACING.get();
    }

    @Override
    public String bodyName() {
        return NAME;
    }

    /** The centre of the nearest cloud within {@code search} of {@code near}, or {@code near} itself with none (or no dust here). */
    @Override
    public Vec3 spot(ServerLevel level, Vec3 near, RandomSource random) {
        DustField field = DustField.of(level);
        if (field == null || search <= 0.0) {
            return near;
        }
        return field.sight(near, search, false).map(DustField.Sighting::centre).orElse(near);
    }

    @Override
    public CompoundTag start(ServerLevel level, DiscoveryRun run, Discovery entry, RandomSource random) {
        return RogueWreckDiscovery.startState(level, run, design, mostLength);
    }

    @Override
    public Vec3 where(ServerLevel level, DiscoveryRun run, Discovery entry) {
        ServerSubLevel body = RogueWreckDiscovery.body(level, run);
        return body != null ? com.voidreclaimer.asteroid.DriftingRocks.where(body) : run.spot();
    }

    @Override
    public void second(ServerLevel level, DiscoveryRun run, Discovery entry) {
        if (run.state().hasUUID(RogueWreckDiscovery.BODY)) {
            return;
        }
        Relics.Entry chosen = RogueWreckDiscovery.designOf(level, run);
        if (chosen == null || !RogueWreckDiscovery.near(run.spot(),
                DiscoveryTicker.eligible(level, entry).stream().map(ServerPlayer::position).toList(), buildDistance)) {
            return;
        }
        List<Vec3> places = places(run.spot(), radius);
        int blocked = run.state().getInt(BLOCKED);
        BlockPos at = BlockPos.containing(places.get(Math.floorMod(blocked, places.size())));
        int reach = chosen.design().shape().maxLength();
        // One place a second, and none counted as blocked while its chunks are not loaded: the player is still on the way.
        if (!level.hasChunksAt(at.getX() - reach, at.getZ() - reach, at.getX() + reach, at.getZ() + reach)) {
            return;
        }
        ServerSubLevel body = RogueWreckDiscovery.build(level, run.seed(), chosen, at, Vec3.ZERO, NAME);
        if (body != null) {
            run.state().putUUID(RogueWreckDiscovery.BODY, body.getUniqueId());
        } else {
            run.state().putInt(BLOCKED, blocked + 1);
        }
    }

    /**
     * Where a surfacing at {@code spot} may put its wreck, nearest first: the spot, then a quarter, a half and three quarters of
     * {@code radius} from it along each axis, so it is still where the cloud thins. The spot never moves, and rocks stand in clouds: with
     * the spot alone, one rock there meant a surfacing the scanner heard and no wreck, for the whole run (surfacing-finds-room).
     */
    static List<Vec3> places(Vec3 spot, double radius) {
        List<Vec3> places = new ArrayList<>();
        places.add(spot);
        for (int quarter = 1; quarter <= 3; quarter++) {
            for (Direction side : Direction.values()) {
                places.add(spot.add(Vec3.atLowerCornerOf(side.getNormal()).scale(radius * quarter / 4.0)));
            }
        }
        return places;
    }
}
