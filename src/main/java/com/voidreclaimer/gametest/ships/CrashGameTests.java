package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.body.Chassis;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyCrash;
import com.voidreclaimer.body.BoxCollision;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.body.Wear;
import com.voidreclaimer.flight.FlightInput;
import com.voidreclaimer.api.body.FlightStats;
import com.voidreclaimer.flight.GForce;
import com.voidreclaimer.flight.GForceMeter;
import com.voidreclaimer.flight.Handling;
import com.voidreclaimer.flight.ServerFlightHandler;
import com.voidreclaimer.flight.ThrusterFlight;
import com.voidreclaimer.gametest.GameTestPack;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestBodies;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.hint.HintData;
import com.voidreclaimer.hint.Hints;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.registry.ModAttachments;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A body flying into something, as the server hears it. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CrashGameTests {
    private CrashGameTests() {}

    private static void inTheOpen(GameTestHelper helper, BlockPos origin, ResourceKey<Chassis> chassis, Consumer<ServerPlayer> test) {
        TestAreas.inLoadedArea(helper, origin, 3, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            TestBodies.wear(helper, player, chassis);
            player.setHealth(player.getMaxHealth());
            TestPlayers.endSpawnProtection(player);
            player.setYRot(0f);
            player.setXRot(0f);
            test.accept(player);
            TestEventListeners.WRECKS.remove(player.getUUID());
            player.setData(ModAttachments.LINK, LinkState.NONE);
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    private static double top(ServerPlayer player) {
        return Handling.of(player).maxSpeed();
    }

    /**
     * Wears every section and module of {@code player}'s body to half its condition, where wear stops ({@link Wear#FULL_EFFECT}), so a
     * crash takes its health at once (G-force, step 3c: a crash wears a fresh body first).
     */
    public static void wornToHalf(ServerPlayer player) {
        BodyData body = Bodies.data(player);
        for (String socket : body.sections().keySet()) {
            body = body.withSection(socket, Wear.withCondition(body.section(socket), Wear.FULL_EFFECT));
        }
        for (BodyData.Mount mount : body.modules().keySet()) {
            body = body.withModule(mount, Wear.withCondition(body.module(mount), Wear.FULL_EFFECT));
        }
        Bodies.store(player, body);
    }

    /** The condition of the section holding {@code player}'s core: its frame, which a crash wears first. */
    private static float frame(ServerPlayer player) {
        BodyData body = Bodies.data(player);
        return Wear.condition(body.section(body.coreSocket()));
    }

    /**
     * A head-on hit at top speed takes {@code crash.atTopSpeed} of a worn body's health (half, the owner's answer of 2026-12-13, row
     * {@code n1213a-q-crash-top-share}), so it lives through one and not a second.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aHeadOnHitAtTopSpeedDestroysABody(GameTestHelper helper) {
        inTheOpen(helper, new BlockPos(99_400, 300, 0), TestBodies.FREIGHTER, player -> {
            wornToHalf(player);
            float full = player.getHealth();
            BodyCrash.heard(player, new Vec3(0.0, 0.0, top(player)));
            float left = full - (float) (Config.CRASH_AT_TOP_SPEED.get() * Bodies.healthUnderPlating(player));
            helper.assertTrue(player.isAlive() && Math.abs(player.getHealth() - left) < 0.01f,
                    "the first head-on hit left " + player.getHealth() + " of " + full + ", not " + left);
            player.invulnerableTime = 0;
            BodyCrash.heard(player, new Vec3(0.0, 0.0, top(player)));
            helper.assertTrue(player.isDeadOrDying(), "it survived a second head-on hit with " + player.getHealth());
            UUID wreck = TestEventListeners.WRECKS.get(player.getUUID());
            helper.assertTrue(wreck != null, "it left no wreck");
            player.serverLevel().getEntity(wreck).discard();
        });
    }

    /**
     * One push and one crash report per player a tick (push-rate-gate): a crash that hurts is read, a second the same tick (with the hurt's
     * grace ticks taken away) is dropped and hurts nothing more; a push report after them that tick is still read (each kind has its own count), and a second push
     * that tick is dropped.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aSecondImpactReportInOneTickIsDropped(GameTestHelper helper) {
        inTheOpen(helper, new BlockPos(466_000, 300, 1_200), TestBodies.FREIGHTER, player -> {
            wornToHalf(player);
            float fresh = player.getHealth();
            var hit = com.voidreclaimer.network.BodyCrashPayload.of(new Vec3(0.0, 0.0, top(player) * 0.5));
            boolean first = com.voidreclaimer.network.BodyCrashPayload.receive(player, hit);
            float once = player.getHealth();
            // A hurt's grace ticks would hide a second crash's harm: without them, only the gate keeps it out.
            player.invulnerableTime = 0;
            boolean second = com.voidreclaimer.network.BodyCrashPayload.receive(player, hit);
            float after = player.getHealth();
            helper.assertTrue(first && once < fresh, "the first crash report of the tick was not read: health " + fresh + " to " + once);
            helper.assertTrue(!second && after == once, "a second crash report in the same tick was read: health " + once + " to " + after);
            var push = com.voidreclaimer.network.BodyPushPayload.of(new Vec3(0.0, 0.0, 0.2));
            boolean pushed = com.voidreclaimer.network.BodyPushPayload.receive(player, push);
            boolean pushedAgain = com.voidreclaimer.network.BodyPushPayload.receive(player, push);
            helper.assertTrue(pushed && !pushedAgain, "push reports in one tick: the first " + (pushed ? "read" : "dropped") + ", the second "
                    + (pushedAgain ? "read" : "dropped") + "; want the first read and the second dropped");
        });
    }

    /** A burn raises the top speed, and the rule goes by the top speed, so a burn must not make the same hit cost less. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBurnDoesNotSoftenAHit(GameTestHelper helper) {
        inTheOpen(helper, new BlockPos(99_400, 300, 400), TestBodies.FREIGHTER, player -> {
            double usual = top(player);
            wornToHalf(player);
            player.setData(com.voidreclaimer.registry.ModAttachments.AFTERBURNER, new com.voidreclaimer.flight.AfterburnerState(0.5f, true, false, 1.5f));
            float full = player.getHealth();
            BodyCrash.heard(player, new Vec3(0.0, 0.0, usual));
            float unburnt = full - (float) (Config.CRASH_AT_TOP_SPEED.get() * Bodies.healthUnderPlating(player));
            helper.assertTrue(player.getHealth() <= unburnt + 0.01f, "a burn softened the hit: it has " + player.getHealth() + ", not " + unburnt);
        });
    }

    /** Every built-in hint but {@code crash} is marked seen, so only it can come up, and no card is on show (the test runs the server's check by hand). */
    private static ResourceLocation onlyTheCrashHint(ServerPlayer player) {
        ResourceLocation crash = VoidReclaimer.id("crash");
        Set<ResourceLocation> seen = new LinkedHashSet<>(player.registryAccess().registryOrThrow(VoidReclaimerRegistries.HINT).keySet());
        seen.remove(crash);
        player.setData(ModAttachments.HINTS, new HintData(seen));
        player.setData(ModAttachments.HINT_SHOWING, Hints.Showing.NONE);
        return crash;
    }

    /**
     * The first crash that hurts brings the {@code crash} hint (n1121c-crash-hint): a bump under the instant limit does not, and one that
     * hurts does, as the card on show, and once it has shown it is remembered.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aCrashThatHurtsBringsTheCrashHintAndABumpDoesNot(GameTestHelper helper) {
        inTheOpen(helper, new BlockPos(466_000, 300, 0), TestBodies.FREIGHTER, player -> {
            ResourceLocation crash = onlyTheCrashHint(player);
            Hints.check(player);
            helper.assertTrue(Hints.showing(player).id() == null, "shown before any crash: " + Hints.showing(player));
            BodyCrash.heard(player, new Vec3(0.0, 0.0, 0.115));
            Hints.check(player);
            helper.assertTrue(Hints.showing(player).id() == null, "a bump at 2.3 blocks a second brought " + Hints.showing(player));
            wornToHalf(player);
            float health = player.getHealth();
            BodyCrash.heard(player, new Vec3(0.0, 0.0, top(player) * 0.4));
            helper.assertTrue(player.isAlive() && player.getHealth() < health, "the hit did not hurt: " + player.getHealth() + " of " + health);
            Hints.check(player);
            helper.assertTrue(crash.equals(Hints.showing(player).id()), "a crash that hurt did not bring the hint: " + Hints.showing(player));
            helper.assertTrue(Hints.data(player).has(crash), "the hint was not remembered");
        });
    }

    /** With {@code crash.wearsFirst} a crash may only wear a section and never hurt (it never calls {@code hurt}): the hint still comes. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "crashWearsFirst")
    public static void aCrashThatOnlyWearsBringsTheCrashHint(GameTestHelper helper) {
        inTheOpen(helper, new BlockPos(466_000, 300, 400), TestBodies.FREIGHTER, player -> {
            ResourceLocation crash = onlyTheCrashHint(player);
            float health = player.getHealth();
            try {
                Config.CRASH_WEARS_FIRST.set(true);
                BodyCrash.heard(player, new Vec3(0.0, 0.0, top(player) * 0.4));
            } finally {
                Config.CRASH_WEARS_FIRST.set(Config.CRASH_WEARS_FIRST.getDefault());
            }
            helper.assertTrue(frame(player) < 1f, "the crash wore nothing: the frame is at " + frame(player));
            helper.assertTrue(player.getHealth() == health, "the crash hurt: " + player.getHealth() + " of " + health);
            Hints.check(player);
            helper.assertTrue(crash.equals(Hints.showing(player).id()), "a crash that wore the frame did not bring the hint: " + Hints.showing(player));
        });
    }

    /** Something flying into a still body (a ship's own hit on it) hurts it as a crash does, and brings the hint too. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void beingStruckBringsTheCrashHintToo(GameTestHelper helper) {
        inTheOpen(helper, new BlockPos(466_000, 300, 800), TestBodies.FREIGHTER, player -> {
            ResourceLocation crash = onlyTheCrashHint(player);
            float health = player.getHealth();
            BodyCrash.struck(player, 0.0, 0.0);
            Hints.check(player);
            helper.assertTrue(Hints.showing(player).id() == null, "a hit that took nothing brought " + Hints.showing(player));
            BodyCrash.struck(player, 8.0, 0.1);
            helper.assertTrue(player.isAlive() && player.getHealth() < health, "being struck did not hurt: " + player.getHealth() + " of " + health);
            Hints.check(player);
            helper.assertTrue(crash.equals(Hints.showing(player).id()), "being struck did not bring the hint: " + Hints.showing(player));
        });
    }

    /** Under the speed whose impact spike is the instant limit (5 blocks a second at 62.5 g) a hit neither wears nor hurts a body. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void underTheInstantLimitAHitDoesNothing(GameTestHelper helper) {
        inTheOpen(helper, new BlockPos(99_800, 300, 0), TestBodies.FREIGHTER, player -> {
            float health = player.getHealth();
            BodyCrash.heard(player, new Vec3(0.0, 0.0, 0.115));
            helper.assertTrue(frame(player) == 1f, "a hit at 2.3 blocks a second wore the frame to " + frame(player));
            wornToHalf(player);
            BodyCrash.heard(player, new Vec3(0.0, 0.0, 0.115));
            helper.assertTrue(player.getHealth() == health, "a worn body lost health at 2.3 blocks a second");
            helper.assertTrue(GForceMeter.track(player).owe(0.0) == 0.0, "a hit at 2.3 blocks a second left harm owed");
        });
    }

    /**
     * With {@code crash.wearsFirst} on, a crash folds into G-force's wear (the owner's answers of 2026-11-05: the frame wears first, then
     * parts at random): a fresh body's hit wears its frame first and takes no health; once the frame is down to half, the other sections,
     * and only then health. The setting is on only for the hit itself, heard in this one call, and the test has a batch of its own since it
     * sets config.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "crashWearsFirst")
    public static void aCrashWearsAFreshBodysFrameFirstWhenSetTo(GameTestHelper helper) {
        inTheOpen(helper, new BlockPos(499_000, 300, 0), TestBodies.FREIGHTER, player -> {
            float health = player.getHealth();
            try {
                Config.CRASH_WEARS_FIRST.set(true);
                BodyCrash.heard(player, new Vec3(0.0, 0.0, top(player) * 0.4));
            } finally {
                Config.CRASH_WEARS_FIRST.set(Config.CRASH_WEARS_FIRST.getDefault());
            }
            float frame = frame(player);
            helper.assertTrue(frame < 1f && frame >= Wear.FULL_EFFECT, "the frame is at " + frame);
            helper.assertTrue(player.getHealth() == health, "a fresh body lost health: " + player.getHealth() + " of " + health);
            helper.assertTrue(GForceMeter.track(player).owe(0.0) == 0.0, "a fresh body owes health");
        });
    }

    /**
     * With {@code crash.wearsFirst} off (its default from 2026-11-13 to 2026-12-13, row {@code n1113x-crash-wears-first}; on again since
     * row {@code n1213a-q-crash-wears-first}) a crash takes health at once: a fresh body's hit costs health and leaves its frame whole.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "crashWearsFirst")
    public static void aCrashTakesAFreshBodysHealthAtOnceWhenWearsFirstIsOff(GameTestHelper helper) {
        inTheOpen(helper, new BlockPos(499_000, 300, 400), TestBodies.FREIGHTER, player -> {
            float health = player.getHealth();
            try {
                Config.CRASH_WEARS_FIRST.set(false);
                BodyCrash.heard(player, new Vec3(0.0, 0.0, top(player) * 0.4));
            } finally {
                Config.CRASH_WEARS_FIRST.set(Config.CRASH_WEARS_FIRST.getDefault());
            }
            helper.assertTrue(player.getHealth() < health, "a fresh body's crash cost no health: " + player.getHealth() + " of " + health);
            helper.assertTrue(frame(player) == 1f, "a fresh body's crash wore its frame to " + frame(player));
        });
    }

    /**
     * Between the instant limit's speed and the safe speed a worn big body is harmed and breaks nothing: blocks break only over
     * {@code crash.safeSpeed}. By default both are 5 blocks a second, so the test sets the instant limit to 30 g (2.4 blocks a second)
     * for the hit, in a batch of its own.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "crashLimit")
    public static void aWornBigBodyUnderTheSafeSpeedIsHarmedAndBreaksNothing(GameTestHelper helper) {
        BlockPos origin = new BlockPos(499_400, 300, 0);
        TestAreas.inLoadedArea(helper, origin, 3, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            BlockPos glass = origin.offset(0, 0, 20);
            for (int x = -6; x <= 6; x++) {
                for (int y = -6; y <= 12; y++) {
                    space.setBlock(glass.offset(x, y, 0), Blocks.GLASS.defaultBlockState(), 3);
                }
            }
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            TestBodies.wear(helper, player, TestBodies.FREIGHTER);
            player.setHealth(player.getMaxHealth());
            TestPlayers.endSpawnProtection(player);
            player.setYRot(0f);
            player.setXRot(0f);
            wornToHalf(player);
            player.addTag(TestEventListeners.CRASH_SAYS);
            float health = player.getHealth();
            double limitBefore = Config.GFORCE_INSTANT_LIMIT.get();
            try {
                Config.GFORCE_INSTANT_LIMIT.set(30.0);
                hit(player, 0.245);
            } finally {
                Config.GFORCE_INSTANT_LIMIT.set(limitBefore);
            }
            boolean offered = player.getTags().contains(TestEventListeners.CRASH_SAID_BREAKS);
            double owed = GForceMeter.track(player).owe(0.0);
            int glassLeft = 0;
            for (int x = -6; x <= 6; x++) {
                for (int y = -6; y <= 12; y++) {
                    glassLeft += space.getBlockState(glass.offset(x, y, 0)).is(Blocks.GLASS) ? 1 : 0;
                }
            }
            BlockPos.betweenClosed(glass.offset(-6, -6, 0), glass.offset(6, 12, 0)).forEach(p -> space.setBlock(p, Blocks.AIR.defaultBlockState(), 3));
            space.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(glass).inflate(16)).forEach(net.minecraft.world.entity.Entity::discard);
            TestEventListeners.WRECKS.remove(player.getUUID());
            player.setData(ModAttachments.LINK, LinkState.NONE);
            TestPlayers.remove(player);
            helper.assertTrue(player.getHealth() < health || owed > 0.0, "a hit at 4.9 blocks a second harmed nothing");
            helper.assertTrue(glassLeft == 13 * 19, 13 * 19 - glassLeft + " glass broke under the safe speed");
            helper.assertTrue(!offered, "under the safe speed the crash event offered addons to break blocks");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aHitAtHalfSpeedHurtsAndDoesNotKill(GameTestHelper helper) {
        inTheOpen(helper, new BlockPos(100_200, 300, 0), TestBodies.FREIGHTER, player -> {
            wornToHalf(player);
            float health = player.getHealth();
            BodyCrash.heard(player, new Vec3(0.0, 0.0, top(player) * 0.6));
            helper.assertTrue(player.getHealth() < health && player.isAlive(), "health went from " + health + " to " + player.getHealth());
        });
    }

    /** Plating soaks up a hit: harm goes by the health under it, so a head-on hit at top speed takes its share of that only. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void platingSoaksUpAHit(GameTestHelper helper) {
        inTheOpen(helper, new BlockPos(107_400, 300, 0), TestBodies.FREIGHTER, player -> {
            var body = Bodies.data(player);
            var mount = new com.voidreclaimer.body.BodyData.Mount(body.coreSocket(), com.voidreclaimer.api.body.ModuleKind.UTILITY, 0);
            Bodies.store(player, body.withModule(mount, new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModItems.HULL_PLATING_MK3.get())));
            wornToHalf(player);
            float plated = Bodies.healthUnderPlating(player);
            player.setHealth(player.getMaxHealth());
            helper.assertTrue(plated < player.getMaxHealth(), "the plating added nothing: " + plated + " of " + player.getMaxHealth());
            BodyCrash.heard(player, new Vec3(0.0, 0.0, top(player)));
            helper.assertTrue(player.isAlive(), "the plating did not save it");
            float left = player.getMaxHealth() - (float) (Config.CRASH_AT_TOP_SPEED.get() * plated);
            helper.assertTrue(Math.abs(player.getHealth() - left) < 0.01f, "it has " + player.getHealth() + " left, not " + left);
            // Plating worn right out adds nothing to the body's health, so it takes nothing off what harm goes by either.
            Bodies.store(player, Bodies.data(player).withModule(mount, Wear.withCondition(Bodies.data(player).module(mount), 0f)));
            helper.assertTrue(Math.abs(Bodies.healthUnderPlating(player) - plated) < 0.01f,
                    "worn-out plating moved the health under it from " + plated + " to " + Bodies.healthUnderPlating(player));
        });
    }

    /** A client's word goes no further than the body could have been going. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aWildReportIsHeldToTheBodysSpeed(GameTestHelper helper) {
        inTheOpen(helper, new BlockPos(100_600, 300, 0), TestBodies.FREIGHTER, player -> {
            wornToHalf(player);
            float health = player.getHealth();
            BodyCrash.heard(player, new Vec3(Double.NaN, 0.0, 1.0));
            helper.assertTrue(player.getHealth() == health, "a report of NaN hurt it");
            // 2,000 blocks a second: read as half over the body's top speed (or the wind's), and no more.
            double most = GForce.impact(Math.max(top(player), ServerFlightHandler.MOST_WIND / FlightStats.TICKS_PER_SECOND) * 1.5);
            BodyCrash.heard(player, new Vec3(0.0, 0.0, 100.0));
            GForceMeter.tick(player);
            double read = GForceMeter.track(player).reading();
            helper.assertTrue(read > 0.0 && read <= most + 1e-6, "a report of 2,000 blocks a second read " + read + " g, over the " + most + " g its speed allows");
            UUID wreck = TestEventListeners.WRECKS.get(player.getUUID());
            if (wreck != null && player.serverLevel().getEntity(wreck) != null) {
                player.serverLevel().getEntity(wreck).discard();
            }
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void anAddonCanCancelACrash(GameTestHelper helper) {
        inTheOpen(helper, new BlockPos(101_000, 300, 0), TestBodies.FREIGHTER, player -> {
            player.addTag(TestEventListeners.NO_CRASH);
            wornToHalf(player);
            float health = player.getHealth();
            BodyCrash.heard(player, new Vec3(0.0, 0.0, top(player)));
            helper.assertTrue(player.getHealth() == health, "a cancelled crash hurt it");
            helper.assertTrue(GForceMeter.track(player).owe(0.0) == 0.0, "a cancelled crash left harm owed");
        });
    }

    /** An addon that sets a crash's damage to endless destroys the body, worn first or not: it is not lost on the way. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void anEndlessCrashDestroysABody(GameTestHelper helper) {
        inTheOpen(helper, new BlockPos(500_600, 300, 0), TestBodies.FREIGHTER, player -> {
            player.addTag(TestEventListeners.CRASH_ENDLESS);
            BodyCrash.heard(player, new Vec3(0.0, 0.0, top(player) * 0.4));
            helper.assertTrue(player.isDeadOrDying(), "endless damage left it " + player.getHealth() + " health");
            UUID wreck = TestEventListeners.WRECKS.get(player.getUUID());
            if (wreck != null && player.serverLevel().getEntity(wreck) != null) {
                player.serverLevel().getEntity(wreck).discard();
            }
        });
    }

    /** The winch stops on the anchor's middle, and a long body's nose gets there first. That is no crash. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aWinchPullingABodyIntoItsAnchorDoesNotHurtIt(GameTestHelper helper) {
        inTheOpen(helper, new BlockPos(102_600, 300, 0), TestBodies.FREIGHTER, player -> {
            player.setData(ModAttachments.TETHER, player.getData(ModAttachments.TETHER).withRecalling(true));
            wornToHalf(player);
            float health = player.getHealth();
            BodyCrash.heard(player, new Vec3(0.0, 0.0, top(player)));
            helper.assertTrue(player.getHealth() == health, "the winch cost it " + (health - player.getHealth()));
            helper.assertTrue(GForceMeter.track(player).owe(0.0) == 0.0, "the winch left harm owed");
            player.setData(ModAttachments.TETHER, player.getData(ModAttachments.TETHER).withRecalling(false));
        });
    }

    /** A cobweb stops a body dead, and nothing was hit. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aCobwebIsNotACrash(GameTestHelper helper) {
        BlockPos origin = new BlockPos(103_000, 300, 0);
        TestAreas.inLoadedArea(helper, origin, 3, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            space.setBlock(origin, Blocks.COBWEB.defaultBlockState(), 3);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            Bodies.store(player, Bodies.preset(BuiltinBodies.DRONE));
            AtomicReference<Vec3> heard = new AtomicReference<>();
            Consumer<Vec3> before = ThrusterFlight.crashed;
            ThrusterFlight.crashed = heard::set;
            try {
                player.setDeltaMovement(0.0, 0.0, 0.5);
                player.makeStuckInBlock(Blocks.COBWEB.defaultBlockState(), new Vec3(0.25, 0.05, 0.25));
                ThrusterFlight.travel(player);
                helper.assertTrue(heard.get() == null, "a cobweb was reported as a crash: " + heard.get());
            } finally {
                ThrusterFlight.crashed = before;
            }
            space.setBlock(origin, Blocks.AIR.defaultBlockState(), 3);
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /**
     * The flying client reports a hit from the speed a crash harms from ({@link BodyCrash#reportedFrom}, 5 blocks a second), not from
     * the safe speed (set to 8 here): a touch at 4 blocks a second goes unreported, and a bump at 6 is reported.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "crashSafeSpeed")
    public static void aBumpOverTheInstantLimitIsReported(GameTestHelper helper) {
        BlockPos origin = new BlockPos(499_800, 300, 0);
        TestAreas.inLoadedArea(helper, origin, 3, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            BlockPos wall = origin.offset(0, 0, 3);
            BlockPos.betweenClosed(wall.offset(-2, -2, 0), wall.offset(2, 3, 0)).forEach(p -> space.setBlock(p, Blocks.STONE.defaultBlockState(), 3));
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            Bodies.store(player, Bodies.preset(BuiltinBodies.DRONE));
            // The dampener would brake a drift with no thrust held.
            player.setData(ModAttachments.FLIGHT_SETTINGS, com.voidreclaimer.flight.FlightSettings.DEFAULT.withDampener(false));
            AtomicReference<Vec3> heard = new AtomicReference<>();
            Consumer<Vec3> before = ThrusterFlight.crashed;
            double safeBefore = Config.CRASH_SAFE_SPEED.get();
            ThrusterFlight.crashed = heard::set;
            try {
                Config.CRASH_SAFE_SPEED.set(8.0);
                for (int tick = 0; tick < 60 && heard.get() == null; tick++) {
                    player.setDeltaMovement(0.0, 0.0, 0.2);
                    ThrusterFlight.travel(player);
                }
                helper.assertTrue(heard.get() == null, "a touch at 4 blocks a second was reported: " + heard.get());
                helper.assertTrue(player.getZ() + player.getBbWidth() / 2.0 > wall.getZ() - 0.01, "it never reached the wall: " + player.getZ());
                player.setDeltaMovement(0.0, 0.0, 0.3);
                ThrusterFlight.travel(player);
                helper.assertTrue(heard.get() != null, "a bump at 6 blocks a second was not reported");
                // A safe speed under the one a body is harmed from: blocks break from there, so the touch at 4 is reported.
                heard.set(null);
                Config.CRASH_SAFE_SPEED.set(1.0);
                player.setDeltaMovement(0.0, 0.0, 0.2);
                ThrusterFlight.travel(player);
                helper.assertTrue(heard.get() != null, "a touch at 4 blocks a second, over a safe speed of 1, was not reported");
            } finally {
                Config.CRASH_SAFE_SPEED.set(safeBefore);
                ThrusterFlight.crashed = before;
            }
            BlockPos.betweenClosed(wall.offset(-2, -2, 0), wall.offset(2, 3, 0)).forEach(p -> space.setBlock(p, Blocks.AIR.defaultBlockState(), 3));
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /**
     * Thrust held into a wall pushes on it every tick, and that is no crash: only the speed a body brought into a contact is reported, never
     * the tick's own thrust (the reviewer's finding on G-force step 3c, where a Drone holding a side key against rock built a load that
     * killed it). The instant limit is lowered so that any body's thrust from rest is over the reporting line.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "crashInstantLimit")
    public static void aThrustHeldIntoAWallIsNoCrash(GameTestHelper helper) {
        BlockPos origin = new BlockPos(500_200, 300, 0);
        TestAreas.inLoadedArea(helper, origin, 3, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            Bodies.store(player, Bodies.preset(BuiltinBodies.DRONE));
            player.setYRot(0f);
            player.setXRot(0f);
            player.setData(ModAttachments.FLIGHT_SETTINGS, com.voidreclaimer.flight.FlightSettings.DEFAULT.withDampener(false));
            FlightInput up = FlightInput.of(false, false, false, false, true, false);
            player.setData(ModAttachments.FLIGHT_INPUT, up);
            int ceiling = (int) Math.floor(player.getY() + player.getBbHeight()) + 1;
            BlockPos.betweenClosed(new BlockPos(origin.getX() - 3, ceiling, origin.getZ() - 3), new BlockPos(origin.getX() + 3, ceiling, origin.getZ() + 3))
                    .forEach(p -> space.setBlock(p, Blocks.STONE.defaultBlockState(), 3));
            AtomicInteger reports = new AtomicInteger();
            Consumer<Vec3> before = ThrusterFlight.crashed;
            double limitBefore = Config.GFORCE_INSTANT_LIMIT.get();
            ThrusterFlight.crashed = lost -> reports.incrementAndGet();
            int flush = 0;
            try {
                Config.GFORCE_INSTANT_LIMIT.set(5.0);
                double thrust = ThrusterFlight.step(player, Vec3.ZERO, up).length() * FlightStats.TICKS_PER_SECOND;
                helper.assertTrue(thrust > BodyCrash.reportedFrom(), "a tick's thrust of " + thrust + " is under the reporting line " + BodyCrash.reportedFrom());
                for (int tick = 0; tick < 200 && flush < 20; tick++) {
                    // From rest every tick: the body creeps up to the ceiling and then only pushes on it.
                    player.setDeltaMovement(Vec3.ZERO);
                    ThrusterFlight.travel(player);
                    if (player.getY() + player.getBbHeight() > ceiling - 0.01) {
                        flush++;
                    }
                }
            } finally {
                Config.GFORCE_INSTANT_LIMIT.set(limitBefore);
                ThrusterFlight.crashed = before;
            }
            helper.assertTrue(flush >= 20, "it never reached the ceiling at " + ceiling + ": its top is at " + (player.getY() + player.getBbHeight()));
            helper.assertTrue(reports.get() == 0, "thrust held against the ceiling was reported as " + reports.get() + " crashes");
            BlockPos.betweenClosed(new BlockPos(origin.getX() - 3, ceiling, origin.getZ() - 3), new BlockPos(origin.getX() + 3, ceiling, origin.getZ() + 3))
                    .forEach(p -> space.setBlock(p, Blocks.AIR.defaultBlockState(), 3));
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /** A big body ramming rock fast enough shatters it: mining needs a drill, but rock is not crash-proof (the owner, 2026-11-07). */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aRamShattersRock(GameTestHelper helper) {
        BlockPos origin = new BlockPos(103_400, 300, 0);
        TestAreas.inLoadedArea(helper, origin, 3, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            BlockPos rock = origin.offset(0, 2, 20);
            var state = com.voidreclaimer.registry.ModBlocks.ASTEROID_METALLIC.get().defaultBlockState();
            for (int x = -6; x <= 6; x++) {
                for (int y = -6; y <= 12; y++) {
                    space.setBlock(rock.offset(x, y - 2, 0), state, 3);
                }
            }
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            TestBodies.wear(helper, player, TestBodies.FREIGHTER);
            player.setHealth(player.getMaxHealth());
            TestPlayers.endSpawnProtection(player);
            player.setYRot(0f);
            player.setXRot(0f);
            hit(player, top(player) * 0.7);
            helper.assertTrue(!space.getBlockState(rock).is(state.getBlock()), "a freighter at 0.7 of top speed did not shatter rock");
            BlockPos.betweenClosed(rock.offset(-6, -8, 0), rock.offset(6, 10, 0)).forEach(p -> space.setBlock(p, Blocks.AIR.defaultBlockState(), 3));
            player.setData(ModAttachments.LINK, LinkState.NONE);
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /**
     * A walker whose sockets have boxes (the test pack's {@code strider}, one arm with a box out to its side: the Colossus's arms, Colossus
     * PR 3a, n1119m-colossus-arms and -ram) flies by its arm's box as well as its vanilla box: rock in only the arm's path stops it, and at
     * speed the arm breaks the glass it rams.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aWalkersArmBoxStopsItInFlightAndRams(GameTestHelper helper) {
        BlockPos origin = new BlockPos(113_400, 300, 0);
        TestAreas.inLoadedArea(helper, origin, 3, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            BlockPos wall = origin.offset(0, 0, 20);
            // Two walls beside the trunk's path, either side, so the arm meets one whichever side "right" is; nothing in front of the trunk.
            Consumer<Block> build = block -> {
                for (int x = -6; x <= 6; x++) {
                    for (int y = -6; y <= 12; y++) {
                        space.setBlock(wall.offset(x, y, 0), (Math.abs(x) >= 2 ? block : Blocks.AIR).defaultBlockState(), 3);
                    }
                }
            };
            build.accept(Blocks.OBSIDIAN);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            Chassis strider = player.registryAccess().registryOrThrow(com.voidreclaimer.api.VoidReclaimerRegistries.CHASSIS)
                    .get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(GameTestPack.NAMESPACE, "strider"));
            BodyData body = strider == null ? null : Bodies.basic(strider);
            helper.assertTrue(body != null, "the test pack's strider has no basic body");
            Bodies.store(player, body);
            player.setHealth(player.getMaxHealth());
            TestPlayers.endSpawnProtection(player);
            player.setYRot(0f);
            player.setXRot(0f);
            Vec3 ahead = new Vec3(0.0, 0.0, 0.5);
            for (int step = 0; step < 200 && BoxCollision.resolve(player, ahead).z >= 0.5; step++) {
                player.setPos(player.position().add(ahead));
            }
            helper.assertTrue(player.getZ() < wall.getZ(), "the strider's arm went through rock in flight: the body reached z " + player.getZ()
                    + " past the wall at " + wall.getZ());
            helper.assertTrue(player.getZ() > wall.getZ() - 4, "the strider stopped at z " + player.getZ() + ", short of its arm meeting the wall at "
                    + wall.getZ());
            build.accept(Blocks.GLASS);
            // 40 blocks a second: a light walker breaks glass only well over the safe speed (CrashRules.hardness grows with its mass).
            BodyCrash.heard(player, new Vec3(0.0, 0.0, 2.0));
            int glassLeft = 0;
            for (int x = -6; x <= 6; x++) {
                for (int y = -6; y <= 12; y++) {
                    glassLeft += space.getBlockState(wall.offset(x, y, 0)).is(Blocks.GLASS) ? 1 : 0;
                }
            }
            helper.assertTrue(glassLeft < 10 * 19, "a strider at 40 blocks a second rammed glass with its arm and broke none of it");
            build.accept(Blocks.AIR);
            player.setData(ModAttachments.LINK, LinkState.NONE);
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /**
     * A walker's extra boxes stand upright, turned by its heading's yaw only (Colossus PR 3a, as its model faces since PR 4): a strider
     * looking straight down still meets, with its arm, a row of rock at its arm's height. Placed by the whole heading, its arm would swing
     * below the row and it would fly through (the reviewer's follow-up on PR 3a).
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aWalkersArmBoxStaysUprightWhenItLooksDown(GameTestHelper helper) {
        BlockPos origin = new BlockPos(113_400, 300, 1_200);
        TestAreas.inLoadedArea(helper, origin, 3, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            BlockPos wall = origin.offset(0, 0, 20);
            // One row two blocks over the feet, where the upright arm (one to three blocks up) is, beside the trunk's path on both sides.
            Consumer<Block> build = block -> {
                for (int x = -6; x <= 6; x++) {
                    if (Math.abs(x) >= 2) {
                        space.setBlock(wall.offset(x, 2, 0), block.defaultBlockState(), 3);
                    }
                }
            };
            build.accept(Blocks.OBSIDIAN);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            Chassis strider = player.registryAccess().registryOrThrow(com.voidreclaimer.api.VoidReclaimerRegistries.CHASSIS)
                    .get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(GameTestPack.NAMESPACE, "strider"));
            helper.assertTrue(strider != null, "the test pack has no strider");
            Bodies.store(player, Bodies.basic(strider));
            player.setYRot(0f);
            player.setXRot(90f);
            Vec3 ahead = new Vec3(0.0, 0.0, 0.5);
            for (int step = 0; step < 200 && BoxCollision.resolve(player, ahead).z >= 0.5; step++) {
                player.setPos(player.position().add(ahead));
            }
            double z = player.getZ();
            build.accept(Blocks.AIR);
            player.setData(ModAttachments.LINK, LinkState.NONE);
            TestPlayers.remove(player);
            helper.assertTrue(z < wall.getZ(), "a strider looking straight down flew through the rock at its arm's height: reached z " + z
                    + " past the wall at " + wall.getZ());
            helper.succeed();
        });
    }

    /**
     * A walker with extra boxes rams with its trunk too, not only its arms (the Calls, row n1119m-colossus-ram: "with trunk and arms"):
     * glass only in front of the strider's trunk, none where its arm goes, breaks at 40 blocks a second (the reviewer's follow-up on
     * Colossus PR 3a).
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aWalkerRamsWithItsTrunk(GameTestHelper helper) {
        BlockPos origin = new BlockPos(113_400, 300, 800);
        TestAreas.inLoadedArea(helper, origin, 3, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            BlockPos wall = origin.offset(0, 0, 20);
            // Three columns before the trunk's middle, from below its feet to over its head; the arm, three blocks out, meets none.
            Consumer<Block> build = block -> BlockPos.betweenClosed(wall.offset(-1, -1, 0), wall.offset(1, 5, 0))
                    .forEach(p -> space.setBlock(p, block.defaultBlockState(), 3));
            build.accept(Blocks.GLASS);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), wall.getZ() - 0.65);
            Chassis strider = player.registryAccess().registryOrThrow(com.voidreclaimer.api.VoidReclaimerRegistries.CHASSIS)
                    .get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(GameTestPack.NAMESPACE, "strider"));
            helper.assertTrue(strider != null, "the test pack has no strider");
            Bodies.store(player, Bodies.basic(strider));
            player.setHealth(player.getMaxHealth());
            TestPlayers.endSpawnProtection(player);
            player.setYRot(0f);
            player.setXRot(0f);
            BodyCrash.heard(player, new Vec3(0.0, 0.0, 2.0));
            int glassLeft = 0;
            for (BlockPos p : BlockPos.betweenClosed(wall.offset(-1, -1, 0), wall.offset(1, 5, 0))) {
                glassLeft += space.getBlockState(p).is(Blocks.GLASS) ? 1 : 0;
            }
            build.accept(Blocks.AIR);
            player.setData(ModAttachments.LINK, LinkState.NONE);
            TestPlayers.remove(player);
            helper.assertTrue(glassLeft < 3 * 7, "a strider at 40 blocks a second rammed glass with its trunk and broke none of it");
            helper.succeed();
        });
    }

    /**
     * A walker with extra boxes that flies down onto a floor lands: its trunk is left to vanilla's move against blocks, which sees the
     * floor ({@code verticalCollisionBelow}, from which {@code onGround} comes), so its thrusters can let go (the reviewer's finding on Colossus PR 3a). Clipping the trunk in our
     * own move first would leave vanilla nothing to meet, and the body hovering a hair over the floor for good.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aWalkerWithExtraBoxesLandsOnAFloor(GameTestHelper helper) {
        BlockPos origin = new BlockPos(113_400, 300, 400);
        TestAreas.inLoadedArea(helper, origin, 2, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            BlockPos.betweenClosed(origin.offset(-4, -1, -4), origin.offset(4, -1, 4)).forEach(p -> space.setBlock(p, Blocks.STONE.defaultBlockState(), 3));
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY() + 0.35, origin.getZ() + 0.5);
            Chassis strider = player.registryAccess().registryOrThrow(com.voidreclaimer.api.VoidReclaimerRegistries.CHASSIS)
                    .get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(GameTestPack.NAMESPACE, "strider"));
            helper.assertTrue(strider != null, "the test pack has no strider");
            Bodies.store(player, Bodies.basic(strider));
            player.setYRot(0f);
            player.setXRot(0f);
            player.setOnGround(false);
            Vec3 down = new Vec3(0.0, -0.1, 0.0);
            for (int tick = 0; tick < 10; tick++) {
                player.move(net.minecraft.world.entity.MoverType.SELF, BoxCollision.resolve(player, down));
            }
            double feet = player.getY();
            // Vanilla's own word for meeting something below in its move (onGround read false here in deep space): the last tick's move
            // still went down into the floor, and vanilla met it. The strider's arm hangs a block over its feet, as the Colossus's do, so
            // only the trunk reaches the floor.
            boolean landed = player.verticalCollisionBelow;
            BlockPos.betweenClosed(origin.offset(-4, -1, -4), origin.offset(4, -1, 4)).forEach(p -> space.setBlock(p, Blocks.AIR.defaultBlockState(), 3));
            player.setData(ModAttachments.LINK, LinkState.NONE);
            TestPlayers.remove(player);
            helper.assertTrue(landed, "a strider flown down onto stone never landed: feet at " + feet + " over the floor's top at " + origin.getY());
            helper.succeed();
        });
    }

    /** Flies the body along +Z until it touches, and hits at {@code speed} blocks a tick. */
    private static void hit(ServerPlayer player, double speed) {
        Vec3 ahead = new Vec3(0.0, 0.0, 0.5);
        for (int step = 0; step < 200 && BoxCollision.resolve(player, ahead).z >= 0.5; step++) {
            player.setPos(player.position().add(ahead));
        }
        BodyCrash.heard(player, new Vec3(0.0, 0.0, speed));
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aBigBodyBreaksTheWeakBlocksItHitsAndNotTheStrongOnes(GameTestHelper helper) {
        BlockPos origin = new BlockPos(101_400, 300, 0);
        TestAreas.inLoadedArea(helper, origin, 3, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            BlockPos glass = origin.offset(0, 0, 20);
            for (int x = -6; x <= 6; x++) {
                for (int y = -6; y <= 12; y++) {
                    Block block = x == 0 && y == 2 ? Blocks.SPONGE : (x + y & 1) == 0 ? Blocks.GLASS : Blocks.OBSIDIAN;
                    space.setBlock(glass.offset(x, y, 0), block.defaultBlockState(), 3);
                }
            }
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            TestBodies.wear(helper, player, TestBodies.FREIGHTER);
            player.setHealth(player.getMaxHealth());
            TestPlayers.endSpawnProtection(player);
            player.setYRot(0f);
            player.setXRot(0f);
            hit(player, top(player) * 0.7);
            int glassLeft = 0;
            int obsidianLeft = 0;
            for (int x = -6; x <= 6; x++) {
                for (int y = -6; y <= 12; y++) {
                    Block block = space.getBlockState(glass.offset(x, y, 0)).getBlock();
                    glassLeft += block == Blocks.GLASS ? 1 : 0;
                    obsidianLeft += block == Blocks.OBSIDIAN ? 1 : 0;
                }
            }
            int glassAtStart = 0;
            int obsidianAtStart = 0;
            for (int x = -6; x <= 6; x++) {
                for (int y = -6; y <= 12; y++) {
                    if (!(x == 0 && y == 2)) {
                        if ((x + y & 1) == 0) {
                            glassAtStart++;
                        } else {
                            obsidianAtStart++;
                        }
                    }
                }
            }
            helper.assertTrue(glassLeft < glassAtStart, "no glass broke");
            helper.assertTrue(obsidianLeft == obsidianAtStart, obsidianAtStart - obsidianLeft + " obsidian broke");
            helper.assertTrue(space.getBlockState(glass.offset(0, 2, 0)).is(Blocks.SPONGE), "a block in the crash_proof tag broke");
            BlockPos.betweenClosed(glass.offset(-6, -6, 0), glass.offset(6, 12, 0)).forEach(p -> space.setBlock(p, Blocks.AIR.defaultBlockState(), 3));
            space.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(glass).inflate(16)).forEach(net.minecraft.world.entity.Entity::discard);
            TestEventListeners.WRECKS.remove(player.getUUID());
            player.setData(ModAttachments.LINK, LinkState.NONE);
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /**
     * A crash breaks nothing where its player may not build (the owner's answer n1201a-g-crash-protect): a big body in adventure mode rams
     * a glass wall as hard as {@link #aBigBodyBreaksTheWeakBlocksItHitsAndNotTheStrongOnes} does, is harmed as before, and the wall stays.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aCrashInAdventureModeBreaksNothing(GameTestHelper helper) {
        BlockPos origin = new BlockPos(103_400, 300, 400);
        TestAreas.inLoadedArea(helper, origin, 3, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            BlockPos wall = origin.offset(0, 0, 20);
            for (int x = -6; x <= 6; x++) {
                for (int y = -6; y <= 12; y++) {
                    space.setBlock(wall.offset(x, y, 0), Blocks.GLASS.defaultBlockState(), 3);
                }
            }
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            TestBodies.wear(helper, player, TestBodies.FREIGHTER);
            player.setHealth(player.getMaxHealth());
            TestPlayers.endSpawnProtection(player);
            player.setYRot(0f);
            player.setXRot(0f);
            player.setGameMode(net.minecraft.world.level.GameType.ADVENTURE);
            wornToHalf(player);
            hit(player, top(player) * 0.7);
            long broken = BlockPos.betweenClosedStream(wall.offset(-6, -6, 0), wall.offset(6, 12, 0)).filter(p -> !space.getBlockState(p).is(Blocks.GLASS)).count();
            boolean harmed = player.getHealth() < player.getMaxHealth() || !player.isAlive();
            BlockPos.betweenClosed(wall.offset(-6, -6, 0), wall.offset(6, 12, 0)).forEach(p -> space.setBlock(p, Blocks.AIR.defaultBlockState(), 3));
            space.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(wall).inflate(16)).forEach(net.minecraft.world.entity.Entity::discard);
            TestEventListeners.WRECKS.remove(player.getUUID());
            player.setData(ModAttachments.LINK, LinkState.NONE);
            TestPlayers.remove(player);
            helper.assertTrue(broken == 0, "a body in adventure mode broke " + broken + " glass");
            helper.assertTrue(harmed, "the crash did not harm the body");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void aSmallBodyBreaksNothing(GameTestHelper helper) {
        BlockPos origin = new BlockPos(101_800, 300, 0);
        TestAreas.inLoadedArea(helper, origin, 3, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            BlockPos wall = origin.offset(0, 0, 2);
            space.setBlock(wall, Blocks.GLASS.defaultBlockState(), 3);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            Bodies.store(player, Bodies.preset(BuiltinBodies.DRONE));
            player.setHealth(player.getMaxHealth());
            TestPlayers.endSpawnProtection(player);
            wornToHalf(player);
            BodyCrash.heard(player, new Vec3(0.0, 0.0, top(player) * 0.9));
            helper.assertTrue(space.getBlockState(wall).is(Blocks.GLASS), "a Drone broke a block");
            helper.assertTrue(player.getHealth() < player.getMaxHealth(), "the hit did not hurt it");
            space.setBlock(wall, Blocks.AIR.defaultBlockState(), 3);
            TestEventListeners.WRECKS.remove(player.getUUID());
            player.setData(ModAttachments.LINK, LinkState.NONE);
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /** What flight reports: the speed lost to the wall, whoever stopped the body, and nothing for a body that only slows. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void flightReportsTheSpeedAWallTook(GameTestHelper helper) {
        BlockPos origin = new BlockPos(102_200, 300, 0);
        TestAreas.inLoadedArea(helper, origin, 3, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            space.setBlock(origin.offset(0, 0, 2), Blocks.STONE.defaultBlockState(), 3);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            Bodies.store(player, Bodies.preset(BuiltinBodies.DRONE));
            AtomicReference<Vec3> heard = new AtomicReference<>();
            Consumer<Vec3> before = ThrusterFlight.crashed;
            ThrusterFlight.crashed = heard::set;
            try {
                player.setDeltaMovement(0.0, 0.0, 0.1);
                ThrusterFlight.travel(player);
                helper.assertTrue(heard.get() == null, "a free move was reported: " + heard.get());
                for (int tick = 0; tick < 12 && heard.get() == null; tick++) {
                    player.setDeltaMovement(0.0, 0.0, 1.0);
                    ThrusterFlight.travel(player);
                }
                helper.assertTrue(heard.get() != null, "the wall took the speed and nothing was said, at " + player.position());
                helper.assertTrue(heard.get().z > 0.3, "the report says " + heard.get());
            } finally {
                ThrusterFlight.crashed = before;
            }
            space.setBlock(origin.offset(0, 0, 2), Blocks.AIR.defaultBlockState(), 3);
            TestPlayers.remove(player);
            helper.succeed();
        });
    }
}
