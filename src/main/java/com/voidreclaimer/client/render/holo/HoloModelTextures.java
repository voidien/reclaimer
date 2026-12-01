package com.voidreclaimer.client.render.holo;

import com.voidreclaimer.VoidReclaimer;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;

/**
 * Which hologram models have a texture of their own. Looking a file up walks every resource pack, and the answer only changes when
 * resources reload, so it is looked up once per model and forgotten on a reload, the way {@code BodyTextures} keeps its painted
 * textures. Client render thread only.
 */
final class HoloModelTextures implements ResourceManagerReloadListener {
    static final HoloModelTextures INSTANCE = new HoloModelTextures();

    private final Map<ResourceLocation, Boolean> known = new HashMap<>();

    HoloModelTextures() {}

    /** A model's own texture file: {@code textures/PATH.png} in the model id's namespace. */
    static ResourceLocation file(ResourceLocation id) {
        return id.withPath(path -> "textures/" + path + ".png");
    }

    /** The texture a model is drawn with: its own when that file is there, else {@code fallback}. */
    static ResourceLocation of(ResourceLocation id, ResourceLocation fallback) {
        return INSTANCE.texture(id, fallback, file -> Minecraft.getInstance().getResourceManager().getResource(file).isPresent());
    }

    /** As {@link #of}, asking {@code exists} about a model's texture file only the first time since the last reload. */
    ResourceLocation texture(ResourceLocation id, ResourceLocation fallback, Predicate<ResourceLocation> exists) {
        ResourceLocation file = file(id);
        return known.computeIfAbsent(id, unused -> exists.test(file)) ? file : fallback;
    }

    /** Forgets every answer: a reload may add or take away a pack. */
    void forget() {
        known.clear();
    }

    @Override
    public void onResourceManagerReload(ResourceManager resources) {
        forget();
    }

    @EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    static final class Mod {
        private Mod() {}

        @SubscribeEvent
        static void onReloadListeners(RegisterClientReloadListenersEvent event) {
            event.registerReloadListener(INSTANCE);
        }
    }
}
