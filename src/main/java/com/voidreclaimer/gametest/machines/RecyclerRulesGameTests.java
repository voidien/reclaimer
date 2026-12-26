package com.voidreclaimer.gametest.machines;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.HudLink;
import com.voidreclaimer.body.IssuedParts;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.recycler.HeldContents;
import com.voidreclaimer.recycler.RecycleRules.Answer;
import com.voidreclaimer.recycler.RecycleRules.Outcome;
import com.voidreclaimer.recycler.Recycling;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.registry.ModMaterials;
import com.voidreclaimer.registry.ModRecipeTypes;
import com.voidreclaimer.registry.ModTags;
import com.voidreclaimer.replicator.DustWorth;
import com.voidreclaimer.salvage.Salvage;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** What the Recycler answers for real stacks ({@code recycler/Recycling}): the dust, what counts as holding something, and the tag. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RecyclerRulesGameTests {
    private RecyclerRulesGameTests() {}

    private static Answer answer(GameTestHelper helper, ItemStack stack) {
        return Recycling.of(helper.getLevel().getRecipeManager(), helper.getLevel().registryAccess(), stack);
    }

    private static void is(GameTestHelper helper, String what, ItemStack stack, Outcome expected) {
        Answer answer = answer(helper, stack);
        helper.assertTrue(answer.outcome() == expected, what + ": " + answer + ", not " + expected);
        helper.assertTrue(expected == Outcome.GIVES_DUST == answer.dust().total() > 0f, what + " gives " + answer.dust());
    }

    private static CustomData data(String key) {
        CompoundTag tag = new CompoundTag();
        tag.putString(key, "something");
        return CustomData.of(tag);
    }

    /** A built item gives the config's share of its worth, a worn part by its condition, and what only the data map prices all of that. */
    @GameTest(template = "empty")
    public static void theRecyclerGivesItsShareOfAnItemsWorth(GameTestHelper helper) {
        ItemStack tank = new ItemStack(ModItems.DUST_TANK.get(), 5);
        float worth = DustWorth.of(helper.getLevel().getRecipeManager(), helper.getLevel().registryAccess(), tank.getItem()).total();
        float share = Config.RECYCLER_SHARE.get().floatValue();
        helper.assertTrue(worth > 0f, "a Dust Tank is worth nothing");
        float gives = answer(helper, tank).dust().total();
        helper.assertTrue(Math.abs(gives - share * worth) < 1e-3f, "one of five Dust Tanks gives " + gives + ", not " + share + " of " + worth);

        ItemStack part = new ItemStack(ModItems.DUST_SENSOR.get());
        float whole = answer(helper, part).dust().total();
        part.set(ModDataComponents.CONDITION.get(), 0.5f);
        float worn = answer(helper, part).dust().total();
        helper.assertTrue(whole > 0f && Math.abs(worn - whole / 2f) < 1e-3f, "a half worn part gives " + worn + ", a new one " + whole);
        part.set(ModDataComponents.CONDITION.get(), 0f);
        is(helper, "a part worn out", part, Outcome.NO_WORTH);

        ItemStack scrap = new ItemStack(ModItems.RELIC_SCRAP.get());
        helper.assertTrue(DustWorth.of(helper.getLevel().getRecipeManager(), helper.getLevel().registryAccess(), scrap.getItem()).isFree(), "a recipe makes Relic Scrap");
        helper.assertTrue(answer(helper, scrap).dust().equals(Salvage.valueOf(scrap.getItem())), "Relic Scrap gives " + answer(helper, scrap));
        is(helper, "stone", new ItemStack(Items.STONE), Outcome.NO_WORTH);
        is(helper, "nothing", ItemStack.EMPTY, Outcome.NO_WORTH);
        helper.succeed();
    }

    /**
     * A Motor, a Circuit and the like are worth what they take past the ingots and the redstone, so they can go in. An ingot made only from
     * its own other shapes has no worth; iron has a way in, the Fabricator's 4 Metallic Dust, and its block is worth nine of it.
     */
    @GameTest(template = "empty")
    public static void aMotorHasAWorthAndAnIngotNoDustMakesHasNone(GameTestHelper helper) {
        for (var part : List.of(ModMaterials.CIRCUIT, ModMaterials.POWER_CELL, ModMaterials.MOTOR, ModMaterials.SUPERCONDUCTOR)) {
            is(helper, part.getId().toString(), new ItemStack(part.get()), Outcome.GIVES_DUST);
        }
        for (var item : List.of(Items.GOLD_INGOT, Items.GOLD_NUGGET, Items.GOLD_BLOCK, Items.COPPER_INGOT, Items.COPPER_BLOCK, Items.REDSTONE, Items.REDSTONE_BLOCK)) {
            helper.assertTrue(worth(helper, item) == 0f, item + " is worth " + worth(helper, item));
            is(helper, item.toString(), new ItemStack(item), Outcome.NO_WORTH);
        }
        float iron = worth(helper, Items.IRON_INGOT);
        helper.assertTrue(iron > 0f && Math.abs(worth(helper, Items.IRON_BLOCK) - 9f * iron) < 1e-3f, "iron is worth " + iron + ", its block " + worth(helper, Items.IRON_BLOCK));
        // Its way with Circuits and a Power Cell looks cheaper, as those leave their redstone out: the price in dust alone stands.
        float relay = worth(helper, ModItems.RELAY.get());
        float alone = (float) helper.getLevel().getRecipeManager().getAllRecipesFor(ModRecipeTypes.REPLICATOR.get()).stream()
                .filter(holder -> holder.value().results().stream().anyMatch(made -> made.is(ModItems.RELAY.get())))
                .flatMap(holder -> holder.value().priceInDustAlone().stream()).mapToDouble(cost -> cost.total()).min().orElseThrow();
        helper.assertTrue(Math.abs(relay - alone) < 1e-3f, "a Relay is worth " + relay + ", not its " + alone + " in dust alone");
        helper.succeed();
    }

    private static float worth(GameTestHelper helper, Item item) {
        return DustWorth.of(helper.getLevel().getRecipeManager(), helper.getLevel().registryAccess(), item).total();
    }

    /** An issued part is taken for nothing; a starter shell's, as free, is left. */
    @GameTest(template = "empty")
    public static void aPartThatCameFreeGivesTheRecyclerNoDust(GameTestHelper helper) {
        is(helper, "a sensor", new ItemStack(ModItems.DUST_SENSOR.get()), Outcome.GIVES_DUST);
        is(helper, "an issued sensor", IssuedParts.issue(new ItemStack(ModItems.DUST_SENSOR.get()), 3), Outcome.TAKEN_FOR_NOTHING);
        is(helper, "a starter shell's sensor", IssuedParts.starterShell(new ItemStack(ModItems.DUST_SENSOR.get())), Outcome.NO_WORTH);
        helper.succeed();
    }

    /** An item in {@code #void_reclaimer:never_recycled} (the test pack's Survey Probe) stays, though it has a worth, and an issued one too. */
    @GameTest(template = "empty")
    public static void theTagKeepsAnItemOutOfTheRecycler(GameTestHelper helper) {
        ItemStack probe = new ItemStack(ModItems.SURVEY_PROBE.get());
        helper.assertTrue(probe.is(ModTags.NEVER_RECYCLED), "the test pack's tag did not load");
        helper.assertTrue(!DustWorth.of(helper.getLevel().getRecipeManager(), helper.getLevel().registryAccess(), probe.getItem()).isFree(), "a Survey Probe is worth nothing");
        is(helper, "a Survey Probe", probe, Outcome.KEPT_OUT);
        is(helper, "an issued Survey Probe", IssuedParts.issue(probe.copy(), 1), Outcome.KEPT_OUT);
        helper.succeed();
    }

    /** What the mod itself keeps out: Aeronautics' Steam Vent, which would pay, and its two small propellers (the owner's answer of 2026-12-25). */
    @GameTest(template = "empty")
    public static void theRecyclerRefusesTheVentAndTheTwoSmallPropellers(GameTestHelper helper) {
        for (String id : List.of("steam_vent", "wooden_propeller", "andesite_propeller")) {
            ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("aeronautics", id)));
            helper.assertTrue(!stack.isEmpty(), "Aeronautics has no " + id);
            helper.assertTrue(!DustWorth.of(helper.getLevel().getRecipeManager(), helper.getLevel().registryAccess(), stack.getItem()).isFree(), id + " is worth nothing");
            is(helper, id, stack, Outcome.KEPT_OUT);
        }
        helper.succeed();
    }

    /** What holds something is left whole, whoever's container it is; an empty one, a name or a setting is no contents. */
    @GameTest(template = "empty")
    public static void whatStillHoldsSomethingIsLeft(GameTestHelper helper) {
        ItemStack tank = new ItemStack(ModItems.DUST_TANK.get());
        tank.set(ModDataComponents.HELD_DUST.get(), DustData.EMPTY);
        is(helper, "an empty Dust Tank", tank, Outcome.GIVES_DUST);
        tank.set(ModDataComponents.HELD_DUST.get(), DustData.of(1f, 0f, 0f, 0f));
        is(helper, "a Dust Tank with dust in it", tank, Outcome.HOLDS_SOMETHING);

        ItemStack unread = IssuedParts.issue(new ItemStack(ModItems.DUST_TANK.get()), 0);
        unread.set(ModDataComponents.KEPT_UNREAD.get(), CustomData.EMPTY);
        is(helper, "a block that keeps what could not be read", unread, Outcome.HOLDS_SOMETHING);

        ItemStack core = new ItemStack(ModItems.CORTEX.get());
        is(helper, "a Cortex", core, Outcome.GIVES_DUST);
        core.set(ModDataComponents.HUD_LINK.get(), HudLink.of(new ItemStack(ModItems.HUD_LINK.get())));
        is(helper, "a Cortex with a HUD Link fitted", core, Outcome.HOLDS_SOMETHING);

        ItemStack box = new ItemStack(ModItems.DUST_TANK.get());
        box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(ItemStack.EMPTY)));
        is(helper, "a box with nothing in it", box, Outcome.GIVES_DUST);
        box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(new ItemStack(Items.DIAMOND))));
        is(helper, "a box with a diamond in it", box, Outcome.HOLDS_SOMETHING);

        // Data of a mod nobody here knows: something, unless it is empty.
        ItemStack strange = new ItemStack(ModItems.DUST_TANK.get());
        strange.set(DataComponents.CUSTOM_DATA, data("strange"));
        is(helper, "an item with a stranger's data", strange, Outcome.HOLDS_SOMETHING);
        strange.set(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        is(helper, "an item with empty data", strange, Outcome.GIVES_DUST);
        ItemStack block = new ItemStack(ModItems.DUST_TANK.get());
        block.set(DataComponents.BLOCK_ENTITY_DATA, data("id"));
        is(helper, "a block entity's name alone", block, Outcome.GIVES_DUST);

        helper.assertTrue(HeldContents.holds(new ItemStack(Items.WATER_BUCKET)), "a water bucket holds nothing");
        helper.assertTrue(!HeldContents.holds(new ItemStack(Items.BUCKET)), "an empty bucket holds something");

        ItemStack named = new ItemStack(ModItems.HELPER_DRONE.get());
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Bob"));
        named.set(ModDataComponents.HELPER_BATTERY.get(), 0.5f);
        is(helper, "a named drone with half its charge", named, Outcome.GIVES_DUST);
        helper.succeed();
    }

    /**
     * Fresh from the Replicator, everything with a worth can go back in: no item is refused for what every one of its kind carries. But for
     * those made carrying something: a Gravimeter with the Orbital Computer paid for on it, the first ship's schematic, and the test pack's
     * drone shell of another chassis (its worth would be the plain shell's, 5 dust or not).
     */
    @GameTest(template = "empty")
    public static void whatTheReplicatorMakesHoldsNothing(GameTestHelper helper) {
        Set<String> holding = new TreeSet<>();
        int gave = 0;
        for (var holder : helper.getLevel().getRecipeManager().getAllRecipesFor(ModRecipeTypes.REPLICATOR.get())) {
            for (ItemStack result : holder.value().results()) {
                Outcome outcome = answer(helper, result).outcome();
                gave += outcome == Outcome.GIVES_DUST ? 1 : 0;
                if (outcome == Outcome.HOLDS_SOMETHING) {
                    holding.add(holder.id().toString());
                }
            }
        }
        helper.assertTrue(gave >= 190, "only " + gave + " results of the Replicator's recipes give dust");
        helper.assertTrue(holding.equals(Set.of("void_reclaimer:replicator/first_ship_schematic", "void_reclaimer:replicator/orbital_computer",
                        "void_reclaimer_test:replicator/tripod_shell")),
                "made holding something: " + holding);
        helper.succeed();
    }
}
