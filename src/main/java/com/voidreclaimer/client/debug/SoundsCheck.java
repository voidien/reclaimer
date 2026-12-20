package com.voidreclaimer.client.debug;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.registry.ModSounds;
import java.io.Reader;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.sounds.SoundEvent;

/**
 * {@code /vrclient sounds}: each of our sound events ({@link ModSounds}) with where it stands ({@link SoundStandIns}): its own audio, a
 * vanilla stand-in or silent, what it plays and its subtitle key, from the {@code sounds.json} every loaded pack gives, after a line counting
 * them. {@code /vrclient sounds play <event>} plays one, as the interface does, to hear a stand-in. In chat and the log ({@code [sounds]}).
 * Reads no save and sends nothing.
 */
public final class SoundsCheck {
    private SoundsCheck() {}

    public static LiteralArgumentBuilder<CommandSourceStack> command() {
        return Commands.literal("sounds")
                .executes(c -> {
                    for (String line : report()) {
                        c.getSource().sendSuccess(() -> Component.literal(line), false);
                        VoidReclaimer.LOGGER.info("[sounds] {}", line);
                    }
                    return 1;
                })
                .then(Commands.literal("play").then(Commands.argument("event", StringArgumentType.word())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(events().stream().map(ResourceLocation::getPath), b))
                        .executes(c -> {
                            String name = StringArgumentType.getString(c, "event");
                            SoundEvent event = BuiltInRegistries.SOUND_EVENT.get(VoidReclaimer.id(name));
                            if (event == null) {
                                c.getSource().sendFailure(Component.literal("No sound event void_reclaimer:" + name));
                                return 0;
                            }
                            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(event, 1.0f, 1.0f));
                            c.getSource().sendSuccess(() -> Component.literal("Playing void_reclaimer:" + name), false);
                            return 1;
                        })));
    }

    private static List<ResourceLocation> events() {
        return ModSounds.SOUND_EVENTS.getEntries().stream().map(h -> h.getId()).toList();
    }

    private static List<String> report() {
        List<JsonObject> stack = new ArrayList<>();
        for (Resource resource : Minecraft.getInstance().getResourceManager().getResourceStack(VoidReclaimer.id("sounds.json"))) {
            try (Reader reader = resource.openAsReader()) {
                stack.add(JsonParser.parseReader(reader).getAsJsonObject());
            } catch (Exception e) {
                VoidReclaimer.LOGGER.warn("[sounds] can't read sounds.json from {}", resource.sourcePackId(), e);
            }
        }
        List<SoundStandIns.Row> rows = SoundStandIns.rows(SoundStandIns.merged(stack), events());
        return SoundStandIns.lines(rows);
    }
}
