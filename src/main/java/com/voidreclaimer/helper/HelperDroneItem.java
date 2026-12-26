package com.voidreclaimer.helper;

import com.simibubi.create.content.kinetics.deployer.DeployerFakePlayer;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModDataComponents;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;

/**
 * The Helper Drone as an item. Sneak-use on an inventory block sets the drone's source, then its destination (a third
 * sneak-use on an inventory starts over with a new source, and the source used again is only the source: a drone never ferries from a block
 * to itself); a block that holds fluid or dust links the same way, except that a
 * Dust Tank on a drone with no source is a collector's tank first, and becomes a ferry's source when a second tank is used
 * after it ({@link #ferryFromTank}); sneak-use on asteroid rock sets a mine point instead of a source; sneak-use in the air sets a collect point where the player stands (the drone brings cloud dust to its owner).
 * Use on a block or in the air puts the drone down there with those links.
 */
public class HelperDroneItem extends Item {
    /** How far ahead a drone is released into empty space. */
    public static final double AHEAD = 3.0;

    public HelperDroneItem(Properties properties) {
        super(properties);
    }

    public static HelperLinks links(ItemStack stack) {
        return stack.getOrDefault(ModDataComponents.HELPER_LINKS.get(), HelperLinks.EMPTY);
    }

    /** The battery of a drone in item form, as a share of full. */
    public static float battery(ItemStack stack) {
        return stack.getOrDefault(ModDataComponents.HELPER_BATTERY.get(), 1f);
    }

    /** The dust the item's drone still holds in its tank; none on a new item. */
    public static com.voidreclaimer.dust.DustData tank(ItemStack stack) {
        return stack.getOrDefault(ModDataComponents.HELPER_TANK.get(), com.voidreclaimer.dust.DustData.EMPTY);
    }

    /** The last sneak-use a player linked with: on which block, when, and the links the item had after it. */
    private record Linked(BlockPos pos, long tick, HelperLinks links) {}

    /** Each player's {@link Linked}. Side: server. Weak, so a player who left drops out. */
    private static final java.util.Map<Player, Linked> LAST_LINKED = new com.google.common.collect.MapMaker().weakKeys().makeMap();

    /** A use key held down uses the block again every 4 ticks; uses of one block no further apart than this are one press. */
    static final int HELD_TICKS = 8;

    /** Whether a use of {@code pos} at {@code tick} is the same press as {@code last}, held: the same block, just now, the links as it left them. */
    private static boolean stillHeld(@javax.annotation.Nullable Linked last, BlockPos pos, long tick, HelperLinks now) {
        return last != null && last.pos().equals(pos) && tick >= last.tick() && tick - last.tick() <= HELD_TICKS && last.links().equals(now);
    }

    /** When each player last took a drone back into their pack, or used one with that press still held. Side: server, weak as above. */
    private static final java.util.Map<Player, Long> TAKEN_BACK = new com.google.common.collect.MapMaker().weakKeys().makeMap();

    /** {@code player} took a drone back with a sneak-use: until that press ends, it links nothing with the item now in the hand. */
    static void takenBack(Player player) {
        TAKEN_BACK.put(player, player.level().getGameTime());
    }

