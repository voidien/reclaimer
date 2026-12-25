package com.voidreclaimer.datagen;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.part.ModuleItem;
import com.voidreclaimer.body.part.SectionItem;
import com.voidreclaimer.registry.ModItems;
import net.minecraft.data.PackOutput;
import net.neoforged.neoforge.client.model.generators.ItemModelProvider;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

public final class ModItemModelProvider extends ItemModelProvider {
    public ModItemModelProvider(PackOutput output, ExistingFileHelper helper) {
        super(output, VoidReclaimer.MOD_ID, helper);
    }

    @Override
    protected void registerModels() {
        basicItem(ModItems.DUST_SENSOR.get());
        basicItem(ModItems.CORTEX.get());
        basicItem(ModItems.HUD_LINK.get());
        basicItem(ModItems.HUD_LINK_MK2.get());
        basicItem(ModItems.DATA_CORE.get());
        basicItem(ModItems.DATA_SHARD.get());
        basicItem(ModItems.RELIC_SCRAP.get());
        basicItem(ModItems.SENSOR_CARD.get());
        handheldItem(ModItems.PLATE_CARVER.get());
        handheldItem(ModItems.DOME_BUILDER.get());
        handheldItem(ModItems.STENCIL.get());
        basicItem(ModItems.FEED_CARD.get());
        // A placeholder: the swarm satellite's picture until the relay has its own.
        withExistingParent(ModItems.CARGO_RELAY.getId().getPath(), "item/generated").texture("layer0", modLoc("item/dyson_swarm_satellite_payload"));
        basicItem(ModItems.PROBE_CASING.get());
        basicItem(ModItems.SURVEY_PROBE.get());
        basicItem(ModItems.LAUNCHER_COIL.get());
        basicItem(ModItems.SCHEMATIC.get());
        basicItem(ModItems.SALVAGE_TOOL.get());
        basicItem(ModItems.NANITE_SWARM.get());
        basicItem(ModItems.BODY_BLUEPRINT.get());
        for (var shell : java.util.List.of(ModItems.DRONE_SHELL, ModItems.DIVER_SHELL, ModItems.MECH_SHELL, ModItems.COLOSSUS_SHELL)) {
            withExistingParent(shell.getId().getPath(), "item/generated").texture("layer0", modLoc("item/body_blueprint"));
        }
        basicItem(ModItems.PORTAL_IGNITER.get());
        basicItem(ModItems.PLANETARY_GRID.get());
        basicItem(ModItems.HELPER_DRONE.get());
        basicItem(ModItems.FILTER_CARTRIDGE.get());
        basicItem(ModItems.ION_SHIELD_UPGRADE.get());
        basicItem(ModItems.SHIELD_CELL.get());
        for (var material : com.voidreclaimer.registry.ModMaterials.ALL) {
            basicItem(material.item().get());
        }
        for (var incomplete : com.voidreclaimer.registry.ModMaterials.INCOMPLETE) {
            basicItem(incomplete.item().get());
        }
        for (var fluid : com.voidreclaimer.registry.ModFluids.ALL) {
            basicItem(fluid.bucket().get());
        }
        // NeoForge's own bucket model: vanilla's bucket, the fluid's texture in it, tinted in the kind's colour (placeholder art).
        getBuilder("dust_bucket").parent(new net.neoforged.neoforge.client.model.generators.ModelFile.UncheckedModelFile("neoforge:item/bucket"))
                .customLoader(net.neoforged.neoforge.client.model.generators.loaders.DynamicFluidContainerModelBuilder::begin)
                .fluid(com.voidreclaimer.dust.DustFluid.SOURCE.get()).end();
        for (var item : ModItems.ITEMS.getEntries()) {
            if (item.get() instanceof SectionItem || item.get() instanceof ModuleItem && item != ModItems.DUST_SENSOR
                    && item != ModItems.SALVAGE_TOOL && item != ModItems.NANITE_SWARM) {
                basicItem(item.get());
            }
        }
    }
}
