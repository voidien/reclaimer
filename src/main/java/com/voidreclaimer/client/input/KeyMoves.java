package com.voidreclaimer.client.input;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.logging.LogUtils;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.FrameCost;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.settings.KeyModifier;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;

/**
 * Moves a saved key binding once, when one of our defaults moved after players had saved the old key: a game's {@code options.txt} keeps
 * whatever key was set, so a moved default never reaches anyone who played before (the owner's answer of 2026-11-19, n1119j-wheel-alt).
 * Each move runs at most once per game folder: the moves done are lines in {@link #FILE} under {@code config/}, and a move is marked
 * done whether or not it changed anything, so a player who later picks the old key again keeps it.
 *
 * <p>The moves ({@link #MOVES}): the Module Wheel left Left Alt for the key under Esc on 2026-11-13 (48ba51d2b), because on Left Alt its
 * screen stopped the body's Free Look on any body with tool mounts; and the Ore Prospector's ore key left K for Shift+K on 2026-12-03, when
 * the terminal took K (the UI redo, n1202k-ui-prospector-key).
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class KeyMoves {
    private static final Logger LOGGER = LogUtils.getLogger();

    /** The file under the game's {@code config/} folder that lists the moves done, one a line. */
    static final String FILE = "void_reclaimer-key-moves.txt";
    /** The Module Wheel's move off Left Alt. */
    static final String WHEEL_OFF_LEFT_ALT = "module_wheel_off_left_alt";
    /** The Ore Prospector's ore key's move off K, to Shift+K. */
    static final String PROSPECTOR_OFF_K = "prospector_ore_off_k";

    /**
     * One saved key to move once: its line in {@link #FILE}, the binding (asked for when it runs, so the class loads without the key
     * mappings), the key it left with no modifier, and the words for the log. It moves to the binding's own default, modifier and all.
     */
    record Move(String id, java.util.function.Supplier<KeyMapping> mapping, int oldKey, String what) {}

    /** Every move, in the order they were made. */
    static final List<Move> MOVES = List.of(
            new Move(WHEEL_OFF_LEFT_ALT, () -> ModKeyMappings.MODULE_WHEEL, GLFW.GLFW_KEY_LEFT_ALT,
                    "the Module Wheel from Left Alt, its key before 2026-11-13,"),
            new Move(PROSPECTOR_OFF_K, () -> ModKeyMappings.PROSPECTOR_ORE, GLFW.GLFW_KEY_K,
                    "the Ore Prospector's ore key from K, its key before 2026-12-03, when the terminal took it,"));

    private static boolean checked;

    private KeyMoves() {}

    /** The moves a file's lines name: each line trimmed, with blank lines and {@code #} comments left out. */
    static Set<String> done(List<String> lines) {
        Set<String> done = new LinkedHashSet<>();
        for (String line : lines) {
            String move = line.strip();
            if (!move.isEmpty() && !move.startsWith("#")) {
                done.add(move);
            }
        }
        return done;
    }

    /** Whether {@code move} should change the binding now: not done before, and the key is still the old one, with no modifier. */
    static boolean due(Set<String> done, String move, boolean onOldKey, boolean hasModifier) {
        return !done.contains(move) && onOldKey && !hasModifier;
    }

    /** Runs the moves once, on the first client tick, when the game's options have long been read. */
    @SubscribeEvent
    static void firstTick(ClientTickEvent.Post event) {
        long started = FrameCost.start();
        firstTickWork(event);
        FrameCost.end(FrameCost.KEY_MOVES_TICK, started);
    }

    private static void firstTickWork(ClientTickEvent.Post event) {
        if (checked) {
            return;
        }
        checked = true;
        run(Minecraft.getInstance());
    }

    private static void run(Minecraft minecraft) {
        Path file = minecraft.gameDirectory.toPath().resolve("config").resolve(FILE);
        Set<String> done;
        try {
            done = Files.exists(file) ? done(Files.readAllLines(file, StandardCharsets.UTF_8)) : Set.of();
        } catch (IOException e) {
            LOGGER.warn("Could not read {}; no saved key is moved this time", file, e);
            return;
        }
        StringBuilder newlyDone = new StringBuilder();
        boolean moved = false;
        for (Move move : MOVES) {
            if (done.contains(move.id())) {
                continue;
            }
            KeyMapping mapping = move.mapping().get();
            boolean onOldKey = mapping.getKey().equals(InputConstants.Type.KEYSYM.getOrCreate(move.oldKey()));
            if (due(done, move.id(), onOldKey, mapping.getKeyModifier() != KeyModifier.NONE)) {
                mapping.setKeyModifierAndCode(mapping.getDefaultKeyModifier(), mapping.getDefaultKey());
                minecraft.options.setKey(mapping, mapping.getDefaultKey());
                moved = true;
                LOGGER.info("Moved {} to {}", move.what(), mapping.getTranslatedKeyMessage().getString());
            }
            newlyDone.append(move.id()).append(System.lineSeparator());
        }
        if (moved) {
            KeyMapping.resetMapping();
        }
        if (newlyDone.isEmpty()) {
            return;
        }
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, newlyDone.toString(), StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            LOGGER.warn("Could not write {}; the saved key check runs again next start", file, e);
        }
    }
}
