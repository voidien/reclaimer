package com.voidreclaimer.compat.create;

import com.simibubi.create.api.behaviour.display.DisplaySource;
import com.simibubi.create.api.behaviour.display.DisplayTarget;
import com.simibubi.create.api.registry.CreateRegistries;
import com.simibubi.create.api.registry.SimpleRegistry;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.registry.ModBlockEntities;
import com.voidreclaimer.registry.ModBlocks;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * What makes our blocks visible to Create's own logistics: the Holo Projector as a Display Link target, and the Device readout as a Display
 * Link source for the blocks of {@link ModBlocks#DISPLAY_READABLE}, the Sky readout as the Sky Sensor's, and the Machine readout (the Helm's
 * state, a machine's progress) as the source of the blocks of {@link ModBlocks#DISPLAY_MACHINES}.
 */
public final class HoloDisplaySetup {
    public static final DeferredRegister<DisplayTarget> TARGETS = DeferredRegister.create(CreateRegistries.DISPLAY_TARGET, VoidReclaimer.MOD_ID);

    public static final DeferredHolder<DisplayTarget, HoloDisplayTarget> HOLO_PROJECTOR = TARGETS.register("holo_projector", HoloDisplayTarget::new);

    public static final DeferredRegister<DisplaySource> SOURCES = DeferredRegister.create(CreateRegistries.DISPLAY_SOURCE, VoidReclaimer.MOD_ID);

    public static final DeferredHolder<DisplaySource, DeviceDisplaySource> DEVICE = SOURCES.register("device", DeviceDisplaySource::new);

    public static final DeferredHolder<DisplaySource, SkyDisplaySource> SKY = SOURCES.register("sky", SkyDisplaySource::new);

    public static final DeferredHolder<DisplaySource, MachineDisplaySource> MACHINE = SOURCES.register("machine", MachineDisplaySource::new);

    private HoloDisplaySetup() {}

    public static void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            DisplayTarget.BY_BLOCK_ENTITY.register(ModBlockEntities.HOLO_PROJECTOR.get(), HOLO_PROJECTOR.get());
            DisplaySource.BY_BLOCK.addProvider(SimpleRegistry.Provider.forBlockTag(ModBlocks.DISPLAY_READABLE, DEVICE.get()));
            DisplaySource.BY_BLOCK.add(ModBlocks.SKY_SENSOR.get(), SKY.get());
            DisplaySource.BY_BLOCK.addProvider(SimpleRegistry.Provider.forBlockTag(ModBlocks.DISPLAY_MACHINES, MACHINE.get()));
        });
    }
}
