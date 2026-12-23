package com.voidreclaimer.hull;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.VoidReclaimer;
import io.netty.buffer.ByteBuf;
import io.netty.handler.codec.DecoderException;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.IntPredicate;
import javax.annotation.Nullable;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.VarInt;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * What a carved block is made of: 128 flat pieces, each of one block or empty (the owner's answer of 2026-12-22). A piece is a quarter of a
 * block wide and high and an eighth thick; {@link #thin} says which way they are thin. It is kept as it stands facing north, and the block's
 * state turns it, so it is thin up and down (Y) or north and south (Z) here, and east and west only once turned.
 *
 * <p>Never changed: {@link #with} makes another. Two that look alike are equal, whatever was cut in what order, so their items stack.
 */
public final class Carving {
    public static final int PIECES = 128;
    /** How many pieces lie side by side, and how many through the thickness. */
    public static final int WIDE = 4;
    public static final int DEEP = 8;
    /** The pieces of a half cube: half the block's width, height and depth. */
    private static final int HALF_CUBE = PIECES / 8;

    /** What a piece is called that was saved with no name that can be read. */
    private static final ResourceLocation GONE = VoidReclaimer.id("unknown");

    /**
     * One block pieces are cut from, in the state they show. One whose block is gone with its mod has no {@code state}, and is kept as saved
     * (extensibility rule 9).
     */
    public record Material(@Nullable BlockState state, CompoundTag saved) {
        static final Codec<Material> CODEC = CompoundTag.CODEC.xmap(Material::read, Material::saved);

        public static Material of(BlockState state) {
            return new Material(state, (CompoundTag) BlockState.CODEC.encodeStart(NbtOps.INSTANCE, state).getOrThrow());
        }

        private static Material read(CompoundTag saved) {
            BlockState state = BlockState.CODEC.parse(NbtOps.INSTANCE, saved).result().filter(s -> !s.isAir() && !wearsAnother(s)).orElse(null);
            // Written anew when it can be read: one saved before its block had a property it has now is the same material as one cut today.
            return state == null ? new Material(null, saved) : of(state);
        }

        /** The id of its block, also of one that is gone. */
        public ResourceLocation id() {
            ResourceLocation id = state != null ? BuiltInRegistries.BLOCK.getKey(state.getBlock()) : ResourceLocation.tryParse(saved.getString("Name"));
            return id == null ? GONE : id;
        }

        /** A block that looks like others by where it stands is no material: here it would ask itself what it looks like, without end. */
        static boolean wearsAnother(BlockState state) {
            return state.getBlock() instanceof CarvedBlock || state.getBlock() instanceof CoverFrame;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Material material && saved.equals(material.saved);
        }

        @Override
        public int hashCode() {
            return saved.hashCode();
        }
    }

    public static final Codec<Carving> CODEC = RecordCodecBuilder.<Carving>create(in -> in.group(
            Direction.Axis.CODEC.fieldOf("thin").forGetter(Carving::thin),
            Material.CODEC.listOf().fieldOf("materials").forGetter(Carving::materials),
            Codec.BYTE_BUFFER.fieldOf("pieces").forGetter(c -> ByteBuffer.wrap(c.pieces.clone()))).apply(in, (thin, materials, pieces) -> {
                byte[] read = new byte[pieces.remaining()];
                pieces.duplicate().get(read);
                return new Carving(thin, materials, read);
            })).validate(Carving::check);
    /** Far smaller than what is saved, for a carver sends several at once: a block state goes as its number, only one that is gone as its whole tag. */
    public static final StreamCodec<ByteBuf, Carving> STREAM_CODEC = StreamCodec.of(Carving::write, Carving::read);

    private final Direction.Axis thin;
    private final List<Material> materials;
    /** By {@link #index}: 0 for an empty place, else the number of its material, from 1; as unsigned bytes, for each piece may be of its own. */
    private final byte[] pieces;
    @Nullable
    private VoxelShape shape;

    private Carving(Direction.Axis thin, List<Material> materials, byte[] pieces) {
        this.thin = thin;
        this.materials = List.copyOf(materials);
        this.pieces = pieces;
    }

    private static void write(ByteBuf to, Carving carving) {
        to.writeBoolean(carving.thin == Direction.Axis.Y);
        VarInt.write(to, carving.materials.size());
        for (Material each : carving.materials) {
            VarInt.write(to, each.state() == null ? 0 : Block.getId(each.state()) + 1);
            if (each.state() == null) {
                ByteBufCodecs.COMPOUND_TAG.encode(to, each.saved());
            }
        }
        to.writeBytes(carving.pieces);
    }

    private static Carving read(ByteBuf from) {
        Direction.Axis thin = from.readBoolean() ? Direction.Axis.Y : Direction.Axis.Z;
        int count = VarInt.read(from);
        if (count > PIECES) {
            // Before any is read: each is one byte to send and a tag to keep.
            throw new DecoderException("a carving of " + count + " blocks");
        }
        List<Material> materials = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            int id = VarInt.read(from);
            // Through what a saved one goes through: air and a block that looks like others are none.
            materials.add(id == 0 ? Material.read(ByteBufCodecs.COMPOUND_TAG.decode(from)) : Material.read(Material.of(Block.stateById(id - 1)).saved()));
        }
        byte[] pieces = new byte[PIECES];
        from.readBytes(pieces);
        return check(new Carving(thin, materials, pieces)).getOrThrow(DecoderException::new);
    }

    private static DataResult<Carving> check(Carving read) {
        if (read.thin == Direction.Axis.X || read.pieces.length != PIECES) {
            return DataResult.error(() -> "a carving of " + read.pieces.length + " pieces, thin along " + read.thin);
        }
        if (read.materials.size() > PIECES) {
            return DataResult.error(() -> "a carving of " + read.materials.size() + " blocks");
        }
        for (byte piece : read.pieces) {
            if ((piece & 0xFF) > read.materials.size()) {
                return DataResult.error(() -> "a piece of material " + (piece & 0xFF) + " of " + read.materials.size());
            }
        }
        return DataResult.success(read);
    }

    /** No pieces at all, to put some in; no block is ever left so. */
    public static Carving empty(Direction.Axis thin) {
        return new Carving(thin, List.of(), new byte[PIECES]);
    }

    /** A whole block of {@code state}. */
    public static Carving full(Direction.Axis thin, BlockState state) {
        return empty(thin).with(piece -> true, state);
    }

    public Direction.Axis thin() {
        return thin;
    }

    /** What it is made of, in the order of their first pieces. */
    public List<Material> materials() {
        return materials;
    }

    /** How many pieces lie along {@code axis}. */
    public int size(Direction.Axis axis) {
        return axis == thin ? DEEP : WIDE;
    }

    /** The number of the piece at these places, each counted from the west, the foot and the north. */
    public int index(int x, int y, int z) {
        return x + WIDE * (z + size(Direction.Axis.Z) * y);
    }

    /** The place of a piece along {@code axis}. */
    public int place(int piece, Direction.Axis axis) {
        int deep = size(Direction.Axis.Z);
        return switch (axis) {
            case X -> piece % WIDE;
            case Z -> piece / WIDE % deep;
            case Y -> piece / WIDE / deep;
        };
    }

    /** The piece a point of the block (0 to 1 each way) is in; one on its far edge is in the last. */
    public int pieceAt(double x, double y, double z) {
        return index(placeOf(x, Direction.Axis.X), placeOf(y, Direction.Axis.Y), placeOf(z, Direction.Axis.Z));
    }

    /** The middle of a piece, in blocks. */
    net.minecraft.world.phys.Vec3 middle(int piece) {
        return new net.minecraft.world.phys.Vec3((place(piece, Direction.Axis.X) + 0.5) / WIDE, (place(piece, Direction.Axis.Y) + 0.5) / size(Direction.Axis.Y),
                (place(piece, Direction.Axis.Z) + 0.5) / size(Direction.Axis.Z));
    }

    private int placeOf(double at, Direction.Axis axis) {
        int size = size(axis);
        return Math.clamp((long) Math.floor(at * size), 0, size - 1);
    }

    /** What the piece is of; null for an empty place. */
    @Nullable
    public Material at(int piece) {
        return pieces[piece] == 0 ? null : materials.get(materialAt(piece));
    }

    /** The number of the piece's material in {@link #materials}; -1 for an empty place. */
    public int materialAt(int piece) {
        return (pieces[piece] & 0xFF) - 1;
    }

    /** This with every piece {@code which} names made of {@code state}, or cut out where that is null. */
    public Carving with(IntPredicate which, @Nullable BlockState state) {
        Material material = state == null ? null : Material.of(state);
        Material[] now = new Material[PIECES];
        for (int piece = 0; piece < PIECES; piece++) {
            now[piece] = which.test(piece) ? material : at(piece);
        }
        return of(thin, now);
    }

    /** The materials numbered by their first pieces, so that equal looks are equal carvings. */
    static Carving of(Direction.Axis thin, Material[] by) {
        Map<Material, Integer> numbers = new LinkedHashMap<>();
        byte[] pieces = new byte[PIECES];
        for (int piece = 0; piece < PIECES; piece++) {
            if (by[piece] != null) {
                pieces[piece] = (byte) (numbers.computeIfAbsent(by[piece], m -> numbers.size()) + 1);
            }
        }
        return new Carving(thin, new ArrayList<>(numbers.keySet()), pieces);
    }

    /** How many pieces it has. */
    public int count() {
        int count = 0;
        for (byte piece : pieces) {
            count += piece == 0 ? 0 : 1;
        }
        return count;
    }

    /** How many pieces of each material it has, in the order of {@link #materials}. */
    public Map<Material, Integer> counts() {
        Map<Material, Integer> counts = new LinkedHashMap<>();
        for (int piece = 0; piece < PIECES; piece++) {
            if (at(piece) != null) {
                counts.merge(at(piece), 1, Integer::sum);
            }
        }
        return counts;
    }

    /** The block it is a whole one of, uncut and of one readable material; empty otherwise. */
    public Optional<BlockState> whole() {
        return materials.size() == 1 && count() == PIECES ? Optional.ofNullable(materials.get(0).state()) : Optional.empty();
    }

    /**
     * Which of its eight half cubes a body and a ship bump into, a bit each (1 for east, 2 for south, 4 for the top): Sable makes one
     * collision for each block state, so the pieces themselves can't be there. One counts from a quarter full; where none is, the fullest do.
     * 0 only for no pieces at all.
     */
    public int halves() {
        int[] filled = new int[8];
        for (int piece = 0; piece < PIECES; piece++) {
            if (pieces[piece] != 0) {
                filled[half(piece, Direction.Axis.X) | half(piece, Direction.Axis.Z) << 1 | half(piece, Direction.Axis.Y) << 2]++;
            }
        }
        int least = Math.min(HALF_CUBE / 4, Arrays.stream(filled).max().orElse(0));
        int halves = 0;
        for (int i = 0; i < 8; i++) {
            halves |= least > 0 && filled[i] >= least ? 1 << i : 0;
        }
        return halves;
    }

    private int half(int piece, Direction.Axis axis) {
        return place(piece, axis) * 2 / size(axis);
    }

    /** Its exact outline, facing north: what a look finds and what is drawn round it. */
    public VoxelShape shape() {
        VoxelShape made = shape;
        if (made == null) {
            made = Shapes.empty();
            int deep = size(Direction.Axis.Z);
            for (int y = 0; y < size(Direction.Axis.Y); y++) {
                for (int z = 0; z < deep; z++) {
                    // A row of pieces from west to east is one box.
                    for (int x = 0; x < WIDE; x++) {
                        int from = x;
                        while (x < WIDE && pieces[index(x, y, z)] != 0) {
                            x++;
                        }
                        if (x > from) {
                            made = Shapes.joinUnoptimized(made, box(from, x, y, y + 1, z, z + 1), net.minecraft.world.phys.shapes.BooleanOp.OR);
                        }
                    }
                }
            }
            shape = made = made.optimize();
        }
        return made;
    }

    private VoxelShape box(int x0, int x1, int y0, int y1, int z0, int z1) {
        double high = size(Direction.Axis.Y);
        double deep = size(Direction.Axis.Z);
        return Shapes.box(x0 / (double) WIDE, y0 / high, z0 / deep, x1 / (double) WIDE, y1 / high, z1 / deep);
    }

    @Override
    public boolean equals(Object other) {
        return this == other || other instanceof Carving carving && thin == carving.thin && Arrays.equals(pieces, carving.pieces) && materials.equals(carving.materials);
    }

    @Override
    public int hashCode() {
        return 31 * Arrays.hashCode(pieces) + materials.hashCode();
    }

    @Override
    public String toString() {
        return "Carving[" + count() + " pieces of " + materials.stream().map(Material::saved).toList() + ", thin along " + thin + "]";
    }
}
