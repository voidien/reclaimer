package com.voidreclaimer.link;

import com.voidreclaimer.network.ShellListPayload;
import com.voidreclaimer.registry.ModBlockEntities;
import com.voidreclaimer.ship.ShipTickets;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.tether.Tether;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Quaterniondc;
import org.joml.Vector3dc;

/**
 * An Uplink Seat. Its id lasts as long as the block does, wherever a ship takes it, because a link has to find its seat again and a
 * position on a ship means nothing. Who sits in it is not stored: a link says which seat it came from, so a wake by any route frees
 * the seat and there is no second record to disagree.
 *
 * <p>While someone is linked from it the seat shows their main body, which is held in the player file and not in the world: a
 * mirror, rebuilt by the seat whenever it is missing and never saved, so there is never one on disk to go stale.
 *
 * <p>A seat aboard a ship holds the ship loaded while it is in use, and keeps the link's record of the main body's place current,
 * so the player wakes where the ship has got to and never at a position in the ship's own coordinates.
 */
public class UplinkSeatBlockEntity extends BlockEntity implements IonShieldable, com.voidreclaimer.registry.KeepsUnread, net.minecraft.world.Clearable {
    private static final String ID = "seat_id";
    private static final String ION_SHIELD = "ion_shield";
    private static final String KEPT_ION_SHIELDS = "kept_ion_shields";
    private static final int CHECK_TICKS = SeatCharge.CHECK_TICKS;

    private UUID id = UUID.randomUUID();
    private ItemStack ionShield = ItemStack.EMPTY;
    /** Saved ion shields that can't be read whole (a mod gone), or had no room, as saved: written back, never dropped (extensibility rule 9). */
    private java.util.List<CompoundTag> keptShields = java.util.List.of();
    @Nullable
    private BodyHost mirror;

