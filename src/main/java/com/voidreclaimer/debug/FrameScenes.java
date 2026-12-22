package com.voidreclaimer.debug;

import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.station.GravityGeneratorBlock;
import com.voidreclaimer.station.GravityGeneratorBlockEntity;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.storage.SubLevelRemovalReason;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * The test scene {@code frames}, for bodies held in a ship's frame ({@code space.hold}): a hollow cube station with a Gravity Generator on
 * the middle of each inner face, a deck turned 45° with one, and a deck at 30° that keeps spinning, each with pigs on it. The decks'
 * fields reach 24 blocks, so a big body about 4 blocks tall fits in one and parks (the test pack's skiff), and the decks stand 40 and 96 blocks east of the cube, clear of each other's fields. Each generator has
 * an endless FE source behind it, so the fields stay on. The hold rule needs config {@code gravity.holdBodies}
 * ({@code /void_reclaimer debug holdbodies on}). Building again replaces all three, and takes any old copy of them, and their pigs, wherever they drifted to.
 */
public final class FrameScenes {
    public static final String PREFIX = "Frames ";
    public static final String TAG = "void_reclaimer.frames";
    /** What the box variant's rim pig carries besides {@link #TAG}: the one pig of the scene that stands outside the box's side. */
    public static final String RIM_TAG = "void_reclaimer.frames.rim";
    /** The cube's half size: outside 9 across, inside 7. */
    private static final int CUBE = 4;
    private static final int DECK = 4;
    /**
     * The cube's fields each reach their own side of it; a deck's one reaches the whole deck from its corner and far enough above it
     * that a big body about 4 blocks tall hanging over the deck is inside it whole, and so parks there.
     */
    private static final int CUBE_FIELD = 4;
    public static final int DECK_FIELD = 24;
    /** How far east of the cube each deck is: far enough apart that no field of radius {@link #DECK_FIELD} reaches the cube's or the other deck's. */
    public static final int DECK_AT = 40;
    public static final int SPINNER_AT = 96;
    /** How far from the cube's origin anything of the scene is built; a test looks for its pigs this far out (a rebuild looks everywhere). */
    public static final int REACH = 140;
    /**
     * The box variant's box, in the generator's own frame (a floor generator: width along the deck's x, depth along its z, height out of
     * it). It stands on the deck's middle and is narrower than the deck, so a pig on the rim is outside it: the sides can be seen, which
     * a sphere's cannot.
     */
    public static final int BOX_ACROSS = 5;
    public static final int BOX_HEIGHT = 12;
    public static final int BOX_ALONG = 5;
    /** How far across the deck the box variant's rim pig stands from the middle: past half the box's width. */
    private static final double RIM = 3.5;

    private FrameScenes() {}

    /** Builds the scene with the cube at {@code origin}; returns where to look from. */
    public static TestScenes.View build(ServerLevel level, BlockPos origin) {
        return build(level, origin, false);
    }

    /**
     * Builds the scene; with {@code box} the 45° deck's generator makes a box field ({@link #BOX_ACROSS} by {@link #BOX_HEIGHT} by
     * {@link #BOX_ALONG}, in the middle of the deck) where it makes a sphere otherwise, and a third pig stands on the deck's rim, past
     * the box's side (the owner's idea n1119o-scene-box-field).
     */
    public static TestScenes.View build(ServerLevel level, BlockPos origin, boolean box) {
        remove(level, origin);
        cube(level, origin);
        deck(level, origin.offset(DECK_AT, 0, 0), new Quaterniond().rotateX(Math.toRadians(45)), "deck", 0.0, box);
        deck(level, origin.offset(SPINNER_AT, 0, 0), new Quaterniond().rotateX(Math.toRadians(30)), "spinner", Math.toRadians(12), false);
        return new TestScenes.View(Vec3.atCenterOf(origin).add(SPINNER_AT / 2.0, 14, -70), 0f, 15f);
    }

    /**
     * Takes down the scene's ships and its pigs: every ship named for the scene wherever it drifted to, and every tagged pig in the level
     * (a pig stays where it stood when its deck went, so it is looked for everywhere and not within {@link #REACH} of the cube, the owner's
     * idea n1119o-scene-pileup), then clears the blocks the scene stands on.
     */
    public static void remove(ServerLevel level, BlockPos origin) {
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        for (var ship : List.copyOf(container.getAllSubLevels())) {
            if (!ship.isRemoved() && ship.getName() != null && ship.getName().startsWith(PREFIX)) {
                container.removeSubLevel(ship, SubLevelRemovalReason.REMOVED);
            }
        }
        List<Entity> pigs = new java.util.ArrayList<>();
        for (Entity entity : level.getAllEntities()) {
            if (entity.getTags().contains(TAG)) {
                pigs.add(entity);
            }
        }
        for (Entity entity : pigs) {
            com.voidreclaimer.space.hold.Holds.release(entity);
            entity.discard();
        }
        for (BlockPos at : BlockPos.betweenClosed(origin.offset(-8, -8, -8), origin.offset(SPINNER_AT + 12, 16, 8))) {
            if (!level.getBlockState(at).isAir()) {
                level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    }

    /** Crafts & Additions' endless FE source: behind each generator, so the scene's fields never run down while someone looks at them. */
    static final net.minecraft.resources.ResourceLocation ENDLESS_ENERGY = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("createaddition", "creative_energy");

    /**
     * A generator facing {@code facing}, its buffer full, with an endless FE source in the block behind it (the floor, wall or deck it
     * stands on). A full buffer alone lasts a minute or two at these radii, and a field that quietly goes dark reads as a bug.
     */
    static void generator(ServerLevel level, BlockPos at, Direction facing, int radius) {
        Block endless = net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(ENDLESS_ENERGY);
        if (endless != Blocks.AIR) {
            level.setBlock(at.relative(facing.getOpposite()), endless.defaultBlockState(), Block.UPDATE_ALL);
        }
        level.setBlock(at, ModBlocks.GRAVITY_GENERATOR.get().defaultBlockState().setValue(GravityGeneratorBlock.FACING, facing), Block.UPDATE_ALL);
        if (level.getBlockEntity(at) instanceof GravityGeneratorBlockEntity generator) {
            generator.setRadius(radius);
            generator.energy().receiveEnergy(generator.energyCapacity(), false);
        }
    }

    /** A Reaction Wheel Gyroscope at {@code at}, full, on an endless source under it (Create Crafts & Additions' creative energy), so a Helm can turn its ship. */
    static void gyroscope(ServerLevel level, BlockPos at) {
        Block endless = net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(ENDLESS_ENERGY);
        if (endless != Blocks.AIR) {
            level.setBlock(at.below(), endless.defaultBlockState(), Block.UPDATE_ALL);
        }
        level.setBlock(at, ModBlocks.GYROSCOPE.get().defaultBlockState(), Block.UPDATE_ALL);
        if (level.getBlockEntity(at) instanceof com.voidreclaimer.ship.GyroscopeBlockEntity gyro) {
            gyro.energy().receiveEnergy(Integer.MAX_VALUE, false);
        }
    }

    /** A generator as {@link #generator}, its field a box of the given sides in its own frame instead of a sphere. */
    private static void boxGenerator(ServerLevel level, BlockPos at, Direction facing, int across, int height, int along) {
        generator(level, at, facing, DECK_FIELD);
        if (level.getBlockEntity(at) instanceof GravityGeneratorBlockEntity generator) {
            generator.setBoxShape(true);
            generator.setBox(across, height, along);
            generator.energy().receiveEnergy(generator.energyCapacity(), false);
        }
    }

    private static net.minecraft.world.entity.animal.Pig pig(ServerLevel level, Vec3 at) {
        var pig = EntityType.PIG.create(level);
        pig.moveTo(at.x, at.y, at.z, 0f, 0f);
        pig.addTag(TAG);
        level.addFreshEntity(pig);
        return pig;
    }

    private static ServerSubLevel assemble(ServerLevel level, BlockPos seed, String name) {
        var gathered = SubLevelAssemblyHelper.gatherConnectedBlocks(seed, level, 4000, null);
        ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(level, seed, gathered.blocks(), gathered.boundingBox());
        ship.setName(PREFIX + name);
        return ship;
    }

    /** A hollow cube of iron with a generator on each inner face's middle, facing in, and two pigs inside. */
    private static void cube(ServerLevel level, BlockPos origin) {
        for (BlockPos at : BlockPos.betweenClosed(origin.offset(-CUBE, 0, -CUBE), origin.offset(CUBE, 2 * CUBE, CUBE))) {
            int x = at.getX() - origin.getX();
            int y = at.getY() - origin.getY();
            int z = at.getZ() - origin.getZ();
            if (Math.abs(x) == CUBE || y == 0 || y == 2 * CUBE || Math.abs(z) == CUBE) {
                level.setBlock(at, Blocks.IRON_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        generator(level, origin.offset(0, 1, 0), Direction.UP, CUBE_FIELD);
        generator(level, origin.offset(0, 2 * CUBE - 1, 0), Direction.DOWN, CUBE_FIELD);
        generator(level, origin.offset(-CUBE + 1, CUBE, 0), Direction.EAST, CUBE_FIELD);
        generator(level, origin.offset(CUBE - 1, CUBE, 0), Direction.WEST, CUBE_FIELD);
        generator(level, origin.offset(0, CUBE, -CUBE + 1), Direction.SOUTH, CUBE_FIELD);
        generator(level, origin.offset(0, CUBE, CUBE - 1), Direction.NORTH, CUBE_FIELD);
        assemble(level, origin, "cube");
        pig(level, Vec3.atBottomCenterOf(origin.offset(-2, 2, -2)));
        pig(level, Vec3.atBottomCenterOf(origin.offset(2, 5, 2)));
    }

    /**
     * A deck with a generator on it, turned and maybe spinning, and two pigs dropped onto it; with {@code box} the generator stands on the
     * deck's middle with a box field, and a third pig is dropped past the box's side.
     */
    private static void deck(ServerLevel level, BlockPos middle, Quaterniond turn, String name, double spin, boolean box) {
        for (BlockPos at : BlockPos.betweenClosed(middle.offset(-DECK, 0, -DECK), middle.offset(DECK, 0, DECK))) {
            level.setBlock(at, Blocks.IRON_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        if (box) {
            boxGenerator(level, middle.offset(0, 1, 0), Direction.UP, BOX_ACROSS, BOX_HEIGHT, BOX_ALONG);
        } else {
            generator(level, middle.offset(-DECK + 1, 1, -DECK + 1), Direction.UP, DECK_FIELD);
        }
        ServerSubLevel ship = assemble(level, middle, name);
        Vec3 topMiddle = ship.logicalPose().transformPositionInverse(new Vec3(middle.getX() + 0.5, middle.getY() + 1.0, middle.getZ() + 0.5));
        RigidBodyHandle handle = RigidBodyHandle.of(ship);
        handle.teleport(new Vector3d(ship.logicalPose().position()), turn);
        if (spin != 0.0) {
            Vec3 up = ship.logicalPose().transformNormal(new Vec3(0, 1, 0)).normalize();
            handle.addLinearAndAngularVelocity(new Vector3d(), new Vector3d(up.x, up.y, up.z).mul(spin));
            com.voidreclaimer.ship.motion.ShipG.reset(ship);
        }
        // Dropped from a block and a half above the deck, as the turned deck has it.
        for (Vec3 local : List.of(topMiddle.add(1.5, 1.5, 1.5), topMiddle.add(-1.5, 1.5, 2.0))) {
            pig(level, ship.logicalPose().transformPosition(local));
        }
        if (box) {
            pig(level, ship.logicalPose().transformPosition(topMiddle.add(RIM, 1.5, 0.0))).addTag(RIM_TAG);
        }
    }

    /** The ships the scene built. */
    public static List<ServerSubLevel> ships(ServerLevel level) {
        return SubLevelContainer.getContainer(level).getAllSubLevels().stream()
                .filter(ship -> ship instanceof ServerSubLevel && !ship.isRemoved() && ship.getName() != null && ship.getName().startsWith(PREFIX))
                .map(ship -> (ServerSubLevel) ship).toList();
    }
}
