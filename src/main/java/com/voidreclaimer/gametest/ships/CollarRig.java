package com.voidreclaimer.gametest.ships;

import com.voidreclaimer.hull.tube.TubeBlock;
import com.voidreclaimer.hull.tube.TubeKind;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.station.DockingCollarBlock;
import com.voidreclaimer.station.DockingCollarBlockEntity;
import com.voidreclaimer.station.StationAssembly;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * Two short tubes for a test of Docking Collars, along z from {@code pos}: a station with a Docking Collar that faces south, and a shuttle whose own
 * collar is brought up to it. Behind each collar the tube is capped, and the shuttle has a chest
 * with five diamonds behind its cap. Nothing is docked yet.
 */
final class CollarRig {
    private final GameTestHelper helper;
    final ServerLevel space;
    private final BlockPos pos;
    final String station;
    final String shuttle;

    /** Nothing built. */
    private CollarRig(GameTestHelper helper, BlockPos pos) {
        this.helper = helper;
        this.space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        this.pos = pos;
        this.station = "vr_test_" + pos.getX() + "_station";
        this.shuttle = "vr_test_" + pos.getX() + "_shuttle";
    }

    /** The shuttle's collar looks {@code way} aboard it, with its box to {@code box}; it is brought face to face with the station's. */
    CollarRig(GameTestHelper helper, BlockPos pos, Direction way, Direction box) {
        this(helper, pos);
        var built = StationRigs.anchorStation(space.getServer(), space, pos, station, 1, (level, top) -> {
            put(pos.south(2), TubeKind.CAP, Direction.SOUTH, null);
            put(pos.south(3), TubeKind.COLLAR, Direction.SOUTH, Direction.DOWN);
        });
        helper.assertTrue(built == StationAssembly.Result.ASSEMBLED, "the station: " + built);
        BlockPos middle = pos.south(8);
        List<BlockPos> blocks = new ArrayList<>(put(middle, TubeKind.COLLAR, way, box));
        blocks.addAll(put(middle.relative(way, -1), TubeKind.CAP, way, null));
        BlockPos chest = middle.relative(way, -2);
        space.setBlockAndUpdate(chest, Blocks.CHEST.defaultBlockState());
        ((ChestBlockEntity) space.getBlockEntity(chest)).setItem(4, new ItemStack(Items.DIAMOND, 5));
        blocks.add(chest);
        BoundingBox3i round = new BoundingBox3i(middle, middle);
        blocks.forEach(at -> round.expandTo(at.getX(), at.getY(), at.getZ()));
        ServerSubLevel ship = SubLevelAssemblyHelper.assembleBlocks(space, blocks.getFirst(), blocks, round);
        helper.assertTrue(ship != null, "no shuttle");
        ship.setName(shuttle);
        bring(Vec3.ZERO, yawTo(way), 0);
    }

    /** The degrees that turn a shuttle whose collar looks {@code way} so that it looks north, at the station's. */
    private static double yawTo(Direction way) {
        return way.toYRot() - Direction.NORTH.toYRot();
    }

    /** The same two, built before the server's restart. */
    static CollarRig found(GameTestHelper helper, BlockPos pos) {
        return new CollarRig(helper, pos);
    }

    /** A narrow part whose canonical east looks {@code way}, a collar's box to {@code box} of it: its blocks. */
    private List<BlockPos> put(BlockPos start, TubeKind kind, Direction way, Direction box) {
        return put(space, start, kind, way, box);
    }

    static List<BlockPos> put(ServerLevel space, BlockPos start, TubeKind kind, Direction way, Direction box) {
        TubeBlock block = (TubeBlock) ModBlocks.TUBES.get(ModBlocks.tube(kind, 3)).get();
        var turns = block.part().turns();
        for (int turn = 0; turn < turns.size(); turn++) {
            // A cap's one open end is behind it, so it looks away from its tube.
            Direction looks = kind == TubeKind.CAP ? way.getOpposite() : way;
            if (turns.get(turn).turn(Direction.EAST) != looks || box != null && turns.get(turn).turn(Direction.DOWN) != box) {
                continue;
            }
            List<BlockPos> set = new ArrayList<>();
            for (int spot = 0; spot < block.part().cells().size(); spot++) {
                Vec3i cell = turns.get(turn).turn(block.part().cells().get(spot));
                space.setBlock(start.offset(cell), block.state(turn, spot), Block.UPDATE_ALL);
                set.add(start.offset(cell));
            }
            return set;
        }
        throw new IllegalStateException("no way to turn a " + kind + " to " + way);
    }

