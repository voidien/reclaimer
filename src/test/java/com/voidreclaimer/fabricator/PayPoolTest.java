package com.voidreclaimer.fabricator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.replicator.RecipeInputs;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Paying a Fabricator job from the body and then the storage touching it ({@link PayPool}), over plain item handlers. */
class PayPoolTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static ItemStackHandler chest(ItemStack... stacks) {
        ItemStackHandler handler = new ItemStackHandler(Math.max(1, stacks.length));
        for (int slot = 0; slot < stacks.length; slot++) {
            handler.setStackInSlot(slot, stacks[slot]);
        }
        return handler;
    }

    private static RecipeInputs.Plan plan(PayPool pool, int planks) {
        return RecipeInputs.plan(pool.stacks(), List.of(SizedIngredient.of(Items.OAK_PLANKS, planks)));
    }

    @Test
    void theStorageIsSpentBeforeTheBody() {
        List<ItemStack> body = List.of(new ItemStack(Items.OAK_PLANKS, 2));
        ItemStackHandler stored = chest(new ItemStack(Items.OAK_PLANKS, 4));
        PayPool pool = PayPool.of(body, List.of(stored), 100);
        assertEquals(1, pool.storageSlots());
        assertEquals(1, pool.bodySlots());
        RecipeInputs.Plan plan = plan(pool, 3);
        assertNotNull(plan);
        assertTrue(pool.take(plan, stack -> {}));
        assertEquals(1, stored.getStackInSlot(0).getCount(), "the chest's planks go first");
        assertEquals(2, body.get(0).getCount(), "the body keeps its own");
        assertEquals(3, plan.items().stream().mapToInt(ItemStack::getCount).sum());
    }

    @Test
    void theStorageIsSpentBeforeTheBodyForAnInputSeveralItemsPay() {
        // Iron stands for our Plate, which the plate tag lists first, and gold for a brass sheet.
        SizedIngredient plate = new SizedIngredient(net.minecraft.world.item.crafting.Ingredient.of(Items.IRON_INGOT, Items.GOLD_INGOT), 1);
        List<ItemStack> body = List.of(new ItemStack(Items.IRON_INGOT, 1));
        ItemStackHandler stored = chest(new ItemStack(Items.GOLD_INGOT, 1));
        PayPool pool = PayPool.of(body, List.of(stored), 100);
        RecipeInputs.Plan plan = RecipeInputs.plan(pool.stacks(), List.of(plate), pool.storageSlots());
        assertNotNull(plan);
        assertTrue(pool.take(plan, stack -> {}));
        assertTrue(stored.getStackInSlot(0).isEmpty(), "the chest's gold pays");
        assertEquals(1, body.get(0).getCount(), "the body keeps its iron for flying");
    }

    @Test
    void theBodyPaysWhatTheStorageLacks() {
        List<ItemStack> body = List.of(new ItemStack(Items.OAK_PLANKS, 2));
        ItemStackHandler stored = chest(new ItemStack(Items.OAK_PLANKS, 2));
        PayPool pool = PayPool.of(body, List.of(stored), 100);
        assertTrue(pool.take(plan(pool, 3), stack -> {}));
        assertEquals(0, stored.getStackInSlot(0).getCount(), "the chest gives all it has");
        assertEquals(1, body.get(0).getCount(), "the body gives the one more");
    }

    @Test
    void theStorageAloneCanPay() {
        List<ItemStack> body = List.of(ItemStack.EMPTY);
        ItemStackHandler stored = chest(new ItemStack(Items.OAK_PLANKS, 2), new ItemStack(Items.OAK_PLANKS, 5));
        PayPool pool = PayPool.of(body, List.of(stored), 100);
        assertTrue(pool.take(plan(pool, 4), stack -> {}));
        assertEquals(0, stored.getStackInSlot(0).getCount());
        assertEquals(3, stored.getStackInSlot(1).getCount());
    }

    @Test
    void shortOfItemsMakesNoPlan() {
        PayPool pool = PayPool.of(List.of(new ItemStack(Items.OAK_PLANKS, 1)), List.of(chest(new ItemStack(Items.OAK_PLANKS, 1))), 100);
        assertEquals(null, plan(pool, 3));
    }

    @Test
    void aContainerThatWontGiveStopsThePaymentBeforeAnythingIsTaken() {
        List<ItemStack> body = List.of(new ItemStack(Items.OAK_PLANKS, 2));
        ItemStackHandler fine = chest(new ItemStack(Items.OAK_PLANKS, 1));
        ItemStackHandler stubborn = new ItemStackHandler(1) {
            @Override
            public ItemStack extractItem(int slot, int amount, boolean simulate) {
                return ItemStack.EMPTY;
            }
        };
        stubborn.setStackInSlot(0, new ItemStack(Items.OAK_PLANKS, 5));
        PayPool pool = PayPool.of(body, List.of(fine, stubborn), 100);
        RecipeInputs.Plan plan = plan(pool, 6);
        assertNotNull(plan);
        assertFalse(pool.take(plan, stack -> {}), "the stubborn chest refuses");
        assertEquals(2, body.get(0).getCount(), "the body paid nothing");
        assertEquals(1, fine.getStackInSlot(0).getCount(), "the other chest gave nothing");
    }

    @Test
    void aContainerThatGivesLessThanItPromisedGetsWhatWasTakenBack() {
        List<ItemStack> body = List.of(new ItemStack(Items.OAK_PLANKS, 1));
        ItemStackHandler fine = chest(new ItemStack(Items.OAK_PLANKS, 2));
        ItemStackHandler lying = new ItemStackHandler(1) {
            @Override
            public ItemStack extractItem(int slot, int amount, boolean simulate) {
                return super.extractItem(slot, simulate ? amount : amount - 1, simulate);
            }
        };
        lying.setStackInSlot(0, new ItemStack(Items.OAK_PLANKS, 3));
        PayPool pool = PayPool.of(body, List.of(fine, lying), 100);
        RecipeInputs.Plan plan = plan(pool, 6);
        assertNotNull(plan);
        List<ItemStack> spilled = new ArrayList<>();
        assertFalse(pool.take(plan, spilled::add));
        assertEquals(1, body.get(0).getCount(), "the body paid nothing");
        assertEquals(2, fine.getStackInSlot(0).getCount(), "what the first chest gave went back");
        assertEquals(3, lying.getStackInSlot(0).getCount(), "what the lying chest did give went back too");
        assertTrue(spilled.isEmpty(), "nothing needed to spill: " + spilled);
    }

    @Test
    void onlyTheFirstSlotsUpToTheLimitAreLookedThrough() {
        ItemStackHandler stored = chest(new ItemStack(Items.OAK_PLANKS, 1), new ItemStack(Items.OAK_PLANKS, 1), new ItemStack(Items.OAK_PLANKS, 1));
        PayPool pool = PayPool.of(List.of(), List.of(stored), 2);
        assertEquals(2, pool.stacks().size());
        assertEquals(0, pool.bodySlots());
    }

    @Test
    void theStorageRowIsCopiesSoLookingChangesNothing() {
        ItemStackHandler stored = chest(new ItemStack(Items.OAK_PLANKS, 4));
        PayPool pool = PayPool.of(List.of(), List.of(stored), 10);
        pool.stacks().get(0).shrink(3);
        assertEquals(4, stored.getStackInSlot(0).getCount());
        List<IItemHandler> none = List.of();
        assertEquals(0, PayPool.of(List.of(), none, 10).stacks().size());
    }
}
