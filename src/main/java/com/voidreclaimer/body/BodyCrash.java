package com.voidreclaimer.body;

import com.voidreclaimer.Config;
import com.voidreclaimer.api.event.BodyCrashEvent;
import com.voidreclaimer.api.body.FlightStats;
import com.voidreclaimer.flight.GForceMeter;
import com.voidreclaimer.flight.GForceTrack;
import com.voidreclaimer.flight.Handling;
import com.voidreclaimer.flight.ServerFlightHandler;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.tether.Tether;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;

/**
 * A body flying into something. Flight runs on the client, so the flying client says how much speed it lost, and the server takes that as
 * far as the body could have been going. A crash folds into G-force as an impact spike (the owner's answer, docs/design/plans.md,
 * "G-force"): from the speed whose spike is the instant limit ({@link #hurtsFrom}, 5 blocks a second at 62.5 g) the body is harmed, its
 * sections worn first as G-force wears them ({@link GForceBodyHarm#harm}), then its health. Over the safe speed a big body also breaks the
 * world's blocks it hit, the weak ones first, but none where its player may not build ({@link MayBuild}). A ship's blocks are left alone
 * here: they go with a ship's own crashes.
 */
public final class BodyCrash {
    /** How far ahead of a body a hit reaches, in blocks: what it ploughs into, beyond what it touched. */
    private static final double REACH = 1.0;
    /** A client's word goes this far over top speed, for the wind and a body still slowing from a boost. */
    private static final double SPEED_ROOM = 1.5;

    private BodyCrash() {}

    /** The speed a crash harms a body from, in blocks a second, by the config ({@link CrashRules#hurtsFrom}): 5 at 62.5 g. */
    public static double hurtsFrom() {
        return CrashRules.hurtsFrom(Config.GFORCE_INSTANT_LIMIT.get(), Config.CRASH_SAFE_SPEED.get());
    }

    /** The speed over which a flying client reports a crash, in blocks a second: the lower of where it harms and where it breaks blocks. */
    public static double reportedFrom() {
        return Math.min(hurtsFrom(), Config.CRASH_SAFE_SPEED.get());
    }

    /** {@code reported} is the speed that went into what it hit, in blocks a tick. */
    public static void heard(ServerPlayer player, Vec3 reported) {
        // The winch stops on the anchor's middle, and a long body's nose gets there first: that is the winch's doing, not the pilot's.
        if (!Double.isFinite(reported.lengthSqr()) || !player.isAlive() || player.isCreative() || player.isSpectator() || Tether.data(player).recalling()) {
            return;
        }
        // Against a ship, only what the two closed at, and of that what the ship could stop: running up behind a hull is no crash however
        // fast the two are going, and a light ship gives way.
        Vec3 lost = com.voidreclaimer.ship.ShipPush.lostTo(player, reported);
        double perSecond = FlightStats.TICKS_PER_SECOND;
        // What a body can take goes by its own top speed: an Afterburner raises how fast it flies, not how hard it is.
        double top = Bodies.stats(player).flight().maxSpeed() * perSecond;
        double fastest = Handling.of(player).maxSpeed() * perSecond;
        double speed = Math.min(onlyTheHit(player, lost).length() * perSecond, Math.max(fastest, ServerFlightHandler.MOST_WIND) * SPEED_ROOM);
        double safe = Config.CRASH_SAFE_SPEED.get();
        double hurts = hurtsFrom();
        // The meter reads every hit, a gentle one too, as the speed lost spent over a twentieth of a tick (G-force, step 2), but not one an
        // addon called off (BodyCrashEvent): a crash that did nothing doesn't build a load that harms the body after (G-force, step 3).
        if (speed <= Math.min(hurts, safe)) {
            GForceMeter.impact(player, speed / perSecond);
            return;
        }
        float health = Bodies.healthUnderPlating(player);
        float damage = (float) (CrashRules.healthShare(speed, top, hurts, Config.CRASH_AT_TOP_SPEED.get()) * health);
        // A big body rams; so does a walker with extra boxes, with its trunk and arms (Colossus PR 3a, n1119m-colossus-ram).
        boolean big = BodyBoxes.kind(Bodies.view(player).chassis()) != BodyBoxes.Kind.VANILLA;
        BodyCrashEvent event = new BodyCrashEvent(player, speed, damage, big && Config.CRASH_BREAKS_BLOCKS.get() && speed > safe);
        if (NeoForge.EVENT_BUS.post(event).isCanceled()) {
            return;
        }
        GForceMeter.impact(player, speed / perSecond);
        if (event.breaksBlocks()) {
            breakBlocks(player, lost, speed, safe);
        }
        harm(player, event.getDamage(), health);
    }

    /**
     * A crash's {@code damage} to {@code player}, in health points of its {@code health} under its plating: with {@code crash.wearsFirst}
     * its sections wear first, as G-force wears them, and only what they have no room for hurts it; else it is all hurt at once.
     */
    private static void harm(ServerPlayer player, float damage, float health) {
        if (!(damage > 0f)) {
            return;
        }
        noteHurt(player);
        GForceTrack track = GForceMeter.track(player);
        if (Config.CRASH_WEARS_FIRST.get() && track != null && health > 0f) {
            // Endless damage (an addon's) would be no share at all, which the track ignores.
            GForceBodyHarm.harm(player, track, (double) Math.min(damage, Float.MAX_VALUE) / health);
            GForceBodyHarm.pay(player, track);
        } else {
            // Endless damage (an addon's) runs vanilla's armour sums into NaN health, which no death follows: the largest finite hurt kills.
            player.hurt(player.serverLevel().damageSources().flyIntoWall(), Math.min(damage, Float.MAX_VALUE));
        }
    }

