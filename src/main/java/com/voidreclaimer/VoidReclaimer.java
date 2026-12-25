package com.voidreclaimer;

import com.mojang.logging.LogUtils;
import com.voidreclaimer.machine.ConfigCondition;
import com.voidreclaimer.network.ModPayloads;
import com.voidreclaimer.dust.StarterNebula;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlockEntities;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.ModFluids;
import com.voidreclaimer.registry.ModMaterials;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModChunkGenerators;
import com.voidreclaimer.registry.ModCreativeTabs;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.registry.ModRecipeSerializers;
import com.voidreclaimer.registry.ModRecipeTypes;
import com.voidreclaimer.registry.ModRegistries;
import com.voidreclaimer.registry.ModSounds;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import org.slf4j.Logger;

@Mod(VoidReclaimer.MOD_ID)
public final class VoidReclaimer {
    public static final String MOD_ID = "void_reclaimer";
    public static final Logger LOGGER = LogUtils.getLogger();

    public VoidReclaimer(IEventBus modBus, ModContainer container) {
        String version = container.getModInfo().getVersion().toString();
        String commit = buildCommit(container);
        LOGGER.info(BuildStamp.startupLine(version, commit));
        net.neoforged.fml.CrashReportCallables.registerCrashCallable(BuildStamp.CRASH_LABEL, () -> BuildStamp.crashLine(version, commit));
        container.registerConfig(ModConfig.Type.COMMON, Config.SPEC);
        ModRegistries.register(modBus);
        ModAttachments.ATTACHMENT_TYPES.register(modBus);
        ModSounds.SOUND_EVENTS.register(modBus);
        com.voidreclaimer.registry.ModParticles.PARTICLE_TYPES.register(modBus);
        ConfigCondition.CONDITIONS.register(modBus);
        com.voidreclaimer.machine.MachineSetup.FAN_TYPES.register(modBus);
        com.voidreclaimer.compat.create.HoloDisplaySetup.TARGETS.register(modBus);
        com.voidreclaimer.compat.create.HoloDisplaySetup.SOURCES.register(modBus);
        modBus.addListener(com.voidreclaimer.registry.ModDataMaps::register);
        modBus.addListener(com.voidreclaimer.machine.MachineSetup::onCommonSetup);
        modBus.addListener(com.voidreclaimer.compat.create.HoloDisplaySetup::onCommonSetup);
        modBus.addListener(com.voidreclaimer.compat.cc.CCCompat::onCommonSetup);
        modBus.addListener(com.voidreclaimer.compat.cc.CCCompat::registerCapabilities);
        modBus.addListener(com.voidreclaimer.compat.cc.CCCompat::registerUpgradeTypes);
        modBus.addListener(com.voidreclaimer.machine.MachineSetup::registerCapabilities);
        modBus.addListener(com.voidreclaimer.station.StationChunks::register);
        ModChunkGenerators.CHUNK_GENERATORS.register(modBus);
        com.voidreclaimer.registry.ModMenus.MENUS.register(modBus);
        ModBlocks.BLOCKS.register(modBus);
        ModMaterials.init();
        com.voidreclaimer.dust.DustFluid.init();
        ModFluids.FLUID_TYPES.register(modBus);
        ModFluids.FLUIDS.register(modBus);
        ModItems.ITEMS.register(modBus);
        ModBlockEntities.BLOCK_ENTITIES.register(modBus);
        com.voidreclaimer.registry.ModEntities.ENTITY_TYPES.register(modBus);
        ModDataComponents.COMPONENTS.register(modBus);
        ModRecipeTypes.RECIPE_TYPES.register(modBus);
        ModRecipeSerializers.RECIPE_SERIALIZERS.register(modBus);
        com.voidreclaimer.registry.ModTriggers.TRIGGERS.register(modBus);
        ModCreativeTabs.CREATIVE_MODE_TABS.register(modBus);
        modBus.addListener(ModPayloads::register);
        com.voidreclaimer.ship.ShipTickets.init();
        com.voidreclaimer.link.Relays.init();
        com.voidreclaimer.ship.ShipLog.init();
        com.voidreclaimer.debug.StaleSceneDecks.init();
        com.voidreclaimer.space.hold.Holds.init();
        com.voidreclaimer.blackhole.CrewAway.init();
        com.voidreclaimer.ship.motion.ShipResume.init();
        com.voidreclaimer.blockwear.Ghosts.init();
        com.voidreclaimer.body.ShipMotion.init();
        com.voidreclaimer.asteroid.TowedRocks.init();
        com.voidreclaimer.discovery.RockBodies.init();
        com.voidreclaimer.link.ShipWrites.init();
        com.voidreclaimer.station.AnchorHold.init();
        com.voidreclaimer.ship.MagClamps.init();
        com.voidreclaimer.station.BayHolds.init();
        com.voidreclaimer.station.HangarDraws.init();
        com.voidreclaimer.station.BayCopies.init();
        com.voidreclaimer.compat.hypertube.HypertubeTrips.init();
        modBus.addListener((net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent event) ->
                event.put(com.voidreclaimer.registry.ModEntities.BODY_HOST.get(), com.voidreclaimer.link.BodyHost.attributes().build()));
        StarterNebula.init();
    }

    /** The commit stamped into this mod's jar manifest, or "dev" when the mod runs from the classes folders (BuildStamp). */
    private static String buildCommit(ModContainer container) {
        try {
            return BuildStamp.commit(container.getModInfo().getOwningFile().getFile().getSecureJar().moduleDataProvider().getManifest());
        } catch (RuntimeException e) {
            return BuildStamp.DEV;
        }
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
