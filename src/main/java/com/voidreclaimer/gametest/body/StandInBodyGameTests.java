package com.voidreclaimer.gametest.body;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.body.BodyStats;
import com.voidreclaimer.api.body.Chassis;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.api.body.ModuleStats;
import com.voidreclaimer.api.body.Socket;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.BodyRules;
import com.voidreclaimer.body.BodyView;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestBodies;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.network.ToggleFlightSettingPayload;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.space.hold.Hold;
import com.voidreclaimer.space.hold.Holds;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistrySynchronization;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryDataLoader;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The test pack's big flying bodies ({@link TestBodies}), and through them the chassis and size class fields that only a pack's or an
 * addon's body may be left to use: {@code cockpit}, {@code mirror}, {@code trim} and {@code parks_aboard}.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class StandInBodyGameTests {
    private static final String PARK_BATCH = "stand_in_parks";
    private static final List<ResourceKey<Chassis>> ALL = List.of(TestBodies.SKIFF, TestBodies.FREIGHTER, TestBodies.LEVIATHAN);

    private StandInBodyGameTests() {}

    @AfterBatch(batch = PARK_BATCH)
    public static void afterParking(ServerLevel level) {
        Config.HOLD_BODIES.set(Config.HOLD_BODIES.getDefault());
    }

    private static BodyStats stats(ServerPlayer player, BodyData body) {
        Bodies.store(player, body);
        return Bodies.stats(player);
    }

    /**
     * Each stand-in weighs, turns, flies and lasts as the body it was copied from, bare and full of modules, so what a test measured on that
     * one still holds. (Goes with the last of the three bodies.) The Leviathan has the Titan's one core less, so its energy is not compared.
     */
    @GameTest(template = "empty")
    public static void aStandInHasTheNumbersOfTheBodyItWasCopiedFrom(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 1_633_000.5, 300, 0.5);
        Map.of(TestBodies.SKIFF, BuiltinBodies.SHUTTLE, TestBodies.FREIGHTER, BuiltinBodies.SHIP, TestBodies.LEVIATHAN, BuiltinBodies.TITAN).forEach((ours, old) -> {
            for (boolean full : new boolean[] {false, true}) {
                String who = ours.location() + (full ? " full" : "");
                BodyStats is = stats(player, TestBodies.of(helper, ours, full));
                BodyStats was = stats(player, Bodies.preset(old, full));
                helper.assertTrue(is.scale() == was.scale() && is.sizeRank() == was.sizeRank() && is.coreTier() == was.coreTier(),
                        who + " has another size or core: " + is + ", not " + was);
                near(helper, who + " mass", is.mass(), was.mass());
                near(helper, who + " mass budget", is.massBudget(), was.massBudget());
                near(helper, who + " health", is.maxHealth(), was.maxHealth());
                near(helper, who + " reach", is.reach(), was.reach());
                near(helper, who + " dust room", is.dustCapacity(), was.dustCapacity());
                near(helper, who + " turn rate", is.turnRate(), was.turnRate());
                near(helper, who + " top speed", is.flight().maxSpeed(), was.flight().maxSpeed());
                near(helper, who + " acceleration", is.flight().acceleration(), was.flight().acceleration());
                if (!ours.equals(TestBodies.LEVIATHAN)) {
                    near(helper, who + " energy", is.energyCapacity(), was.energyCapacity());
                }
            }
        });
        TestPlayers.remove(player);
        helper.succeed();
    }

    private static void near(GameTestHelper helper, String what, double is, double was) {
        helper.assertTrue(Math.abs(is - was) <= 1.0E-3 * Math.max(1.0, Math.abs(was)), what + " is " + is + ", not " + was);
    }

    /** {@link TestBodies} never gives a Drone for a body that is not there: an unknown one, and one that declares nothing to build, fail the test. */
    @GameTest(template = "empty")
    public static void aBodyThatIsNotThereFailsTheTest(GameTestHelper helper) {
        ResourceKey<Chassis> nobody = ResourceKey.create(VoidReclaimerRegistries.CHASSIS, VoidReclaimer.id("no_such_body"));
        String said = refused(() -> TestBodies.of(helper, nobody));
        helper.assertTrue(said != null && said.contains("no_such_body"), "an unknown body was built, or its name not said: " + said);
        for (ResourceKey<Chassis> key : ALL) {
            BodyData body = TestBodies.of(helper, key);
            Chassis chassis = TestBodies.chassis(helper, key);
            helper.assertTrue(body.sections().keySet().equals(chassis.sockets().stream().map(Socket::id).collect(Collectors.toSet())),
                    key.location() + " is not whole: " + body.sections().keySet());
            BodyRules.Change kept = BodyRules.normalize(body, chassis);
            helper.assertTrue(kept.returned().isEmpty(), key.location() + " sheds parts of its own basic body: " + kept.returned());
        }
        helper.succeed();
    }

    private static String refused(Runnable build) {
        try {
            build.run();
            return null;
        } catch (GameTestAssertException e) {
            return e.getMessage();
        }
    }

    /** {@code key}'s layout as a client reads it: packed as the server packs its synced registries for one that logs in, and read back. */
    private static Chassis clientsChassis(GameTestHelper helper, ResourceKey<Chassis> key) {
        var access = helper.getLevel().registryAccess();
        RegistryOps<Tag> ops = RegistryOps.create(NbtOps.INSTANCE, access);
        Chassis[] read = {null};
        RegistrySynchronization.packRegistries(ops, access, Set.of(), (registry, entries) -> {
            if (registry.equals(VoidReclaimerRegistries.CHASSIS)) {
                RegistryDataLoader.RegistryData<?> data = RegistryDataLoader.SYNCHRONIZED_REGISTRIES.stream()
                        .filter(synced -> synced.key().equals(registry)).findFirst().orElseThrow();
                entries.stream().filter(entry -> entry.id().equals(key.location())).findFirst().ifPresent(entry ->
                        read[0] = (Chassis) data.elementCodec().parse(ops, entry.data().orElseThrow()).getOrThrow());
            }
        });
        helper.assertTrue(read[0] != null, key.location() + " is not among the layouts a client is sent");
        return read[0];
    }

    /** {@code cockpit}: the camera is the client's, so where a body's cockpit sits must reach it with the layout. A body with none has none there. */
    @GameTest(template = "empty")
    public static void aCockpitReachesTheClient(GameTestHelper helper) {
        Chassis.Cockpit sent = clientsChassis(helper, TestBodies.FREIGHTER).cockpit().orElse(null);
        helper.assertTrue(new Chassis.Cockpit(0.9f, -0.3f, 0f).equals(sent), "the client's freighter has the cockpit " + sent);
        helper.assertTrue(clientsChassis(helper, TestBodies.BARGE).cockpit().isEmpty(), "the client's barge has a cockpit; its file gives none");
        helper.succeed();
    }

    /** {@code mirror}: which sockets draw their section flipped is the client's to know too, for the far side of each lopsided pair and no other. */
    @GameTest(template = "empty")
    public static void aMirroredSocketReachesTheClient(GameTestHelper helper) {
        Set<String> sent = clientsChassis(helper, TestBodies.FREIGHTER).sockets().stream().filter(Socket::mirror).map(Socket::id).collect(Collectors.toSet());
        helper.assertTrue(sent.equals(Set.of("hull_2", "hull_4", "hull_6", "wing_starboard", "hardpoint_2", "hardpoint_4", "hardpoint_6")),
                "the client's freighter mirrors " + sent);
        helper.succeed();
    }

    /**
     * {@code trim} and the {@code #modules/trim} tag, with a pack's own trim (a gold nugget with a cosmetic module on it): a body that can show
     * it takes it, one with {@code "trim": false} says it can't, a cosmetic module that is no trim goes on both, and trim comes off a body
     * whose layout stops showing it.
     */
    @GameTest(template = "empty")
    public static void trimGoesOnlyOnABodyThatShowsIt(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 1_633_000.5, 300, 16.5);
        ItemStack trim = cosmetic(Items.GOLD_NUGGET);
        ItemStack plain = cosmetic(Items.IRON_NUGGET);
        for (ResourceKey<Chassis> key : ALL) {
            Bodies.store(player, TestBodies.of(helper, key));
            BodyView view = Bodies.view(player);
            BodyData.Mount mount = view.mounts().stream().filter(found -> found.kind() == ModuleKind.COSMETIC).findFirst().orElse(null);
            helper.assertTrue(mount != null, key.location() + " has no cosmetic mount");
            boolean shows = key.equals(TestBodies.FREIGHTER);
            var check = BodyRules.canInstallModule(view, mount, trim);
            helper.assertTrue(check == (shows ? BodyRules.Check.OK : BodyRules.Check.NO_TRIM), key.location() + " answered " + check + " to trim");
            check = BodyRules.canInstallModule(view, mount, plain);
            helper.assertTrue(check == BodyRules.Check.OK, key.location() + " answered " + check + " to a cosmetic module that is no trim");
            if (shows) {
                BodyData trimmed = view.data().withModule(mount, trim.copy());
                helper.assertTrue(BodyRules.normalize(trimmed, view.chassis()).returned().isEmpty(), "trim came off a body that shows it");
                helper.assertTrue(BodyRules.normalize(trimmed, view.chassis().withoutTrim()).returned().stream().anyMatch(stack -> stack.is(Items.GOLD_NUGGET)),
                        "trim stayed on a body that can't show it");
            }
        }
        TestPlayers.remove(player);
        helper.succeed();
    }

    private static ItemStack cosmetic(net.minecraft.world.item.Item item) {
        ItemStack stack = new ItemStack(item);
        stack.set(ModDataComponents.MODULE.get(), ModuleStats.simple(ModuleKind.COSMETIC, 1, 0f));
        return stack;
    }

    /**
     * {@code parks_aboard}: in a field over a floor of world blocks, its thrusters switched off, a skiff is held where it stands as a parked big
     * body; a barge, a big body whose size class says nothing of parking, in the same place is not.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = PARK_BATCH)
    public static void onlyABodyThatParksIsHeldWithItsThrustersOff(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1_632_000, 230, 3_000);
        ServerLevel space = TestPlayers.deepSpace(helper);
        Config.HOLD_BODIES.set(true);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            for (BlockPos at : BlockPos.betweenClosed(pos.offset(-13, -2, -13), pos.offset(13, 14, 13))) {
                space.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
            }
            for (BlockPos at : BlockPos.betweenClosed(pos.offset(-13, 0, -13), pos.offset(13, 0, 13))) {
                space.setBlock(at, Blocks.STONE.defaultBlockState(), 2);
            }
            HeldDecks.generatorOn(space, pos.above(), new BlockPos(0, 0, -12), 24);
            helper.runAfterDelay(5, () -> {
                Vec3 spot = new Vec3(pos.getX() + 0.5, pos.getY() + 2.0, pos.getZ() + 0.5);
                ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, spot.x, spot.y, spot.z);
                try {
                    TestBodies.wear(helper, player, TestBodies.SKIFF);
                    player.setYRot(0f);
                    player.setYHeadRot(0f);
                    Holds.decide(player);
                    helper.assertTrue(!Holds.isHeld(player), "a skiff with its thrusters on was held");
                    ToggleFlightSettingPayload.toggle(player, new ToggleFlightSettingPayload(ToggleFlightSettingPayload.Setting.THRUSTERS));
                    Holds.decide(player);
                    Hold hold = Holds.of(player);
                    helper.assertTrue(hold != null && hold.big() && Holds.isWorld(hold.ship), "a switched-off skiff was not parked on the floor: "
                            + (hold == null ? "not held" : "big " + hold.big()));
                    Holds.release(player);
                    TestBodies.wear(helper, player, TestBodies.BARGE);
                    player.setPos(spot);
                    Holds.decide(player);
                    helper.assertTrue(!Holds.isHeld(player), "a barge, whose size class does not park aboard, was held");
                } finally {
                    Holds.release(player);
                    TestPlayers.remove(player);
                }
                helper.succeed();
            });
        });
    }
}
