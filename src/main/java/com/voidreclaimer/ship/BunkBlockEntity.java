package com.voidreclaimer.ship;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.voidreclaimer.hull.BunkBlock;
import com.voidreclaimer.machine.MachineGoggles;
import com.voidreclaimer.mixin.LivingEntityJumpingAccessor;
import com.voidreclaimer.registry.ModBlockEntities;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * Half a Bunk at work. Whoever lies in it rides the Helm's own {@link HelmSeat} at the bed's head, so the vessel carries them as it carries its
 * pilot, and aboard a vessel their body charges by the Helm's own rule ({@link HelmPower}). The head does all of it: the foot hands on what it is
 * asked and the power it is given. It is no bed of the game's: nobody sleeps, no night is skipped, nobody comes back here. It saves nothing; its
 * small buffer fills again after a load.
 */
public class BunkBlockEntity extends BlockEntity implements ShipChair, IHaveGoggleInformation, MachineGoggles.Readout {
    private static final String SHOWN = "shown";

    /** What its goggles say, which a client only hears from the server: who lies in it ("" for nobody), whether it is aboard, and its power as {@link HelmBlockEntity.Goggles} has it. */
    private record View(String occupant, boolean aboard, int power) {
        static final View NONE = new View("", false, HelmBlockEntity.Goggles.POWERED);

        CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putString("occupant", occupant);
            tag.putBoolean("aboard", aboard);
            tag.putInt("power", power);
            return tag;
        }

