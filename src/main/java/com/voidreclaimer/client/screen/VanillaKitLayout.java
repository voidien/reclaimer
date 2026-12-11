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

    /** The beacon's background texture ({@code BeaconScreen} names its own; any other id keeps its art, {@link #ownTexture}). */
    public static final Set<String> BEACON_TEXTURES = Set.of("minecraft:textures/gui/container/beacon.png");
    /** The beacon's confirm button's icon sprite: only this gives way to the kit's tick. */
    public static final String BEACON_CONFIRM = "minecraft:container/beacon/confirm";
    /** The beacon's cancel button's icon sprite: only this gives way to the kit's cross. */
    public static final String BEACON_CANCEL = "minecraft:container/beacon/cancel";

    /**
     * The kit 3 control look for a beacon button's face, by the sprite vanilla picked for it ({@code BeaconScreenButton.renderWidget}: it
     * picks disabled, then selected, then highlighted, then the plain button, as {@link ThinLook#of} does): the inactive, chosen, lit and
     * resting looks. Null for any other sprite id, which then keeps its art.
     */
    public static ThinLook beaconLook(String sprite) {
        return switch (sprite) {
            case "minecraft:container/beacon/button_disabled" -> ThinLook.INACTIVE;
            case "minecraft:container/beacon/button_selected" -> ThinLook.CHOSEN;
            case "minecraft:container/beacon/button_highlighted" -> ThinLook.LIT;
            case "minecraft:container/beacon/button" -> ThinLook.REST;
            default -> null;
        };
    }

    /** The anvil's background texture, which {@code AnvilScreen} passes to {@code ItemCombinerScreen}. */
    public static final String ANVIL_TEXTURE = "minecraft:textures/gui/container/anvil.png";
    /** The smithing table's background texture, which {@code SmithingScreen} passes to {@code ItemCombinerScreen}. */
    public static final String SMITHING_TEXTURE = "minecraft:textures/gui/container/smithing.png";
    /**
     * The textures an {@code ItemCombinerScreen} is restyled for: the anvil's and the smithing table's; a mod's screen that passes any other
     * keeps its art (the owner's q2, {@link #ownTexture}).
     */
    public static final Set<String> COMBINER_TEXTURES = Set.of(ANVIL_TEXTURE, SMITHING_TEXTURE);
    /** The anvil's error sprite and the smithing table's: only these give way to the kit's refused mark. */
    public static final Set<String> COMBINER_ERRORS = Set.of("minecraft:container/anvil/error", "minecraft:container/smithing/error");
    /** The anvil's rename field sprite while an item is in its first slot (the name can be typed). */
    public static final String ANVIL_FIELD = "minecraft:container/anvil/text_field";
    /** The same while the first slot is empty (nothing to rename). */
    public static final String ANVIL_FIELD_OFF = "minecraft:container/anvil/text_field_disabled";
    /**
     * The rename field's face while nothing can be typed: sunk into the ground as {@link ThinLook#INACTIVE}, in a {@link Kit#DIM} edge, so
     * the empty field still shows where the name goes.
     */
    public static final ThinLook FIELD_OFF = new ThinLook(Kit.HUD_GROUND, Kit.DIM, Kit.DIM);

    /**
     * The kit 3 look for the anvil's rename field, by the sprite vanilla picked for it: {@link ThinLook#TYPING} while a name can be typed
     * (the field holds the keyboard's focus whenever it can be typed in: {@code AnvilScreen} never lets it go), {@link #FIELD_OFF} while
     * not. Null for any other sprite id, which then keeps its art.
     */
    public static ThinLook fieldLook(String sprite) {
        return switch (sprite) {
            case ANVIL_FIELD -> ThinLook.TYPING;
            case ANVIL_FIELD_OFF -> FIELD_OFF;
            default -> null;
        };
    }

    /** The grindstone's background texture ({@code GrindstoneScreen} names its own; any other id keeps its art, {@link #ownTexture}). */
    public static final Set<String> GRINDSTONE_TEXTURES = Set.of("minecraft:textures/gui/container/grindstone.png");
    /** The cartography table's background texture ({@code CartographyTableScreen} names its own; any other keeps its art). */
    public static final Set<String> CARTOGRAPHY_TEXTURES = Set.of("minecraft:textures/gui/container/cartography_table.png");
    /** The grindstone's error sprite and the cartography table's: only these give way to the kit's refused mark. */
    public static final Set<String> GRINDSTONE_ERRORS = Set.of("minecraft:container/grindstone/error");
    public static final Set<String> CARTOGRAPHY_ERRORS = Set.of("minecraft:container/cartography_table/error");
    /** The cartography table's preview sprites: the map's card (alone or with a pane), the copies' card and the scaled map's. */
    public static final String MAP_SPRITE = "minecraft:container/cartography_table/map";
    public static final String COPY_SPRITE = "minecraft:container/cartography_table/duplicated_map";
    public static final String SCALED_SPRITE = "minecraft:container/cartography_table/scaled_map";
    /** The padlock vanilla draws on the map's card while a glass pane would lock it. */
    public static final String LOCKED_SPRITE = "minecraft:container/cartography_table/locked";

    /**
     * Whether a sprite of the cartography table's preview gives way to a kit card ({@code KitMarks.mapCard}): its three card sprites, by
     * vanilla's own ids; any other id keeps its art.
     */
    public static boolean mapCardSprite(String sprite) {
        return MAP_SPRITE.equals(sprite) || COPY_SPRITE.equals(sprite) || SCALED_SPRITE.equals(sprite);
    }

    /** The stonecutter's background texture and the loom's ({@code StonecutterScreen}, {@code LoomScreen}; any other keeps its art). */
    public static final Set<String> STONECUTTER_TEXTURES = Set.of("minecraft:textures/gui/container/stonecutter.png");
    public static final Set<String> LOOM_TEXTURES = Set.of("minecraft:textures/gui/container/loom.png");
    /** The two screens' scroll thumbs: live while the list can scroll (the stonecutter) or shows (the loom), and the disabled one. */
    public static final String STONECUTTER_SCROLLER = "minecraft:container/stonecutter/scroller";
    public static final String STONECUTTER_SCROLLER_OFF = "minecraft:container/stonecutter/scroller_disabled";
    public static final String LOOM_SCROLLER = "minecraft:container/loom/scroller";
    public static final String LOOM_SCROLLER_OFF = "minecraft:container/loom/scroller_disabled";
    /** The stonecutter's recipe cells: chosen, under the mouse, and plain. */
    public static final String RECIPE_SELECTED = "minecraft:container/stonecutter/recipe_selected";
    public static final String RECIPE_HIGHLIGHTED = "minecraft:container/stonecutter/recipe_highlighted";
    public static final String RECIPE = "minecraft:container/stonecutter/recipe";
    /** The loom's pattern cells: chosen, under the mouse, and plain. */
    public static final String PATTERN_SELECTED = "minecraft:container/loom/pattern_selected";
    public static final String PATTERN_HIGHLIGHTED = "minecraft:container/loom/pattern_highlighted";
    public static final String PATTERN = "minecraft:container/loom/pattern";
    /** The loom's three opaque ghost sprites over its empty input slots, and its error over the result (a banner with six layers). */
    public static final String LOOM_BANNER_GHOST = "minecraft:container/loom/banner_slot";
    public static final String LOOM_DYE_GHOST = "minecraft:container/loom/dye_slot";
    public static final String LOOM_PATTERN_GHOST = "minecraft:container/loom/pattern_slot";
    public static final String LOOM_ERROR = "minecraft:container/loom/error";

    /** A list cell's look ({@code KitMarks.listCell}): the plain cell, the one under the mouse, the chosen one. Ints, not an enum. */
    public static final int CELL_PLAIN = 0;
    public static final int CELL_HIGHLIGHTED = 1;
    public static final int CELL_SELECTED = 2;

    /**
     * The look of a stonecutter recipe cell or a loom pattern cell by vanilla's sprite id ({@link #CELL_PLAIN}, {@link #CELL_HIGHLIGHTED},
     * {@link #CELL_SELECTED}), or -1 for an id that is not one of vanilla's cell sprites, which then keeps its art.
     */
    public static int cellLook(String sprite) {
        return switch (sprite) {
            case RECIPE, PATTERN -> CELL_PLAIN;
            case RECIPE_HIGHLIGHTED, PATTERN_HIGHLIGHTED -> CELL_HIGHLIGHTED;
            case RECIPE_SELECTED, PATTERN_SELECTED -> CELL_SELECTED;
            default -> -1;
        };
    }

    /**
     * Whether a sprite is one of the stonecutter's, the loom's, the trade screen's or the creative inventory's live scroll thumbs (1), a disabled one (0), or neither
     * (-1, which keeps its art).
     */
    public static int thumbLive(String sprite) {
        return switch (sprite) {
            case STONECUTTER_SCROLLER, LOOM_SCROLLER, MERCHANT_SCROLLER, CREATIVE_SCROLLER -> 1;
            case STONECUTTER_SCROLLER_OFF, LOOM_SCROLLER_OFF, MERCHANT_SCROLLER_OFF, CREATIVE_SCROLLER_OFF -> 0;
            default -> -1;
        };
    }

    /** The villager trade screen's background texture ({@code MerchantScreen}; any other keeps its art). */
    public static final Set<String> MERCHANT_TEXTURES = Set.of("minecraft:textures/gui/container/villager.png");
    /** The trade screen's sprites: the cross over the arrow when the chosen trade is sold out, and the level bar's three parts. */
    public static final String MERCHANT_OUT_OF_STOCK = "minecraft:container/villager/out_of_stock";
    public static final String MERCHANT_XP_BACKGROUND = "minecraft:container/villager/experience_bar_background";
    public static final String MERCHANT_XP_CURRENT = "minecraft:container/villager/experience_bar_current";
    public static final String MERCHANT_XP_RESULT = "minecraft:container/villager/experience_bar_result";
    /** The trade list's scroll thumb: live while there are more trades than its seven rows, and the disabled one. */
    public static final String MERCHANT_SCROLLER = "minecraft:container/villager/scroller";
    public static final String MERCHANT_SCROLLER_OFF = "minecraft:container/villager/scroller_disabled";
    /** Each trade row's small arrow, sold out or not, and the stroke through a discounted price. */
    public static final String MERCHANT_TRADE_ARROW = "minecraft:container/villager/trade_arrow";
    public static final String MERCHANT_TRADE_ARROW_OUT = "minecraft:container/villager/trade_arrow_out_of_stock";
    public static final String MERCHANT_DISCOUNT = "minecraft:container/villager/discount_strikethrough";
    /** Every sprite id the trade screen's kit mixin reads; any other keeps its art. */
    public static final Set<String> MERCHANT_SPRITES = Set.of(MERCHANT_OUT_OF_STOCK, MERCHANT_XP_BACKGROUND, MERCHANT_XP_CURRENT,
            MERCHANT_XP_RESULT, MERCHANT_SCROLLER, MERCHANT_SCROLLER_OFF, MERCHANT_TRADE_ARROW, MERCHANT_TRADE_ARROW_OUT, MERCHANT_DISCOUNT);
    /**
     * The part of the level bar a trade in the wells would add: {@link Kit#OK} at half its brightness, so it reads as the same green, still
     * to come (row n1203i-da-vkit-merchant).
     */
    public static final int XP_TO_COME = 0xFF2D6835;

    /**
     * The colour the trade screen's kit draws a vanilla sprite's place in, or 0 for an id it does not restyle this way (which then keeps its
     * art; the scroll thumb is {@link #thumbLive}'s): the level bar's track {@link Kit#OUTLINE}, its filled part {@link Kit#OK} and the part a
     * trade would add {@link #XP_TO_COME}; a trade row's arrow {@link Kit#DIM}; and {@link Kit#CRITICAL} for the three marks of a trade that
     * cannot be had, or not at its old price: a sold-out row's arrow, the cross over the big arrow and the stroke through a discounted
     * price. Marks only: no text is drawn in {@link Kit#CRITICAL}, which would not read on the panel.
     */
    public static int merchantColour(String sprite) {
        return switch (sprite) {
            case MERCHANT_XP_BACKGROUND -> Kit.OUTLINE;
            case MERCHANT_XP_CURRENT -> Kit.OK;
            case MERCHANT_XP_RESULT -> XP_TO_COME;
            case MERCHANT_TRADE_ARROW -> Kit.DIM;
            case MERCHANT_TRADE_ARROW_OUT, MERCHANT_OUT_OF_STOCK, MERCHANT_DISCOUNT -> Kit.CRITICAL;
            default -> 0;
        };
    }

    /** The lectern book's page arrows ({@code PageButton}'s four sprites): forward and back, each at rest and under the mouse. */
    public static final String PAGE_FORWARD = "minecraft:widget/page_forward";
    public static final String PAGE_FORWARD_LIT = "minecraft:widget/page_forward_highlighted";
    public static final String PAGE_BACKWARD = "minecraft:widget/page_backward";
    public static final String PAGE_BACKWARD_LIT = "minecraft:widget/page_backward_highlighted";

    /** A page arrow as the kit draws it: which way it points, and whether it is lit (under the mouse or the keyboard's focus). */
    public record PageArrow(boolean forward, boolean lit) {}

    /** The page arrow one of vanilla's four page sprites shows, or null for any other id (which keeps its art). */
    public static PageArrow pageArrow(String sprite) {
        return switch (sprite) {
            case PAGE_FORWARD -> new PageArrow(true, false);
            case PAGE_FORWARD_LIT -> new PageArrow(true, true);
            case PAGE_BACKWARD -> new PageArrow(false, false);
            case PAGE_BACKWARD_LIT -> new PageArrow(false, true);
            default -> null;
        };
    }

    /**
     * The colour the lectern's book draws its page indicator and its page's lines in on the kit's panel: vanilla's black (0, which the font
     * draws opaque) becomes {@link Kit#TEXT}; any other colour a mod passed is kept. A word the book's own text colours keeps its colour,
     * since it never passes through here (row n1203i-da-vkit-lectern).
     */
    public static int bookText(int colour) {
        return (colour & 0xFFFFFF) == 0 ? Kit.TEXT : colour;
    }

    /**
     * A colour a written book's own text gives a word (a style colour, RGB), on a kitted lectern's page: as it is when it reads on the kit's
     * dark ground, else lifted toward {@link Kit#TEXT} until it does ({@link Contrast#readable}), so a dark blue, dark grey or black word
     * stays readable and a bright one keeps its colour (known issue vkit-lectern-book-colours).
     */
    public static int bookWord(int rgb) {
        return Contrast.readable(0xFF000000 | rgb, Kit.HUD_GROUND) & 0xFFFFFF;
    }

    /**
     * The creative inventory's three backgrounds ({@code CreativeModeTab.getBackgroundTexture}: the item tabs', the search tab's and the
     * survival inventory tab's). A tab whose background is any other (a mod's, as Create's) keeps its art, its tab strip too.
     */
    public static final Set<String> CREATIVE_TEXTURES = Set.of("minecraft:textures/gui/container/creative_inventory/tab_items.png",
            "minecraft:textures/gui/container/creative_inventory/tab_item_search.png",
            "minecraft:textures/gui/container/creative_inventory/tab_inventory.png");
    /** The creative inventory's scroll thumbs ({@code CreativeModeTab.getScrollerSprite} unless a tab names its own): live and disabled. */
    public static final String CREATIVE_SCROLLER = "minecraft:container/creative_inventory/scroller";
    public static final String CREATIVE_SCROLLER_OFF = "minecraft:container/creative_inventory/scroller_disabled";
    /** The start of vanilla's creative tab sprites' ids: {@code tab_top_selected_1} to {@code tab_bottom_unselected_7}. */
    private static final String CREATIVE_TAB = "minecraft:container/creative_inventory/tab_";
    /** A creative tab's look ({@link #creativeTabLook}): bit set when it stands on the panel's top edge, else its bottom edge. */
    public static final int TAB_TOP = 1;
    /** A creative tab's look: bit set for the open tab ({@code selectedTab}), which joins the panel. */
    public static final int TAB_SELECTED = 2;

    /**
     * The look of a creative tab by vanilla's sprite id ({@code CreativeModeInventoryScreen.renderTabButton}): {@link #TAB_TOP} and
     * {@link #TAB_SELECTED} bits read from the id ({@code tab_top_selected_3}, {@code tab_bottom_unselected_1}, ...), or -1 for an id that
     * is not one of vanilla's 28 tab sprites, which keeps its art.
     */
    public static int creativeTabLook(String sprite) {
        if (!sprite.startsWith(CREATIVE_TAB)) {
            return -1;
        }
        String[] parts = sprite.substring(CREATIVE_TAB.length()).split("_");
        if (parts.length != 3 || !parts[2].matches("[1-7]")) {
            return -1;
        }
        int side = switch (parts[0]) {
            case "top" -> TAB_TOP;
            case "bottom" -> 0;
            default -> -1;
        };
        if (side < 0) {
            return -1;
        }
        return switch (parts[1]) {
            case "selected" -> side | TAB_SELECTED;
            case "unselected" -> side;
            default -> -1;
        };
    }

    /** The horse, donkey, mule and llama screen's background texture ({@code HorseInventoryScreen}; any other keeps its art). */
    public static final Set<String> HORSE_TEXTURES = Set.of("minecraft:textures/gui/container/horse.png");
    /** The chest's slot grid vanilla draws over its texture when the animal carries one: the kit's wells stand there instead. */
    public static final String HORSE_CHEST_SLOTS = "minecraft:container/horse/chest_slots";
    /** The saddle's, the horse armour's and the llama's carpet's slot sprites, each a slot frame with its hint on it. */
    public static final String HORSE_SADDLE = "minecraft:container/horse/saddle_slot";
    public static final String HORSE_ARMOR = "minecraft:container/horse/armor_slot";
    public static final String HORSE_LLAMA_ARMOR = "minecraft:container/horse/llama_armor_slot";
    /** The three slot sprites the kit draws as hints; any other id keeps its art. */
    public static final Set<String> HORSE_HINTS = Set.of(HORSE_SADDLE, HORSE_ARMOR, HORSE_LLAMA_ARMOR);

    /**
     * Whether the slot whose 18 x 18 well stands at x, y in the image is shown and holds nothing, so a hint may be drawn on its well (the
     * horse screen's saddle, armour and carpet glyphs, row n1203i-da-vkit-horse). False where no shown slot stands, so a hint never lies on
     * bare panel.
     */
    public static boolean emptyWellAt(List<SlotSpot> slots, int x, int y) {
        for (SlotSpot slot : slots) {
            if (slot.active() && slot.x() - 1 == x && slot.y() - 1 == y) {
                return !slot.hasItem();
            }
        }
        return false;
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
     * Whether a kit wrap may draw a screen ({@code VanillaKit.claim}): a container screen or the lectern's ({@code VanillaKit.covers}),
     * while the client config's {@code hud.kitVanillaScreens} is on. Read every frame, so a screen open at the change follows it at once.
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
