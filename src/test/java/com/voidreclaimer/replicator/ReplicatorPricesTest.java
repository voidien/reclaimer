package com.voidreclaimer.replicator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.voidreclaimer.dust.DustData;
import java.util.List;
import java.util.Optional;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import org.junit.jupiter.api.Test;

/** The owner's answer of 2026-11-15, "One row with two prices": which price a body pays, and how a recipe says it has two. */
class ReplicatorPricesTest {
    // The recipes below hold item stacks, so the registries are up before the first of them is built.
    static {
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
    }

    /** Two iron ingots and 10 Metallic, or 30 Metallic alone: the recipe a component swap makes. */
    private static final ReplicatorRecipe TWO = new ReplicatorRecipe(List.of(new ItemStack(Items.STONE)), DustCost.of(10, 0, 0, 0), 5,
            ReplicatorCategories.BLOCKS, Milestones.AWAKENING, Optional.empty(), Optional.empty(), List.of(SizedIngredient.of(Items.IRON_INGOT, 2)))
            .withDustOnly(DustCost.of(30, 0, 0, 0));
    private static final List<ItemStack> IRON = List.of(new ItemStack(Items.IRON_INGOT, 2));
    private static final List<ItemStack> NOTHING_HELD = List.of(new ItemStack(Items.DIRT, 5));

    @Test
    void aBodyWithTheItemsAndTheDustPaysTheCheaperPriceTheComponentOne() {
        ReplicatorPrices.Chosen chosen = ReplicatorPrices.choose(TWO, DustData.of(100, 0, 0, 0), IRON);
        assertFalse(chosen.dustOnly());
        assertSame(TWO, chosen.recipe());
        assertEquals(List.of(new ItemStack(Items.IRON_INGOT, 2)).size(), chosen.plan().items().size(), "it takes the iron");
    }

    @Test
    void aBodyWithoutTheItemsPaysTheDustAlone() {
        ReplicatorPrices.Chosen chosen = ReplicatorPrices.choose(TWO, DustData.of(30, 0, 0, 0), NOTHING_HELD);
        assertTrue(chosen.dustOnly());
        assertEquals(DustCost.of(30, 0, 0, 0), chosen.recipe().cost());
        assertTrue(chosen.recipe().inputs().isEmpty(), "the dust-only price takes no items");
        assertEquals(RecipeInputs.NOTHING, chosen.plan());
        assertTrue(chosen.recipe().dustOnly().isEmpty(), "and has no second price of its own");
    }

    @Test
    void aBodyThatCanPayOnlyOnePriceTakesIt() {
        // The items, with too little dust for the dust-only price: the component price.
        assertFalse(ReplicatorPrices.choose(TWO, DustData.of(10, 0, 0, 0), IRON).dustOnly());
        // Dust for the dust-only price and the items, but not for the component price (a pack's second price can be the cheaper in one kind).
        ReplicatorRecipe odd = new ReplicatorRecipe(List.of(new ItemStack(Items.STONE)), DustCost.of(0, 10, 0, 0), 5, ReplicatorCategories.BLOCKS,
                Milestones.AWAKENING, Optional.empty(), Optional.empty(), List.of(SizedIngredient.of(Items.IRON_INGOT, 2)))
                .withDustOnly(DustCost.of(30, 0, 0, 0));
        ReplicatorPrices.Chosen chosen = ReplicatorPrices.choose(odd, DustData.of(30, 0, 0, 0), IRON);
        assertTrue(chosen.dustOnly(), "the only price it can pay");
    }

    @Test
    void whenNeitherCanBePaidTheBodyIsShownThePriceItIsClosestTo() {
        // Holding the items: the component price, short of dust.
        ReplicatorPrices.Chosen holding = ReplicatorPrices.choose(TWO, DustData.of(5, 0, 0, 0), IRON);
        assertFalse(holding.dustOnly());
        assertEquals(DustCost.of(10, 0, 0, 0), holding.recipe().cost());
        // Holding some of the items: still the component price, short of the rest, so a body is told which item it lacks.
        ReplicatorPrices.Chosen partway = ReplicatorPrices.choose(TWO, DustData.of(5, 0, 0, 0), List.of(new ItemStack(Items.IRON_INGOT, 1)));
        assertFalse(partway.dustOnly());
        assertNull(partway.plan(), "one of the two iron ingots");
        // With the dust for the plain price, the same body just pays it and keeps its iron.
        assertTrue(ReplicatorPrices.choose(TWO, DustData.of(30, 0, 0, 0), List.of(new ItemStack(Items.IRON_INGOT, 1))).dustOnly());
        // Holding none: the dust-only price, so a body is not told it lacks iron it never meant to use.
        ReplicatorPrices.Chosen empty = ReplicatorPrices.choose(TWO, DustData.of(5, 0, 0, 0), NOTHING_HELD);
        assertTrue(empty.dustOnly());
        assertEquals(DustCost.of(30, 0, 0, 0), empty.recipe().cost());
    }

