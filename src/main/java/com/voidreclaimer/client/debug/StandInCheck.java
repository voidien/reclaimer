package com.voidreclaimer.client.debug;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.BodyView;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.client.render.body.BodyPartsLayer;
import com.voidreclaimer.client.render.body.ModuleStandIn;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * {@code /vrclient standins}: the modules fitted on your body that draw the plain stand-in box because the art has no model for them yet
 * ({@link ModuleStandIn}; {@code geo/module/NAME.geo.json}), each with its mount and the box's colour, so a check of the art to come starts
 * from the game rather than the list (the owner's Later {@code n1201c-standin-debug}). In chat and in the log ({@code [standins]}). Read
 * only: it draws and changes nothing.
 */
public final class StandInCheck {
    /** One fitted module: its mount as the Body tab names it, its item, whether the art has its model and the stand-in's colour. */
    public record Part(String mount, ResourceLocation item, boolean hasModel, int colour) {}

    private StandInCheck() {}

    public static LiteralArgumentBuilder<CommandSourceStack> command() {
        return Commands.literal("standins").executes(c -> {
            Minecraft mc = Minecraft.getInstance();
            List<String> lines = mc.player == null ? List.of("Stand-ins: no player.") : lines(parts(Bodies.view(mc.player)));
            for (String line : lines) {
                c.getSource().sendSuccess(() -> Component.literal(line), false);
                VoidReclaimer.LOGGER.info("[standins] {}", line);
            }
            return 1;
        });
    }

    private static List<Part> parts(BodyView view) {
        List<Part> parts = new ArrayList<>();
        for (BodyData.Mount mount : view.mounts()) {
            ItemStack module = view.data().module(mount);
            if (module.isEmpty()) {
                continue;
            }
            ResourceLocation item = BuiltInRegistries.ITEM.getKey(module.getItem());
            boolean hasModel = !BodyPartsLayer.drawsStandIn(module);
            parts.add(new Part(mount(mount), item, hasModel, hasModel ? 0 : ModuleStandIn.INSTANCE.colour(item)));
        }
        return parts;
    }

    /** A mount's name: its section's socket, its kind and its place among that kind's mounts there, "core/sensor 1". */
    static String mount(BodyData.Mount mount) {
        return mount.socket() + "/" + mount.kind().getSerializedName() + " " + (mount.index() + 1);
    }

    /**
     * The readout: a head line counting the fitted modules and those with no model, then one line for each of those, "  core/sensor 1:
     * void_reclaimer:gravimeter, box #8C8C8C".
     */
    static List<String> lines(List<Part> parts) {
        if (parts.isEmpty()) {
            return List.of("Stand-ins: no modules fitted.");
        }
        List<Part> standIns = parts.stream().filter(part -> !part.hasModel()).toList();
        List<String> lines = new ArrayList<>();
        if (standIns.isEmpty()) {
            lines.add("Stand-ins: none: every fitted module has its model (" + parts.size() + ").");
            return lines;
        }
        lines.add("Stand-ins: " + standIns.size() + " of " + parts.size() + " fitted modules have no model (geo/module/NAME.geo.json) and draw a box:");
        for (Part part : standIns) {
            lines.add("  " + part.mount() + ": " + part.item() + ", box #" + String.format(Locale.ROOT, "%06X", part.colour() & 0xFFFFFF));
        }
        return lines;
    }
}
