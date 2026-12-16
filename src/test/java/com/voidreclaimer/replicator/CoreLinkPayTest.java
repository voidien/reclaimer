package com.voidreclaimer.replicator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.HudLinks;
import com.voidreclaimer.dust.DustData;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import org.junit.jupiter.api.Test;

/**
 * The owner's answer of 2026-12-15 ({@code n1215l-idea-mk2-recipe-core}): a recipe that takes a HUD Link the inventory lacks takes the one
 * fitted in a working core, the inventory first; the job keeps where it came from through a save, and a job saved before loads as it was.
 * A diamond stands in for the fitted Link (the pure rules name no item and read no tag).
 */
class CoreLinkPayTest {
    static {
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
    }

    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "replicator/link_up");
    private static final HudLinks.Place NECK = new HudLinks.Place(1, new BodyData.Mount("neck", ModuleKind.CORE, 0));
    private static final Optional<HudLinks.Working> FITTED = Optional.of(new HudLinks.Working(NECK, new ItemStack(Items.DIAMOND)));
    /** A diamond (the "Link") and two iron ingots. */
    private static final ReplicatorRecipe UPGRADE = new ReplicatorRecipe(List.of(new ItemStack(Items.EMERALD)), DustCost.of(10, 0, 0, 0), 5,
            ReplicatorCategories.BLOCKS, Milestones.AWAKENING, Optional.empty(), Optional.empty(),
            List.of(SizedIngredient.of(Items.DIAMOND, 1), SizedIngredient.of(Items.IRON_INGOT, 2)));

    @Test
    void aLinkOnlyInTheCorePaysAndTheRowSaysSo() {
        List<ItemStack> inventory = new ArrayList<>(List.of(new ItemStack(Items.IRON_INGOT, 3), ItemStack.EMPTY));
        CoreLinkPay.Row row = CoreLinkPay.row(inventory, FITTED);
        assertNull(ReplicatorPrices.choose(UPGRADE, DustData.of(10, 0, 0, 0), inventory).plan(), "the inventory alone pays it");
        var chosen = ReplicatorPrices.choose(UPGRADE, DustData.of(10, 0, 0, 0), row.stacks(), row.inventory());
        assertNotNull(chosen.plan(), "the core's Link did not count");
        assertTrue(row.takesCore(chosen.plan()), "the plan does not say it takes the core's Link");
        assertTrue(chosen.plan().items().stream().anyMatch(stack -> stack.is(Items.DIAMOND) && stack.getCount() == 1), "the job keeps " + chosen.plan().items());
        chosen.plan().take(row.stacks());
        assertEquals(1, inventory.get(0).getCount(), "the iron was not taken from the inventory's own stack");
    }

    @Test
    void theInventorysLinkIsTakenFirstAndTheCoreKeepsItsOwn() {
        List<ItemStack> inventory = new ArrayList<>(List.of(new ItemStack(Items.IRON_INGOT, 2), new ItemStack(Items.DIAMOND)));
        CoreLinkPay.Row row = CoreLinkPay.row(inventory, FITTED);
        var chosen = ReplicatorPrices.choose(UPGRADE, DustData.of(10, 0, 0, 0), row.stacks(), row.inventory());
        assertFalse(row.takesCore(chosen.plan()), "the core's Link was taken with one in the inventory");
        // Also when the input lists the core's item first: the inventory still pays before the core.
        ReplicatorRecipe listed = new ReplicatorRecipe(List.of(new ItemStack(Items.EMERALD)), DustCost.NONE, 5, ReplicatorCategories.BLOCKS,
                Milestones.AWAKENING, Optional.empty(), Optional.empty(), List.of(new SizedIngredient(Ingredient.of(Items.DIAMOND, Items.GOLD_INGOT), 1)));
        List<ItemStack> gold = new ArrayList<>(List.of(new ItemStack(Items.GOLD_INGOT)));
        CoreLinkPay.Row goldRow = CoreLinkPay.row(gold, FITTED);
        var paid = ReplicatorPrices.choose(listed, DustData.of(0, 0, 0, 0), goldRow.stacks(), goldRow.inventory());
        assertFalse(goldRow.takesCore(paid.plan()), "the core's Link went before the inventory's gold: " + paid.plan().items());
    }

    @Test
    void withNoLinkFittedTheRowIsTheInventory() {
        List<ItemStack> inventory = List.of(new ItemStack(Items.IRON_INGOT, 2));
        CoreLinkPay.Row row = CoreLinkPay.row(inventory, Optional.empty());
        assertEquals(1, row.stacks().size());
        assertNull(ReplicatorPrices.choose(UPGRADE, DustData.of(10, 0, 0, 0), row.stacks(), row.inventory()).plan());
        assertFalse(row.takesCore(null));
    }

    @Test
    void theJobKeepsTheCoreItCameFromThroughASave() {
        List<ItemStack> items = List.of(new ItemStack(Items.DIAMOND), new ItemStack(Items.IRON_INGOT, 2));
        var queued = ReplicatorLogic.queue(ReplicatorData.EMPTY.withUnlocked(Milestones.AWAKENING), DustData.of(10, 0, 0, 0), ID, UPGRADE, items,
                Optional.empty(), 7, Optional.of(NECK));
        assertEquals(ReplicatorLogic.QueueResult.QUEUED, queued.result());
        ReplicatorJob job = queued.data().jobs().get(0);
        assertEquals(Optional.of(NECK), job.fromCore());
        assertEquals(Optional.of(NECK), job.advanced(3).fromCore(), "a job that forgets its core while it runs can't fit what it makes there");
        assertEquals(Optional.of(NECK), job.withId(9).fromCore());
        var saved = ReplicatorJob.CODEC.encodeStart(JsonOps.INSTANCE, job).getOrThrow();
        assertEquals(Optional.of(NECK), ReplicatorJob.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow().fromCore());
        // A job that took no Link from a core saves none.
        ReplicatorJob plain = ReplicatorLogic.queue(ReplicatorData.EMPTY.withUnlocked(Milestones.AWAKENING), DustData.of(10, 0, 0, 0), ID, UPGRADE, items,
                Optional.empty(), 7).data().jobs().get(0);
        assertFalse(ReplicatorJob.CODEC.encodeStart(JsonOps.INSTANCE, plain).getOrThrow().getAsJsonObject().has("from_core"));
    }

    @Test
    void aJobSavedBeforeLoadsAsItWas() {
        var old = JsonParser.parseString("""
                {"recipe": "void_reclaimer:replicator/hud_link_mk2", "results": [{"id": "minecraft:emerald", "count": 1}],
                 "items": [{"id": "minecraft:diamond", "count": 1}], "progress": 3, "total": 9, "id": 4}
                """);
        ReplicatorJob job = ReplicatorJob.CODEC.parse(JsonOps.INSTANCE, old).getOrThrow();
        assertTrue(job.fromCore().isEmpty());
        assertEquals(1, job.items().size());
        assertEquals(3, job.progress());
        assertEquals(4, job.id());
    }

    @Test
    void aCoreThatCantBeReadKeepsTheJobAndItsItems() {
        // A from_core a later version can't read (a renamed mount kind) loses only the place: the job and what it took still load, and the
        // Link is refunded to the inventory instead of being locked in an unread job (review, n1215l-mk2-core-cancel).
        var odd = JsonParser.parseString("""
                {"recipe": "void_reclaimer:replicator/hud_link_mk2", "results": [{"id": "minecraft:emerald", "count": 1}],
                 "items": [{"id": "minecraft:diamond", "count": 1}], "progress": 3, "total": 9, "id": 4,
                 "from_core": {"depth": 0, "mount": {"socket": "torso", "kind": "no_such_kind", "index": 0}}}
                """);
        ReplicatorJob job = ReplicatorJob.CODEC.parse(JsonOps.INSTANCE, odd).getOrThrow();
        assertTrue(job.fromCore().isEmpty());
        assertEquals(1, job.items().size());
        assertEquals(4, job.id());
    }

    @Test
    void onlyTheBodyThatPaidGetsTheLinkBackInItsCore() {
        Optional<UUID> shell = Optional.of(UUID.randomUUID());
        ReplicatorJob job = new ReplicatorJob(ID, List.of(new ItemStack(Items.EMERALD)), DustCost.NONE, List.of(new ItemStack(Items.DIAMOND)), shell, 0, 9)
                .withFromCore(Optional.of(NECK));
        assertEquals(Optional.of(NECK), CoreLinkPay.home(job, shell));
        assertTrue(CoreLinkPay.home(job, Optional.empty()).isEmpty(), "home took the Link into its own core from a shell's job");
        assertTrue(CoreLinkPay.home(job.withFromCore(Optional.empty()), shell).isEmpty());
    }

    /** The screen's line: shown only when the price takes the core's Link, and it says the new one is fitted there only when a Link is made. */
    @Test
    void theScreenSaysTheLinkComesFromTheCoreOnlyWhenItDoes() {
        assertNull(CoreLinkPay.lineKey(false, true));
        assertNull(CoreLinkPay.lineKey(false, false));
        assertEquals("replicator.void_reclaimer.from_core_refit", CoreLinkPay.lineKey(true, true));
        assertEquals("replicator.void_reclaimer.from_core", CoreLinkPay.lineKey(true, false));
    }
}
