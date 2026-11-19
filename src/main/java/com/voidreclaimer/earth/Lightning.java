package com.voidreclaimer.earth;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.blockwear.BlockWearStage;
import com.voidreclaimer.api.event.LightningStrikeEvent;
import com.voidreclaimer.api.event.LightningStrikeEvent.Target;
import com.voidreclaimer.body.BodyBoxes;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BoxCollision;
import com.voidreclaimer.body.Wear;
import com.voidreclaimer.energy.Energy;
import com.voidreclaimer.energy.EnergyData;
import com.voidreclaimer.monolith.MonolithList;
import com.voidreclaimer.monolith.Monoliths;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.shield.Pylons;
import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.companion.SubLevelAccess;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import dev.ryanhcode.sable.companion.math.BoundingBox3dc;
import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.block.LightningRodBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Vector3d;

/**
 * Lightning in a Thunderstorm on ruined Earth (build order step 8; the Lightning Calls page, every row answered as recommended on
 * 2026-11-19). The storm is a space weather kind, {@code thunderstorm.json}, whose effect {@code void_reclaimer:lightning} is
 * {@link #second}: round each player it reaches, about one strike every {@code earth.lightningEvery} (20) seconds in an untouched
 * sector, fewer as the planet heals ({@link EarthAtmosphere#drizzle}), none over a healed sector or off the planet, and none under the
 * Climate Shield. A strike picks a random spot within {@code lightningReach} (64) of the player and hits the highest thing within
 * {@code lightningSeek} (16) of it: a body in flight, a ship's top block, a tall build or the ground ({@link #highest}). A raised Monolith or Shield pylon
 * within {@code lightningMonolithReach} (48) of that, or failing one a lightning rod ({@code #void_reclaimer:lightning_rods}) within
 * {@code lightningRodReach} (32), on the ground or aboard a ship, takes it instead, harmlessly; a vanilla rod gives its pulse. Otherwise
 * the block struck takes {@code lightningWearStruck} (2) stages of block wear and each block touching it {@code lightningWearTouching}
 * (1), by the cause {@link #CAUSE}; a body struck loses {@code lightningBodySection} (a tenth) of the section hit and
 * {@code lightningBodyEnergy} (a quarter) of its energy store, neither below the last tenth ({@link #hitBody}): never fatal, no stun.
 * No fire, no power. An addon may change or stop a strike ({@link LightningStrikeEvent}). Each strike
 * shows as a vanilla bolt that only flashes and thunders.
 */
public final class Lightning {
    /** The block wear cause of a strike. */
    public static final ResourceLocation CAUSE = VoidReclaimer.id("lightning");

    private Lightning() {}

    /**
     * What a strike found: what it hits, where its bolt lands in the world, and the block, in its ship's own coordinates when
     * {@code ship} is set. For a body struck, {@code body} and the socket of its section hit ({@code section}), and the block it is in.
     */
    public record Strike(Target target, Vec3 at, BlockPos block, @Nullable ServerSubLevel ship, @Nullable ServerPlayer body, @Nullable String section) {
        public Strike(Target target, Vec3 at, BlockPos block, @Nullable ServerSubLevel ship) {
            this(target, at, block, ship, null, null);
        }
    }

    /** No strike takes a body's section or its energy below this share of the whole: the last tenth. */
    public static final float LAST_TENTH = 0.1f;

    /**
     * The numbers a strike goes by, from config.
     *
     * @param seek          how far round its spot a strike looks for the highest thing
     * @param rodReach      how far a rod takes strikes
     * @param monolithReach how far a raised Monolith or pylon takes strikes
     * @param wearStruck    wear stages on the block struck
     * @param wearTouching  wear stages on each block touching it
     * @param bodySection   the share of a body's section hit that it loses
     * @param bodyEnergy    the share of a body's energy store that it loses
     */
    public record Settings(double seek, double rodReach, double monolithReach, int wearStruck, int wearTouching, float bodySection, float bodyEnergy) {
        /** Settings with the default body hit: a tenth of the section and a quarter of the energy. */
        public Settings(double seek, double rodReach, double monolithReach, int wearStruck, int wearTouching) {
            this(seek, rodReach, monolithReach, wearStruck, wearTouching, 0.1f, 0.25f);
        }

