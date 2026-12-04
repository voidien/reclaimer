package com.voidreclaimer.gametest.body;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.station.ArtificialMassBlockEntity;
import com.voidreclaimer.station.MassPull;
import com.voidreclaimer.station.MassRules;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/** Gravity fields pulling a vessel through its Artificial Mass blocks ({@code station/MassPull}, held bodies plan Track G4). */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MassPullGameTests {
    /** How long the fields push before each reading, in ticks. */
    private static final int TICKS = 20;

    private MassPullGameTests() {}

    private static void massOn(ServerLevel level, BlockPos at) {
        level.setBlock(at, ModBlocks.ARTIFICIAL_MASS.get().defaultBlockState(), 3);
        if (level.getBlockEntity(at) instanceof ArtificialMassBlockEntity mass) {
            mass.energy().receiveEnergy(mass.energyCapacity(), false);
        }
    }

    private static List<ArtificialMassBlockEntity> massesAboard(ServerLevel level, HeldDecks.Deck deck) {
        List<ArtificialMassBlockEntity> out = new ArrayList<>();
        for (BlockPos at : Ships.blocksOf(level, deck.ship())) {
            if (level.getBlockEntity(at) instanceof ArtificialMassBlockEntity mass) {
                out.add(mass);
            }
        }
        return out;
    }

    private static Vec3 speed(HeldDecks.Deck deck) {
        Vector3d speed = RigidBodyHandle.of(deck.ship()).getLinearVelocity(new Vector3d());
        return new Vec3(speed.x, speed.y, speed.z);
    }

    /**
     * Two decks, each with a running Gravity Generator, one of them with two Artificial Mass blocks either side of it: in a second the
     * one with mass blocks is pushed down its own field by the weight of two blocks, without turning, and the one without stays put.
     * Then its mass blocks are set to nothing, and it drifts on no faster.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "mass_pull")
    public static void fieldsPullAVesselByItsMassBlocksAndNoOther(GameTestHelper helper) {
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        BlockPos withMass = new BlockPos(341_000, 230, 5_000);
        BlockPos without = new BlockPos(341_100, 230, 5_000);
        TestAreas.inEntityTickingArea(helper, space, withMass, 2, () -> TestAreas.inEntityTickingArea(helper, space, without, 2, () -> {
            HeldDecks.Deck pulled = HeldDecks.build(space, withMass, 2, new Quaterniond(), (level, top) -> {
                HeldDecks.generatorOn(level, top, BlockPos.ZERO, 8);
                massOn(level, top.offset(-2, 0, 0));
                massOn(level, top.offset(2, 0, 0));
            });
            HeldDecks.Deck plain = HeldDecks.build(space, without, 2, new Quaterniond(), (level, top) -> HeldDecks.generatorOn(level, top, BlockPos.ZERO, 8));
            // A moment for the blocks to light and the fields to be made, then the readings start from whatever speed that gave.
            helper.runAfterDelay(10, () -> {
                Vec3 before = speed(pulled);
                double mass = pulled.ship().getMassTracker().getMass();
                helper.runAfterDelay(TICKS, () -> {
                    Vec3 gained = speed(pulled).subtract(before);
                    Vec3 pushed = MassPull.pushed(pulled.ship());
                    double spin = Math.toDegrees(RigidBodyHandle.of(pulled.ship()).getAngularVelocity(new Vector3d()).length());
                    double plainSpeed = speed(plain).length();
                    double expected = MassRules.NORMAL_PER_SECOND * 2.0 * Config.MASS_KILOGRAMS.get() / mass * TICKS / 20.0;
                    List<ArtificialMassBlockEntity> masses = massesAboard(space, pulled);
                    String text = String.format(Locale.ROOT, "vessel of %.0f kg with %d mass blocks (%d loaded) pushed by %s: gained %s b/s in %d ticks (expected %.3f down), spinning %.2f deg/s; the one without at %.4f b/s, pushed by %s",
                            mass, masses.size(), MassPull.blocks(space), pushed, gained, TICKS, expected, spin, plainSpeed, MassPull.pushed(plain.ship()));
                    VoidReclaimer.LOGGER.info("MASSPULL: {}", text);
                    helper.assertTrue(masses.size() == 2 && masses.stream().allMatch(ArtificialMassBlockEntity::isLit), "two mass blocks run aboard: " + text);
                    // debug mass: the pulled vessel with its two blocks, each in normal gravity, and its push; the plain one is not listed.
                    // Other tests' vessels are in the readout too: it is the whole dimension's.
                    List<String> all = com.voidreclaimer.debug.MassReadout.lines(space);
                    String own = pulled.ship().getUniqueId().toString().substring(0, 8);
                    int head = java.util.stream.IntStream.range(0, all.size()).filter(i -> all.get(i).contains(" " + own + ":")).findFirst().orElse(-1);
                    String readout = head < 0 ? "not listed: " + all : String.join(" | ", all.subList(head, Math.min(all.size(), head + 3)));
                    helper.assertTrue(readout.contains("2 mass blocks (2 running), pushed by (0.00, -2.00, 0.00)")
                                    && readout.split("running, mass 1.00, gravity \\(0.00, -1.00, 0.00\\) g \\(1.00\\)", -1).length == 3
                                    && all.stream().noneMatch(line -> line.contains(plain.ship().getUniqueId().toString().substring(0, 8))),
                            "debug mass lists the pulled vessel, its blocks' gravity and its push, and not the plain one: " + readout);
                    var gravity = new com.voidreclaimer.compat.cc.ArtificialMassPeripheral().getGravity(masses.get(0));
                    helper.assertTrue(Math.abs(gravity.get("y") + 1.0) < 0.001 && gravity.get("x") == 0.0 && gravity.get("z") == 0.0, "a computer reads normal gravity straight down at the block: " + gravity + "; " + text);
                    // Goggles: the gravity where the block stands, which a client has from the block's update tag alone.
                    ArtificialMassBlockEntity first = masses.get(0);
                    String goggles = first.goggleLines().stream().map(net.minecraft.network.chat.Component::getString).toList().toString();
                    ArtificialMassBlockEntity seen = new ArtificialMassBlockEntity(first.getBlockPos(), first.getBlockState());
                    seen.loadWithComponents(first.getUpdateTag(space.registryAccess()), space.registryAccess());
                    String seenLines = seen.goggleLines().stream().map(net.minecraft.network.chat.Component::getString).toList().toString();
                    helper.assertTrue(goggles.contains("Gravity here 100%, pulling down") && seenLines.contains("Gravity here 100%, pulling down")
                                    && !first.saveWithoutMetadata(space.registryAccess()).contains("pull_face") && seen.gravityPercent() == 100 && !first.saveWithoutMetadata(space.registryAccess()).contains("gravity"),
                            "the goggles show normal gravity at the block and which way it pulls, a client is sent both and neither is saved: " + goggles + "; a client has " + seenLines);
                    helper.assertTrue(Math.abs(pushed.y + 2.0) < 0.01 && Math.abs(pushed.x) < 0.01 && Math.abs(pushed.z) < 0.01, "its own field pulls two full blocks straight down: " + text);
                    helper.assertTrue(Math.abs(gained.y + expected) < expected * 0.1 && Math.abs(gained.x) < expected * 0.02 && Math.abs(gained.z) < expected * 0.02,
                            "a vessel with mass blocks is pushed down its field by their weight: " + text);
                    helper.assertTrue(spin < 0.5, "two blocks either side of the middle don't turn it: " + text);
                    helper.assertTrue(plainSpeed < 0.001 && MassPull.pushed(plain.ship()).lengthSqr() == 0.0, "a vessel with no mass block stays put: " + text);
                    masses.forEach(block -> block.setMass(0.0));
                    helper.runAfterDelay(2, () -> {
                        Vec3 off = speed(pulled);
                        helper.runAfterDelay(TICKS, () -> {
                            Vec3 after = speed(pulled).subtract(off);
                            String then = String.format(Locale.ROOT, "set to no mass it gained %s b/s in %d ticks, pushed by %s", after, TICKS, MassPull.pushed(pulled.ship()));
                            VoidReclaimer.LOGGER.info("MASSPULL: {}", then);
                            helper.assertTrue(after.length() < expected * 0.01 && MassPull.pushed(pulled.ship()).lengthSqr() == 0.0, "mass blocks set to nothing are pushed no more: " + then);
                            pulled.remove(space);
                            plain.remove(space);
                            helper.succeed();
                        });
                    });
                });
            });
        }));
    }

    /**
     * A vessel flying down its own deck field is still pushed by it every tick at 29 blocks a second, which the test sets itself
     * ({@code ShipSpeed.set}; the config's {@code ships.speedLimit} is 200 by default, so the test never meets the limit): its fields
     * are placed once a tick and trail it by a block and a half there, which once put its mass blocks out of its own field.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "mass_pull")
    public static void aFastVesselDoesNotOutrunItsOwnField(GameTestHelper helper) {
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        BlockPos at = new BlockPos(341_200, 230, 5_000);
        TestAreas.inEntityTickingArea(helper, space, at, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, at, 2, new Quaterniond(), (level, top) -> {
                HeldDecks.generatorOn(level, top, BlockPos.ZERO, 8);
                massOn(level, top.offset(-2, 0, 0));
                massOn(level, top.offset(2, 0, 0));
            });
            helper.runAfterDelay(10, () -> {
                massesAboard(space, deck).forEach(block -> block.setMass(0.05));
                com.voidreclaimer.debug.ShipSpeed.set(deck.ship(), new Vec3(0, -29, 0));
                int[] pushedSteps = {0};
                int[] steps = {0};
                Runnable[] watch = new Runnable[1];
                watch[0] = () -> {
                    steps[0]++;
                    if (Math.abs(MassPull.pushed(deck.ship()).y + 0.1) < 0.001) {
                        pushedSteps[0]++;
                    }
                    if (steps[0] < 70) {
                        helper.runAfterDelay(1, () -> watch[0].run());
                        return;
                    }
                    String text = String.format(Locale.ROOT, "at %s b/s its field pushed it in %d of %d ticks, last by %s", speed(deck), pushedSteps[0], steps[0], MassPull.pushed(deck.ship()));
                    VoidReclaimer.LOGGER.info("MASSPULL: {}", text);
                    helper.assertTrue(speed(deck).y < -29.9, "the vessel flies down past the 29 blocks a second it was set to: " + text);
                    helper.assertTrue(pushedSteps[0] == steps[0], "a fast vessel is pushed by its own field every tick: " + text);
                    deck.remove(space);
                    helper.succeed();
                };
                helper.runAfterDelay(2, () -> watch[0].run());
            });
        });
    }

    /**
     * The screen (the owner's answer of 2026-11-10): a right-click opens it, never for a spectator; its buttons step the mass by 5% or
     * a shift-click's 25%, kept to 0 up to 1; a button it does not have changes nothing; and it closes for a player who has gone.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "mass_pull")
    public static void aScreenSetsTheMass(GameTestHelper helper) {
        BlockPos pos = new BlockPos(341_300, 230, 5_000);
        TestAreas.inEntityTickingArea(helper, pos, 2, () -> {
            ServerLevel level = TestPlayers.deepSpace(helper);
            level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            massOn(level, pos);
            ArtificialMassBlockEntity mass = (ArtificialMassBlockEntity) level.getBlockEntity(pos);
            var player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 2, pos.getZ() + 0.5);
            try {
                var hit = new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(pos), net.minecraft.core.Direction.UP, pos, false);
                player.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
                boolean spectator = player.openMenu(mass).isPresent();
                player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                level.getBlockState(pos).useWithoutItem(level, player, hit);
                helper.assertTrue(!spectator && player.containerMenu instanceof com.voidreclaimer.station.ArtificialMassMenu && player.containerMenu.stillValid(player),
                        "a right-click did not open the screen, or a spectator opened it (" + spectator + "): " + player.containerMenu);
                var menu = (com.voidreclaimer.station.ArtificialMassMenu) player.containerMenu;
                var written = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), level.registryAccess());
                mass.writeClientSideData(menu, written);
                helper.assertTrue(written.readBlockPos().equals(pos), "the client's menu is not told where the block is");
                java.util.function.IntConsumer press = button -> helper.assertTrue(menu.clickMenuButton(player, button), "button " + button + " did nothing");
                press.accept(com.voidreclaimer.station.ArtificialMassMenu.button(false, false));
                double less = mass.mass();
                press.accept(com.voidreclaimer.station.ArtificialMassMenu.button(false, true));
                double lessBig = mass.mass();
                press.accept(com.voidreclaimer.station.ArtificialMassMenu.button(true, false));
                double more = mass.mass();
                for (int i = 0; i < 5; i++) {
                    press.accept(com.voidreclaimer.station.ArtificialMassMenu.button(false, true));
                }
                double none = mass.mass();
                press.accept(com.voidreclaimer.station.ArtificialMassMenu.button(true, true));
                helper.assertTrue(less == 0.95 && lessBig == 0.7 && more == 0.75 && none == 0.0 && mass.mass() == 0.25,
                        "the buttons left the mass " + less + ", " + lessBig + ", " + more + ", " + none + ", " + mass.mass());
                helper.assertTrue(!menu.clickMenuButton(player, 4) && !menu.clickMenuButton(player, -1) && mass.mass() == 0.25, "a button the screen does not have changed the mass: " + mass.mass());
                player.teleportTo(pos.getX() + 40.5, pos.getY() + 2, pos.getZ() + 0.5);
                helper.assertTrue(!menu.stillValid(player), "the screen stays open for a player 40 blocks away");
                player.closeContainer();
            } finally {
                TestPlayers.remove(player);
                level.removeBlock(pos, false);
            }
            helper.succeed();
        });
    }

    /** A pulled mass an addon might write: a block entity, not placed, that the fields pull by whatever the test sets. */
    private static final class TestMass extends net.minecraft.world.level.block.entity.BlockEntity implements com.voidreclaimer.api.gravity.PulledMass {
        private volatile double pulled;

        private TestMass(ServerLevel level, BlockPos pos) {
            super(com.voidreclaimer.registry.ModBlockEntities.DENSE_CORE.get(), pos, ModBlocks.DENSE_CORE.get().defaultBlockState());
            setLevel(level);
        }

        @Override
        public double pulledMass() {
            return pulled;
        }
    }

    /**
     * The extension point {@code api.gravity.PulledMass} (the owner's answer of 2026-11-11): a block entity an addon wrote is pulled
     * through the API alone. Aboard a deck with a running generator and no Artificial Mass block, it comes with {@code add} and the
     * deck is pushed down its field by one block's weight; asking for five blocks' is held to one; set to nothing it is pushed no
     * more; and it goes with {@code remove}.
     */
    @GameTest(template = "empty", timeoutTicks = 400, batch = "mass_pull")
    public static void anAddonsPulledMassPullsItsVesselHeldToOneBlock(GameTestHelper helper) {
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        BlockPos at = new BlockPos(341_400, 230, 5_000);
        TestAreas.inEntityTickingArea(helper, space, at, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, at, 2, new Quaterniond(), (level, top) -> HeldDecks.generatorOn(level, top, BlockPos.ZERO, 8));
            // In the deck's own plot, the block over its generator: a place aboard, where assembly moved the deck's blocks to.
            BlockPos plot = BlockPos.containing(deck.top().add(0.0, 1.5, 0.0));
            helper.runAfterDelay(10, () -> {
                int loaded = MassPull.blocks(space);
                Vec3 idle = MassPull.pushed(deck.ship());
                TestMass mass = new TestMass(space, plot);
                mass.pulled = 1.0;
                com.voidreclaimer.api.gravity.PulledMass.add(mass);
                int added = MassPull.blocks(space);
                boolean listed = MassPull.loaded(space).contains(mass);
                Vec3 before = speed(deck);
                double kilograms = deck.ship().getMassTracker().getMass();
                helper.runAfterDelay(TICKS, () -> {
                    Vec3 one = MassPull.pushed(deck.ship());
                    Vec3 gained = speed(deck).subtract(before);
                    double expected = MassRules.NORMAL_PER_SECOND * Config.MASS_KILOGRAMS.get() / kilograms * TICKS / 20.0;
                    mass.pulled = 5.0;
                    helper.runAfterDelay(3, () -> {
                        Vec3 five = MassPull.pushed(deck.ship());
                        mass.pulled = 0.0;
                        helper.runAfterDelay(3, () -> {
                            Vec3 none = MassPull.pushed(deck.ship());
                            com.voidreclaimer.api.gravity.PulledMass.remove(mass);
                            int removed = MassPull.blocks(space);
                            boolean unlisted = !MassPull.loaded(space).contains(mass);
                            String text = String.format(Locale.ROOT, "before it came the deck was pushed by %s; %d mass blocks loaded, %d with it, %d after; at 1 pushed by %s and gained %s b/s in %d ticks "
                                    + "(expected %.3f down); at 5 pushed by %s; at 0 pushed by %s", idle, loaded, added, removed, one, gained, TICKS, expected, five, none);
                            VoidReclaimer.LOGGER.info("MASSPULL addon: {}", text);
                            deck.remove(space);
                            helper.assertTrue(idle.lengthSqr() == 0.0, "a deck with no mass of any kind is pushed: " + text);
                            // Its own block, not the count: the other tests of the batch load and unload theirs meanwhile (a run of
                            // 2026-11-30 read 2 loaded, 3 with it and 4 after).
                            helper.assertTrue(listed && unlisted, "add and remove do not list and unlist it (listed " + listed + ", unlisted " + unlisted
                                    + "): " + text);
                            helper.assertTrue(Math.abs(one.y + 1.0) < 0.01 && Math.abs(one.x) < 0.01 && Math.abs(one.z) < 0.01, "an addon's mass of 1 is not pulled as one block: " + text);
                            helper.assertTrue(Math.abs(gained.y + expected) < expected * 0.1, "the deck did not gain one block's push: " + text);
                            helper.assertTrue(Math.abs(five.y + 1.0) < 0.01, "an addon's mass of 5 is not held to one block: " + text);
                            helper.assertTrue(none.lengthSqr() == 0.0, "an addon's mass of 0 is still pulled: " + text);
                            helper.succeed();
                        });
                    });
                });
            });
        });
    }
}
