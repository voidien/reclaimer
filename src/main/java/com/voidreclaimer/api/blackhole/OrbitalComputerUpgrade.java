package com.voidreclaimer.api.blackhole;

import com.voidreclaimer.api.body.BodyParts;
import com.voidreclaimer.api.body.ModuleKind;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * The Orbital Computer: an upgrade the Replicator puts on a Gravimeter and saves on it, the data component {@code void_reclaimer:orbital_computer}
 * (a unit mark, kept by a save and sent to the client). A body has the Orbital Computer while any module it has working carries the mark,
 * whatever the module is, so a pack can put it on another module with a Replicator recipe whose result names the component:
 * {@code "components": {"void_reclaimer:orbital_computer": {}}}. Both sides.
 */
public final class OrbitalComputerUpgrade {
    /** The data component's id. */
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "orbital_computer");
    /** The data component's key in {@link Registries#DATA_COMPONENT_TYPE}. */
    public static final ResourceKey<DataComponentType<?>> KEY = ResourceKey.create(Registries.DATA_COMPONENT_TYPE, ID);

    private OrbitalComputerUpgrade() {}

    /** Whether {@code stack} carries the Orbital Computer. */
    public static boolean carries(ItemStack stack) {
        DataComponentType<?> type = BuiltInRegistries.DATA_COMPONENT_TYPE.get(KEY);
        return type != null && stack.has(type);
    }

    /** Whether a module of any kind that carries the Orbital Computer works in {@code body} ({@link BodyParts#hasInstalled}). */
    public static boolean fitted(BodyParts body) {
        for (ModuleKind kind : ModuleKind.values()) {
            if (body.hasInstalled(kind, OrbitalComputerUpgrade::carries)) {
                return true;
            }
        }
        return false;
    }
}
