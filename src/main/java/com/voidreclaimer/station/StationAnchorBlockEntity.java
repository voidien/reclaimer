package com.voidreclaimer.station;

import com.voidreclaimer.Config;
import com.voidreclaimer.registry.ModBlockEntities;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The Station Anchor: the small starter station core of First Structure. Sneak-use assembles the blocks connected to it
 * (up to {@code station.anchorMaxBlocks}) into a station, which is listed and marked on the HUD like any other, with a
 * Replicator speed of {@code station.anchorReplicatorSpeed} nearby, and a share of a Station Core's other perks: half its
 * Helper Drone charging and a quarter of its Uplink Seat perks (the owner's answer of 2026-11-06).
 *
 * <p>It holds its station still on Forge Energy (Station Anchor A2, the owner's answers of 2026-11-05): assembled, switched to hold
 * and with charge, it takes the station's speeds away after every physics step ({@link AnchorHold}), paying for each stop from its
 * reserve by the energy of the motion, and using a small upkeep each tick, more for a station over its block limit. Empty, it lets
 * go and the station drifts; it takes hold again on its own once it has charge. Its chest starts small and grows with the station
 * (the owner's answer of 2026-11-06), open to hoppers and Helper Drones on any face.
 */
public class StationAnchorBlockEntity extends BlockEntity implements StationHeart, com.voidreclaimer.api.control.NamedBlock,
        com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation, com.voidreclaimer.machine.MachineGoggles.Readout,
        com.voidreclaimer.machine.HoldsItems, net.minecraft.world.MenuProvider, PagedChestMenu.Host, com.voidreclaimer.api.link.FarScreenHost,
        com.voidreclaimer.registry.KeepsUnread {
    public static final String DEFAULT_NAME_KEY = "container.void_reclaimer.station_anchor";
    /** With {@code .before} or {@code .after}: an unnamed station's name round its word. */
    public static final String WORD_NAME_KEY = "station.void_reclaimer.name.anchor";

    private UUID id = UUID.randomUUID();
    @Nullable
    private UUID owner;
    /** The players the owner shared the station's HUD marker with. */
    private final StationShares shares = new StationShares();
    /** The station's own name; empty means the default. Set from the item's custom name when placed, or by CC. */
    private String stationName = "";
    private final StationGoggles goggles = new StationGoggles();
    /** Forge Energy in the reserve. */
    private int stored;
    /** The switch: true holds the station while there is charge, false lets it drift. */
    private boolean hold = true;
    /** The station it holds now, by Sable's id; null while it holds none. Saved, so a load tells no one twice. */
    @Nullable
    private UUID held;
    /** Where its station's centre stood when it took hold, for {@code debug anchor}: not saved, so after a load, where it stood then. */
    @Nullable
    private net.minecraft.world.phys.Vec3 tookHoldAt;
    /** Whether its owner has been told the reserve is low, and that it ran out, since it was last above each. */
    private boolean toldLow;
    private boolean toldEmpty;
    /**
     * Where its owner's line in {@link AnchorMissed} was written: the place it stood then; null with no line written. Saved, so a copy
     * that Sable sets down elsewhere (a station assembled, docked, split or set down) finds the line and takes it along (known issue L99).
     */
    @Nullable
    private GlobalPos toldAt;
    /**
     * Its owner was told its hold is losing to a black hole's pull (this Anchor speaks for its station); ready again once a second passes with no
     * stop near it paid in part as the station drifts in. Not saved, as what it is told of is not: after a load it may be told once more.
     */
    private boolean toldLosing;
    /**
     * Whether the reserve held any charge at the last warning look. Not saved: only a reserve seen to fall to nothing has run out, so a
     * new Anchor, or one loaded empty, does not say so.
     */
    private boolean hadCharge;
    /**
     * How long after it loads an Anchor saved holding its station waits for that station when no ship is under it yet (known issue L100),
     * in ticks: an internal grace, not a balance number. Sable makes a station's plot, and so this block entity, in the same call that
     * loads the station, so today the ship is there by the first tick; the grace keeps a station that comes a little later from being
     * read as gone, which would take back its away owner's line and tell addons it let go and took hold again.
     */
    public static final int LOAD_GRACE_TICKS = 100;
    /** The game time it loaded at ({@link #onLoad}); -1 before it has loaded. Not saved: each load starts the grace again. */
    private long loadedAt = -1L;
    /** The game time of its last server tick, -1 before the first. Not saved; for {@link #setDownFacts} (known issue anchor-set-down-holds). */
    private long tickedAt = -1L;
    /** On a client, what the server last said: {@link AnchorRules#state} and the reserve's percent. */
    private int seenState;
    private int seenPercent;
    private int seenHoldCost;
    private boolean seenLosing;
    /** What its own goggles lines came to when last sent ({@link #addMachineLines}), checked once a second. */
    private int shownOwn;
    private final net.neoforged.neoforge.energy.IEnergyStorage energy = new Energy();
    /** The most slots the chest can ever have; how many are open is {@link #chestSlots}. */
    public static final int CHEST_LIMIT = 128;
    /** The key its chest is saved under, and what it kept as saved there is carried under (L134). */
    private static final String CHEST = "chest";
    private final OpenSlots open = new OpenSlots();
    /**
     * The chest. Every slot is always there, so nothing is lost when the station shrinks or the config changes: a closed slot takes
     * nothing in, and gives up what it holds.
     */
    private final net.neoforged.neoforge.items.ItemStackHandler chest = new net.neoforged.neoforge.items.ItemStackHandler(CHEST_LIMIT) {
        @Override
        public boolean isItemValid(int slot, net.minecraft.world.item.ItemStack stack) {
            return slot < chestSlots();
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };
    /**
     * The chest's saved stacks it can't read whole (a gone mod's item or component), kept as saved and written back after the chest's own,
     * never dropped (extensibility rule 9, n1201a-x-machine-unread).
     */
    private java.util.List<CompoundTag> keptChest = java.util.List.of();

    public StationAnchorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.STATION_ANCHOR.get(), pos, state);
    }

    @Override
    public UUID id() {
        return id;
    }

    @Nullable
    public UUID owner() {
        return owner;
    }

    @Override
    public java.util.List<UUID> sharedWith() {
        return owner == null ? java.util.List.of() : shares.players();
    }

    @Override
    public boolean share(UUID player, boolean on) {
        if (owner == null || on && player.equals(owner) || !shares.set(player, on)) {
            return false;
        }
        setChanged();
        return true;
    }

    public void setOwner(@Nullable UUID owner) {
        // A new builder starts with no list: a copy of another player's station is not shared with that player's friends.
        if (!java.util.Objects.equals(owner, this.owner)) {
            shares.load(new net.minecraft.nbt.CompoundTag());
        }
        this.owner = owner;
        setChanged();
    }

    @Override
    public String stationName() {
        return stationName.isBlank() ? StationNames.unnamed(level, id, WORD_NAME_KEY, DEFAULT_NAME_KEY) : stationName;
    }

    public void setStationName(String name) {
        this.stationName = name.strip();
        setChanged();
    }

    /** The station's name ({@link com.voidreclaimer.api.control.NamedBlock}): its own, or its default. */
    @Override
    public String name() {
        return stationName();
    }

    /** Renames the station ({@link com.voidreclaimer.api.control.NamedBlock}); {@code BlockNames} has cleaned it, and empty restores the default. */
    @Override
    public void setName(String name) {
        setStationName(name);
    }

    @Override
    public int maxBlocks() {
        return Config.ANCHOR_MAX_BLOCKS.get();
    }

    @Override
    public double replicatorSpeed() {
        return Config.ANCHOR_REPLICATOR_SPEED.get();
    }

    @Override
    public double droneChargeShare() {
        return Config.ANCHOR_DRONE_CHARGE_SHARE.get();
    }

    @Override
    public double seatShare() {
        return Config.ANCHOR_SEAT_SHARE.get();
    }

    /** The chest, for hoppers, Helper Drones and its screen: slots from {@link #chestSlots} on are closed. */
    public net.neoforged.neoforge.items.ItemStackHandler chest() {
        return chest;
    }

    @Override
    public net.neoforged.neoforge.items.ItemStackHandler inventory() {
        return chest;
    }

    /** Its one list: the chest's entries it can't read, each with its slot, as the chest saves them. */
    @Override
    public java.util.List<com.voidreclaimer.registry.KeepsUnread.KeptList> keptLists() {
        return java.util.List.of(new com.voidreclaimer.registry.KeepsUnread.KeptList(CHEST, entry -> entry, () -> keptChest, list -> keptChest = list));
    }

    /** Emptied (Sable copies it into a ship and clears the old one: the copy has it all), it keeps nothing as saved either. */
    @Override
    public void clearContent() {
        com.voidreclaimer.machine.HoldsItems.super.clearContent();
        keptChest = java.util.List.of();
    }

    /** As it breaks: drops what it kept as saved that can be read now, as its chest drops; the rest stays for its item (L134). */
    void dropKept(net.minecraft.world.level.Level level) {
        keptChest = com.voidreclaimer.registry.SavedStacks.dropKept(level, worldPosition, keptChest, entry -> entry, "A Station Anchor");
    }

    /**
     * How many of the chest's slots are open: it grows with the station (the block count is read at most once in ten seconds, and
     * the answer worked out once a tick).
     */
    public int chestSlots() {
        return open.get(level, () -> {
            int max = Math.min(CHEST_LIMIT, Config.ANCHOR_CHEST_MAX_SLOTS.get());
            return AnchorRules.chestSlots(goggles.blocks(this), Math.min(max, Config.ANCHOR_CHEST_SLOTS.get()), max, Config.ANCHOR_CHEST_BLOCKS_PER_SLOT.get());
        });
    }

    /** One more than the last slot that holds anything, so a screen can reach what a shrunken chest still holds. */
    public int chestFilled() {
        for (int slot = CHEST_LIMIT - 1; slot >= 0; slot--) {
            if (!chest.getStackInSlot(slot).isEmpty()) {
                return slot + 1;
            }
        }
        return 0;
    }

    @Override
    public Component getDisplayName() {
        return Component.literal(stationName());
    }

    /** Its screen; none for a spectator, who hears vanilla's "can't open". */
    @Nullable
    @Override
    public net.minecraft.world.inventory.AbstractContainerMenu createMenu(int id, net.minecraft.world.entity.player.Inventory inventory, net.minecraft.world.entity.player.Player player) {
        return player.isSpectator() ? null : new StationAnchorMenu(id, inventory, this);
    }

    /** Where it is and whether it is opened from afar, for the client's menu: written here, so every way of opening it sends it. */
    @Override
    public void writeClientSideData(net.minecraft.world.inventory.AbstractContainerMenu menu, net.minecraft.network.RegistryFriendlyByteBuf buffer) {
        buffer.writeBlockPos(worldPosition);
        com.voidreclaimer.link.FarMenus.write(menu, buffer);
    }

    /** Forge Energy input; nothing can be taken out. */
    public net.neoforged.neoforge.energy.IEnergyStorage energy() {
        return energy;
    }

    public int storedEnergy() {
        return stored;
    }

    public int energyCapacity() {
        return Config.ANCHOR_FE_BUFFER.get();
    }

    /** The switch: whether it holds its station while it has charge. */
    public boolean holdSwitch() {
        return hold;
    }

    /** Sets the switch: true holds the station while there is charge, false lets it drift. */
    public void setHoldSwitch(boolean hold) {
        if (this.hold != hold) {
            this.hold = hold;
            setChanged();
        }
    }

    /**
     * The station it can hold: the ship it is built into, when an Anchor aboard assembled that ship ({@link AnchorHold#anchored}).
     * Null in the world as plain blocks, and aboard a ship that is not an Anchor's station.
     */
    @Nullable
    private dev.ryanhcode.sable.sublevel.ServerSubLevel station() {
        var ship = isRemoved() ? null : ship();
        return ship != null && level instanceof net.minecraft.server.level.ServerLevel && AnchorHold.anchored(ship) ? ship : null;
    }

    /** Whether it holds its station still right now: switched to hold, with charge, and built into a station (any heart's). */
    public boolean holds() {
        return hold && stored > 0 && station() != null;
    }

    /** Whether it has told the world it holds a station ({@link com.voidreclaimer.api.event.ShipAnchoredEvent}) and not yet that it let go. */
    public boolean holding() {
        return held != null;
    }

    /** What it is doing ({@link AnchorRules#state}): on the server as it is, on a client as it was told. */
    public int state() {
        if (level != null && level.isClientSide()) {
            return seenState;
        }
        return AnchorRules.state(!isRemoved() && ship() != null, station() != null, hold, stored);
    }

    /** Its reserve as a whole percent: on the server as it is, on a client as it was told. */
    public int reservePercent() {
        return level != null && level.isClientSide() ? seenPercent : AnchorRules.percent(stored, energyCapacity());
    }

    /**
     * What holding its station has cost a tick beyond the upkeep of late, as its screen shows it (whole FE, rounded up, {@link
     * StationAnchorMenu#HOLD_COST}): on the server as it is, on a client as it was told.
     */
    public int holdCostShown() {
        return level != null && level.isClientSide() ? seenHoldCost
                : (int) Math.max(0, Math.min(Short.MAX_VALUE, Math.ceil(holdCostPerTick())));
    }

    /** Whether its hold is losing to a black hole's pull ({@link AnchorHold#losingToPull}): on the server as it is, on a client as it was told. */
    public boolean losingShown() {
        if (level != null && level.isClientSide()) {
            return seenLosing;
        }
        if (!(level instanceof net.minecraft.server.level.ServerLevel server) || !hold) {
            return false;
        }
        var ship = station();
        return ship != null && AnchorHold.losingToPull(server, ship);
    }

    /** The goggles' and Jade's line for what holding costs beyond the upkeep (black holes Phase 5), or null when it costs nothing more. */
    @javax.annotation.Nullable
    static Component holdCostLine(int cost) {
        return cost > 0 ? Component.translatable("goggles.void_reclaimer.station_anchor.hold_cost", cost) : null;
    }

    /** One line for the goggles and Jade: what it is doing and how full its reserve is. */
    static Component stateLine(int state, int percent) {
        return Component.translatable("goggles.void_reclaimer.station_anchor.state." + state, percent);
    }

    /**
     * Warns its owner with a toast ({@link com.voidreclaimer.network.NoticePayload}; the owner's answer of 2026-11-12: not in chat), once each: when a holding Anchor's reserve falls under config {@code anchorLowReserve}, with how long
     * it lasts, and when it runs out and the station drifts. Both are ready again once the reserve is back above that share, or
     * the Anchor is switched off or set down. A share of 0 warns of neither. Running out is a reserve seen to fall to nothing: an Anchor
     * that never had charge, as one just assembled, is drifting but has not run out, and says nothing. A third warning, once, from the
     * first Anchor aboard that is switched on ({@link AnchorHold#speaksFor}): its hold is losing to a black hole's pull (a stop within its reach paid only in part as the station
     * drifted in, in the last second), with the black hole's kind and how far the station is outside its inner band; ready again a
     * second after the last such stop, and not silenced by a share of 0.
     */
    private void warn(net.minecraft.server.level.ServerLevel server) {
        followLine(server);
        if (waitsForShip(server)) {
            // Its station has not loaded yet: what it told its owner stands until it has, or the grace is over.
            return;
        }
        boolean assembled = station() != null;
        boolean empty = assembled && hold && stored <= 0;
        boolean ranOut = empty && hadCharge;
        hadCharge = stored > 0;
        boolean low = assembled && hold && stored > 0 && AnchorRules.low(stored, energyCapacity(), Config.ANCHOR_LOW_RESERVE.get());
        boolean wasLow = toldLow;
        boolean wasEmpty = toldEmpty;
        // Losing to a black hole's pull is the station's, not this Anchor's: only the first one aboard that is switched on says so.
        var ship = assembled && hold ? station() : null;
        Component losingLine = ship != null && AnchorHold.speaksFor(server, ship, this) && AnchorHold.losingToPull(server, ship)
                ? losingLine(server, ship) : null;
        boolean losing = losingLine != null;
        if (!assembled || !hold || Config.ANCHOR_LOW_RESERVE.get() <= 0.0 || (!low && !empty)) {
            // Off, or back above the line: ready to warn again, and an owner who was away and has not come back need not hear of it
            // (unless it is still losing to a pull: that keeps its line).
            if ((toldLow || toldEmpty) && !losing && owner != null) {
                eraseLine(server);
            }
            toldLow = false;
            toldEmpty = false;
        } else {
            if (ranOut && !toldEmpty) {
                tellOwner(server, Component.translatable("toast.void_reclaimer.station_anchor.empty"), true);
            } else if (low && !toldLow) {
                int left = Math.max(0, secondsLeft());
                tellOwner(server, Component.translatable("toast.void_reclaimer.station_anchor.low", reservePercent(),
                        Component.translatable("toast.void_reclaimer.station_anchor." + AnchorRules.timeUnit(left), AnchorRules.inUnit(left))), false);
            }
            // Empty stays told while the reserve is low, so a trickle of charge that keeps running out says it once.
            toldLow = true;
            toldEmpty |= ranOut;
        }
        boolean wasLosing = toldLosing;
        if (!losing) {
            // Held again, off or set down: ready to warn again, and an away owner's line goes unless it ran low or out meanwhile.
            if (toldLosing && !toldLow && !toldEmpty && owner != null) {
                eraseLine(server);
            }
            toldLosing = false;
        } else if (!toldLosing) {
            // Losing to a black hole's pull: a stop of the last second near it was paid only in part as the station drifted in.
            toldLosing = true;
            tellOwner(server, losingLine, false, true);
        }
        if (wasLow != toldLow || wasEmpty != toldEmpty || wasLosing != toldLosing) {
            setChanged();
        }
    }

    /**
     * The toast for a hold losing to a black hole's pull: the black hole's kind, and how far the station is outside its inner band; null
     * when no black hole is near it after all (it jumped away within the second), so there is nothing to say.
     */
    @org.jetbrains.annotations.Nullable
    private static Component losingLine(net.minecraft.server.level.ServerLevel server, dev.ryanhcode.sable.sublevel.ServerSubLevel ship) {
        var middle = ship.logicalPose().position();
        com.voidreclaimer.blackhole.BlackHoles.Hole hole = com.voidreclaimer.blackhole.BlackHolePull.nearest(server, middle.x(), middle.z());
        if (hole == null) {
            return null;
        }
        Component kind = Component.translatableWithFallback("black_hole_kind." + hole.kindId().getNamespace() + "." + hole.kindId().getPath(),
                hole.kindId().getPath());
        long outside = Math.round(new net.minecraft.world.phys.Vec3(middle.x(), middle.y(), middle.z()).distanceTo(hole.centre()) - hole.innerBand());
        return outside > 0 ? Component.translatable("toast.void_reclaimer.station_anchor.losing", kind, outside)
                : Component.translatable("toast.void_reclaimer.station_anchor.losing_inside", kind);
    }

    /**
     * Tells its owner with a toast, or, with the owner offline, writes it in {@link AnchorMissed} for their next login (the owner's
     * answer to {@code n1118g-anchor-offline}). {@code ranOut}: the line is the reserve running out, not running low.
     */
    private void tellOwner(net.minecraft.server.level.ServerLevel server, Component line, boolean ranOut) {
        tellOwner(server, line, ranOut, false);
    }

    /** {@code losing}: the line is its hold losing to a black hole's pull. */
    private void tellOwner(net.minecraft.server.level.ServerLevel server, Component line, boolean ranOut, boolean losing) {
        if (owner == null) {
            return;
        }
        net.minecraft.server.level.ServerPlayer player = server.getServer().getPlayerList().getPlayer(owner);
        if (player != null) {
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player, new com.voidreclaimer.network.NoticePayload(getDisplayName(), line, true));
        } else {
            AnchorMissed.write(server.getServer(), owner, new AnchorMissed.Line(here(server), stationName(), ranOut, ranOut ? 0 : reservePercent(), losing));
            toldAt = here(server);
            setChanged();
        }
    }

    private GlobalPos here(net.minecraft.server.level.ServerLevel server) {
        return GlobalPos.of(server.dimension(), worldPosition);
    }

    /**
     * A line written where it stood before Sable moved it (it copies the block and clears the old place, {@link StationAnchorBlock#onRemove}
     * keeping the line) is said of where it stands now, so the owner is told of it once and a charge here takes it back.
     */
    private void followLine(net.minecraft.server.level.ServerLevel server) {
        if (toldAt == null) {
            if (toldLow || toldEmpty) {
                // Told before a build that kept where: its line, if any, was written where it stands now (nothing moves it before a tick).
                toldAt = here(server);
                setChanged();
            }
            return;
        }
        GlobalPos here = here(server);
        if (toldAt.equals(here)) {
            return;
        }
        // Gone already when its owner came back and was told, or with no owner to tell: nothing to take along.
        toldAt = owner != null && AnchorMissed.move(server.getServer(), owner, toldAt, here) ? here : null;
        setChanged();
    }

    /** Takes its owner's line back: the reserve is above the line again, or it is off. */
    private void eraseLine(net.minecraft.server.level.ServerLevel server) {
        AnchorMissed.erase(server.getServer(), owner, here(server));
        if (toldAt != null) {
            toldAt = null;
            setChanged();
        }
    }

    /** An Anchor that is broken has nothing left to tell its owner: its line goes, here or where it stood when it was written. */
    void forgetMissed(net.minecraft.server.level.ServerLevel server) {
        if (owner != null) {
            AnchorMissed.erase(server.getServer(), owner, here(server));
            if (toldAt != null) {
                AnchorMissed.erase(server.getServer(), owner, toldAt);
            }
        }
    }

    /** Its station's block count as its goggles show it (kept a while, 0 in the world), for a readout. */
    public int stationBlocks() {
        return goggles.blocks(this);
    }

    /** Forge Energy holding its station costs each tick, for the station as it is now: one upkeep, however many Anchors hold it. */
    public int stationUpkeep() {
        return AnchorRules.upkeep(Config.ANCHOR_FE_UPKEEP.get(), goggles.blocks(this), maxBlocks(), Config.ANCHOR_OVER_DRAIN.get());
    }

    /**
     * What holding its station has cost a tick beyond the upkeep over the last second, in Forge Energy: the stops its Anchors paid for
     * ({@link AnchorHold#paidForStops}), a black hole's pull or a steady push; 0 when it holds no station.
     */
    public double holdCostPerTick() {
        var ship = station();
        if (ship == null || !(level instanceof net.minecraft.server.level.ServerLevel server)) {
            return 0.0;
        }
        return AnchorHold.paidForStops(server, ship) / 20.0;
    }

    /**
     * Whole seconds its reserve lasts at its upkeep and what holding has cost of late ({@link AnchorRules#secondsLeft(int, int, double)}),
     * as its low-reserve warning says it; -1 when nothing drains it.
     */
    public int secondsLeft() {
        return AnchorRules.secondsLeft(stored, energyPerTick(), holdCostPerTick());
    }

    /**
     * Forge Energy it uses each tick it holds: its part of the station's upkeep, shared with the other Anchors holding the same
     * station (rounded up; one that does not hold now is counted as if it joined them).
     */
    public int energyPerTick() {
        var ship = station();
        if (ship == null || !(level instanceof net.minecraft.server.level.ServerLevel server)) {
            return stationUpkeep();
        }
        int[] holders = AnchorHold.holders(server, ship, this);
        return AnchorRules.shareShown(stationUpkeep(), holders[1] < 0 ? holders[0] + 1 : holders[0]);
    }

    /** Takes up to {@code cost} from the reserve for a stop, and says how much it took. */
    long pay(long cost) {
        int paid = (int) Math.max(0L, Math.min(stored, cost));
        if (paid > 0) {
            stored -= paid;
            setChanged();
        }
        return paid;
    }

    public static void serverTick(net.minecraft.world.level.Level level, BlockPos pos, BlockState state, StationAnchorBlockEntity anchor) {
        anchor.goggles.tick(anchor);
        if (!(level instanceof net.minecraft.server.level.ServerLevel server)) {
            return;
        }
        anchor.tickedAt = server.getGameTime();
        if (server.getGameTime() % 20 == 0) {
            // The station's lines are checked by its goggles; its own (the state, the reserve, the cost of holding) are checked here.
            int own = com.voidreclaimer.machine.MachineGoggles.shown(anchor::ownLines);
            if (own != anchor.shownOwn) {
                anchor.shownOwn = own;
                server.sendBlockUpdated(pos, state, state, net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
            }
        }
        if (anchor.stored > anchor.energyCapacity()) {
            // The buffer was made smaller in the config since this was saved.
            anchor.stored = anchor.energyCapacity();
            anchor.setChanged();
        }
        var ship = anchor.station();
        if (ship != null && anchor.hold && anchor.stored > 0) {
            int[] holders = AnchorHold.holders(server, ship, anchor);
            int cost = AnchorRules.share(anchor.stationUpkeep(), holders[0], Math.max(0, holders[1]), server.getGameTime());
            if (cost > 0) {
                anchor.stored = Math.max(0, anchor.stored - cost);
                anchor.setChanged();
            }
        }
        anchor.tell(server);
        if (anchor.held != null && anchor.tookHoldAt == null && ship != null) {
            // Held as it was saved: the shift is measured from where it stood as it loaded.
            anchor.tookHoldAt = centre(ship);
        }
        anchor.warn(server);
    }

    private static net.minecraft.world.phys.Vec3 centre(dev.ryanhcode.sable.sublevel.ServerSubLevel ship) {
        var at = ship.logicalPose().position();
        return new net.minecraft.world.phys.Vec3(at.x(), at.y(), at.z());
    }

    /**
     * {@code debug anchor}'s line on the black hole whose pull its station is held against (black holes Phase 5): how hard it pulls at the
     * station's middle, in blocks a second squared, how far out that is in edge radii and in which band ({@link
     * com.voidreclaimer.space.OrbitRules#band}), what holding has cost a tick beyond the upkeep of late ({@link #holdCostPerTick}) against
     * this Anchor's share of the upkeep, and how long its reserve lasts with that cost ({@link #secondsLeft}, what its warning says) and on the
     * upkeep alone. One line saying none pulls it outside every black hole's reach.
     */
    private String pullLine(net.minecraft.server.level.ServerLevel server, dev.ryanhcode.sable.sublevel.ServerSubLevel ship) {
        var middle = ship.logicalPose().position();
        net.minecraft.world.phys.Vec3 at = new net.minecraft.world.phys.Vec3(middle.x(), middle.y(), middle.z());
        com.voidreclaimer.blackhole.BlackHoles.Hole hole = com.voidreclaimer.blackhole.BlackHolePull.nearest(server, at.x, at.z);
        net.minecraft.world.phys.Vec3 pull = hole == null ? net.minecraft.world.phys.Vec3.ZERO : com.voidreclaimer.blackhole.BlackHolePull.change(hole, at, 1.0);
        if (hole == null || pull.lengthSqr() == 0.0) {
            return "Black hole: none pulls the station";
        }
        double distance = at.distanceTo(hole.centre());
        var band = com.voidreclaimer.space.OrbitRules.band(distance, hole.edge(), hole.innerBand(), hole.workingBand(), hole.reach());
        return AnchorRules.pullWords(hole.kindId().toString(), pull.length(), distance, hole.edge(), band.name().toLowerCase(java.util.Locale.ROOT), holdCostPerTick(),
                energyPerTick(), secondsLeft(), AnchorRules.secondsLeft(stored, energyPerTick()));
    }

    /**
     * {@code debug anchor}: what it is doing, its reserve and upkeep, its station's stops ({@link AnchorHold#stopLines}), the black hole's
     * pull and what holding against it costs ({@link #pullLine}), the place it is put back to and how far off it the station is
     * ({@link AnchorHold#placeLines}), how far the station has shifted since it took hold, and its chest.
     */
    public java.util.List<String> debugLines() {
        java.util.List<String> lines = new java.util.ArrayList<>();
        String[] states = {"not a station", "holding", "switched to drift", "empty: drifting"};
        int state = state();
        lines.add(String.format(java.util.Locale.ROOT, "Station Anchor at %s: %s; switch %s; told it holds: %s", worldPosition.toShortString(),
                state >= 0 && state < states.length ? states[state] : "state " + state, hold ? "hold" : "drift", held != null ? "yes" : "no"));
        if (level instanceof net.minecraft.server.level.ServerLevel server && waitsForShip(server)) {
            lines.add(graceLine(server.getGameTime() - loadedAt));
        }
        var ship = station();
        int holders = 0;
        if (ship != null && level instanceof net.minecraft.server.level.ServerLevel server) {
            holders = AnchorHold.holders(server, ship, this)[0];
        }
        lines.add(String.format(java.util.Locale.ROOT, "Reserve: %d of %d FE (%d%%); the station's upkeep %d FE/t, its share %d FE/t, %d Anchors hold it", stored,
                energyCapacity(), reservePercent(), stationUpkeep(), energyPerTick(), holders));
        if (ship != null && level instanceof net.minecraft.server.level.ServerLevel server) {
            lines.addAll(AnchorHold.stopLines(server, ship));
            lines.add(pullLine(server, ship));
            lines.add(AnchorHold.shortFallLine(server, ship));
            lines.addAll(AnchorHold.placeLines(server, ship));
            if (tookHoldAt != null) {
                net.minecraft.world.phys.Vec3 shift = centre(ship).subtract(tookHoldAt);
                lines.add(String.format(java.util.Locale.ROOT, "Shifted %.3f blocks since it took hold (%.3f, %.3f, %.3f)", shift.length(), shift.x, shift.y, shift.z));
            } else {
                lines.add("Shifted: not holding");
            }
        } else {
            lines.add("No station: no stops, no shift");
        }
        if (level instanceof net.minecraft.server.level.ServerLevel server) {
            lines.add(awayLine(server));
        }
        lines.add(String.format(java.util.Locale.ROOT, "Chest: %d of %d slots filled", chestFilled(), chestSlots()));
        return lines;
    }

    /**
     * Where it last wrote its away owner's line ({@code told_at}, which goes along when Sable moves it) and whether the owner's ledger
     * holds a line there and here (L99; idea n1130c-debug-anchor-told-at). Reads the ledger only if the world has one.
     */
    private String awayLine(net.minecraft.server.level.ServerLevel server) {
        String at = toldAt == null ? "nowhere" : toldAt.dimension().location() + " " + toldAt.pos().toShortString();
        if (owner == null) {
            return "Away owner's line: told at " + at + "; no owner";
        }
        java.util.List<AnchorMissed.Line> ledger = server.getServer().overworld().hasData(com.voidreclaimer.registry.ModAttachments.ANCHOR_MISSED)
                ? AnchorMissed.of(server.getServer(), owner) : java.util.List.of();
        GlobalPos here = here(server);
        boolean there = toldAt != null && ledger.stream().anyMatch(line -> line.at().equals(toldAt));
        boolean atHere = ledger.stream().anyMatch(line -> line.at().equals(here));
        return String.format(java.util.Locale.ROOT, "Away owner's line: told at %s; the owner's ledger holds %d%s, %s here", at, ledger.size(),
                toldAt == null ? "" : there ? ", one there" : ", none there", atHere ? "one" : "none");
    }

    /**
     * Tells addons when it takes hold of a station and when it lets one go: each tick, and from {@link AnchorHold} before it pays for
     * a stop, so it never holds unannounced. An empty reserve lets go at its next tick. A handler that throws is logged and changes nothing.
     * Just loaded, it says nothing while it waits for the station it was saved holding ({@link #waitsForShip}).
     */
    void tell(net.minecraft.server.level.ServerLevel server) {
        if (waitsForShip(server)) {
            return;
        }
        var ship = station();
        UUID now = hold && stored > 0 && ship != null ? ship.getUniqueId() : null;
        if (java.util.Objects.equals(now, held)) {
            return;
        }
        if (held != null && !AnchorHold.toldLetGo(server, id, held)) {
            com.voidreclaimer.ship.motion.ShipEvents.ask(new com.voidreclaimer.api.event.ShipLetGoEvent(server, held, worldPosition, hold && ship != null && stored <= 0), "the Anchor has let go all the same");
        }
        held = now;
        tookHoldAt = now != null ? centre(ship) : null;
        setChanged();
        if (now != null) {
            AnchorHold.forgetLetGo(server, id);
            com.voidreclaimer.ship.motion.ShipEvents.ask(new com.voidreclaimer.api.event.ShipAnchoredEvent(server, now, worldPosition), "the Anchor holds all the same");
        }
    }

    /**
     * The block is going (broken, or moved as its station is set down): it lets go now, since this block entity will not tick again
     * to say so. A copy of it set down in the world still remembers the station, and {@link AnchorHold#toldLetGo} keeps it quiet.
     */
    void letGoRemoved(net.minecraft.server.level.ServerLevel server) {
        if (held != null) {
            UUID was = held;
            held = null;
            AnchorHold.letGoTold(server, id, was);
            com.voidreclaimer.ship.motion.ShipEvents.ask(new com.voidreclaimer.api.event.ShipLetGoEvent(server, was, worldPosition, false), "the Anchor has let go all the same");
        }
    }

    /**
     * Its station {@code ship} is being removed for good, whole, with this block still aboard (a black hole's edge takes it;
     * {@link AnchorHold#takenWhole}): it lets go, since this block entity only unloads with the station and will not tick again to say so
     * (known issue L96). Told once this tick is over, with the station gone: Sable is in the middle of removing it, no place for an addon
     * to change the world.
     */
    void letGoTaken(net.minecraft.server.level.ServerLevel server, UUID ship) {
        if (ship.equals(held)) {
            UUID was = held;
            BlockPos at = worldPosition;
            held = null;
            var game = server.getServer();
            game.tell(new net.minecraft.server.TickTask(game.getTickCount(), () -> com.voidreclaimer.ship.motion.ShipEvents.ask(
                    new com.voidreclaimer.api.event.ShipLetGoEvent(server, was, at, false), "the Anchor has let go all the same")));
        }
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        AnchorHold.remove(this);
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        AnchorHold.remove(this);
    }

    @Override
    public boolean addToGoggleTooltip(java.util.List<Component> tooltip, boolean isPlayerSneaking) {
        com.voidreclaimer.compat.create.GoggleNames.add(tooltip, this);
        return com.voidreclaimer.machine.MachineGoggles.goggles(tooltip, false, getBlockState().getBlock().getName(), this);
    }

    /** The station's name, how big it is, and how much faster the Replicator works near it. */
    @Override
    public void addMachineLines(java.util.List<Component> lines) {
        goggles.lines(this, lines);
        ownLines(lines);
    }

    /** Its own lines, after the station's: what it is doing, and what holding costs beyond the upkeep near a black hole or under a push. */
    private void ownLines(java.util.List<Component> lines) {
        lines.add(stateLine(state(), reservePercent()));
        Component cost = holdCostLine(holdCostShown());
        if (cost != null) {
            lines.add(cost);
        }
        if (losingShown()) {
            lines.add(Component.translatable("goggles.void_reclaimer.station_anchor.losing"));
        }
    }

    /** The client gets what the goggles show. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = goggles.updateTag(this);
        tag.putInt("anchor_state", state());
        tag.putInt("anchor_percent", reservePercent());
        tag.putInt("anchor_hold_cost", holdCostShown());
        tag.putBoolean("anchor_losing", losingShown());
        return tag;
    }

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide()) {
            loadedAt = level.getGameTime();
            Stations.track(this);
            AnchorHold.add(this);
        }
    }

    /**
     * For a test of an Anchor set down in the world (known issue anchor-set-down-holds): when it loaded and last ticked, against the game
     * time, whether the let-go its old block told is still on record ({@link AnchorHold#letGoSaid}: a copy that has asked takes it away)
     * and whether it waits for its station. Read-only.
     */
    public String setDownFacts(net.minecraft.server.level.ServerLevel server) {
        return String.format(java.util.Locale.ROOT, "loaded at game tick %d, last ticked at %d, now %d; let-go on record %s; waits for its station %s",
                loadedAt, tickedAt, server.getGameTime(), held != null && AnchorHold.letGoSaid(server, id, held), waitsForShip(server));
    }

    /**
     * {@code debug anchor}'s line while it waits for its station (n1201d-anchor-grace-debug): how many of the {@link #LOAD_GRACE_TICKS}
     * are left, given how long ago it loaded. Read-only.
     */
    public static String graceLine(long sinceLoad) {
        return String.format(java.util.Locale.ROOT, "Waiting for its station: %d ticks left", Math.max(0, LOAD_GRACE_TICKS - sinceLoad));
    }

    /**
     * Whether it is still waiting for the station it was saved holding (known issue L100): it loaded less than {@link #LOAD_GRACE_TICKS}
     * ago, it holds by its save ({@code held}), and no ship is under it yet. Meanwhile it neither lets go ({@link #tell}) nor reads its
     * reserve's warnings ({@link #warn}). A copy that Sable set down in the world after its block had already said it let go ({@link
     * AnchorHold#letGoSaid}) does not wait: no ship comes under it, and it lets go of the old one quietly at once, as before.
     */
    private boolean waitsForShip(net.minecraft.server.level.ServerLevel server) {
        return held != null && loadedAt >= 0 && server.getGameTime() - loadedAt < LOAD_GRACE_TICKS && ship() == null
                && !AnchorHold.letGoSaid(server, id, held);
    }

    /** A Station Anchor item renamed in an anvil names the station it becomes. */
    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        Component custom = input.get(DataComponents.CUSTOM_NAME);
        if (custom != null) {
            stationName = custom.getString().strip();
        }
        // Set down from the item of a broken anchor, it keeps again what that anchor could not read (L134).
        com.voidreclaimer.registry.SavedStacks.keepCarried(input.get(com.voidreclaimer.registry.ModDataComponents.KEPT_UNREAD.get()), this);
    }

    /**
     * The station's name and what the anchor kept and can't read, as components of its item: breaking it carries both, its loot table
     * copying {@code kept_unread} (L134) and {@code minecraft:custom_name} ({@code cp-names-kept}), and a creative pick-block copy keeps both.
     */
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (!stationName.isBlank()) {
            components.set(DataComponents.CUSTOM_NAME, Component.literal(stationName));
        }
        com.voidreclaimer.registry.SavedStacks.carryUnread(components, this, components(), level == null ? null : level.registryAccess());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.hasUUID("station_id")) {
            id = tag.getUUID("station_id");
        }
        owner = tag.hasUUID("owner") ? tag.getUUID("owner") : null;
        shares.load(tag);
        stationName = tag.getString("station_name");
        stored = Math.max(0, tag.getInt("energy"));
        hold = !tag.contains("hold") || tag.getBoolean("hold");
        held = tag.hasUUID("held") ? tag.getUUID("held") : null;
        if (tag.contains(CHEST)) {
            // Reset only here: a partial load (loadCustomOnly) with no chest leaves the chest, and what it keeps, as they were.
            keptChest = java.util.List.of();
            // Read strictly, at this build's size: a stack that can't be read whole is kept as saved and written back, never dropped
            // (extensibility rule 9); one saved past the last slot (a save made under a larger limit) goes into a free one.
            keptChest = com.voidreclaimer.registry.SavedStacks.loadHandler(tag.getCompound(CHEST), chest, registries, "A Station Anchor's chest");
        }
        toldLow = tag.getBoolean("told_low");
        toldEmpty = tag.getBoolean("told_empty");
        // Missing from a save made before it was kept: the line is said of the place the Anchor stands, as it was then.
        toldAt = tag.contains("told_at") ? GlobalPos.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, tag.get("told_at")).result().orElse(null) : null;
        if (tag.contains("anchor_state")) {
            seenState = tag.getInt("anchor_state");
            seenPercent = tag.getInt("anchor_percent");
            seenHoldCost = tag.getInt("anchor_hold_cost");
            seenLosing = tag.getBoolean("anchor_losing");
        }
        goggles.load(tag);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putUUID("station_id", id);
        if (owner != null) {
            tag.putUUID("owner", owner);
        }
        shares.save(tag);
        tag.putString("station_name", stationName);
        tag.putInt("energy", stored);
        tag.putBoolean("hold", hold);
        if (held != null) {
            tag.putUUID("held", held);
        }
        tag.put(CHEST, com.voidreclaimer.registry.SavedStacks.saveHandler(chest, keptChest, registries));
        tag.putBoolean("told_low", toldLow);
        tag.putBoolean("told_empty", toldEmpty);
        if (toldAt != null) {
            GlobalPos.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, toldAt).result().ifPresent(at -> tag.put("told_at", at));
        }
    }

    /** Its name goes on the item as {@code minecraft:custom_name}, never twice. */
    @Override
    public void removeComponentsFromTag(CompoundTag tag) {
        super.removeComponentsFromTag(tag);
        tag.remove("station_name");
    }

    /** Takes energy up to the configured reserve; gives none back. */
    private final class Energy implements net.neoforged.neoforge.energy.IEnergyStorage {
        @Override
        public int receiveEnergy(int maxReceive, boolean simulate) {
            int accepted = Math.max(0, Math.min(maxReceive, energyCapacity() - stored));
            if (!simulate && accepted > 0) {
                stored += accepted;
                setChanged();
            }
            return accepted;
        }

        @Override
        public int extractEnergy(int maxExtract, boolean simulate) {
            return 0;
        }

        @Override
        public int getEnergyStored() {
            return stored;
        }

        @Override
        public int getMaxEnergyStored() {
            return energyCapacity();
        }

        @Override
        public boolean canExtract() {
            return false;
        }

        @Override
        public boolean canReceive() {
            return true;
        }
    }
}
