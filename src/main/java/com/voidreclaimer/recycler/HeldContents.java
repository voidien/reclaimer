package com.voidreclaimer.recycler;

import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.registry.ModDataComponents;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Whether a stack still holds something that would be lost with it. It is asked the safe way round: whatever a stack carries that a new
 * one of its item does not counts as held, unless it is known to be only a look, a setting or a state of the item ({@link #PLAIN}), or is
 * a container with nothing in it. So a container of a mod nobody here has heard of is refused, never emptied into nothing.
 */
public final class HeldContents {
    /** Components that are no contents: names, looks, wear, enchantments, settings, links, readings and charge. Every other one counts. */
    private static final Set<ResourceLocation> PLAIN = Set.of(
            id("minecraft:max_stack_size"), id("minecraft:max_damage"), id("minecraft:damage"), id("minecraft:unbreakable"),
            id("minecraft:custom_name"), id("minecraft:item_name"), id("minecraft:lore"), id("minecraft:rarity"),
            id("minecraft:enchantments"), id("minecraft:repair_cost"), id("minecraft:attribute_modifiers"),
            id("minecraft:custom_model_data"), id("minecraft:hide_additional_tooltip"), id("minecraft:hide_tooltip"),
            id("minecraft:enchantment_glint_override"), id("minecraft:fire_resistant"), id("minecraft:dyed_color"),
            id("minecraft:base_color"), id("minecraft:banner_patterns"), id("minecraft:trim"), id("minecraft:block_state"),
            // Ours: marks the rules read for themselves, wear, charge, settings, links and what an instrument last read.
            id("void_reclaimer:issued"), id("void_reclaimer:starter_shell"), id("void_reclaimer:condition"),
            id("void_reclaimer:helper_battery"), id("void_reclaimer:helper_links"), id("void_reclaimer:nanite_range"),
            id("void_reclaimer:light_pattern"), id("void_reclaimer:carve_brush"), id("void_reclaimer:dome_width"),
            id("void_reclaimer:sensor_link"), id("void_reclaimer:camera_link"), id("void_reclaimer:cargo_relay_link"),
            id("void_reclaimer:planet_sectors"), id("void_reclaimer:planet_marks"),
            // Create's settings, and the number every toolbox carries (its contents are toolbox_inventory).
            id("create:toolbox_uuid"), id("create:banktank_air"), id("create:symmetry_wand"), id("create:symmetry_wand_enable"),
            id("create:symmetry_wand_simulate"), id("create:placement_pattern"), id("create:shaper_brush"),
            id("create:shaper_brush_params"), id("create:shaper_placement_options"), id("create:shaper_tool"),
            id("create:shaper_swap"), id("create:belt_first_shaft"), id("create:inferred_from_recipe"));

    private HeldContents() {}

    private static ResourceLocation id(String id) {
        return ResourceLocation.parse(id);
    }

    /** Whether one of {@code stack} holds anything, by what it carries and by what its item and fluid handlers show. */
    public static boolean holds(ItemStack stack) {
        // Never read past this one: what it keeps could not be read, so nothing else about the stack settles it.
        if (stack.has(ModDataComponents.KEPT_UNREAD.get())) {
            return true;
        }
        for (Map.Entry<DataComponentType<?>, Optional<?>> entry : stack.getComponentsPatch().entrySet()) {
            // An entry with no value is a component the stack has lost, which holds nothing.
            if (entry.getValue().isPresent() && !PLAIN.contains(BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(entry.getKey()))
                    && !empty(entry.getKey(), entry.getValue().get())) {
                return true;
            }
        }
        return handlersHold(stack);
    }

    /** Whether {@code value} is a container with nothing in it. A value of no kind named here is taken to be something. */
    private static boolean empty(DataComponentType<?> type, Object value) {
        return switch (value) {
            case ItemContainerContents items -> items.stream().allMatch(ItemStack::isEmpty);
            case BundleContents bundle -> bundle.isEmpty();
            case ChargedProjectiles loaded -> loaded.isEmpty();
            // A block entity's data always names its block entity: that name alone is nothing kept.
            case CustomData data when type == DataComponents.BLOCK_ENTITY_DATA -> data.copyTag().getAllKeys().stream().allMatch("id"::equals);
            case CustomData data -> data.isEmpty();
            case CompoundTag tag -> tag.isEmpty();
            case DustData dust -> dust.amounts().isEmpty();
            case IItemHandler items -> none(items);
            case FluidStack fluid -> fluid.isEmpty();
            case ItemStack inner -> inner.isEmpty();
            case Collection<?> list -> list.stream().allMatch(each -> empty(type, each));
            default -> false;
        };
    }

    private static boolean none(IItemHandler items) {
        for (int slot = 0; slot < items.getSlots(); slot++) {
            if (!items.getStackInSlot(slot).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    /** What the item's own handlers show, for contents kept some other way. Asked of a copy of one, as a handler may write to its stack. */
    private static boolean handlersHold(ItemStack stack) {
        ItemStack one = stack.copyWithCount(1);
        IItemHandler items = one.getCapability(Capabilities.ItemHandler.ITEM);
        if (items != null && !none(items)) {
            return true;
        }
        IFluidHandlerItem fluids = one.getCapability(Capabilities.FluidHandler.ITEM);
        for (int tank = 0; fluids != null && tank < fluids.getTanks(); tank++) {
            if (!fluids.getFluidInTank(tank).isEmpty()) {
                return true;
            }
        }
        return false;
    }
}
