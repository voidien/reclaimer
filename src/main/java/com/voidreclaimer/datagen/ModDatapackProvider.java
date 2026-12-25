package com.voidreclaimer.datagen;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.body.BuiltinBodies;
import com.voidreclaimer.body.Cosmetics;
import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.replicator.ReplicatorCategories;
import com.voidreclaimer.replicator.Milestones;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistrySetBuilder;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceKey;
import net.neoforged.neoforge.common.data.DatapackBuiltinEntriesProvider;

/** Writes the built-in entries of the mod's datapack registries. */
public final class ModDatapackProvider extends DatapackBuiltinEntriesProvider {
    static final RegistrySetBuilder BUILDER = new RegistrySetBuilder()
            .add(VoidReclaimerRegistries.DUST_KIND, context -> DustKinds.BUILTIN.forEach((id, kind) ->
                    context.register(ResourceKey.create(VoidReclaimerRegistries.DUST_KIND, id), kind)))
            .add(VoidReclaimerRegistries.COMPONENT_KIND, context -> com.voidreclaimer.component.ComponentKinds.BUILTIN.forEach((id, kind) ->
                    context.register(ResourceKey.create(VoidReclaimerRegistries.COMPONENT_KIND, id), kind)))
            .add(VoidReclaimerRegistries.MILESTONE, context -> Milestones.BUILTIN.forEach(context::register))
            .add(VoidReclaimerRegistries.REPLICATOR_CATEGORY, context -> ReplicatorCategories.BUILTIN.forEach(context::register))
            .add(VoidReclaimerRegistries.CASING, context -> Cosmetics.BUILTIN_CASINGS.forEach(context::register))
            .add(VoidReclaimerRegistries.MARKING, context -> com.voidreclaimer.hull.Marking.BUILT_IN.values().forEach(marking ->
                    context.register(ResourceKey.create(VoidReclaimerRegistries.MARKING, marking.id()), marking.design())))
            .add(VoidReclaimerRegistries.TRAIL, context -> Cosmetics.BUILTIN_TRAILS.forEach(context::register))
            .add(VoidReclaimerRegistries.SIZE_CLASS, context -> BuiltinBodies.SIZE_CLASSES.forEach(context::register))
            .add(VoidReclaimerRegistries.CHASSIS, context -> BuiltinBodies.CHASSIS.forEach((key, chassis) ->
                    context.register(key, key.equals(BuiltinBodies.MECH) ? chassis.withBasicBody(mechBasicBody())
                            : key.equals(BuiltinBodies.DIVER) ? chassis.withBasicBody(diverBasicBody()) : chassis)))
            .add(VoidReclaimerRegistries.HINT, context -> com.voidreclaimer.hint.BuiltinHints.ALL.forEach(context::register))
            .add(VoidReclaimerRegistries.CODEX, context -> com.voidreclaimer.codex.BuiltinCodex.ALL.forEach(context::register))
            .add(VoidReclaimerRegistries.CODEX_CATEGORY, context -> com.voidreclaimer.codex.BuiltinCodex.CATEGORIES.forEach(context::register))
            .add(VoidReclaimerRegistries.ASTEROID_VEIN, context -> com.voidreclaimer.asteroid.BuiltinVeins.ALL.forEach(context::register))
            .add(VoidReclaimerRegistries.BLACK_HOLE_KIND, context -> com.voidreclaimer.blackhole.BuiltinBlackHoles.ALL.forEach(context::register))
            .add(VoidReclaimerRegistries.RELIC, context -> com.voidreclaimer.relic.BuiltinRelics.all().forEach(context::register))
            .add(VoidReclaimerRegistries.RELIC_SIGNAL, context -> com.voidreclaimer.api.relic.RelicSignal.BUILTIN.forEach((id, signal) ->
                    context.register(ResourceKey.create(VoidReclaimerRegistries.RELIC_SIGNAL, id), signal)))
            .add(VoidReclaimerRegistries.ARTIFACT_TRAIT, context -> com.voidreclaimer.relic.BuiltinTraits.ALL.forEach(context::register))
            .add(VoidReclaimerRegistries.HOUSE_DESIGN, context -> com.voidreclaimer.monolith.BuiltinHouses.ALL.forEach(context::register))
            .add(VoidReclaimerRegistries.MONOLITH_SHAPE, context -> {
                context.register(com.voidreclaimer.monolith.Monoliths.SHAPE, com.voidreclaimer.monolith.Monoliths.BUILT_IN);
                context.register(com.voidreclaimer.shield.Pylons.SHAPE, com.voidreclaimer.shield.Pylons.BUILT_IN);
            })
            .add(VoidReclaimerRegistries.TERRAFORM_PROFILE, context -> context.register(
                    com.voidreclaimer.terraform.TerraformProfiles.RESTORED, com.voidreclaimer.terraform.TerraformProfiles.restored()))
            .add(net.minecraft.core.registries.Registries.DAMAGE_TYPE, context -> context.register(
                    com.voidreclaimer.registry.ModDamageTypes.BLACK_HOLE, com.voidreclaimer.registry.ModDamageTypes.blackHole()));

    public ModDatapackProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
        super(output, registries, BUILDER, Set.of(VoidReclaimer.MOD_ID));
    }

    /**
     * The Mech's basic body, declared in its data so a pack can change it and a pack's own chassis can do the same (the owner's
     * answer of 2026-11-11): its basic sections, the rotor arm jetpack on its back, and a Mk II core, since Mech parts are tier 2
     * and a Mk I core could not take its own limbs back. Built here and not in {@link BuiltinBodies}, which unit tests load
     * without the game's registries.
     */
    private static com.voidreclaimer.api.body.Chassis.BasicBody mechBasicBody() {
        java.util.Map<String, net.minecraft.world.item.ItemStack> sections = com.voidreclaimer.body.BasicSections.of(BuiltinBodies.MECH);
        sections.put("back", new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModItems.ROTOR_ARM.get()));
        return new com.voidreclaimer.api.body.Chassis.BasicBody(sections,
                java.util.Optional.of(new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModItems.CORE_MK2.get())));
    }

    /** The Diver's, declared in its data as the Mech's is: its basic sections and a Mk I core, which its tier 1 pieces need no more than. */
    private static com.voidreclaimer.api.body.Chassis.BasicBody diverBasicBody() {
        return new com.voidreclaimer.api.body.Chassis.BasicBody(com.voidreclaimer.body.BasicSections.of(BuiltinBodies.DIVER),
                java.util.Optional.of(new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModItems.CORE_MK1.get())));
    }
}
