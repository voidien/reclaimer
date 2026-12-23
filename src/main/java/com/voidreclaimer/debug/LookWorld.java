package com.voidreclaimer.debug;

import com.voidreclaimer.Config;
import com.voidreclaimer.asteroid.AsteroidChunkGenerator;
import com.voidreclaimer.asteroid.AsteroidField;
import com.voidreclaimer.asteroid.HollowLocator;
import com.voidreclaimer.control.BlockNames;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.relic.RelicField;
import com.voidreclaimer.relic.Relics;
import com.voidreclaimer.relic.WreckLights;
import com.voidreclaimer.station.StationAssembly;
import com.voidreclaimer.station.StationCoreBlockEntity;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * The look world, {@code /void_reclaimer scene owed} (the owner's "Build it" on n1212b-idea-look-world): one call builds, through the real
 * code, a row of stops running east, each {@link LookWorldLayout#GAP} blocks from the next: a small station (a Station Core, assembled, with
 * a renamed Gravity Generator), the wreck props and lights, one heavy part of each kind, then every wreck design as {@code relic build}
 * builds it. A geode is found, not built: the nearest real one, as {@code asteroid locate geode} finds it. The command lists every stop
 * with where to stand to look at it, so a batch client look is one scene and one {@code /tp} and photo a stop.
 */
public final class LookWorld {
    /** The look station's name; a station of this name already afloat is gone back to, never built again. */
    public static final String STATION_NAME = "Look Station";
    /** The name the station's Gravity Generator is given, through the Control tab's own rename. */
    public static final String GENERATOR_NAME = "Look Generator";
    /** Blocks between two blocks of the props and the heavy parts stops. */
    private static final int SHELF = 4;
    /** Blocks of air kept round each stop, so an asteroid the row runs through does not hide it. */
    private static final int CLEAR = 3;
    /** How far back from a stop's south side the place to look from stands, and how high over it. */
    private static final int LOOK_BACK = 14;
    private static final int LOOK_UP = 8;

    /**
     * One stop: what it is, its anchor, the block a check looks for and where that block is ({@code key} is the station's Station Core
     * before assembly; null for a stop that built nothing), and where to stand to look at it.
     */
    public record Stop(String name, BlockPos at, @Nullable BlockPos key, @Nullable Block keyBlock, Vec3 look, List<String> notes) {
        /** The chat line naming the stop and where it is. */
        public String line(int number) {
            return number + ". " + name + " at " + at.toShortString() + "; look from /tp @s " + (int) Math.floor(look.x) + " " + (int) Math.floor(look.y)
                    + " " + (int) Math.floor(look.z) + " 0 20";
        }
    }

    /** What a build made: every stop, in row order, and where the player is put. */
    public record Built(List<Stop> stops, TestScenes.View view) {
        /** The command's reply: one line a stop, and a stop's own notes under it. */
        public List<String> lines() {
            List<String> lines = new ArrayList<>();
            lines.add("The look world: " + stops.size() + " stops, running east");
            for (int stop = 0; stop < stops.size(); stop++) {
                lines.add(stops.get(stop).line(stop + 1));
                stops.get(stop).notes().forEach(note -> lines.add("   " + note));
            }
            return lines;
        }
    }

    /** One stop's blocks, built round its anchor at the row's start, before it is moved to its place. */
    private record Planned(String name, List<Relics.Placed> blocks, @Nullable Relics.Placed key, @Nullable Relics.Entry wreck) {}

    private LookWorld() {}

    /** Builds the look world round {@code origin} in deep space; {@code owner} owns its station, and may be null in a test. */
    public static Built build(ServerLevel space, BlockPos origin, @Nullable UUID owner) {
        List<Planned> planned = new ArrayList<>();
        planned.add(new Planned("Station (" + STATION_NAME + ", its Gravity Generator named " + GENERATOR_NAME + ")", stationBlocks(origin), null, null));
        planned.add(shelf("Wreck props and lights", origin, propsAndLights()));
        planned.add(shelf("Heavy parts, one of each kind", origin, heavyParts(space)));
        List<Relics.Entry> designs = new ArrayList<>(Relics.designs(space.registryAccess()));
        designs.sort(Comparator.comparing(entry -> entry.id().toString()));
        for (Relics.Entry entry : designs) {
            planned.add(wreck(space, origin, entry));
        }
        List<LookWorldLayout.Extent> extents = planned.stream().map(stop -> extent(stop.blocks(), origin)).toList();
        int[] anchors = LookWorldLayout.anchors(extents, LookWorldLayout.GAP);
        List<Stop> stops = new ArrayList<>();
        for (int i = 0; i < planned.size(); i++) {
            Planned stop = planned.get(i);
            int east = anchors[i];
            List<Relics.Placed> moved = stop.blocks().stream().map(block -> moved(block, east)).toList();
            BlockPos at = origin.east(east);
            clear(space, moved);
            if (i == 0) {
                stops.add(station(space, at, moved, owner, stop.name()));
                continue;
            }
            if (stop.wreck() != null) {
                // A wreck's blocks, lockers' loot and core kinds go in as a wreck in the field does.
                Relics.write(space, stop.wreck(), moved, pos -> true);
            } else {
                moved.forEach(block -> space.setBlock(block.at(), block.state(), Block.UPDATE_ALL));
            }
            Relics.Placed key = stop.key() == null ? null : moved(stop.key(), east);
            stops.add(new Stop(stop.name(), at, key == null ? null : key.at(), key == null ? null : key.state().getBlock(), look(moved, at),
                    notes(stop, moved)));
        }
        Stop geode = geode(space, origin);
        if (geode != null) {
            stops.add(geode);
        }
        Vec3 first = stops.get(0).look();
        return new Built(List.copyOf(stops), new TestScenes.View(first, 0f, 20f));
    }

    /** A wreck stop's name: its design and kind. The stops run: the station, the props, the heavy parts, then one wreck a design by id. */
    public static String wreckName(Relics.Entry entry) {
        return "Wreck " + entry.id() + " (" + entry.design().kind().getPath() + ")";
    }

    private static Planned wreck(ServerLevel space, BlockPos origin, Relics.Entry entry) {
        // The same spot every time, so building again builds the same wreck over itself.
        RelicField.Spot spot = new RelicField.Spot(0, 0, origin, entry.id().hashCode(), 0);
        List<Relics.Placed> blocks = Relics.build(space.getServer(), spot, entry);
        Relics.Placed key = blocks.stream().filter(block -> !block.state().isAir()).findFirst().orElse(null);
        return new Planned(wreckName(entry), blocks, key, entry);
    }

    /** The props in {@code #void_reclaimer:relic_props}, then each kind of a wreck's working light. */
    private static List<BlockState> propsAndLights() {
        List<BlockState> states = new ArrayList<>();
        BuiltInRegistries.BLOCK.getTagOrEmpty(ModBlocks.RELIC_PROPS).forEach(holder -> states.add(holder.value().defaultBlockState()));
        for (int kind = 0; kind < WreckLights.KINDS; kind++) {
            states.add(Relics.lightBlock(kind).defaultBlockState());
        }
        return states;
    }

    /** One of each block any design names as a heavy part, in design order. */
    private static List<BlockState> heavyParts(ServerLevel space) {
        Set<Block> seen = new LinkedHashSet<>();
        List<BlockState> states = new ArrayList<>();
        List<Relics.Entry> designs = new ArrayList<>(Relics.designs(space.registryAccess()));
        designs.sort(Comparator.comparing(entry -> entry.id().toString()));
        for (Relics.Entry entry : designs) {
            for (BlockState part : entry.design().heavyParts()) {
                if (seen.add(part.getBlock())) {
                    states.add(part);
                }
            }
        }
        return states;
    }

    /** A pale floor with each block standing on it, {@link #SHELF} blocks apart. The first block is the key. */
    private static Planned shelf(String name, BlockPos origin, List<BlockState> states) {
        List<Relics.Placed> blocks = new ArrayList<>();
        int length = Math.max(1, (states.size() - 1) * SHELF + 1);
        for (int x = -1; x <= length; x++) {
            for (int z = -2; z <= 2; z++) {
                blocks.add(new Relics.Placed(origin.offset(x, -1, z), Blocks.WHITE_CONCRETE.defaultBlockState(), null));
            }
        }
        Relics.Placed key = null;
        for (int i = 0; i < states.size(); i++) {
            Relics.Placed block = new Relics.Placed(origin.east(i * SHELF), states.get(i), null);
            blocks.add(block);
            if (key == null) {
                key = block;
            }
        }
        return new Planned(name, blocks, key, null);
    }

    /** A wreck names its crawlspace's cache, its locked room's cache and door, and its heavy parts, as {@code relic build} does; a shelf each block on it. With where each stands. */
    private static List<String> notes(Planned stop, List<Relics.Placed> moved) {
        List<String> notes = new ArrayList<>();
        if (stop.wreck() != null) {
            if (stop.key() == null) {
                notes.add("nothing built: the design has no shape");
            }
            for (Relics.Placed mark : Relics.landmarks(stop.wreck(), moved)) {
                String what = Relics.landmarkName(stop.wreck(), mark);
                notes.add((what != null ? what : "heavy part " + BuiltInRegistries.BLOCK.getKey(mark.state().getBlock()).getPath())
                        + " at " + mark.at().getX() + " " + mark.at().getY() + " " + mark.at().getZ());
            }
            return notes;
        }
        for (Relics.Placed block : moved) {
            if (!block.state().is(Blocks.WHITE_CONCRETE)) {
                notes.add(BuiltInRegistries.BLOCK.getKey(block.state().getBlock()).getPath() + " at " + block.at().getX() + " " + block.at().getY() + " " + block.at().getZ());
            }
        }
        return notes;
    }

    /** The station's deck, its Station Core and its Gravity Generator, before assembly. */
    private static List<Relics.Placed> stationBlocks(BlockPos origin) {
        List<Relics.Placed> blocks = new ArrayList<>();
        for (int a = -4; a <= 4; a++) {
            for (int b = -2; b <= 2; b++) {
                blocks.add(new Relics.Placed(origin.offset(a, -1, b), Blocks.IRON_BLOCK.defaultBlockState(), null));
            }
        }
        blocks.add(new Relics.Placed(origin, ModBlocks.STATION_CORE.get().defaultBlockState(), null));
        blocks.add(new Relics.Placed(origin.west(2), ModBlocks.GRAVITY_GENERATOR.get().defaultBlockState(), null));
        return blocks;
    }

    /** Builds and assembles the station, as the {@code station} scene does, unless one of its name is already afloat. */
    private static Stop station(ServerLevel space, BlockPos at, List<Relics.Placed> blocks, @Nullable UUID owner, String name) {
        // Asked of Sable directly: the station list only catches up on the next server tick.
        boolean built = SubLevelContainer.getContainer(space).getAllSubLevels().stream()
                .anyMatch(ship -> !ship.isRemoved() && STATION_NAME.equals(ship.getName()));
        List<String> notes = new ArrayList<>();
        if (built) {
            notes.add("already afloat: gone back to, not built again");
        } else {
            blocks.forEach(block -> space.setBlock(block.at(), block.state(), Block.UPDATE_ALL));
            if (space.getBlockEntity(at.west(2)) instanceof net.minecraft.world.level.block.entity.BlockEntity generator) {
                BlockNames.rename(generator, GENERATOR_NAME, null);
            }
            if (space.getBlockEntity(at) instanceof StationCoreBlockEntity core) {
                core.setStationName(STATION_NAME);
                core.setOwner(owner);
                StationAssembly.assemble(core);
            }
        }
        notes.add("Station Core at " + at.getX() + " " + at.getY() + " " + at.getZ() + ", " + GENERATOR_NAME + " 2 blocks west");
        return new Stop(name, at, at, ModBlocks.STATION_CORE.get(), look(blocks, at), notes);
    }

    /** The nearest real geode to the row, found as {@code asteroid locate geode} finds it; null when none lies within its reach. */
    @Nullable
    private static Stop geode(ServerLevel space, BlockPos origin) {
        Vec3 spawn = new Vec3(Config.SPAWN_X.get() + 0.5, Config.SPAWN_Y.get(), Config.SPAWN_Z.get() + 0.5);
        AsteroidField field = new AsteroidField(space.getSeed(), spawn, AsteroidChunkGenerator.SPAWN_CLEARANCE);
        HollowLocator.Found found = HollowLocator.nearest(field, Vec3.atCenterOf(origin), HollowLocator.RINGS, Config.HOLLOW_SHARE.get(),
                Config.ICE_CACHE_SHARE.get(), false, space.getMinBuildHeight(), space.getMaxBuildHeight() - 1);
        if (found == null) {
            return null;
        }
        BlockPos cavern = BlockPos.containing(found.cavern());
        BlockPos mouth = BlockPos.containing(found.mouth());
        return new Stop("Geode (the nearest real one, not built)", cavern, null, null, Vec3.atCenterOf(mouth),
                List.of("its crack's mouth at " + mouth.getX() + " " + mouth.getY() + " " + mouth.getZ()));
    }

    /** How far east and west of {@code origin} a stop's blocks reach. */
    private static LookWorldLayout.Extent extent(List<Relics.Placed> blocks, BlockPos origin) {
        int min = 0;
        int max = 0;
        for (Relics.Placed block : blocks) {
            min = Math.min(min, block.at().getX() - origin.getX());
            max = Math.max(max, block.at().getX() - origin.getX());
        }
        return new LookWorldLayout.Extent(min, max);
    }

    private static Relics.Placed moved(Relics.Placed block, int east) {
        return new Relics.Placed(block.at().east(east), block.state(), block.tag(), block.loot());
    }

    /** Air round a stop's blocks, {@link #CLEAR} blocks each way, where anything else stands. */
    private static void clear(ServerLevel space, List<Relics.Placed> blocks) {
        if (blocks.isEmpty()) {
            return;
        }
        int[] box = box(blocks);
        BlockState air = Blocks.AIR.defaultBlockState();
        for (BlockPos pos : BlockPos.betweenClosed(box[0] - CLEAR, box[1] - CLEAR, box[2] - CLEAR, box[3] + CLEAR, box[4] + CLEAR, box[5] + CLEAR)) {
            if (!space.getBlockState(pos).isAir()) {
                space.setBlock(pos, air, Block.UPDATE_CLIENTS);
            }
        }
    }

    /** Where to stand to see a stop whole: south of it, a little up, looking north. */
    private static Vec3 look(List<Relics.Placed> blocks, BlockPos at) {
        if (blocks.isEmpty()) {
            return Vec3.atCenterOf(at).add(0, LOOK_UP, -LOOK_BACK);
        }
        int[] box = box(blocks);
        return new Vec3((box[0] + box[3]) / 2.0 + 0.5, box[4] + LOOK_UP, box[2] - LOOK_BACK - (box[5] - box[2]) / 4.0);
    }

    /** min x, y, z, then max x, y, z of the blocks. */
    private static int[] box(List<Relics.Placed> blocks) {
        int[] box = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
        for (Relics.Placed block : blocks) {
            box[0] = Math.min(box[0], block.at().getX());
            box[1] = Math.min(box[1], block.at().getY());
            box[2] = Math.min(box[2], block.at().getZ());
            box[3] = Math.max(box[3], block.at().getX());
            box[4] = Math.max(box[4], block.at().getY());
            box[5] = Math.max(box[5], block.at().getZ());
        }
        return box;
    }
}
