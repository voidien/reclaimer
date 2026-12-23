package com.voidreclaimer.api.body;

import com.mojang.serialization.Codec;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * The HUD Link fitted in a core module: the data component {@code void_reclaimer:hud_link} on the core's stack, holding the fitted Link's own
 * stack whole (a pack's or an addon's Link keeps its data), kept by the body's save and sent to the client with it. What may be fitted is the
 * item tag {@code #void_reclaimer:hud_links}, never one item. A body's HUD is complete while a working core carries one
 * ({@link #fitted}): any core of a body with more than one (a datapack's section can have two mounts); in a frame with a smaller body docked as its core, the docked body's. Both sides. A Link that is
 * also in {@code #void_reclaimer:ar_links} (the HUD Link Mk II) draws AR as well ({@link #drawsAr}; docs/design/ui.md, "HUD Link Mk II and AR").
 */
public final class HudLink {
    /** The data component's id. */
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "hud_link");
    /** The data component's key in {@link Registries#DATA_COMPONENT_TYPE}. */
    public static final ResourceKey<DataComponentType<?>> KEY = ResourceKey.create(Registries.DATA_COMPONENT_TYPE, ID);
    /** The items that may be fitted in a core as its HUD Link. */
    public static final TagKey<Item> TAG = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("void_reclaimer", "hud_links"));
    /** The HUD Links that draw AR when fitted (the HUD Link Mk II); each is in {@link #TAG} too, or it can't be fitted. */
    public static final TagKey<Item> AR_TAG = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("void_reclaimer", "ar_links"));

    /** Saved as the fitted Link's stack, one item: an item or a component that can't be read fails the core's stack, which the body keeps as saved. */
    public static final Codec<HudLink> CODEC = ItemStack.SINGLE_ITEM_CODEC.xmap(HudLink::new, link -> link.stack);
    public static final StreamCodec<RegistryFriendlyByteBuf, HudLink> STREAM_CODEC = ItemStack.STREAM_CODEC.map(HudLink::new, link -> link.stack);

    private final ItemStack stack;

    private HudLink(ItemStack stack) {
        this.stack = stack;
    }

    /** The component for {@code link} fitted: one of it, copied. */
    public static HudLink of(ItemStack link) {
        return new HudLink(link.copyWithCount(1));
    }

    /** The fitted Link's stack, a copy. */
    public ItemStack stack() {
        return stack.copy();
    }

    /** Whether {@code stack} may be fitted in a core as a HUD Link ({@link #TAG}). */
    public static boolean isLink(ItemStack stack) {
        return !stack.isEmpty() && stack.is(TAG);
    }

    /** Whether {@code core} carries a HUD Link. */
    public static boolean carries(ItemStack core) {
        DataComponentType<?> type = BuiltInRegistries.DATA_COMPONENT_TYPE.get(KEY);
        return type != null && core.has(type);
    }

    /** Whether {@code stack} is a HUD Link that draws AR ({@link #TAG} and {@link #AR_TAG}). */
    public static boolean isArLink(ItemStack stack) {
        return isLink(stack) && stack.is(AR_TAG);
    }

    /** Whether {@code core} carries a HUD Link that draws AR ({@link #AR_TAG}). */
    public static boolean carriesAr(ItemStack core) {
        DataComponentType<?> type = BuiltInRegistries.DATA_COMPONENT_TYPE.get(KEY);
        return type != null && core.get(type) instanceof HudLink link && link.stack.is(AR_TAG);
    }

    /** Whether a working core of {@code body} carries a HUD Link that draws AR, as {@link #fitted} counts one. */
    public static boolean drawsAr(BodyParts body) {
        return body.hasInstalled(ModuleKind.CORE, HudLink::carriesAr);
    }

    /** Whether a working core of {@code body} carries a HUD Link ({@link BodyParts#hasInstalled}). */
    public static boolean fitted(BodyParts body) {
        return body.hasInstalled(ModuleKind.CORE, HudLink::carries);
    }

    // ItemStack has no equals of its own, and a component's value is compared by equals: two cores carrying like Links must stack and match.
    @Override
    public boolean equals(Object o) {
        return o instanceof HudLink other && ItemStack.matches(stack, other.stack);
    }

    @Override
    public int hashCode() {
        return ItemStack.hashItemAndComponents(stack) * 31 + stack.getCount();
    }

    @Override
    public String toString() {
        return "HudLink[" + stack + "]";
    }
}