        public static Settings fromConfig() {
            return new Settings(Config.LIGHTNING_SEEK.get(), Config.LIGHTNING_ROD_REACH.get(), Config.LIGHTNING_MONOLITH_REACH.get(),
                    Config.LIGHTNING_WEAR_STRUCK.get(), Config.LIGHTNING_WEAR_TOUCHING.get(), Config.LIGHTNING_BODY_SECTION.get().floatValue(),
                    Config.LIGHTNING_BODY_ENERGY.get().floatValue());
        }
    }

    /** The weather effect {@code void_reclaimer:lightning}: one second of a storm round {@code player}, {@code amount} 1 at full strength. */
    public static void second(ServerPlayer player, float amount) {
        ServerLevel level = player.serverLevel();
        if (!RuinedEarth.is(level) || ClimateShield.isUp(level)) {
            return;
        }
        SectorMap map = SectorMap.of(level);
        RandomSource random = player.getRandom();
        float ruin = EarthAtmosphere.drizzle(map, player.getBlockX(), player.getBlockZ());
        if (random.nextDouble() >= chance(amount, ruin, Config.LIGHTNING_EVERY.get())) {
            return;
        }
        Vec3 spot = spot(player.position(), Config.LIGHTNING_REACH.get(), random);
        if (strikesAt(map, Mth.floor(spot.x), Mth.floor(spot.z))) {
            strike(level, player, spot, Settings.fromConfig());
        }
    }

    /** The chance of a strike in one second: {@code amount} (the storm's strength) times what is left of the ruin, over {@code every}. Pure. */
    public static double chance(float amount, float ruin, int every) {
        if (every <= 0 || !(amount > 0f) || !(ruin > 0f)) {
            return 0.0;
        }
        return Mth.clamp((double) amount * ruin / every, 0.0, 1.0);
    }

    /** Whether a strike may land on the column (x, z): over the planet, in a sector not yet restored. */
    public static boolean strikesAt(SectorMap map, int x, int z) {
        int sector = Sectors.at(x, z);
        return sector != Sectors.NONE && !map.isRestored(sector);
    }

    /** A random spot within {@code reach} of {@code around}, across, at its height. */
    static Vec3 spot(Vec3 around, double reach, RandomSource random) {
        double angle = random.nextDouble() * Math.PI * 2.0;
        double out = reach * Math.sqrt(random.nextDouble());
        return around.add(Math.cos(angle) * out, 0.0, Math.sin(angle) * out);
    }

    /**
     * A strike from {@code spot} near {@code near}: finds what it hits, asks addons, and lands it. Empty when there is nothing to hit or an
     * addon stopped it.
     */
    public static Optional<Strike> strike(ServerLevel level, ServerPlayer near, Vec3 spot, Settings settings) {
        Optional<Strike> found = find(level, spot, settings);
        if (found.isEmpty()) {
            return found;
        }
        Strike strike = found.get();
        boolean block = strike.target() == Target.BLOCK;
        boolean body = strike.target() == Target.BODY;
        LightningStrikeEvent event = NeoForge.EVENT_BUS.post(new LightningStrikeEvent(level, near, spot, strike.target(), strike.at(), strike.block(),
                strike.ship() == null ? null : strike.ship().getUniqueId(), block ? settings.wearStruck() : 0, block ? settings.wearTouching() : 0,
                strike.body(), strike.section(), body ? settings.bodySection() : 0f, body ? settings.bodyEnergy() : 0f));
        if (event.isCanceled()) {
            return Optional.empty();
        }
        land(level, strike, event.getWearStruck(), event.getWearTouching());
        if (body && strike.body() != null) {
            hitBody(strike.body(), strike.section(), event.getSectionLoss(), event.getEnergyLoss());
        }
        return found;
    }

