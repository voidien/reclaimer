package com.voidreclaimer.gametest.body;

import com.voidreclaimer.flight.Handling;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestBodies;
import com.voidreclaimer.gametest.TestPlayers;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.server.level.ServerLevel;
import com.voidreclaimer.flight.ThrusterFlight;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.Chassis;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.api.body.ModuleStats;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.BodyRules;
import com.voidreclaimer.body.BodyView;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.api.body.BodyStats;
import com.voidreclaimer.energy.Energy;
import com.voidreclaimer.energy.EnergyData;
import com.voidreclaimer.energy.EnergyRules;
import com.voidreclaimer.flight.AfterburnerState;
import com.voidreclaimer.flight.Afterburners;
import com.voidreclaimer.flight.FlightInput;
import com.voidreclaimer.api.body.FlightStats;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModItems;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Utility modules: always on, in the mounts every body's core section offers. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class UtilityModuleGameTests {
    private UtilityModuleGameTests() {}

    private static ItemStack utility() {
        ItemStack stack = new ItemStack(ModItems.BRASS_TRIM.get());
        stack.set(ModDataComponents.MODULE.get(), ModuleStats.simple(ModuleKind.UTILITY, 1, 0.1f));
        return stack;
    }

    /**
     * A Mech wears trim on every cosmetic mount it has; a Drone, a Colossus and the pack's bodies whose chassis say no refuse it, and it comes off a body that
     * changes to one that refuses it. The refusal's line and the trims' own name the Mech, so they are only true while this is.
     */
    @GameTest(template = "empty")
    public static void onlyABodyThatShowsTrimWearsIt(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 193_000.5, 300, 8.5);
        ItemStack[] trims = {new ItemStack(ModItems.BRASS_TRIM.get()), new ItemStack(ModItems.COGWHEEL_CROWN.get())};
        for (var key : List.of(BuiltinBodies.DRONE, BuiltinBodies.COLOSSUS, TestBodies.SKIFF, TestBodies.LEVIATHAN, BuiltinBodies.DIVER, BuiltinBodies.MECH)) {
            TestBodies.wear(helper, player, key);
            BodyView view = Bodies.view(player);
            List<BodyData.Mount> mounts = view.mounts().stream().filter(found -> found.kind() == ModuleKind.COSMETIC).toList();
            helper.assertTrue(!mounts.isEmpty(), key.location() + " has no cosmetic mount to try");
            BodyRules.Check expected = key.equals(BuiltinBodies.MECH) || key.equals(BuiltinBodies.DIVER) ? BodyRules.Check.OK : BodyRules.Check.NO_TRIM;
            for (BodyData.Mount mount : mounts) {
                for (ItemStack trim : trims) {
                    var check = BodyRules.canInstallModule(view, mount, trim);
                    helper.assertTrue(check == expected, key.location() + " answered " + check + " to " + trim + " on " + mount);
                }
            }
        }
        BodyView mech = Bodies.view(player);
        BodyData.Mount mount = mech.mounts().stream().filter(found -> found.kind() == ModuleKind.COSMETIC).findFirst().orElseThrow();
        var change = BodyRules.normalize(mech.data().withModule(mount, trims[0]), mech.chassis().withoutTrim());
        helper.assertTrue(change.returned().stream().anyMatch(stack -> stack.is(ModItems.BRASS_TRIM.get())), "trim stayed on a body that can't show it");
        TestPlayers.remove(player);
        helper.succeed();
    }

    /**
     * A body that takes trim shows it: where a built-in body is drawn as one whole model ({@code body_rigs/<rig>.json}), its rig gives each trim
     * module a place on each cosmetic mount, and names the shape to draw of a model that has several. Without one the trim would be worn unseen.
     */
    @GameTest(template = "empty")
    public static void everyTrimAWholeModelBodyTakesHasAPlaceOnIt(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 193_000.5, 300, 24.5);
        int places = 0;
        for (var key : BuiltinBodies.CHASSIS.keySet()) {
            var rig = asset("body_rigs/" + key.location().getPath() + ".json");
            if (rig == null || !BuiltinBodies.CHASSIS.get(key).trim()) {
                continue;
            }
            Bodies.store(player, Bodies.preset(key));
            for (BodyData.Mount mount : Bodies.view(player).mounts()) {
                if (mount.kind() != ModuleKind.COSMETIC) {
                    continue;
                }
                boolean core = mount.socket().equals(Bodies.view(player).data().coreSocket());
                String name = (core ? "" : mount.socket() + "__") + "mount_cosmetic_" + (mount.index() + 1);
                for (var trim : net.minecraft.core.registries.BuiltInRegistries.ITEM.getTagOrEmpty(com.voidreclaimer.registry.ModTags.TRIM_MODULES)) {
                    var id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(trim.value());
                    if (!id.getNamespace().equals(VoidReclaimer.MOD_ID)) {
                        continue;
                    }
                    var place = rig.getAsJsonObject("mounts").getAsJsonObject(name + "/" + id);
                    helper.assertTrue(place != null, key.location() + " wears " + id + " on " + name + " and its rig has no place for it");
                    long shapes = shapes(id.getPath()).stream().filter(shape -> shape.matches(id.getPath() + "_(drone|mech|ship|diver)")).count();
                    helper.assertTrue(shapes == 0 || place.has("part") && shapes(id.getPath()).contains(place.get("part").getAsString()),
                            id + " has " + shapes + " shapes and " + key.location() + "'s rig names none of them");
                    places++;
                }
            }
        }
        helper.assertTrue(places >= 6, "only " + places + " places read: no whole-model body takes trim?");
        TestPlayers.remove(player);
        helper.succeed();
    }

    /**
     * Every module a Drone or a Mech carries has a place on each of its looks, so none goes missing when a better core changes what it is
     * drawn as. Their core is the light in their own chest, so it alone has none.
     */
    @GameTest(template = "empty")
    public static void everyModuleOfTheDroneAndTheMechHasAPlaceOnBothTheirLooks(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 192_000.5, 300, 40.5);
        java.util.Set<String> missing = new java.util.TreeSet<>();
        for (var body : List.of(BuiltinBodies.DRONE, BuiltinBodies.MECH)) {
            String own = body.location().getPath();
            Bodies.store(player, Bodies.preset(body));
            BodyView view = Bodies.view(player);
            List<String> rigs = new java.util.ArrayList<>(List.of(own));
            asset("body_rigs/" + own + ".json").getAsJsonArray("looks").forEach(look -> rigs.add(look.getAsJsonObject().get("rig").getAsString().split(":")[1]));
            helper.assertTrue(rigs.size() == 2, "the " + own + " has " + rigs + " for looks");
            for (BodyData.Mount mount : view.mounts()) {
                boolean core = mount.socket().equals(view.data().coreSocket());
                String name = (core ? "" : mount.socket() + "__") + "mount_" + mount.kind().getSerializedName() + "_" + (mount.index() + 1);
                for (String rig : rigs) {
                    if (mount.kind() != ModuleKind.CORE && !asset("body_rigs/" + rig + ".json").getAsJsonObject("mounts").has(name)) {
                        missing.add(rig + " " + name);
                    }
                }
            }
            int least = body == BuiltinBodies.DRONE ? 11 : 14;
            helper.assertTrue(view.mounts().size() >= least, "the " + own + " offers " + view.mounts().size() + " mounts");
        }
        TestPlayers.remove(player);
        helper.assertTrue(missing.isEmpty(), "modules with no place on the model: " + missing);
        helper.succeed();
    }

    /** A body no Uplink fits is told by {@code scene orbit aboard wake} which body to take, and the Uplink fits that one. */
    @GameTest(template = "empty")
    public static void theWakeSceneNamesABodyAnUplinkFits(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 193_000.5, 300, 40.5);
        Bodies.store(player, Bodies.preset(BuiltinBodies.DRONE));
        String told = com.voidreclaimer.debug.OrbitWake.uplink(player);
        var named = java.util.regex.Pattern.compile("body preset @s ([a-z]+),").matcher(String.valueOf(told));
        helper.assertTrue(named.find(), "a Drone was told no body to take: " + told);
        helper.assertTrue(named.group(1).equals("mech"), "the hint names " + named.group(1) + ", not the smallest body that takes an Uplink");
        Bodies.store(player, Bodies.preset(ResourceKey.create(com.voidreclaimer.api.VoidReclaimerRegistries.CHASSIS, VoidReclaimer.id(named.group(1)))));
        String then = com.voidreclaimer.debug.OrbitWake.uplink(player);
        helper.assertTrue(then != null && then.startsWith("Fitted an Uplink module"), "the body the hint names was told: " + then);
        TestPlayers.remove(player);
        helper.succeed();
    }

    /** The bones of a module's model that sit right under its top one. */
    private static List<String> shapes(String module) {
        List<String> names = new java.util.ArrayList<>();
        for (var bone : asset("geo/module/" + module + ".geo.json").getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones")) {
            if (bone.getAsJsonObject().has("parent")) {
                names.add(bone.getAsJsonObject().get("name").getAsString());
            }
        }
        return names;
    }

    /** One of our asset files, read off the classpath as the GameTest server loads no assets; null when there is none. */
    @javax.annotation.Nullable
    private static com.google.gson.JsonObject asset(String path) {
        try (var in = UtilityModuleGameTests.class.getResourceAsStream("/assets/void_reclaimer/" + path)) {
            return in == null ? null : com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    /** In flight, through the real step: drift off the nose goes faster, the side keys push harder, the nose gets little, and wear fades it. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void rcsJetsTrimDriftAndPushSideways(GameTestHelper helper) {
        BlockPos origin = new BlockPos(191_200, 300, 8);
        TestAreas.inLoadedArea(helper, origin, 2, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            Bodies.store(player, Bodies.starter());
            FlightInput forward = FlightInput.of(true, false, false, false, false, false);
            FlightInput right = FlightInput.of(false, false, false, true, false, false);
            net.minecraft.world.phys.Vec3 nose = com.voidreclaimer.flight.FlightPhysics.thrustDirection(com.voidreclaimer.body.BodyTurning.of(player).pitch(), com.voidreclaimer.body.BodyTurning.of(player).yaw(), forward);
            net.minecraft.world.phys.Vec3 across = nose.cross(new net.minecraft.world.phys.Vec3(0.0, 1.0, 0.0)).normalize();
            net.minecraft.world.phys.Vec3 drifting = nose.scale(0.1).add(across.scale(0.3));
            double driftBefore = ThrusterFlight.step(player, drifting, forward).dot(across);
            double sideBefore = ThrusterFlight.step(player, net.minecraft.world.phys.Vec3.ZERO, right).length();
            double noseBefore = ThrusterFlight.step(player, net.minecraft.world.phys.Vec3.ZERO, forward).length();

            BodyView bare = Bodies.view(player);
            BodyData.Mount mount = bare.mounts().stream().filter(found -> found.kind() == ModuleKind.THRUSTER && bare.data().module(found).isEmpty()).findFirst().orElseThrow();
            BodyData fitted = bare.data().withModule(mount, new ItemStack(ModItems.RCS_JETS.get()));
            Bodies.store(player, fitted);
            double driftAfter = ThrusterFlight.step(player, drifting, forward).dot(across);
            double sideAfter = ThrusterFlight.step(player, net.minecraft.world.phys.Vec3.ZERO, right).length();
            double noseAfter = ThrusterFlight.step(player, net.minecraft.world.phys.Vec3.ZERO, forward).length();
            double sideGain = sideAfter - sideBefore;
            double noseGain = noseAfter - noseBefore;
            // More than the 0.01 of plain brake the jets bring: the rest is what they do off the nose.
            double trimmed = (driftBefore - driftAfter) * Bodies.stats(player).mass();
            helper.assertTrue(trimmed > 0.05, "the drift went from " + driftBefore + " to " + driftAfter + ", a force of " + trimmed);
            helper.assertTrue(sideGain > noseGain * 2.0, "the side keys gained " + sideGain + ", the nose " + noseGain);

            ItemStack section = fitted.section(mount.socket());
            Bodies.store(player, fitted.withSection(mount.socket(), com.voidreclaimer.body.Wear.withCondition(section, 0f)));
            double wornExtra = ThrusterFlight.step(player, net.minecraft.world.phys.Vec3.ZERO, right).length() - ThrusterFlight.step(player, net.minecraft.world.phys.Vec3.ZERO, forward).length();
            helper.assertTrue(wornExtra < (sideAfter - noseAfter) * 0.9, "a worn section left the side keys " + wornExtra + " of " + (sideAfter - noseAfter));
            // The jets worn right out on a sound section do nothing either.
            Bodies.store(player, fitted.withModule(mount, com.voidreclaimer.body.Wear.withCondition(fitted.module(mount), 0f)));
            double moduleWornExtra = ThrusterFlight.step(player, net.minecraft.world.phys.Vec3.ZERO, right).length() - ThrusterFlight.step(player, net.minecraft.world.phys.Vec3.ZERO, forward).length();
            helper.assertTrue(moduleWornExtra < (sideAfter - noseAfter) * 0.1, "worn-out jets left the side keys " + moduleWornExtra + " of " + (sideAfter - noseAfter));
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /** A Drone and a Mech take a Compact Gyro and roll faster with it; a worn section takes some of that away again. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aCompactGyroRollsASmallBodyFaster(GameTestHelper helper) {
        BlockPos origin = new BlockPos(192_800, 300, 8);
        TestAreas.inLoadedArea(helper, origin, 2, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            ItemStack gyro = new ItemStack(ModItems.COMPACT_GYRO.get());
            for (ResourceKey<Chassis> chassis : java.util.List.of(BuiltinBodies.DRONE, BuiltinBodies.MECH)) {
                TestBodies.wear(helper, player, chassis);
                BodyView bare = Bodies.view(player);
                BodyData.Mount mount = bare.mounts().stream().filter(found -> found.kind() == ModuleKind.UTILITY).findFirst().orElseThrow();
                BodyData empty = bare.data().withModule(mount, ItemStack.EMPTY);
                Bodies.store(player, empty);
                helper.assertTrue(BodyRules.canInstallModule(Bodies.view(player), mount, gyro) == BodyRules.Check.OK,
                        chassis + " won't take it: " + BodyRules.canInstallModule(Bodies.view(player), mount, gyro));
                helper.assertTrue(Bodies.stats(player).rollBoost() == 0f, chassis + " has a roll boost of " + Bodies.stats(player).rollBoost() + " with no gyro");
                double before = com.voidreclaimer.flight.ThrusterFlight.rollPerTick(player);
                BodyData fitted = empty.withModule(mount, gyro);
                Bodies.store(player, fitted);
                helper.assertTrue(Math.abs(Bodies.stats(player).rollBoost() - 90f) < 1e-3f, chassis + " has a roll boost of " + Bodies.stats(player).rollBoost());
                double after = com.voidreclaimer.flight.ThrusterFlight.rollPerTick(player);
                helper.assertTrue(Math.abs(after - before * 1.5) < 1e-6, chassis + " rolled " + before + " a tick, and " + after + " with the gyro");
                ItemStack section = fitted.section(mount.socket());
                Bodies.store(player, fitted.withSection(mount.socket(), com.voidreclaimer.body.Wear.withCondition(section, 0f)));
                helper.assertTrue(Bodies.stats(player).rollBoost() < 90f, "a worn section took nothing off");
                Bodies.store(player, fitted.withModule(mount, com.voidreclaimer.body.Wear.withCondition(gyro, 0f)));
                helper.assertTrue(Bodies.stats(player).rollBoost() == 0f, "a gyro worn right out still gave " + Bodies.stats(player).rollBoost());
            }
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /** A big body turns faster with one, a worn section takes that away again, and it won't go on a Mech. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aGyroStabiliserTurnsABigBodyFaster(GameTestHelper helper) {
        BlockPos origin = new BlockPos(190_800, 300, 8);
        TestAreas.inLoadedArea(helper, origin, 2, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            ItemStack gyro = new ItemStack(ModItems.GYRO_STABILISER.get());
            Bodies.store(player, Bodies.preset(BuiltinBodies.MECH));
            BodyView mech = Bodies.view(player);
            BodyData.Mount small = mech.mounts().stream().filter(found -> found.kind() == ModuleKind.UTILITY).findFirst().orElseThrow();
            helper.assertTrue(BodyRules.canInstallModule(mech, small, gyro) != BodyRules.Check.OK, "a Mech took it");
            for (ResourceKey<Chassis> chassis : java.util.List.of(TestBodies.FREIGHTER, TestBodies.SKIFF, TestBodies.LEVIATHAN, BuiltinBodies.COLOSSUS)) {
                TestBodies.wear(helper, player, chassis);
                BodyView bare = Bodies.view(player);
                BodyData.Mount mount = bare.mounts().stream().filter(found -> found.kind() == ModuleKind.UTILITY).findFirst().orElseThrow();
                helper.assertTrue(BodyRules.canInstallModule(bare, mount, gyro) == BodyRules.Check.OK, chassis + " won't take it: " + BodyRules.canInstallModule(bare, mount, gyro));
                float before = Bodies.stats(player).turnRate();
                BodyData fitted = bare.data().withModule(mount, gyro);
                Bodies.store(player, fitted);
                float after = Bodies.stats(player).turnRate();
                helper.assertTrue(after > before, chassis + " went from " + before + " to " + after);
                ItemStack section = fitted.section(mount.socket());
                Bodies.store(player, fitted.withSection(mount.socket(), com.voidreclaimer.body.Wear.withCondition(section, 0f)));
                helper.assertTrue(Bodies.stats(player).turnRate() < after, "a worn section took nothing off");
                Bodies.store(player, fitted.withModule(mount, com.voidreclaimer.body.Wear.withCondition(gyro, 0f)));
                helper.assertTrue(Math.abs(Bodies.stats(player).turnRate() - before) < 1e-4f, "a gyro worn right out still turned the body: "
                        + before + " bare, " + Bodies.stats(player).turnRate() + " with it");
            }
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /** Used in the hand they go through their patterns, and fitted to a body they say how its lights blink, through a save. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void runningLightsChangePatternInTheHandAndBlinkTheBody(GameTestHelper helper) {
        BlockPos origin = new BlockPos(191_600, 300, 8);
        TestAreas.inLoadedArea(helper, origin, 2, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            Bodies.store(player, Bodies.preset(BuiltinBodies.DRONE));
            helper.assertTrue(com.voidreclaimer.body.BodyLights.of(Bodies.data(player)).isEmpty(), "a body with no lights has a pattern");
            ItemStack lights = new ItemStack(ModItems.RUNNING_LIGHTS.get());
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, lights);
            helper.assertTrue(lights.get(ModDataComponents.LIGHT_PATTERN.get()).equals(com.voidreclaimer.api.body.LightPattern.PULSE), "they start as " + lights.get(ModDataComponents.LIGHT_PATTERN.get()));
            lights.use(player.level(), player, net.minecraft.world.InteractionHand.MAIN_HAND);
            helper.assertTrue(lights.get(ModDataComponents.LIGHT_PATTERN.get()).equals(com.voidreclaimer.api.body.LightPattern.DOUBLE_FLASH), "the hand left " + lights.get(ModDataComponents.LIGHT_PATTERN.get()));

            BodyView bare = Bodies.view(player);
            BodyData.Mount mount = bare.mounts().stream().filter(found -> found.kind() == ModuleKind.COSMETIC).findFirst().orElseThrow();
            helper.assertTrue(BodyRules.canInstallModule(bare, mount, lights) == BodyRules.Check.OK, "a Drone won't take them: " + BodyRules.canInstallModule(bare, mount, lights));
            BodyData fitted = bare.data().withModule(mount, lights);
            Bodies.store(player, fitted);
            helper.assertTrue(com.voidreclaimer.body.BodyLights.of(Bodies.data(player)).filter(com.voidreclaimer.api.body.LightPattern.DOUBLE_FLASH::equals).isPresent(), "the body says " + com.voidreclaimer.body.BodyLights.of(Bodies.data(player)));

            Tag saved = BodyData.CODEC.encodeStart(player.registryAccess().createSerializationContext(NbtOps.INSTANCE), fitted).getOrThrow();
            BodyData loaded = BodyData.CODEC.parse(player.registryAccess().createSerializationContext(NbtOps.INSTANCE), saved).getOrThrow();
            helper.assertTrue(com.voidreclaimer.body.BodyLights.of(loaded).filter(com.voidreclaimer.api.body.LightPattern.DOUBLE_FLASH::equals).isPresent(), "a save lost the pattern: " + com.voidreclaimer.body.BodyLights.of(loaded));
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /** Every body has somewhere for one, it takes that and nothing else, and a body wearing one saves and loads. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void everyBodyHasUtilityMounts(GameTestHelper helper) {
        BlockPos origin = new BlockPos(185_008, 300, 8);
        TestAreas.inLoadedArea(helper, origin, 2, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            Map<ResourceKey<Chassis>, Integer> mounts = Map.of(BuiltinBodies.DRONE, 1, BuiltinBodies.MECH, 1, TestBodies.FREIGHTER, 2, TestBodies.SKIFF, 2, TestBodies.LEVIATHAN, 3);
            mounts.forEach((chassis, expected) -> {
                TestBodies.wear(helper, player, chassis);
                BodyView view = Bodies.view(player);
                List<BodyData.Mount> utility = view.mounts().stream().filter(mount -> mount.kind() == ModuleKind.UTILITY).toList();
                helper.assertTrue(utility.size() == expected, chassis.location() + " has " + utility.size() + " utility mounts");
                BodyData.Mount mount = utility.get(0);
                helper.assertTrue(BodyRules.canInstallModule(view, mount, utility()) == BodyRules.Check.OK, "a utility module did not fit " + chassis.location());
                helper.assertTrue(BodyRules.canInstallModule(view, mount, new ItemStack(ModItems.BRASS_TRIM.get())) == BodyRules.Check.WRONG_MOUNT, "a cosmetic went in a utility mount");
                BodyData worn = view.data().withModule(mount, utility());
                var ops = player.registryAccess().createSerializationContext(NbtOps.INSTANCE);
                Tag saved = BodyData.CODEC.encodeStart(ops, worn).getOrThrow();
                BodyData read = BodyData.CODEC.parse(ops, saved).getOrThrow();
                helper.assertTrue(!read.module(mount).isEmpty(), "a utility module did not survive a save on " + chassis.location());
            });
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /** It adds to what a body holds of every kind and adds no rows, its tier is the core's business, also on a body whose storage mounts are full. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aDustCompressorStoresDustAndAddsNoRows(GameTestHelper helper) {
        BlockPos origin = new BlockPos(185_408, 300, 8);
        TestAreas.inLoadedArea(helper, origin, 2, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            TestBodies.wear(helper, player, TestBodies.FREIGHTER);
            BodyView bare = Bodies.view(player);
            float holds = DustData.capacity(player);
            BodyData.Mount mount = bare.mounts().stream().filter(found -> found.kind() == ModuleKind.UTILITY).findFirst().orElseThrow();
            ItemStack mk1 = new ItemStack(ModItems.DUST_COMPRESSOR_MK1.get());
            helper.assertTrue(BodyRules.canInstallModule(bare, mount, mk1) == BodyRules.Check.OK, "a Compressor did not fit a freighter");
            Bodies.store(player, bare.data().withModule(mount, mk1));
            helper.assertTrue(DustData.capacity(player) == holds + 600f, "a freighter with a Mk I holds " + DustData.capacity(player) + ", not " + (holds + 600f));
            Bodies.store(player, bare.data().withModule(mount, new ItemStack(ModItems.DUST_COMPRESSOR_MK3.get())));
            helper.assertTrue(DustData.capacity(player) == holds + 2400f, "a freighter with a Mk III holds " + DustData.capacity(player));

            // A freighter with a pod on every storage mount: a Compressor adds as much there.
            Bodies.store(player, TestBodies.of(helper, TestBodies.FREIGHTER, true));
            float full = DustData.capacity(player);
            helper.assertTrue(full >= holds, "a full freighter holds " + full + ", less than a basic one's " + holds);
            Bodies.store(player, Bodies.data(player).withModule(mount, mk1));
            helper.assertTrue(DustData.capacity(player) == full + 600f, "a full freighter with a Mk I holds " + DustData.capacity(player) + ", not " + (full + 600f));

            Bodies.store(player, Bodies.starter());
            BodyView drone = Bodies.view(player);
            BodyData.Mount small = drone.mounts().stream().filter(found -> found.kind() == ModuleKind.UTILITY).findFirst().orElseThrow();
            helper.assertTrue(BodyRules.canInstallModule(drone, small, mk1) == BodyRules.Check.TIER_TOO_HIGH, "a Core Mk I took a Mk II part");
            // A Drone, because a freighter is at the row limit already and more rows couldn't show.
            Bodies.store(player, drone.data().withModule(small, mk1));
            helper.assertTrue(Bodies.stats(player).rows() == drone.stats().rows(), "a Compressor added inventory rows");
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /** It adds health and mass in a utility mount, its tier is the core's business, and taking it off takes the health back. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void hullPlatingAddsHealthAndMass(GameTestHelper helper) {
        BlockPos origin = new BlockPos(185_824, 300, 8);
        TestAreas.inLoadedArea(helper, origin, 2, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            Bodies.store(player, Bodies.starter());
            BodyView bare = Bodies.view(player);
            BodyData.Mount mount = bare.mounts().stream().filter(found -> found.kind() == ModuleKind.UTILITY).findFirst().orElseThrow();
            ItemStack mk1 = new ItemStack(ModItems.HULL_PLATING_MK1.get());
            helper.assertTrue(BodyRules.canInstallModule(bare, mount, mk1) == BodyRules.Check.OK, "a Drone could not wear a Mk I");
            helper.assertTrue(BodyRules.canInstallModule(bare, mount, new ItemStack(ModItems.HULL_PLATING_MK2.get())) == BodyRules.Check.TIER_TOO_HIGH, "a Core Mk I took a Mk II");

            Bodies.store(player, bare.data().withModule(mount, mk1));
            float whole = bare.stats().maxHealth() + 4f;
            helper.assertTrue(player.getMaxHealth() == whole, "a plated Drone has " + player.getMaxHealth() + " health, not " + whole);
            helper.assertTrue(Bodies.stats(player).mass() == bare.stats().mass() + 0.5f, "plating added no mass: " + Bodies.stats(player).mass());
            player.setHealth(whole);

            // Any module can carry the spec, so a datapack's own plating works the same way.
            ItemStack custom = mk1.copy();
            custom.set(com.voidreclaimer.registry.ModDataComponents.MODULE.get(), com.voidreclaimer.api.body.ModuleStats.utility(1, 0.1f, new com.voidreclaimer.api.body.ModuleStats.Plating(10f)));
            Bodies.store(player, bare.data().withModule(mount, custom));
            helper.assertTrue(player.getMaxHealth() == bare.stats().maxHealth() + 10f, "a module of its own gave " + player.getMaxHealth());
            player.setHealth(player.getMaxHealth());

            Bodies.store(player, bare.data());
            helper.assertTrue(player.getMaxHealth() == bare.stats().maxHealth(), "the health stayed after the plating came off");
            helper.assertTrue(player.getHealth() == bare.stats().maxHealth(), "health over the new limit: " + player.getHealth());
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /** Twice a plain core's sunlight on 60% of its store, more with each Dyson tier, and the plain core is left alone. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "solar_core")
    public static void aSolarCoreTradesItsStoreForSunlight(GameTestHelper helper) {
        BlockPos origin = new BlockPos(187_488, 300, 8);
        TestAreas.inLoadedArea(helper, origin, 2, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            Bodies.store(player, Bodies.starter());
            BodyView drone = Bodies.view(player);
            BodyData.Mount mount = drone.mounts().stream().filter(found -> found.kind() == ModuleKind.CORE).findFirst().orElseThrow();
            ItemStack solar = new ItemStack(ModItems.SOLAR_CORE_MK1.get());
            helper.assertTrue(BodyRules.canInstallModule(drone, mount, solar) == BodyRules.Check.OK, "a Drone could not take a Solar Core Mk I");

            EnergyRules plain = EnergyRules.forBody(drone.stats(), 3);
            helper.assertTrue(plain.sunChargePerTick() == EnergyRules.forBody(drone.stats(), 0).sunChargePerTick(), "the Dyson Sphere changed a plain core");

            Bodies.store(player, drone.data().withModule(mount, solar));
            BodyStats stats = Bodies.stats(player);
            helper.assertTrue(Math.abs(stats.energyCapacity() - drone.stats().energyCapacity() * 0.6f) < 1e-3f, "a Solar Core holds " + stats.energyCapacity());
            EnergyRules none = EnergyRules.forBody(stats, 0);
            EnergyRules two = EnergyRules.forBody(stats, 2);
            helper.assertTrue(Math.abs(none.sunChargePerTick() - plain.sunChargePerTick() * 2f) < 1e-6f, "a Solar Core charges at " + none.sunChargePerTick() + " against " + plain.sunChargePerTick());
            helper.assertTrue(Math.abs(two.sunChargePerTick() - none.sunChargePerTick() * 1.5f) < 1e-6f, "two Dyson tiers took it to " + two.sunChargePerTick() + " from " + none.sunChargePerTick());

            // And the tick itself goes by the real sphere, put back before anything else can see it.
            var server = helper.getLevel().getServer();
            var before = com.voidreclaimer.dyson.DysonSphereData.of(server);
            float beforeGain = chargedInATick(player);
            com.voidreclaimer.dyson.Dyson.set(server, before.withTrusses(before.trusses() + 100_000L).withSatellites(before.satellites() + 100_000L));
            float raised = chargedInATick(player);
            com.voidreclaimer.dyson.Dyson.set(server, before);
            helper.assertTrue(raised > beforeGain, "a higher Dyson tier charged " + raised + " against " + beforeGain);
            Bodies.store(player, Bodies.starter());
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /** The three big-body modules by size (module-sizes): the Uplink Module goes on a Mech, the Ion Drive and the Gyro Stabiliser on a Colossus only. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aMechTakesTheUplinkAndOnlyAColossusTheIonDriveAndTheGyro(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 1_625_600.5, 300, 0.5);
        // A Core Mk III on every body, so that a refusal is the size's and not the tier's.
        for (ResourceKey<Chassis> chassis : java.util.List.of(BuiltinBodies.DRONE, BuiltinBodies.MECH, BuiltinBodies.COLOSSUS)) {
            BodyData body = Bodies.preset(chassis);
            BodyData.Mount core = body.modules().keySet().stream().filter(found -> found.kind() == ModuleKind.CORE).findFirst().orElseThrow();
            Bodies.store(player, body.withModule(core, new ItemStack(ModItems.CORE_MK3.get())));
            boolean mech = !chassis.equals(BuiltinBodies.DRONE);
            boolean colossus = chassis.equals(BuiltinBodies.COLOSSUS);
            size(helper, player, ModuleKind.UTILITY, ModItems.UPLINK_MODULE.get(), mech);
            size(helper, player, ModuleKind.UTILITY, ModItems.GYRO_STABILISER.get(), colossus);
            size(helper, player, ModuleKind.THRUSTER, ModItems.ION_DRIVE.get(), colossus);
        }
        TestPlayers.remove(player);
        helper.succeed();
    }

    private static void size(GameTestHelper helper, ServerPlayer player, ModuleKind kind, net.minecraft.world.item.Item module, boolean fits) {
        BodyView view = Bodies.view(player);
        BodyData.Mount mount = view.mounts().stream().filter(found -> found.kind() == kind).findFirst().orElseThrow();
        BodyRules.Check want = fits ? BodyRules.Check.OK : BodyRules.Check.TOO_SMALL;
        BodyRules.Check check = BodyRules.canInstallModule(view, mount, new ItemStack(module));
        helper.assertTrue(check == want, view.stats().size().location() + " answered " + check + ", not " + want + ", to " + module);
    }

    /** One Ion Drive among stronger engines sets the top speed and hardly changes the push, and it needs a body of rank 2 or bigger. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void oneIonDriveSetsTheTopSpeed(GameTestHelper helper) {
        BlockPos origin = new BlockPos(188_000, 300, 0);
        TestAreas.inLoadedArea(helper, origin, 1, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            ItemStack drive = new ItemStack(ModItems.ION_DRIVE.get());
            BodyView drone = Bodies.view(player);
            BodyData.Mount small = drone.mounts().stream().filter(found -> found.kind() == ModuleKind.THRUSTER).findFirst().orElseThrow();
            helper.assertTrue(BodyRules.canInstallModule(drone, small, drive) != BodyRules.Check.OK, "a Drone took an Ion Drive");

            TestBodies.wear(helper, player, TestBodies.FREIGHTER);
            BodyView freighter = Bodies.view(player);
            double top = freighter.stats().flight().maxSpeed();
            double push = freighter.stats().flight().thrust();
            BodyData.Mount mount = freighter.mounts().stream().filter(found -> found.kind() == ModuleKind.THRUSTER).findFirst().orElseThrow();
            helper.assertTrue(BodyRules.canInstallModule(freighter, mount, drive) == BodyRules.Check.OK, "a freighter refused an Ion Drive: " + BodyRules.canInstallModule(freighter, mount, drive));
            Bodies.store(player, freighter.data().withModule(mount, drive));
            var flight = Bodies.view(player).stats().flight();
            // Up to what its size class allows, a freighter's 40 blocks a second from its Mk I engines' 30.
            helper.assertTrue(flight.maxSpeed() > top * 1.25, "the top speed went from " + top + " to " + flight.maxSpeed());
            helper.assertTrue(flight.thrust() < push, "swapping an engine for it should cost push: " + push + " to " + flight.thrust());
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /**
     * The Light Ion Drive takes a Mech to 31 blocks a second (22 at its speed factor of 1.4) for a little of its push, once the Mech's core is a
     * Mk III, as its Replicator line says; a Drone is too small for it, whatever its core.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aLightIonDriveTakesAMechToThirtyOne(GameTestHelper helper) {
        BlockPos origin = new BlockPos(1_661_000, 300, 0);
        TestAreas.inLoadedArea(helper, origin, 1, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            ItemStack drive = new ItemStack(ModItems.LIGHT_ION_DRIVE.get());
            ItemStack core = new ItemStack(ModItems.CORE_MK3.get());
            Bodies.store(player, withCore(Bodies.view(player), core));
            BodyView drone = Bodies.view(player);
            BodyRules.Check small = BodyRules.canInstallModule(drone, mountOf(drone, ModuleKind.THRUSTER), drive);
            helper.assertTrue(small == BodyRules.Check.TOO_SMALL, "a Drone with a Mk III core answered " + small);

            Bodies.store(player, Bodies.preset(BuiltinBodies.MECH));
            BodyView weak = Bodies.view(player);
            BodyData.Mount mount = mountOf(weak, ModuleKind.THRUSTER);
            BodyRules.Check tier = BodyRules.canInstallModule(weak, mount, drive);
            helper.assertTrue(tier == BodyRules.Check.TIER_TOO_HIGH, "a Mech with a Mk II core answered " + tier);
            BodyRules.Check cored = BodyRules.canInstallModule(weak, mountOf(weak, ModuleKind.CORE), core);
            helper.assertTrue(cored == BodyRules.Check.OK, "a Mech refused a Mk III core: " + cored);

            // With every mount full the Mk III core takes a Mech just over its mass budget, which costs speed: one storage pod comes off.
            Bodies.store(player, withCore(weak, core).withModule(mountOf(weak, ModuleKind.STORAGE), ItemStack.EMPTY));
            BodyView mech = Bodies.view(player);
            helper.assertTrue(mech.stats().mass() <= mech.stats().massBudget(), "the Mech weighs " + mech.stats().mass() + " of " + mech.stats().massBudget());
            FlightStats before = mech.stats().flight();
            BodyRules.Check fits = BodyRules.canInstallModule(mech, mount, drive);
            helper.assertTrue(fits == BodyRules.Check.OK, "a Mech with a Mk III core answered " + fits);
            Bodies.store(player, mech.data().withModule(mount, drive));
            FlightStats after = Bodies.view(player).stats().flight();
            double from = before.maxSpeed() * FlightStats.TICKS_PER_SECOND;
            double to = after.maxSpeed() * FlightStats.TICKS_PER_SECOND;
            helper.assertTrue(Math.abs(from - 14.0) < 0.01 && Math.abs(to - 30.8) < 0.01, "the top speed went from " + from + " to " + to);
            helper.assertTrue(after.thrust() < before.thrust(), "swapping an engine for it should cost push: " + before.thrust() + " to " + after.thrust());
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    private static BodyData.Mount mountOf(BodyView body, ModuleKind kind) {
        return body.mounts().stream().filter(found -> found.kind() == kind).findFirst().orElseThrow();
    }

    private static BodyData withCore(BodyView body, ItemStack core) {
        return body.data().withModule(mountOf(body, ModuleKind.CORE), core.copy());
    }

    /** Sprint and thrust burn for a higher top speed and heavy energy; a full burn locks it, and the top speed fades rather than stops. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void anAfterburnerBurnsThenCools(GameTestHelper helper) {
        BlockPos origin = new BlockPos(186_240, 300, 8);
        TestAreas.inLoadedArea(helper, origin, 2, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            TestBodies.wear(helper, player, TestBodies.FREIGHTER);
            double top = Handling.of(player).maxSpeed();
            FlightInput thrust = FlightInput.of(true, false, false, false, false, false);
            EnergyData full = player.getData(ModAttachments.ENERGY);

            player.setData(ModAttachments.FLIGHT_INPUT, thrust.withBoost(true));
            Afterburners.tick(player);
            helper.assertTrue(Handling.of(player).maxSpeed() == top, "a body with no Afterburner burned");

            BodyView bare = Bodies.view(player);
            BodyData.Mount mount = bare.mounts().stream().filter(found -> found.kind() == ModuleKind.UTILITY).findFirst().orElseThrow();
            Bodies.store(player, bare.data().withModule(mount, new ItemStack(ModItems.AFTERBURNER.get())));

            player.setData(ModAttachments.FLIGHT_INPUT, thrust);
            Afterburners.tick(player);
            helper.assertTrue(Handling.of(player).maxSpeed() == top, "it burned with the key up");
            player.setData(ModAttachments.FLIGHT_INPUT, FlightInput.NONE.withBoost(true));
            Afterburners.tick(player);
            helper.assertTrue(Handling.of(player).maxSpeed() == top, "it burned with no thrust held");

            player.setData(ModAttachments.FLIGHT_INPUT, thrust.withBoost(true));
            Afterburners.tick(player);
            helper.assertTrue(Math.abs(Handling.of(player).maxSpeed() - top * 1.5) < 1e-6, "top speed in a burn is " + Handling.of(player).maxSpeed() + ", from " + top);
            for (int tick = 0; tick < 130; tick++) {
                Afterburners.tick(player);
            }
            AfterburnerState spent = player.getData(ModAttachments.AFTERBURNER);
            helper.assertTrue(spent.overheated() && !spent.burning(), "a held burn never ended: " + spent);
            float used = full.energy() - player.getData(ModAttachments.ENERGY).energy();
            helper.assertTrue(Math.abs(used - 80f) < 2f, "a full burn used " + used + " energy, not 80");
            helper.assertTrue(Math.abs(Handling.of(player).maxSpeed() - top) < 1e-6, "the top speed never came down: " + Handling.of(player).maxSpeed());
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    private static float chargedInATick(ServerPlayer player) {
        EnergyData energy = player.getData(ModAttachments.ENERGY);
        Energy.update(player, new EnergyData(5f, energy.capacity(), false), true);
        player.doTick();
        return player.getData(ModAttachments.ENERGY).energy() - 5f;
    }

    /** With no energy left it does not light, whatever is held. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void anAfterburnerNeedsEnergy(GameTestHelper helper) {
        BlockPos origin = new BlockPos(186_656, 300, 8);
        TestAreas.inLoadedArea(helper, origin, 2, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            TestBodies.wear(helper, player, TestBodies.FREIGHTER);
            double top = Handling.of(player).maxSpeed();
            BodyView bare = Bodies.view(player);
            BodyData.Mount mount = bare.mounts().stream().filter(found -> found.kind() == ModuleKind.UTILITY).findFirst().orElseThrow();
            Bodies.store(player, bare.data().withModule(mount, new ItemStack(ModItems.AFTERBURNER.get())));
            EnergyData energy = player.getData(ModAttachments.ENERGY);
            Energy.update(player, new EnergyData(0f, energy.capacity(), true), true);
            player.setData(ModAttachments.FLIGHT_INPUT, FlightInput.of(true, false, false, false, false, false).withBoost(true));
            Afterburners.tick(player);
            helper.assertTrue(Handling.of(player).maxSpeed() == top, "it burned with nothing in the tank");
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    private static BodyData.Mount utilityMount(BodyView view) {
        return view.mounts().stream().filter(found -> found.kind() == ModuleKind.UTILITY).findFirst().orElseThrow();
    }

    /** Over Earth: a fall is held down near the ground and left alone high up, and with no module it isn't held at all. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aLandingModuleBrakesNearTheGround(GameTestHelper helper) {
        ServerLevel earth = helper.getLevel().getServer().getLevel(com.voidreclaimer.earth.RuinedEarth.DIMENSION);
        BlockPos pad = new BlockPos(32, 200, 8_200);
        earth.setChunkForced(pad.getX() >> 4, pad.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            earth.setBlock(pad, Blocks.STONE.defaultBlockState(), 3);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 0.5, 300, 0.5);
            player.teleportTo(earth, pad.getX() + 0.5, pad.getY() + 11.0, pad.getZ() + 0.5, 0f, 0f);
            Bodies.store(player, Bodies.starter());
            Vec3 falling = new Vec3(0.0, -Handling.of(player).maxSpeed(), 0.0);
            FlightInput down = FlightInput.of(false, false, false, false, false, true);
            helper.assertTrue(ThrusterFlight.step(player, falling, down).y < falling.y + 0.02, "a body with no module was braked");

            Bodies.store(player, Bodies.view(player).data().withModule(utilityMount(Bodies.view(player)), new ItemStack(ModItems.LANDING_MODULE.get())));
            double ten = ThrusterFlight.step(player, falling, down).y;
            helper.assertTrue(ten > falling.y + 0.1, "ten blocks up the fall stayed at " + ten);
            player.setPos(pad.getX() + 0.5, pad.getY() + 1.25, pad.getZ() + 0.5);
            double close = ThrusterFlight.step(player, falling, down).y;
            helper.assertTrue(close > ten && -close * FlightStats.TICKS_PER_SECOND < com.voidreclaimer.body.BodyCrash.hurtsFrom(), "at the ground the fall is " + close);
            player.setPos(pad.getX() + 0.5, pad.getY() + 60.0, pad.getZ() + 0.5);
            helper.assertTrue(ThrusterFlight.step(player, falling, down).y < falling.y + 0.02, "high up the module held the fall");

            earth.setBlock(pad, Blocks.AIR.defaultBlockState(), 3);
            earth.setChunkForced(pad.getX() >> 4, pad.getZ() >> 4, false);
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /**
     * A Mech that arrives over Earth is shown the key that engages its thrusters, as a subtitle under an empty title (row
     * n1123m-arrival-names-space). A Drone, which always flies there, is shown nothing, nor is a Mech that carries a Landing Module.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void anArrivingMechIsToldToEngageItsThrusters(GameTestHelper helper) {
        ServerLevel earth = helper.getLevel().getServer().getLevel(com.voidreclaimer.earth.RuinedEarth.DIMENSION);
        BlockPos pad = new BlockPos(96, 200, 8_600);
        earth.setChunkForced(pad.getX() >> 4, pad.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 0.5, 300, 0.5);
            player.teleportTo(earth, pad.getX() + 0.5, pad.getY() + 2.0, pad.getZ() + 0.5, 0f, 0f);
            player.hasChangedDimension();
            player.setOnGround(false);
            java.util.List<net.minecraft.network.protocol.Packet<?>> shown = TestPlayers.recordPackets(player,
                    net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket.class,
                    net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket.class);

            Bodies.store(player, Bodies.starter());
            com.voidreclaimer.earth.EngageHint.tell(player);
            helper.assertTrue(shown.isEmpty(), "a Drone arriving was told to engage thrusters it always flies on");

            Bodies.store(player, Bodies.preset(BuiltinBodies.MECH, true));
            Bodies.store(player, Bodies.view(player).data().withModule(utilityMount(Bodies.view(player)), new ItemStack(ModItems.LANDING_MODULE.get())));
            com.voidreclaimer.earth.EngageHint.tell(player);
            helper.assertTrue(shown.isEmpty(), "a Mech with a Landing Module was told on arrival");

            Bodies.store(player, Bodies.preset(BuiltinBodies.MECH, true));
            com.voidreclaimer.earth.EngageHint.tell(player);
            helper.assertTrue(shown.size() == 2, "a Mech arriving over Earth was sent " + shown.size() + " title packets, not the subtitle and its title");
            helper.assertTrue(shown.get(0) instanceof net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket subtitle
                    && subtitle.text().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents words
                    && words.getKey().equals("title.void_reclaimer.engage.subtitle")
                    && words.getArgs().length == 1 && words.getArgs()[0] instanceof net.minecraft.network.chat.Component key
                    && key.getContents() instanceof net.minecraft.network.chat.contents.KeybindContents bound && bound.getName().equals("key.jump"),
                    "the first packet was not the subtitle naming the jump key: " + shown.get(0));
            // The title's packet is what starts the clock, so it comes second, and it is empty: the subtitle alone is read.
            helper.assertTrue(shown.get(1) instanceof net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket title
                    && title.text().getString().isEmpty(), "the second packet was not an empty title: " + shown.get(1));

            earth.setChunkForced(pad.getX() >> 4, pad.getZ() >> 4, false);
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /** It takes a fall with no power, it says so at the portal, and a section worn right out takes it with it. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aLandingModuleTakesTheFall(GameTestHelper helper) {
        ServerLevel earth = helper.getLevel().getServer().getLevel(com.voidreclaimer.earth.RuinedEarth.DIMENSION);
        BlockPos pad = new BlockPos(32, 200, 8_600);
        earth.setChunkForced(pad.getX() >> 4, pad.getZ() >> 4, true);
        helper.runAfterDelay(5, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 0.5, 300, 0.5);
            player.teleportTo(earth, pad.getX() + 0.5, pad.getY() + 2.0, pad.getZ() + 0.5, 0f, 0f);
            // A real client says it has arrived; until then the body can't be hurt.
            player.hasChangedDimension();
            TestPlayers.endSpawnProtection(player);
            Bodies.store(player, Bodies.starter());
            EnergyData energy = player.getData(ModAttachments.ENERGY);
            Energy.update(player, new EnergyData(0f, energy.capacity(), true), true);
            helper.assertTrue(com.voidreclaimer.earth.PortalTravel.descentMessage(player).endsWith("descent"), "a bare body was told it has a module");
            helper.assertTrue(com.voidreclaimer.flight.ServerFlightHandler.fallHurts(player), "a bare body with no power isn't hurt by a fall");
            float whole = player.getHealth();
            player.causeFallDamage(12f, 1f, player.damageSources().fall());
            helper.assertTrue(player.getHealth() < whole, "the fall did nothing to a bare body");

            BodyView bare = Bodies.view(player);
            BodyData.Mount mount = utilityMount(bare);
            Bodies.store(player, bare.data().withModule(mount, new ItemStack(ModItems.LANDING_MODULE.get())));
            player.setHealth(whole);
            player.invulnerableTime = 0;
            helper.assertTrue(com.voidreclaimer.earth.PortalTravel.descentMessage(player).endsWith("descent_lander"), "a body with a module was not told so");
            helper.assertFalse(com.voidreclaimer.flight.ServerFlightHandler.fallHurts(player), "a module did not take the fall");
            player.causeFallDamage(12f, 1f, player.damageSources().fall());
            helper.assertTrue(player.getHealth() == whole, "the fall cost a body with a module " + (whole - player.getHealth()));

            ItemStack section = Bodies.data(player).section(mount.socket());
            Bodies.store(player, Bodies.data(player).withSection(mount.socket(), com.voidreclaimer.body.Wear.withCondition(section, 0f)));
            helper.assertTrue(com.voidreclaimer.flight.Landers.of(player) == null, "a module on a section worn right out still worked");
            Bodies.store(player, Bodies.data(player).withSection(mount.socket(), section)
                    .withModule(mount, com.voidreclaimer.body.Wear.withCondition(new ItemStack(ModItems.LANDING_MODULE.get()), 0f)));
            helper.assertTrue(com.voidreclaimer.flight.Landers.of(player) == null, "a landing module worn right out still worked");

            earth.setChunkForced(pad.getX() >> 4, pad.getZ() >> 4, false);
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /** In zero-G nothing is falling, so a dive at a rock is left alone. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aLandingModuleDoesNothingInSpace(GameTestHelper helper) {
        BlockPos origin = new BlockPos(187_904, 300, 8);
        TestAreas.inLoadedArea(helper, origin, 1, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            Bodies.store(player, Bodies.starter());
            Bodies.store(player, Bodies.view(player).data().withModule(utilityMount(Bodies.view(player)), new ItemStack(ModItems.LANDING_MODULE.get())));
            TestPlayers.deepSpace(helper).setBlock(origin.below(2), Blocks.STONE.defaultBlockState(), 3);
            Vec3 falling = new Vec3(0.0, -Handling.of(player).maxSpeed(), 0.0);
            helper.assertTrue(com.voidreclaimer.flight.Landers.brake(player, falling, Handling.of(player).maxSpeed(), ThrusterFlight.weight(player)).equals(falling), "it braked in zero-G");
            TestPlayers.deepSpace(helper).setBlock(origin.below(2), Blocks.AIR.defaultBlockState(), 3);
            TestPlayers.remove(player);
            helper.succeed();
        });
    }

    /** After a burn the second just gone is faster than the top speed now, and that is no reason to haul a body back. */
    @GameTest(template = "empty", timeoutTicks = 200, batch = "afterburner_check")
    public static void aBurnThatIsFadingIsNotCorrected(GameTestHelper helper) {
        BlockPos origin = new BlockPos(187_072, 300, 8);
        TestAreas.inLoadedArea(helper, origin, 4, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            Bodies.store(player, Bodies.preset(BuiltinBodies.MECH));
            BodyView bare = Bodies.view(player);
            BodyData.Mount mount = bare.mounts().stream().filter(found -> found.kind() == ModuleKind.UTILITY).findFirst().orElseThrow();
            Bodies.store(player, bare.data().withModule(mount, new ItemStack(ModItems.AFTERBURNER.get())));
            EnergyData energy = player.getData(ModAttachments.ENERGY);
            Energy.update(player, new EnergyData(energy.capacity(), energy.capacity(), false), true);
            FlightInput thrust = FlightInput.of(true, false, false, false, false, false);
            double tolerance = com.voidreclaimer.Config.SPEED_CHECK_TOLERANCE.get();
            // At the default a second of burn is inside the slack, so the check only shows at the strictest setting.
            com.voidreclaimer.Config.SPEED_CHECK_TOLERANCE.set(1.0);
            try {
                double z = player.getZ();
                for (int tick = 0; tick < 50; tick++) {
                    player.setData(ModAttachments.FLIGHT_INPUT, tick < 25 ? thrust.withBoost(true) : thrust);
                    z += Handling.of(player).maxSpeed();
                    player.setPos(player.getX(), player.getY(), z);
                    player.doTick();
                    helper.assertTrue(Math.abs(player.getZ() - z) < 1e-6, "tick " + tick + ": hauled back from " + z + " to " + player.getZ());
                }
            } finally {
                com.voidreclaimer.Config.SPEED_CHECK_TOLERANCE.set(tolerance);
            }
            TestPlayers.remove(player);
            helper.succeed();
        });
    }
}
