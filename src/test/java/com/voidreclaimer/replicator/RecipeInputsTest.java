package com.voidreclaimer.replicator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class RecipeInputsTest {
    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "replicator/test");

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static List<ItemStack> inventory(ItemStack... stacks) {
        return List.of(stacks);
    }

    private static ReplicatorJob jobPaidBy(Optional<UUID> body, boolean items) {
        return new ReplicatorJob(ID, List.of(new ItemStack(Items.STONE)), DustCost.NONE, items ? List.of(new ItemStack(Items.IRON_INGOT)) : List.of(), body, 0, 9);
    }

    @Test
    void onlyTheBodyThatPaidCanCancelAJobThatTookItems() {
        Optional<UUID> shell = Optional.of(UUID.randomUUID());
        Optional<UUID> other = Optional.of(UUID.randomUUID());
        assertTrue(ReplicatorLogic.canCancel(jobPaidBy(shell, true), shell, id -> false), "the shell that paid");
        assertTrue(ReplicatorLogic.canCancel(jobPaidBy(Optional.empty(), true), Optional.empty(), id -> false), "the main body that paid");
        assertFalse(ReplicatorLogic.canCancel(jobPaidBy(shell, true), Optional.empty(), id -> false), "home cancelling a shell's job");
        assertFalse(ReplicatorLogic.canCancel(jobPaidBy(Optional.empty(), true), shell, id -> false), "a shell cancelling a job from home");
        assertFalse(ReplicatorLogic.canCancel(jobPaidBy(shell, true), other, id -> false), "another shell");
    }

    @Test
    void aBodyThatHasGoneCantHoldItsJobsForGood() {
        Optional<UUID> shell = Optional.of(UUID.randomUUID());
        assertTrue(ReplicatorLogic.canCancel(jobPaidBy(shell, true), Optional.empty(), id -> true));
    }

    @Test
    void aJobWithNoItemsCanBeCancelledAnywhere() {
        assertTrue(ReplicatorLogic.canCancel(jobPaidBy(Optional.of(UUID.randomUUID()), false), Optional.empty(), id -> false));
    }

    @Test
    void aLostBodyTakesOnlyItsOwnJobsThatTookItems() {
        Optional<UUID> shell = Optional.of(UUID.randomUUID());
        ReplicatorJob lost = new ReplicatorJob(ID, List.of(new ItemStack(Items.STONE)), DustCost.of(4, 0, 0, 0), List.of(new ItemStack(Items.IRON_INGOT, 2)), shell, 0, 9);
        ReplicatorJob plain = jobPaidBy(shell, false);
        ReplicatorJob home = jobPaidBy(Optional.empty(), true);
        var gone = ReplicatorLogic.loseBody(ReplicatorData.EMPTY.withJobs(List.of(plain, lost, home)), com.voidreclaimer.dust.DustData.of(1, 0, 0, 0), shell, 100f);
        assertEquals(List.of(plain, home), gone.data().jobs());
        assertEquals(1, gone.items().size());
        assertEquals(2, gone.items().get(0).getCount());
        assertEquals(5f, gone.dust().get(com.voidreclaimer.dust.DustKinds.METALLIC), 1e-4f, "the job's dust came back");
    }

    @Test
    void endingALostBodysJobsKeepsWhatWasWrittenSince() {
        Optional<UUID> shell = Optional.of(UUID.randomUUID());
        ReplicatorJob home = jobPaidBy(Optional.empty(), true);
        ReplicatorData before = ReplicatorData.EMPTY.withJobs(List.of(jobPaidBy(shell, true), home));
        var gone = ReplicatorLogic.loseBody(before, com.voidreclaimer.dust.DustData.of(1, 0, 0, 0), shell, 100f);
        // The body woke in another dimension between the two: the visit is written to the data the job is then taken from.
        net.minecraft.resources.ResourceLocation earth = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("void_reclaimer", "ruined_earth");
        ReplicatorData since = before.withDimensionVisited(earth).withBlocksPlaced(3);
        ReplicatorData ended = ReplicatorLogic.endJobs(since, gone);
        assertEquals(List.of(home), ended.jobs());
        assertEquals(List.of(earth), ended.dimensionsVisited(), "the visit was written over");
        assertEquals(3, ended.blocksPlaced());
        assertEquals(gone.data().unreadItems(), ended.unreadItems());
    }

    @Test
    void aBodyWithNoJobsChangesNothing() {
        ReplicatorData data = ReplicatorData.EMPTY.withJobs(List.of(jobPaidBy(Optional.empty(), true)));
        var gone = ReplicatorLogic.loseBody(data, com.voidreclaimer.dust.DustData.of(1, 0, 0, 0), Optional.of(UUID.randomUUID()), 100f);
        assertTrue(data == gone.data() && gone.items().isEmpty());
    }

    @Test
    void aRecipeWithNoItemsTakesNothing() {
        assertEquals(RecipeInputs.NOTHING, RecipeInputs.plan(inventory(), List.of()));
    }

    @Test
    void anArtifactIsNeverSpent() {
        ItemStack artifact = new ItemStack(Items.IRON_INGOT);
        artifact.set(com.voidreclaimer.registry.ModDataComponents.ARTIFACT.get(), new com.voidreclaimer.relic.Artifact(5, List.of(), List.of(), java.util.Map.of(), false));
        SizedIngredient iron = SizedIngredient.of(Items.IRON_INGOT, 1);
        List<ItemStack> slots = inventory(artifact, new ItemStack(Items.IRON_INGOT));
        assertEquals(1, RecipeInputs.held(slots, iron));
        RecipeInputs.Plan plan = RecipeInputs.plan(slots, List.of(iron));
        assertNotNull(plan);
        plan.take(slots);
        assertEquals(1, slots.get(0).getCount(), "the artifact went first");
        assertEquals(0, slots.get(1).getCount());
        assertEquals(null, RecipeInputs.plan(inventory(artifact), List.of(iron)), "an artifact paid alone");
    }

    @Test
    void itTakesFromSeveralSlotsAndLeavesTheRest() {
        List<ItemStack> slots = inventory(new ItemStack(Items.IRON_INGOT, 2), new ItemStack(Items.STONE, 5), new ItemStack(Items.IRON_INGOT, 4));
        RecipeInputs.Plan plan = RecipeInputs.plan(slots, List.of(SizedIngredient.of(Items.IRON_INGOT, 3)));
        assertNotNull(plan);
        assertEquals(2, slots.get(0).getCount(), "planning changes nothing");
        plan.take(slots);
        assertEquals(0, slots.get(0).getCount());
        assertEquals(5, slots.get(1).getCount());
        assertEquals(3, slots.get(2).getCount());
        assertEquals(3, plan.items().stream().mapToInt(ItemStack::getCount).sum());
    }

    @Test
    void anInputSeveralItemsCanPaySpendsThemInItsOwnOrder() {
        // The plate tag lists our Plate before Create's sheets; here iron stands for the Plate and gold for a brass sheet.
        SizedIngredient plate = new SizedIngredient(net.minecraft.world.item.crafting.Ingredient.of(Items.IRON_INGOT, Items.GOLD_INGOT), 3);
        List<ItemStack> slots = inventory(new ItemStack(Items.GOLD_INGOT, 4), new ItemStack(Items.IRON_INGOT, 1), new ItemStack(Items.STONE, 9),
                new ItemStack(Items.IRON_INGOT, 1));
        RecipeInputs.Plan plan = RecipeInputs.plan(slots, List.of(plate));
        assertNotNull(plan);
        assertEquals(java.util.Map.of(1, 1, 3, 1, 0, 1), plan.slots(), "both iron first, in slot order, then one gold");
        assertEquals(List.of(Items.IRON_INGOT, Items.IRON_INGOT, Items.GOLD_INGOT), plan.items().stream().map(ItemStack::getItem).toList());
    }

    @Test
    void theFirstSlotsAreSpentBeforeTheRestAndTheInputsOrderHoldsInsideEachPart() {
        // Iron stands for our Plate, gold for a brass sheet; the first two slots are a Fabricator's storage, the last two the pockets.
        SizedIngredient plate = new SizedIngredient(net.minecraft.world.item.crafting.Ingredient.of(Items.IRON_INGOT, Items.GOLD_INGOT), 3);
        List<ItemStack> slots = inventory(new ItemStack(Items.GOLD_INGOT, 1), new ItemStack(Items.IRON_INGOT, 1), new ItemStack(Items.GOLD_INGOT, 1),
                new ItemStack(Items.IRON_INGOT, 1));
        RecipeInputs.Plan plan = RecipeInputs.plan(slots, List.of(plate), 2);
        assertNotNull(plan);
        assertEquals(List.of(1, 0, 3), List.copyOf(plan.slots().keySet()), "the storage's iron, the storage's gold, then the pockets' iron");
        RecipeInputs.Plan one = RecipeInputs.plan(slots, List.of(new SizedIngredient(plate.ingredient(), 1)), 1);
        assertNotNull(one);
        assertEquals(java.util.Map.of(0, 1), one.slots(), "gold in storage pays before iron in the pockets");
    }

    @Test
    void sharesAreWhatAPlanSpendsInputByInputAndWhatThereIsForAShortOne() {
        // Iron stands for our Plate, gold for a brass sheet; the first slot is a Fabricator's storage.
        SizedIngredient plate = new SizedIngredient(net.minecraft.world.item.crafting.Ingredient.of(Items.IRON_INGOT, Items.GOLD_INGOT), 2);
        SizedIngredient gold = SizedIngredient.of(Items.GOLD_INGOT, 1);
        List<ItemStack> slots = inventory(new ItemStack(Items.GOLD_INGOT, 2), new ItemStack(Items.IRON_INGOT, 5));
        List<List<ItemStack>> shares = RecipeInputs.shares(slots, List.of(gold, plate), 1);
        assertEquals(2, shares.size());
        assertEquals(List.of("1 gold_ingot"), shares.get(0).stream().map(RecipeInputsTest::said).toList(), "the gold input takes the storage's gold");
        assertEquals(List.of("1 gold_ingot", "1 iron_ingot"), shares.get(1).stream().map(RecipeInputsTest::said).toList(),
                "the plate input takes the storage's last gold before the pockets' iron");
        RecipeInputs.Plan plan = RecipeInputs.plan(slots, List.of(gold, plate), 1);
        assertNotNull(plan);
        assertEquals(plan.items().stream().map(RecipeInputsTest::said).toList(),
                shares.stream().flatMap(List::stream).map(RecipeInputsTest::said).toList(), "the shares together are the plan's items");
        assertEquals(2, slots.get(0).getCount(), "nothing is changed");

        List<List<ItemStack>> shortOf = RecipeInputs.shares(inventory(new ItemStack(Items.GOLD_INGOT, 1)), List.of(plate, SizedIngredient.of(Items.STICK, 1)), 0);
        assertEquals(List.of("1 gold_ingot"), shortOf.get(0).stream().map(RecipeInputsTest::said).toList(), "a short input lists what there is");
        assertTrue(shortOf.get(1).isEmpty(), "and an input with nothing lists nothing");
    }

    private static String said(ItemStack stack) {
        return stack.getCount() + " " + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
    }

    @Test
    void anInputOneItemPaysStillTakesTheFirstSlot() {
        List<ItemStack> slots = inventory(new ItemStack(Items.IRON_INGOT, 1), new ItemStack(Items.IRON_INGOT, 5));
        RecipeInputs.Plan plan = RecipeInputs.plan(slots, List.of(SizedIngredient.of(Items.IRON_INGOT, 2)));
        assertNotNull(plan);
        assertEquals(java.util.Map.of(0, 1, 1, 1), plan.slots());
    }

    @Test
    void heldCountsEverySlot() {
        List<ItemStack> slots = inventory(new ItemStack(Items.IRON_INGOT, 2), new ItemStack(Items.STONE, 5), new ItemStack(Items.IRON_INGOT, 4));
        assertEquals(6, RecipeInputs.held(slots, SizedIngredient.of(Items.IRON_INGOT, 9)));
    }

    @Test
    void oneStackCannotPayTwoInputs() {
        List<ItemStack> slots = inventory(new ItemStack(Items.IRON_INGOT, 3));
        assertNull(RecipeInputs.plan(slots, List.of(SizedIngredient.of(Items.IRON_INGOT, 2), SizedIngredient.of(Items.IRON_INGOT, 2))));
    }

    @Test
    void oneMissingInputRefusesTheWholeRecipe() {
        List<ItemStack> slots = inventory(new ItemStack(Items.IRON_INGOT, 9));
        assertNull(RecipeInputs.plan(slots, List.of(SizedIngredient.of(Items.IRON_INGOT, 1), SizedIngredient.of(Items.STONE, 1))));
    }

    @Test
    void aJobSavedBeforeItemRecipesLoadsWithNoItems() {
        var old = JsonParser.parseString("""
                {"recipe": "void_reclaimer:replicator/test", "results": [{"id": "minecraft:stone", "count": 1}], "progress": 3, "total": 9}
                """);
        ReplicatorJob job = ReplicatorJob.CODEC.parse(JsonOps.INSTANCE, old).getOrThrow();
        assertTrue(job.items().isEmpty());
        assertEquals(3, job.progress());
    }

    private static final String GOOD_JOB = """
            {"recipe": "void_reclaimer:replicator/good", "results": [{"id": "minecraft:stone", "count": 1}], "items": [{"id": "minecraft:iron_ingot", "count": 2}], "total": 9}
            """;

    @Test
    void anItemFromAGoneModCostsThatItemAndNotTheQueue() {
        String bad = """
                {"recipe": "void_reclaimer:replicator/bad", "results": [{"id": "gone_mod:thing", "count": 1}],
                 "items": [{"id": "minecraft:iron_ingot", "count": 1}, {"id": "gone_mod:part", "count": 1}], "total": 9}
                """;
        String unreadable = "{\"recipe\": 5}";
        var saved = JsonParser.parseString("{\"jobs\": [" + GOOD_JOB + "," + unreadable + "," + bad + "], \"buffer\": [{\"id\": \"minecraft:stone\", \"count\": 1}, {\"id\": \"gone_mod:thing\", \"count\": 1}]}");
        ReplicatorData data = ReplicatorData.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow();
        assertEquals(2, data.jobs().size(), "a bad item took a job with it, or a job that can't be read took the queue");
        assertEquals(1, data.jobs().get(0).items().size(), "the good job lost its items");
        assertEquals(1, data.jobs().get(1).items().size(), "the bad job lost the item it could still read");
        assertTrue(data.jobs().get(1).results().isEmpty(), "a result that has gone stays gone");
        assertEquals(1, data.buffer().size(), "the output lost a good item to a bad one");
    }

    @Test
    void aJobKeepsItsItemsThroughASaveAndAdvancing() {
        ReplicatorJob job = new ReplicatorJob(ID, List.of(new ItemStack(Items.STONE)), DustCost.NONE, List.of(new ItemStack(Items.IRON_INGOT, 2)), Optional.empty(), 0, 9);
        var saved = ReplicatorJob.CODEC.encodeStart(JsonOps.INSTANCE, job).getOrThrow();
        ReplicatorJob loaded = ReplicatorJob.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow();
        assertEquals(1, loaded.items().size());
        assertEquals(2, loaded.items().get(0).getCount());
        assertEquals(1, job.advanced().items().size(), "a job that drops its items while it runs could not refund them");
    }
}
