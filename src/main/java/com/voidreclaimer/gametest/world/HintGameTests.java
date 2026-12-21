package com.voidreclaimer.gametest.world;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.energy.Energy;
import com.voidreclaimer.energy.EnergyData;
import com.voidreclaimer.gametest.GameTestPack;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestEventListeners;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.hint.BuiltinHints;
import com.voidreclaimer.hint.HintConditions;
import com.voidreclaimer.hint.HintData;
import com.voidreclaimer.hint.Hints;
import com.voidreclaimer.network.HintPayload;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.replicator.Milestones;
import com.voidreclaimer.replicator.Replicator;
import com.voidreclaimer.ship.HelmBlockEntity;
import com.voidreclaimer.ship.HelmSeat;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * One-time hints (docs/design/ui.md, "Hints"; {@code hint/Hints}), with the GameTest pack's own hints: {@code after_boot} (after the
 * boot), {@code done_by_power} (until low power) and {@code unknown_condition} (a condition no mod registers). Each test marks every
 * other hint seen, so only the one it is about can come up, and runs the server's check by hand, as test players don't tick.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HintGameTests {
    private static final ResourceLocation AFTER_BOOT = ResourceLocation.fromNamespaceAndPath(GameTestPack.NAMESPACE, "after_boot");
    private static final ResourceLocation DONE_BY_POWER = ResourceLocation.fromNamespaceAndPath(GameTestPack.NAMESPACE, "done_by_power");
    private static final ResourceLocation UNKNOWN_CONDITION = ResourceLocation.fromNamespaceAndPath(GameTestPack.NAMESPACE, "unknown_condition");

    private HintGameTests() {}

    /** A hint waits for its milestone, then shows once, is remembered, and never comes again. */
    @GameTest(template = "empty")
    public static void aHintShowsOnceAfterItsMilestone(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 196_000.5, 80, 0.5);
        TestPlayers.notYetAwake(player);
        onlyLeave(player, AFTER_BOOT);
        Hints.check(player);
        helper.assertTrue(Hints.showing(player).id() == null, "shown before the boot");
        Replicator.grant(player, Milestones.AWAKENING);
        Hints.check(player);
        helper.assertTrue(AFTER_BOOT.equals(Hints.showing(player).id()), "not shown after the boot: " + Hints.showing(player));
        helper.assertTrue(Hints.data(player).has(AFTER_BOOT), "not remembered");
        // Seen at the game time of the check (i004), which the Journal's timeline reads.
        long now = player.serverLevel().getGameTime();
        helper.assertTrue(now > 0 && Hints.data(player).time(AFTER_BOOT) == now, "seen at " + Hints.data(player).time(AFTER_BOOT) + ", not " + now);
        player.setData(ModAttachments.HINT_SHOWING, Hints.Showing.NONE);
        Hints.check(player);
        helper.assertTrue(Hints.showing(player).id() == null, "a remembered hint came again");
        helper.succeed();
    }

    /** A hint already done when it would come up is never shown; one on show ends once it is done, or when its time is up. */
    @GameTest(template = "empty")
    public static void aHintEndsWhenItIsDone(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 197_000.5, 80, 0.5);
        EnergyData energy = player.getData(ModAttachments.ENERGY);
        onlyLeave(player, DONE_BY_POWER);
        Energy.update(player, new EnergyData(0f, energy.capacity(), true), true);
        Hints.check(player);
        helper.assertTrue(Hints.showing(player).id() == null, "shown though already done");
        helper.assertTrue(Hints.data(player).has(DONE_BY_POWER), "a hint already done is still waiting");

        onlyLeave(player, DONE_BY_POWER);
        Energy.update(player, new EnergyData(energy.capacity(), energy.capacity(), false), true);
        Hints.check(player);
        helper.assertTrue(DONE_BY_POWER.equals(Hints.showing(player).id()), "not shown: " + Hints.showing(player));
        Hints.check(player);
        helper.assertTrue(DONE_BY_POWER.equals(Hints.showing(player).id()), "ended before it was done");
        Energy.update(player, new EnergyData(0f, energy.capacity(), true), true);
        Hints.check(player);
        helper.assertTrue(Hints.showing(player).id() == null, "still on show once done");

        player.setData(ModAttachments.HINT_SHOWING, new Hints.Showing(DONE_BY_POWER, player.server.getTickCount() - 1L));
        Energy.update(player, new EnergyData(energy.capacity(), energy.capacity(), false), true);
        Hints.check(player);
        helper.assertTrue(Hints.showing(player).id() == null, "still on show after its time");
        helper.succeed();
    }

    /** A hint naming a condition no mod registers never shows and stays unseen, for when one does; nothing else breaks. */
    @GameTest(template = "empty")
    public static void aHintWithAnUnknownConditionWaits(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 198_000.5, 80, 0.5);
        onlyLeave(player, UNKNOWN_CONDITION);
        Hints.check(player);
        helper.assertTrue(Hints.showing(player).id() == null, "shown with no condition");
        helper.assertTrue(!Hints.data(player).has(UNKNOWN_CONDITION), "marked seen");
        helper.succeed();
    }

    /** An addon cancels {@code HintShownEvent}: the hint isn't shown and counts as seen (the test listener, on tagged players). */
    @GameTest(template = "empty")
    public static void anAddonCanCancelAHint(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 199_000.5, 80, 0.5);
        TestPlayers.notYetAwake(player);
        player.addTag(TestEventListeners.REFUSE_HINTS);
        onlyLeave(player, AFTER_BOOT);
        Replicator.grant(player, Milestones.AWAKENING);
        Hints.check(player);
        helper.assertTrue(Hints.showing(player).id() == null, "shown though refused");
        helper.assertTrue(Hints.data(player).has(AFTER_BOOT), "a refused hint would be asked again every second");
        helper.succeed();
    }

    /** The built-in hints wait for their own conditions: a new body sees none but the boot's flight hint, and that only after the boot. */
    @GameTest(template = "empty")
    public static void theBuiltInHintsWaitForTheirConditions(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 192_000.5, 80, 0.5);
        TestPlayers.notYetAwake(player);
        onlyLeave(player, builtIn(player).toArray(ResourceLocation[]::new));
        Hints.check(player);
        helper.assertTrue(Hints.showing(player).id() == null, "shown before the boot: " + Hints.showing(player));
        Replicator.grant(player, Milestones.AWAKENING);
        Hints.check(player);
        helper.assertTrue(VoidReclaimer.id("flight").equals(Hints.showing(player).id()), "the flight hint: " + Hints.showing(player));
        helper.succeed();
    }

    /** The Helm's hint waits until the player sits at a Helm, through the real chair (docs/design/ui.md, "Keys"). */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void theHelmHintComesUpAtAHelm(GameTestHelper helper) {
        BlockPos pos = new BlockPos(193_500, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 193_500.5, 80, 2.5);
            ResourceLocation helm = VoidReclaimer.id("helm");
            onlyLeave(player, helm);
            Hints.check(player);
            helper.assertTrue(Hints.showing(player).id() == null, "shown away from a Helm: " + Hints.showing(player));
            space.setBlockAndUpdate(pos, ModBlocks.HELM.get().defaultBlockState());
            boolean seated = space.getBlockEntity(pos) instanceof HelmBlockEntity chair && chair.seat(player);
            Entity seat = player.getVehicle();
            helper.assertTrue(seated && seat instanceof HelmSeat, "not seated: " + seat);
            Hints.check(player);
            helper.assertTrue(helm.equals(Hints.showing(player).id()), "not shown at the Helm: " + Hints.showing(player));
            player.stopRiding();
            seat.discard();
            space.removeBlock(pos, false);
            helper.succeed();
        });
    }

    /**
     * The client is told to show the card, and to take it down once the player has done what it teaches; a card whose time is up isn't
     * taken down by the server, as the client times it (longer for a longer Notification Time).
     */
    @GameTest(template = "empty")
    public static void theClientIsToldWhenToShowAndWhenItIsDone(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 191_000.5, 80, 0.5);
        EnergyData energy = player.getData(ModAttachments.ENERGY);
        onlyLeave(player, DONE_BY_POWER);
        TestPlayers.Recorder sent = TestPlayers.record(player, HintPayload.TYPE);
        Energy.update(player, new EnergyData(energy.capacity(), energy.capacity(), false), true);
        Hints.check(player);
        helper.assertTrue(sent.all(HintPayload.class).equals(List.of(new HintPayload(DONE_BY_POWER, true))), "not told to show it: " + sent);
        Energy.update(player, new EnergyData(0f, energy.capacity(), true), true);
        Hints.check(player);
        helper.assertTrue(sent.all(HintPayload.class).equals(List.of(new HintPayload(DONE_BY_POWER, true), new HintPayload(DONE_BY_POWER, false))),
                "not told it is done: " + sent);

        sent.clear();
        Energy.update(player, new EnergyData(energy.capacity(), energy.capacity(), false), true);
        Hints.force(player, DONE_BY_POWER);
        player.setData(ModAttachments.HINT_SHOWING, new Hints.Showing(DONE_BY_POWER, player.server.getTickCount() - 1L));
        Hints.check(player);
        helper.assertTrue(sent.all(HintPayload.class).equals(List.of(new HintPayload(DONE_BY_POWER, true))), "told to take down a card whose time was up: " + sent);
        TestPlayers.stopRecording(player);
        helper.succeed();
    }

    /**
     * sat-card-fold (the owner's answer of 2026-12-20): a card whose time is up before its {@code until} is met folds under the pinned
     * objective on the client, so the server keeps it and tells the client the moment it is done, with another card on show meanwhile; a
     * card with no {@code until} is not kept; a reset drops what it forgets.
     */
    @GameTest(template = "empty")
    public static void aCardOutOfTimeBeforeItIsDoneIsKeptUntilItIsDone(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 1_574_000.5, 80, 0.5);
        EnergyData energy = player.getData(ModAttachments.ENERGY);
        onlyLeave(player, DONE_BY_POWER, AFTER_BOOT);
        TestPlayers.Recorder sent = TestPlayers.record(player, HintPayload.TYPE);
        try {
            Energy.update(player, new EnergyData(energy.capacity(), energy.capacity(), false), true);
            Hints.check(player);
            helper.assertTrue(AFTER_BOOT.equals(Hints.showing(player).id()), "the first card is not the boot's: " + Hints.showing(player));
            outOfTime(player);
            Hints.check(player);
            helper.assertTrue(Hints.showing(player).folded().isEmpty(), "a card with no until was kept: " + Hints.showing(player));
            helper.assertTrue(DONE_BY_POWER.equals(Hints.showing(player).id()), "the second card did not come: " + Hints.showing(player));
            outOfTime(player);
            Hints.check(player);
            helper.assertTrue(Hints.showing(player).folded().equals(List.of(DONE_BY_POWER)), "a card out of time and not done was not kept: "
                    + Hints.showing(player));
            sent.clear();
            Hints.check(player);
            helper.assertTrue(sent.all(HintPayload.class).isEmpty(), "told something before it was done: " + sent);

            // Another card on show meanwhile keeps its own time; the folded one is told done all the same.
            Hints.force(player, AFTER_BOOT);
            sent.clear();
            Energy.update(player, new EnergyData(0f, energy.capacity(), true), true);
            Hints.check(player);
            helper.assertTrue(sent.all(HintPayload.class).equals(List.of(new HintPayload(DONE_BY_POWER, false))), "not told it is done: " + sent);
            helper.assertTrue(Hints.showing(player).folded().isEmpty(), "a done hint was still kept: " + Hints.showing(player));
            helper.assertTrue(AFTER_BOOT.equals(Hints.showing(player).id()), "the card on show went with it: " + Hints.showing(player));

            // A reset forgets the kept hint it names, and tells the client.
            Energy.update(player, new EnergyData(energy.capacity(), energy.capacity(), false), true);
            player.setData(ModAttachments.HINT_SHOWING, new Hints.Showing(null, 0L, List.of(DONE_BY_POWER)));
            sent.clear();
            Hints.reset(player, DONE_BY_POWER);
            helper.assertTrue(Hints.showing(player).folded().isEmpty(), "a reset kept it: " + Hints.showing(player));
            helper.assertTrue(sent.all(HintPayload.class).contains(new HintPayload(DONE_BY_POWER, false)), "a reset did not tell the client: " + sent);

            // A card replaced while still on show (a forced one) folds, as the client folds it when the new card comes.
            Hints.force(player, DONE_BY_POWER);
            Hints.force(player, AFTER_BOOT);
            helper.assertTrue(Hints.showing(player).folded().equals(List.of(DONE_BY_POWER)), "a card replaced while on show was not kept: "
                    + Hints.showing(player));
        } finally {
            TestPlayers.stopRecording(player);
            Energy.update(player, new EnergyData(energy.capacity(), energy.capacity(), false), true);
        }
        helper.succeed();
    }

    /** Puts the card on show at the end of its time, as if its seconds had gone by. */
    private static void outOfTime(ServerPlayer player) {
        Hints.Showing showing = Hints.showing(player);
        player.setData(ModAttachments.HINT_SHOWING, new Hints.Showing(showing.id(), player.server.getTickCount() - 1L, showing.folded()));
    }

    /**
     * A tool fitted and every hotbar slot full brings the {@code hands_full} hint (n1122b-hand-full-hint): the tool has no empty hand to work
     * from. A full hotbar with no tool does not, nor does a tool with one slot still empty.
     */
    @GameTest(template = "empty")
    public static void aFullHotbarWithAToolFittedBringsItsHint(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 192_000.5, 80, 96.5);
        ResourceLocation hint = VoidReclaimer.id("hands_full");
        onlyLeave(player, hint);
        for (int slot = 0; slot < 9; slot++) {
            player.getInventory().setItem(slot, new ItemStack(Items.STICK));
        }
        Hints.check(player);
        helper.assertTrue(Hints.showing(player).id() == null, "a full hotbar with no tool brought " + Hints.showing(player));
        TestPlayers.installModule(player, ModuleKind.TOOL, 0, new ItemStack(ModItems.MECHANICAL_DRILL.get()));
        player.getInventory().setItem(8, ItemStack.EMPTY);
        Hints.check(player);
        helper.assertTrue(Hints.showing(player).id() == null, "a tool with a slot still empty brought " + Hints.showing(player));
        player.getInventory().setItem(8, new ItemStack(Items.STICK));
        Hints.check(player);
        helper.assertTrue(hint.equals(Hints.showing(player).id()), "a tool and a full hotbar did not bring the hint: " + Hints.showing(player));
        helper.assertTrue(Hints.data(player).has(hint), "the hint was not remembered");
        helper.succeed();
    }

    /**
     * The first machine that has to be fed brings the {@code feeding} hint when it reaches the inventory (n1122b-feed-by-hopper-hint): a
     * thrown item never falls into it out here. Other items do not bring it.
     */
    @GameTest(template = "empty")
    public static void theFirstMachineToFeedBringsItsHint(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 192_000.5, 80, 128.5);
        ResourceLocation hint = VoidReclaimer.id("feeding");
        onlyLeave(player, hint);
        player.getInventory().setItem(3, new ItemStack(Items.STICK));
        Hints.check(player);
        helper.assertTrue(Hints.showing(player).id() == null, "a stick brought " + Hints.showing(player));
        player.getInventory().setItem(12, new ItemStack(com.simibubi.create.AllBlocks.BASIN.asItem()));
        Hints.check(player);
        helper.assertTrue(hint.equals(Hints.showing(player).id()), "a Basin in the inventory did not bring the hint: " + Hints.showing(player));
        helper.assertTrue(Hints.data(player).has(hint), "the hint was not remembered");
        helper.succeed();
    }

    /**
     * The first Deployer or Spout in the inventory brings the {@code belt_hold} hint (n1123j-held-hint): empty, either holds what a belt
     * brings under it. A Basin, which only has to be fed, does not bring it.
     */
    @GameTest(template = "empty")
    public static void theFirstDeployerOrSpoutBringsItsHint(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 192_000.5, 80, 160.5);
        ResourceLocation hint = VoidReclaimer.id("belt_hold");
        onlyLeave(player, hint);
        player.getInventory().setItem(12, new ItemStack(com.simibubi.create.AllBlocks.BASIN.asItem()));
        Hints.check(player);
        helper.assertTrue(Hints.showing(player).id() == null, "a Basin brought " + Hints.showing(player));
        player.getInventory().setItem(12, new ItemStack(com.simibubi.create.AllBlocks.DEPLOYER.asItem()));
        Hints.check(player);
        helper.assertTrue(hint.equals(Hints.showing(player).id()), "a Deployer in the inventory did not bring the hint: " + Hints.showing(player));
        helper.assertTrue(Hints.data(player).has(hint), "the hint was not remembered");

        onlyLeave(player, hint);
        player.getInventory().setItem(12, new ItemStack(com.simibubi.create.AllBlocks.SPOUT.asItem()));
        Hints.check(player);
        helper.assertTrue(hint.equals(Hints.showing(player).id()), "a Spout in the inventory did not bring the hint: " + Hints.showing(player));
        helper.succeed();
    }

    /**
     * The hint condition {@code first_truss} is true once the Dyson Sphere has a truss module, and not for satellites alone. No built-in
     * hint uses it since the first truss became a milestone (n1123o-receiver-card, 2026-11-24); it stays for a pack's hints. The sphere
     * is put back in the same tick, so no other test sees it changed.
     */
    @GameTest(template = "empty")
    public static void theFirstTrussConditionReadsTheSphere(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 194_000.5, 80, 160.5);
        var condition = com.voidreclaimer.registry.ModRegistries.HINT_CONDITIONS.get(VoidReclaimer.id(HintConditions.FIRST_TRUSS));
        var server = helper.getLevel().getServer();
        var before = com.voidreclaimer.dyson.DysonSphereData.of(server);
        try {
            helper.assertTrue(condition != null, "the first_truss condition is gone");
            helper.assertTrue(!BuiltinHints.ALL.containsKey(net.minecraft.resources.ResourceKey.create(
                    com.voidreclaimer.api.VoidReclaimerRegistries.HINT, VoidReclaimer.id("first_truss"))), "the first truss still has its hint card");
            com.voidreclaimer.dyson.Dyson.set(server, before.withSatellites(40).withTrusses(0));
            helper.assertTrue(!condition.test(player), "satellites alone met the condition");
            com.voidreclaimer.dyson.Dyson.set(server, before.withSatellites(40).withTrusses(1));
            helper.assertTrue(condition.test(player), "one truss did not meet the condition");
        } finally {
            com.voidreclaimer.dyson.Dyson.set(server, before);
            TestPlayers.remove(player);
        }
        helper.succeed();
    }

    /**
     * The first time the body is inside a dust cloud the {@code in_cloud} hint says that flying gathers (n1123p-cloud-hint); in open space
     * it does not come.
     */
    @GameTest(template = "empty")
    public static void theFirstCloudSaysThatFlyingGathers(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        com.voidreclaimer.dust.DustField field = com.voidreclaimer.dust.DustField.of(space);
        net.minecraft.world.phys.Vec3 open = null;
        for (int step = 1; step < 64 && open == null; step++) {
            net.minecraft.world.phys.Vec3 spot = new net.minecraft.world.phys.Vec3(196_000.5 + step * 1024, 80.5, 224.5);
            open = field.sample(spot).inCloud() ? null : spot;
        }
        helper.assertTrue(open != null, "no open space found");
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, open.x, open.y, open.z);
        ResourceLocation hint = VoidReclaimer.id("in_cloud");
        onlyLeave(player, hint);
        Hints.check(player);
        helper.assertTrue(Hints.showing(player).id() == null, "open space brought " + Hints.showing(player));
        com.voidreclaimer.dust.DustCloud cloud = field.nearest(open, 4096, true).orElseThrow();
        net.minecraft.world.phys.Vec3 middle = cloud.center();
        player.teleportTo(space, middle.x, middle.y - player.getBbHeight() / 2, middle.z, player.getYRot(), player.getXRot());
        helper.assertTrue(field.sample(player.getBoundingBox().getCenter()).inCloud(), "the cloud's middle is not in it");
        Hints.check(player);
        helper.assertTrue(hint.equals(Hints.showing(player).id()), "a cloud did not bring the hint: " + Hints.showing(player));
        helper.assertTrue(Hints.data(player).has(hint), "the hint was not remembered");
        helper.succeed();
    }

    /**
     * The {@code first_launch} hint, "What one satellite needs" (n1126a-launch-needs-list): it comes with Starship, which opens the Launch
     * Controller, not before it, and a world with a satellite in orbit is never shown it, so a player past the first launch is not
     * taught it, nor one whose satellites have all worn out since. The sphere is put back in the same tick, so no other test sees it changed.
     */
    @GameTest(template = "empty")
    public static void theFirstLaunchHintComesWithStarshipAndNotAfterASatellite(GameTestHelper helper) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, 195_500.5, 80, 160.5);
        ResourceLocation hint = VoidReclaimer.id("first_launch");
        var server = helper.getLevel().getServer();
        var before = com.voidreclaimer.dyson.DysonSphereData.of(server);
        try {
            helper.assertTrue(BuiltinHints.ALL.containsKey(net.minecraft.resources.ResourceKey.create(VoidReclaimerRegistries.HINT, hint)),
                    "the first_launch hint is gone");
            com.voidreclaimer.dyson.Dyson.set(server, before.withSatellites(0));
            onlyLeave(player, hint);
            Replicator.store(player, Replicator.data(player).withoutUnlocked(Milestones.STARSHIP));
            Hints.check(player);
            helper.assertTrue(Hints.showing(player).id() == null, "shown before Starship: " + Hints.showing(player));
            Replicator.grant(player, Milestones.STARSHIP);
            Hints.check(player);
            helper.assertTrue(hint.equals(Hints.showing(player).id()), "not shown with Starship: " + Hints.showing(player));

            onlyLeave(player, hint);
            com.voidreclaimer.dyson.Dyson.set(server, before.withSatellites(1));
            Hints.check(player);
            helper.assertTrue(Hints.showing(player).id() == null, "shown with a satellite already up: " + Hints.showing(player));
            helper.assertTrue(Hints.data(player).has(hint), "a hint already done is still waiting");

            // A swarm worn down to nothing has still had its first launch: the hint stays away.
            onlyLeave(player, hint);
            var wornDown = com.voidreclaimer.dyson.Dyson.set(server, com.voidreclaimer.dyson.DysonSphereData.of(server).withoutWorn(Long.MAX_VALUE, 1));
            helper.assertTrue(wornDown.satellites() == 0 && wornDown.launched() >= 1, "the satellite did not wear out: " + wornDown);
            Hints.check(player);
            helper.assertTrue(Hints.showing(player).id() == null, "shown again once the satellites wore out: " + Hints.showing(player));
        } finally {
            com.voidreclaimer.dyson.Dyson.set(server, before);
            TestPlayers.remove(player);
        }
        helper.succeed();
    }

    /** Marks every hint seen but {@code ids}, and ends any card on show. */
    private static void onlyLeave(ServerPlayer player, ResourceLocation... ids) {
        Set<ResourceLocation> seen = new LinkedHashSet<>();
        player.registryAccess().registryOrThrow(VoidReclaimerRegistries.HINT).keySet().forEach(seen::add);
        List.of(ids).forEach(seen::remove);
        player.setData(ModAttachments.HINTS, new HintData(seen));
        player.setData(ModAttachments.HINT_SHOWING, Hints.Showing.NONE);
    }

    private static List<ResourceLocation> builtIn(ServerPlayer player) {
        return player.registryAccess().registryOrThrow(VoidReclaimerRegistries.HINT).keySet().stream()
                .filter(id -> id.getNamespace().equals(VoidReclaimer.MOD_ID)).toList();
    }
}