    public UplinkSeatBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.UPLINK_SEAT.get(), pos, state);
    }

    public UUID id() {
        return id;
    }

    @Override
    public ItemStack ionShield() {
        return ionShield.copy();
    }

    /** Its one list: the ion shield it kept as saved because it can't read it. */
    @Override
    public java.util.List<com.voidreclaimer.registry.KeepsUnread.KeptList> keptLists() {
        return java.util.List.of(new com.voidreclaimer.registry.KeepsUnread.KeptList(KEPT_ION_SHIELDS, entry -> entry, () -> keptShields, list -> keptShields = list));
    }

    @Override
    public java.util.List<CompoundTag> keptIonShields() {
        return keptShields;
    }

    @Override
    public void setKeptIonShields(java.util.List<CompoundTag> kept) {
        keptShields = java.util.List.copyOf(kept);
        setChanged();
    }

    /** Emptied of its shields, as a ship empties a block it has copied aboard (the copy keeps them): nothing then drops as it goes. */
    @Override
    public void clearContent() {
        ionShield = ItemStack.EMPTY;
        keptShields = java.util.List.of();
    }

    /** Kept shields that can't be read go with its item, whole (L134); those that can be read drop as it goes ({@link IonShields#dropAsItGoes}). */
    @Override
    protected void collectImplicitComponents(net.minecraft.core.component.DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        com.voidreclaimer.registry.SavedStacks.carryUnread(components, this, components(), level == null ? null : level.registryAccess());
    }

    /** Set down from the item of a broken one, it keeps again the shields that one could not read (L134). */
    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        com.voidreclaimer.registry.SavedStacks.keepCarried(input.get(com.voidreclaimer.registry.ModDataComponents.KEPT_UNREAD.get()), this);
    }

    @Override
    public void setIonShield(ItemStack stack) {
        ionShield = stack.copy();
        setChanged();
    }

    /** The player linked from this seat, if they are online. */
    public Optional<ServerPlayer> occupant() {
        if (level == null || level.getServer() == null) {
            return Optional.empty();
        }
        return level.getServer().getPlayerList().getPlayers().stream()
                .filter(player -> Links.state(player).link().filter(link -> link.seat().filter(id::equals).isPresent()).isPresent())
                .findFirst();
    }

    static void serverTick(Level level, BlockPos pos, BlockState state, UplinkSeatBlockEntity seat) {
        ServerLevel server = (ServerLevel) level;
        ServerSubLevel ship = Ships.shipAt(server, pos);
        boolean check = level.getGameTime() % CHECK_TICKS == 0;
        if (ship != null) {
            seat.keepShip(server, ship, check);
        }
        if (check) {
            seat.keepMirror(server);
            seat.occupant().ifPresent(player -> {
                Links.seatShielded(player, seat.shielded());
                // A seat that was thought lost and is here again was only moved (a ship took it): its charge goes on.
                Links.seatFound(player);
            });
            // The same for a player away linked from it, whoever else is linked from it now: a mark its block's going left is taken back off.
            SeatsAway.seatStands(server.getServer(), seat.id);
        }
    }

    /**
     * The seat block has been removed: whoever is linked from it stops charging. Taken along by a ship, it is found again at its next check.
     * Also for a seat aboard a vessel a black hole's edge took, which Sable removes without breaking a block ({@code BlackHoleShips}): its
     * link then holds nothing in a black hole's reach, and a wake goes clear of it ({@code Links.mayWakeAtStart}). Whether a link was
     * changed, for a caller that must save it at once.
     */
    public boolean lost() {
        return occupant().map(Links::seatLost).orElse(false);
    }

    /**
     * The way the main body linked from this seat faces, in the ship's frame, and the link it was taken for (its player and epoch): a ship
     * that turns turns the body with it ({@link AboardFacing}). Not saved: a seat loaded again takes it afresh from the link's facing, which
     * a turn has already written there, and a ship asleep with its seat does not turn.
     */
    @Nullable
    private Vector3dc facing;
    @Nullable
    private UUID facingOf;
    private long facingEpoch;

    private void keepShip(ServerLevel level, ServerSubLevel ship, boolean check) {
        Optional<ServerPlayer> player = occupant();
        if (player.isPresent()) {
            ShipTickets.hold(level, ship, id);
            BlockPos spot = Tether.freeSpotNear(level, worldPosition);
            LinkState.Link link = Links.state(player.get()).link().orElse(null);
            if (spot != null && link != null) {
                LinkState.Place from = link.from();
                Quaterniondc turn = ship.logicalPose().orientation();
                if (facing == null || !player.get().getUUID().equals(facingOf) || link.epoch() != facingEpoch) {
                    facing = AboardFacing.local(turn, from.yaw(), from.pitch());
                    facingOf = player.get().getUUID();
                    facingEpoch = link.epoch();
                }
                float[] look = AboardFacing.world(turn, facing.x(), facing.y(), facing.z(), from.yaw());
                boolean turned = AboardFacing.turned(look[0], from.yaw()) || Math.abs(look[1] - from.pitch()) > AboardFacing.TURNED;
                Links.homeCarriedTo(player.get(), level.dimension(), ship.logicalPose().transformPosition(Vec3.atBottomCenterOf(spot)),
                        turned ? look[0] : from.yaw(), turned ? look[1] : from.pitch());
            }
        } else {
            facing = null;
            if (check) {
                ShipTickets.release(level, ship, id);
            }
        }
    }

    private void keepMirror(ServerLevel level) {
        Optional<ServerPlayer> player = occupant();
        if (player.isEmpty()) {
            dropMirror();
        } else if (mirror == null || mirror.isRemoved()) {
            Links.state(player.get()).link()
                    .flatMap(link -> BodySnapshot.load(link.home(), level.registryAccess()))
                    .ifPresent(home -> mirror = BodyHost.spawn(level, Vec3.atBottomCenterOf(worldPosition.above()), HostRole.MIRROR, home.body(), player.get().getUUID()));
        }
    }

    private void dropMirror() {
        if (mirror != null) {
            mirror.discard();
            mirror = null;
        }
    }

    /** Also runs when the chunk unloads: the mirror is not saved, and the seat builds it again when it comes back. */
    @Override
    public void setRemoved() {
        dropMirror();
        super.setRemoved();
    }

    /** How far this seat reaches now, in blocks. */
    public double range() {
        ServerLevel server = (ServerLevel) level;
        ServerSubLevel ship = Ships.shipAt(server, worldPosition);
        Vec3 here = Vec3.atCenterOf(worldPosition);
        return Signal.range(server.getServer(), new LinkState.Place(server.dimension(), ship == null ? here : ship.logicalPose().transformPosition(here), 0f, 0f));
    }

    /** Opens the picker for {@code player}, or tells them why not. */
    public void showPicker(ServerPlayer player) {
        List<ShellRow> rows = Signal.rows(player);
        if (occupant().isPresent()) {
            player.displayClientMessage(Component.translatable("message.void_reclaimer.uplink.taken"), true);
        } else if (rows.isEmpty()) {
            player.displayClientMessage(Component.translatable("message.void_reclaimer.uplink.no_shell"), true);
        } else {
            PacketDistributor.sendToPlayer(player, new ShellListPayload(Optional.of(worldPosition), rows));
        }
    }

    /** Takes {@code player} to {@code shell}, or tells them why not. */
    public void connect(ServerPlayer player, UUID shell) {
        if (occupant().isPresent()) {
            player.displayClientMessage(Component.translatable("message.void_reclaimer.uplink.taken"), true);
            return;
        }
        // Before the player leaves: nothing else is keeping the ship loaded once they have.
        ServerSubLevel ship = Ships.shipAt(player.serverLevel(), worldPosition);
        if (ship != null) {
            ShipTickets.hold(player.serverLevel(), ship, id);
        }
        Links.requestLink(player, shell, id, result -> {
            if (result != Links.Result.LINKED) {
                player.displayClientMessage(Component.translatable("message.void_reclaimer.uplink.failed", result.text()), true);
            } else if (!stands()) {
                // Nobody was linked from this seat while the link waited for its shell, or for the end of the tick: nobody was told it went.
                lost();
            }
        });
    }

    /**
     * Whether this seat is still where it was. A place that is not loaded says yes: a seat asleep in an unloaded chunk has not gone, and
     * a seat a ship took along says no, which its new self mends at its next check.
     */
    private boolean stands() {
        return level == null || !level.isLoaded(worldPosition)
                || level.getBlockEntity(worldPosition) instanceof UplinkSeatBlockEntity seat && seat.id.equals(id);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putUUID(ID, id);
        if (!ionShield.isEmpty()) {
            tag.put(ION_SHIELD, ionShield.save(registries));
        }
        if (!keptShields.isEmpty()) {
            net.minecraft.nbt.ListTag kept = new net.minecraft.nbt.ListTag();
            keptShields.forEach(entry -> kept.add(entry.copy()));
            tag.put(KEPT_ION_SHIELDS, kept);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.hasUUID(ID)) {
            id = tag.getUUID(ID);
        }
        // Read strictly: a shield that can't be read whole waits as saved, and one put in meanwhile keeps the slot.
        java.util.List<CompoundTag> saved = new java.util.ArrayList<>();
        if (tag.contains(ION_SHIELD, net.minecraft.nbt.Tag.TAG_COMPOUND)) {
            saved.add(tag.getCompound(ION_SHIELD));
        }
        saved.addAll(com.voidreclaimer.registry.SavedStacks.entries(tag.getList(KEPT_ION_SHIELDS, net.minecraft.nbt.Tag.TAG_COMPOUND)));
        net.minecraft.core.NonNullList<ItemStack> slot = net.minecraft.core.NonNullList.withSize(1, ItemStack.EMPTY);
        keptShields = com.voidreclaimer.registry.SavedStacks.fill(saved, slot, entry -> 0, entry -> entry, registries, "An Uplink Seat's ion shield");
        ionShield = slot.get(0);
    }
}
