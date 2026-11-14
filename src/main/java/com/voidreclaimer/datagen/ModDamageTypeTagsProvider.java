package com.voidreclaimer.datagen;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.registry.ModDamageTypes;
import com.voidreclaimer.registry.ModTags;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import javax.annotation.Nullable;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.TagsProvider;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

public final class ModDamageTypeTagsProvider extends TagsProvider<DamageType> {
    public ModDamageTypeTagsProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> registries, @Nullable ExistingFileHelper helper) {
        super(output, Registries.DAMAGE_TYPE, registries, VoidReclaimer.MOD_ID, helper);
    }

    @Override
    protected void addTags(HolderLookup.Provider provider) {
        // The owner's answer of 2026-11-12 (i028): a body is lost only to the Danger list and to deliberate acts, so no melee, no drowning, no suffocation.
        tag(ModTags.HARMLESS_TO_BODIES).add(DamageTypes.DROWN, DamageTypes.IN_WALL, DamageTypes.MOB_ATTACK, DamageTypes.MOB_ATTACK_NO_AGGRO, DamageTypes.PLAYER_ATTACK);
        // A black hole's edge: gone for good, and nothing stands in its way (the design doc's "Danger": whatever crosses the edge is gone).
        tag(ModTags.LEAVES_NO_WRECK).add(ModDamageTypes.BLACK_HOLE);
        for (TagKey<DamageType> bypass : List.of(DamageTypeTags.BYPASSES_ARMOR, DamageTypeTags.BYPASSES_SHIELD, DamageTypeTags.BYPASSES_INVULNERABILITY,
                DamageTypeTags.BYPASSES_COOLDOWN, DamageTypeTags.BYPASSES_EFFECTS, DamageTypeTags.BYPASSES_RESISTANCE, DamageTypeTags.BYPASSES_ENCHANTMENTS,
                DamageTypeTags.NO_KNOCKBACK, DamageTypeTags.NO_IMPACT)) {
            tag(bypass).add(ModDamageTypes.BLACK_HOLE);
        }
    }
}