    @Test
    void aHeldShiftPaysTheDustAloneOfARecipeThatHasItWhateverTheBodyHolds() {
        // 2 iron held and dust for either: the component price is the cheaper, and a held Shift still takes the dust alone
        assertFalse(ReplicatorPrices.choose(TWO, DustData.of(100, 0, 0, 0), IRON).dustOnly());
        ReplicatorPrices.Chosen alone = ReplicatorPrices.dustAlone(TWO);
        assertTrue(alone.dustOnly());
        assertEquals(DustCost.of(30, 0, 0, 0), alone.recipe().cost());
        assertTrue(alone.recipe().inputs().isEmpty(), "it takes no items, so the iron stays");
        assertEquals(RecipeInputs.NOTHING, alone.plan());
    }

    @Test
    void aRecipeWithOnePriceHasNoDustAlone() {
        ReplicatorRecipe one = new ReplicatorRecipe(List.of(new ItemStack(Items.STONE)), DustCost.of(10, 0, 0, 0), 5, ReplicatorCategories.BLOCKS,
                Milestones.AWAKENING, Optional.empty(), Optional.empty(), List.of(SizedIngredient.of(Items.IRON_INGOT, 2)));
        assertNull(ReplicatorPrices.dustAlone(one));
    }

    @Test
    void aTieInDustTakesTheOneThatSpendsNoItems() {
        ReplicatorRecipe tie = new ReplicatorRecipe(List.of(new ItemStack(Items.STONE)), DustCost.of(30, 0, 0, 0), 5, ReplicatorCategories.BLOCKS,
                Milestones.AWAKENING, Optional.empty(), Optional.empty(), List.of(SizedIngredient.of(Items.IRON_INGOT, 2)))
                .withDustOnly(DustCost.of(30, 0, 0, 0));
        assertTrue(ReplicatorPrices.choose(tie, DustData.of(30, 0, 0, 0), IRON).dustOnly(), "the items would buy nothing");
    }

    @Test
    void aRecipeWithOnePriceHasNoChoice() {
        ReplicatorRecipe one = new ReplicatorRecipe(List.of(new ItemStack(Items.STONE)), DustCost.of(10, 0, 0, 0), 5, ReplicatorCategories.BLOCKS,
                Milestones.AWAKENING, Optional.empty(), Optional.empty(), List.of(SizedIngredient.of(Items.IRON_INGOT, 2)));
        assertSame(one, one.asDustOnly(), "no second price: itself");
        ReplicatorPrices.Chosen lacking = ReplicatorPrices.choose(one, DustData.of(100, 0, 0, 0), NOTHING_HELD);
        assertSame(one, lacking.recipe());
        assertNull(lacking.plan(), "its items are missing, as before");
        assertEquals(Optional.empty(), one.priceInDustAlone(), "a recipe that takes items has no price in dust alone");
        ReplicatorRecipe plain = new ReplicatorRecipe(new ItemStack(Items.STONE), DustCost.of(4, 0, 0, 0), 5, ReplicatorCategories.BLOCKS, Milestones.AWAKENING);
        assertEquals(Optional.of(DustCost.of(4, 0, 0, 0)), plain.priceInDustAlone());
        assertEquals(Optional.of(DustCost.of(30, 0, 0, 0)), TWO.priceInDustAlone());
    }

    @Test
    void theSecondPriceIsReadFromJsonAndALoneRecipeOfAPackIsUnchanged() {
        ReplicatorRecipe two = ReplicatorRecipe.CODEC.codec().parse(JsonOps.INSTANCE, JsonParser.parseString("""
                {"result": {"id": "minecraft:stone"}, "cost": {"metallic": 10.0}, "dust_only": {"metallic": 30.0},
                 "inputs": [{"ingredient": {"item": "minecraft:iron_ingot"}, "count": 2}],
                 "ticks": 100, "category": "blocks", "milestone": "awakening"}""")).getOrThrow();
        assertEquals(Optional.of(DustCost.of(30, 0, 0, 0)), two.dustOnly());
        ReplicatorRecipe one = ReplicatorRecipe.CODEC.codec().parse(JsonOps.INSTANCE, JsonParser.parseString("""
                {"result": {"id": "minecraft:stone"}, "cost": {"metallic": 10.0},
                 "inputs": [{"ingredient": {"item": "minecraft:iron_ingot"}, "count": 2}],
                 "ticks": 100, "category": "blocks", "milestone": "awakening"}""")).getOrThrow();
        assertEquals(Optional.empty(), one.dustOnly(), "a recipe that does not opt in keeps its one price");
        assertTrue(ReplicatorRecipe.CODEC.codec().parse(JsonOps.INSTANCE, JsonParser.parseString("""
                {"result": {"id": "minecraft:stone"}, "cost": {"metallic": 10.0}, "dust_only": {"metallic": 30.0},
                 "ticks": 100, "category": "blocks", "milestone": "awakening"}""")).isError(),
                "a recipe that takes no items has one price, and says so");
    }

    @Test
    void theSecondPriceSurvivesTheWire() {
        var buf = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), net.minecraft.core.RegistryAccess.fromRegistryOfRegistries(net.minecraft.core.registries.BuiltInRegistries.REGISTRY));
        ReplicatorRecipe.STREAM_CODEC.encode(buf, TWO);
        ReplicatorRecipe read = ReplicatorRecipe.STREAM_CODEC.decode(buf);
        assertEquals(TWO.dustOnly(), read.dustOnly());
        assertEquals(TWO.cost(), read.cost());
    }
}
