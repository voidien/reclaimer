package com.voidreclaimer.client.debug;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.hud.ProgramPanelsLayer;
import com.voidreclaimer.client.render.ar.ArClientScenes;
import com.voidreclaimer.client.render.ar.ArPicker;
import com.voidreclaimer.marks.ar.ArLimits;
import com.voidreclaimer.marks.display.DisplayReadout;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

/**
 * {@code /vrclient ar} and {@code /vrclient ar pick} ({@code ar-debug}; docs/design/ui.md, "Display scene API"): what this client holds of
 * its computers' {@code world} display ({@link ArClientScenes}: a computer's layers, objects and triangles against the limits, its last
 * change, and each layer) and of the {@code hud} display ({@link ProgramPanelsLayer}); and the nearest world object on the look, whether
 * the picker ({@link ArPicker}) takes it and why not, and what the picker looks at and last sent. The limits are this game's config (the
 * server's in singleplayer). In chat and the log ({@code [ar]}). Read only.
 */
public final class ArCheck {
    private ArCheck() {}

    public static LiteralArgumentBuilder<CommandSourceStack> command() {
        return Commands.literal("ar").executes(c -> say(c, held()))
                .then(Commands.literal("pick").executes(c -> say(c, pick())));
    }

    /**
     * The text of a play-test bundle's {@link com.voidreclaimer.debug.PlaytestBundle#AR_READOUT}: the lines of {@code /vrclient ar}, then
     * those of {@code /vrclient ar pick}, one a line. Read on the game thread. With no display held, the readout's own "nothing held"
     * lines; outside a world, or when the readout cannot be read (the config gone), one line saying so.
     */
    public static String bundleText() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            return "not in a world: no display readout\n";
        }
        try {
            List<String> lines = new ArrayList<>(held());
            lines.addAll(pick());
            return String.join("\n", lines) + "\n";
        } catch (RuntimeException e) {
            return "could not read the display readout: " + e + "\n";
        }
    }

    private static List<String> held() {
        Minecraft mc = Minecraft.getInstance();
        long now = mc.level == null ? 0 : mc.level.getGameTime();
        List<String> out = new ArrayList<>(DisplayReadout.world(ArClientScenes.mirror().computers(), ArClientScenes.changed(), now,
                ArLimits.current(), true));
        out.addAll(DisplayReadout.hud(ProgramPanelsLayer.panels(), Config.CC_HUD_LINES.get(), Config.CC_HUD_GAUGES.get()));
        return out;
    }

    private static List<String> pick() {
        ArPicker.Pick looked = ArPicker.looked();
        ArPicker.Pick sent = ArPicker.sent();
        return DisplayReadout.pick(ArPicker.probe(), Config.CC_AR_DISTANCE.get(),
                looked == null ? null : DisplayReadout.name(looked.computer(), looked.layer(), looked.id()),
                sent == null ? null : DisplayReadout.name(sent.computer(), sent.layer(), sent.id()));
    }

    private static int say(CommandContext<CommandSourceStack> context, List<String> lines) {
        for (String line : lines) {
            context.getSource().sendSuccess(() -> Component.literal(line), false);
            VoidReclaimer.LOGGER.info("[ar] {}", line);
        }
        return 1;
    }
}
