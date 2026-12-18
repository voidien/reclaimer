package com.voidreclaimer.shipcam;

import com.voidreclaimer.Config;
import com.voidreclaimer.machine.MachineGoggles;
import com.voidreclaimer.registry.ModBlockEntities;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A Hull Camera's own data: its id, a short number unique in the world ({@link CameraIds}), and the range a computer set on it. Its
 * name is the block's name ({@code control/BlockNames}: vanilla's {@code minecraft:custom_name}, set from CC's {@code setLabel}, an
 * anvil-named item or the Control Panel).
 *
 * <p>The id is given when a player places it ({@link HullCameraBlock#setPlacedBy}), or, for one set some other way (a command, a
 * structure), the first time anything reads it. It is saved under {@value #CAMERA_ID}, so it goes with the block when a Sable ship lifts or
 * sets it down (Sable copies the saved block entity) and over a restart; a camera broken and placed again is a new one with a new id. The
 * range is saved under {@value #RANGE} only once set; until then the camera sees the config's default.
 */
public class HullCameraBlockEntity extends BlockEntity implements com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation, MachineGoggles.Readout {
    /** The saved id's key: not "id", which a chunk's save writes over ({@code ReservedTagKeysTest}). */
    static final String CAMERA_ID = "camera_id";
    static final String RANGE = "camera_range";
    static final String TURN_YAW = "camera_turn_yaw";
    static final String TURN_PITCH = "camera_turn_pitch";
    static final String ZOOM = "camera_zoom";

    private int cameraId = CameraRules.NO_ID;
    /** The range a computer set, in blocks; 0 until one does. */
    private int range;
    /** The turn a computer set ({@link CameraTurn}): degrees right and up from its facing, and its zoom. Each game eases its picture toward it. */
    private float turnYaw;
    private float turnPitch;
    private float zoom = CameraTurn.MIN_ZOOM;

    public HullCameraBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.HULL_CAMERA.get(), pos, state);
    }

    /**
     * Its id. On the server one that has none yet is given one now, and every client in sight is told; on a client, 0 until the server's
     * update arrives.
     */
    public int id() {
        if (cameraId == CameraRules.NO_ID && level instanceof ServerLevel server) {
            cameraId = CameraIds.next(server);
            setChanged();
            server.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
        return cameraId;
    }

    /** Its id if it has one, {@link CameraRules#NO_ID} if not: unlike {@link #id()} it never gives one, for a reader that only lists. */
    public int existingId() {
        return cameraId;
    }

    /**
     * Gives it a new id whatever it held: a camera placed from an item is a new camera, even when the item carried another's saved data
     * (a creative copy, a printed schematic). Sable's assembly, a contraption and the portal crossing set the block and load its data
     * with no placing, so they keep theirs.
     */
    void giveNewId() {
        if (level instanceof ServerLevel server) {
            cameraId = CameraIds.next(server);
            setChanged();
            server.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /**
     * A camera loaded with an id (from disk, or a copy) raises the world's counter past it ({@link CameraIds#atLeast}); every loaded camera
     * is listed for a Video Screen's computer ({@link LoadedCameras}).
     */
    @Override
    public void onLoad() {
        super.onLoad();
        raiseCounter();
        LoadedCameras.add(this);
    }

    /** Broken or unloaded: it leaves the list a Video Screen's computer reads ({@link LoadedCameras}). */
    @Override
    public void setRemoved() {
        LoadedCameras.remove(this);
        super.setRemoved();
    }

    private void raiseCounter() {
        if (cameraId != CameraRules.NO_ID && level instanceof ServerLevel server) {
            CameraIds.atLeast(server, cameraId);
        }
    }

    /** The way it looks, in the frame of what it is on (a ship's own, aboard a ship). */
    public Direction facing() {
        return getBlockState().getValue(HullCameraBlock.FACING);
    }

    /** How far it sees, in blocks: its own range or the config's default, within the config's limit ({@link CameraRules#range}). */
    public int range() {
        return CameraRules.range(range, Config.CAMERA_DEFAULT_RANGE.get(), Config.CAMERA_RANGE_LIMIT.get());
    }

    /** Sets its range to {@code blocks}, clamped to 1 and the config's limit ({@link CameraRules#clampRange}); returns the range it took. */
    public int setRange(int blocks) {
        int clamped = CameraRules.clampRange(blocks, Config.CAMERA_RANGE_LIMIT.get());
        if (clamped != range) {
            range = clamped;
            setChanged();
            if (level instanceof ServerLevel server) {
                server.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        return range();
    }

    /** Degrees it is turned right of its facing (left below 0): the target a computer set, which each game's picture eases toward. */
    public float turnYaw() {
        return turnYaw;
    }

    /** Degrees it is turned up from its facing (down below 0): the target, as {@link #turnYaw}. */
    public float turnPitch() {
        return turnPitch;
    }

    /** Its zoom, 1x to 4x: the target, as {@link #turnYaw}. */
    public float zoom() {
        return zoom;
    }

    /** Turns it to {@code yaw} right and {@code pitch} up of its facing, each kept within {@link CameraTurn#MOST_TURN}; every client in sight is told. */
    public void turn(double yaw, double pitch) {
        float newYaw = CameraTurn.clampTurn(yaw);
        float newPitch = CameraTurn.clampTurn(pitch);
        if (newYaw != turnYaw || newPitch != turnPitch) {
            turnYaw = newYaw;
            turnPitch = newPitch;
            changed();
        }
    }

    /** Sets its zoom, kept between {@link CameraTurn#MIN_ZOOM} and {@link CameraTurn#MAX_ZOOM}; returns the zoom it took. */
    public float setZoom(double asked) {
        float newZoom = CameraTurn.clampZoom(asked);
        if (newZoom != zoom) {
            zoom = newZoom;
            changed();
        }
        return zoom;
    }

    /** The turn changed: saved, and every client in sight told in the camera's update (its sync: no payload of its own). */
    private void changed() {
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** Its right-click line: the id and the range. */
    public Component readout() {
        int range = range();
        return Component.translatable(range == 1 ? "message.void_reclaimer.hull_camera.readout_one" : "message.void_reclaimer.hull_camera.readout", id(), range);
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        com.voidreclaimer.compat.create.GoggleNames.add(tooltip, this);
        return MachineGoggles.goggles(tooltip, false, getBlockState().getBlock().getName(), this);
    }

    @Override
    public void addMachineLines(List<Component> lines) {
        lines.add(cameraId == CameraRules.NO_ID ? Component.translatable("goggles.void_reclaimer.hull_camera.no_id").withStyle(ChatFormatting.GRAY)
                : Component.translatable("goggles.void_reclaimer.hull_camera.id", cameraId));
        int range = range();
        lines.add(Component.translatable(range == 1 ? "goggles.void_reclaimer.hull_camera.range_one" : "goggles.void_reclaimer.hull_camera.range", range)
                .withStyle(ChatFormatting.GRAY));
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        // The turn and zoom always go, even at the facing: a client skips an empty update (onDataPacket), so a camera set back to its
        // facing with no id or range would otherwise stay turned there (the cam-turn review). The save stays sparse.
        CompoundTag tag = saveCustomOnly(registries);
        tag.putFloat(TURN_YAW, turnYaw);
        tag.putFloat(TURN_PITCH, turnPitch);
        tag.putFloat(ZOOM, zoom);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (cameraId != CameraRules.NO_ID) {
            tag.putInt(CAMERA_ID, cameraId);
        }
        if (range > 0) {
            tag.putInt(RANGE, range);
        }
        if (turnYaw != 0f) {
            tag.putFloat(TURN_YAW, turnYaw);
        }
        if (turnPitch != 0f) {
            tag.putFloat(TURN_PITCH, turnPitch);
        }
        if (zoom != CameraTurn.MIN_ZOOM) {
            tag.putFloat(ZOOM, zoom);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        cameraId = Math.max(CameraRules.NO_ID, tag.getInt(CAMERA_ID));
        range = Math.max(0, tag.getInt(RANGE));
        // Missing reads as none (an old save, or one at its facing); an update always carries them (getUpdateTag).
        turnYaw = CameraTurn.clampTurn(tag.getFloat(TURN_YAW));
        turnPitch = CameraTurn.clampTurn(tag.getFloat(TURN_PITCH));
        zoom = tag.contains(ZOOM) ? CameraTurn.clampZoom(tag.getFloat(ZOOM)) : CameraTurn.MIN_ZOOM;
        // Data loaded into a camera already in a level (a copy, Sable setting a ship down) raises the counter now; one read from disk
        // has no level yet and does it in onLoad.
        raiseCounter();
    }
}
