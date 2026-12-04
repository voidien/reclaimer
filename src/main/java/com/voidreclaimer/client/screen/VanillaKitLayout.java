package com.voidreclaimer.client.screen;

import com.voidreclaimer.body.InventoryLock;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Where kit 3 draws on a vanilla container screen ({@link VanillaKit}, {@code docs/design/ui.md}, "Vanilla screens in kit 3"): the panel and a
 * well at every slot the menu shows, and what {@code /vrclient vanillakit} says of each screen and why ({@link #verdictWhy}). Pure, in the image's own coordinates (0, 0 is the image's top left, as a slot's x and y are), so it is
 * unit tested without the game.
 */
public final class VanillaKitLayout {
    /** How far the panel reaches out round vanilla's image: none, so it is vanilla's exact footprint (row n1203i-da-vkit-margin). */
    public static final int MARGIN = 0;
    /** A well's size: a slot's 16 px item and 1 px round it, as {@link Kit#slot} draws it. */
    public static final int WELL = 18;
    /** Vanilla's label grey ({@code AbstractContainerScreen.renderLabels}'s 4210752), drawn on its light grey art. */
    public static final int VANILLA_LABEL = 0x404040;

    private VanillaKitLayout() {}

    /**
     * One slot of the menu as the screen sees it: its item's top left in the image, whether it is shown ({@code Slot.isActive}), whether
     * its container is the player's own {@code Inventory}, whether the body locks that inventory slot, and whether it holds a stack.
     */
    public record SlotSpot(int x, int y, boolean active, boolean inPlayerInventory, boolean locked, boolean hasItem) {}

    /** A rectangle in the image's coordinates. */
    public record Rect(int x, int y, int width, int height) {}

    /**
     * The panel round an image of this size: the image itself (margin {@link #MARGIN}), so a click on the panel's rim is inside the screen
     * ({@code hasClickedOutside} reads the same image rect) and JEI's list keeps clear of it.
     */
    public static Rect panelRect(int imageWidth, int imageHeight) {
        return new Rect(-MARGIN, -MARGIN, imageWidth + 2 * MARGIN, imageHeight + 2 * MARGIN);
    }

    /**
     * Whether a slot's inventory place is locked for this screen: only a slot of the player's own inventory can be (a chest's slot 20 is
     * never one of the body's locked places, whatever the body), as {@code ClientBodyController} reads it.
     */
    public static boolean locked(SlotSpot slot) {
        return slot.inPlayerInventory() && slot.locked();
    }

    /**
     * Whether a screen gets {@code ClientBodyController}'s old dark square over the body's locked inventory slots: only one that draws its
     * own art (a mod's, on its grey). Not the body's inventory, which draws its locked slots itself, nor a vanilla screen whose background
     * the kit drew, where an empty locked slot is bare panel and a full one is veiled ({@link #veilsLockedSlots}).
     */
    public static boolean darkensLockedSlots(boolean bodyInventory, boolean kitDrawn) {
        return !bodyInventory && !kitDrawn;
    }

    /** Whether a screen gets the give-only veil ({@link #veiled}) in its foreground: a vanilla screen whose background the kit drew. */
    public static boolean veilsLockedSlots(boolean bodyInventory, boolean kitDrawn) {
        return !bodyInventory && kitDrawn;
    }

    /**
     * Whether a slot gets the give-only veil on a kitted screen ({@code ClientBodyController}'s foreground, {@code docs/design/ui.md},
     * "Vanilla screens in kit 3"): a slot of the player's own inventory that the body locks and that still holds a stack
     * ({@link InventoryLock#giveOnly}), as the body's inventory veils it. Never a chest's slot, whatever the body; never an empty locked
     * slot, which shows bare panel ({@link #wells}).
     */
    public static boolean veiled(boolean inPlayerInventory, boolean locked, boolean hasItem) {
        return inPlayerInventory && InventoryLock.giveOnly(locked, hasItem);
    }

    /**
     * The wells to draw, one 18 x 18 rect at each shown slot's x - 1, y - 1. None for a slot that is not active, for one wholly outside the
     * image (the creative inventory's crafting wrappers sit at -2000), or for an empty locked slot of the player's inventory, which shows
     * bare panel as the body's inventory does (`docs/design/ui.md`, give-only slots); a locked slot that still holds a stack keeps its well.
     */
    public static List<Rect> wells(List<SlotSpot> slots, int imageWidth, int imageHeight) {
        List<Rect> wells = new ArrayList<>();
        for (SlotSpot slot : slots) {
            if (!slot.active() || (locked(slot) && !slot.hasItem())) {
                continue;
            }
            int x = slot.x() - 1;
            int y = slot.y() - 1;
            if (x + WELL <= 0 || y + WELL <= 0 || x >= imageWidth || y >= imageHeight) {
                continue;
            }
            wells.add(new Rect(x, y, WELL, WELL));
        }
        return wells;
    }

    /**
     * A label's colour on a kitted screen (row n1203i-da-vkit-labels): vanilla's grey ({@link #VANILLA_LABEL}, with no alpha or full alpha)
     * becomes {@link Kit#TEXT}, and any other colour is kept when it reads on {@link Kit#HUD_GROUND} at {@link Contrast#READABLE}, else lifted
     * toward {@link Kit#TEXT} until it does ({@link Contrast#readable}), so a mod subclass's own dark label reads too. The shadow is the
     * caller's, as vanilla draws it.
     */
    public static int labelColour(int colour) {
        if (colour == VANILLA_LABEL || colour == (0xFF000000 | VANILLA_LABEL)) {
            return Kit.TEXT;
        }
        return Contrast.readable(colour, Kit.HUD_GROUND);
    }

    /** How many screen classes {@code /vrclient vanillakit} remembers, newest first (row n1203i-da-vkit-switch-wording). */
    public static final int VERDICTS_KEPT = 16;
    /** The verdict of a screen the kit drew. */
    public static final String RESTYLED = "restyled";
    /** Why a screen the kit would draw was left alone: the client config's switch is off (the owner's q1, 2026-12-03). */
    public static final String SWITCH_OFF = "left alone: the kit look is off (client config hud.kitVanillaScreens)";
    /** Why a screen was left alone that passes its own texture to a vanilla class the kit restyles (the owner's q2: it keeps its art). */
    public static final String OWN_TEXTURE = "left alone: it passes its own texture, which keeps its art";
    /** Why a container screen was left alone that no kit wrap asked about: its class draws its own background (Create's, ours, a mod's). */
    public static final String OWN_BACKGROUND = "left alone: its class draws its own background";

    /**
     * The background textures vanilla's three furnace screens pass to {@code AbstractFurnaceScreen}: a screen that passes one of these is
     * restyled, and one that passes any other keeps its art (the owner's q2, 2026-12-03; {@link #ownTexture}).
     */
    public static final Set<String> FURNACE_TEXTURES = Set.of("minecraft:textures/gui/container/furnace.png",
            "minecraft:textures/gui/container/blast_furnace.png", "minecraft:textures/gui/container/smoker.png");
    /** The lit (flame) sprites of vanilla's three furnace screens: only these give way to the kit's flame. */
    public static final Set<String> FURNACE_FLAMES = Set.of("minecraft:container/furnace/lit_progress",
            "minecraft:container/blast_furnace/lit_progress", "minecraft:container/smoker/lit_progress");
    /** The burn (cook arrow) sprites of vanilla's three furnace screens: only these give way to the kit's arrow. */
    public static final Set<String> FURNACE_ARROWS = Set.of("minecraft:container/furnace/burn_progress",
            "minecraft:container/blast_furnace/burn_progress", "minecraft:container/smoker/burn_progress");

    /** The brewing stand's background texture ({@code BrewingStandScreen} names its own; any other id keeps its art, {@link #ownTexture}). */
    public static final Set<String> BREWING_TEXTURES = Set.of("minecraft:textures/gui/container/brewing_stand.png");
    /** The brewing stand's fuel bar sprite: only this gives way to the kit's trough. */
    public static final Set<String> BREWING_FUEL = Set.of("minecraft:container/brewing_stand/fuel_length");
    /** The brewing stand's progress sprite: only this gives way to the kit's down arrow. */
    public static final Set<String> BREWING_PROGRESS = Set.of("minecraft:container/brewing_stand/brew_progress");
    /** The brewing stand's bubbles sprite: only this gives way to the kit's bubbles. */
    public static final Set<String> BREWING_BUBBLES = Set.of("minecraft:container/brewing_stand/bubbles");

    /** The enchanting table's background texture ({@code EnchantmentScreen} names its own; any other id keeps its art, {@link #ownTexture}). */
    public static final Set<String> ENCHANTING_TEXTURES = Set.of("minecraft:textures/gui/container/enchanting_table.png");
    /** The enchanting table's option row sprite at rest: only this gives way to the kit's row ({@link ThinLook#REST}). */
    public static final String ENCHANTING_ROW = "minecraft:container/enchanting_table/enchantment_slot";
    /** Its row sprite under the mouse ({@link ThinLook#LIT}). */
    public static final String ENCHANTING_ROW_LIT = "minecraft:container/enchanting_table/enchantment_slot_highlighted";
    /** Its row sprite for an option that cannot be taken, or is empty ({@link ThinLook#INACTIVE}). */
    public static final String ENCHANTING_ROW_OFF = "minecraft:container/enchanting_table/enchantment_slot_disabled";
    /** Its three level sprites, the first, second and third option's, as the player can take them. */
    public static final List<String> ENCHANTING_LEVELS = List.of("minecraft:container/enchanting_table/level_1",
            "minecraft:container/enchanting_table/level_2", "minecraft:container/enchanting_table/level_3");
    /** The same three as the player cannot take them. */
    public static final List<String> ENCHANTING_LEVELS_OFF = List.of("minecraft:container/enchanting_table/level_1_disabled",
            "minecraft:container/enchanting_table/level_2_disabled", "minecraft:container/enchanting_table/level_3_disabled");

    /**
     * The look of the kit's row in place of an enchanting row sprite, by its id as {@code ResourceLocation} prints it: {@link ThinLook#REST}
     * for an option the player can take, {@link ThinLook#LIT} for one under the mouse, {@link ThinLook#INACTIVE} for one they cannot take
     * or an empty one; null for any other id (another mod's change to the call), which keeps its art.
     */
    public static ThinLook enchantingRow(String sprite) {
        if (ENCHANTING_ROW.equals(sprite)) {
            return ThinLook.REST;
        }
        if (ENCHANTING_ROW_LIT.equals(sprite)) {
            return ThinLook.LIT;
        }
        if (ENCHANTING_ROW_OFF.equals(sprite)) {
            return ThinLook.INACTIVE;
        }
        return null;
    }

    /**
     * How many pips the kit's level chip shows in place of a level sprite: 1 to 3, its option's place, whether the player can take it or
     * not; 0 for any other id, which keeps its art.
     */
    public static int enchantingPips(String sprite) {
        int index = ENCHANTING_LEVELS.indexOf(sprite);
        if (index < 0) {
            index = ENCHANTING_LEVELS_OFF.indexOf(sprite);
        }
        return index + 1;
    }

    // EnchantmentScreen.renderBg's text colours, as vanilla works them out (row n1203i-da-vkit-enchanting).
    /** An option's glyphs the player can take: vanilla's 6839882, a brown on its parchment. */
    public static final int ENCHANTING_GLYPHS = 0x685E4A;
    /** An option's glyphs the player cannot take: the same brown halved ({@code (6839882 & 16711422) >> 1}). */
    public static final int ENCHANTING_GLYPHS_OFF = (ENCHANTING_GLYPHS & 0xFEFEFE) >> 1;
    /** An option's glyphs under the mouse: vanilla's 16777088, a pale yellow. */
    public static final int ENCHANTING_GLYPHS_LIT = 0xFFFF80;
    /** A cost the player can pay: vanilla's 8453920, a green. */
    public static final int ENCHANTING_COST = 0x80FF20;
    /** A cost the player cannot pay: vanilla's 4226832, a dark green that reads at 2.7:1 on a kit row. */
    public static final int ENCHANTING_COST_OFF = 0x407F10;

    /**
     * The colour kit 3 draws an enchanting option's text in, in place of vanilla's (row n1203i-da-vkit-enchanting): the glyphs
     * {@link Kit#DIM}, or {@link Kit#ACCENT} under the mouse; a cost the player can pay {@link Kit#OK}, one they cannot {@link Kit#DIM}. Any
     * other colour (a mod's own) is kept. Each reads on a kit row and on the panel at {@link Contrast#READABLE}.
     */
    public static int enchantingColour(int colour) {
        return switch (colour & 0xFFFFFF) {
            case ENCHANTING_GLYPHS, ENCHANTING_GLYPHS_OFF, ENCHANTING_COST_OFF -> Kit.DIM;
            case ENCHANTING_GLYPHS_LIT -> Kit.ACCENT;
            case ENCHANTING_COST -> Kit.OK;
            default -> colour;
        };
    }

    /**
     * Whether a screen passes its own texture (or sprite) where its vanilla class's are {@code vanilla}, by id as {@code ResourceLocation}
     * prints it: then it keeps its art (the owner's q2), and its wrap says {@link #OWN_TEXTURE} through {@code VanillaKit.decline}.
     */
    public static boolean ownTexture(String texture, Set<String> vanilla) {
        return !vanilla.contains(texture);
    }

    /**
     * What {@code /vrclient vanillakit} says of one screen class: its full class name, whether the kit drew its background, and why
     * ({@link #verdictWhy}). Class names only, kept on the client and emptied on leaving a world.
     */
    public record Verdict(String screenClass, boolean restyled, String why) {}

    /**
     * Whether a kit wrap may draw a screen ({@code VanillaKit.claim}): a container screen, while the client config's
     * {@code hud.kitVanillaScreens} is on. Read every frame, so a screen open at the change follows it at once.
     */
    public static boolean claims(boolean containerScreen, boolean switchOn) {
        return containerScreen && switchOn;
    }

    /**
     * The reason line of a container screen's frame, once its background is drawn: {@link #RESTYLED} when the kit drew it; else
     * {@link #SWITCH_OFF} when a kit wrap asked and the switch said no; else {@link #OWN_TEXTURE} when a wrap declined the screen's own
     * texture; else {@link #OWN_BACKGROUND}, since no wrap of ours ran for it.
     */
    public static String verdictWhy(boolean kitDrawn, boolean declined, boolean wrapAsked, boolean switchOn) {
        if (kitDrawn) {
            return RESTYLED;
        }
        if (wrapAsked && !switchOn) {
            return SWITCH_OFF;
        }
        if (declined) {
            return OWN_TEXTURE;
        }
        return OWN_BACKGROUND;
    }

    /**
     * Keeps a screen class's verdict at the head of {@code kept}, newest first, at most {@link #VERDICTS_KEPT} classes, each once. Called
     * every frame, it changes nothing while the head already says the same (a class's verdict is written when it changes, or when another
     * class was seen since). Returns whether {@code kept} changed.
     */
    public static boolean remember(List<Verdict> kept, String screenClass, boolean restyled, String why) {
        if (!kept.isEmpty()) {
            Verdict head = kept.get(0);
            if (head.restyled() == restyled && head.why().equals(why) && head.screenClass().equals(screenClass)) {
                return false;
            }
        }
        kept.removeIf(verdict -> verdict.screenClass().equals(screenClass));
        kept.add(0, new Verdict(screenClass, restyled, why));
        while (kept.size() > VERDICTS_KEPT) {
            kept.remove(kept.size() - 1);
        }
        return true;
    }

    /** A class name as chat shows it: without its package ({@code net.minecraft...ContainerScreen} is {@code ContainerScreen}). */
    public static String shortName(String className) {
        return className.substring(className.lastIndexOf('.') + 1);
    }

    /**
     * {@code /vrclient vanillakit}'s lines: the switch, the open screen's verdict ({@code openClass} null for none; {@code openContainer}
     * whether it is a container screen), then every class remembered, newest first. Chat gets short names, the log full ones.
     */
    public static List<String> checkLines(boolean switchOn, String openClass, boolean openContainer, List<Verdict> kept, boolean fullNames) {
        List<String> lines = new ArrayList<>();
        lines.add("Kit look on vanilla screens: " + (switchOn ? "on" : "off, every vanilla screen keeps its own art")
                + " (client config hud.kitVanillaScreens).");
        if (openClass == null) {
            lines.add("Open screen: none.");
        } else {
            String name = fullNames ? openClass : shortName(openClass);
            if (!openContainer) {
                lines.add("Open screen: " + name + ", not a container screen, so the kit never draws it.");
            } else {
                String why = "not drawn yet";
                for (Verdict verdict : kept) {
                    if (verdict.screenClass().equals(openClass)) {
                        why = verdict.why();
                        break;
                    }
                }
                lines.add("Open screen: " + name + ", " + why + ".");
            }
        }
        if (kept.isEmpty()) {
            lines.add("No container screen seen in this world yet.");
            return lines;
        }
        lines.add("Container screens seen in this world, newest first (" + kept.size() + ", at most " + VERDICTS_KEPT + "):");
        for (Verdict verdict : kept) {
            lines.add("- " + (fullNames ? verdict.screenClass() : shortName(verdict.screenClass())) + ": " + verdict.why());
        }
        return lines;
    }
}
