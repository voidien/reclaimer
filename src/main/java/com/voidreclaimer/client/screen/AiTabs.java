package com.voidreclaimer.client.screen;

import java.util.function.Function;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import net.minecraft.network.chat.Component;

/**
 * The one tab bar of the AI's own screens (UI 4.1; docs/design/ui.md, "The AI's screens"): Inventory, Replicator, Body and Codex, in that
 * order and in the same place at the top of every one of them, the open tab lit. Under it each tab keeps a row of its own: the Replicator's
 * recipe categories as chips, the Body's Assembly button, the Codex's pages (Journal, Systems, Controls). E opens the Inventory and R the Replicator from anywhere in them; the key of the
 * tab already open closes.
 *
 * <p>The terminal's keys (the UI redo, rows n1202k-ui-terminal-key and n1202k-ui-prospector-key): K opens these screens on the tab they
 * were last closed on ({@link #last}, the Inventory until one closes this game) and closes them from any tab; the Body and Codex tabs have
 * keys of their own, unbound at first, each opening its tab from the game or another tab and closing it from its own ({@link #closes}).
 */
public final class AiTabs {
    public static final int INVENTORY = 0;
    public static final int REPLICATOR = 1;
    public static final int BODY = 2;
    public static final int CODEX = 3;
    /** Each tab's width, in the order above. */
    static final int[] WIDTHS = {58, 64, 40, 40};
    static final int GAP = 2;
    /** The bar's top and height, from the panel's top: it sits in the frame's title row. */
    public static final int TOP = 2;
    public static final int HEIGHT = 14;
    /** The row under the bar: the Replicator's chips, the Body's Assembly button, the Codex's chips. */
    public static final int ROW_TOP = 19;
    public static final int ROW_HEIGHT = 14;
    /** The widest a chip gets, when there are few. */
    static final int CHIP_MOST = 56;
    private static final String[] KEYS = {"menu.void_reclaimer.inventory", "replicator.void_reclaimer.tab.replicator",
            "replicator.void_reclaimer.tab.body", "replicator.void_reclaimer.tab.codex"};

    /** The tab the AI's screens were last closed on, this game: K opens them there. */
    private static int last = INVENTORY;

    private AiTabs() {}

    /** The tab K opens: the one the AI's screens were last closed on, the Inventory before any has closed. */
    public static int last() {
        return last;
    }

    /** Called as one of the AI's screens closes on {@code tab} (its {@code removed}), so K opens there next. */
    public static void closedOn(int tab) {
        if (tab >= INVENTORY && tab <= CODEX) {
            last = tab;
        }
    }

    /** Whether a tab's key, pressed on {@code current}, closes the screens (its own tab is open) rather than opening its tab. */
    public static boolean closes(int keyTab, int current) {
        return keyTab == current;
    }

    /**
     * Where a tab leads: the body's inventory, or the Replicator's screen on one of the tabs it holds. Each caller opens the Inventory its own
     * way (the Replicator's tab click asks the server for the body inventory, which turns a creative player away; the keys go through
     * {@code ClientInventoryController}, vanilla's inventory in creative), so the route names the target and leaves the opening to them.
     */
    public enum Target {
        INVENTORY(null), REPLICATOR(ReplicatorScreen.Start.RECIPES), BODY(ReplicatorScreen.Start.BODY), CODEX(ReplicatorScreen.Start.CODEX);

        private final ReplicatorScreen.Start start;

        Target(ReplicatorScreen.Start start) {
            this.start = start;
        }

        /** How the Replicator's screen starts for this target: the recipes, the Body's tab or the Codex (where it was left). */
        public ReplicatorScreen.Start start() {
            if (start == null) {
                throw new IllegalStateException("the Inventory is not a tab of the Replicator's screen");
            }
            return start;
        }
    }

    /** The one routing of the tab bar and the tabs' keys: tab {@code tab}'s target. A number that is no tab throws rather than opening anything. */
    public static Target route(int tab) {
        return switch (tab) {
            case INVENTORY -> Target.INVENTORY;
            case REPLICATOR -> Target.REPLICATOR;
            case BODY -> Target.BODY;
            case CODEX -> Target.CODEX;
            default -> throw new IllegalArgumentException("not a tab of the AI's screens: " + tab);
        };
    }

    /**
     * Adds the bar to a screen whose panel starts at {@code left, top}, through {@code add} (the screen's {@code addRenderableWidget}).
     * {@code current} says which tab is lit, as it changes; pressing another calls {@code open} with its index, and pressing the lit one does
     * nothing.
     */
    public static void add(Function<KitButton, KitButton> add, int left, int top, IntSupplier current, IntConsumer open) {
        for (int i = 0; i < WIDTHS.length; i++) {
            int index = i;
            add.apply(new KitButton(left + x(i), top + TOP, WIDTHS[i], HEIGHT, Component.translatable(KEYS[i]), b -> {
                if (current.getAsInt() != index) {
                    open.accept(index);
                }
            }, () -> current.getAsInt() == index));
        }
    }

    /** Where tab {@code index} starts, from the panel's left; {@code x(4)} is past the last one. */
    public static int x(int index) {
        int x = 6;
        for (int i = 0; i < index; i++) {
            x += WIDTHS[i] + GAP;
        }
        return x;
    }

    /** Where the bar ends on the right, from the panel's left. */
    public static int end() {
        return x(WIDTHS.length) - GAP;
    }

    /** A new-design dot's left for a button at {@code x}, {@code width} wide: on its top right corner, clear of its label. */
    public static int dotX(int x, int width) {
        return x + width - Kit.DOT + 2;
    }

    /** A new-design dot's top for a button whose top is {@code y}. */
    public static int dotY(int y) {
        return y - 2;
    }

    /** Each of {@code count} chips' width across {@code room}: {@link #CHIP_MOST} at most, narrower when a datapack adds many. */
    public static int chipWidth(int count, int room) {
        return Math.max(1, Math.min(CHIP_MOST, (room + GAP) / Math.max(1, count) - GAP));
    }
}