    /** Something flew into a still body at {@code speed} blocks a second, taking {@code share} of its health: a part can soften this as it can a crash. */
    public static void struck(ServerPlayer player, double speed, double share) {
        if (!player.isAlive() || player.isCreative() || player.isSpectator()) {
            return;
        }
        BodyCrashEvent event = new BodyCrashEvent(player, speed, (float) (share * Bodies.healthUnderPlating(player)), false);
        if (NeoForge.EVENT_BUS.post(event).isCanceled()) {
            return;
        }
        GForceMeter.impact(player, speed / FlightStats.TICKS_PER_SECOND);
        if (event.getDamage() > 0f) {
            noteHurt(player);
            player.hurt(player.serverLevel().damageSources().flyIntoWall(), Math.min(event.getDamage(), Float.MAX_VALUE));
        }
    }

    /**
     * A crash is about to cost {@code player} health or wear: the {@code crashed} hint condition holds for {@link CrashRules#HURT_HINT_TICKS}.
     * Not {@code getLastDamageSource}: with {@code crash.wearsFirst} a crash wears sections and never calls {@code hurt}, and vanilla forgets
     * a source after 40 ticks.
     */
    private static void noteHurt(ServerPlayer player) {
        player.setData(ModAttachments.LAST_HURT_BY_CRASH, (long) player.server.getTickCount());
    }

    /** Whether a crash cost {@code player} health or wear in the last {@link CrashRules#HURT_HINT_TICKS} ticks (the {@code crashed} hint condition). */
    public static boolean hurtRecently(ServerPlayer player) {
        return CrashRules.hurtRecently(player.getData(ModAttachments.LAST_HURT_BY_CRASH), player.server.getTickCount());
    }

    /** A fall vanilla will charge for is not charged again. */
    private static Vec3 onlyTheHit(ServerPlayer player, Vec3 lost) {
        return lost.y < 0.0 && ServerFlightHandler.fallHurts(player) ? new Vec3(lost.x, 0.0, lost.z) : lost;
    }

    /**
     * The weakest first, and only what this hit can break: a big body that clips a station takes the glass, and leaves the frame. Nothing where
     * its player may not build ({@link MayBuild}).
     */
    private static void breakBlocks(ServerPlayer player, Vec3 lost, double speed, double safe) {
        ServerLevel level = player.serverLevel();
        double mass = Bodies.stats(player).mass();
        double hardest = CrashRules.hardness(speed, mass, safe);
        int most = CrashRules.blocks(speed, mass, safe, Config.CRASH_MOST_BLOCKS.get());
        Vec3 ahead = lost.normalize().scale(REACH);
        List<BlockPos> hit = BoxCollision.blocksAhead(player, ahead).stream()
                // Not where its player may not build (adventure mode, spawn protection): the owner's answer n1201a-g-crash-protect.
                .filter(pos -> breaks(level, pos, hardest) && MayBuild.at(player, level, pos))
                .sorted(Comparator.comparingDouble((BlockPos pos) -> hardness(level, pos))
                        .thenComparingDouble(pos -> pos.distToCenterSqr(player.position())))
                .limit(most).toList();
        hit.forEach(pos -> hitBlock(level, pos, hardest, player));
    }

    /**
     * A body's crash, as hard as {@code hardest}, at a block it breaks ({@link #canBreak}): a block that wears wears instead, and breaks
     * past failing (block wear); any other breaks, by {@code by}. Public for the tests.
     */
    public static void hitBlock(ServerLevel level, BlockPos pos, double hardest, @javax.annotation.Nullable net.minecraft.world.entity.Entity by) {
        if (!com.voidreclaimer.blockwear.BlockWear.crash(level, pos, hardest, by)) {
            com.voidreclaimer.blockwear.Ghosts.breakLeaving(level, pos, true, by);
        }
    }

    private static boolean breaks(ServerLevel level, BlockPos pos, double hardest) {
        BlockState state = level.getBlockState(pos);
        float hardness = state.getDestroySpeed(level, pos);
        return hardness >= 0f && com.voidreclaimer.blockwear.BlockWear.crashHardness(state, hardness) <= hardest && !state.is(ModBlocks.CRASH_PROOF);
    }

    /** The block's hardness to a hit: softer the more it is worn (block wear). */
    private static double hardness(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return com.voidreclaimer.blockwear.BlockWear.crashHardness(state, state.getDestroySpeed(level, pos));
    }

    /**
     * Whether something hitting the block at {@code pos} as hard as {@code hardest} breaks it, or wears it for a block that wears (a worn
     * one is softer).
     */
    public static boolean canBreak(ServerLevel level, BlockPos pos, double hardest) {
        return !level.getBlockState(pos).isAir() && breaks(level, pos, hardest);
    }
}
