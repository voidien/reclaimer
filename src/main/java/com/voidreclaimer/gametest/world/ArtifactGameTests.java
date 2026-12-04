package com.voidreclaimer.gametest.world;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.api.body.ModuleStats;
import com.voidreclaimer.api.relic.ArtifactStat;
import com.voidreclaimer.api.relic.ArtifactTrait;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.Parts;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.relic.Artifact;
import com.voidreclaimer.relic.ArtifactRolls;
import com.voidreclaimer.relic.Artifacts;
import com.voidreclaimer.relic.BuiltinRelics;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Parts from wrecks with a tier and traits. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ArtifactGameTests {
    private static final int ROLLS = 200;
    private static final Artifacts.Entry MIGHTY = new Artifacts.Entry(VoidReclaimer.id("mighty"), new ArtifactTrait(true, Map.of(ArtifactStat.THRUST, 0.1f)));
    private static final Artifacts.Entry HEAVY = new Artifacts.Entry(VoidReclaimer.id("heavy"), new ArtifactTrait(false, Map.of(ArtifactStat.MASS, 0.5f)));

    private ArtifactGameTests() {}

    private static List<ItemStack> roll(ServerLevel level, ResourceKey<LootTable> table) {
        return level.getServer().reloadableRegistries().getLootTable(table)
                .getRandomItems(new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.ZERO).create(LootContextParamSets.CHEST));
    }

    /** A buff's numbers go into the part's own stats, stronger by tier, so anything that reads the part reads them. */
    @GameTest(template = "empty")
    public static void aBuffGoesIntoThePartsStats(GameTestHelper helper) {
        ItemStack base = new ItemStack(ModItems.THRUSTER_MK2.get());
        float thrust = Parts.module(base).thruster().orElseThrow().thrust();
        ItemStack worn = Artifacts.roll(base, ArtifactRolls.WORN, List.of(MIGHTY), RandomSource.create(1L));
        ItemStack ancient = Artifacts.roll(base, ArtifactRolls.ANCIENT, List.of(MIGHTY), RandomSource.create(1L));
        helper.assertTrue(Math.abs(Parts.module(worn).thruster().orElseThrow().thrust() - thrust * 1.1f) < 0.0001f, "worn thrust " + Parts.module(worn).thruster());
        helper.assertTrue(Math.abs(Parts.module(ancient).thruster().orElseThrow().thrust() - thrust * 1.3f) < 0.0001f, "ancient thrust " + Parts.module(ancient).thruster());
        helper.assertTrue(Parts.module(base).thruster().orElseThrow().thrust() == thrust, "the base item changed");
        Artifact artifact = Artifact.of(ancient);
        helper.assertTrue(artifact != null && artifact.tier() == ArtifactRolls.ANCIENT && artifact.good().equals(List.of(MIGHTY.id())) && !artifact.seen(), "it reads " + artifact);
        helper.succeed();
    }

    /** Every stat a part can roll changes it: a trait must never land where it does nothing. Runtime stats are asked of the tool. */
    @GameTest(template = "empty")
    public static void everyRolledStatDoesSomething(GameTestHelper helper) {
        List<ArtifactStat> baked = List.of(ArtifactStat.MASS, ArtifactStat.THRUST, ArtifactStat.TOP_SPEED, ArtifactStat.ENERGY_CAPACITY, ArtifactStat.SOLAR, ArtifactStat.STORAGE, ArtifactStat.MAX_HEALTH, ArtifactStat.REACH);
        List<String> idle = new java.util.ArrayList<>();
        var bases = Artifacts.bases(ArtifactRolls.ANCIENT);
        helper.assertTrue(bases.size() > 80, "only " + bases.size() + " bases");
        for (var item : bases) {
            ItemStack base = item.getDefaultInstance();
            for (ArtifactStat stat : baked) {
                if (Artifacts.applies(stat, base)) {
                    var entry = new Artifacts.Entry(VoidReclaimer.id("test"), new ArtifactTrait(true, Map.of(stat, 0.5f)));
                    ItemStack rolled = Artifacts.roll(base, ArtifactRolls.WORN, List.of(entry), RandomSource.create(1L));
                    if (java.util.Objects.equals(Parts.module(rolled), Parts.module(base)) && java.util.Objects.equals(Parts.section(rolled), Parts.section(base))) {
                        idle.add(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).getPath() + " " + stat);
                    }
                }
            }
        }
        helper.assertTrue(idle.isEmpty(), idle.size() + " do nothing: " + idle.subList(0, Math.min(8, idle.size())));
        helper.assertFalse(Artifacts.applies(ArtifactStat.WORK_SPEED, new ItemStack(ModItems.REPAIR_ARM.get())), "a Repair Arm breaks no blocks");
        helper.assertFalse(Artifacts.applies(ArtifactStat.USE_ENERGY, new ItemStack(ModItems.SALVAGE_TOOL.get())), "a Salvage Tool spends no energy");
        helper.assertTrue(Artifacts.applies(ArtifactStat.MISFIRE, new ItemStack(ModItems.MECHANICAL_DRILL.get())), "a drill can't misfire");
        helper.succeed();
    }

    /** A pack's numbers can't take a stat to nothing or below it, and a tier out of range reads as the nearest one. */
    @GameTest(template = "empty")
    public static void aTraitCantTakeAStatBelowItsFloor(GameTestHelper helper) {
        var entry = new Artifacts.Entry(VoidReclaimer.id("test"), new ArtifactTrait(true, Map.of(ArtifactStat.MASS, -0.5f)));
        ItemStack rolled = Artifacts.roll(new ItemStack(ModItems.THRUSTER_MK2.get()), ArtifactRolls.ANCIENT, List.of(entry), RandomSource.create(1L));
        float mass = Artifact.multiplier(rolled, ArtifactStat.MASS);
        helper.assertTrue(mass == 0.05f, "mass went to " + mass);
        helper.assertTrue(Parts.module(rolled).mass() > 0f, "the part weighs " + Parts.module(rolled).mass());
        helper.assertTrue(new Artifact(9, List.of(), List.of(), Map.of(), false).tier() == ArtifactRolls.ANCIENT, "tier 9 stayed");
        helper.assertTrue(new Artifact(0, List.of(), List.of(), Map.of(), false).tier() == ArtifactRolls.WORN, "tier 0 stayed");
        helper.succeed();
    }

    /** A found part keeps only its multipliers, so the item's own numbers can change under it, and one rolled when stats were copied onto it stands as it is. */
    @GameTest(template = "empty")
    public static void aFoundPartFollowsItsItem(GameTestHelper helper) {
        ItemStack base = new ItemStack(ModItems.THRUSTER_MK2.get());
        float thrust = Parts.module(base).thruster().orElseThrow().thrust();
        ItemStack rolled = Artifacts.roll(base, ArtifactRolls.WORN, List.of(MIGHTY), RandomSource.create(1L));
        helper.assertTrue(rolled.getComponentsPatch().get(com.voidreclaimer.registry.ModDataComponents.MODULE.get()) == null, "a roll froze the part's stats on the stack");
        float rolledThrust = Parts.module(rolled).thruster().orElseThrow().thrust();
        helper.assertTrue(Math.abs(rolledThrust - thrust * 1.1f) < 0.0001f, "its thrust reads " + rolledThrust);
        ItemStack old = rolled.copy();
        old.set(com.voidreclaimer.registry.ModDataComponents.MODULE.get(), Parts.module(rolled));
        float oldThrust = Parts.module(old).thruster().orElseThrow().thrust();
        helper.assertTrue(Math.abs(oldThrust - thrust * 1.1f) < 0.0001f, "a part from before this counted its trait twice: " + oldThrust);
        helper.succeed();
    }

    /** A debuff doesn't grow with the tier. */
    @GameTest(template = "empty")
    public static void aDebuffStaysAsItIs(GameTestHelper helper) {
        ItemStack base = new ItemStack(ModItems.THRUSTER_MK2.get());
        float mass = Parts.module(base).mass();
        for (long seed = 0; seed < ROLLS; seed++) {
            ItemStack rolled = Artifacts.roll(base, ArtifactRolls.ANCIENT, List.of(HEAVY), RandomSource.create(seed * 0x9E3779B97F4A7C15L));
            Artifact artifact = Artifact.of(rolled);
            if (artifact != null && !artifact.bad().isEmpty()) {
                helper.assertTrue(Math.abs(Parts.module(rolled).mass() - mass * 1.5f) < 0.0001f, "mass " + Parts.module(rolled).mass());
                helper.succeed();
                return;
            }
        }
        helper.fail("no debuff in " + ROLLS + " rolls");
    }

    /** A part only gets traits that mean something on it, and none means nothing happens to it. */
    @GameTest(template = "empty")
    public static void aTraitMustFitThePart(GameTestHelper helper) {
        ItemStack sensor = new ItemStack(ModItems.ORE_PROSPECTOR.get());
        helper.assertTrue(Artifact.of(Artifacts.roll(sensor, ArtifactRolls.FINE, List.of(MIGHTY), RandomSource.create(2L))) == null, "a sensor took a thruster's trait");
        List<Artifacts.Entry> all = Artifacts.traits(TestPlayers.deepSpace(helper).registryAccess());
        for (long seed = 0; seed < ROLLS; seed++) {
            Artifact artifact = Artifact.of(Artifacts.roll(sensor, ArtifactRolls.EXCEPTIONAL, all, RandomSource.create(seed * 0x9E3779B97F4A7C15L)));
            if (artifact != null) {
                helper.assertFalse(artifact.good().contains(MIGHTY.id()), "a sensor rolled Mighty");
            }
        }
        helper.succeed();
    }

    /** A pack's trait rolls like any other. */
    @GameTest(template = "empty")
    public static void aPacksTraitRolls(GameTestHelper helper) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "from_a_pack");
        List<Artifacts.Entry> all = Artifacts.traits(TestPlayers.deepSpace(helper).registryAccess());
        helper.assertTrue(all.stream().anyMatch(entry -> entry.id().equals(id)), "the pack's trait did not load");
        boolean rolled = false;
        for (long seed = 0; seed < 4L * ROLLS; seed++) {
            Artifact artifact = Artifact.of(Artifacts.roll(new ItemStack(ModItems.THRUSTER_MK2.get()), ArtifactRolls.FINE, all, RandomSource.create(seed * 0x9E3779B97F4A7C15L)));
            rolled |= artifact != null && artifact.good().contains(id);
        }
        helper.assertTrue(rolled, "it never rolled");
        helper.succeed();
    }

    /** The body reads an artifact as it reads any part. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBodyFeelsItsArtifact(GameTestHelper helper) {
        BlockPos at = new BlockPos(204_800, 300, 8);
        TestAreas.inLoadedArea(helper, at, 2, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
            try {
                TestPlayers.installModule(player, ModuleKind.CORE, 0, new ItemStack(ModItems.CORE_MK1.get()));
                float plain = Bodies.stats(player).energyCapacity();
                Artifacts.Entry capacious = new Artifacts.Entry(VoidReclaimer.id("capacious"), new ArtifactTrait(true, Map.of(ArtifactStat.ENERGY_CAPACITY, 0.5f)));
                TestPlayers.installModule(player, ModuleKind.CORE, 0, Artifacts.roll(new ItemStack(ModItems.CORE_MK1.get()), ArtifactRolls.WORN, List.of(capacious), RandomSource.create(3L)));
                helper.assertTrue(Math.abs(Bodies.stats(player).energyCapacity() - plain * 1.5f) < 0.01f, "capacity went from " + plain + " to " + Bodies.stats(player).energyCapacity());
                helper.succeed();
            } finally {
                TestPlayers.remove(player);
            }
        });
    }

    /** An artifact survives a save with its numbers. */
    @GameTest(template = "empty")
    public static void anArtifactSurvivesASave(GameTestHelper helper) {
        var access = TestPlayers.deepSpace(helper).registryAccess();
        ItemStack stack = Artifacts.roll(new ItemStack(ModItems.THRUSTER_MK2.get()), ArtifactRolls.FINE, List.of(MIGHTY, HEAVY), RandomSource.create(4L));
        Tag saved = stack.save(access);
        ItemStack back = ItemStack.parseOptional(access, (net.minecraft.nbt.CompoundTag) saved);
        helper.assertTrue(Artifact.of(stack).equals(Artifact.of(back)), "it came back as " + Artifact.of(back));
        ModuleStats stats = Parts.module(back);
        helper.assertTrue(stats.thruster().orElseThrow().thrust() == Parts.module(stack).thruster().orElseThrow().thrust(), "its thrust came back as " + stats.thruster());
        helper.succeed();
    }

    /** Every large wreck holds one, tier by its size, and a part it can hold. */
    @GameTest(template = "empty")
    public static void aBigWreckAlwaysHoldsOne(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        for (int i = 0; i < ROLLS; i++) {
            List<ItemStack> items = roll(space, BuiltinRelics.SHIP_LARGE_PRIZE);
            ItemStack found = items.stream().filter(stack -> Artifact.of(stack) != null).findFirst().orElse(ItemStack.EMPTY);
            helper.assertTrue(!found.isEmpty(), "no artifact in " + items);
            int tier = Artifact.of(found).tier();
            helper.assertTrue(tier >= ArtifactRolls.SOUND && tier <= ArtifactRolls.EXCEPTIONAL, "a large wreck gave tier " + tier);
            helper.assertTrue(found.is(com.voidreclaimer.registry.ModTags.ARTIFACT_BASES), "it gave " + found);
        }
        helper.succeed();
    }

    /** One small wreck in four. */
    @GameTest(template = "empty")
    public static void aSmallWreckSometimesHoldsOne(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        int rolls = 800;
        int found = 0;
        for (int i = 0; i < rolls; i++) {
            found += roll(space, BuiltinRelics.SHIP_SHARDS).stream().anyMatch(stack -> Artifact.of(stack) != null) ? 1 : 0;
        }
        helper.assertTrue(found > rolls / 6 && found < rolls / 3, found + " of " + rolls);
        helper.succeed();
    }

    /** The debug command makes what it was told, and says what it can't. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void theDebugCommandMakesAnArtifact(GameTestHelper helper) {
        BlockPos at = new BlockPos(216_000, 300, 8);
        TestAreas.inLoadedArea(helper, at, 3, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
            try {
                player.getInventory().clearContent();
                var source = player.createCommandSourceStack().withPermission(4);
                var dispatcher = player.getServer().getCommands().getDispatcher();
                helper.assertTrue(dispatcher.execute("void_reclaimer debug artifact mechanical_drill 5 faster leaky", source) == 1, "the command refused");
                ItemStack made = player.getInventory().items.stream().filter(stack -> !stack.isEmpty()).findFirst().orElse(ItemStack.EMPTY);
                Artifact artifact = Artifact.of(made);
                helper.assertTrue(artifact != null && artifact.tier() == 5, "it made " + made + ", " + artifact);
                helper.assertTrue(artifact.good().equals(java.util.List.of(com.voidreclaimer.VoidReclaimer.id("faster"))) && artifact.bad().equals(java.util.List.of(com.voidreclaimer.VoidReclaimer.id("leaky"))), "its traits are " + artifact);
                helper.assertTrue(Math.abs(artifact.multipliers().get(com.voidreclaimer.api.relic.ArtifactStat.WORK_SPEED) - 1.45f) < 0.001f, "its speed is " + artifact.multipliers());
                helper.assertTrue(dispatcher.execute("void_reclaimer debug artifact mechanical_drill 2", source) == 1, "a rolled one was refused");
                helper.assertTrue(dispatcher.execute("void_reclaimer debug artifact mechanical_drill 2 nonsense", source) == 0, "it made up a trait");
                helper.assertTrue(dispatcher.execute("void_reclaimer debug artifact minecraft:stone 2", source) == 0, "it made an artifact of stone");
                helper.succeed();
            } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
                helper.fail(e.getMessage());
            } finally {
                TestPlayers.remove(player);
            }
        });
    }

    /** A plain part swapped for an artifact of the same item is a change: the count of items alone would miss it. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aCensusTellsAnArtifactFromAPlainPart(GameTestHelper helper) {
        BlockPos at = new BlockPos(216_400, 300, 8);
        TestAreas.inLoadedArea(helper, at, 3, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
            try {
                player.getInventory().clearContent();
                player.getInventory().setItem(5, new ItemStack(ModItems.MECHANICAL_DRILL.get()));
                var plain = com.voidreclaimer.debug.ItemCensus.of(player);
                player.getInventory().setItem(5, Artifacts.make(new ItemStack(ModItems.MECHANICAL_DRILL.get()), 5, Artifacts.traits(player.registryAccess()).stream().filter(entry -> entry.trait().good()).limit(1).toList(), java.util.List.of()));
                var changes = com.voidreclaimer.debug.ItemCensus.of(player).since(plain);
                helper.assertTrue(changes.size() == 2 && changes.values().stream().mapToInt(Integer::intValue).sum() == 0, "the swap reads " + changes);
                helper.assertTrue(com.voidreclaimer.debug.ItemCensus.of(player).since(com.voidreclaimer.debug.ItemCensus.of(player)).isEmpty(), "two counts of the same stack differ");
                helper.succeed();
            } finally {
                TestPlayers.remove(player);
            }
        });
    }
}
