package com.voidreclaimer.client.debug;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.screen.MonolithScreen;
import com.voidreclaimer.client.screen.ShellPickerScreen;
import com.voidreclaimer.link.ShellRow;
import com.voidreclaimer.monolith.MonolithBlockEntity;
import com.voidreclaimer.monolith.MonolithMenu;
import com.voidreclaimer.network.ShellListPayload;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.relic.Archives;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * {@code /vrphoto screen NAME}: opens one of our screens with made-up numbers (i072), so its layout can be looked at, shot and sized
 * with no raised Monolith, no seat with shells and no scene to build first. Client-only and a picture: a menu made here is not the
 * server's, and its container id stands above the 1 to 100 a server counts its menus by, so a click in it never reaches a real one (the
 * client leaves its own menu alone, and says so in the log). A screen's buttons that send an order, such as the Shell Picker's, still
 * send it, for a shell that does not exist, and the server turns it down as it does anything a client sends.
 */
public final class DebugScreens {
    /** Above anything a server hands out ({@code ServerPlayer.nextContainerCounter} wraps at 100). */
    static final int FAKE_ID = 126;

    /** A screen that can be opened with made-up data: the name after {@code /vrphoto screen}, what it shows, and how it is made. */
    public record Entry(String name, String about, Function<Minecraft, Screen> make) {}

    /** In the order the list says them. */
    public static final List<Entry> ENTRIES = List.of(
            new Entry("shell_picker", "the Uplink Seat's list: eleven shells over two pages, ready, out of range, a wreck, an old copy and another dimension",
                    DebugScreens::shellPicker),
            new Entry("monolith", "the Data Monolith with full numbers, a tribute row and a Data Core in the archive", DebugScreens::monolith));

    private DebugScreens() {}

    public static List<String> names() {
        return ENTRIES.stream().map(Entry::name).toList();
    }

    /** Opens the named screen on the next tick, after a chat screen has closed itself: a screen set inside the command would be shut with it. */
    public static void open(String name) {
        Minecraft mc = Minecraft.getInstance();
        mc.tell(() -> {
            if (mc.player == null || mc.level == null) {
                say(mc, "Not in a world");
                return;
            }
            Optional<Entry> found = ENTRIES.stream().filter(entry -> entry.name().equals(name)).findFirst();
            if (found.isEmpty()) {
                say(mc, "No screen called " + name + ": " + String.join(", ", names()));
                return;
            }
            mc.setScreen(found.get().make().apply(mc));
        });
    }

    /** Every name, with what it shows, in chat and the log. */
    public static void list() {
        Minecraft mc = Minecraft.getInstance();
        mc.tell(() -> {
            for (Entry entry : ENTRIES) {
                say(mc, entry.name() + ": " + entry.about());
            }
        });
    }

    private static void say(Minecraft mc, String line) {
        mc.gui.getChat().addMessage(Component.literal(line));
        VoidReclaimer.LOGGER.info("[screen] {}", line);
    }

    /** Eleven shells, so the second page and its Next button show, one of each status and one in another dimension. */
    static List<ShellRow> shellRows() {
        String here = "void_reclaimer:deep_space";
        String earth = "void_reclaimer:ruined_earth";
        List<ShellRow> rows = new ArrayList<>();
        rows.add(row(1, here, 42, ShellRow.READY, 0.92f));
        rows.add(row(2, here, 1840, ShellRow.READY, 0.35f));
        rows.add(row(3, here, 9120, ShellRow.OUT_OF_RANGE, 0f));
        rows.add(row(4, here, 310, ShellRow.WRECK, 0f));
        rows.add(row(5, here, 126500, ShellRow.OLD_COPY, 0f));
        rows.add(row(6, earth, -1, ShellRow.READY, 0.6f));
        rows.add(row(7, earth, -1, ShellRow.OUT_OF_RANGE, 0f));
        for (int number = 8; number <= 11; number++) {
            rows.add(row(number, here, number * 130, ShellRow.READY, 0.5f));
        }
        return rows;
    }

    private static ShellRow row(int number, String dimension, double distance, String status, float strength) {
        return new ShellRow(new UUID(0xD3B06L, number), number, dimension, distance, status, strength);
    }

    private static Screen shellPicker(Minecraft mc) {
        // No seat, so the picker does not close itself when the player is far from one.
        return new ShellPickerScreen(new ShellListPayload(Optional.empty(), shellRows()));
    }

    /** The numbers of a Monolith as the menu's client side holds them, with the widest text each line can say. */
    static final int[][] MONOLITH_NUMBERS = {
            {MonolithMenu.POWER, 100}, {MonolithMenu.TRUST, 100}, {MonolithMenu.HOUSES, 12}, {MonolithMenu.HOUSES_ALLOWED, 16},
            {MonolithMenu.VILLAGERS, 24}, {MonolithMenu.SHIELD_READY, 1}, {MonolithMenu.ARCHIVE_PERCENT, 100},
            {MonolithMenu.ARCHIVE_STATE, Archives.State.DECODING.ordinal()}, {MonolithMenu.LOGS_READ, 12}, {MonolithMenu.LOGS_ALL, 24},
            {MonolithMenu.SHARDS, 12}};

    private static Screen monolith(Minecraft mc) {
        MonolithMenu menu = new MonolithMenu(FAKE_ID, mc.player.getInventory(), atOrigin());
        for (int[] number : MONOLITH_NUMBERS) {
            menu.setData(number[0], number[1]);
        }
        ItemStack[] tributes = {new ItemStack(Items.EMERALD, 64), new ItemStack(ModItems.DATA_SHARD.get(), 12), new ItemStack(Items.BREAD, 16),
                new ItemStack(Items.IRON_INGOT, 32), new ItemStack(Items.WHEAT, 3)};
        for (int slot = 0; slot < tributes.length && slot < MonolithBlockEntity.SLOTS; slot++) {
            menu.getSlot(slot).set(tributes[slot]);
        }
        menu.getSlot(menu.slots.size() - 1).set(new ItemStack(ModItems.DATA_CORE.get()));
        return new MonolithScreen(menu, mc.player.getInventory(), ModBlocks.DATA_MONOLITH.get().getName());
    }

    /** What the server writes after a block's menu opens: where the block is, which a client menu reads and a made-up one does not use. */
    private static FriendlyByteBuf atOrigin() {
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        buffer.writeBlockPos(BlockPos.ZERO);
        return buffer;
    }
}