    boolean flies(String name) {
        return StationGameTests.shipNamed(space, name) != null;
    }

    ServerSubLevel ship(String name) {
        ServerSubLevel ship = StationGameTests.shipNamed(space, name);
        helper.assertTrue(ship != null, "no ship named " + name);
        return ship;
    }

    /** The collars aboard the ship named {@code name}. */
    List<DockingCollarBlockEntity> collars(String name) {
        return StationAssembly.blocksOf(space, ship(name)).stream().map(space::getBlockEntity).filter(DockingCollarBlockEntity.class::isInstance)
                .map(DockingCollarBlockEntity.class::cast).toList();
    }

    /** The one collar aboard the ship named {@code name}. */
    DockingCollarBlockEntity collar(String name) {
        List<DockingCollarBlockEntity> found = collars(name);
        helper.assertTrue(found.size() == 1, found.size() + " collars aboard " + name + ", not one");
        return found.getFirst();
    }

    /** The collar aboard the station that holds the shuttle, or the one that does not. */
    DockingCollarBlockEntity docked(boolean holds) {
        List<DockingCollarBlockEntity> found = collars(station).stream().filter(collar -> collar.isDocked() == holds).toList();
        helper.assertTrue(found.size() == 1, found.size() + " collars aboard " + station + " with isDocked() " + holds + ", not one");
        return found.getFirst();
    }

    /** How many diamonds are in chests aboard the ship named {@code name}. */
    int diamonds(String name) {
        return StationAssembly.blocksOf(space, ship(name)).stream().map(space::getBlockEntity)
                .filter(ChestBlockEntity.class::isInstance).map(ChestBlockEntity.class::cast)
                .mapToInt(chest -> chest.countItem(Items.DIAMOND)).sum();
    }

    /** What is wrong with the collar at {@code collar} docked to another: its blocks, its opening, and the closed room through both. Empty when nothing is. */
    String wrongWithTheWay(DockingCollarBlockEntity collar) {
        DockingCollarBlockEntity other = collar.met();
        if (other == null) {
            return "no collar meets the one at " + collar.getBlockPos().toShortString();
        }
        BlockState here = space.getBlockState(collar.opening());
        BlockState there = space.getBlockState(collar.front());
        var room = com.voidreclaimer.hull.AirlockRoom.around(space, collar.opening());
        return collar.isWhole() && other.isWhole() && here.isAir() && there.isAir() && room.closed() ? "" : "whole: " + collar.isWhole() + " and " + other.isWhole()
                + ", the way through: " + here + " and " + there + ", the room: " + room;
    }

    /**
     * Lays the shuttle so that its collar's opening is {@code off} from the block before the station's, itself turned by {@code yaw} degrees from how it
     * was built and then by {@code roll} round the line between the two; still.
     */
    void bring(Vec3 off, double yaw, double roll) {
        ServerSubLevel ship = ship(shuttle);
        var pose = ship.logicalPose();
        Vector3d arm = new Vector3d();
        Vec3 opening = Vec3.atCenterOf(collar(shuttle).opening());
        pose.transformPosition(new Vector3d(opening.x, opening.y, opening.z), arm).sub(pose.position());
        new Quaterniond(pose.orientation()).conjugate().transform(arm);
        Quaterniond turn = new Quaterniond().rotateZ(Math.toRadians(roll)).rotateY(Math.toRadians(yaw));
        turn.transform(arm);
        Vec3 to = ship(station).logicalPose().transformPosition(Vec3.atCenterOf(collars(station).getFirst().front())).add(off);
        RigidBodyHandle.of(ship).teleport(new Vector3d(to.x - arm.x, to.y - arm.y, to.z - arm.z), turn);
    }

    void remove() {
        for (String name : List.of(shuttle, station)) {
            if (flies(name)) {
                StationRigs.remove(space.getServer(), space, pos, name);
            }
        }
    }
}
