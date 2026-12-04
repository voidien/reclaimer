package com.voidreclaimer.gametest.world;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.asteroid.AsteroidBody;
import com.voidreclaimer.asteroid.AsteroidChunkGenerator;
import com.voidreclaimer.asteroid.AsteroidField;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.space.GravityField;
import com.voidreclaimer.space.GravityFields;
import com.voidreclaimer.space.NaturalFields;
import com.voidreclaimer.space.NaturalGravity;
import com.voidreclaimer.space.SpawnHandler;
import com.voidreclaimer.space.ZeroGravity;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Held bodies plan step 3.4: the gravity of big asteroids. Natural gravity is paused on the GameTest server ({@code TestEventListeners});
 * a test here turns it on for its own run, in a batch of its own, and pauses it again.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class NaturalGravityGameTests {
    private NaturalGravityGameTests() {}

    /** The first rock near the origin that {@code wanted} takes. */
    private static AsteroidBody firstBody(AsteroidField field, Predicate<AsteroidBody> wanted) {
        for (int r = 0; r < 8; r++) {
            for (int cx = -r; cx <= r; cx++) {
                for (int cz = -r; cz <= r; cz++) {
                    for (int cy = -1; cy <= 0; cy++) {
                        for (AsteroidBody body : field.bodiesIn(cx, cy, cz)) {
                            if (wanted.test(body)) {
                                return body;
                            }
                        }
                    }
                }
            }
        }
        throw new IllegalStateException("no such rock near the origin");
    }

    private static Vec3 above(AsteroidBody body) {
        return body.center().add(0.0, body.maxExtent() + 4.0, 0.0);
    }

    /** Beside {@code body}, {@code by} blocks past its field's edge (inside it when negative). */
    private static Vec3 beside(AsteroidBody body, NaturalGravity.Rules rules, double by) {
        return body.center().add(body.maxExtent() * rules.reach() + by, 0.0, 0.0);
    }

    /**
     * A large rock of the real world pulls toward its middle at the configured strength, out to its reach and no further; a small rock
     * pulls nothing; and an item let go above the large one falls to it, where before it hung still.
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "natural_gravity")
    public static void aBigAsteroidPullsAndASmallOneDoesNot(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        Long seed = space.getExistingDataOrNull(ModAttachments.ASTEROID_SEED);
        helper.assertTrue(seed != null && seed == space.getSeed(), "deep space carries no seed for its clients: " + seed);
        AsteroidField field = new AsteroidField(space.getSeed(), SpawnHandler.spawnPosition(), AsteroidChunkGenerator.SPAWN_CLEARANCE);
        NaturalGravity.Rules rules = NaturalFields.rules();
        // A rock with no other rock's field at the places measured (a satellite's can lie over its parent's), whatever the seed.
        NaturalGravity.Cells cells = (cx, cy, cz) -> NaturalGravity.fieldsIn(field, cx, cy, cz, rules);
        AsteroidBody big = firstBody(field, body -> body.size() == AsteroidBody.Size.LARGE
                && NaturalGravity.at(above(body), cells).size() == 1 && NaturalGravity.at(beside(body, rules, -1.0), cells).size() == 1
                && NaturalGravity.at(beside(body, rules, 1.0), cells).isEmpty());
        AsteroidBody small = firstBody(field, body -> NaturalGravity.blocks(body) < rules.minBlocks() * 0.8
                && NaturalGravity.at(body.center().add(0.0, body.maxExtent() + 1.0, 0.0), cells).isEmpty());
        double strength = rules.strength() * GravityField.NORMAL;
        Vec3 above = above(big);
        Vec3 beside = beside(big, rules, -1.0);
        Vec3 past = beside(big, rules, 1.0);
        Vec3 onSmall = small.center().add(0.0, small.maxExtent() + 1.0, 0.0);
        helper.assertTrue(GravityFields.pull(space, above).lengthSqr() == 0.0, "natural gravity is not paused on the test server");
        NaturalFields.pause(false);
        try {
            Vec3 down = GravityFields.pull(space, above);
            helper.assertTrue(down.distanceTo(new Vec3(0.0, -strength, 0.0)) < 1.0E-9, "above the rock at " + big.center() + " the pull is " + down);
            helper.assertTrue(!ZeroGravity.isZeroG(space, BlockPos.containing(above)), "on top of a big rock things stand as on a planet");
            Vec3 across = GravityFields.pull(space, beside);
            helper.assertTrue(across.distanceTo(new Vec3(-strength, 0.0, 0.0)) < 1.0E-9, "beside it, near its reach, the pull is " + across);
            helper.assertTrue(ZeroGravity.isZeroG(space, BlockPos.containing(beside)), "a sideways pull let things stand");
            helper.assertTrue(GravityFields.pull(space, past).lengthSqr() == 0.0, "past its reach it pulls " + GravityFields.pull(space, past));
            helper.assertTrue(GravityFields.pull(space, onSmall).lengthSqr() == 0.0,
                    "a rock of " + (int) NaturalGravity.blocks(small) + " blocks pulls " + GravityFields.pull(space, onSmall));
        } catch (RuntimeException failed) {
            NaturalFields.pause(true);
            throw failed;
        }
        BlockPos where = BlockPos.containing(above);
        ItemEntity[] item = new ItemEntity[1];
        double[] hung = new double[1];
        NaturalFields.pause(true);
        TestAreas.inEntityTickingArea(helper, space, where, 1, () -> {
            item[0] = new ItemEntity(space, above.x, above.y, above.z, new ItemStack(Items.COBBLESTONE), 0.0, 0.0, 0.0);
            space.addFreshEntity(item[0]);
            helper.startSequence()
                    .thenIdle(20)
                    .thenExecute(() -> {
                        hung[0] = item[0].getY();
                        helper.assertTrue(Math.abs(hung[0] - above.y) < 0.05, "with natural gravity paused the item moved to " + item[0].position());
                        NaturalFields.pause(false);
                    })
                    .thenIdle(20)
                    .thenExecute(() -> {
                        NaturalFields.pause(true);
                        double fell = hung[0] - item[0].getY();
                        VoidReclaimer.LOGGER.info("Natural gravity: an item {} blocks above a rock of {} blocks fell {} in a second",
                                4, (int) NaturalGravity.blocks(big), String.format(java.util.Locale.ROOT, "%.2f", fell));
                        item[0].discard();
                        helper.assertTrue(fell > 1.0, "an item above a big rock fell " + fell + " blocks in a second");
                    })
                    .thenSucceed();
        });
    }

    /**
     * Mining a big rock weakens its pull, and its core block gone ends it (the owner's answer of 2026-11-10): a small pulling rock of the
     * real world is whole at first, pulls by about half once half of it is cut away, and nothing once the block at its middle is gone; and the server sees that
     * for itself, every five seconds, for the rocks near a player.
     */
    @GameTest(template = "empty", timeoutTicks = 600, batch = "natural_gravity_mined")
    public static void aMinedRockPullsLessAndNothingWithoutItsCore(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        AsteroidField field = new AsteroidField(space.getSeed(), SpawnHandler.spawnPosition(), AsteroidChunkGenerator.SPAWN_CLEARANCE);
        NaturalGravity.Rules rules = NaturalFields.rules();
        NaturalGravity.Cells cells = (cx, cy, cz) -> NaturalGravity.fieldsIn(field, cx, cy, cz, rules);
        // The smallest kind that pulls, alone at the place measured: few blocks to cut, and all of it inside the chunks held.
        AsteroidBody rock = firstBody(field, body -> body.size() == AsteroidBody.Size.SMALL && NaturalGravity.blocks(body) > rules.minBlocks() * 1.2
                && NaturalGravity.at(body.center().add(0.0, body.maxExtent() + 2.0, 0.0), cells).size() == 1);
        Vec3 centre = rock.center();
        Vec3 above = centre.add(0.0, rock.maxExtent() + 2.0, 0.0);
        double strength = rules.strength() * GravityField.NORMAL;
        int reach = (int) Math.ceil(rock.maxExtent()) + 1;
        BlockPos core = BlockPos.containing(centre);
        java.util.Map<BlockPos, net.minecraft.world.level.block.state.BlockState> was = new java.util.HashMap<>();
        TestAreas.inEntityTickingArea(helper, space, BlockPos.containing(above), 0, () -> {
            NaturalFields.pause(false);
            try {
                helper.assertTrue(!space.getBlockState(core).isAir(), "the rock at " + centre + " was not generated");
                NaturalFields.measure(space, above);
                double whole = GravityFields.pull(space, above).length();
                helper.assertTrue(Math.abs(whole - strength) < 1.0E-9, "a rock nobody mined pulls " + whole + ", not " + strength);
                // Everything on the low side of its middle goes, but the core.
                for (BlockPos pos : BlockPos.betweenClosed(core.offset(-reach, -reach, -reach), core.offset(-1, reach, reach))) {
                    if (!space.getBlockState(pos).isAir()) {
                        was.put(pos.immutable(), space.getBlockState(pos));
                        space.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
                    }
                }
                int cut = was.size();
                NaturalFields.measure(space, above);
                double half = GravityFields.pull(space, above).length() / strength;
                float recorded = space.getData(ModAttachments.ROCK_WEAR).left(centre);
                VoidReclaimer.LOGGER.info("Natural gravity: {} blocks cut from a rock of about {} leave {} of its pull", cut, (int) NaturalGravity.blocks(rock),
                        String.format(java.util.Locale.ROOT, "%.2f", half));
                helper.assertTrue(half > 0.3 && half < 0.7, "half a rock pulls " + half + " of what it did");
                helper.assertTrue(Math.abs(recorded - half) < 1.0E-6, "the level records " + recorded + " left, the pull is " + half);
                // debug rockwear reads the same: the core's place, that it is there, and the share left.
                java.util.List<String> worn = NaturalFields.readout(space, above);
                String wornText = String.join(" | ", worn);
                VoidReclaimer.LOGGER.info("debug rockwear: {}", worn);
                helper.assertTrue(worn.size() == 2 && wornText.contains("core at " + core.getX() + " " + core.getY() + " " + core.getZ())
                        && wornText.contains("core block there") && wornText.contains(String.format(java.util.Locale.ROOT, "%.0f%% left", 100.0 * recorded))
                        && wornText.contains(String.format(java.util.Locale.ROOT, "pull here %.4f", half * strength)), "debug rockwear misread a half-mined rock: " + worn);
                was.put(core, space.getBlockState(core));
                space.setBlock(core, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
                NaturalFields.measure(space, above);
                helper.assertTrue(GravityFields.pull(space, above).lengthSqr() == 0.0, "with its core gone it pulls " + GravityFields.pull(space, above));
                helper.assertTrue(space.getData(ModAttachments.ROCK_WEAR).left(centre) == 0.0f, "the level does not record the rock as ended");
                String ended = String.join(" | ", NaturalFields.readout(space, above));
                helper.assertTrue(ended.contains("core block gone, 0% left") && ended.contains("pull here 0.0000"), "debug rockwear misread an ended rock: " + ended);
                space.setBlock(core, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 2);
                NaturalFields.measure(space, above);
                helper.assertTrue(GravityFields.pull(space, above).lengthSqr() > 0.0, "a core put back, the rock still pulls nothing");
                // From here nobody measures by hand: the core goes again, and the server's own look, for the player near, must find it.
                space.setBlock(core, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
            } catch (RuntimeException failed) {
                NaturalFields.pause(true);
                was.forEach((pos, state) -> space.setBlock(pos, state, 2));
                space.setData(ModAttachments.ROCK_WEAR, com.voidreclaimer.space.RockWear.NONE);
                throw failed;
            }
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, above.x, above.y, above.z);
            helper.startSequence()
                    .thenIdle(NaturalFields.MEASURE_EVERY + 5)
                    .thenExecute(() -> {
                        float found = space.getData(ModAttachments.ROCK_WEAR).left(centre);
                        Vec3 pull = GravityFields.pull(space, above);
                        // Put back for the next run on a kept world: the rock as it was, nobody near, and no record.
                        NaturalFields.pause(true);
                        TestPlayers.remove(player);
                        was.forEach((pos, state) -> space.setBlock(pos, state, 2));
                        space.setData(ModAttachments.ROCK_WEAR, com.voidreclaimer.space.RockWear.NONE);
                        helper.assertTrue(found == 0.0f, "five seconds on, the server had not seen the core go by itself: " + found + " left");
                        helper.assertTrue(pull.lengthSqr() == 0.0, "five seconds after its core went the rock pulls " + pull);
                    })
                    .thenSucceed();
        });
    }

    /** A chunk as the generator fills it now, whatever an older run left in the world. */
    private static net.minecraft.world.level.chunk.ProtoChunk generated(ServerLevel space, AsteroidField field, BlockPos in, NaturalGravity.Rules rules) {
        var chunk = new net.minecraft.world.level.chunk.ProtoChunk(new net.minecraft.world.level.ChunkPos(in), net.minecraft.world.level.chunk.UpgradeData.EMPTY, space,
                space.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.BIOME), null);
        AsteroidChunkGenerator.fillAsteroids(field, chunk, java.util.List.of(), rules);
        return chunk;
    }

    /**
     * The owner's answer of 2026-11-10: a rock big enough to pull is generated with a Dense Core for the block at its middle, with its
     * block entity waiting to be made; a small rock, and any rock while natural gravity is off, has plain rock there.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aBigRockIsGeneratedWithADenseCoreAtItsMiddle(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        AsteroidField field = new AsteroidField(space.getSeed(), SpawnHandler.spawnPosition(), AsteroidChunkGenerator.SPAWN_CLEARANCE);
        NaturalGravity.Rules rules = NaturalFields.rules();
        java.util.function.Predicate<AsteroidBody> inTheWorld = body -> !space.isOutsideBuildHeight(BlockPos.containing(body.center()));
        AsteroidBody big = firstBody(field, body -> NaturalGravity.field(body, rules) != null && inTheWorld.test(body));
        AsteroidBody small = firstBody(field, body -> NaturalGravity.field(body, rules) == null && inTheWorld.test(body)
                && body.contains(body.center().x, body.center().y, body.center().z));
        var dense = com.voidreclaimer.registry.ModBlocks.DENSE_CORE.get();
        BlockPos core = BlockPos.containing(big.center());
        helper.assertTrue(core.equals(NaturalGravity.core(big, rules)), "the core block of the rock at " + big.center() + " is " + NaturalGravity.core(big, rules));
        var chunk = generated(space, field, core, rules);
        helper.assertTrue(chunk.getBlockState(core).is(dense), "the middle of a big rock is " + chunk.getBlockState(core) + " at " + core);
        helper.assertTrue(chunk.getBlockEntityNbt(core) != null, "the Dense Core at " + core + " has no block entity waiting");
        int cores = 0;
        for (BlockPos at : BlockPos.betweenClosed(core.offset(-2, -2, -2), core.offset(2, 2, 2))) {
            if (new net.minecraft.world.level.ChunkPos(at).equals(chunk.getPos()) && chunk.getBlockState(at).is(dense)) {
                cores++;
            }
        }
        helper.assertTrue(cores == 1, "a big rock has " + cores + " Dense Cores about its middle");
        BlockPos plain = BlockPos.containing(small.center());
        helper.assertTrue(NaturalGravity.core(small, rules) == null, "a small rock has a core block");
        var smallChunk = generated(space, field, plain, rules);
        helper.assertTrue(!smallChunk.getBlockState(plain).isAir() && !smallChunk.getBlockState(plain).is(dense), "the middle of a small rock is " + smallChunk.getBlockState(plain));
        var off = generated(space, field, core, new NaturalGravity.Rules(rules.minBlocks(), 0.0, rules.reach()));
        helper.assertTrue(!off.getBlockState(core).isAir() && !off.getBlockState(core).is(dense), "with natural gravity off the middle of a big rock is " + off.getBlockState(core));
        helper.succeed();
    }
}
