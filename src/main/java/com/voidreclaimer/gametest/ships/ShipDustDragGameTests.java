package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.ShipSpeed;
import com.voidreclaimer.dust.DustCloud;
import com.voidreclaimer.dust.DustField;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.ship.motion.ShipHistory;
import com.voidreclaimer.space.ModDimensions;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/** Dust clouds slowing ships ({@code ship/motion/ShipDustDrag}, the owner's answer of 2026-11-05). */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ShipDustDragGameTests {
    /** How fast both decks are set drifting, in blocks a second, and spinning, in degrees a second. */
    private static final double DRIFT = 4.0;
    private static final double SPIN = 30.0;
    /** How long they go, in ticks. */
    private static final int TICKS = 40;
    /** How far along z from the slowed deck the deck named as an orbit scene's sits, in the same cloud. */
    private static final int SCENE_OFF = 14;

    private ShipDustDragGameTests() {}

    /**
     * A cloud with its centre well inside the world's height and dense there, searched outward from cell (30, 30): the dust tests search
     * from the origin, and two tests mustn't share a cloud.
     */
    private static DustCloud cloud(DustField field) {
        for (int r = 0; r < 40; r++) {
            for (int x = -r; x <= r; x++) {
                for (int z = -r; z <= r; z++) {
                    if (Math.max(Math.abs(x), Math.abs(z)) != r) {
                        continue;
                    }
                    for (int y = -1; y <= 0; y++) {
                        var cloud = field.cloudInCell(30 + x, y, 30 + z);
                        if (cloud.isPresent() && Math.abs(cloud.get().center().y) < 1500 && field.density(cloud.get(), cloud.get().center()) > 0.3) {
                            return cloud.get();
                        }
                    }
                }
            }
        }
        throw new IllegalStateException("no dense dust cloud found near cell 30, 30");
    }

    /** A place with no cloud along a deck's drift. */
    private static BlockPos open(DustField field) {
        for (int i = 0; i < 1000; i++) {
            Vec3 at = new Vec3(60_000 + i * 97.0, 230, 5_000 + i * 61.0);
            if (!field.sample(at).inCloud() && !field.sample(at.add(16, 0, 0)).inCloud() && field.nearest(at, 24, false).isEmpty()) {
                return BlockPos.containing(at);
            }
        }
        throw new IllegalStateException("no open space found");
    }

    private static void clear(ServerLevel level, BlockPos at) {
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-6, -6, -6), at.offset(18, 6, 6))) {
            if (!level.getBlockState(pos).isAir()) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            }
        }
    }

    /**
     * Two decks set drifting at 4 blocks a second and spinning at 30 degrees a second, one at a dense cloud's centre and one in open space:
     * in two seconds the one in the cloud has lost speed and spin as a body would there, and the one outside none.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "ship_dust_drag")
    public static void aDustCloudSlowsAShipAsItSlowsABody(GameTestHelper helper) {
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        DustField field = DustField.of(space);
        BlockPos inCloud = BlockPos.containing(cloud(field).center());
        BlockPos outside = open(field);
        TestAreas.inEntityTickingArea(helper, space, inCloud, 2, () -> TestAreas.inEntityTickingArea(helper, space, outside, 2, () -> {
            clear(space, inCloud);
            clear(space, outside);
            clear(space, inCloud.offset(0, 0, SCENE_OFF));
            HeldDecks.Deck slowed = HeldDecks.build(space, inCloud, 2, new Quaterniond(), (level, top) -> {});
            HeldDecks.Deck free = HeldDecks.build(space, outside, 2, new Quaterniond(), (level, top) -> {});
            // Named as an orbit scene's deck: the scenes' decks feel no cloud drag (known issue client-looks-1202).
            HeldDecks.Deck scene = HeldDecks.build(space, inCloud.offset(0, 0, SCENE_OFF), 2, new Quaterniond(), (level, top) -> {});
            scene.ship().setName(com.voidreclaimer.debug.OrbitScene.deckName(30));
            helper.runAfterDelay(20, () -> {
                double density = field.sample(ShipHistory.centreOfMass(slowed.ship())).density();
                for (HeldDecks.Deck deck : new HeldDecks.Deck[] {slowed, free, scene}) {
                    ShipSpeed.set(deck.ship(), new Vec3(DRIFT, 0, 0));
                    ShipSpeed.spin(deck.ship(), new Vec3(0, SPIN, 0));
                }
                helper.runAfterDelay(TICKS, () -> {
                    double slowedSpeed = RigidBodyHandle.of(slowed.ship()).getLinearVelocity(new Vector3d()).length();
                    double slowedSpin = Math.toDegrees(RigidBodyHandle.of(slowed.ship()).getAngularVelocity(new Vector3d()).length());
                    double freeSpeed = RigidBodyHandle.of(free.ship()).getLinearVelocity(new Vector3d()).length();
                    double freeSpin = Math.toDegrees(RigidBodyHandle.of(free.ship()).getAngularVelocity(new Vector3d()).length());
                    double sceneSpeed = RigidBodyHandle.of(scene.ship()).getLinearVelocity(new Vector3d()).length();
                    double sceneDensity = field.sample(ShipHistory.centreOfMass(scene.ship())).density();
                    // As a body: dust.drag (0.04) a tick at full density. It drifts off the centre, where the cloud is thinner, so at least half that.
                    double most = DRIFT * Math.pow(1.0 - 0.04 * density * 0.5, TICKS);
                    double least = DRIFT * Math.pow(1.0 - 0.04, TICKS);
                    var facts = new java.util.ArrayList<String>();
                    com.voidreclaimer.debug.ShipOverlay.add(space, slowed.world(slowed.top()), 16, new com.voidreclaimer.debug.DebugShapes(), facts);
                    String text = String.format(Locale.ROOT, "density %.2f at the start: in the cloud %.3f b/s and %.2f deg/s (expected %.3f to %.3f), outside %.3f b/s and %.2f deg/s; a scene's deck %.3f b/s in density %.2f; overlay %s",
                            density, slowedSpeed, slowedSpin, least, most, freeSpeed, freeSpin, sceneSpeed, sceneDensity, facts);
                    VoidReclaimer.LOGGER.info("SHIPDUST: {}", text);
                    helper.assertTrue(density > 0.3, "the deck isn't in a dense cloud: " + text);
                    helper.assertTrue(slowedSpeed < most && slowedSpeed > least && slowedSpin < SPIN * most / DRIFT && slowedSpin > SPIN * least / DRIFT,
                            "a ship in a dust cloud is slowed as a body would be: " + text);
                    helper.assertTrue(Math.abs(freeSpeed - DRIFT) < 0.01 && Math.abs(freeSpin - SPIN) < 0.1, "a ship outside clouds kept its speed: " + text);
                    helper.assertTrue(sceneDensity > 0.1 && Math.abs(sceneSpeed - DRIFT) < 0.01, "an orbit scene's deck in the cloud did not keep its speed: " + text);
                    helper.assertTrue(facts.stream().anyMatch(line -> line.contains("in a dust cloud")), "the overlay doesn't say it's in a cloud: " + text);
                    slowed.remove(space);
                    free.remove(space);
                    scene.remove(space);
                    helper.succeed();
                });
            });
        }));
    }
}