    /** What a strike from {@code spot} hits: the highest thing near it, unless a raised Monolith or a rod near that takes it. */
    public static Optional<Strike> find(ServerLevel level, Vec3 spot, Settings settings) {
        Optional<Strike> highest = highest(level, spot, settings.seek());
        if (highest.isEmpty()) {
            return highest;
        }
        Vec3 at = highest.get().at();
        Optional<Strike> monolith = monolith(level, at, settings.monolithReach());
        if (monolith.isPresent()) {
            return monolith;
        }
        Optional<Strike> rod = rod(level, at, settings.rodReach());
        return rod.isPresent() ? rod : highest;
    }

    /**
     * The highest block within {@code seek} of {@code spot}, across: the top of each loaded column of the world, and every block of each
     * ship there, by where its middle is in the world. Its bolt lands on the block's top. A body in flight there ({@link #inFlight}) is
     * struck when the top of one of its boxes is higher still, on that box's section.
     */
    static Optional<Strike> highest(ServerLevel level, Vec3 spot, double seek) {
        Strike best = null;
        double bestTop = -Double.MAX_VALUE;
        int reach = Mth.ceil(seek);
        int sx = Mth.floor(spot.x);
        int sz = Mth.floor(spot.z);
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                int x = sx + dx;
                int z = sz + dz;
                if (dx * dx + dz * dz > seek * seek || !level.hasChunk(x >> 4, z >> 4)) {
                    continue;
                }
                int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) - 1;
                if (top >= level.getMinBuildHeight() && top + 1.0 > bestTop) {
                    bestTop = top + 1.0;
                    best = new Strike(Target.BLOCK, new Vec3(x + 0.5, top + 1.0, z + 0.5), new BlockPos(x, top, z), null);
                }
            }
        }
        AABB column = new AABB(spot.x - seek, level.getMinBuildHeight(), spot.z - seek, spot.x + seek, level.getMaxBuildHeight(), spot.z + seek);
        for (ServerSubLevel ship : ships(level, column)) {
            BoundingBox3dc bounds = ship.boundingBox();
            if (bounds != null && bounds.maxY() <= bestTop) {
                continue;
            }
            Strike[] top = {null};
            double[] topY = {bestTop};
            eachBlock(level, ship.getPlot().getBoundingBox(), state -> !state.isAir(), (pos, state) -> {
                Vector3d middle = ship.logicalPose().transformPosition(new Vector3d(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5));
                double y = middle.y + 0.5;
                if (y > topY[0] && Mth.square(middle.x - spot.x) + Mth.square(middle.z - spot.z) <= seek * seek) {
                    topY[0] = y;
                    top[0] = new Strike(Target.BLOCK, new Vec3(middle.x, y, middle.z), pos.immutable(), ship);
                }
            });
            if (top[0] != null) {
                bestTop = topY[0];
                best = top[0];
            }
        }
        for (ServerPlayer body : level.players()) {
            if (!inFlight(body)) {
                continue;
            }
            for (BodyBoxes.Box box : BoxCollision.footprint(body)) {
                AABB bounds = box.bounds();
                Vec3 middle = bounds.getCenter();
                if (bounds.maxY > bestTop && Mth.square(middle.x - spot.x) + Mth.square(middle.z - spot.z) <= seek * seek) {
                    bestTop = bounds.maxY;
                    best = new Strike(Target.BODY, new Vec3(middle.x, bounds.maxY, middle.z), body.blockPosition(), null, body, section(body, box.socket()));
                }
            }
        }
        return Optional.ofNullable(best);
    }

    /**
     * Whether {@code body} can be struck: off the ground, not seated, and not in creative or spectating. A body standing or sitting on
     * something is not the highest thing there, what it stands on is nearly as high, so it is passed over.
     */
    static boolean inFlight(ServerPlayer body) {
        return body.isAlive() && !body.onGround() && !body.isPassenger() && !body.isCreative() && !body.isSpectator();
    }

    /**
     * The socket of {@code body}'s section that a strike on its box {@code socket} hits: that one when it is fitted, otherwise (a small
     * body's one box) one of its sections at random. Null when it has none.
     */
    @Nullable
    static String section(ServerPlayer body, String socket) {
        List<String> fitted = new ArrayList<>(Bodies.data(body).sections().keySet());
        if (fitted.contains(socket)) {
            return socket;
        }
        if (fitted.isEmpty()) {
            return null;
        }
        java.util.Collections.sort(fitted);
        return fitted.get(body.getRandom().nextInt(fitted.size()));
    }

    /**
     * A strike on a body: its section on {@code socket} loses {@code sectionLoss} of its condition (less by its wear resistance, through
     * {@link Wear#hit}), and its energy store {@code energyLoss} of what it holds when full, neither below {@link #LAST_TENTH}. It never
     * harms the body's health.
     */
    public static void hitBody(ServerPlayer body, @Nullable String socket, float sectionLoss, float energyLoss) {
        if (body.isCreative() || body.isSpectator()) {
            return;
        }
        if (socket != null && sectionLoss > 0f) {
            Wear.hit(body, socket, sectionLoss, LAST_TENTH);
        }
        if (energyLoss > 0f) {
            EnergyData energy = body.getData(ModAttachments.ENERGY);
            float left = afterHit(energy.energy(), energy.capacity(), energyLoss);
            if (left != energy.energy()) {
                Energy.update(body, new EnergyData(left, energy.capacity(), energy.lowPower()), true);
            }
        }
    }

    /**
     * What a store holding {@code now} of {@code full} keeps after a strike that takes {@code share} of {@code full}: never below
     * {@link #LAST_TENTH} of it, and a store already below that keeps what it has. Pure.
     */
    public static float afterHit(float now, float full, float share) {
        if (!(full > 0f) || !(share > 0f)) {
            return now;
        }
        return Math.max(Math.min(now, full * LAST_TENTH), now - share * full);
    }

    /** The nearest raised Monolith or Shield pylon within {@code reach} of {@code at}, across: the strike lands on its top. */
    static Optional<Strike> monolith(ServerLevel level, Vec3 at, double reach) {
        Strike best = null;
        double bestSqr = reach * reach;
        List<MonolithList.Entry> raised = new ArrayList<>();
        int monolithHeight = Monoliths.shape(level).height();
        int pylonHeight = Monoliths.shape(level, Pylons.SHAPE).height();
        Monoliths.of(level).monoliths().stream().filter(MonolithList.Entry::raised).forEach(raised::add);
        int monoliths = raised.size();
        Pylons.of(level).monoliths().stream().filter(MonolithList.Entry::raised).forEach(raised::add);
        for (int i = 0; i < raised.size(); i++) {
            BlockPos pos = raised.get(i).pos();
            double sqr = Mth.square(pos.getX() + 0.5 - at.x) + Mth.square(pos.getZ() + 0.5 - at.z);
            if (sqr <= bestSqr) {
                bestSqr = sqr;
                int height = i < monoliths ? monolithHeight : pylonHeight;
                BlockPos top = pos.above(Math.max(0, height - 1));
                best = new Strike(Target.MONOLITH, new Vec3(top.getX() + 0.5, top.getY() + 1.0, top.getZ() + 0.5), top, null);
            }
        }
        return Optional.ofNullable(best);
    }

    /** The nearest lightning rod within {@code reach} of {@code at}, in the world or aboard a ship: the strike lands on its top. */
    static Optional<Strike> rod(ServerLevel level, Vec3 at, double reach) {
        Strike[] best = {null};
        double[] bestSqr = {reach * reach};
        BlockPos from = BlockPos.containing(at.x - reach, at.y - reach, at.z - reach);
        BlockPos to = BlockPos.containing(at.x + reach, at.y + reach, at.z + reach);
        eachBlock(level, from, to, state -> state.is(ModBlocks.LIGHTNING_RODS), (pos, state) -> {
            double sqr = Vec3.atCenterOf(pos).distanceToSqr(at);
            if (sqr <= bestSqr[0]) {
                bestSqr[0] = sqr;
                best[0] = new Strike(Target.ROD, new Vec3(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5), pos.immutable(), null);
            }
        });
        for (ServerSubLevel ship : ships(level, new AABB(at, at).inflate(reach))) {
            eachBlock(level, ship.getPlot().getBoundingBox(), state -> state.is(ModBlocks.LIGHTNING_RODS), (pos, state) -> {
                Vector3d middle = ship.logicalPose().transformPosition(new Vector3d(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5));
                double sqr = Mth.square(middle.x - at.x) + Mth.square(middle.y - at.y) + Mth.square(middle.z - at.z);
                if (sqr <= bestSqr[0]) {
                    bestSqr[0] = sqr;
                    best[0] = new Strike(Target.ROD, new Vec3(middle.x, middle.y + 0.5, middle.z), pos.immutable(), ship);
                }
            });
        }
        return Optional.ofNullable(best[0]);
    }

    /** Lands {@code strike}: its bolt, a rod's pulse, and the wear of a block struck. */
    static void land(ServerLevel level, Strike strike, int wearStruck, int wearTouching) {
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
        if (bolt != null) {
            bolt.moveTo(strike.at().x, strike.at().y, strike.at().z);
            bolt.setVisualOnly(true);
            level.addFreshEntity(bolt);
        }
        BlockPos pos = strike.block();
        BlockState state = level.getBlockState(pos);
        if (strike.target() == Target.ROD && state.getBlock() instanceof LightningRodBlock rod) {
            rod.onLightningStrike(state, level, pos);
        }
        if (strike.target() != Target.BLOCK) {
            return;
        }
        if (wearStruck > 0) {
            BlockWearStage.wear(level, pos, wearStruck, CAUSE);
        }
        if (wearTouching > 0) {
            for (Direction side : Direction.values()) {
                BlockPos touching = pos.relative(side);
                if (!level.getBlockState(touching).isAir()) {
                    BlockWearStage.wear(level, touching, wearTouching, CAUSE);
                }
            }
        }
    }

    private static List<ServerSubLevel> ships(ServerLevel level, AABB box) {
        List<ServerSubLevel> out = new ArrayList<>();
        for (SubLevelAccess access : SableCompanion.INSTANCE.getAllIntersecting(level, new BoundingBox3d(box))) {
            if (access instanceof ServerSubLevel ship && !ship.isRemoved()) {
                out.add(ship);
            }
        }
        return out;
    }

    private static void eachBlock(ServerLevel level, BoundingBox3ic box, java.util.function.Predicate<BlockState> wanted, BiConsumer<BlockPos, BlockState> each) {
        eachBlock(level, new BlockPos(box.minX(), box.minY(), box.minZ()), new BlockPos(box.maxX(), box.maxY(), box.maxZ()), wanted, each);
    }

    /**
     * Each block between {@code from} and {@code to} (inclusive) that is {@code wanted}, in loaded chunks only, skipping each 16-cube that
     * surely holds none ({@link LevelChunkSection#maybeHas}), so a search for a rare block reads little.
     */
    private static void eachBlock(ServerLevel level, BlockPos from, BlockPos to, java.util.function.Predicate<BlockState> wanted, BiConsumer<BlockPos, BlockState> each) {
        int minY = Math.max(from.getY(), level.getMinBuildHeight());
        int maxY = Math.min(to.getY(), level.getMaxBuildHeight() - 1);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int cx = from.getX() >> 4; cx <= to.getX() >> 4; cx++) {
            for (int cz = from.getZ() >> 4; cz <= to.getZ() >> 4; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) {
                    continue;
                }
                for (int sy = minY >> 4; sy <= maxY >> 4; sy++) {
                    LevelChunkSection section = chunk.getSection(chunk.getSectionIndexFromSectionY(sy));
                    if (section.hasOnlyAir() || !section.maybeHas(wanted)) {
                        continue;
                    }
                    for (int y = Math.max(minY, sy << 4); y <= Math.min(maxY, (sy << 4) + 15); y++) {
                        for (int x = Math.max(from.getX(), cx << 4); x <= Math.min(to.getX(), (cx << 4) + 15); x++) {
                            for (int z = Math.max(from.getZ(), cz << 4); z <= Math.min(to.getZ(), (cz << 4) + 15); z++) {
                                BlockState state = section.getBlockState(x & 15, y & 15, z & 15);
                                if (wanted.test(state)) {
                                    each.accept(pos.set(x, y, z), state);
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
