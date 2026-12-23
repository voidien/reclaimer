package com.voidreclaimer.body.runner;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.RunnerStats;
import com.voidreclaimer.api.event.RunnerTripEvent;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.earth.FormerShips;
import com.voidreclaimer.energy.Energy;
import com.voidreclaimer.fabricator.FabricatorBlockEntity;
import com.voidreclaimer.fabricator.StorageLinks;
import com.voidreclaimer.fabricator.StoredContainer;
import com.voidreclaimer.helper.HelperLinks;
import com.voidreclaimer.helper.ShipLink;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.ship.Ships;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Flies the bot of a body's Runner ({@link RunnerStats}): out with a stack the "Send home" filter lets go, or with empty hooks, and back with
 * one the "Bring" filter asks for. It goes only where a Helper Drone would, and loads no chunk.
 *
 * <p>A stack on its way is in the pack's {@link RunnerTrip} and nowhere else. It gets there, and leaves, in the same tick as the other
 * holder gives it up or takes it, and it stays there whatever becomes of the trip: a body that is left, dies or changes dimension puts it
 * back in its inventory ({@link #settle}), and what has no room there waits on the bot's hooks, inside the pack.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class Runners {
    /** Ticks between looks for something to do, and between tries to unload a stack that had no room. */
    static final int LOOK_TICKS = 40;
    /** How far round its home the blocks must be loaded, so that no container there reaches into a chunk that is not. */
    private static final int LOADED_ROUND = 2;

    private Runners() {}

    /** A body's Runner: the first socket whose section is one. {@code pack} is the body's own stack: read only. */
    public record Fitted(String socket, ItemStack pack, RunnerStats stats) {}

    /** The Runner fitted on {@code body}, or null. */
    @Nullable
    public static Fitted fitted(BodyData body) {
        for (Map.Entry<String, ItemStack> section : body.sections().entrySet()) {
            RunnerStats stats = section.getValue().get(ModDataComponents.RUNNER.get());
            if (stats != null) {
                return new Fitted(section.getKey(), section.getValue(), stats);
            }
        }
        return null;
    }

    public static RunnerFilters filters(ItemStack pack) {
        return pack.getOrDefault(ModDataComponents.RUNNER_FILTERS.get(), RunnerFilters.NONE);
    }

    @Nullable
    public static RunnerTrip trip(ItemStack pack) {
        return pack.get(ModDataComponents.RUNNER_TRIP.get());
    }

    public static HelperLinks links(ItemStack pack) {
        return pack.getOrDefault(ModDataComponents.HELPER_LINKS.get(), HelperLinks.EMPTY);
    }

    /** What the last look found, for the screen. */
    public static RunnerStatus status(ServerPlayer player) {
        return player.getData(ModAttachments.RUNNER_STATUS);
    }

    /** How far a Runner flies from its body, in blocks: as far as a Helper Drone from its owner. */
    public static double range() {
        return Config.HELPER_OWNER_RANGE.get();
    }

    // ---- the trip -----------------------------------------------------------------------------------------

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.isAlive() && !player.isSpectator()) {
            tick(player);
        }
    }

    /** A trip does not outlast a logout or a crash: whoever comes back has the bot, and what it carried. */
    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            settle(player);
        }
    }

    private static void tick(ServerPlayer player) {
        Fitted fitted = fitted(Bodies.data(player));
        if (fitted == null) {
            return;
        }
        long now = player.level().getGameTime();
        RunnerTrip trip = trip(fitted.pack());
        boolean looks = (now + player.getId()) % LOOK_TICKS == 0;
        if (trip == null) {
            if (looks) {
                look(player, fitted);
            }
        } else if (!trip.flying()) {
            if (looks) {
                unload(player, fitted, trip, false);
            }
        } else if (!trip.dimension().equals(player.level().dimension()) || now < trip.left()) {
            unload(player, fitted, trip, true);
        } else if (now >= trip.arrives()) {
            if (trip.leg() == RunnerTrip.Leg.OUT) {
                atHome(player, fitted, trip);
            } else {
                unload(player, fitted, trip, false);
            }
        }
    }

    /**
     * Has the bot back in its cradle at once, what it carried in the inventory, as far as there is room; the rest stays on its hooks, in
     * the pack. Called before a body is left or its pack comes off, so that nothing waits on a trip nobody flies.
     */
    public static void settle(ServerPlayer player) {
        Fitted fitted = fitted(Bodies.data(player));
        RunnerTrip trip = fitted == null ? null : trip(fitted.pack());
        if (trip != null) {
            unload(player, fitted, trip, trip.flying());
        }
    }

    /** The bot is in its cradle: what it carries goes in the inventory, and what has no room stays with it. */
    private static void unload(ServerPlayer player, Fitted fitted, RunnerTrip trip, boolean cutShort) {
        ItemStack carried = trip.carried();
        ItemStack left = RunnerPockets.put(player.getInventory(), carried);
        if (trip.flying() || left.getCount() != carried.getCount()) {
            setTrip(player, fitted.socket(), left.isEmpty() ? null : trip.held(left));
        }
        report(player, left.isEmpty() ? RunnerStatus.READY : RunnerStatus.NO_ROOM_BODY);
        if (trip.flying()) {
            ItemStack brought = carried.copyWithCount(carried.getCount() - left.getCount());
            // The pack as it is now: the one from before still has the stack that has just been handed over.
            NeoForge.EVENT_BUS.post(new RunnerTripEvent.End(player, Bodies.data(player).section(fitted.socket()), trip.home(), brought, left, cutShort));
        }
    }

    /**
     * The bot is at its home. What it carries goes where the storage's own sorting has a place for it, and what is left comes back; with
     * empty hooks it takes what the body is short of. A home that has gone, or is not loaded, sends it back as it came.
     */
    private static void atHome(ServerPlayer player, Fitted fitted, RunnerTrip trip) {
        ServerLevel level = player.serverLevel();
        BlockPos home = trip.home();
        boolean there = reach(player, links(fitted.pack()), false) == RunnerStatus.READY;
        HandOver put = null;
        boolean written = false;
        if (there && trip.loaded()) {
            HandOver over = HandOver.of(StorageLinks.containers(level, home), trip.carried());
            int[] left = {trip.carried().getCount()};
            StorageLinks.put(level, home, trip.carried(), rest -> {
                left[0] = rest.getCount();
                setTrip(player, fitted.socket(), trip.carrying(rest));
            });
            if (left[0] < trip.carried().getCount()) {
                put = over;
                // Before anything is taken: until the player is written, what was put is in both files, and never in none.
                written = over.write(level);
            }
        }
        HandOver taken = turnBack(player, home, there);
        HandOver.finish(level, player, put, written, taken);
    }

    /** Sends the bot back from {@code home}, with what the body is short of if its hooks are empty. What it took, or null for nothing. */
    @Nullable
    private static HandOver turnBack(ServerPlayer player, BlockPos home, boolean there) {
        // Read again: whoever heard of the put may have changed the body.
        Fitted now = fitted(Bodies.data(player));
        RunnerTrip at = now == null ? null : trip(now.pack());
        if (at == null) {
            return null;
        }
        ServerLevel level = player.serverLevel();
        Vec3 spot = spot(level, home);
        Vec3 from = spot != null ? spot : at.from();
        long time = level.getGameTime();
        RunnerTrip back = new RunnerTrip(RunnerTrip.Leg.BACK, at.carried(), at.dimension(), home, from, time, time + legTicks(from, player));
        if (there && !at.loaded() && player.distanceToSqr(from) <= range() * range()) {
            ItemStack wish = wish(player, home, filters(now.pack())).stack();
            if (!wish.isEmpty()) {
                HandOver over = HandOver.of(StorageLinks.containers(level, home), wish);
                ItemStack taken = StorageLinks.take(level, home, wish, wish.getCount());
                setTrip(player, now.socket(), back.carrying(taken));
                return taken.isEmpty() ? null : over;
            }
        }
        setTrip(player, now.socket(), back);
        return null;
    }

    private static int legTicks(Vec3 place, ServerPlayer player) {
        return RunnerRules.legTicks(place.distanceTo(player.getBoundingBox().getCenter()), Config.HELPER_SPEED.get(), range());
    }

    // ---- looking for work ---------------------------------------------------------------------------------

    /** What a look found to do: the stack to take home from {@code slot}, or none, and why there is nothing. */
    private record Load(int slot, ItemStack stack, RunnerStatus why) {
        static Load none(RunnerStatus why) {
            return new Load(-1, ItemStack.EMPTY, why);
        }
    }

    private static void look(ServerPlayer player, Fitted fitted) {
        RunnerFilters filters = filters(fitted.pack());
        if (filters.isEmpty()) {
            report(player, RunnerStatus.NO_FILTERS);
            return;
        }
        // Its home's ship is a new one on each side of the Atmospheric Portal: the pack keeps the new place.
        HelperLinks moved = FormerShips.follow(player.serverLevel(), links(fitted.pack())).orElse(null);
        if (moved != null) {
            change(player, fitted.socket(), pack -> pack.set(ModDataComponents.HELPER_LINKS.get(), moved));
            fitted = fitted(Bodies.data(player));
        }
        RunnerStatus reach = reach(player, links(fitted.pack()), true);
        if (reach != RunnerStatus.READY) {
            report(player, reach);
            return;
        }
        BlockPos home = links(fitted.pack()).destination().orElseThrow();
        Load send = send(player, home, filters);
        // The storage is looked through for something to fetch only when nothing goes there.
        Load wish = send.stack().isEmpty() ? wish(player, home, filters) : Load.none(RunnerStatus.IDLE);
        if (send.stack().isEmpty() && wish.stack().isEmpty()) {
            report(player, send.why() != RunnerStatus.IDLE ? send.why() : wish.why());
            return;
        }
        float price = fitted.stats().tripEnergy();
        if (!Energy.canPowerSystems(player) || !Energy.isExempt(player) && player.getData(ModAttachments.ENERGY).energy() < price) {
            report(player, RunnerStatus.NO_POWER);
            return;
        }
        if (NeoForge.EVENT_BUS.post(new RunnerTripEvent.Start(player, fitted.pack(), home, send.stack())).isCanceled()) {
            report(player, RunnerStatus.IDLE);
            return;
        }
        leave(player, home, send, price);
    }

    /** The bot leaves. The stack goes from the inventory to its hooks here, unless whoever heard of the trip has moved it. */
    private static void leave(ServerPlayer player, BlockPos home, Load send, float price) {
        Fitted fitted = fitted(Bodies.data(player));
        if (fitted == null || trip(fitted.pack()) != null) {
            return;
        }
        ServerLevel level = player.serverLevel();
        Vec3 from = player.getBoundingBox().getCenter();
        Vec3 spot = spot(level, home);
        if (spot == null) {
            return;
        }
        ItemStack carried = ItemStack.EMPTY;
        if (!send.stack().isEmpty()) {
            ItemStack there = player.getInventory().items.get(send.slot());
            if (!ItemStack.isSameItemSameComponents(there, send.stack()) || there.getCount() < send.stack().getCount()) {
                return;
            }
            carried = there.split(send.stack().getCount());
            player.getInventory().setChanged();
        }
        long now = level.getGameTime();
        setTrip(player, fitted.socket(), new RunnerTrip(RunnerTrip.Leg.OUT, carried, level.dimension(), home, from, now, now + legTicks(spot, player)));
        Energy.consume(player, price);
        report(player, RunnerStatus.READY);
    }

    /** The biggest stack the "Send home" filter lets go and the storage has a place for, no more of it than fits there. */
    private static Load send(ServerPlayer player, BlockPos home, RunnerFilters filters) {
        if (filters.sendHome().isEmpty()) {
            return Load.none(RunnerStatus.IDLE);
        }
        Predicate<ItemStack> goes = RunnerFilters.test(player.level(), filters.sendHome());
        Predicate<ItemStack> stays = RunnerFilters.test(player.level(), filters.bring());
        Inventory inventory = player.getInventory();
        List<Integer> slots = new ArrayList<>();
        for (int slot = RunnerPockets.FIRST; slot < inventory.items.size(); slot++) {
            ItemStack stack = inventory.items.get(slot);
            if (!stack.isEmpty() && goes.test(stack)
                    && RunnerRules.spare(stays.test(stack), RunnerPockets.count(inventory, stack.getItem()), stack.getCount(), stack.getMaxStackSize())) {
                slots.add(slot);
            }
        }
        if (slots.isEmpty()) {
            return Load.none(RunnerStatus.IDLE);
        }
        slots.sort(Comparator.comparingInt(slot -> -inventory.items.get(slot).getCount()));
        int[] fits = StorageLinks.fits(player.level(), home, slots.stream().map(inventory.items::get).toList());
        for (int i = 0; i < fits.length; i++) {
            if (fits[i] > 0) {
                return new Load(slots.get(i), inventory.items.get(slots.get(i)).copyWithCount(fits[i]), RunnerStatus.READY);
            }
        }
        return Load.none(RunnerStatus.of(StorageLinks.refusal(player.level(), home, inventory.items.get(slots.getFirst()))));
    }

    /** What to fetch: of the storage's items the "Bring" filter asks for, the one the body is shortest of, as much as makes one stack and fits. */
    private static Load wish(ServerPlayer player, BlockPos home, RunnerFilters filters) {
        if (filters.bring().isEmpty()) {
            return Load.none(RunnerStatus.IDLE);
        }
        Predicate<ItemStack> asks = RunnerFilters.test(player.level(), filters.bring());
        Inventory inventory = player.getInventory();
        Map<Item, Integer> have = new HashMap<>();
        ItemStack best = ItemStack.EMPTY;
        double bestShare = 1.0;
        boolean noRoom = false;
        int looked = 0;
        for (IItemHandler handler : StorageLinks.around(player.level(), home)) {
            for (int slot = 0; slot < handler.getSlots() && looked < StorageLinks.VIEW_SLOTS; slot++, looked++) {
                ItemStack there = handler.getStackInSlot(slot);
                if (there.isEmpty() || !asks.test(there)) {
                    continue;
                }
                int has = have.computeIfAbsent(there.getItem(), item -> RunnerPockets.count(inventory, item));
                int wanted = RunnerRules.wanted(has, there.getMaxStackSize());
                double share = has / (double) there.getMaxStackSize();
                if (wanted == 0 || share >= bestShare) {
                    continue;
                }
                int room = RunnerPockets.room(inventory, there.copyWithCount(wanted));
                if (room == 0) {
                    noRoom = true;
                    continue;
                }
                best = there.copyWithCount(room);
                bestShare = share;
            }
        }
        return best.isEmpty() ? Load.none(noRoom ? RunnerStatus.NO_ROOM_BODY : RunnerStatus.IDLE) : new Load(-1, best, RunnerStatus.READY);
    }

    // ---- its home -----------------------------------------------------------------------------------------

    /** Whether the bot could work at its home now, else why not. {@code near}: whether the body must be in range too. */
    private static RunnerStatus reach(ServerPlayer player, HelperLinks links, boolean near) {
        ServerLevel level = player.serverLevel();
        BlockPos home = links.destination().orElse(null);
        if (home == null) {
            return RunnerStatus.NO_HOME;
        }
        if (!links.fitDimension(level.dimension())) {
            return RunnerStatus.OTHER_DIMENSION;
        }
        boolean aboard = Ships.inPlots(level, home);
        if (aboard) {
            ServerSubLevel ship = Ships.shipAt(level, home);
            if (ship == null) {
                return RunnerStatus.HOME_NOT_LOADED;
            }
            UUID linked = links.ships().get(home);
            if (!ShipLink.sameShip(linked, ship.getUniqueId())) {
                return RunnerStatus.HOME_GONE;
            }
            if (ShipLink.speed(ship) > Config.HELPER_SHIP_SPEED.get()) {
                return RunnerStatus.HOME_TOO_FAST;
            }
        }
        Vec3 spot = spot(level, home);
        if (spot == null) {
            return RunnerStatus.HOME_NOT_LOADED;
        }
        if (near && player.distanceToSqr(spot) > range() * range()) {
            return RunnerStatus.HOME_FAR;
        }
        // A ship that is here has its whole plot here; the plot chunks beside it that it never used do not exist.
        if (!aboard && !level.hasChunksAt(home.offset(-LOADED_ROUND, 0, -LOADED_ROUND), home.offset(LOADED_ROUND, 0, LOADED_ROUND))) {
            return RunnerStatus.HOME_NOT_LOADED;
        }
        return level.getBlockEntity(home) instanceof FabricatorBlockEntity ? RunnerStatus.READY : RunnerStatus.HOME_GONE;
    }

    /** Where in the world the bot works at its home: over the block, where its ship has it now. Null while that ship is not here. */
    @Nullable
    public static Vec3 spot(Level level, BlockPos home) {
        return Ships.inWorld(level, home, Vec3.atCenterOf(home).add(0.0, 1.0, 0.0));
    }

    // ---- the pack -----------------------------------------------------------------------------------------

    private static void setTrip(ServerPlayer player, String socket, @Nullable RunnerTrip trip) {
        change(player, socket, pack -> {
            if (trip == null) {
                pack.remove(ModDataComponents.RUNNER_TRIP.get());
            } else {
                pack.set(ModDataComponents.RUNNER_TRIP.get(), trip);
            }
        });
    }

    /** Changes the filter in {@code slot}. False, with nothing changed, when the body has no Runner in {@code socket} any more. */
    static boolean setFilter(ServerPlayer player, String socket, int slot, ItemStack filter) {
        if (!Bodies.data(player).section(socket).has(ModDataComponents.RUNNER.get())) {
            return false;
        }
        change(player, socket, pack -> pack.set(ModDataComponents.RUNNER_FILTERS.get(), filters(pack).with(slot, filter)));
        return true;
    }

    private static void change(ServerPlayer player, String socket, Consumer<ItemStack> edit) {
        BodyData body = Bodies.data(player);
        ItemStack pack = body.section(socket);
        edit.accept(pack);
        Bodies.store(player, body.withSection(socket, pack));
    }

    /** Keeps what a look found, and says it once when the bot stops being able to work ({@link RunnerStatus#told}). */
    private static void report(ServerPlayer player, RunnerStatus status) {
        if (status == player.getData(ModAttachments.RUNNER_STATUS)) {
            return;
        }
        player.setData(ModAttachments.RUNNER_STATUS, status);
        RunnerStatus told = player.getData(ModAttachments.RUNNER_TOLD);
        RunnerStatus now = status.told(told);
        player.setData(ModAttachments.RUNNER_TOLD, now);
        if (status.blocked() && now != told) {
            player.displayClientMessage(Component.translatable("message.void_reclaimer.runner.says", text(status)).withStyle(ChatFormatting.GOLD), true);
        }
    }

    /** What {@code status} says, on the action bar and in the pack's screen. */
    public static Component text(RunnerStatus status) {
        return status == RunnerStatus.HOME_FAR ? Component.translatable(status.key(), Math.round(range())) : Component.translatable(status.key());
    }
}