        static View read(CompoundTag tag) {
            return new View(tag.getString("occupant"), tag.getBoolean("aboard"), tag.getInt("power"));
        }
    }

    /** What a cable is given, on either half: the head's buffer, whichever block is the head by then. */
    private final class Input implements IEnergyStorage {
        @Override
        public int receiveEnergy(int maxReceive, boolean simulate) {
            return head().power.receiveEnergy(maxReceive, simulate);
        }

        @Override
        public int extractEnergy(int maxExtract, boolean simulate) {
            return 0;
        }

        @Override
        public int getEnergyStored() {
            return head().power.getEnergyStored();
        }

        @Override
        public int getMaxEnergyStored() {
            return head().power.getMaxEnergyStored();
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

    private final HelmPower power = new HelmPower(() -> {});
    private final IEnergyStorage input = new Input();
    @Nullable
    private HelmSeat seat;
    /** Whether the one lying here has let go of every movement key since they lay down: a key held from before gets nobody up. */
    private boolean still;
    private View shown = View.NONE;

    public BunkBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.BUNK.get(), pos, state);
    }

    /** The half with the pillow, which does the work: this one, or the one beside this foot. */
    private BunkBlockEntity head() {
        BlockState state = getBlockState();
        return level != null && !state.getValue(BunkBlock.HEAD)
                && level.getBlockEntity(worldPosition.relative(BunkBlock.headSide(state))) instanceof BunkBlockEntity head
                && head.getBlockState().getValue(BunkBlock.HEAD) ? head : this;
    }

    /** Its Forge Energy, input only: the head's for either half, so that whoever adds up what a vessel takes counts a Bunk once. */
    public IEnergyStorage energy() {
        return head().input;
    }

    /** A click by {@code player}: they lie down, or get up when it is they who lie here. What to tell them, or null. */
    @Nullable
    public Component click(Player player) {
        Player occupant = occupant();
        if (occupant == player) {
            getUp(player);
            return null;
        }
        if (occupant != null) {
            return Component.translatable("message.void_reclaimer.bunk.taken", occupant.getGameProfile().getName());
        }
        if (!BunkPlace.fits(player.getDimensions(Pose.STANDING).height())) {
            return Component.translatable("message.void_reclaimer.bunk.too_big");
        }
        seat(player);
        return null;
    }

    @Override
    public boolean seat(Player player) {
        BunkBlockEntity head = head();
        if (head != this) {
            return head.seat(player);
        }
        if (!(level instanceof ServerLevel server) || occupant() != null) {
            return false;
        }
        HelmSeat taken = HelmSeat.sit(server, worldPosition, player);
        if (taken == null) {
            return false;
        }
        seat = taken;
        still = false;
        show();
        return true;
    }

    /** Who lies in this bed, or null. Server only. */
    @Nullable
    public Player occupant() {
        BunkBlockEntity head = head();
        if (head != this) {
            return head.occupant();
        }
        if (level == null || level.isClientSide()) {
            return null;
        }
        if (seat == null || seat.isRemoved() || !seat.helmPos().equals(worldPosition)) {
            seat = HelmSeats.of(level, worldPosition);
        }
        return seat != null && seat.getFirstPassenger() instanceof Player player && player.isAlive() ? player : null;
    }

    /** The energy a second it gave the body in it at its last look; 0 for none, and with nobody in it. Server only. */
    public float charge() {
        return occupant() == null ? 0f : head().power.charge();
    }

    /** Only the head ticks. */
    public static void serverTick(Level level, BlockPos pos, BlockState state, BunkBlockEntity bunk) {
        Player occupant = bunk.occupant();
        if (occupant == null) {
            bunk.still = false;
            if (bunk.seat != null) {
                // Dead in it: the seat is free for the next one.
                bunk.seat.ejectPassengers();
            }
        }
        if (occupant != null) {
            HelmSeats.keepOnly(bunk.seat);
            if (bunk.movesOff(occupant)) {
                getUp(occupant);
                occupant = null;
            }
        }
        if (level.getGameTime() % com.voidreclaimer.energy.BodyCharge.LOOK_TICKS == 0) {
            bunk.power.look(pos, Ships.shipAt(level, pos) == null ? null : occupant);
        }
        bunk.show();
    }

    /** Lets {@code player} up with no key held: the server hears no more of their keys once they ride nothing, so a Space it kept would jump for them later. */
    private static void getUp(Player player) {
        player.stopRiding();
        player.xxa = 0f;
        player.zza = 0f;
        player.setJumping(false);
    }

    /**
     * Whether {@code occupant} pressed a movement key since they lay still. The server knows a player's keys only from what their client sends as a rider,
     * so until the first of that has come, a ping after the click, no key held means nothing.
     */
    private boolean movesOff(Player occupant) {
        boolean moving = occupant.xxa != 0f || occupant.zza != 0f || ((LivingEntityJumpingAccessor) occupant).void_reclaimer$jumping();
        if (!moving && seat.heardKeys()) {
            still = true;
        }
        return moving && still;
    }

    private View view() {
        if (level == null || level.isClientSide()) {
            return shown;
        }
        Player occupant = occupant();
        return new View(occupant == null ? "" : occupant.getGameProfile().getName(), Ships.shipAt(level, worldPosition) != null,
                charge() > 0f ? HelmBlockEntity.Goggles.CHARGING : power.outOfPower() ? HelmBlockEntity.Goggles.NO_POWER : HelmBlockEntity.Goggles.POWERED);
    }

    /** Tells the clients when what its goggles say has changed. */
    private void show() {
        View now = view();
        if (level != null && !now.equals(shown)) {
            shown = now;
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        com.voidreclaimer.compat.create.GoggleNames.add(tooltip, this);
        return MachineGoggles.goggles(tooltip, false, getBlockState().getBlock().getName(), this);
    }

    @Override
    public void addMachineLines(List<Component> lines) {
        View view = head().view();
        if (view.occupant.isEmpty()) {
            MachineGoggles.say(lines, ChatFormatting.GRAY, "bunk.free");
        } else {
            MachineGoggles.say(lines, ChatFormatting.AQUA, "bunk.occupant", view.occupant);
        }
        if (!view.aboard) {
            MachineGoggles.say(lines, ChatFormatting.GRAY, "bunk.not_on_vessel");
        } else if (view.power == HelmBlockEntity.Goggles.CHARGING) {
            MachineGoggles.say(lines, ChatFormatting.AQUA, "bunk.charging");
        } else if (view.power == HelmBlockEntity.Goggles.NO_POWER) {
            MachineGoggles.say(lines, ChatFormatting.GRAY, "bunk.no_power");
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = saveCustomOnly(registries);
        tag.put(SHOWN, view().save());
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /** Only an update for a client has it: none of it is saved. */
    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        shown = tag.contains(SHOWN) ? View.read(tag.getCompound(SHOWN)) : View.NONE;
    }
}
