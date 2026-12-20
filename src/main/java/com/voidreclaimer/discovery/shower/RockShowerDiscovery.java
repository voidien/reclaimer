package com.voidreclaimer.discovery.shower;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.discovery.Discovery;
import com.voidreclaimer.api.discovery.DiscoveryRun;
import com.voidreclaimer.api.discovery.DiscoveryType;
import com.voidreclaimer.asteroid.DriftingRocks;
import com.voidreclaimer.discovery.BuiltinDiscoveryTypes;
import com.voidreclaimer.discovery.DiscoveryTicker;
import com.voidreclaimer.discovery.RockBodies;
import com.voidreclaimer.discovery.comet.CometHead;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModCodecs;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * The {@code rock_shower} type (docs/design/world-and-dust.md, "Exploration: discoveries", item 9): a handful of small rocks that drift
 * past the run's spot side by side ({@link ShowerPlan}, worked out again from the run, so only the rocks' ship ids are saved). Each rock
 * forms where its line is now once a player who may see the shower is within {@code approach} of it, as a comet's head does: a rough ball
 * ({@link CometHead#blob}) of {@code rock} with about {@code ore_share} of its blocks one ore of the block tag {@code ores}, lifted into a
 * Sable body named {@link #NAME} at its line's velocity. When the run is over each rock with nobody within {@code keep_within} (and no Mag
 * Clamp on it) is removed; the others stay as drifting rocks. A rock Sable has put away with its chunk then is kept as a drifting rock when
 * it loads again ({@link RockBodies#finishOrphans}).
 *
 * @param countMin   the fewest rocks
 * @param countMax   the most rocks
 * @param radiusMin  the smallest rock's radius in blocks
 * @param radiusMax  the largest rock's radius
 * @param rock       the block a rock is made of (an id no mod has gives the silicate rock)
 * @param ores       the block tag its ore comes from, one kind a rock
 * @param oreShare   about this share of a rock's blocks is ore
 * @param distance   how far upstream of the spot the rocks start
 * @param spread     how far from the way's line through the spot they start
 * @param speed      blocks a second
 * @param approach   how near a player who may see the shower comes to a rock's place for it to form
 * @param keepWithin how near a player is to a rock, when the run is over, for it to stay
 */
public record RockShowerDiscovery(int countMin, int countMax, double radiusMin, double radiusMax, ResourceLocation rock, TagKey<Block> ores,
                                  double oreShare, double distance, double spread, double speed, double approach, double keepWithin)
        implements DiscoveryType.Settings {
    /** The name a shower's rock goes by, as a ship, until the run is over. */
    public static final String NAME = "void_reclaimer:shower_rock";
    /** A rock's fastest tumble, in radians a second: a drifting rock's. */
    static final double MOST_TUMBLE = DriftingRocks.MOST_TUMBLE;
    static final String ROCKS = "rocks";
    private static final long TUMBLE_SALT = 0x70_3B1E_5L;
    private static final Codec<TagKey<Block>> BLOCK_TAG = ModCodecs.ID.xmap(id -> TagKey.create(Registries.BLOCK, id), TagKey::location);

    public static final RockShowerDiscovery DEFAULTS = new RockShowerDiscovery(6, 12, 1.5, 3.0, VoidReclaimer.id("asteroid_silicate"),
            TagKey.create(Registries.BLOCK, VoidReclaimer.id("asteroid_ores")), 0.15, 96, 32, 2.0, 160, 128);

    public static final MapCodec<RockShowerDiscovery> CODEC = RecordCodecBuilder.<RockShowerDiscovery>mapCodec(instance -> instance.group(
            Codec.intRange(0, 64).optionalFieldOf("count_min", DEFAULTS.countMin).forGetter(RockShowerDiscovery::countMin),
            Codec.intRange(0, 64).optionalFieldOf("count_max", DEFAULTS.countMax).forGetter(RockShowerDiscovery::countMax),
            Codec.doubleRange(1, 8).optionalFieldOf("radius_min", DEFAULTS.radiusMin).forGetter(RockShowerDiscovery::radiusMin),
            Codec.doubleRange(1, 8).optionalFieldOf("radius_max", DEFAULTS.radiusMax).forGetter(RockShowerDiscovery::radiusMax),
            ModCodecs.ID.optionalFieldOf("rock", DEFAULTS.rock).forGetter(RockShowerDiscovery::rock),
            BLOCK_TAG.optionalFieldOf("ores", DEFAULTS.ores).forGetter(RockShowerDiscovery::ores),
            Codec.doubleRange(0, 1).optionalFieldOf("ore_share", DEFAULTS.oreShare).forGetter(RockShowerDiscovery::oreShare),
            Codec.doubleRange(0, 1024).optionalFieldOf("distance", DEFAULTS.distance).forGetter(RockShowerDiscovery::distance),
            Codec.doubleRange(0, 512).optionalFieldOf("spread", DEFAULTS.spread).forGetter(RockShowerDiscovery::spread),
            Codec.doubleRange(0.01, 1000).optionalFieldOf("speed", DEFAULTS.speed).forGetter(RockShowerDiscovery::speed),
            Codec.doubleRange(1, 1024).optionalFieldOf("approach", DEFAULTS.approach).forGetter(RockShowerDiscovery::approach),
            Codec.doubleRange(0, 1024).optionalFieldOf("keep_within", DEFAULTS.keepWithin).forGetter(RockShowerDiscovery::keepWithin)
    ).apply(instance, RockShowerDiscovery::new)).validate(RockShowerDiscovery::check);

    private static DataResult<RockShowerDiscovery> check(RockShowerDiscovery shower) {
        if (shower.countMax < shower.countMin) {
            return DataResult.error(() -> "a rock shower's count_max " + shower.countMax + " is below its count_min " + shower.countMin);
        }
        if (shower.radiusMax < shower.radiusMin) {
            return DataResult.error(() -> "a rock shower's radius_max " + shower.radiusMax + " is below its radius_min " + shower.radiusMin);
        }
        return DataResult.success(shower);
    }

    @Override
    public DiscoveryType type() {
        return BuiltinDiscoveryTypes.ROCK_SHOWER.get();
    }

    /** The run's rocks, worked out again from the run. */
    public List<ShowerPlan.Rock> plan(DiscoveryRun run) {
        return ShowerPlan.plan(run.spot(), run.seed(), countMin, countMax, radiusMin, radiusMax, distance, spread, speed, run.startTick());
    }

    @Override
    public CompoundTag start(ServerLevel level, DiscoveryRun run, Discovery entry, RandomSource random) {
        CompoundTag state = new CompoundTag();
        form(level, run.withState(state), entry);
        return state;
    }

    @Override
    public void second(ServerLevel level, DiscoveryRun run, Discovery entry) {
        form(level, run, entry);
    }

    /** Forms each rock not yet made whose place now a player who may see the shower is near. */
    private void form(ServerLevel level, DiscoveryRun run, Discovery entry) {
        CompoundTag made = run.state().getCompound(ROCKS);
        List<ShowerPlan.Rock> rocks = plan(run);
        long now = level.getGameTime();
        List<Vec3> eligible = DiscoveryTicker.eligible(level, entry).stream().map(Entity::position).toList();
        List<Vec3> everyone = RockBodies.everyone(level);
        BlockState stone = BuiltInRegistries.BLOCK.getOptional(rock).orElse(ModBlocks.ASTEROID_SILICATE.get()).defaultBlockState();
        List<Holder<Block>> kinds = new ArrayList<>();
        BuiltInRegistries.BLOCK.getTag(ores).ifPresent(set -> set.forEach(kinds::add));
        boolean changed = false;
        for (int i = 0; i < rocks.size(); i++) {
            String key = Integer.toString(i);
            if (made.hasUUID(key)) {
                continue;
            }
            ShowerPlan.Rock rock = rocks.get(i);
            Vec3 point = rock.at(now);
            if (!CometHead.forms(point, eligible, everyone, approach, rock.radius())) {
                continue;
            }
            int kind = ShowerPlan.oreKind(rock.seed(), kinds.size());
            BlockState ore = kind < 0 ? stone : kinds.get(kind).value().defaultBlockState();
            ServerSubLevel ship = RockBodies.form(level, BlockPos.containing(point), CometHead.blob(rock.radius(), rock.seed()),
                    offset -> ShowerPlan.ore(offset, rock.seed(), oreShare) ? ore : stone,
                    RockBodies.motion(rock.velocity().scale(20.0), rock.seed() ^ TUMBLE_SALT, MOST_TUMBLE), NAME);
            if (ship != null) {
                made.putUUID(key, ship.getUniqueId());
                changed = true;
            }
        }
        if (changed) {
            run.state().put(ROCKS, made);
        }
    }

    /** The run's rocks that formed and are loaded here now. */
    public static List<ServerSubLevel> rocks(ServerLevel level, DiscoveryRun run) {
        CompoundTag made = run.state().getCompound(ROCKS);
        List<ServerSubLevel> out = new ArrayList<>();
        for (String key : made.getAllKeys()) {
            if (made.hasUUID(key)) {
                ServerSubLevel ship = RockBodies.find(level, made.getUUID(key));
                if (ship != null) {
                    out.add(ship);
                }
            }
        }
        return out;
    }

    /** The middle of the rocks that formed and are loaded, else of where the rocks' lines are now. */
    @Override
    public Vec3 where(ServerLevel level, DiscoveryRun run, Discovery entry) {
        List<Vec3> points = new ArrayList<>(rocks(level, run).stream().map(RockBodies::position).toList());
        if (points.isEmpty()) {
            long now = level.getGameTime();
            plan(run).forEach(rock -> points.add(rock.at(now)));
        }
        return middle(points, run.spot());
    }

    static Vec3 middle(List<Vec3> points, Vec3 otherwise) {
        if (points.isEmpty()) {
            return otherwise;
        }
        Vec3 sum = Vec3.ZERO;
        for (Vec3 point : points) {
            sum = sum.add(point);
        }
        return sum.scale(1.0 / points.size());
    }

    @Override
    public void end(ServerLevel level, DiscoveryRun run, Discovery entry) {
        CompoundTag made = run.state().getCompound(ROCKS);
        for (String key : made.getAllKeys()) {
            if (!made.hasUUID(key)) {
                continue;
            }
            ServerSubLevel ship = RockBodies.find(level, made.getUUID(key));
            if (ship != null) {
                RockBodies.finish(level, ship, keepWithin);
            } else {
                RockBodies.orphan(level, made.getUUID(key)); // Put away with its chunk: kept as a drifting rock when it loads.
            }
        }
    }
}
