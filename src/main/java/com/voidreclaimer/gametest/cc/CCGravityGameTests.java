package com.voidreclaimer.gametest.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.cc.CortexReadings;
import com.voidreclaimer.compat.cc.HelmPeripheral;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.HelmBlockEntity;
import com.voidreclaimer.space.GravityAt;
import com.voidreclaimer.space.GravityMode;
import com.voidreclaimer.station.GravityGeneratorBlock;
import com.voidreclaimer.station.GravityGeneratorBlockEntity;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/**
 * The CC gravity readouts (IDEA-004, row {@code n1207a-gravity-readout}): what {@code getGravity()} gives on the Cortex (the body that
 * holds it) and the Helm (where it stands), read through the same {@code GravityAt} and table the peripherals call.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CCGravityGameTests {
    private CCGravityGameTests() {}

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> sources(Map<String, Object> table) {
        return (List<Map<String, Object>>) table.get("sources");
    }

    private static double number(Map<String, Object> table, String key) {
        return ((Number) table.get(key)).doubleValue();
    }

    /**
     * A body over a running plane Gravity Generator, half of normal gravity: the Cortex's table has its total straight down at 0.5 and one
     * {@code field} source. The same body moved onto a walled deck spun at 2.5 rad/s, two blocks off its axis: one {@code spin} source,
     * pulling outward from the axis at its share of {@code w^2 r}, and nothing straight down.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void theCortexReadsAFieldsPullAndASpinningShips(GameTestHelper helper) {
        BlockPos fieldAt = new BlockPos(762_000, 80, 0);
        BlockPos deckAt = new BlockPos(763_000, 230, 3_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, fieldAt, 1, () -> {
            for (BlockPos at : BlockPos.betweenClosed(fieldAt.offset(-3, -1, -3), fieldAt.offset(3, 6, 3))) {
                space.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
            }
            space.setBlock(fieldAt, ModBlocks.GRAVITY_GENERATOR.get().defaultBlockState().setValue(GravityGeneratorBlock.FACING, Direction.UP), 3);
            GravityGeneratorBlockEntity generator = (GravityGeneratorBlockEntity) space.getBlockEntity(fieldAt);
            generator.setMode(GravityMode.PLANE);
            generator.setRadius(6);
            generator.setStrength(0.5);
            generator.energy().receiveEnergy(generator.energyCapacity(), false);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, fieldAt.getX() + 0.5, fieldAt.getY() + 3.0, fieldAt.getZ() + 0.5);
            whenLit(helper, generator, 100, () -> {
                Map<String, Object> field = CortexReadings.gravity(GravityAt.on(player));
                space.setBlock(fieldAt, Blocks.AIR.defaultBlockState(), 3);
                List<Map<String, Object>> fieldSources = sources(field);
                String seen = "the field read " + field;
                helper.assertTrue(Math.abs(number(field, "value") - 0.5) < 0.02 && Math.abs(number(field, "y") + 0.5) < 0.02,
                        "not half of normal gravity straight down over the generator: " + seen);
                helper.assertTrue(fieldSources.size() == 1 && "field".equals(fieldSources.get(0).get("kind")), "not one field source: " + seen);
                TestAreas.inEntityTickingArea(helper, space, deckAt, 2, () -> {
                    HeldDecks.Deck deck = HeldDecks.build(space, deckAt, 4, new Quaterniond(), (level, top) -> {
                        for (int side : new int[] {-4, 4}) {
                            for (BlockPos at : BlockPos.betweenClosed(top.offset(side, 0, -4), top.offset(side, 3, 4))) {
                                level.setBlock(at.immutable(), Blocks.IRON_BLOCK.defaultBlockState(), 3);
                            }
                        }
                    });
                    helper.runAfterDelay(5, () -> {
                        HeldDecks.setMoving(deck, 2.5, Vec3.ZERO);
                        helper.runAfterDelay(5, () -> {
                            // Read at a point two blocks off the axis on the deck, as the body there would be.
                            Vec3 at = deck.world(deck.local(2.0, 1.0, 0.0));
                            Vec3 axis = deck.world(deck.local(0.0, 1.0, 0.0));
                            player.teleportTo(at.x, at.y - player.getBbHeight() / 2.0, at.z);
                            Map<String, Object> spun = CortexReadings.gravity(GravityAt.on(player));
                            Vec3 centre = player.getBoundingBox().getCenter();
                            double r = Math.hypot(centre.x - axis.x, centre.z - axis.z);
                            double expected = 0.125 * 0.125 * r / com.voidreclaimer.space.GravityField.NORMAL;
                            Vec3 out = new Vec3(centre.x - axis.x, 0.0, centre.z - axis.z).normalize();
                            Vec3 pull = new Vec3(number(spun, "x"), number(spun, "y"), number(spun, "z"));
                            List<Map<String, Object>> spinSources = sources(spun);
                            String spunSeen = "the spinning deck read " + spun + ", " + r + " off its axis, " + expected + " expected";
                            deck.remove(space);
                            TestPlayers.remove(player);
                            helper.assertTrue(spinSources.size() == 1 && "spin".equals(spinSources.get(0).get("kind"))
                                    && deck.ship().getUniqueId().toString().equals(spinSources.get(0).get("from")), "not one spin source from the deck: " + spunSeen);
                            helper.assertTrue(Math.abs(number(spun, "value") - expected) < 0.05 * expected, "not the spin's pull: " + spunSeen);
                            helper.assertTrue(pull.normalize().dot(out) > 0.99, "the spin does not pull outward from its axis: " + spunSeen);
                            helper.succeed();
                        });
                    });
                });
            });
        });
    }

    /**
     * A Helm two blocks off the axis of a walled deck spun at 2.5 rad/s: its {@code getGravity()} has one {@code spin} source, from its own
     * vessel, pulling outward from the axis at its share of {@code w^2 r}. The same Helm before the spin reads nothing.
     */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theHelmReadsItsSpinningShipsPull(GameTestHelper helper) {
        BlockPos deckAt = new BlockPos(764_000, 230, 3_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, deckAt, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, deckAt, 4, new Quaterniond(), (level, top) -> {
                for (int side : new int[] {-4, 4}) {
                    for (BlockPos at : BlockPos.betweenClosed(top.offset(side, 0, -4), top.offset(side, 3, 4))) {
                        level.setBlock(at.immutable(), Blocks.IRON_BLOCK.defaultBlockState(), 3);
                    }
                }
                level.setBlock(top.offset(2, 0, 0), ModBlocks.HELM.get().defaultBlockState(), 3);
            });
            HelmPeripheral lua = new HelmPeripheral();
            helper.runAfterDelay(5, () -> {
                HelmBlockEntity helm = null;
                for (BlockPos at : com.voidreclaimer.ship.Ships.blocksOf(space, deck.ship())) {
                    if (space.getBlockEntity(at) instanceof HelmBlockEntity found) {
                        helm = found;
                    }
                }
                HelmBlockEntity aboard = helm;
                if (aboard == null) {
                    deck.remove(space);
                    helper.fail("no Helm aboard the deck");
                    return;
                }
                Map<String, Object> still = lua.getGravity(aboard);
                HeldDecks.setMoving(deck, 2.5, Vec3.ZERO);
                helper.runAfterDelay(5, () -> {
                    Map<String, Object> spun = lua.getGravity(aboard);
                    Vec3 spot = aboard.worldSpot();
                    Vec3 axis = deck.world(deck.local(0.0, 0.5, 0.0));
                    double r = Math.hypot(spot.x - axis.x, spot.z - axis.z);
                    double expected = 0.125 * 0.125 * r / com.voidreclaimer.space.GravityField.NORMAL;
                    Vec3 out = new Vec3(spot.x - axis.x, 0.0, spot.z - axis.z).normalize();
                    Vec3 pull = new Vec3(number(spun, "x"), number(spun, "y"), number(spun, "z"));
                    List<Map<String, Object>> spinSources = sources(spun);
                    String seen = "the Helm read " + spun + " spinning and " + still + " still, " + r + " off its axis, " + expected + " expected";
                    String ship = deck.ship().getUniqueId().toString();
                    deck.remove(space);
                    helper.assertTrue(number(still, "value") == 0.0 && sources(still).isEmpty(), "the still deck pulled: " + seen);
                    helper.assertTrue(spinSources.size() == 1 && "spin".equals(spinSources.get(0).get("kind")) && ship.equals(spinSources.get(0).get("from")),
                            "not one spin source from its own vessel: " + seen);
                    helper.assertTrue(Math.abs(number(spun, "value") - expected) < 0.05 * expected, "not the spin's pull: " + seen);
                    helper.assertTrue(pull.normalize().dot(out) > 0.99, "the spin does not pull outward from its axis: " + seen);
                    helper.succeed();
                });
            });
        });
    }

    /** Runs {@code then} once {@code generator} is lit, looking each tick (a new task each time), for at most {@code ticks} ticks. */
    static void whenLit(GameTestHelper helper, GravityGeneratorBlockEntity generator, int ticks, Runnable then) {
        if (generator.isLit()) {
            then.run();
        } else if (ticks <= 0) {
            helper.fail("the generator did not light, with " + generator.storedEnergy() + " FE");
        } else {
            helper.runAfterDelay(1, () -> whenLit(helper, generator, ticks - 1, then));
        }
    }
}
