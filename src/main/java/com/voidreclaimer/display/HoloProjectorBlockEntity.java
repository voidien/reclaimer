package com.voidreclaimer.display;

import com.mojang.logging.LogUtils;
import com.voidreclaimer.Config;
import com.voidreclaimer.api.holo.HoloMode;
import com.voidreclaimer.api.holo.HoloProjector;
import com.voidreclaimer.api.holo.HoloReadout;
import com.voidreclaimer.registry.ModBlockEntities;
import com.voidreclaimer.registry.ModRegistries;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.Vec3;

/**
 * A placed Holo Projector: its {@link HoloDisplay}, its owner, and on the server the refresh of the mode it shows (a
 * {@link HoloMode} from {@code void_reclaimer:holo_mode}). Every change goes through {@link #apply}, which saves and resends
 * only when something really changed, so a steady readout costs no packets.
 */
public final class HoloProjectorBlockEntity extends BlockEntity implements com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation,
        com.voidreclaimer.machine.MachineGoggles.Readout, HoloProjector, com.simibubi.create.api.contraption.transformable.TransformableBlockEntity {
    /** How a network map draws: the projector, a lit relay, a dark one, and what the lit ones reach. */
    public static final HoloNetworkMap.Colours NETWORK_COLOURS = new HoloNetworkMap.Colours(
            MapColor.SNOW.getPackedId(MapColor.Brightness.HIGH) & 0xFF, MapColor.DIAMOND.getPackedId(MapColor.Brightness.HIGH) & 0xFF,
            MapColor.STONE.getPackedId(MapColor.Brightness.NORMAL) & 0xFF, MapColor.COLOR_BLUE.getPackedId(MapColor.Brightness.LOW) & 0xFF);
    /**
     * How a contact map draws: the projector, a vessel (gold, as the client marks a ship on a map off a ship), a vessel holding others at its
     * clamps, the sensor's reach, and that reach when the sensor had no energy for the picture. A vessel's mark is a map colour's brightest
     * shade above the projector, its middle one level with it and its darker one below, as a vanilla map shades higher land brighter.
     */
    public static final HoloContactMap.Colours CONTACT_COLOURS = new HoloContactMap.Colours(
            MapColor.SNOW.getPackedId(MapColor.Brightness.HIGH) & 0xFF, shades(MapColor.GOLD), shades(MapColor.EMERALD),
            MapColor.COLOR_BLUE.getPackedId(MapColor.Brightness.LOW) & 0xFF, MapColor.COLOR_GRAY.getPackedId(MapColor.Brightness.LOW) & 0xFF);

    private static HoloContactMap.Shades shades(MapColor colour) {
        return new HoloContactMap.Shades(colour.getPackedId(MapColor.Brightness.HIGH) & 0xFF, colour.getPackedId(MapColor.Brightness.NORMAL) & 0xFF,
                colour.getPackedId(MapColor.Brightness.LOW) & 0xFF);
    }

    private HoloDisplay display = HoloDisplay.EMPTY;
    @Nullable
    private UUID owner;
    /** Packets this projector asked for (server), for tests. */
    private int syncs;
    /** Bumped each time the client gets new content, so render caches know when to rebuild. */
    private int revision;
    /** The newest map picture. Sent to clients, not saved: the blocks are there to draw it again. */
    private byte[] mapImage = new byte[0];
    private int mapRadius;
    /**
     * The block its readout (or contact map) reads, as an offset from the projector (so it holds on a ship and wherever the pair is moved),
     * or null for the nearest of the kind. Saved, and sent for the goggles' line.
     */
    @Nullable
    private Vec3i pin;
    /** What computers beside it drew on it through the {@code display} global (the server's; never saved). */
    private final HoloScene scene = new HoloScene();
    /** The scene's layers as this client was sent them, by computer. */
    private Map<Integer, Map<String, com.voidreclaimer.marks.ar.ArGroup>> sceneLayers = Map.of();

    public HoloProjectorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.HOLO_PROJECTOR.get(), pos, state);
    }

    public HoloDisplay display() {
        return display;
    }

    @Nullable
    public UUID owner() {
        return owner;
    }

    void setOwner(UUID owner) {
        this.owner = owner;
        setChanged();
    }

    public int syncs() {
        return syncs;
    }

    public int revision() {
        return revision;
    }

    @Override
    public ResourceLocation mode() {
        return display.mode();
    }

    @Override
    public ResourceLocation source() {
        return display.source();
    }

    @Override
    public String subject() {
        return display.subject();
    }

    @Override
    public void show(ResourceLocation mode, String subject) {
        apply(display.withMode(mode, subject));
        refresh();
    }

    @Override
    public void showLines(List<String> lines) {
        apply(display.withReadoutLines(lines));
    }

    /** Writes one line (from 0) as text; false for a line beyond the cap. */
    public boolean setLine(int index, String text, int color) {
        if (!HoloDisplay.fits(index)) {
            return false;
        }
        apply(display.withLine(index, text, color, HoloModes.keepsWrittenLines(display.mode())));
        return true;
    }

    public void setLines(List<String> texts) {
        List<String> lines = new ArrayList<>();
        for (String text : texts) {
            lines.addAll(HoloText.wrap(text));
        }
        apply(display.withTexts(lines));
    }

    public void clearLines() {
        apply(display.withTexts(List.of()));
    }

    public void setColor(int color) {
        apply(display.withColor(color));
    }

    /** Shows a readout from now on and composes it at once. An unknown id is kept and shows nothing. */
    public void setSource(ResourceLocation id) {
        HoloDisplay next = display.withSource(id);
        apply(next.withReadoutLines(compose(next)));
    }

    /** The offset its readout is pinned to, or null for the nearest of the kind. */
    @Nullable
    public Vec3i pin() {
        return pin;
    }

    /** Whether an offset is one a readout can be pinned to: another block within {@code holo.sourceRange}. */
    public static boolean pinnable(Vec3i offset) {
        int range = Config.HOLO_SOURCE_RANGE.get();
        return !offset.equals(Vec3i.ZERO) && offset.distSqr(Vec3i.ZERO) <= (long) range * range;
    }

    /**
     * Pins its readout to the block at this offset from it, kept through every change of readout until {@link #unpin}; false,
     * and nothing changed, for an offset that is not {@link #pinnable}.
     */
    public boolean pinTo(Vec3i offset) {
        if (!pinnable(offset)) {
            return false;
        }
        setPin(new Vec3i(offset.getX(), offset.getY(), offset.getZ()));
        return true;
    }

    /** Back to the nearest block of the kind. */
    public void unpin() {
        setPin(null);
    }

    /**
     * A Create contraption that turns or mirrors the projector turns its pin with it, so the readout keeps the block it was
     * pinned to: the new offset is where the contraption puts that block, seen from where it puts the projector.
     */
    @Override
    public void transform(BlockEntity blockEntity, com.simibubi.create.content.contraptions.StructureTransform transform) {
        if (pin == null) {
            return;
        }
        BlockPos turned = transform.applyWithoutOffset(new BlockPos(pin)).subtract(transform.applyWithoutOffset(BlockPos.ZERO));
        pin = new Vec3i(turned.getX(), turned.getY(), turned.getZ());
        setChanged();
    }

    private void setPin(@Nullable Vec3i next) {
        if (java.util.Objects.equals(next, pin)) {
            return;
        }
        pin = next;
        setChanged();
        if (level instanceof ServerLevel server) {
            syncs++;
            server.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
            if (display.shows(HoloDisplay.Mode.READOUT)) {
                apply(display.withReadoutLines(compose(display)));
            }
        }
    }

    /** The block its readout reads now: the pinned one while it is still in reach (the range is config), else null. */
    @Nullable
    private BlockPos pinned() {
        return pin != null && pinnable(pin) ? worldPosition.offset(pin) : null;
    }

    /** What its readout shows now, read from the pinned block if there is one. */
    List<String> readoutLines() {
        return compose(display);
    }

    /** Moves on to the next readout kind, as a sneak-use does. */
    public ResourceLocation cycleSource() {
        setSource(Readouts.next(List.copyOf(ModRegistries.HOLO_READOUTS.keySet()), display.source()));
        return display.source();
    }

    public void setModel(ResourceLocation id) {
        apply(display.withModel(id));
    }

    public void setBody() {
        apply(display.withBody());
    }

    public void setShip() {
        apply(display.withShip());
    }

    /** Shows a map of this level's relays and draws its first picture at once. */
    public void setNetworkMap() {
        apply(display.withNetworkMap());
        refresh();
    }

    /** Shows a map of what the pinned (or else the nearest) Vessel Sensor sees and draws its first picture at once, for a scan's energy. */
    public void setContactMap() {
        apply(display.withContactMap());
        refresh();
    }

    /** Shows a map of the blocks around the projector and draws its first picture at once. */
    public void setMap() {
        apply(display.withMap());
        refresh();
    }

    /** The newest map picture: empty before the first. See {@link HoloMapImage}. */
    public byte[] mapImage() {
        return mapImage;
    }

    /** Blocks from the middle of the map to its edge. */
    public int mapRadius() {
        return mapRadius;
    }

    /** Takes a new picture of the blocks around; sends it only if it differs. */
    public void refreshMap() {
        if (level == null || level.isClientSide()) {
            return;
        }
        MapPicture picture = display.showsNetwork() ? networkPicture() : display.showsContacts() ? contactPicture() : blockPicture();
        if (picture.radius() != mapRadius || !Arrays.equals(picture.image(), mapImage)) {
            mapImage = picture.image();
            mapRadius = picture.radius();
            syncs++;
            ((ServerLevel) level).sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** A map's picture and how far it reaches. */
    private record MapPicture(int radius, byte[] image) {}

    /** The top blocks round the projector. */
    private MapPicture blockPicture() {
        int radius = Config.HOLO_MAP_RADIUS.get();
        return new MapPicture(radius,
                HoloMapImage.compose((x, y) -> mapPixel(level, worldPosition.getX() + HoloMapImage.offset(x, radius), worldPosition.getZ() + HoloMapImage.offset(y, radius))));
    }

    /**
     * The level's relays, zoomed out to them all. As on the contact map, places are measured from the projector in its own level's axes, so
     * on a ship each relay is turned into the ship's plot and the picture, which turns with the ship, points where the relay really is.
     */
    private MapPicture networkPicture() {
        Vec3 middle = Vec3.atCenterOf(worldPosition);
        List<HoloNetworkMap.Node> relays = relays();
        int radius = HoloNetworkMap.radius(relays, middle.x, middle.z);
        return new MapPicture(radius, HoloNetworkMap.draw(relays, middle.x, middle.z, radius, com.voidreclaimer.link.Signal.relayRange(level.getServer()), NETWORK_COLOURS));
    }

    /**
     * What the Vessel Sensor sees, for one scan's energy a picture: its reach and the vessels in it, or the reach dark when it cannot pay; with
     * no sensor, the projector's mark alone. Offsets are from the projector in its own level's axes, so on a ship they are in the ship's axes
     * and the picture, which turns with the ship, points where each vessel really is.
     */
    private MapPicture contactPicture() {
        ServerLevel server = (ServerLevel) level;
        double range = Config.VESSEL_SENSOR_RANGE.get();
        com.voidreclaimer.station.VesselSensorBlockEntity sensor = contactSensor();
        Vec3 from = sensor == null ? null : com.voidreclaimer.ship.Ships.worldCentre(server, sensor.getBlockPos());
        if (from == null) {
            int radius = HoloContactMap.radius(null, range);
            return new MapPicture(radius, HoloContactMap.draw(null, List.of(), radius, CONTACT_COLOURS));
        }
        Vec3 middle = Vec3.atCenterOf(worldPosition);
        Vec3 offset = Vec3.atCenterOf(sensor.getBlockPos()).subtract(middle);
        HoloContactMap.Sensor seen = new HoloContactMap.Sensor(offset.x, offset.z, range, sensor.spendScan());
        var ship = com.voidreclaimer.ship.Ships.shipAt(server, worldPosition);
        List<HoloContactMap.Contact> contacts = !seen.powered() ? List.of()
                : com.voidreclaimer.station.VesselContacts.inReach(server, sensor.getBlockPos(), from).stream().map(contact -> {
                    Vec3 at = ship == null ? contact.at() : ship.logicalPose().transformPositionInverse(contact.at());
                    return new HoloContactMap.Contact(at.x - middle.x, at.z - middle.z, at.y - middle.y, !contact.docked().isEmpty());
                }).toList();
        int radius = HoloContactMap.radius(seen, range);
        return new MapPicture(radius, HoloContactMap.draw(seen, contacts, radius, CONTACT_COLOURS));
    }

    /** The Vessel Sensor a contact map reads: the pinned block if it is one (nothing if not, as a readout), else the nearest in reach. */
    @Nullable
    private com.voidreclaimer.station.VesselSensorBlockEntity contactSensor() {
        if (pin == null) {
            return ReadoutKinds.nearest(level, worldPosition, com.voidreclaimer.station.VesselSensorBlockEntity.class);
        }
        BlockPos at = pinned();
        LevelChunk chunk = at == null ? null : level.getChunkSource().getChunkNow(at.getX() >> 4, at.getZ() >> 4);
        return chunk != null && chunk.getBlockEntities().get(at) instanceof com.voidreclaimer.station.VesselSensorBlockEntity sensor ? sensor : null;
    }

    /** The level's relays where they are, in the axes of the ship the projector stands on if it is on one. */
    private List<HoloNetworkMap.Node> relays() {
        ServerLevel server = (ServerLevel) level;
        var ship = com.voidreclaimer.ship.Ships.shipAt(server, worldPosition);
        return com.voidreclaimer.link.Relays.of(server).relays().stream().map(relay -> {
            Vec3 at = ship == null ? relay.position() : ship.logicalPose().transformPositionInverse(relay.position());
            return new HoloNetworkMap.Node(at.x, at.z, relay.lit());
        }).toList();
    }

    /** The top block of a column as a packed map colour; 0 for nothing there or a chunk that is not loaded. */
    private static int mapPixel(Level level, int x, int z) {
        LevelChunk chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
        if (chunk == null) {
            return 0;
        }
        int top = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x & 15, z & 15);
        BlockPos pos = new BlockPos(x, top, z);
        BlockState state = chunk.getBlockState(pos);
        return state.isAir() ? 0 : state.getMapColor(level, pos).getPackedId(MapColor.Brightness.NORMAL) & 0xFF;
    }

    /** Shows a globe and fills in its progress at once; false for a name that is not one. */
    public boolean setGlobe(String globe) {
        if (!HoloGlobes.NAMES.contains(globe)) {
            return false;
        }
        apply(display.withGlobe(globe));
        refresh();
        return true;
    }

    public void setScale(float scale) {
        apply(display.withScale(scale));
    }

    public void setHeight(float height) {
        apply(display.withHeight(height));
    }

    public void setBillboard(boolean billboard) {
        apply(display.withBillboard(billboard));
    }

    /**
     * Runs the shown mode's server work now: a readout composes its lines, a globe samples its progress, a map draws its
     * picture. A mode with none, or one that is not registered, keeps what it has.
     */
    @Override
    public void refresh() {
        HoloMode mode = HoloModes.get(display.mode());
        if (mode != null && level != null && !level.isClientSide()) {
            mode.refresh().refresh(this);
        }
    }

    /** The globe's newest progress (the {@code globe} mode's work). */
    void refreshGlobe() {
        if (level != null && level.getServer() != null) {
            apply(display.withProgress(HoloGlobes.sample(level.getServer())));
        }
    }

    private List<String> compose(HoloDisplay shown) {
        HoloReadout<?> kind = ModRegistries.HOLO_READOUTS.get(shown.source());
        if (level == null) {
            return List.of();
        }
        if (pin != null && pinned() == null) {
            // Pinned out of reach (the range was lowered): nothing, rather than the nearest.
            return List.of();
        }
        return ReadoutKinds.lines(kind, level, worldPosition, pinned());
    }

    private void apply(HoloDisplay next) {
        if (next.equals(display)) {
            return;
        }
        display = next;
        setChanged();
        if (level instanceof ServerLevel server) {
            syncs++;
            server.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** The scene computers drew on it (the server's): read by the {@code display} global's projector target. */
    public HoloScene scene() {
        return scene;
    }

    /** The scene's layers by computer: on the server its own, on a client what it was sent. Drawn only in the {@code scene} mode. */
    public Map<Integer, Map<String, com.voidreclaimer.marks.ar.ArGroup>> sceneLayers() {
        return level != null && level.isClientSide() ? sceneLayers : scene.layers();
    }

    /** One change to the scene: {@code change}'s refusal, or null when done, then sent to every client near. */
    public @Nullable String editScene(java.util.function.Function<HoloScene, String> change) {
        String why = change.apply(scene);
        // A rebooted computer's first call lets its old layers go even when the call is refused: clients must stop drawing them.
        if ((scene.takeDropped() | why == null) && level instanceof ServerLevel server) {
            syncs++;
            server.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
        return why;
    }

    /** Lets go of each computer's scene once it stops, reboots or no longer has this projector on a side; once a second. */
    private void checkScene(ServerLevel server) {
        if (scene.isEmpty() || (server.getGameTime() + worldPosition.asLong()) % 20 != 0) {
            return;
        }
        scene.boots().forEach((id, boot) -> {
            if (!HoloSceneTarget.reaches(server.getServer(), id, boot, this)) {
                editScene(held -> held.clear(id) ? null : "");
            }
        });
    }

    static void serverTick(Level level, BlockPos pos, BlockState state, HoloProjectorBlockEntity projector) {
        if (level instanceof ServerLevel server) {
            projector.checkScene(server);
        }
        HoloMode mode = HoloModes.get(projector.display.mode());
        if (mode != null && mode.due(level.getGameTime() + pos.asLong())) {
            mode.refresh().refresh(projector);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        HoloDisplay.CODEC.encodeStart(NbtOps.INSTANCE, display).resultOrPartial(LogUtils.getLogger()::warn).ifPresent(saved -> tag.put("display", saved));
        if (owner != null) {
            tag.putUUID("owner", owner);
        }
        if (pin != null) {
            tag.putIntArray("pin", new int[] {pin.getX(), pin.getY(), pin.getZ()});
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        display = tag.contains("display")
                ? HoloDisplay.CODEC.parse(NbtOps.INSTANCE, tag.get("display")).resultOrPartial(LogUtils.getLogger()::warn).orElse(HoloDisplay.EMPTY)
                : HoloDisplay.EMPTY;
        owner = tag.hasUUID("owner") ? tag.getUUID("owner") : null;
        int[] saved = tag.contains("pin", Tag.TAG_INT_ARRAY) ? tag.getIntArray("pin") : new int[0];
        pin = saved.length == 3 ? new Vec3i(saved[0], saved[1], saved[2]) : null;
        if (tag.contains("scene", Tag.TAG_BYTE_ARRAY)) {
            sceneLayers = HoloScene.decode(tag.getByteArray("scene"));
        }
        if (tag.contains("map")) {
            mapImage = tag.getByteArray("map");
            mapRadius = tag.getInt("mapRadius");
        }
        revision++;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = saveCustomOnly(registries);
        // The scene rides every update and is never saved: a program redraws it (display-holo).
        tag.putByteArray("scene", scene.encode());
        if (display.shows(HoloDisplay.Mode.MAP)) {
            tag.putByteArray("map", mapImage);
            tag.putInt("mapRadius", mapRadius);
        }
        return tag;
    }

    @Override
    public boolean addToGoggleTooltip(List<net.minecraft.network.chat.Component> tooltip, boolean isPlayerSneaking) {
        com.voidreclaimer.compat.create.GoggleNames.add(tooltip, this);
        return com.voidreclaimer.machine.MachineGoggles.goggles(tooltip, false, getBlockState().getBlock().getName(), this);
    }

    /** What it shows and how to move it on; the client has the whole display already, so it needs nothing more sent. */
    @Override
    public void addMachineLines(List<net.minecraft.network.chat.Component> lines) {
        HoloGoggles.lines(display, pin, lines);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
