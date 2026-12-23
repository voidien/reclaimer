package com.voidreclaimer.hull;

import com.voidreclaimer.body.MayBuild;
import com.voidreclaimer.flight.FlightSneakUse;
import com.voidreclaimer.registry.ModDataComponents;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The Plate Carver (the owner's answers of 2026-12-22: 128 flat pieces, cut pieces come back). A click cuts pieces out of a whole block, as many
 * as its brush takes ({@link CarveBrush}, picked on the shape wheel's key); a sneaking click fills pieces in, of the block in the other hand or
 * the one it used last. Pieces are kept in the tool ({@link CarverPieces}): 128 of one block are that block again and go to the player, and a
 * fill that is short takes a block apart. So nothing is lost or made. In creative it costs and gives nothing. Set to copy, a click remembers a
 * carved block; set to stamp, a click cuts a plain block to that, and a sneaking one builds it whole of the same blocks. It remembers several,
 * and the wheel picks the one it stamps ({@link CarvePatterns}).
 *
 * <p>It acts before the item's plain use: around that one the game writes down every block that changes, and a mod that refuses the change has
 * the blocks put back, but not what went into and out of the inventory.
 */
public final class PlateCarverItem extends Item {
    /** How many kinds of piece its tooltip lists. */
    private static final int LISTED = 6;

    public PlateCarverItem(Properties properties) {
        super(properties);
    }

    /** The carver {@code player}'s click uses: the one in the main hand, or in the other while the main one holds no block, which a click would place; empty for none. */
    public static ItemStack held(Player player) {
        ItemStack main = player.getMainHandItem();
        ItemStack used = main.getItem() instanceof PlateCarverItem || main.getItem() instanceof BlockItem ? main : player.getOffhandItem();
        return used.getItem() instanceof PlateCarverItem ? used : ItemStack.EMPTY;
    }

    public static CarveBrush brush(ItemStack carver) {
        return carver.getOrDefault(ModDataComponents.CARVE_BRUSH.get(), CarveBrush.PIECE);
    }

    public static CarverPieces pieces(ItemStack carver) {
        return carver.getOrDefault(ModDataComponents.CARVER_PIECES.get(), CarverPieces.NONE);
    }

    public static CarvePatterns patterns(ItemStack carver) {
        return carver.getOrDefault(ModDataComponents.CARVE_PATTERN.get(), CarvePatterns.NONE);
    }

    public static void remember(ItemStack carver, CarvePatterns patterns) {
        carver.set(ModDataComponents.CARVE_PATTERN.get(), patterns.size() == 0 ? null : patterns);
    }

    /** What {@code player}'s click at {@code hit} would cut or fill with {@code carver}; null for nothing. */
    @Nullable
    public static Carver.Places places(Player player, ItemStack carver, BlockHitResult hit) {
        boolean filling = FlightSneakUse.sneaking(player);
        CarveBrush brush = brush(carver);
        if (brush == CarveBrush.COPY || brush == CarveBrush.STAMP) {
            CarvePattern pattern = brush == CarveBrush.COPY ? null : patterns(carver).now();
            return pattern == null ? null : Carver.stamp(player, hit, pattern, filling);
        }
        return filling ? Carver.fill(player, hit, brush) : Carver.cut(player, hit, brush);
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        Player player = context.getPlayer();
        BlockHitResult hit = new BlockHitResult(context.getClickLocation(), context.getClickedFace(), context.getClickedPos(), context.isInside());
        if (player == null || !MayBuild.at(player, context.getLevel(), hit.getBlockPos())) {
            return InteractionResult.PASS;
        }
        if (brush(stack) == CarveBrush.COPY && copy(player, stack, hit)) {
            return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
        }
        Carver.Places places = places(player, stack, hit);
        if (FlightSneakUse.sneaking(player)) {
            // Never on to the other hand, whose block would go in whole.
            return places != null && MayBuild.at(player, context.getLevel(), places.pos()) && fill(player, stack, context.getHand(), hit, places) ? InteractionResult.sidedSuccess(context.getLevel().isClientSide)
                    : InteractionResult.FAIL;
        }
        if (places == null) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer by && context.getLevel() instanceof ServerLevel level) {
            SoundType sound = level.getBlockState(places.pos()).getSoundType(level, places.pos(), player);
            Map<ResourceLocation, Integer> cut = Carver.cut(level, by, places);
            if (cut == null) {
                return InteractionResult.FAIL;
            }
            if (!player.hasInfiniteMaterials()) {
                cut.forEach((block, count) -> take(by, stack, block, count));
            }
            level.playSound(null, places.pos(), sound.getBreakSound(), SoundSource.BLOCKS, (sound.getVolume() + 1f) / 4f, sound.getPitch() * 1.4f);
        }
        return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
    }

    /** Remembers the carved block at {@code hit}, and sets the carver to stamp it. Returns whether there is one. */
    private static boolean copy(Player player, ItemStack carver, BlockHitResult hit) {
        CarvePattern seen = Carver.copy(player, hit);
        if (seen != null && player instanceof ServerPlayer) {
            CarvePatterns had = patterns(carver);
            remember(carver, had.with(seen));
            carver.set(ModDataComponents.CARVE_BRUSH.get(), CarveBrush.STAMP);
            say(player, had.fullFor(seen) ? Component.translatable("message.void_reclaimer.plate_carver.copied_full", CarvePatterns.MOST)
                    : Component.translatable("message.void_reclaimer.plate_carver.copied"));
        }
        return seen != null;
    }

    /** A block it can't cut that does nothing else at a click either: says so, and never on to the other hand. */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (context.getPlayer() != null) {
            CarveBrush brush = brush(context.getItemInHand());
            say(context.getPlayer(), brush == CarveBrush.COPY || brush == CarveBrush.STAMP && patterns(context.getItemInHand()).now() == null
                    ? Component.translatable("message.void_reclaimer.plate_carver.copy_first")
                    : Component.translatable("message.void_reclaimer.plate_carver.not_this", context.getLevel().getBlockState(context.getClickedPos()).getBlock().getName()));
        }
        return InteractionResult.FAIL;
    }

    private static void say(Player player, Component what) {
        if (player instanceof ServerPlayer) {
            player.displayClientMessage(what, true);
        }
    }

    private static boolean fill(Player player, ItemStack carver, InteractionHand hand, BlockHitResult hit, Carver.Places places) {
        InteractionHand other = hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        Carving now = brush(carver) == CarveBrush.STAMP ? stamped(player, carver, places) : withBeside(player, carver, other, hit, places);
        if (now == null) {
            return false;
        }
        Map<ResourceLocation, Integer> need = Carver.count(now, places.places());
        CarverPieces left = pieces(carver);
        List<ItemStack> whole = new ArrayList<>();
        for (Map.Entry<ResourceLocation, Integer> each : need.entrySet()) {
            Block block = BuiltInRegistries.BLOCK.get(each.getKey());
            int has = left.of(each.getKey());
            if (has < each.getValue()) {
                ItemStack spare = spare(player, player.getItemInHand(other), block);
                if (!player.hasInfiniteMaterials() && spare.isEmpty()) {
                    say(player, Component.translatable("message.void_reclaimer.plate_carver.short", each.getValue(), block.getName(), has));
                    return false;
                }
                whole.add(spare);
            }
            left = left.with(each.getKey(), (has < each.getValue() ? Carving.PIECES : 0) - each.getValue());
        }
        if (!Carver.room(player.level(), places, now)) {
            say(player, Component.translatable("message.void_reclaimer.plate_carver.in_the_way"));
            return false;
        }
        if (player instanceof ServerPlayer by) {
            if (!Carver.fill(by.serverLevel(), by, places, now)) {
                return false;
            }
            if (!player.hasInfiniteMaterials()) {
                whole.forEach(stack -> stack.shrink(1));
                carver.set(ModDataComponents.CARVER_PIECES.get(), left);
            }
            SoundType sound = player.level().getBlockState(places.pos()).getSoundType(player.level(), places.pos(), player);
            player.level().playSound(null, places.pos(), sound.getPlaceSound(), SoundSource.BLOCKS, (sound.getVolume() + 1f) / 3f, sound.getPitch() * 1.1f);
        }
        return true;
    }

    /** The block at {@code places} filled with the block in the other hand, or the one used last; null, and says why, when that can't be. */
    @Nullable
    private static Carving withBeside(Player player, ItemStack carver, InteractionHand other, BlockHitResult hit, Carver.Places places) {
        Block block = player.getItemInHand(other).getItem() instanceof BlockItem item ? item.getBlock()
                : pieces(carver).last().flatMap(BuiltInRegistries.BLOCK::getOptional).orElse(null);
        if (block == null || block.asItem() == Items.AIR) {
            say(player, Component.translatable("message.void_reclaimer.plate_carver.no_block"));
            return null;
        }
        BlockState placed = block.getStateForPlacement(new BlockPlaceContext(player, other, new ItemStack(block), hit));
        BlockState with = placed == null ? block.defaultBlockState() : placed;
        if (!Carver.solid(player.level(), places.pos(), with)) {
            say(player, Component.translatable("message.void_reclaimer.plate_carver.not_whole", block.getName()));
            return null;
        }
        return Carver.filled(places, with);
    }

    /** The remembered block; null, and says why, when a block it has pieces of is one that no longer is, or can't be cut into pieces. */
    @Nullable
    private static Carving stamped(Player player, ItemStack carver, Carver.Places places) {
        Carving carving = patterns(carver).now().carving();
        for (Carving.Material each : carving.materials()) {
            if (each.state() == null || !Carver.solid(player.level(), places.pos(), each.state())) {
                say(player, Component.translatable("message.void_reclaimer.plate_carver.not_whole",
                        each.state() == null ? Component.literal(each.id().toString()) : each.state().getBlock().getName()));
                return null;
            }
        }
        return carving;
    }

    /** A stack of {@code block}, as it is made, that a fill may take one of: the other hand's first; empty for none. One with a name or a content is somebody's own. */
    private static ItemStack spare(Player player, ItemStack beside, Block block) {
        ItemStack plain = new ItemStack(block);
        if (ItemStack.isSameItemSameComponents(beside, plain)) {
            return beside;
        }
        return player.getInventory().items.stream().filter(stack -> ItemStack.isSameItemSameComponents(stack, plain)).findFirst().orElse(ItemStack.EMPTY);
    }

    /** Puts {@code count} pieces of {@code block} in {@code carver}; as many as make whole blocks go to {@code player} as those. */
    private static void take(ServerPlayer player, ItemStack carver, ResourceLocation block, int count) {
        CarverPieces now = pieces(carver).with(block, count);
        Item item = BuiltInRegistries.BLOCK.getOptional(block).map(Block::asItem).orElse(Items.AIR);
        int whole = item == Items.AIR ? 0 : now.of(block) / Carving.PIECES;
        carver.set(ModDataComponents.CARVER_PIECES.get(), now.with(block, -whole * Carving.PIECES));
        if (whole > 0) {
            player.getInventory().placeItemBackInInventory(new ItemStack(item, whole));
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        super.appendHoverText(stack, context, lines, flag);
        lines.add(Component.translatable("tooltip.void_reclaimer.plate_carver").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("tooltip.void_reclaimer.plate_carver.fill").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("tooltip.void_reclaimer.plate_carver.brush", Component.translatable(brush(stack).nameKey()).withStyle(ChatFormatting.AQUA),
                Component.keybind("key.void_reclaimer.shape_wheel")).withStyle(ChatFormatting.GRAY));
        if (patterns(stack).size() > 0) {
            lines.add(Component.translatable("tooltip.void_reclaimer.plate_carver.patterns", patterns(stack).size(), CarvePatterns.MOST).withStyle(ChatFormatting.GRAY));
        }
        List<Map.Entry<ResourceLocation, Integer>> most = pieces(stack).pieces().entrySet().stream()
                .sorted(Map.Entry.<ResourceLocation, Integer>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey())).toList();
        for (Map.Entry<ResourceLocation, Integer> each : most.subList(0, Math.min(LISTED, most.size()))) {
            Component name = BuiltInRegistries.BLOCK.getOptional(each.getKey()).<Component>map(Block::getName).orElseGet(() -> Component.literal(each.getKey().toString()));
            lines.add(Component.translatable("tooltip.void_reclaimer.plate_carver.pieces", name, each.getValue(), Carving.PIECES).withStyle(ChatFormatting.DARK_AQUA));
        }
        if (most.size() > LISTED) {
            lines.add(Component.translatable("tooltip.void_reclaimer.plate_carver.more", most.size() - LISTED).withStyle(ChatFormatting.DARK_AQUA));
        }
    }
}
