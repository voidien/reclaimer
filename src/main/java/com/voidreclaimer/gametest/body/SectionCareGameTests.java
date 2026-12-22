package com.voidreclaimer.gametest.body;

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
import com.voidreclaimer.gametest.GameTestPack;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.replicator.Milestones;
import com.voidreclaimer.replicator.Replicator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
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
            var chat = TestPlayers.recordPackets(player, ClientboundSystemChatPacket.class);
            Blueprints.Built built = Blueprints.build(player, design);
            helper.assertTrue(built.missing().isEmpty() && built.refused().isEmpty(), "building with a gone part: " + built);
            // What the chat says (decided alone, n1201c-da-blueprint-gone-words): the gone parts by id, left out and kept, and never "nothing missing".
            List<String> said = said(chat);
            helper.assertTrue(said.stream().anyMatch(line -> line.startsWith(GONE_LINE) && line.contains("gone_mod:hull") && line.contains("gone_mod:thruster")),
                    "the chat should name the gone parts as needing a mod that isn't loaded; it said: " + said);
            helper.assertTrue(said.stream().noneMatch(line -> line.startsWith(BUILT_LINE)), "the chat said nothing is missing with two parts left out: " + said);
            helper.assertTrue(loaded.get(ModDataComponents.BLUEPRINT.get()).sections().equals(sections), "building changed the design");
            helper.succeed();
        } finally {
            TestPlayers.stopRecording(player);
            TestPlayers.remove(player);
        }
    }

    private static final String GONE_LINE = "message.void_reclaimer.blueprint.gone: ";
    private static final String BUILT_LINE = "message.void_reclaimer.blueprint.applied: ";
    private static final String GONE_CORE_LINE = "message.void_reclaimer.blueprint.queue_gone_core: ";
    private static final String QUEUED_LINE = "message.void_reclaimer.blueprint.queued: ";

    /**
     * Queue missing spends nothing on a design whose core needs a mod that isn't loaded (the owner's answer to n1201c-blueprint-gone-core-queue,
     * "Skip it and say why"): no body can be built from it until that mod is back, so no Replicator job is queued for the parts it names, and
     * one chat line says so, naming the core by its id, as its words state ("Nothing queued ... the blueprint keeps it"). The press goes through
     * the Body tab's own payload, on a Body Blueprint in the pack. The same design with its core readable queues the parts (the control).
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void queueMissingSkipsADesignWhoseCoreIsGone(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 74_600.5, 80, 0.5);
        try {
            Blueprint saved = Blueprint.of(Bodies.data(player));
            ResourceLocation gone = ResourceLocation.fromNamespaceAndPath("gone_mod", "core");
            Map<String, ResourceLocation> sections = new java.util.LinkedHashMap<>(saved.sections());
            sections.put(saved.coreSocket(), gone);
            // An arm and its thruster to make, with the dust and the milestone for them.
            Bodies.removeSection(player, ARM);
            player.getInventory().clearContent();
            Replicator.store(player, Replicator.data(player).withUnlocked(Milestones.AWAKENING));
            player.setData(ModAttachments.DUST, DustData.of(50, 50, 0, 0));
            DustData dust = player.getData(ModAttachments.DUST);
            ItemStack paper = new ItemStack(ModItems.BODY_BLUEPRINT.get());
            paper.set(ModDataComponents.BLUEPRINT.get(), new Blueprint(saved.coreSocket(), sections, saved.modules(), saved.cosmetics()));
            player.getInventory().setItem(0, paper);

            var chat = TestPlayers.recordPackets(player, ClientboundSystemChatPacket.class);
            com.voidreclaimer.network.BodyActionPayload.applyBlueprint(player, com.voidreclaimer.network.BodyActionPayload.blueprint(
                    com.voidreclaimer.network.BodyActionPayload.Action.BLUEPRINT_QUEUE, 0));
            List<String> said = said(chat);
            helper.assertTrue(Replicator.data(player).jobs().isEmpty(), "Queue missing queued jobs for a design whose core is gone: "
                    + Replicator.data(player).jobs().size());
            helper.assertTrue(player.getData(ModAttachments.DUST).equals(dust), "Queue missing spent dust on a design whose core is gone: "
                    + dust + " became " + player.getData(ModAttachments.DUST));
            helper.assertTrue(said.size() == 1 && said.get(0).startsWith(GONE_CORE_LINE) && said.get(0).contains("Nothing queued")
                            && said.get(0).contains("gone_mod:core"),
                    "one chat line should say nothing was queued as the core needs its mod, naming it; it said: " + said);
            Blueprint kept = player.getInventory().getItem(0).get(ModDataComponents.BLUEPRINT.get());
            helper.assertTrue(kept != null && gone.equals(kept.sections().get(kept.coreSocket())), "the blueprint didn't keep its gone core: " + kept);

            int queued = Blueprints.queueMissing(player, saved);
            helper.assertTrue(queued == 2 && Replicator.data(player).jobs().size() == 2, "with its core readable the design queued " + queued);
            helper.succeed();
        } finally {
            TestPlayers.stopRecording(player);
            TestPlayers.remove(player);
        }
    }

    /**
     * A design whose core is readable but with a part elsewhere from a gone mod keeps what Queue missing did before (n1201c-blueprint-gone-core-queue):
     * the parts it can look up are queued, the gone ones passed over, and no "Nothing queued" line.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void queueMissingStillQueuesAroundAGoneSidePart(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 74_700.5, 80, 0.5);
        try {
            Blueprint saved = Blueprint.of(Bodies.data(player));
            Map<String, ResourceLocation> sections = new java.util.LinkedHashMap<>(saved.sections());
            sections.put("gone_socket", ResourceLocation.fromNamespaceAndPath("gone_mod", "hull"));
            Map<com.voidreclaimer.body.BodyData.Mount, ResourceLocation> modules = new java.util.LinkedHashMap<>(saved.modules());
            modules.put(new com.voidreclaimer.body.BodyData.Mount(ARM, com.voidreclaimer.api.body.ModuleKind.THRUSTER, 7),
                    ResourceLocation.fromNamespaceAndPath("gone_mod", "thruster"));
            Bodies.removeSection(player, ARM);
            player.getInventory().clearContent();
            Replicator.store(player, Replicator.data(player).withUnlocked(Milestones.AWAKENING));
            player.setData(ModAttachments.DUST, DustData.of(50, 50, 0, 0));
            ItemStack paper = new ItemStack(ModItems.BODY_BLUEPRINT.get());
            paper.set(ModDataComponents.BLUEPRINT.get(), new Blueprint(saved.coreSocket(), sections, modules, saved.cosmetics()));
            player.getInventory().setItem(0, paper);

            var chat = TestPlayers.recordPackets(player, ClientboundSystemChatPacket.class);
            com.voidreclaimer.network.BodyActionPayload.applyBlueprint(player, com.voidreclaimer.network.BodyActionPayload.blueprint(
                    com.voidreclaimer.network.BodyActionPayload.Action.BLUEPRINT_QUEUE, 0));
            List<String> said = said(chat);
            helper.assertTrue(Replicator.data(player).jobs().size() == 2, "a gone side part stopped Queue missing: "
                    + Replicator.data(player).jobs().size() + " jobs, the chat said " + said);
            helper.assertTrue(said.stream().noneMatch(line -> line.startsWith(GONE_CORE_LINE)), "a gone side part was taken for a gone core: " + said);
            helper.assertTrue(said.stream().anyMatch(line -> line.startsWith(QUEUED_LINE) && line.contains("2")), "the chat should say 2 were queued: " + said);
            helper.succeed();
        } finally {
            TestPlayers.stopRecording(player);
            TestPlayers.remove(player);
        }
    }

    /**
     * A design of another frame is not built and not queued (shell-only-frames: a body stays the frame it was built on): with a Mech's torso, a
     * rotor arm its jetpack wants, and dust and milestones for the rest, a Drone keeps its body, looks, pack and dust, and the chat names the
     * frame and says to climb into one first. In a Mech the same design builds.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aDesignOfAnotherFrameBuildsAndQueuesNothing(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 74_900.5, 80, 0.5);
        try {
            com.voidreclaimer.body.BodyData mech = Bodies.preset(com.voidreclaimer.body.BuiltinBodies.MECH);
            Blueprint design = Blueprint.of(mech.withCosmetics(mech.cosmetics().withAccent(0x123456)));
            Bodies.removeSection(player, ARM);
            player.getInventory().clearContent();
            player.getInventory().add(new ItemStack(ModItems.MECH_TORSO.get()));
            player.getInventory().add(new ItemStack(ModItems.CORE_MK2.get()));
            player.getInventory().add(new ItemStack(ModItems.ROTOR_ARM.get()));
            Replicator.store(player, Replicator.data(player).withUnlocked(Milestones.AWAKENING).withUnlocked(Milestones.EXPANSION));
            player.setData(ModAttachments.DUST, DustData.of(200, 200, 200, 200));
            com.voidreclaimer.body.BodyData body = Bodies.data(player);
            DustData dust = player.getData(ModAttachments.DUST);
            var chat = TestPlayers.recordPackets(player, ClientboundSystemChatPacket.class);

            Blueprints.Built built = Blueprints.build(player, design);
            helper.assertTrue(built.missing().isEmpty() && built.refused().isEmpty() && Bodies.data(player).equals(body), "a Drone built a Mech's design: " + built);
            for (Item kept : List.of(ModItems.MECH_TORSO.get(), ModItems.CORE_MK2.get(), ModItems.ROTOR_ARM.get())) {
                helper.assertTrue(player.getInventory().countItem(kept) == 1, "the pack lost its " + kept);
            }
            List<String> said = said(chat);
            helper.assertTrue(said.size() == 1 && said.get(0).contains("a Mech") && said.get(0).contains("Climb into"), "building it said " + said);

            chat.clear();
            int queued = Blueprints.queueMissing(player, design);
            helper.assertTrue(queued == 0 && Replicator.data(player).jobs().isEmpty() && player.getData(ModAttachments.DUST).equals(dust),
                    "Queue missing queued " + queued + " for another frame's design, and the dust is " + player.getData(ModAttachments.DUST));
            said = said(chat);
            helper.assertTrue(said.size() == 1 && said.get(0).contains("a Mech") && said.get(0).contains("Climb into"), "queueing it said " + said);

            Bodies.store(player, mech);
            chat.clear();
            built = Blueprints.build(player, design);
            helper.assertTrue(built.missing().isEmpty() && built.refused().isEmpty() && Bodies.data(player).cosmetics().equals(design.cosmetics()),
                    "in a Mech the design did not build: " + built + ", the chat said " + said(chat));
            helper.succeed();
        } finally {
            TestPlayers.stopRecording(player);
            TestPlayers.remove(player);
        }
    }

    /**
     * Queue missing pays for a part once and says why it queued no more: a second press finds the first one's jobs, or what the Replicator
     * finished and holds, and queues nothing ("is making the missing parts already"); with too little dust the line carries "Not enough
     * dust."; a part no unlocked design makes is named; and with every part in the pack it says so.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void queueMissingPaysForAPartOnceAndSaysWhyNoMore(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 74_800.5, 80, 0.5);
        try {
            Blueprint design = Blueprint.of(Bodies.data(player));
            Bodies.removeSection(player, ARM);
            player.getInventory().clearContent();
            Replicator.store(player, Replicator.data(player).withUnlocked(Milestones.AWAKENING));
            player.setData(ModAttachments.DUST, DustData.of(50, 50, 0, 0));
            var chat = TestPlayers.recordPackets(player, ClientboundSystemChatPacket.class);

            // The arm and its thruster, once.
            int queued = Blueprints.queueMissing(player, design);
            helper.assertTrue(queued == 2 && last(chat).startsWith(QUEUED_LINE), "the first press queued " + queued + " and said " + said(chat));
            DustData paid = player.getData(ModAttachments.DUST);
            queued = Blueprints.queueMissing(player, design);
            helper.assertTrue(queued == 0 && Replicator.data(player).jobs().size() == 2 && player.getData(ModAttachments.DUST).equals(paid),
                    "a second press paid again for parts in the queue: " + queued + " more, " + paid + " became " + player.getData(ModAttachments.DUST));
            helper.assertTrue(last(chat).contains("is making the missing parts already"), "the second press said " + last(chat));

            // Finished and held for want of room: the arm is not made again, the thruster is.
            Replicator.store(player, Replicator.data(player).withJobs(List.of()).withBuffer(List.of(new ItemStack(ModItems.ROTOR_ARM.get()))));
            queued = Blueprints.queueMissing(player, design);
            helper.assertTrue(queued == 1 && Replicator.data(player).jobs().get(0).results().get(0).is(ModItems.THRUSTER_MK1.get()),
                    "with an arm in the output the press queued " + queued + ": " + Replicator.data(player).jobs());
            helper.assertTrue(last(chat).contains("Queued 1 Replicator job for"), "one job reads as " + last(chat));

            // No dust: the reason stays on the screen.
            Replicator.store(player, Replicator.data(player).withJobs(List.of()).withBuffer(List.of()));
            player.setData(ModAttachments.DUST, DustData.EMPTY);
            queued = Blueprints.queueMissing(player, design);
            helper.assertTrue(queued == 0 && last(chat).contains("Nothing queued. Not enough dust."), "with no dust it queued " + queued + " and said " + last(chat));

            // A part whose design is locked is named.
            var mount = design.modules().keySet().iterator().next();
            Replicator.store(player, Replicator.data(player).withoutUnlocked(Milestones.EXPANSION));
            chat.clear();
            queued = Blueprints.queueMissing(player, new Blueprint(design.coreSocket(), Map.of(), Map.of(mount, ModItems.THRUSTER_MK2.getId()), design.cosmetics()));
            helper.assertTrue(queued == 0 && said(chat).stream().anyMatch(line -> line.contains("no unlocked design makes them")
                    && line.contains(new ItemStack(ModItems.THRUSTER_MK2.get()).getHoverName().getString())), "for a locked part it said " + said(chat));

            // Both in the pack.
            player.getInventory().add(new ItemStack(ModItems.ROTOR_ARM.get()));
            player.getInventory().add(new ItemStack(ModItems.THRUSTER_MK1.get()));
            queued = Blueprints.queueMissing(player, design);
            helper.assertTrue(queued == 0 && last(chat).contains("you have every part of this design"), "with every part in the pack it said " + last(chat));
            helper.succeed();
        } finally {
            TestPlayers.stopRecording(player);
            TestPlayers.remove(player);
        }
    }

    private static String last(List<net.minecraft.network.protocol.Packet<?>> chat) {
        List<String> said = said(chat);
        return said.isEmpty() ? "" : said.get(said.size() - 1);
    }

    /** Each chat line sent, as its translation key, ": " and the text it reads. */
    private static List<String> said(List<net.minecraft.network.protocol.Packet<?>> chat) {
        return chat.stream().map(packet -> ((ClientboundSystemChatPacket) packet).content())
                .map(line -> (line.getContents() instanceof TranslatableContents words ? words.getKey() : "") + ": " + line.getString()).toList();
    }

    /**
     * A design whose core is from a mod that has gone (the audit, n1201a-x-blueprint-ids): kept as saved, never looked up as air. The
     * tooltip names the core by its id, building leaves the body's own core in place, and the chat names the core as needing its mod.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aBlueprintKeepsACoreFromAGoneMod(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 73_600.5, 80, 0.5);
        try {
            Blueprint saved = Blueprint.of(Bodies.data(player));
            Item core = Bodies.data(player).core().getItem();
            ResourceLocation gone = ResourceLocation.fromNamespaceAndPath("gone_mod", "core");
            Map<String, ResourceLocation> sections = new java.util.LinkedHashMap<>(saved.sections());
            sections.put(saved.coreSocket(), gone);
            ItemStack paper = new ItemStack(ModItems.BODY_BLUEPRINT.get());
            paper.set(ModDataComponents.BLUEPRINT.get(), new Blueprint(saved.coreSocket(), sections, saved.modules(), saved.cosmetics()));

            var ops = helper.getLevel().registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE);
            ItemStack loaded = ItemStack.CODEC.parse(ops, ItemStack.CODEC.encodeStart(ops, paper).getOrThrow())
                    .getOrThrow(message -> new IllegalStateException("the stack didn't load: " + message));
            Blueprint design = loaded.get(ModDataComponents.BLUEPRINT.get());
            helper.assertTrue(design != null && gone.equals(design.sections().get(design.coreSocket())), "the gone core wasn't kept: " + design);

            List<Component> tooltip = new java.util.ArrayList<>();
            loaded.getItem().appendHoverText(loaded, Item.TooltipContext.of(helper.getLevel()), tooltip, TooltipFlag.NORMAL);
            String tip = tooltip.stream().map(Component::getString).collect(java.util.stream.Collectors.joining(" | "));
            helper.assertTrue(tip.contains("gone_mod:core"), "the tooltip should name the gone core by its id: " + tip);
            helper.assertTrue(design.core().isEmpty(), "a gone core looked up as " + design.core());

            var chat = TestPlayers.recordPackets(player, ClientboundSystemChatPacket.class);
            Blueprints.Built built = Blueprints.build(player, design);
            helper.assertTrue(built.missing().isEmpty() && built.refused().isEmpty(), "building with a gone core: " + built);
            helper.assertTrue(Bodies.data(player).core().is(core), "building with a gone core changed the core to " + Bodies.data(player).core());
            helper.assertTrue(Blueprints.missing(player, design).isEmpty(), "a gone core missing: " + Blueprints.missing(player, design));
            List<String> said = said(chat);
            helper.assertTrue(said.stream().anyMatch(line -> line.startsWith(GONE_LINE) && line.contains("gone_mod:core")),
                    "the chat should name the gone core; it said: " + said);
            helper.assertTrue(said.stream().noneMatch(line -> line.startsWith(BUILT_LINE)), "the chat said nothing is missing with the core left out: " + said);
            helper.succeed();
        } finally {
            TestPlayers.stopRecording(player);
            TestPlayers.remove(player);
        }
    }

    /**
     * A part saved under an item's old name (two of the test pack's, aliased here to the Drone Hull and the Mech Torso, as a mod that
     * renames an item does) is read through the real item registry under its current name, in a section and in a module, and written back under it, as
     * the strict item codec did; an id no mod knows stays as saved. The unit test {@code BlueprintKeptIdsTest} uses a stand-in registry.
     */
    @GameTest(template = "empty")
    public static void aBlueprintReadsARenamedPartUnderItsNewName(GameTestHelper helper) {
        var items = net.minecraft.core.registries.BuiltInRegistries.ITEM;
        items.addAlias(ResourceLocation.parse("void_reclaimer_test:old_hull"), ModItems.DRONE_HULL.getId());
        items.addAlias(ResourceLocation.parse("void_reclaimer:test_old_torso"), ModItems.MECH_TORSO.getId());
        String json = """
                {"core_socket": "hull", "sections": {"hull": "void_reclaimer_test:old_hull", "gone_socket": "gone_mod:hull"},
                 "modules": [{"mount": {"socket": "hull", "kind": "core", "index": 0}, "item": "test_old_torso"}]}""";
        Blueprint design = Blueprint.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE, com.google.gson.JsonParser.parseString(json)).getOrThrow();
        helper.assertTrue(ModItems.DRONE_HULL.getId().equals(design.sections().get("hull")), "the hull's old name read as " + design.sections().get("hull"));
        helper.assertTrue(ModItems.MECH_TORSO.getId().equals(design.modules().values().iterator().next()),
                "the torso's old name read as " + design.modules().values());
        helper.assertTrue(ResourceLocation.fromNamespaceAndPath("gone_mod", "hull").equals(design.sections().get("gone_socket")), "the gone part: " + design.sections());
        String written = Blueprint.CODEC.encodeStart(com.mojang.serialization.JsonOps.INSTANCE, design).getOrThrow().toString();
        helper.assertTrue(written.contains("void_reclaimer:drone_hull") && written.contains("void_reclaimer:mech_torso") && !written.contains("old_"),
                "written back: " + written);
        helper.succeed();
    }
}
