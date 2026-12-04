package com.voidreclaimer.client.debug;

import com.voidreclaimer.VoidReclaimer;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AnvilScreen;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.neoforged.fml.util.ObfuscationReflectionHelper;

/**
 * The twin options of {@code /vrphoto twinoption}: ways to dress a vanilla twin ({@link VanillaScreens}) that its states do not cover, on
 * this client alone and nothing sent. A filled player inventory is a made-up {@link Inventory} (the player's own is not touched); the merchant's chosen trade and the anvil's name are set on the screen's own fields, the name with its listener (a rename packet) taken
 * off; the made-up map gets a picture through {@code ClientLevel.overrideMapData}, which lives only until the player leaves the world.
 * What the options leave out: a horse ridden by the player needs the player to mount, which is the server's to do; and the recipe book,
 * which {@code RecipeBookHideMixin} keeps closed on these screens while JEI is loaded (the owner's rule, row n1203i-da-vkit-recipe-book-hide).
 * The two LIVE twins (the survival and creative inventories) show the player's real inventory whatever {@code inventory} says.
 */
public final class TwinOptions {
    private static TwinOptionSettings.Settings settings = TwinOptionSettings.DEFAULT;
    /** Whether the made-up map has had a picture, so {@code map bare} knows to take it off. */
    private static boolean painted;

    private TwinOptions() {}

    public static TwinOptionSettings.Settings settings() {
        return settings;
    }

    /** Applies the words of {@code /vrphoto twinoption}, and says what is set. */
    public static void set(@Nullable String line) {
        Minecraft mc = Minecraft.getInstance();
        mc.tell(() -> {
            TwinOptionSettings.Result result = TwinOptionSettings.parse(settings, line);
            settings = result.settings();
            if (result.ok() && painted && !settings.mapArt()) {
                paintMap(mc);
            }
            mc.gui.getChat().addMessage(Component.literal(result.message()));
            VoidReclaimer.LOGGER.info("[twinoption] {}", result.message());
        });
    }

    /** The inventory a twin's menu is built over: a made-up full one with {@code inventory filled}, the player's own otherwise. */
    public static Inventory inventory(Minecraft mc) {
        if (!settings.filled()) {
            return mc.player.getInventory();
        }
        Inventory filled = new Inventory(mc.player);
        for (int slot = 0; slot < filled.items.size(); slot++) {
            filled.items.set(slot, VanillaScreens.madeUpStack(slot));
        }
        return filled;
    }

    /** Gives the cartography twin's made-up map its picture ({@code map art}), or takes it off again. */
    static void paintMap(Minecraft mc) {
        if (!(mc.level instanceof ClientLevel level) || !(settings.mapArt() || painted)) {
            return;
        }
        MapItemSavedData data = MapItemSavedData.createForClient((byte) 0, false, level.dimension());
        if (settings.mapArt()) {
            System.arraycopy(TwinOptionSettings.mapColours(), 0, data.colors, 0, data.colors.length);
        }
        level.overrideMapData(new MapId(VanillaScreens.MADE_UP_MAP), data);
        painted = settings.mapArt();
    }

    /** Opens {@code screen} with the options that need the screen to exist: the merchant's trade and the anvil's name. */
    public static void show(Minecraft mc, Screen screen) {
        mc.setScreen(screen);
        if (mc.screen == screen) {
            dress(screen);
        }
    }

    private static void dress(Screen screen) {
        if (screen instanceof MerchantScreen merchant && settings.trade() != TwinOptionSettings.NO_TRADE) {
            int rows = merchant.getMenu().getOffers().size();
            int trade = Math.min(settings.trade(), rows - 1);
            field(MerchantScreen.class, "shopItem", merchant, trade);
            field(MerchantScreen.class, "scrollOff", merchant, TwinOptionSettings.scrollFor(trade, rows));
            merchant.getMenu().setSelectionHint(trade);
        }
        if (screen instanceof AnvilScreen anvil && settings.anvilName() != null) {
            try {
                EditBox box = (EditBox) ObfuscationReflectionHelper.findField(AnvilScreen.class, "name").get(anvil);
                // The box's listener sends a rename to the server: off for this text, which is a picture of a name, not a rename.
                Consumer<String> none = text -> {};
                box.setResponder(none);
                box.setValue(settings.anvilName());
            } catch (IllegalAccessException | RuntimeException error) {
                VoidReclaimer.LOGGER.warn("[twinoption] could not put the name in the anvil: {}", error.toString());
            }
        }
    }

    private static void field(Class<?> type, String name, Object target, int value) {
        try {
            ObfuscationReflectionHelper.findField(type, name).setInt(target, value);
        } catch (IllegalAccessException | RuntimeException error) {
            VoidReclaimer.LOGGER.warn("[twinoption] could not set {}: {}", name, error.toString());
        }
    }
}
