package com.voidreclaimer.gametest.body;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.HudLink;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.body.HudLinks;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.registry.ModMaterials;
import com.voidreclaimer.replicator.Milestones;
import com.voidreclaimer.replicator.Replicator;
import com.voidreclaimer.replicator.ReplicatorJob;
import com.voidreclaimer.replicator.ReplicatorLogic;
import java.util.List;
import java.util.Optional;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The HUD Link Mk II's recipe takes the fitted Mk I from the core (the owner's answer of 2026-12-15, {@code n1215l-idea-mk2-recipe-core}):
 * queued with the Mk I only in the core, the job takes it from there and the HUD goes off; finished, the Mk II is fitted in that core; a
 * cancel puts the Mk I back. A Mk I in the inventory is taken first. Where that core has a Link again, nothing goes in and nothing is lost.
 * A job saved before loads as it was.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HudLinkReplicatorGameTests {
    private static final ResourceLocation MK2 = VoidReclaimer.id("replicator/hud_link_mk2");
    private static final BodyData.Mount HULL_CORE = new BodyData.Mount("hull", ModuleKind.CORE, 0);

    private HudLinkReplicatorGameTests() {}

    /** A starter body with a Mk I fitted, Expansion reached, dust for the Mk II and two circuits in the inventory. */
    private static ServerPlayer ready(GameTestHelper helper, double x) {
        ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, x, 80, 0.5);
        Bodies.store(player, Bodies.starter());
        player.getInventory().clearContent();
        Replicator.grant(player, Milestones.EXPANSION);
        player.setData(ModAttachments.DUST, DustData.of(100, 100, 100, 100));
        player.getInventory().setItem(0, new ItemStack(ModMaterials.CIRCUIT.get(), 2));
        helper.assertTrue(HudLinks.fit(player, new ItemStack(ModItems.HUD_LINK.get())) == HudLinks.Fit.OK, "the Mk I fit was refused");
        return player;
    }

    /** Runs the head job to its end: its progress set to one tick short, then ticks enough for it to finish and deliver. */
    private static void finish(ServerPlayer player) {
        var data = Replicator.data(player);
        ReplicatorJob job = data.jobs().get(0);
        Replicator.store(player, data.withJobs(List.of(job.withProgress(job.total() - 1))));
        var energy = player.getData(ModAttachments.ENERGY);
        player.setData(ModAttachments.ENERGY, new com.voidreclaimer.energy.EnergyData(energy.capacity(), energy.capacity(), false));
        for (int i = 0; i < 3; i++) {
            player.doTick();
        }
    }

    @javax.annotation.Nullable
    private static Item linkOn(ServerPlayer player) {
        HudLink link = Bodies.data(player).module(HULL_CORE).get(ModDataComponents.HUD_LINK.get());
        return link == null ? null : link.stack().getItem();
    }

    private static int count(ServerPlayer player, Item item) {
        int count = 0;
        for (ItemStack stack : player.getInventory().items) {
            if (stack.is(item)) {
                count += stack.getCount();
            }
        }
        for (ItemStack stack : Replicator.data(player).buffer()) {
            if (stack.is(item)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    /** Queued with the Mk I only in the core: the core is emptied and the job holds it; finished, the Mk II is fitted in that core. */
    @GameTest(template = "empty")
    public static void theMk2JobTakesTheFittedMk1AndFitsTheMk2There(GameTestHelper helper) {
        ServerPlayer player = ready(helper, 1_263_000.5);
        try {
            helper.assertTrue(Replicator.queue(player, MK2) == ReplicatorLogic.QueueResult.QUEUED, "the Mk II was not queued with the Mk I in the core");
            helper.assertTrue(linkOn(player) == null, "the core still carries " + linkOn(player));
            helper.assertFalse(HudLinks.fitted(player), "the HUD still counts a Link");
            ReplicatorJob job = Replicator.data(player).jobs().get(0);
            helper.assertTrue(job.items().stream().anyMatch(stack -> stack.is(ModItems.HUD_LINK.get())), "the job holds " + job.items());
            helper.assertTrue(job.fromCore().equals(Optional.of(new HudLinks.Place(0, HULL_CORE))), "the job came from " + job.fromCore());
            helper.assertTrue(count(player, ModItems.HUD_LINK.get()) == 0 && count(player, ModMaterials.CIRCUIT.get()) == 0,
                    "left in the inventory: " + count(player, ModItems.HUD_LINK.get()) + " Mk I, " + count(player, ModMaterials.CIRCUIT.get()) + " circuits");

            finish(player);
            helper.assertTrue(Replicator.data(player).jobs().isEmpty(), "the job did not finish");
            helper.assertTrue(linkOn(player) == ModItems.HUD_LINK_MK2.get(), "the core carries " + linkOn(player));
            helper.assertTrue(HudLinks.fitted(player) && HudLinks.drawsAr(player), "the fitted Mk II: HUD " + HudLinks.fitted(player) + ", AR " + HudLinks.drawsAr(player));
            helper.assertTrue(count(player, ModItems.HUD_LINK_MK2.get()) == 0 && count(player, ModItems.HUD_LINK.get()) == 0,
                    "a Link was also delivered: " + count(player, ModItems.HUD_LINK_MK2.get()) + " Mk II, " + count(player, ModItems.HUD_LINK.get()) + " Mk I");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /** A cancel puts the Mk I back in the core it came from, and the circuits back in the inventory. */
    @GameTest(template = "empty")
    public static void aCancelledMk2JobPutsTheMk1BackInTheCore(GameTestHelper helper) {
        ServerPlayer player = ready(helper, 1_264_000.5);
        try {
            helper.assertTrue(Replicator.queue(player, MK2) == ReplicatorLogic.QueueResult.QUEUED, "the Mk II was not queued");
            helper.assertTrue(Replicator.cancel(player, 0), "the cancel was refused");
            helper.assertTrue(linkOn(player) == ModItems.HUD_LINK.get(), "the core carries " + linkOn(player));
            helper.assertTrue(HudLinks.fitted(player), "the HUD does not count the Mk I put back");
            helper.assertTrue(count(player, ModItems.HUD_LINK.get()) == 0, "a Mk I went into the inventory too: " + count(player, ModItems.HUD_LINK.get()));
            helper.assertTrue(count(player, ModMaterials.CIRCUIT.get()) == 2, "circuits back: " + count(player, ModMaterials.CIRCUIT.get()));
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /** With a Mk I in the inventory too, the inventory's is taken and the core keeps its Link; the Mk II is delivered as usual. */
    @GameTest(template = "empty")
    public static void aMk1InTheInventoryIsTakenBeforeTheCores(GameTestHelper helper) {
        ServerPlayer player = ready(helper, 1_265_000.5);
        try {
            player.getInventory().setItem(3, new ItemStack(ModItems.HUD_LINK.get()));
            helper.assertTrue(Replicator.queue(player, MK2) == ReplicatorLogic.QueueResult.QUEUED, "the Mk II was not queued");
            helper.assertTrue(linkOn(player) == ModItems.HUD_LINK.get(), "the core lost its Link: it carries " + linkOn(player));
            helper.assertTrue(count(player, ModItems.HUD_LINK.get()) == 0, "the inventory's Mk I was not taken");
            helper.assertTrue(Replicator.data(player).jobs().get(0).fromCore().isEmpty(), "the job says it came from the core");
            finish(player);
            helper.assertTrue(linkOn(player) == ModItems.HUD_LINK.get(), "the core's Mk I changed: it carries " + linkOn(player));
            helper.assertTrue(count(player, ModItems.HUD_LINK_MK2.get()) == 1, "the Mk II was not delivered: " + count(player, ModItems.HUD_LINK_MK2.get()));
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /**
     * Where the core has a Link again by the job's end or cancel, nothing is swapped and nothing lost: the Mk II, or the Mk I given back,
     * goes into the inventory. On a Drone docked in a Mech the job takes the Drone's (the working) core's Link and fits the Mk II there.
     */
    @GameTest(template = "empty")
    public static void aCoreWithALinkAgainKeepsItAndADockedCoreGetsTheMk2(GameTestHelper helper) {
        ServerPlayer player = ready(helper, 1_266_000.5);
        try {
            helper.assertTrue(Replicator.queue(player, MK2) == ReplicatorLogic.QueueResult.QUEUED, "the Mk II was not queued");
            helper.assertTrue(HudLinks.fit(player, new ItemStack(ModItems.HUD_LINK.get())) == HudLinks.Fit.OK, "a second Mk I fit was refused");
            finish(player);
            helper.assertTrue(linkOn(player) == ModItems.HUD_LINK.get(), "the core's new Mk I was swapped: it carries " + linkOn(player));
            helper.assertTrue(count(player, ModItems.HUD_LINK_MK2.get()) == 1, "the Mk II was lost: " + count(player, ModItems.HUD_LINK_MK2.get()));

            player.getInventory().setItem(0, new ItemStack(ModMaterials.CIRCUIT.get(), 2));
            for (int slot = 0; slot < player.getInventory().items.size(); slot++) {
                if (player.getInventory().items.get(slot).is(ModItems.HUD_LINK_MK2.get())) {
                    player.getInventory().items.set(slot, ItemStack.EMPTY);
                }
            }
            helper.assertTrue(Replicator.queue(player, MK2) == ReplicatorLogic.QueueResult.QUEUED, "the second Mk II was not queued");
            helper.assertTrue(HudLinks.fit(player, new ItemStack(ModItems.HUD_LINK.get())) == HudLinks.Fit.OK, "a third Mk I fit was refused");
            helper.assertTrue(Replicator.cancel(player, 0), "the cancel was refused");
            helper.assertTrue(count(player, ModItems.HUD_LINK.get()) == 1, "the Mk I given back is not in the inventory: " + count(player, ModItems.HUD_LINK.get()));

            // A Drone docked in a Mech: the Drone's core runs the body, so its Link is the one taken and the one the Mk II replaces.
            player.getInventory().clearContent();
            player.getInventory().setItem(0, new ItemStack(ModMaterials.CIRCUIT.get(), 2));
            BodyData drone = Bodies.preset(BuiltinBodies.DRONE);
            BodyData mech = Bodies.preset(BuiltinBodies.MECH);
            BodyData.Mount droneCore = coreOf(drone);
            BodyData.Mount mechCore = coreOf(mech);
            helper.assertTrue(droneCore != null && mechCore != null, "a preset has no core");
            Bodies.store(player, mech.withDocked(drone.withModule(droneCore, carrying(drone.module(droneCore)))));
            helper.assertTrue(Replicator.queue(player, MK2) == ReplicatorLogic.QueueResult.QUEUED, "the docked Mk II was not queued");
            helper.assertTrue(Replicator.data(player).jobs().get(0).fromCore().equals(Optional.of(new HudLinks.Place(1, droneCore))),
                    "the docked job came from " + Replicator.data(player).jobs().get(0).fromCore());
            helper.assertFalse(HudLinks.fitted(player), "the Drone's core kept its Link");
            finish(player);
            HudLink onDrone = Bodies.data(player).docked().module(droneCore).get(ModDataComponents.HUD_LINK.get());
            helper.assertTrue(onDrone != null && onDrone.stack().is(ModItems.HUD_LINK_MK2.get()), "the Drone's core carries " + onDrone);
            helper.assertFalse(HudLink.carries(Bodies.data(player).module(mechCore)), "the Mech's idle core took a Link");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    /**
     * A job saved before jobs kept their core (2026-12-15) loads as it was: no core, so a cancel gives its Mk I to the inventory even with
     * the core empty. A job that kept its core keeps it through the save.
     */
    @GameTest(template = "empty")
    public static void aMk2JobSavedBeforeLoadsAsItWas(GameTestHelper helper) {
        ServerPlayer player = ready(helper, 1_267_000.5);
        try {
            HudLinks.removeToInventory(player);
            player.getInventory().clearContent();
            RegistryOps<Tag> ops = player.registryAccess().createSerializationContext(NbtOps.INSTANCE);
            ReplicatorJob kept = new ReplicatorJob(MK2, List.of(new ItemStack(ModItems.HUD_LINK_MK2.get())), com.voidreclaimer.replicator.DustCost.NONE,
                    List.of(new ItemStack(ModItems.HUD_LINK.get())), Optional.empty(), 0, 1200, List.of(), List.of(), 5)
                    .withFromCore(Optional.of(new HudLinks.Place(0, HULL_CORE)));
            CompoundTag saved = (CompoundTag) ReplicatorJob.CODEC.encodeStart(ops, kept).getOrThrow();
            helper.assertTrue(ReplicatorJob.CODEC.parse(ops, saved).getOrThrow().fromCore().equals(kept.fromCore()), "the save lost the job's core");
            saved.remove("from_core");
            ReplicatorJob old = ReplicatorJob.CODEC.parse(ops, saved).getOrThrow();
            helper.assertTrue(old.fromCore().isEmpty() && old.items().size() == 1 && old.id() == 5, "the old job loaded as " + old);
            Replicator.store(player, Replicator.data(player).withJobs(List.of(old)));
            helper.assertTrue(Replicator.cancel(player, 0), "the old job's cancel was refused");
            helper.assertTrue(linkOn(player) == null, "the old job fitted its Mk I: the core carries " + linkOn(player));
            helper.assertTrue(count(player, ModItems.HUD_LINK.get()) == 1, "the old job's Mk I is not in the inventory");
            helper.succeed();
        } finally {
            TestPlayers.remove(player);
        }
    }

    @javax.annotation.Nullable
    private static BodyData.Mount coreOf(BodyData body) {
        return body.modules().entrySet().stream().filter(entry -> entry.getKey().kind() == ModuleKind.CORE && !entry.getValue().isEmpty())
                .map(java.util.Map.Entry::getKey).findFirst().orElse(null);
    }

    private static ItemStack carrying(ItemStack core) {
        ItemStack copy = core.copy();
        copy.set(ModDataComponents.HUD_LINK.get(), HudLink.of(new ItemStack(ModItems.HUD_LINK.get())));
        return copy;
    }
}
