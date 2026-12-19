package com.voidreclaimer.gametest.cc;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.compat.cc.CCEventBridge;
import com.voidreclaimer.debug.ShipSpeed;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.ships.ShipSpeedLimitGameTests;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.HelmBlockEntity;
import dan200.computercraft.api.lua.LuaException;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/** The collision warning's CC side (crash damage PR 5): the Helm's {@code getCollisionWarning} and the {@code vr_ship_closing} event. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ClosingCCGameTests {
    private ClosingCCGameTests() {}

    /**
     * A deck with a Helm a computer listens to, 60 blocks short of a glass wall: set going at 40 b/s, the Helm reads 1.5 s to impact that
     * will break, and the computer hears it once; stopped, it hears that nothing is ahead.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aHelmsComputerIsWarnedOfAWallAheadAndHearsWhenItIsGone(GameTestHelper helper) {
        BlockPos pos = new BlockPos(8_100, 200, 7_700);
        ServerLevel space = ShipSpeedLimitGameTests.space(helper);
        TestAreas.inEntityTickingArea(helper, space, pos, 5, () -> {
            for (BlockPos at : BlockPos.betweenClosed(pos.offset(-8, -6, -8), pos.offset(70, 6, 8))) {
                if (!space.getBlockState(at).isAir()) {
                    space.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
                }
            }
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 3, new Quaterniond(), (level, top) -> level.setBlock(top, ModBlocks.HELM.get().defaultBlockState(), 3));
            BlockPos helm = null;
            for (BlockPos at : com.voidreclaimer.station.StationAssembly.blocksOf(space, deck.ship())) {
                if (space.getBlockEntity(at) instanceof HelmBlockEntity) {
                    helm = at.immutable();
                }
            }
            helper.assertTrue(helm != null, "the deck has no Helm");
            BlockPos at = helm;
            // The deck's blocks span x - 3 to x + 4; the wall's face is at x + 44, 40 blocks on, inside the chunks the area loads (two round pos).
            for (int dy = -3; dy <= 3; dy++) {
                for (int dz = -5; dz <= 5; dz++) {
                    space.setBlock(pos.offset(44, dy, dz), Blocks.GLASS.defaultBlockState(), 2);
                }
            }
            CCPeripheralGameTests.TestComputer aboard = new CCPeripheralGameTests.TestComputer("back");
            try {
                helper.assertTrue(Boolean.TRUE.equals(CCPeripheralGameTests.Lookup.whole(space, at).call(aboard, "listen")[0]), "the Helm would not listen");
            } catch (LuaException e) {
                throw new IllegalStateException("listen() failed", e);
            }
            // Set a tick early: the computers' look may already have run this tick (one look a tick for a vessel), at rest.
            helper.runAfterDelay(4, () -> ShipSpeed.set(deck.ship(), new Vec3(40, 0, 0)));
            helper.runAfterDelay(5, () -> {
                ShipSpeed.set(deck.ship(), new Vec3(40, 0, 0));
                // A main-thread function: called straight, as the orbit tests call getOrbit (the lookup has no Lua machine to wait on).
                Object read = space.getBlockEntity(at) instanceof HelmBlockEntity entity
                        ? new com.voidreclaimer.compat.cc.HelmPeripheral().getCollisionWarning(entity) : null;
                if (!(read instanceof Map<?, ?>)) {
                    var body = dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(deck.ship());
                    helper.fail("getCollisionWarning gave no table at 40 b/s toward the wall: " + read + "; a fresh look: "
                            + com.voidreclaimer.ship.ClosingWarning.look(space, deck.ship()) + "; the Helm's ship is the deck's: "
                            + (com.voidreclaimer.ship.Ships.shipAt(space, at) == deck.ship()) + "; speed "
                            + (body == null ? "no body" : body.getLinearVelocity(new org.joml.Vector3d()).length())
                            + "; box " + com.voidreclaimer.ship.motion.ShipCatchUp.box(deck.ship())
                            + "; loaded reach from its middle " + com.voidreclaimer.station.SensorRay.loadedReach(
                                    com.voidreclaimer.ship.motion.ShipCatchUp.box(deck.ship()).getCenter(), new Vec3(1, 0, 0), 400,
                                    (cx, cz) -> space.getChunkSource().hasChunk(cx, cz))
                            + "; glass at the wall: " + space.getBlockState(pos.offset(44, 0, 0))
                            + "; a plain clip: " + space.clip(new net.minecraft.world.level.ClipContext(
                                    com.voidreclaimer.ship.motion.ShipCatchUp.box(deck.ship()).getCenter().add(6, 0, 0),
                                    com.voidreclaimer.ship.motion.ShipCatchUp.box(deck.ship()).getCenter().add(100, 0, 0),
                                    net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE,
                                    net.minecraft.world.phys.shapes.CollisionContext.empty())).getBlockPos());
                }
                Map<?, ?> warning = (Map<?, ?>) read;
                double seconds = ((Number) warning.get("timeToImpact")).doubleValue();
                helper.assertTrue(Math.abs(seconds - 0.95) < 0.1 && Boolean.TRUE.equals(warning.get("willBreak"))
                        && "minecraft:glass".equals(warning.get("block")), "not 0.95 s to glass that breaks: " + warning);
                helper.runAfterDelay(6, () -> {
                    ShipSpeed.set(deck.ship(), Vec3.ZERO);
                    List<Object[]> heard = aboard.events.stream().filter(event -> CCEventBridge.SHIP_CLOSING.equals(event[0])).toList();
                    helper.assertTrue(heard.size() == 1 && Boolean.TRUE.equals(heard.get(0)[4]),
                            "the computer did not hear one warning that breaks: " + heard.size());
                    helper.runAfterDelay(6, () -> {
                        List<Object[]> after = aboard.events.stream().filter(event -> CCEventBridge.SHIP_CLOSING.equals(event[0])).toList();
                        try {
                            CCPeripheralGameTests.Lookup.whole(space, at).call(aboard, "stopListening");
                        } catch (LuaException e) {
                            throw new IllegalStateException("stopListening() failed", e);
                        }
                        deck.remove(space);
                        helper.assertTrue(after.size() == 2 && ((Number) after.get(1)[2]).doubleValue() < 0,
                                "stopped, the computer did not hear once that nothing is ahead: " + after.size());
                        helper.succeed();
                    });
                });
            });
        });
    }
}
