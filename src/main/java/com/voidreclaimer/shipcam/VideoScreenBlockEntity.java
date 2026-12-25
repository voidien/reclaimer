package com.voidreclaimer.shipcam;

import com.voidreclaimer.machine.MachineGoggles;
import com.voidreclaimer.registry.ModBlockEntities;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * One Video Screen's own data (ship cameras PR 4, {@code cam-screen}): the joined screen it is part of ({@link ScreenRules}: its size,
 * and this screen's column and row in it, counted from the bottom-left as a viewer sees it) and the feed, the id of the Hull Camera the
 * joined screen shows ({@link CameraRules#NO_ID} for none). Every screen of a joined screen holds the same size and feed, written to all
 * of them at once ({@link ScreenJoin}), so a screen that goes leaves the rest with the feed.
 *
 * <p>Saved under {@value #FEED}, {@value #WIDE}, {@value #HIGH}, {@value #COLUMN} and {@value #ROW}, so a Sable assembly (which copies the
 * saved block entity) and a restart keep both; the joining is done only by a player placing a screen and by a screen going, never by
 * loading, so a ship's screens come back joined as they were.
 */
public class VideoScreenBlockEntity extends BlockEntity implements com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation, MachineGoggles.Readout {
    static final String FEED = "screen_feed";
    static final String WIDE = "screen_wide";
    static final String HIGH = "screen_high";
    static final String COLUMN = "screen_column";
    static final String ROW = "screen_row";

    /** The update tag's key of the scene computers drew ({@link ScreenScene}): sent, never saved. */
    static final String SCENE = "scene";

    private int feed = CameraRules.NO_ID;
    private int wide = 1, high = 1, column, row;
    /** What computers drew on the joined screen, kept by its bottom-left screen (the server's; {@code cam-screen-display}). */
    private final ScreenScene scene = new ScreenScene();
    /** The scene as this client was sent it, by computer. */
    private Map<Integer, Map<String, ScreenScene.Layer>> sceneLayers = Map.of();

    public VideoScreenBlockEntity(BlockPos pos, BlockState state) {
        this(ModBlockEntities.VIDEO_SCREEN.get(), pos, state);
    }

    /** For another kind of screen, of its own type. */
    protected VideoScreenBlockEntity(net.minecraft.world.level.block.entity.BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    /** The id of the camera the joined screen shows, or {@link CameraRules#NO_ID}. */
    public int feed() {
        return feed;
    }

    /** How many screens wide the joined screen is. */
    public int wide() {
        return wide;
    }

    /** How many screens high the joined screen is. */
    public int high() {
        return high;
    }

    /** This screen's column in the joined screen, 0 at the viewer's left. */
    public int column() {
        return column;
    }

    /** This screen's row in the joined screen, 0 at the bottom. */
    public int row() {
        return row;
    }

    /** Whether it is the joined screen's bottom-left screen, the one that draws the picture. */
    public boolean drawsPicture() {
        return column == 0 && row == 0;
    }

    /** Sets its part of a joined screen and the feed; tells clients in sight when anything changed. Server side, by {@link ScreenJoin}. */
    void set(int wide, int high, int column, int row, int feed) {
        if (wide == this.wide && high == this.high && column == this.column && row == this.row && feed == this.feed) {
            return;
        }
        // A joined screen that joins or is cut lets its scene go: its size and its bottom-left screen change (a monitor that re-forms).
        if (wide != this.wide || high != this.high || column != this.column || row != this.row) {
            scene.clearAll();
        }
        this.wide = wide;
        this.high = high;
        this.column = column;
        this.row = row;
        this.feed = feed;
        setChanged();
        if (level instanceof ServerLevel server) {
            server.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** The scene computers drew on the joined screen (the server's, kept by its bottom-left screen): read by the screen's display target. */
    public ScreenScene scene() {
        return scene;
    }

    /** The scene's layers by computer: on the server its own, on a client what it was sent. */
    public Map<Integer, Map<String, ScreenScene.Layer>> sceneLayers() {
        return level != null && level.isClientSide() ? sceneLayers : scene.layers();
    }

    /** One change to the scene: {@code change}'s refusal, or null when done, then sent to every client near. */
    public @Nullable String editScene(Function<ScreenScene, String> change) {
        String why = change.apply(scene);
        // A rebooted computer's first call lets its old layers go even when the call is refused: clients must stop drawing them.
        if ((scene.takeDropped() | why == null) && level instanceof ServerLevel server) {
            server.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
        return why;
    }

    /** Lets go of each computer's scene once it stops, reboots or no longer has a screen of this joined screen on a side; once a second. */
    static void serverTick(Level level, BlockPos pos, BlockState state, VideoScreenBlockEntity screen) {
        if (screen.scene.isEmpty() || !(level instanceof ServerLevel server) || (server.getGameTime() + pos.asLong()) % 20 != 0) {
            return;
        }
        screen.scene.boots().forEach((id, boot) -> {
            if (!ScreenDisplay.reaches(server.getServer(), id, boot, screen)) {
                screen.editScene(held -> held.clear(id) ? null : "");
            }
        });
    }

    /** Its right-click line: the joined screen's size and its feed. */
    public Component readout() {
        return feed == CameraRules.NO_ID
                ? Component.translatable("message.void_reclaimer.video_screen.readout_none", wide, high)
                : Component.translatable("message.void_reclaimer.video_screen.readout", wide, high, feed);
    }

    /** The box the joined screen's picture fills, for the client's renderer: every screen of it, from this one. */
    public AABB pictureBox() {
        var right = VideoScreenBlock.right(getBlockState());
        var up = VideoScreenBlock.up(getBlockState());
        BlockPos origin = worldPosition.relative(right, -column).relative(up, -row);
        BlockPos far = origin.relative(right, wide - 1).relative(up, high - 1);
        return new AABB(Math.min(origin.getX(), far.getX()), Math.min(origin.getY(), far.getY()), Math.min(origin.getZ(), far.getZ()),
                Math.max(origin.getX(), far.getX()) + 1, Math.max(origin.getY(), far.getY()) + 1, Math.max(origin.getZ(), far.getZ()) + 1);
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        com.voidreclaimer.compat.create.GoggleNames.add(tooltip, this);
        return MachineGoggles.goggles(tooltip, false, getBlockState().getBlock().getName(), this);
    }

    @Override
    public void addMachineLines(List<Component> lines) {
        lines.add(feed == CameraRules.NO_ID ? Component.translatable("goggles.void_reclaimer.video_screen.no_feed").withStyle(ChatFormatting.GRAY)
                : Component.translatable("goggles.void_reclaimer.video_screen.feed", feed));
        lines.add(Component.translatable("goggles.void_reclaimer.video_screen.size", wide, high).withStyle(ChatFormatting.GRAY));
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = saveCustomOnly(registries);
        // The scene rides every update and is never saved: a program redraws it (cam-screen-display).
        tag.putByteArray(SCENE, scene.encode());
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (feed != CameraRules.NO_ID) {
            tag.putInt(FEED, feed);
        }
        if (wide != 1 || high != 1) {
            tag.putInt(WIDE, wide);
            tag.putInt(HIGH, high);
            tag.putInt(COLUMN, column);
            tag.putInt(ROW, row);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        feed = ScreenRules.feed(tag.getInt(FEED));
        // A size past the cap, or a place outside the size (an edited save), reads as a screen on its own; a screen beside it that still
        // counts it in is cut to what stands at its next look (ScreenJoin.check).
        int w = tag.contains(WIDE) ? tag.getInt(WIDE) : 1, h = tag.contains(HIGH) ? tag.getInt(HIGH) : 1;
        int c = tag.getInt(COLUMN), r = tag.getInt(ROW);
        boolean sound = ScreenRules.fits(new ScreenRules.Rect(0, 0, w, h)) && c >= 0 && c < w && r >= 0 && r < h;
        wide = sound ? w : 1;
        high = sound ? h : 1;
        column = sound ? c : 0;
        row = sound ? r : 0;
        sceneLayers = tag.contains(SCENE, Tag.TAG_BYTE_ARRAY) ? ScreenScene.decode(tag.getByteArray(SCENE)) : Map.of();
    }
}
