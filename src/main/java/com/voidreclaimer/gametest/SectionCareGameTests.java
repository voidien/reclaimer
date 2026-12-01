package com.voidreclaimer.gametest;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.body.Casing;
import com.voidreclaimer.body.Blueprint;
import com.voidreclaimer.body.Blueprints;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.Cosmetics;
import com.voidreclaimer.body.Wear;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.flight.Handling;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.replicator.Milestones;
import com.voidreclaimer.replicator.Replicator;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Per-section paint, wear and repair, and Body Blueprints. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SectionCareGameTests {
    private static final String ARM = "rotor_front_left";

    private SectionCareGameTests() {}

    @GameTest(template = "empty")
    public static void sectionPaintOverridesAreValidated(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 70_000.5, 80, 0.5);
        try {
            Cosmetics start = Bodies.data(player).cosmetics();
            Bodies.setCosmetics(player, start.withPaint(ARM, new Cosmetics.SectionPaint(Optional.of(Cosmetics.BRASS), Optional.of(0xFF0000))));
            Cosmetics painted = Bodies.data(player).cosmetics();
            helper.assertTrue(painted.casing(ARM).equals(Cosmetics.BRASS), "section casing not applied");
            helper.assertTrue(painted.accent(ARM) == 0xFF0000, "section accent not applied");
            helper.assertTrue(painted.casing("hull").equals(start.casing()), "other sections changed");

            ResourceKey<Casing> obsidian = ResourceKey.create(VoidReclaimerRegistries.CASING,
                    ResourceLocation.fromNamespaceAndPath(GameTestPack.NAMESPACE, "obsidian"));
            Bodies.setCosmetics(player, painted.withPaint("hull", new Cosmetics.SectionPaint(Optional.of(obsidian), Optional.empty())));
            helper.assertTrue(Bodies.data(player).cosmetics().equals(painted), "locked casing applied to a section");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    @GameTest(template = "empty")
    public static void thrustWearsThrusterSectionsAndHandlingDrops(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 71_000.5, 80, 0.5);
        try {
            for (int i = 0; i < 1200 * 5; i++) { // five minutes of thrust
                Wear.onThrustTick(player);
            }
            float arm = Wear.condition(Bodies.data(player).section(ARM));
            helper.assertTrue(arm < 0.95f && arm > 0.9f, "arm condition after 5 min: " + arm);
            helper.assertTrue(Wear.condition(Bodies.data(player).section("hull")) == 1f, "hull wore without a thruster");

            Bodies.store(player, Bodies.data(player).withSection(ARM, Wear.withCondition(Bodies.data(player).section(ARM), 0f)));
            double acceleration = Handling.of(player).acceleration();
            helper.assertTrue(acceleration > 0.0 && acceleration < 0.03 * 0.76, "the last thruster limps on, at three quarters: " + acceleration);

            Bodies.store(player, Bodies.data(player).withSection(ARM, Wear.withCondition(Bodies.data(player).section(ARM), Wear.FLOOR_FROM_USE + 0.005f)));
            for (int i = 0; i < 1200 * 5; i++) {
                Wear.onThrustTick(player);
            }
            helper.assertTrue(Wear.condition(Bodies.data(player).section(ARM)) >= Wear.FLOOR_FROM_USE - 1e-6f, "thrust wore a section right out");
            for (int i = 0; i < 400; i++) {
                Wear.add(player, ARM, 0.05f);
            }
            helper.assertTrue(Wear.condition(Bodies.data(player).section(ARM)) >= Wear.FLOOR_FROM_USE - 1e-6f, "the air wore out the body's last thruster section");
            double nearlyOut = Handling.of(player).acceleration();
            helper.assertTrue(nearlyOut > 0.03 * 0.74, "a nearly worn-out arm should lose about 25%: " + nearlyOut);

            player.setGameMode(GameType.CREATIVE);
            Bodies.store(player, Bodies.data(player).withSection(ARM, Wear.withCondition(Bodies.data(player).section(ARM), 1f)));
            for (int i = 0; i < 1200; i++) {
                Wear.onThrustTick(player);
            }
            helper.assertTrue(Wear.condition(Bodies.data(player).section(ARM)) == 1f, "creative body wore");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /** Wear gathered under a 1% step is forgotten as its player leaves, not kept for whoever plays with that account next, in any world. */
    @GameTest(template = "empty")
    public static void wearGatheredUnderAStepIsForgottenAtLogout(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 72_600.5, 80, 0.5);
        UUID id = player.getUUID();
        try {
            Wear.add(player, ARM, 0.0001f);
            helper.assertTrue(Wear.gathered(id, ARM) > 0f, "no wear gathered");
            helper.assertTrue(Wear.condition(Bodies.data(player).section(ARM)) == 1f, "a step taken already");
        } finally {
            TestPlayers.remove(player);
        }
        helper.assertTrue(Wear.gathered(id, ARM) == 0f, "the gathered wear outlived the logout: " + Wear.gathered(id, ARM));
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void repairCostsDustAndRestoresCondition(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 72_000.5, 80, 0.5);
        try {
            Bodies.store(player, Bodies.data(player).withSection(ARM, Wear.withCondition(Bodies.data(player).section(ARM), 0.5f)));
            helper.assertFalse(Bodies.repair(player, ARM), "repaired without dust");
            player.setData(ModAttachments.DUST, DustData.of(10, 10, 0, 0));
            helper.assertTrue(Bodies.repair(player, ARM), "repair refused");
            helper.assertTrue(Wear.condition(Bodies.data(player).section(ARM)) == 1f, "not repaired");
            // Repair prices from the cheapest recipe, as a salvage refund does: the Rotor Arm's takes a plate (2 Metallic) at Awakening and keeps
            // 3 Metallic and 2 Silicate of dust (5 and 2 as the dust-only price); half worn at 20% -> 0.3 and 0.2.
            DustData dust = player.getData(ModAttachments.DUST);
            helper.assertTrue(Math.abs(dust.get(DustKinds.METALLIC) - 9.7f) < 1e-3 && Math.abs(dust.get(DustKinds.SILICATE) - 9.8f) < 1e-3,
                    "repair cost: " + dust);
            helper.assertFalse(Bodies.repair(player, ARM), "repaired a new section");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /** A design can use an artifact in the pack as it says it can, and takes a plain part first. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aBlueprintFitsAnArtifactLast(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 73_400.5, 80, 0.5);
        try {
            ItemStack blueprint = new ItemStack(ModItems.BODY_BLUEPRINT.get());
            Blueprints.save(player, blueprint);
            Blueprint design = blueprint.get(ModDataComponents.BLUEPRINT.get());
            Bodies.removeSection(player, ARM);
            ItemStack arm = player.getInventory().getItem(TestPlayers.slotOf(player.getInventory(), ModItems.ROTOR_ARM.get()));
            arm.set(ModDataComponents.ARTIFACT.get(), new com.voidreclaimer.relic.Artifact(3, java.util.List.of(), java.util.List.of(), java.util.Map.of(), false));
            helper.assertTrue(Blueprints.missing(player, design).isEmpty(), "the artifact doesn't count: " + Blueprints.missing(player, design));
            Map<Item, Integer> missing = Blueprints.apply(player, design);
            helper.assertTrue(missing.isEmpty(), "an artifact in the pack is missing: " + missing);
            helper.assertTrue(com.voidreclaimer.relic.Artifact.of(Bodies.data(player).section(ARM)) != null, "the artifact arm stayed in the pack");

            Bodies.removeSection(player, ARM);
            player.getInventory().add(new ItemStack(ModItems.ROTOR_ARM.get()));
            missing = Blueprints.apply(player, design);
            helper.assertTrue(missing.isEmpty(), "missing with a plain arm: " + missing);
            helper.assertTrue(com.voidreclaimer.relic.Artifact.of(Bodies.data(player).section(ARM)) == null, "the artifact went on before a plain arm");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /**
     * A part in the pack that the body won't take is reported as refused, and the design isn't called built (the mod review, 2026-11-06:
     * chat said "nothing missing" with parts refused). Here the rotor arm's socket names a thruster, a module, not a section.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aBlueprintSaysWhatTheBodyRefused(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 73_800.5, 80, 0.5);
        try {
            ItemStack blueprint = new ItemStack(ModItems.BODY_BLUEPRINT.get());
            Blueprints.save(player, blueprint);
            Blueprint saved = blueprint.get(ModDataComponents.BLUEPRINT.get());
            Map<String, ResourceLocation> sections = new java.util.LinkedHashMap<>(saved.sections());
            sections.put(ARM, BuiltInRegistries.ITEM.getKey(ModItems.THRUSTER_MK1.get()));
            Blueprint design = new Blueprint(saved.coreSocket(), sections, saved.modules(), saved.cosmetics());
            Bodies.removeSection(player, ARM);
            player.getInventory().add(new ItemStack(ModItems.THRUSTER_MK1.get()));
            Blueprints.Built built = Blueprints.build(player, design);
            helper.assertTrue(built.refused().containsKey(ModItems.THRUSTER_MK1.get()), "the refused thruster isn't reported: " + built);
            helper.assertTrue(built.missing().isEmpty(), "missing, with everything in the pack: " + built);
            helper.assertTrue(Bodies.data(player).section(ARM).isEmpty(), "a thruster went into the arm's socket");
            helper.assertTrue(Blueprints.apply(player, saved).isEmpty(), "the saved design doesn't build again");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void blueprintSavesBuildsAndQueuesMissingParts(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 73_000.5, 80, 0.5);
        try {
            ItemStack blueprint = new ItemStack(ModItems.BODY_BLUEPRINT.get());
            Blueprints.save(player, blueprint);
            Blueprint design = blueprint.get(ModDataComponents.BLUEPRINT.get());
            helper.assertTrue(design != null && design.sections().size() == 7 && design.modules().size() == 2, "saved design: " + design);

            // Take the arm (and its thruster) off: applying puts both back from the inventory.
            Bodies.removeSection(player, ARM);
            Map<Item, Integer> missing = Blueprints.apply(player, design);
            helper.assertTrue(missing.isEmpty(), "missing after rebuilding from the inventory: " + missing);
            helper.assertTrue(Bodies.view(player).missing().isEmpty(), "arm not back");
            helper.assertTrue(Bodies.data(player).modules().size() == 2, "thruster not back");

            // Lose them: applying reports both missing, and queueing makes Replicator jobs for them.
            Bodies.removeSection(player, ARM);
            player.getInventory().clearContent();
            missing = Blueprints.apply(player, design);
            helper.assertTrue(missing.get(ModItems.ROTOR_ARM.get()) == 1 && missing.get(ModItems.THRUSTER_MK1.get()) == 1, "missing: " + missing);
            Replicator.store(player, Replicator.data(player).withUnlocked(Milestones.AWAKENING));
            player.setData(ModAttachments.DUST, DustData.of(50, 50, 0, 0));
            int queued = Blueprints.queueMissing(player, design);
            helper.assertTrue(queued == 2 && Replicator.data(player).jobs().size() == 2, "queued " + queued);
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /**
     * A part from a mod that has gone costs that part alone (extensibility rule 9; the audit, n1201a-x-blueprint-ids): the Body Blueprint
     * still loads from a saved stack, writes the gone ids back as they were, and building, the missing list and the markers pass over
     * them. Before, the strict item codec failed the whole component, and the stack with it.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aBlueprintKeepsAPartFromAGoneMod(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 73_200.5, 80, 0.5);
        try {
            ItemStack paper = new ItemStack(ModItems.BODY_BLUEPRINT.get());
            Blueprints.save(player, paper);
            Blueprint saved = paper.get(ModDataComponents.BLUEPRINT.get());
            Map<String, ResourceLocation> sections = new java.util.LinkedHashMap<>(saved.sections());
            sections.put("gone_socket", ResourceLocation.fromNamespaceAndPath("gone_mod", "hull"));
            Map<com.voidreclaimer.body.BodyData.Mount, ResourceLocation> modules = new java.util.LinkedHashMap<>(saved.modules());
            modules.put(new com.voidreclaimer.body.BodyData.Mount(ARM, com.voidreclaimer.api.body.ModuleKind.THRUSTER, 7),
                    ResourceLocation.fromNamespaceAndPath("gone_mod", "thruster"));
            paper.set(ModDataComponents.BLUEPRINT.get(), new Blueprint(saved.coreSocket(), sections, modules, saved.cosmetics()));

            var ops = helper.getLevel().registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE);
            net.minecraft.nbt.Tag written = ItemStack.CODEC.encodeStart(ops, paper).getOrThrow();
            ItemStack loaded = ItemStack.CODEC.parse(ops, written).getOrThrow(message -> new IllegalStateException("the stack didn't load: " + message));
            Blueprint design = loaded.get(ModDataComponents.BLUEPRINT.get());
            helper.assertTrue(design != null && design.sections().equals(sections) && design.modules().equals(modules), "loaded design: " + design);
            helper.assertTrue(ItemStack.CODEC.encodeStart(ops, loaded).getOrThrow().equals(written), "the stack isn't written back as it was saved");

            helper.assertTrue(design.differsFrom(Bodies.data(player)).isEmpty(), "a gone part marked: " + design.differsFrom(Bodies.data(player)));
            helper.assertTrue(Blueprints.missing(player, design).isEmpty(), "a gone part missing: " + Blueprints.missing(player, design));
            Blueprints.Built built = Blueprints.build(player, design);
            helper.assertTrue(built.missing().isEmpty() && built.refused().isEmpty(), "building with a gone part: " + built);
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }
}
