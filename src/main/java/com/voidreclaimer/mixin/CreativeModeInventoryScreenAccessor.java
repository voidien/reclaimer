package com.voidreclaimer.mixin;

import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.item.CreativeModeTab;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * The creative inventory's open tab ({@code selectedTab}, private and static: the tab the next creative screen opens on, as vanilla keeps it
 * between openings), for {@code /vrphoto screen vanilla_creative}'s states: the twin sets it, then builds the screen as vanilla does, whose
 * {@code init} opens that tab and the page it is on. A debug twin's use only.
 */
@Mixin(CreativeModeInventoryScreen.class)
public interface CreativeModeInventoryScreenAccessor {
    @Accessor("selectedTab")
    static void void_reclaimer$setSelectedTab(CreativeModeTab tab) {
        throw new AssertionError("mixin accessor");
    }
}
