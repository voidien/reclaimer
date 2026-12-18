package com.voidreclaimer.debug;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.Blueprint;
import com.voidreclaimer.registry.KeepsUnread;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.ModItems;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * {@code /void_reclaimer debug unreadable give <block> [key]} and {@code debug unreadable give blueprint} (backlog items
 * n1130y-debug-unreadable-give and n1201d-blueprint-gone-test-item): hand the player an item exactly as a removed mod would leave one, so the
 * kept-unread and gone-part flows can be looked at in a client in one command. The block's item carries, in
 * {@link ModDataComponents#KEPT_UNREAD}, one gone mod's stack under one of its lists ({@code SavedStacks.carryUnread}'s shape), or under a
 * key no list of it names; the Body Blueprint is the player's own body's design ({@link Blueprint#of}, as Save does) with a part no loaded mod
 * registers in a section and in a sensor mount. No save format of its own: what it gives is what the real flows write.
 */
public final class UnreadableGive {
    /** The gone mod's parts of the Blueprint: a section and a sensor. */
    public static final ResourceLocation GONE_SECTION = ResourceLocation.fromNamespaceAndPath("gone_mod", "claw_arm");
    public static final ResourceLocation GONE_SENSOR = ResourceLocation.fromNamespaceAndPath("gone_mod", "lidar");
    /** The key suggested beside a block's own lists: one no block lists, as a later version's or an addon's would be. */
    public static final String OTHER_KEY = "kept_by_a_later_version";

    private UnreadableGive() {
    }

    /** The keys of the lists {@code block} keeps, in its order; empty for a block that keeps none ({@link KeepsUnread}). */
    public static List<String> keysOf(Block block) {
        if (!(block instanceof EntityBlock entityBlock)) {
            return List.of();
        }
        for (BlockState state : block.getStateDefinition().getPossibleStates()) {
            if (entityBlock.newBlockEntity(BlockPos.ZERO, state) instanceof KeepsUnread keeps) {
                return keeps.keptLists().stream().map(KeepsUnread.KeptList::key).toList();
            }
        }
        return List.of();
    }

    /** Our blocks that keep what they can't read, by id, for the command's suggestions. */
    public static List<String> keepingBlocks() {
        return BuiltInRegistries.BLOCK.entrySet().stream()
                .filter(entry -> entry.getKey().location().getNamespace().equals(VoidReclaimer.MOD_ID) && !keysOf(entry.getValue()).isEmpty())
                .map(entry -> entry.getKey().location().toString()).sorted().toList();
    }

    /** What the item carries: under {@code key}, one entry, a gone mod's item in slot 0, as a broken block's item carries what it kept. */
    public static CompoundTag carried(String key) {
        CompoundTag entry = UnreadReadout.unreadableItem(false);
        entry.putByte("Slot", (byte) 0);
        ListTag list = new ListTag();
        list.add(entry);
        CompoundTag carried = new CompoundTag();
        carried.put(key, list);
        return carried;
    }

    /** The chat line for a block's item given carrying under {@code key}, which {@code keys} (the block's own lists) may or may not name. */
    static String blockLine(String who, String block, String key, List<String> keys) {
        return "Gave " + who + " " + block + " carrying 1 gone_mod:item it can't read, under " + key
                + (keys.contains(key) ? " (one of its lists: set down, it keeps it)" : " (a key no list of it names: set down, it leaves it untaken)");
    }

    /**
     * {@code body}'s design ({@link Blueprint#of}) with {@link #GONE_SECTION} in its first socket that is not the core's (none for a body of a
     * core alone) and {@link #GONE_SENSOR} in the core socket's first sensor mount, as a design saved before their mod was removed reads.
     */
    public static Blueprint withGoneParts(BodyData body) {
        Blueprint design = Blueprint.of(body);
        Map<String, ResourceLocation> sections = new LinkedHashMap<>(design.sections());
        sections.keySet().stream().filter(socket -> !socket.equals(design.coreSocket())).findFirst()
                .ifPresent(socket -> sections.put(socket, GONE_SECTION));
        Map<BodyData.Mount, ResourceLocation> modules = new LinkedHashMap<>(design.modules());
        modules.put(new BodyData.Mount(design.coreSocket(), ModuleKind.SENSOR, 0), GONE_SENSOR);
        return new Blueprint(design.coreSocket(), sections, modules, design.cosmetics());
    }

    /** The parts of {@code design} named for the chat line, by socket or mount, those of the gone mod only. */
    static String goneNames(Blueprint design) {
        List<String> names = new ArrayList<>();
        design.sections().forEach((socket, id) -> {
            if (id.getNamespace().equals("gone_mod")) {
                names.add("socket " + socket + " " + id);
            }
        });
        design.modules().forEach((mount, id) -> {
            if (id.getNamespace().equals("gone_mod")) {
                names.add(mount.kind().getSerializedName() + " " + mount.index() + " on " + mount.socket() + " " + id);
            }
        });
        return names.size() + " part(s) no loaded mod registers: " + String.join(", ", names);
    }

    public static int block(CommandSourceStack source, ServerPlayer player, ResourceLocation id, @Nullable String key) {
        Optional<Block> block = BuiltInRegistries.BLOCK.getOptional(id);
        List<String> keys = block.map(UnreadableGive::keysOf).orElse(List.of());
        if (keys.isEmpty()) {
            source.sendFailure(Component.literal(id + " is not a block that keeps what it can't read"));
            return 0;
        }
        String under = key == null ? keys.get(0) : key;
        ItemStack stack = new ItemStack(block.get());
        stack.set(ModDataComponents.KEPT_UNREAD.get(), CustomData.of(carried(under)));
        hand(player, stack);
        String line = blockLine(player.getGameProfile().getName(), id.toString(), under, keys);
        source.sendSuccess(() -> Component.literal(line), false);
        return 1;
    }

    public static int blueprint(CommandSourceStack source, ServerPlayer player) {
        Blueprint design = withGoneParts(Bodies.data(player));
        ItemStack stack = new ItemStack(ModItems.BODY_BLUEPRINT.get());
        stack.set(ModDataComponents.BLUEPRINT.get(), design);
        hand(player, stack);
        String line = "Gave " + player.getGameProfile().getName() + " a Body Blueprint of their body with " + goneNames(design);
        source.sendSuccess(() -> Component.literal(line), false);
        return 1;
    }

    /** Into the main hand when it is empty, so {@code debug unreadable hand} reads it at once; else the inventory; else dropped at the feet. */
    private static void hand(ServerPlayer player, ItemStack stack) {
        if (player.getMainHandItem().isEmpty()) {
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack);
        } else if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
    }
}