    /** Whether this use, at {@code tick}, is still the press that took a drone back. */
    private static boolean stillTaking(Player player, long tick) {
        Long last = TAKEN_BACK.get(player);
        if (last == null || tick < last || tick - last > HELD_TICKS) {
            return false;
        }
        TAKEN_BACK.put(player, tick);
        return true;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null || context.getLevel().isClientSide || !com.voidreclaimer.flight.FlightSneakUse.sneaking(player)) {
            return linkOrRelease(context);
        }
        // Held a moment too long, one press on a chest would make it the source and then the destination too, and one on the destination
        // would start the job over with it as the source.
        BlockPos pos = context.getClickedPos().immutable();
        long tick = context.getLevel().getGameTime();
        if (stillTaking(player, tick)) {
            return InteractionResult.CONSUME;
        }
        InteractionResult result = stillHeld(LAST_LINKED.get(player), pos, tick, links(context.getItemInHand())) ? InteractionResult.CONSUME : linkOrRelease(context);
        LAST_LINKED.put(player, new Linked(pos, tick, links(context.getItemInHand())));
        return result;
    }

    private InteractionResult linkOrRelease(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        ItemStack stack = context.getItemInHand();
        BlockPos pos = context.getClickedPos();
        if (player != null && com.voidreclaimer.flight.FlightSneakUse.sneaking(player) && level.getBlockEntity(pos) instanceof ChargingPadBlockEntity
                && player.getOffhandItem().is(com.voidreclaimer.registry.ModTags.STORM_SCANNER_MODULES)) {
            // A Charging Pad with a Storm Scanner in the offhand makes a watch drone (the Watch Drone Calls page, 2026-11-19: no recipe of its
            // own, the scanner sets it): it watches round the pad.
            if (!level.isClientSide) {
                HelperLinks links = links(stack);
                boolean stale = !links.fitDimension(level.dimension());
                stack.set(ModDataComponents.HELPER_LINKS.get(), (stale ? HelperLinks.EMPTY : links).withWatch(pos).madeIn(level.dimension()));
                player.displayClientMessage(Component.translatable("message.void_reclaimer.helper.watch_set", pos.getX(), pos.getY(), pos.getZ()), true);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (player != null && com.voidreclaimer.flight.FlightSneakUse.sneaking(player) && level.getBlockEntity(pos) instanceof ChargingPadBlockEntity) {
            // A Charging Pad makes a repair drone (block wear PR 7): it mends and refills the vessels within helper.homeRange of the pad.
            if (!level.isClientSide) {
                HelperLinks links = links(stack);
                boolean stale = !links.fitDimension(level.dimension());
                stack.set(ModDataComponents.HELPER_LINKS.get(), (stale ? HelperLinks.EMPTY : links).withRepair(pos).madeIn(level.dimension()));
                player.displayClientMessage(Component.translatable("message.void_reclaimer.helper.repair_set", pos.getX(), pos.getY(), pos.getZ(),
                        Math.round(com.voidreclaimer.Config.HELPER_HOME_RANGE.get())), true);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (player != null && com.voidreclaimer.flight.FlightSneakUse.sneaking(player) && !links(stack).source().isPresent() && !links(stack).mining()
                && !ferryFromTank(level, links(stack), pos)
                && level.getCapability(com.voidreclaimer.api.dust.DustSources.BLOCK, pos, null) != null) {
            // A Dust Tank (any block offering dust storage) is where a collector brings its dust instead of to its owner (the owner's answer of
            // 2026-12-21, row n1221b-drone-tank-link), set as a ferry's destination is. A ferry or a miner goes on as before.
            if (!level.isClientSide) {
                HelperLinks links = links(stack);
                boolean stale = !links.fitDimension(level.dimension());
                HelperLinks set = (stale ? HelperLinks.EMPTY : links).withDestination(pos).madeIn(level.dimension());
                stack.set(ModDataComponents.HELPER_LINKS.get(), set);
                player.displayClientMessage(Component.translatable(set.collecting() ? "message.void_reclaimer.helper.tank_set" : "message.void_reclaimer.helper.tank_set_no_point",
                        pos.getX(), pos.getY(), pos.getZ()), true);
                if (stale) {
                    player.displayClientMessage(Component.translatable("message.void_reclaimer.helper.links_dropped"), false);
                }
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (player != null && com.voidreclaimer.flight.FlightSneakUse.sneaking(player)) {
            boolean rock = level.getBlockState(pos).is(ModBlocks.ASTEROID_BLOCKS);
            // Links made in another dimension name other blocks here: a new link starts the job over, and says so.
            HelperLinks links = links(stack);
            boolean stale = !links.fitDimension(level.dimension());
            String refusal = rock ? null : refusal(level, stale ? HelperLinks.EMPTY : links, pos);
            if (refusal != null) {
                if (!level.isClientSide) {
                    player.displayClientMessage(Component.translatable(refusal), true);
                }
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
            if (!level.isClientSide) {
                String key;
                if (rock) {
                    links = new HelperLinks(java.util.Optional.empty(), java.util.Optional.empty(), java.util.Optional.of(pos.immutable()));
                    key = "message.void_reclaimer.helper.mine_set";
                } else if (ferryFromTank(level, links, pos)) {
                    links = new HelperLinks(links.destination(), java.util.Optional.of(pos.immutable()));
                    key = "message.void_reclaimer.helper.destination_set";
                } else if (!stale && fitsDestination(links, pos)) {
                    links = links.withDestination(pos);
                    key = "message.void_reclaimer.helper.destination_set";
                } else {
                    links = new HelperLinks(java.util.Optional.of(pos.immutable()), java.util.Optional.empty());
                    key = "message.void_reclaimer.helper.source_set";
                }
                stack.set(ModDataComponents.HELPER_LINKS.get(), links.madeIn(level.dimension()));
                player.displayClientMessage(Component.translatable(key, pos.getX(), pos.getY(), pos.getZ()), true);
                if (stale) {
                    player.displayClientMessage(Component.translatable("message.void_reclaimer.helper.links_dropped"), false);
                }
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (level instanceof ServerLevel server) {
            release(server, context.getClickLocation().add(0, HelperDrone.HOVER, 0), stack, player);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /**
     * Whether a sneak-use on {@code pos} makes a ferry that takes from the Dust Tank already linked: only that tank is linked (it is a
     * collector's until it has a collect point), and {@code pos} is another block that holds fluid or dust.
     */
    static boolean ferryFromTank(Level level, HelperLinks links, BlockPos pos) {
        BlockPos tank = links.destination().orElse(null);
        return tank != null && !tank.equals(pos) && links.fitDimension(level.dimension())
                && links.source().isEmpty() && !links.mining() && !links.collecting() && !links.repairing() && !links.watching()
                && level.isLoaded(tank) && level.getCapability(com.voidreclaimer.api.dust.DustSources.BLOCK, tank, null) != null
                && Goods.at(level, pos).fluid();
    }

    /** Whether a sneak-use on {@code pos} sets where {@code links}' ferry or miner brings what it takes; else it starts a new ferry, there. */
    private static boolean fitsDestination(HelperLinks links, BlockPos pos) {
        return (links.source().isPresent() || links.mining()) && links.destination().isEmpty() && !links.source().equals(java.util.Optional.of(pos));
    }

    /** Why the block at {@code pos} cannot be linked after {@code links}, as a message's key, or null when it can. */
    @javax.annotation.Nullable
    private static String refusal(Level level, HelperLinks links, BlockPos pos) {
        Goods here = ferryFromTank(level, links, pos) || fitsDestination(links, pos) ? Goods.at(level, pos) : Goods.from(level, pos);
        if (here.none()) {
            return "message.void_reclaimer.helper.not_a_container";
        }
        if (links.destination().isPresent()) {
            return null;
        }
        if (links.mining() && !here.items()) {
            return "message.void_reclaimer.helper.miner_needs_inventory";
        }
        BlockPos source = links.source().orElse(null);
        return source != null && level.isLoaded(source) && !Goods.from(level, source).shares(here) ? "message.void_reclaimer.helper.nothing_shared" : null;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (com.voidreclaimer.flight.FlightSneakUse.sneaking(player)) {
            if (!level.isClientSide && stillTaking(player, level.getGameTime())) {
                // The empty hand that took the drone back holds it now: held on, the press would make a ferry a collector.
                return InteractionResultHolder.consume(stack);
            }
            if (!level.isClientSide) {
                BlockPos here = player.blockPosition();
                HelperLinks links = links(stack);
                // Links from another dimension are simply replaced, a Dust Tank there with them.
                HelperLinks set = tankOnly(level, links.fitDimension(level.dimension()) ? links : HelperLinks.EMPTY).withCollect(here).madeIn(level.dimension());
                stack.set(ModDataComponents.HELPER_LINKS.get(), set);
                player.displayClientMessage(Component.translatable(set.destination().isPresent() ? "message.void_reclaimer.helper.collect_set_tank"
                        : "message.void_reclaimer.helper.collect_set", here.getX(), here.getY(), here.getZ()), true);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
        if (level instanceof ServerLevel server) {
            release(server, player.getEyePosition().add(player.getLookAngle().scale(AHEAD)), stack, player);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    /**
     * Whose a drone released here is (see {@link DroneOwner}). A Create Deployer's fake player reports its placer's UUID when it has one
     * ({@code DeployerFakePlayer.getUUID}), so that is the placer's drone; one with no placer reports Create's shared fallback, and any
     * other fake player has no person behind it, so those drones go to the nearest real player.
     */
    @javax.annotation.Nullable
    static java.util.UUID ownerOf(ServerLevel level, Vec3 where, @javax.annotation.Nullable Player player) {
        if (player == null) {
            return null;
        }
        boolean fake = player instanceof FakePlayer;
        boolean placerKnown = player instanceof DeployerFakePlayer && !DeployerFakePlayer.fallbackID.equals(player.getUUID());
        java.util.UUID nearest = null;
        if (fake && !placerKnown) {
            Player near = level.getNearestPlayer(where.x, where.y, where.z, -1, other -> !(other instanceof FakePlayer) && !other.isSpectator());
            nearest = near == null ? null : near.getUUID();
        }
        return DroneOwner.pick(player.getUUID(), fake, placerKnown, nearest);
    }

    private static void release(ServerLevel level, Vec3 where, ItemStack stack, Player player) {
        if (!links(stack).fitDimension(level.dimension())) {
            // Its links are positions in another dimension: here they name other blocks, so it stays an item until it is linked again here.
            if (player != null) {
                player.displayClientMessage(Component.translatable("message.void_reclaimer.helper.other_dimension"), true);
            }
            return;
        }
        HelperDrone drone = HelperDrone.spawn(level, where, links(stack), ownerOf(level, where, player));
        drone.setBattery(battery(stack));
        drone.setTank(tank(stack));
        net.minecraft.world.item.component.CustomData cargo = stack.get(ModDataComponents.HELPER_CARGO.get());
        if (cargo != null) {
            drone.setCargo(cargo.copyTag());
        }
        net.minecraft.world.item.component.CustomData fluid = stack.get(ModDataComponents.HELPER_FLUID.get());
        if (fluid != null) {
            drone.setFluidTag(fluid.copyTag());
        }
        if (player == null || !player.getAbilities().instabuild) {
            stack.shrink(1);
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.void_reclaimer.helper.battery", Math.round(battery(stack) * 100f)).withStyle(ChatFormatting.GRAY));
        float held = tank(stack).total();
        if (held > 0f) {
            tooltip.add(Component.translatable("tooltip.void_reclaimer.helper.tank", String.format(java.util.Locale.ROOT, "%.1f", held)).withStyle(ChatFormatting.GRAY));
        }
        HelperLinks links = links(stack);
        if (links.watching()) {
            tooltip.add(link("tooltip.void_reclaimer.helper.watch", links.watch().orElse(null)));
            return;
        }
        if (links.repairing()) {
            tooltip.add(link("tooltip.void_reclaimer.helper.repair", links.repair().orElse(null)));
            return;
        }
        if (links.collecting()) {
            tooltip.add(link(links.destination().isPresent() ? "tooltip.void_reclaimer.helper.collect_to_tank" : "tooltip.void_reclaimer.helper.collect",
                    links.collect().orElse(null)));
            links.destination().ifPresent(tankAt -> tooltip.add(link("tooltip.void_reclaimer.helper.dust_tank", tankAt)));
            return;
        }
        if (links.mining()) {
            tooltip.add(link("tooltip.void_reclaimer.helper.mine", links.mine().orElse(null)));
        } else {
            tooltip.add(link("tooltip.void_reclaimer.helper.source", links.source().orElse(null)));
        }
        tooltip.add(link("tooltip.void_reclaimer.helper.destination", links.destination().orElse(null)));
    }

    /**
     * The links with a destination kept only if it is a Dust Tank: a ferry's or a miner's chest made a collector would never take its
     * dust. A destination in an unloaded chunk is kept, as it cannot be read without loading the chunk.
     */
    static HelperLinks tankOnly(Level level, HelperLinks links) {
        BlockPos at = links.destination().orElse(null);
        if (at == null || !level.isLoaded(at) || level.getCapability(com.voidreclaimer.api.dust.DustSources.BLOCK, at, null) != null) {
            return links;
        }
        return new HelperLinks(links.source(), Optional.empty(), links.mine(), links.collect(), links.dimension(), links.repair(), links.watch(), links.ships(), links.berths());
    }

    private static Component link(String key, BlockPos pos) {
        Component where = pos == null ? Component.translatable("tooltip.void_reclaimer.helper.none")
                : Component.literal(pos.getX() + " " + pos.getY() + " " + pos.getZ());
        return Component.translatable(key, where).withStyle(ChatFormatting.GRAY);
    }
}
