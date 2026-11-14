package com.voidreclaimer.registry;

import com.voidreclaimer.VoidReclaimer;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageScaling;
import net.minecraft.world.damagesource.DamageType;

/**
 * Our damage types. They are a datapack registry, written by datagen ({@code ModDatapackProvider}), so a pack can change one; what each
 * one does is in its tags ({@code ModDamageTypeTagsProvider}).
 */
public final class ModDamageTypes {
    /**
     * Crossing a black hole's edge: nothing stops it (armour, effects, enchantments, a totem or invulnerability), and it leaves no
     * wreck ({@link ModTags#LEAVES_NO_WRECK}). Its death message is {@code death.attack.void_reclaimer.black_hole}.
     */
    public static final ResourceKey<DamageType> BLACK_HOLE = ResourceKey.create(Registries.DAMAGE_TYPE, VoidReclaimer.id("black_hole"));

    private ModDamageTypes() {}

    /** The built-in {@link #BLACK_HOLE}: no scaling with difficulty, no exhaustion (there is no hunger in space). */
    public static DamageType blackHole() {
        return new DamageType(VoidReclaimer.MOD_ID + ".black_hole", DamageScaling.NEVER, 0.0f);
    }
}
