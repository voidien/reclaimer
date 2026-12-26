package com.voidreclaimer.datagen;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.registry.ModTags;
import java.util.concurrent.CompletableFuture;
import javax.annotation.Nullable;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.ItemTagsProvider;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

public final class ModItemTagsProvider extends ItemTagsProvider {
    public ModItemTagsProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> registries,
                               CompletableFuture<TagLookup<Block>> blockTags, @Nullable ExistingFileHelper helper) {
        super(output, registries, blockTags, VoidReclaimer.MOD_ID, helper);
    }

    @Override
    protected void addTags(HolderLookup.Provider provider) {
        // What counts as a component (the owner's answers of 2026-11-05): our own item, and what stands in for it. An iron, copper, brass or gold
        // plate or sheet is a plate, and so are TFMG's steel, aluminium, cast iron, lead and nickel ones (the owner, 2026-12-07, IDEA-006: a
        // second route, never required); a motor and a circuit board come from Create Crafts & Additions and TFMG.
        tag(com.voidreclaimer.component.ComponentKinds.tag(com.voidreclaimer.component.ComponentKinds.PLATE))
                .add(com.voidreclaimer.registry.ModMaterials.PLATE.get());
        for (String metal : new String[] {"iron", "copper", "brass", "gold", "steel", "aluminum", "cast_iron", "lead", "nickel"}) {
            tag(com.voidreclaimer.component.ComponentKinds.tag(com.voidreclaimer.component.ComponentKinds.PLATE))
                    .addOptionalTag(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("c", "plates/" + metal));
        }
        tag(com.voidreclaimer.component.ComponentKinds.tag(com.voidreclaimer.component.ComponentKinds.MOTOR))
                .add(com.voidreclaimer.registry.ModMaterials.MOTOR.get()).addOptional(net.minecraft.resources.ResourceLocation.parse("createaddition:electric_motor"));
        tag(com.voidreclaimer.component.ComponentKinds.tag(com.voidreclaimer.component.ComponentKinds.CIRCUIT))
                .add(com.voidreclaimer.registry.ModMaterials.CIRCUIT.get()).addOptional(net.minecraft.resources.ResourceLocation.parse("tfmg:circuit_board"));
        // A power cell: our own, and the capacitors of Crafts & Additions and TFMG, which hold a charge. Nothing stands in for a superconductor.
        tag(com.voidreclaimer.component.ComponentKinds.tag(com.voidreclaimer.component.ComponentKinds.POWER_CELL))
                .add(com.voidreclaimer.registry.ModMaterials.POWER_CELL.get()).addOptional(net.minecraft.resources.ResourceLocation.parse("createaddition:capacitor"))
                .addOptional(net.minecraft.resources.ResourceLocation.parse("tfmg:capacitor_item"));
        tag(com.voidreclaimer.component.ComponentKinds.tag(com.voidreclaimer.component.ComponentKinds.SUPERCONDUCTOR))
                .add(com.voidreclaimer.registry.ModMaterials.SUPERCONDUCTOR.get());
        // NeoForge's shared tags (the owner's standing rule and names of 2026-12-07, rows n1207a-common-tags and n1207b-*): each
        // material under its own name, so other mods' recipes take it and nothing becomes interchangeable by accident.
        for (var entry : SHARED.entrySet()) {
            tag(net.minecraft.tags.ItemTags.create(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("c", entry.getKey()))).add(entry.getValue().get());
        }
        for (var fluid : com.voidreclaimer.registry.ModFluids.ALL) {
            if (fluid.bucket() != null) {
                tag(net.minecraft.tags.ItemTags.create(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("c",
                        "buckets/" + ModFluidTagsProvider.sharedName(fluid)))).add(fluid.bucket().get());
            }
        }
        tag(ModTags.AIR_FILTERS).add(ModItems.FILTER_CARTRIDGE.get());
        tag(ModTags.SHELL_TOOLS).add(ModItems.REPAIR_ARM.get(), net.minecraft.world.item.Items.NAME_TAG);
        tag(ModTags.SNEAK_USE_ITEMS).add(ModItems.HELPER_DRONE.get(), ModItems.PLATE_CARVER.get(), ModItems.STENCIL.get());
        // The first of these in the inventory brings the "nothing falls here" hint: the machines a new player throws items at.
        var fed = tag(ModTags.FED_MACHINES).add(com.voidreclaimer.registry.ModBlocks.SPINNER.get().asItem());
        for (String machine : java.util.List.of("crushing_wheel", "millstone", "basin", "mechanical_press", "mechanical_mixer", "depot", "deployer", "spout",
                "encased_fan")) {
            fed.addOptional(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("create", machine));
        }
        // The first of these in the inventory brings the "an empty machine holds the belt" hint: Create's two that wait for what they lack.
        tag(ModTags.BELT_HOLDERS).addOptional(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("create", "deployer"))
                .addOptional(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("create", "spout"));
        // What a Spout of Liquid Silicon casts a Quartz Wafer in, on a Depot (machine/SpoutCasting).
        // Empty by default: a pack or an addon adds the items that must tick every tick as loose items in zero-G (space/ItemSleep).
        tag(ModTags.STAYS_AWAKE);
        tag(ModTags.WAFER_MOULDS).add(com.voidreclaimer.registry.ModMaterials.WAFER_MOULD.get());
        tag(ModTags.ION_SHIELD_UPGRADES).add(ModItems.ION_SHIELD_UPGRADE.get());
        tag(ModTags.STORM_SCANNER_MODULES).add(ModItems.STORM_SCANNER.get());
        tag(ModTags.WRECK_FINDER_MODULES).add(ModItems.WRECK_FINDER.get());
        tag(ModTags.TRIM_MODULES).add(ModItems.BRASS_TRIM.get(), ModItems.COGWHEEL_CROWN.get());
        tag(ModTags.ORE_PROSPECTOR_MODULES).add(ModItems.ORE_PROSPECTOR.get(), ModItems.MINDS_EYE.get());
        tag(ModTags.RELIC_SCANNER_MODULES).add(ModItems.RELIC_SCANNER.get());
        tag(ModTags.GRAVIMETER_MODULES).add(ModItems.GRAVIMETER.get());
        tag(ModTags.HUD_LINKS).add(ModItems.HUD_LINK.get(), ModItems.HUD_LINK_MK2.get());
        tag(ModTags.AR_LINKS).add(ModItems.HUD_LINK_MK2.get());
        tag(ModTags.SWARM_UPLINK_MODULES).add(ModItems.SWARM_UPLINK.get());
        ModItems.ITEMS.getEntries().stream().map(holder -> holder.get()).filter(ModItemTagsProvider::canBeAnArtifact).forEach(item -> tag(ModTags.ARTIFACT_BASES).add(item));
        tag(ModTags.MINDS_EYE_MODULES).add(ModItems.MINDS_EYE.get());
        tag(ModTags.SEED_VAULT_MODULES).add(ModItems.SEED_VAULT.get());
        tag(ModTags.ARCHIVE_ITEMS).add(ModItems.DATA_CORE.get(), ModItems.DATA_SHARD.get());
        tag(ModTags.PROBE_PAYLOADS).add(ModItems.DRONE_SHELL.get(), ModItems.DIVER_SHELL.get(), ModItems.MECH_SHELL.get(), ModItems.COLOSSUS_SHELL.get(), ModItems.RELAY.get(),
                ModItems.SURVEY_PROBE.get());
        tag(ModTags.PROBE_CASINGS).add(ModItems.PROBE_CASING.get());
        tag(ModTags.USED_UP_ON_LANDING).add(ModItems.SURVEY_PROBE.get());
        tag(ModTags.BLACK_HOLE_SURVEYS).add(ModItems.SURVEY_PROBE.get());
        tag(ModTags.LAUNCHER_COILS).add(ModItems.LAUNCHER_COIL.get());
        tag(ModTags.DATA_SHARDS).add(ModItems.DATA_SHARD.get());
        tag(ModTags.SHIELD_CELLS).add(ModItems.SHIELD_CELL.get());
        // TFMG's Coal Coke burns too, as long as a piece of Carbon Flakes (the owner, 2026-12-07, IDEA-006: a second route).
        tag(ModTags.HEATER_FUEL).add(com.voidreclaimer.registry.ModMaterials.CARBON_FLAKES.get())
                .addOptional(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("tfmg", "coal_coke"));
        // Empty: written so the tag is there for a pack to add to. The progression may fill it later.
        tag(ModTags.NOT_FABRICATED);
        // What would pay: a Micro Alloy Sheet (2 dust) presses into a steam vent the Replicator prices at 80 (RecyclerLoopGameTests). And the two
        // small propellers, the owner's answer of 2026-12-25 (n1226r-recycler-propellers). The rest is a pack's to add.
        tag(ModTags.NEVER_RECYCLED).addOptional(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("aeronautics", "steam_vent"))
                .addOptional(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("aeronautics", "wooden_propeller"))
                .addOptional(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("aeronautics", "andesite_propeller"));
        tag(ModTags.SLURRY_FEED).add(net.minecraft.world.item.Items.WHEAT, net.minecraft.world.item.Items.CARROT, net.minecraft.world.item.Items.POTATO,
                net.minecraft.world.item.Items.BEETROOT, net.minecraft.world.item.Items.BREAD, net.minecraft.world.item.Items.APPLE);
        tag(ModTags.SIGNAL_MAPPER_MODULES).add(ModItems.SIGNAL_MAPPER.get());
        tag(ModTags.RANGE_MODULES).add(ModItems.RANGE_MODULE.get());
        tag(ModTags.DUST_SENSOR_MODULES).add(ModItems.DUST_SENSOR.get());
        tag(ModTags.UPLINK_MODULES).add(ModItems.UPLINK_MODULE.get());
        tag(ModTags.NANITE_FILL).add(ModItems.SCAFFOLD.get());
        // Never put into a machine fed by click (machine/HandFeeding): the block has its own use for them in the hand.
        tag(ModTags.KEPT_IN_HAND).add(net.minecraft.world.item.Items.SPONGE)
                .addOptionalTag(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("c", "tools/wrench"));
        // Create's belt has its own use for these in the hand: a shaft and a casing go into it, a dye colours it, the Mechanical Belt
        // item joins or shortens it. A Basin takes them all as ingredients, so the list is the belt's alone (ModTags.keptInHandAt).
        tag(ModTags.keptInHandAt(com.simibubi.create.AllBlocks.BELT.get()))
                .addOptionalTag(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("c", "dyes"))
                .addOptional(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("create", "shaft"))
                .addOptional(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("create", "belt_connector"))
                .addOptional(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("create", "andesite_casing"))
                .addOptional(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("create", "brass_casing"));
        tag(ModTags.BODY_BLUEPRINTS).add(ModItems.BODY_BLUEPRINT.get());
        tag(ModTags.SAVES_BLUEPRINTS).addOptional(net.minecraft.resources.ResourceLocation.parse("create:empty_schematic"));
        tag(ModTags.DYSON_SATELLITE_PAYLOADS).add(com.voidreclaimer.registry.ModMaterials.DYSON_SWARM_SATELLITE_PAYLOAD.get());
        tag(ModTags.DYSON_TRUSS_PAYLOADS).add(com.voidreclaimer.registry.ModMaterials.DYSON_SHELL_TRUSS_MODULE.get());
        tag(ModTags.SPIRE_CATALYSTS).add(com.voidreclaimer.registry.ModMaterials.ATMOSPHERIC_CATALYST_CORE.get());
    }

    /** Our materials in NeoForge's shared tags, by tag path under {@code c:}; MaterialsTaggedTest keeps the list in the generated data. */
    static final java.util.Map<String, java.util.function.Supplier<? extends net.minecraft.world.item.Item>> SHARED = new java.util.LinkedHashMap<>();
    static {
        SHARED.put("ingots/doped_silicon", com.voidreclaimer.registry.ModMaterials.DOPED_SILICON_INGOT);
        SHARED.put("dusts/silicon", com.voidreclaimer.registry.ModMaterials.PURE_SILICON_DUST);
        SHARED.put("dusts/carbon", com.voidreclaimer.registry.ModMaterials.FINE_CARBON_POWDER);
        SHARED.put("plates/micro_alloy", com.voidreclaimer.registry.ModMaterials.MICRO_ALLOY_SHEET);
        SHARED.put("plates/carbon_composite", com.voidreclaimer.registry.ModMaterials.CARBON_COMPOSITE_PLATE);
        SHARED.put("ingots/void_alloy", com.voidreclaimer.registry.ModMaterials.VOID_ALLOY);
        SHARED.put("gems/graphite", com.voidreclaimer.registry.ModMaterials.HIGH_PURITY_GRAPHITE);
        SHARED.put("strings/carbon", com.voidreclaimer.registry.ModMaterials.CARBON_THREAD);
    }

    /** Any section or module but a frame, which a body is built round, and cosmetics, which have nothing to change. */
    private static boolean canBeAnArtifact(net.minecraft.world.item.Item item) {
        var stack = item.getDefaultInstance();
        var module = com.voidreclaimer.body.Parts.module(stack);
        var section = com.voidreclaimer.body.Parts.section(stack);
        return module != null && module.kind() != com.voidreclaimer.api.body.ModuleKind.COSMETIC || section != null && !section.isCore();
    }
}
