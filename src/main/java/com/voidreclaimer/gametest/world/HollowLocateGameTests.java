package com.voidreclaimer.gametest.world;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.asteroid.AsteroidChunkGenerator;
import com.voidreclaimer.asteroid.AsteroidCrystalBlock;
import com.voidreclaimer.asteroid.AsteroidField;
import com.voidreclaimer.asteroid.HollowLocator;
import com.voidreclaimer.gametest.TestPlayers;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** {@code /void_reclaimer asteroid locate hollow|ice_cave|geode} (locate-hollow), read against the chunks the generator makes. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HollowLocateGameTests {
    /** A point far from every other asteroid test's. */
    private static final Vec3 FROM = new Vec3(-310_000.5, 64, 270_000.5);

    private HollowLocateGameTests() {}

    /**
     * The command names the hollow giant of any kind, the ice cave and the geode {@link HollowLocator} finds nearest at the config's shares, with the cavern's middle and
     * the crack's mouth, and the generator carves both: the cavern's middle block and the crack a block in from its mouth are open (air, or
     * a cluster on the wall). A geode's line says it holds no cache.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void theLocateCommandFindsAHollowGiantsCavernAndCrack(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        Vec3 spawn = new Vec3(Config.SPAWN_X.get() + 0.5, Config.SPAWN_Y.get(), Config.SPAWN_Z.get() + 0.5);
        AsteroidField field = new AsteroidField(space.getSeed(), spawn, AsteroidChunkGenerator.SPAWN_CLEARANCE);
        for (Boolean ice : new Boolean[] {null, true, false}) {
            HollowLocator.Found found = HollowLocator.nearest(field, FROM, HollowLocator.RINGS, Config.HOLLOW_SHARE.get(), Config.ICE_CACHE_SHARE.get(),
                    ice, space.getMinBuildHeight(), space.getMaxBuildHeight() - 1);
            helper.assertTrue(found != null && (ice == null || found.hollow().iceCave() == ice), "no " + word(ice) + " within the search");
            List<Component> lines = run(space, "void_reclaimer asteroid locate " + word(ice));
            helper.assertTrue(lines.size() == 1 && lines.get(0).getContents() instanceof TranslatableContents line
                    && line.getKey().equals("commands.void_reclaimer.asteroid.locate.hollow.found"), "the command said " + lines);
            Object[] args = ((TranslatableContents) lines.get(0).getContents()).getArgs();
            BlockPos mouth = BlockPos.containing(found.mouth());
            BlockPos cavern = BlockPos.containing(found.cavern());
            helper.assertTrue(args[0] instanceof Component kind && kind.getContents() instanceof TranslatableContents k
                    && k.getKey().endsWith(found.hollow().iceCave() ? ".ice_cave" : ".geode"), "the line names " + args[0]);
            helper.assertTrue(args[5] instanceof Component at && at.getString().contains(cavern.getX() + ", " + cavern.getY() + ", " + cavern.getZ()),
                    "the line's cavern is " + args[5] + ", not " + cavern);
            helper.assertTrue(args[6].equals(mouth.getX()) && args[7].equals(mouth.getY()) && args[8].equals(mouth.getZ()),
                    "the line's mouth is " + args[6] + " " + args[7] + " " + args[8] + ", not " + mouth);
            if (!found.hollow().iceCave()) {
                helper.assertTrue(args[9] instanceof Component none && none.getContents() instanceof TranslatableContents n
                        && n.getKey().endsWith(".no_cache"), "a geode's line names a cache: " + args[9]);
            }
            helper.assertTrue(open(space, field, cavern), "the cavern's middle " + cavern + " is not open");
            Vec3 in = found.mouth().add(found.mouth().subtract(found.cavern()).normalize().scale(-1.0));
            BlockPos crack = BlockPos.containing(in);
            helper.assertTrue(open(space, field, crack), "the crack a block in from its mouth, " + crack + ", is not open");
        }
        helper.succeed();
    }

    /** The command's word for the kind wanted: null any, true an ice cave, false a geode. */
    private static String word(Boolean ice) {
        return ice == null ? "hollow" : ice ? "ice_cave" : "geode";
    }

    /** Whether the generator leaves {@code at} open: air, or a cluster grown on a cavern wall. */
    private static boolean open(ServerLevel space, AsteroidField field, BlockPos at) {
        ProtoChunk chunk = new ProtoChunk(new ChunkPos(at), UpgradeData.EMPTY, space, space.registryAccess().registryOrThrow(Registries.BIOME), null);
        AsteroidChunkGenerator.fillAsteroids(field, chunk, List.of());
        BlockState state = chunk.getBlockState(at);
        return state.isAir() || state.getBlock() instanceof AsteroidCrystalBlock;
    }

    /** Runs a command at {@link #FROM} in deep space, as a game master, and gives back every line it sent. */
    private static List<Component> run(ServerLevel space, String command) {
        List<Component> lines = new ArrayList<>();
        CommandSource heard = new CommandSource() {
            @Override
            public void sendSystemMessage(Component line) {
                lines.add(line);
            }

            @Override
            public boolean acceptsSuccess() {
                return true;
            }

            @Override
            public boolean acceptsFailure() {
                return true;
            }

            @Override
            public boolean shouldInformAdmins() {
                return false;
            }
        };
        CommandSourceStack source = space.getServer().createCommandSourceStack().withLevel(space).withPosition(FROM)
                .withPermission(Commands.LEVEL_GAMEMASTERS).withSource(heard);
        space.getServer().getCommands().performPrefixedCommand(source, command);
        return lines;
    }
}
