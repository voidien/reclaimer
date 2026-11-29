package com.voidreclaimer.registry;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.component.ItemLore;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * {@link SavedStacks#paysAsPlain} and {@link SavedStacks#pays} (the owner's answers of 2026-11-28, {@code n1128q-pays-as-plain} and
 * {@code n1128q-print-keeps-components}): a print never uses up an item whose contents the placed block would lose, and no code matches
 * a Create item requirement without asking ({@link PaysThroughSavedStacksTest}). It boots the game's registries, so it is off the
 * {@code fastTest} list.
 */
class PaysAsPlainTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void aPlainItemOrOneWithOnlyANameLoreOrAnAnvilsCostPaysAsPlain() {
        assertTrue(SavedStacks.paysAsPlain(new ItemStack(Items.CHEST)));
        ItemStack named = new ItemStack(Items.CHEST);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Ore"));
        named.set(DataComponents.LORE, new ItemLore(List.of(Component.literal("from the wreck"))));
        named.set(DataComponents.REPAIR_COST, 1);
        assertTrue(SavedStacks.paysAsPlain(named));
    }

    @Test
    void anItemWithContentsOrAnyOtherComponentNeverPaysAsPlain() {
        ItemStack full = new ItemStack(Items.SHULKER_BOX);
        full.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(new ItemStack(Items.DIAMOND))));
        assertFalse(SavedStacks.paysAsPlain(full), "a box with its slots");
        ItemStack worn = new ItemStack(Items.SHEARS);
        worn.setDamageValue(3);
        assertFalse(SavedStacks.paysAsPlain(worn), "a worn tool");
        ItemStack stripped = new ItemStack(Items.CHEST);
        stripped.remove(DataComponents.MAX_STACK_SIZE);
        assertFalse(SavedStacks.paysAsPlain(stripped), "a default component taken away");
    }

    @Test
    void aPlainRequirementTakesOnlyAPlainItemAStrictOneItsOwnAndAWearAnyThatMatch() {
        ItemStack full = new ItemStack(Items.CHEST);
        full.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(new ItemStack(Items.DIAMOND))));
        var plain = new ItemRequirement.StackRequirement(new ItemStack(Items.CHEST), ItemRequirement.ItemUseType.CONSUME);
        assertTrue(SavedStacks.pays(plain, new ItemStack(Items.CHEST)));
        assertFalse(SavedStacks.pays(plain, full), "a plain requirement paid with a chest and its slots");
        assertFalse(SavedStacks.pays(plain, new ItemStack(Items.BARREL)), "another item");
        var strict = new ItemRequirement.StrictNbtStackRequirement(full.copy(), ItemRequirement.ItemUseType.CONSUME);
        assertTrue(SavedStacks.pays(strict, full), "a strict requirement asks for those very contents");
        assertFalse(SavedStacks.pays(strict, new ItemStack(Items.CHEST)));
        ItemStack worn = new ItemStack(Items.SHEARS);
        worn.setDamageValue(3);
        assertTrue(SavedStacks.pays(new ItemRequirement.StackRequirement(new ItemStack(Items.SHEARS), ItemRequirement.ItemUseType.DAMAGE), worn),
                "a use that only wears the shears");
    }
}
