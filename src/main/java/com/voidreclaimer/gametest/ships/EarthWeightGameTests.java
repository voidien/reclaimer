package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.Config;
import com.voidreclaimer.earth.AtmosphericPortals;
import com.voidreclaimer.earth.EarthWeight;
import com.voidreclaimer.earth.RuinedEarth;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.ship.PilotInput;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Vector3d;

/** The words that a vessel nearing a portal is too heavy to fly on Earth ({@link EarthWeight}; Aeronautics suite). */
@GameTestHolder(AeronauticsGameTests.NAMESPACE)
@PrefixGameTestTemplate(false)
public final class EarthWeightGameTests {
    private static final String BATCH = "earth_weight";

    private EarthWeightGameTests() {}

    @AfterBatch(batch = BATCH)
    public static void putBack(ServerLevel level) {
        Config.ION_THRUST.set(Config.ION_THRUST.getDefault());
        Config.ION_AIR_THRUST.set(Config.ION_AIR_THRUST.getDefault());
    }

    /**
     * A small vessel with one Ion Thruster, its pilot at the Helm beside a lit portal: strong enough in space and too weak in Earth's air, the
     * pilot is told over the hotbar while it moves. Not one that lifts in the air too, not one with a propeller, not one with no portal near,
     * and not one lying still there, where the words would hide every other line.
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = BATCH)
    public static void aPilotNearAPortalIsToldTheVesselCantLiftOnEarth(GameTestHelper helper) {
        BlockPos origin = new BlockPos(1_825_000, 200, 3_000);
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        ServerLevel earth = server.getLevel(RuinedEarth.DIMENSION);
        ShipPortalGameTests.force(space, origin);
        BlockPos at = origin.east(6).above(2).north(8);
        String name = "vr_test_" + at.getX();
        ServerPlayer[] pilot = new ServerPlayer[1];
        List<List<Packet<?>>> told = new ArrayList<>();
        String[] sums = new String[1];
        helper.startSequence().thenIdle(5).thenExecute(() -> {
            AeronauticsGameTests.clearArea(server, space, origin);
            int x = at.getX(), y = at.getY(), z = at.getZ();
            run(server, space, at, "fill " + (x - 1) + " " + y + " " + (z - 1) + " " + (x + 1) + " " + y + " " + (z + 1) + " minecraft:stone");
            run(server, space, at, "setblock " + x + " " + (y + 1) + " " + z + " void_reclaimer:helm[facing=south]");
            run(server, space, at, "setblock " + x + " " + (y - 1) + " " + z + " void_reclaimer:ion_thruster[facing=down]");
            run(server, space, at, "sable assemble connected " + x + " " + y + " " + z);
        }).thenIdle(2).thenExecute(() -> {
            AeronauticsGameTests.nameShip(server, space, at);
            ServerSubLevel ship = StationGameTests.shipNamed(space, name);
            // Half as strong again as its weight on Earth, in space; the air there takes the whole of it at pressure 1.
            double weight = ship.getMassTracker().getMass() * 11.0;
            Config.ION_THRUST.set(weight * 1.5);
            Config.ION_AIR_THRUST.set(1.0);
            boolean strongInAir = EarthWeight.tooHeavy(space, ship, earth);
            Config.ION_AIR_THRUST.set(0.0);
            boolean weakInAir = EarthWeight.tooHeavy(space, ship, earth);
            // On the deck, beside the Helm.
            BlockPos on = AeronauticsGameTests.helmOf(helper, space, at).getBlockPos().east();
            space.setBlock(on, com.voidreclaimer.registry.ModBlocks.AIRSHIP_PROPELLER.get().defaultBlockState(), 3);
            boolean withPropeller = EarthWeight.tooHeavy(space, ship, earth);
            space.setBlock(on, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            sums[0] = "too heavy in thick air at full thrust " + strongInAir + ", weakened by it " + weakInAir + ", with a propeller " + withPropeller + ", weight " + weight;
            pilot[0] = AeronauticsGameTests.pilot(helper, space, at, PilotInput.NONE);
            told.add(TestPlayers.recordPackets(pilot[0], ClientboundSystemChatPacket.class));
        }).thenExecuteFor(90, () -> sway(space, name)).thenExecute(() -> {
            told.set(0, List.copyOf(told.get(0)));
            ShipPortalGameTests.buildFrame(space, origin, net.minecraft.core.Direction.EAST);
            helper.assertTrue(AtmosphericPortals.tryLight(space, origin.below()), "the frame did not light");
            told.add(TestPlayers.recordPackets(pilot[0], ClientboundSystemChatPacket.class));
        }).thenExecuteFor(90, () -> push(space, name, 0.0)).thenExecute(() -> {
            told.set(1, List.copyOf(told.get(1)));
            told.add(TestPlayers.recordPackets(pilot[0], ClientboundSystemChatPacket.class));
        }).thenExecuteFor(90, () -> sway(space, name)).thenExecute(() -> {
            int away = said(told.get(0)), still = said(told.get(1)), near = said(told.get(2));
            TestPlayers.stopRecording(pilot[0]);
            TestPlayers.remove(pilot[0]);
            run(server, space, at, "sable remove @e[name=" + name + ",limit=1]");
            ShipPortalGameTests.takeDownFrame(server, space, origin, net.minecraft.core.Direction.EAST);
            String facts = sums[0] + ", told " + away + " times with no portal, " + still + " times lying still beside one, " + near + " times moving there";
            helper.assertTrue(sums[0].startsWith("too heavy in thick air at full thrust false, weakened by it true, with a propeller false"), facts);
            helper.assertTrue(away == 0 && still == 0 && near >= 2, "the pilot should be told moving beside a portal, again and again, and at no other time: " + facts);
        }).thenSucceed();
    }

    /** The First Ship, as a player builds it: it can't lift itself on Earth, the reason for the words. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theFirstShipIsTooHeavyForEarth(GameTestHelper helper) {
        FirstShipGameTests.whileBuilt(helper, new BlockPos(1_827_000, 200, 3_000), (space, ship) -> {
            ServerLevel earth = space.getServer().getLevel(RuinedEarth.DIMENSION);
            helper.assertTrue(EarthWeight.tooHeavy(space, ship, earth), "the First Ship should be too heavy for Earth, mass " + ship.getMassTracker().getMass());
        });
    }

    /** Moves the vessel to and fro at half a block a second, so it ends about where it was. */
    private static void sway(ServerLevel space, String name) {
        push(space, name, space.getGameTime() / 20 % 2 == 0 ? 0.5 : -0.5);
    }

    private static void push(ServerLevel space, String name, double speed) {
        RigidBodyHandle body = RigidBodyHandle.of(StationGameTests.shipNamed(space, name));
        body.addLinearAndAngularVelocity(new Vector3d(speed, 0.0, 0.0).sub(body.getLinearVelocity(new Vector3d())), new Vector3d());
    }

    /** How many times these packets say the words over the hotbar. */
    private static int said(List<Packet<?>> packets) {
        int count = 0;
        for (Packet<?> packet : packets) {
            if (packet instanceof ClientboundSystemChatPacket line && line.overlay() && line.content().getContents() instanceof TranslatableContents words
                    && words.getKey().equals(EarthWeight.TOO_HEAVY)) {
                count++;
            }
        }
        return count;
    }

    private static void run(MinecraftServer server, ServerLevel level, BlockPos at, String command) {
        AeronauticsGameTests.command(server, level, at, command);
    }
}
