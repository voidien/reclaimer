package com.voidreclaimer.gametest.world;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.asteroid.AsteroidBody;
import com.voidreclaimer.asteroid.AsteroidChunkGenerator;
import com.voidreclaimer.asteroid.AsteroidField;
import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.energy.EnergyData;
import com.voidreclaimer.gametest.GameTestPack;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Phase 6: the asteroid generator, drill gating, and what each tool gives. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class AsteroidGameTests {
    private AsteroidGameTests() {}

    private static AsteroidField fieldOf(ServerLevel level) {
        Vec3 spawn = new Vec3(Config.SPAWN_X.get() + 0.5, Config.SPAWN_Y.get(), Config.SPAWN_Z.get() + 0.5);
        return new AsteroidField(level.getSeed(), spawn, AsteroidChunkGenerator.SPAWN_CLEARANCE);
    }

    /** The first body of {@code size} in the cells around the origin that the field puts in the deep space world. */
    private static AsteroidBody firstBody(AsteroidField field, AsteroidBody.Size size) {
        for (int r = 0; r < 8; r++) {
            for (int cx = -r; cx <= r; cx++) {
                for (int cz = -r; cz <= r; cz++) {
                    for (int cy = -1; cy <= 0; cy++) {
                        for (AsteroidBody body : field.bodiesIn(cx, cy, cz)) {
                            if (body.size() == size) {
                                return body;
                            }
                        }
                    }
                }
            }
        }
        throw new IllegalStateException("no " + size + " body near the origin");
    }

    /** The generator and the data agree, on a real chunk: the blocks it placed are the ones the field's veins say, a pack's vein among them. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void veinsAreWhereTheFieldSays(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        AsteroidBody body = firstBody(fieldOf(space), AsteroidBody.Size.LARGE);
        double richness = AsteroidChunkGenerator.veinRichness(fieldOf(space), body);
        var all = space.registryAccess().registryOrThrow(com.voidreclaimer.api.VoidReclaimerRegistries.ASTEROID_VEIN);
        helper.assertTrue(all.stream().anyMatch(vein -> vein.block().equals(net.minecraft.resources.ResourceLocation.parse("minecraft:emerald_ore"))), "the test pack's vein didn't load");
        var veins = com.voidreclaimer.asteroid.AsteroidVeins.of(body, all.stream().toList());
        helper.assertTrue(!veins.isEmpty(), "no vein runs through " + body);
        BlockPos middle = BlockPos.containing(body.center());
        space.setChunkForced(middle.getX() >> 4, middle.getZ() >> 4, true);
        helper.runAfterDelay(20, () -> {
            int ore = 0;
            int checked = 0;
            for (int x = middle.getX() & ~15; x < (middle.getX() & ~15) + 16; x++) {
                for (int z = middle.getZ() & ~15; z < (middle.getZ() & ~15) + 16; z++) {
                    for (int y = middle.getY() - 16; y <= middle.getY() + 16; y++) {
                        if (body.contains(x + 0.5, y + 0.5, z + 0.5)) {
                            var vein = com.voidreclaimer.asteroid.AsteroidVeins.at(body, veins, richness, x + 0.5, y + 0.5, z + 0.5);
                            BlockState found = space.getBlockState(new BlockPos(x, y, z));
                            BlockState wanted = vein == null ? AsteroidChunkGenerator.blockFor(body.kind()) : net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(vein.block()).defaultBlockState();
                            if (new BlockPos(x, y, z).equals(com.voidreclaimer.space.NaturalGravity.core(body, com.voidreclaimer.space.NaturalFields.rules()))) {
                                wanted = ModBlocks.DENSE_CORE.get().defaultBlockState();
                            }
                            helper.assertTrue(found.equals(wanted), "at " + x + " " + y + " " + z + " the field says " + wanted + " and the chunk has " + found);
                            checked++;
                            ore += vein == null ? 0 : 1;
                        }
                    }
                }
            }
            helper.assertTrue(checked > 500 && ore > 0, "checked " + checked + " blocks, " + ore + " of them ore");
            helper.succeed();
        });
    }

    /**
     * Richer veins far out (an approved fill-in; {@code asteroids.veinRicher*}): with the config making every rock twice as rich, the
     * generator writes more ore into a body's middle chunk than with it off, each block as the field says at that richness, while a
     * pack's vein with {@code richer_far} 0 (the test pack's emerald, first in the veins' order) is where it was. The mod's stones read 0.
     * Its own batch, as it sets config: no other test's chunks generate while the veins are richer.
     */
    @GameTest(template = "empty", timeoutTicks = 100, batch = "vein_richer_config")
    public static void veinsAreRicherFarOut(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        AsteroidField field = fieldOf(space);
        AsteroidBody body = firstBody(field, AsteroidBody.Size.LARGE);
        var registry = space.registryAccess().registryOrThrow(com.voidreclaimer.api.VoidReclaimerRegistries.ASTEROID_VEIN);
        java.util.List<com.voidreclaimer.api.asteroid.AsteroidVein> all = registry.stream().toList();
        var emerald = all.stream().filter(vein -> vein.block().equals(net.minecraft.resources.ResourceLocation.parse("minecraft:emerald_ore"))).findFirst().orElse(null);
        helper.assertTrue(emerald != null && emerald.richerFar() == 0.0, "the test pack's vein didn't load with richer_far 0: " + emerald);
        var granite = registry.get(VoidReclaimer.id("granite"));
        helper.assertTrue(granite != null && granite.richerFar() == 0.0, "the mod's granite grows richer far out: " + granite);
        var veins = com.voidreclaimer.asteroid.AsteroidVeins.of(body, all);
        BlockPos middle = BlockPos.containing(body.center());
        int from = Config.VEIN_RICHER_FROM.get();
        int doubleAt = Config.VEIN_RICHER_DOUBLE_AT.get();
        double most = Config.VEIN_RICHER_MOST.get();
        try {
            Config.VEIN_RICHER_DOUBLE_AT.set(0); // off
            helper.assertTrue(AsteroidChunkGenerator.veinRichness(field, body) == 1.0, "with the richer veins off the rock is " + AsteroidChunkGenerator.veinRichness(field, body));
            var near = generated(space, field, middle, all);
            Config.VEIN_RICHER_FROM.set(0);
            Config.VEIN_RICHER_DOUBLE_AT.set(1);
            Config.VEIN_RICHER_MOST.set(2.0);
            double richness = AsteroidChunkGenerator.veinRichness(field, body);
            helper.assertTrue(richness == 2.0, "every rock should be twice as rich, not " + richness);
            var far = generated(space, field, middle, all);
            int nearOre = 0;
            int farOre = 0;
            int checked = 0;
            BlockPos core = com.voidreclaimer.space.NaturalGravity.core(body, com.voidreclaimer.space.NaturalFields.rules());
            for (int x = middle.getX() & ~15; x < (middle.getX() & ~15) + 16; x++) {
                for (int z = middle.getZ() & ~15; z < (middle.getZ() & ~15) + 16; z++) {
                    for (int y = middle.getY() - 48; y <= middle.getY() + 48; y++) {
                        BlockPos pos = new BlockPos(x, y, z);
                        if (!body.contains(x + 0.5, y + 0.5, z + 0.5) || pos.equals(core)) {
                            continue;
                        }
                        var poor = com.voidreclaimer.asteroid.AsteroidVeins.at(body, veins, 1.0, x + 0.5, y + 0.5, z + 0.5);
                        var rich = com.voidreclaimer.asteroid.AsteroidVeins.at(body, veins, richness, x + 0.5, y + 0.5, z + 0.5);
                        helper.assertTrue(far.getBlockState(pos).equals(stateOf(body, rich)), "twice as rich, at " + pos + " the field says " + stateOf(body, rich) + " and the chunk has " + far.getBlockState(pos));
                        helper.assertTrue(near.getBlockState(pos).equals(stateOf(body, poor)), "near spawn, at " + pos + " the field says " + stateOf(body, poor) + " and the chunk has " + near.getBlockState(pos));
                        helper.assertTrue(near.getBlockState(pos).is(Blocks.EMERALD_ORE) == far.getBlockState(pos).is(Blocks.EMERALD_ORE), "the emerald with richer_far 0 moved at " + pos);
                        nearOre += poor != null && poor.richerFar() > 0.0 ? 1 : 0;
                        farOre += rich != null && rich.richerFar() > 0.0 ? 1 : 0;
                        checked++;
                    }
                }
            }
            helper.assertTrue(checked > 500 && nearOre > 20, "checked " + checked + " blocks, " + nearOre + " of them ore near spawn");
            helper.assertTrue(farOre > nearOre * 1.5, "twice as rich gave " + farOre + " ore blocks to " + nearOre + " near spawn");
            helper.succeed();
        } finally {
            Config.VEIN_RICHER_FROM.set(from);
            Config.VEIN_RICHER_DOUBLE_AT.set(doubleAt);
            Config.VEIN_RICHER_MOST.set(most);
        }
    }

    /** What the generator puts where {@code vein} is, or the body's own rock. */
    private static BlockState stateOf(AsteroidBody body, @javax.annotation.Nullable com.voidreclaimer.api.asteroid.AsteroidVein vein) {
        return vein == null ? AsteroidChunkGenerator.blockFor(body.kind())
                : net.minecraft.core.registries.BuiltInRegistries.BLOCK.getOptional(vein.block()).map(net.minecraft.world.level.block.Block::defaultBlockState)
                        .orElse(AsteroidChunkGenerator.blockFor(body.kind()));
    }

    /** A chunk as the generator fills it now with {@code veins}, whatever an older run left in the world. */
    private static net.minecraft.world.level.chunk.ProtoChunk generated(ServerLevel space, AsteroidField field, BlockPos in,
                                                                        java.util.List<com.voidreclaimer.api.asteroid.AsteroidVein> veins) {
        var chunk = new net.minecraft.world.level.chunk.ProtoChunk(new net.minecraft.world.level.ChunkPos(in), net.minecraft.world.level.chunk.UpgradeData.EMPTY, space,
                space.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.BIOME), null);
        AsteroidChunkGenerator.fillAsteroids(field, chunk, veins);
        return chunk;
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void generatorBuildsTheFieldsBodies(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        AsteroidBody body = firstBody(fieldOf(space), AsteroidBody.Size.LARGE);
        BlockPos middle = BlockPos.containing(body.center());
        BlockState expected = AsteroidChunkGenerator.blockFor(body.kind());
        space.setChunkForced(middle.getX() >> 4, middle.getZ() >> 4, true);
        helper.runAfterDelay(20, () -> {
            // A rock big enough to pull has a Dense Core for its middle block; any other has rock there.
            boolean core = middle.equals(com.voidreclaimer.space.NaturalGravity.core(body, com.voidreclaimer.space.NaturalFields.rules()));
            BlockState found = space.getBlockState(middle);
            helper.assertTrue(core ? found.is(ModBlocks.DENSE_CORE.get()) : found.is(ModBlocks.ASTEROID_BLOCKS),
                    "no " + (core ? "Dense Core" : "rock") + " at the middle of " + body + ", found " + found);
            double reach = body.maxExtent();
            BlockPos outside = BlockPos.containing(body.center().add(reach + 3, 0, 0));
            space.setChunkForced(outside.getX() >> 4, outside.getZ() >> 4, true);
            helper.runAfterDelay(20, () -> {
                // Beyond the body's outer limit there is no rock of its own (other bodies stay in other cells).
                helper.assertFalse(space.getBlockState(BlockPos.containing(body.center().add(reach + 1, 0, 0))).equals(expected),
                        "rock outside the body's limit");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void spawnSurroundingsStayEmpty(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos spawn = new BlockPos(Config.SPAWN_X.get(), Config.SPAWN_Y.get(), Config.SPAWN_Z.get());
        space.setChunkForced(spawn.getX() >> 4, spawn.getZ() >> 4, true);
        helper.runAfterDelay(20, () -> {
            for (int dx = -8; dx <= 8; dx += 8) {
                for (int dy = -8; dy <= 8; dy += 8) {
                    BlockState state = space.getBlockState(spawn.offset(dx, dy, 0));
                    helper.assertFalse(state.is(ModBlocks.ASTEROID_BLOCKS), "asteroid rock next to the spawn at " + dx + "," + dy);
                }
            }
            helper.succeed();
        });
    }

    private static final BlockPos ROCK_AREA = new BlockPos(84_000, 80, 0);

    /** A survival player with {@code tool} in the first tool mount, facing a rock block of {@code kind} in a cleared area. */
    private static void withRock(GameTestHelper helper, ItemStack tool, java.util.function.Consumer<Rock> body) {
        TestAreas.inLoadedArea(helper, ROCK_AREA, 8, () -> {
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, ROCK_AREA.getX() + 0.5, ROCK_AREA.getY(), ROCK_AREA.getZ() + 0.5);
            try {
                if (!tool.isEmpty()) {
                    TestPlayers.installModule(player, ModuleKind.TOOL, 0, tool);
                }
                BlockPos pos = ROCK_AREA.offset(2, 0, 0);
                player.serverLevel().setBlock(pos, ModBlocks.ASTEROID_METALLIC.get().defaultBlockState(), 3);
                body.accept(new Rock(player, pos));
            } finally {
                TestPlayers.remove(player);
            }
        });
    }

    private record Rock(ServerPlayer player, BlockPos pos) {
        BlockState state() {
            return player.serverLevel().getBlockState(pos);
        }

        float speed() {
            PlayerEvent.BreakSpeed event = NeoForge.EVENT_BUS.post(new PlayerEvent.BreakSpeed(player, state(), 1f, pos));
            return event.getNewSpeed();
        }

        BlockEvent.BreakEvent breakIt() {
            return NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(player.serverLevel(), pos, state(), player));
        }
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void rockCannotBeBrokenWithoutADrill(GameTestHelper helper) {
        withRock(helper, ItemStack.EMPTY, rock -> {
            helper.assertTrue(rock.speed() == 0f, "digging speed " + rock.speed() + " without a drill");
            helper.assertTrue(rock.breakIt().isCanceled(), "break allowed without a drill");
            helper.assertTrue(rock.state().is(ModBlocks.ASTEROID_METALLIC.get()), "rock removed");
            // Ordinary blocks are untouched by the rule.
            rock.player().serverLevel().setBlock(rock.pos(), Blocks.STONE.defaultBlockState(), 3);
            helper.assertFalse(rock.breakIt().isCanceled(), "stone blocked");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void drillGrindsRockToDustOfItsKind(GameTestHelper helper) {
        withRock(helper, new ItemStack(ModItems.MECHANICAL_DRILL.get()), rock -> {
            ServerPlayer player = rock.player();
            helper.assertTrue(rock.speed() > 5f, "drill speed " + rock.speed());
            float dustBefore = player.getData(ModAttachments.DUST).get(DustKinds.METALLIC);
            float energyBefore = player.getData(ModAttachments.ENERGY).energy();
            BlockEvent.BreakEvent event = rock.breakIt();
            helper.assertTrue(event.isCanceled(), "the drill leaves the vanilla break to run");
            helper.assertTrue(rock.state().isAir(), "rock still there");
            float gained = player.getData(ModAttachments.DUST).get(DustKinds.METALLIC) - dustBefore;
            helper.assertTrue(Math.abs(gained - Config.DRILL_DUST_YIELD.get()) < 1e-3, "dust gained " + gained);
            helper.assertTrue(player.getData(ModAttachments.DUST).get(DustKinds.SILICATE) == 0f, "another kind gained dust");
            float spent = energyBefore - player.getData(ModAttachments.ENERGY).energy();
            helper.assertTrue(Math.abs(spent - Config.DRILL_ENERGY.get()) < 0.01, "the drill spent " + spent + ", not " + Config.DRILL_ENERGY.get());
            helper.succeed();
        });
    }

    /**
     * Each asteroid stone, ice and snow: an asteroid block of its kind, so a drill grinds it to that dust, and what the Harvester takes out is the
     * real block (Powder Snow a bucket of it). Each has a vein, so it is found in the rock.
     */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void eachAsteroidStoneDropsTheRealBlock(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        BlockPos pos = ROCK_AREA.offset(32, 0, 0);
        TestAreas.inLoadedArea(helper, pos, 1, () -> {
            var veins = space.registryAccess().registryOrThrow(com.voidreclaimer.api.VoidReclaimerRegistries.ASTEROID_VEIN);
            for (ModBlocks.AsteroidStone stone : ModBlocks.STONE_TYPES) {
                var block = ModBlocks.ASTEROID_STONES.get(stone.name()).get();
                helper.assertTrue(block.dustKind().equals(stone.kind()), stone.name() + " grinds to " + block.dustKind() + ", not " + stone.kind());
                helper.assertTrue(block.defaultBlockState().is(ModBlocks.ASTEROID_BLOCKS), stone.name() + " is not under asteroid rules");
                net.minecraft.world.item.Item real = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(stone.drop());
                helper.assertTrue(real != net.minecraft.world.item.Items.AIR, stone.name() + "'s real block " + stone.drop() + " doesn't exist");
                space.setBlock(pos, block.defaultBlockState(), 3);
                var drops = net.minecraft.world.level.block.Block.getDrops(space.getBlockState(pos), space, pos, null);
                helper.assertTrue(drops.size() == 1 && drops.get(0).is(real) && drops.get(0).getCount() == 1, stone.name() + " drops " + drops);
                helper.assertTrue(veins.stream().anyMatch(vein -> vein.block().equals(VoidReclaimer.id(stone.id()))), stone.name() + " has no vein");
            }
            space.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            helper.succeed();
        });
    }

    /**
     * A use of the Matter Harvester on a log strips it, as an axe would, and it claims a plain click on a log and on nothing else (the
     * owner's answer of 2026-11-25: a body has no axe, and an Andesite Casing wants a stripped log). Rock it leaves as it is.
     */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void aHarvesterStripsALog(GameTestHelper helper) {
        withRock(helper, new ItemStack(ModItems.MATTER_HARVESTER.get()), rock -> {
            ServerPlayer player = rock.player();
            ServerLevel level = player.serverLevel();
            BlockPos pos = rock.pos();
            var type = com.voidreclaimer.body.ToolModules.HARVESTER.get();
            ItemStack tool = com.voidreclaimer.body.Bodies.activeTool(player);
            try {
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, net.minecraft.world.phys.Vec3.atCenterOf(pos));
                helper.assertFalse(type.takesPlainUse(player, tool, pos, rock.state()), "the Harvester claims a plain click on rock");
                com.voidreclaimer.body.Modules.use(player, false);
                helper.assertTrue(rock.state().is(ModBlocks.ASTEROID_METALLIC.get()), "a use on rock changed it to " + rock.state());
                level.setBlock(pos, Blocks.OAK_LOG.defaultBlockState(), 3);
                helper.assertTrue(type.takesPlainUse(player, tool, pos, rock.state()), "the Harvester does not claim a plain click on a log");
                com.voidreclaimer.body.Modules.use(player, false);
                helper.assertTrue(rock.state().is(Blocks.STRIPPED_OAK_LOG), "a use on an Oak Log left " + rock.state());
                helper.assertFalse(type.takesPlainUse(player, tool, pos, rock.state()), "the Harvester claims a plain click on a stripped log");
            } finally {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            }
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void harvesterLetsTheBlockDropWhole(GameTestHelper helper) {
        withRock(helper, new ItemStack(ModItems.MATTER_HARVESTER.get()), rock -> {
            ServerPlayer player = rock.player();
            float speed = rock.speed();
            helper.assertTrue(speed > 1f && speed < 10f, "harvester speed " + speed + " should beat bare hands but trail the drill");
            float dustBefore = player.getData(ModAttachments.DUST).total();
            float energyBefore = player.getData(ModAttachments.ENERGY).energy();
            helper.assertFalse(rock.breakIt().isCanceled(), "harvester break was cancelled");
            helper.assertTrue(player.getData(ModAttachments.DUST).total() == dustBefore, "harvester refunded dust");
            float spent = energyBefore - player.getData(ModAttachments.ENERGY).energy();
            helper.assertTrue(Math.abs(spent - Config.DRILL_ENERGY.get()) < 0.01, "the harvester spent " + spent + ", not " + Config.DRILL_ENERGY.get());
            helper.succeed();
        });
    }

    /**
     * A powered Harvester is the right tool for a block that wants a pickaxe: a Basin it breaks comes back as an item (replay of 2026-11-24,
     * finding 24: a Basin broken with the Harvester picked dropped nothing). With an item in the hand the tool module is not the active
     * tool, and the hand decides as in vanilla; a body with no digging tool gets nothing either.
     */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void aHarvesterIsTheRightToolForAMachinesDrops(GameTestHelper helper) {
        withRock(helper, new ItemStack(ModItems.MATTER_HARVESTER.get()), rock -> {
            ServerPlayer player = rock.player();
            net.minecraft.server.level.ServerLevel level = player.serverLevel();
            BlockState basin = com.simibubi.create.AllBlocks.BASIN.getDefaultState();
            helper.assertTrue(basin.requiresCorrectToolForDrops(), "a Basin no longer wants a tool for its drops: pick another block for this test");
            level.setBlock(rock.pos(), basin, 3);
            helper.assertTrue(player.hasCorrectToolForDrops(basin, level, rock.pos()), "a Basin broken with the Harvester picked would drop nothing");
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.STICK));
            helper.assertFalse(player.hasCorrectToolForDrops(basin, level, rock.pos()), "a stick in the hand harvested a Basin");
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            level.setBlock(rock.pos(), Blocks.AIR.defaultBlockState(), 3);
            helper.succeed();
        });
    }

    /**
     * What a body's tool breaks in zero-G drops at rest where the block was (the owner's "Build it" of 2026-11-25, row
     * n1125d-drops-fly-ten-blocks: the game's upward toss carried a Mechanical Press 10 blocks off, unseen). A block that no body broke
     * keeps the game's toss.
     */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void whatABodysToolBreaksDropsAtRestWhereItWas(GameTestHelper helper) {
        withRock(helper, new ItemStack(ModItems.MATTER_HARVESTER.get()), rock -> {
            ServerPlayer player = rock.player();
            ServerLevel level = player.serverLevel();
            BlockPos pos = rock.pos();
            BlockState press = com.simibubi.create.AllBlocks.MECHANICAL_PRESS.getDefaultState();
            net.minecraft.world.phys.Vec3 toss = new net.minecraft.world.phys.Vec3(0.05, 0.2, -0.05);
            java.util.function.Function<net.minecraft.world.entity.Entity, net.minecraft.world.entity.item.ItemEntity> broken = breaker -> {
                var drop = new net.minecraft.world.entity.item.ItemEntity(level, pos.getX() + 0.3, pos.getY() + 0.6, pos.getZ() + 0.7, new ItemStack(press.getBlock()));
                drop.setDeltaMovement(toss);
                NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.level.BlockDropsEvent(level, pos, press, null, java.util.List.of(drop), breaker, ItemStack.EMPTY));
                return drop;
            };
            var mine = broken.apply(player);
            helper.assertTrue(mine.getDeltaMovement().lengthSqr() == 0, "a press the Harvester broke is tossed at " + mine.getDeltaMovement());
            helper.assertTrue(mine.getBoundingBox().getCenter().distanceTo(net.minecraft.world.phys.Vec3.atCenterOf(pos)) < 1e-6, "its drop is not in the middle of where it stood: " + mine.position());
            var noBody = broken.apply(null);
            helper.assertTrue(noBody.getDeltaMovement().equals(toss), "a press that no body broke lost its toss: " + noBody.getDeltaMovement());
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.STICK));
            var byHand = broken.apply(player);
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            helper.assertTrue(byHand.getDeltaMovement().equals(toss), "a press broken with a stick in the hand lost its toss");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void aBodyWithNoDiggingToolGetsNoDropsFromAMachine(GameTestHelper helper) {
        withRock(helper, ItemStack.EMPTY, rock -> {
            ServerPlayer player = rock.player();
            BlockState basin = com.simibubi.create.AllBlocks.BASIN.getDefaultState();
            helper.assertFalse(player.hasCorrectToolForDrops(basin, player.serverLevel(), rock.pos()), "bare hands harvested a Basin");
            helper.succeed();
        });
    }

    /** Rich rock gives its multiple, and of its own kind. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void richRockGivesMoreDust(GameTestHelper helper) {
        withRock(helper, new ItemStack(ModItems.MECHANICAL_DRILL.get()), rock -> {
            ServerPlayer player = rock.player();
            player.serverLevel().setBlock(rock.pos(), ModBlocks.RICH_ASTEROID_METALLIC.get().defaultBlockState(), 3);
            float dustBefore = player.getData(ModAttachments.DUST).get(DustKinds.METALLIC);
            helper.assertTrue(rock.breakIt().isCanceled(), "the drill leaves the vanilla break to run");
            float gained = player.getData(ModAttachments.DUST).get(DustKinds.METALLIC) - dustBefore;
            float wanted = (float) (Config.DRILL_DUST_YIELD.get() * Config.RICH_ROCK_DUST.get());
            helper.assertTrue(Math.abs(gained - wanted) < 1e-3, "rich rock gave " + gained + " dust, not " + wanted);
            helper.succeed();
        });
    }

    /**
     * A glowing crystal cluster (asteroid-crystals) is rock of its kind: it glows, and a drill grinds it to its kind's dust, twice a rock
     * block's (its {@code rock_dust} entry's yield).
     */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void aDrilledCrystalGivesItsKindsDust(GameTestHelper helper) {
        withRock(helper, new ItemStack(ModItems.MECHANICAL_DRILL.get()), rock -> {
            ServerPlayer player = rock.player();
            BlockState crystal = ModBlocks.CRYSTAL_ICE.get().defaultBlockState();
            helper.assertTrue(crystal.getLightEmission() == ModBlocks.CRYSTAL_LIGHT, "a crystal gives light " + crystal.getLightEmission());
            player.serverLevel().setBlock(rock.pos(), crystal, 3);
            float iceBefore = player.getData(ModAttachments.DUST).get(DustKinds.ICE);
            helper.assertTrue(rock.breakIt().isCanceled(), "the drill leaves the vanilla break to run");
            helper.assertTrue(rock.state().isAir(), "the crystal is still there");
            float gained = player.getData(ModAttachments.DUST).get(DustKinds.ICE) - iceBefore;
            float wanted = (float) (Config.DRILL_DUST_YIELD.get() * com.voidreclaimer.asteroid.AsteroidCrystalBlock.DUST_YIELD);
            helper.assertTrue(Math.abs(gained - wanted) < 1e-3, "an ice crystal gave " + gained + " ice dust, not " + wanted);
            helper.assertTrue(player.getData(ModAttachments.DUST).get(DustKinds.METALLIC) == 0f, "another kind gained dust");
            helper.succeed();
        });
    }

    /**
     * The generator grows crystals only in empty cells against a body's rock, each of that rock's kind; at a share of 0 it grows none.
     * The share is raised for the test so a single chunk holds plenty.
     */
    @GameTest(template = "empty", timeoutTicks = 100, batch = "crystal_share_config")
    public static void crystalsGrowOnlyAgainstTheirRock(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        AsteroidField field = fieldOf(space);
        AsteroidBody body = firstBody(field, AsteroidBody.Size.LARGE);
        BlockPos middle = BlockPos.containing(body.center());
        double share = Config.CRYSTAL_SHARE.get();
        try {
            Config.CRYSTAL_SHARE.set(0.05);
            var chunk = generated(space, field, middle, java.util.List.of());
            int crystals = 0;
            int reach = (int) Math.ceil(body.maxExtent()) + 2;
            BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
            for (int x = chunk.getPos().getMinBlockX(); x <= chunk.getPos().getMaxBlockX(); x++) {
                for (int z = chunk.getPos().getMinBlockZ(); z <= chunk.getPos().getMaxBlockZ(); z++) {
                    for (int y = Math.max(space.getMinBuildHeight(), middle.getY() - reach); y <= Math.min(space.getMaxBuildHeight() - 1, middle.getY() + reach); y++) {
                        BlockState state = chunk.getBlockState(at.set(x, y, z));
                        if (!(state.getBlock() instanceof com.voidreclaimer.asteroid.AsteroidCrystalBlock grown)) {
                            continue;
                        }
                        crystals++;
                        // A face against a body's rock of the crystal's own kind, as the field places it (in this chunk or the next).
                        boolean beside = false;
                        for (net.minecraft.core.Direction side : net.minecraft.core.Direction.values()) {
                            BlockPos next = at.relative(side);
                            beside |= field.bodiesIn(Math.floorDiv(next.getX(), AsteroidField.CELL), Math.floorDiv(next.getY(), AsteroidField.CELL),
                                    Math.floorDiv(next.getZ(), AsteroidField.CELL)).stream()
                                    .anyMatch(b -> b.contains(next.getX() + 0.5, next.getY() + 0.5, next.getZ() + 0.5) && ModBlocks.crystalBlock(b.kind()) == grown);
                        }
                        helper.assertTrue(beside, "a " + state + " at " + at + " touches no rock of its kind");
                    }
                }
            }
            helper.assertTrue(crystals >= 3, "a large rock's chunk grew " + crystals + " crystals at a share of 0.05");
            Config.CRYSTAL_SHARE.set(0.0);
            var bare = generated(space, field, middle, java.util.List.of());
            for (BlockPos pos : BlockPos.betweenClosed(chunk.getPos().getMinBlockX(), middle.getY() - reach, chunk.getPos().getMinBlockZ(),
                    chunk.getPos().getMaxBlockX(), middle.getY() + reach, chunk.getPos().getMaxBlockZ())) {
                helper.assertFalse(bare.getBlockState(pos).getBlock() instanceof com.voidreclaimer.asteroid.AsteroidCrystalBlock, "a crystal at " + pos + " at a share of 0");
            }
            helper.succeed();
        } finally {
            Config.CRYSTAL_SHARE.set(share);
        }
    }

    /** Puts the crystal and hollow shares back even after a failure. */
    @net.minecraft.gametest.framework.AfterBatch(batch = "crystal_share_config")
    public static void putTheCrystalShareBack(ServerLevel level) {
        Config.CRYSTAL_SHARE.set(Config.CRYSTAL_SHARE.getDefault());
        Config.HOLLOW_SHARE.set(Config.HOLLOW_SHARE.getDefault());
    }

    /**
     * A hollow giant (hollow-giants) generates with its cavern and its crack, chunk by chunk: at a hollow share of 1 the cavern's middle
     * and a point of the crack just under the surface are open (air, or a cluster on the wall), the cavern's walls grow clusters of the
     * giant's kind, and the giant's middle, where a Dense Core sits, stays rock; at a share of 0 the same places are rock.
     */
    @GameTest(template = "empty", timeoutTicks = 100, batch = "crystal_share_config")
    public static void aHollowGiantHasItsCavernAndCrack(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        AsteroidField field = fieldOf(space);
        AsteroidBody body = firstBody(field, AsteroidBody.Size.GIANT);
        com.voidreclaimer.asteroid.AsteroidHollows.Hollow hollow = com.voidreclaimer.asteroid.AsteroidHollows.of(body, 1.0);
        helper.assertTrue(hollow != null, "a giant is not hollow at a share of 1");
        java.util.function.DoubleFunction<BlockPos> along = share -> BlockPos.containing(body.center().add(
                hollow.dx() * body.rx() * share, hollow.dy() * body.ry() * share, hollow.dz() * body.rz() * share));
        BlockPos cavern = along.apply(com.voidreclaimer.asteroid.AsteroidHollows.OFFSET);
        BlockPos crack = along.apply(0.66);
        BlockPos middle = BlockPos.containing(body.center());
        double share = Config.HOLLOW_SHARE.get();
        try {
            Config.HOLLOW_SHARE.set(1.0);
            var inCavern = generated(space, field, cavern, java.util.List.of());
            BlockState open = inCavern.getBlockState(cavern);
            helper.assertTrue(open.isAir() || open.getBlock() instanceof com.voidreclaimer.asteroid.AsteroidCrystalBlock, "the cavern's middle holds " + open);
            int clusters = 0;
            for (BlockPos pos : BlockPos.betweenClosed(inCavern.getPos().getMinBlockX(), space.getMinBuildHeight(), inCavern.getPos().getMinBlockZ(),
                    inCavern.getPos().getMaxBlockX(), space.getMaxBuildHeight() - 1, inCavern.getPos().getMaxBlockZ())) {
                if (inCavern.getBlockState(pos).is(ModBlocks.crystalBlock(body.kind()))) {
                    clusters++;
                }
            }
            helper.assertTrue(clusters >= 3, "the cavern's chunk grew " + clusters + " clusters on its walls");
            BlockState cracked = generated(space, field, crack, java.util.List.of()).getBlockState(crack);
            helper.assertTrue(cracked.isAir() || cracked.getBlock() instanceof com.voidreclaimer.asteroid.AsteroidCrystalBlock, "the crack holds " + cracked);
            BlockState core = generated(space, field, middle, java.util.List.of()).getBlockState(middle);
            helper.assertFalse(core.isAir(), "the giant's middle was carved");
            Config.HOLLOW_SHARE.set(0.0);
            helper.assertFalse(generated(space, field, cavern, java.util.List.of()).getBlockState(cavern).isAir(), "a solid giant's cavern spot is open");
            helper.assertFalse(generated(space, field, crack, java.util.List.of()).getBlockState(crack).isAir(), "a solid giant's crack spot is open");
            helper.succeed();
        } finally {
            Config.HOLLOW_SHARE.set(share);
        }
    }

    /** The first ice cave with a cache, by these shares, in the cells round a far-off point no other test uses, with its giant. */
    private record IceCave(AsteroidBody body, com.voidreclaimer.asteroid.AsteroidHollows.Cache cache) {}

    private static IceCave firstIceCache(AsteroidField field, ServerLevel level, double hollows, double caches) {
        int fromY = Math.floorDiv(level.getMinBuildHeight(), AsteroidField.CELL);
        int toY = Math.floorDiv(level.getMaxBuildHeight() - 1, AsteroidField.CELL);
        for (int r = 0; r < 48; r++) {
            for (int cx = 300 - r; cx <= 300 + r; cx++) {
                for (int cz = -300 - r; cz <= -300 + r; cz++) {
                    if (Math.max(Math.abs(cx - 300), Math.abs(cz + 300)) != r) {
                        continue;
                    }
                    for (int cy = fromY; cy <= toY; cy++) {
                        for (AsteroidBody body : field.bodiesIn(cx, cy, cz)) {
                            var cache = com.voidreclaimer.asteroid.IceCaches.cacheOf(body, hollows, caches);
                            if (cache != null && cache.at().getY() >= level.getMinBuildHeight() && cache.at().getY() < level.getMaxBuildHeight()) {
                                return new IceCave(body, cache);
                            }
                        }
                    }
                }
            }
        }
        throw new IllegalStateException("no ice cave with a cache near cell (300, -300)");
    }

    /**
     * An ice cave's frozen-in cache (ice-cave-cache): a hollow ice giant the world generates at the default shares holds an Old Locker in
     * its cache's cell with the cache's loot table, filled when opened. A second pass over its chunk after the loot is taken leaves the
     * emptied locker as it is, so a cache is never placed or filled twice; a pass over the cell as rock again sets the locker and clears a
     * cluster grown in front of it.
     */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void anIceCaveHoldsAFrozenCacheOnce(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        AsteroidField field = fieldOf(space);
        double hollows = Config.HOLLOW_SHARE.getDefault();
        double caches = Config.ICE_CACHE_SHARE.getDefault();
        IceCave cave = firstIceCache(field, space, hollows, caches);
        BlockPos at = cave.cache().at();
        BlockPos front = at.relative(cave.cache().open());
        net.minecraft.world.level.ChunkPos chunk = new net.minecraft.world.level.ChunkPos(at);
        space.setChunkForced(chunk.x, chunk.z, true);
        space.getChunk(chunk.x, chunk.z);
        space.getChunk(front);
        helper.runAfterDelay(5, () -> {
            var locker = space.getBlockEntity(at) instanceof com.voidreclaimer.relic.RelicLockerBlockEntity found ? found : null;
            helper.assertTrue(locker != null, "no locker in the ice cave's cache cell " + at + ", found " + space.getBlockState(at));
            helper.assertTrue(com.voidreclaimer.asteroid.IceCaches.LOOT.equals(locker.getLootTable()), "the cache's loot table is " + locker.getLootTable());
            helper.assertFalse(space.getBlockState(front).getBlock() instanceof com.voidreclaimer.asteroid.AsteroidCrystalBlock, "a cluster blocks the cache's face");
            locker.unpackLootTable(null);
            helper.assertFalse(locker.isEmpty(), "the cache held nothing when opened");
            locker.clearContent();
            com.voidreclaimer.asteroid.IceCaches.place(space, chunk, field, hollows, caches);
            var again = space.getBlockEntity(at) instanceof com.voidreclaimer.relic.RelicLockerBlockEntity found ? found : null;
            helper.assertTrue(again != null && again.getLootTable() == null && again.isEmpty(), "a second pass filled the taken cache again");
            // As rock again, with a cluster grown in front: a pass sets the locker back, with its loot, and clears the cluster.
            space.setBlock(at, AsteroidChunkGenerator.blockFor(cave.body().kind()), 3);
            space.setBlock(front, ModBlocks.crystalBlock(cave.body().kind()).defaultBlockState(), 3);
            com.voidreclaimer.asteroid.IceCaches.place(space, chunk, field, hollows, caches);
            var placed = space.getBlockEntity(at) instanceof com.voidreclaimer.relic.RelicLockerBlockEntity found ? found : null;
            helper.assertTrue(placed != null && com.voidreclaimer.asteroid.IceCaches.LOOT.equals(placed.getLootTable()), "a pass over the rock set no cache");
            helper.assertTrue(space.getBlockState(front).isAir(), "the cluster in front of the cache stayed: " + space.getBlockState(front));
            helper.succeed();
        });
    }

    /**
     * The Harvester grinds rich rock to dust, as it does ore (the owner's "Build it" of 2026-11-24, n1124d-rich-rock-whole): the block is
     * taken, nothing drops, and the dust is the rich multiple of its own kind. Plain rock it still lets drop whole (the test before).
     */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void aHarvesterGrindsRichRockToDust(GameTestHelper helper) {
        withRock(helper, new ItemStack(ModItems.MATTER_HARVESTER.get()), rock -> {
            ServerPlayer player = rock.player();
            player.serverLevel().setBlock(rock.pos(), ModBlocks.RICH_ASTEROID_METALLIC.get().defaultBlockState(), 3);
            float dustBefore = player.getData(ModAttachments.DUST).get(DustKinds.METALLIC);
            helper.assertTrue(rock.breakIt().isCanceled(), "the Harvester let rich rock drop whole");
            float gained = player.getData(ModAttachments.DUST).get(DustKinds.METALLIC) - dustBefore;
            float wanted = (float) (Config.DRILL_DUST_YIELD.get() * Config.RICH_ROCK_DUST.get());
            helper.assertTrue(Math.abs(gained - wanted) < 1e-3, "the Harvester's rich rock gave " + gained + " dust, not " + wanted);
            helper.succeed();
        });
    }

    /** Ore goes to dust under a Drill: only a tool that takes it whole gets the ore. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void aDrillGrindsOre(GameTestHelper helper) {
        oreIsGround(helper, new ItemStack(ModItems.MECHANICAL_DRILL.get()));
    }

    /** The Harvester takes plain rock whole, and not ore: only the Mining Laser does. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void aHarvesterGrindsOre(GameTestHelper helper) {
        oreIsGround(helper, new ItemStack(ModItems.MATTER_HARVESTER.get()));
    }

    /**
     * A real Create drill on a motor, with no player behind it, gets a share of the ore (a tick's work for a share of 0 and of 1), and a crash,
     * which breaks ore through the world, keeps all of it. Its own batch, since it changes that setting.
     */
    @GameTest(template = "empty", timeoutTicks = 900, batch = "machineOre")
    public static void aCreateDrillGetsAShareOfTheOre(GameTestHelper helper) {
        BlockPos origin = new BlockPos(192_400, 300, 8);
        TestAreas.inEntityTickingArea(helper, origin, 2, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            double share = Config.MACHINE_ORE_SHARE.get();
            BlockPos ore = origin.east(2);
            var facing = com.simibubi.create.content.kinetics.base.DirectionalKineticBlock.FACING;
            space.setBlock(origin, com.simibubi.create.AllBlocks.CREATIVE_MOTOR.get().defaultBlockState().setValue(facing, net.minecraft.core.Direction.EAST), 3);
            space.setBlock(origin.east(), com.simibubi.create.AllBlocks.MECHANICAL_DRILL.get().defaultBlockState().setValue(facing, net.minecraft.core.Direction.EAST), 3);
            java.util.function.IntSupplier rawIron = () -> {
                var found = space.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(ore).inflate(4.0));
                int count = found.stream().filter(item -> item.getItem().is(net.minecraft.world.item.Items.RAW_IRON)).mapToInt(item -> item.getItem().getCount()).sum();
                found.forEach(net.minecraft.world.entity.Entity::discard);
                return count;
            };
            Config.MACHINE_ORE_SHARE.set(0.0);
            space.setBlock(ore, ModBlocks.ASTEROID_IRON_ORE.get().defaultBlockState(), 3);
            helper.startSequence().thenWaitUntil(() -> helper.assertTrue(space.getBlockState(ore).isAir(), "the drill has not broken the ore")).thenExecute(() -> {
                int none = rawIron.getAsInt();
                Config.MACHINE_ORE_SHARE.set(1.0);
                space.setBlock(ore, ModBlocks.ASTEROID_IRON_ORE.get().defaultBlockState(), 3);
                helper.assertTrue(none == 0, "a share of 0 still dropped " + none);
            }).thenWaitUntil(() -> helper.assertTrue(space.getBlockState(ore).isAir(), "the drill has not broken the ore")).thenExecute(() -> {
                int all = rawIron.getAsInt();
                Config.MACHINE_ORE_SHARE.set(0.0);
                space.setBlock(origin.east(), Blocks.AIR.defaultBlockState(), 3);
                space.setBlock(origin, Blocks.AIR.defaultBlockState(), 3);
                space.setBlock(ore, ModBlocks.ASTEROID_IRON_ORE.get().defaultBlockState(), 3);
                space.destroyBlock(ore, true);
                int crashed = rawIron.getAsInt();
                Config.MACHINE_ORE_SHARE.set(share);
                helper.assertTrue(all == 1, "a share of 1 dropped " + all);
                helper.assertTrue(crashed == 1, "a crash, with a share of 0, dropped " + crashed);
                helper.succeed();
            });
        });
    }

    /** An addon's tool that takes ore whole can dig, and the ore drops for it. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void anAddonToolTakesOreWhole(GameTestHelper helper) {
        ItemStack tool = new ItemStack(net.minecraft.world.item.Items.STICK);
        tool.set(com.voidreclaimer.registry.ModDataComponents.MODULE.get(), com.voidreclaimer.api.body.ModuleStats.simple(ModuleKind.TOOL, 1, 0f));
        tool.set(com.voidreclaimer.registry.ModDataComponents.TOOL_MODULE.get(), GameTestPack.ORE_TAKER);
        withRock(helper, tool, rock -> {
            rock.player().serverLevel().setBlock(rock.pos(), ModBlocks.ASTEROID_IRON_ORE.get().defaultBlockState(), 3);
            helper.assertTrue(com.voidreclaimer.asteroid.Drilling.canDig(rock.player()), "an addon's tool can't dig");
            float dustBefore = rock.player().getData(ModAttachments.DUST).get(DustKinds.METALLIC);
            helper.assertFalse(rock.breakIt().isCanceled(), "the addon's tool lost the ore");
            helper.assertTrue(rock.player().getData(ModAttachments.DUST).get(DustKinds.METALLIC) == dustBefore, "it gave dust for ore it took whole");
            helper.succeed();
        });
    }

    /**
     * The extension point {@code void_reclaimer:rock_dust} (n1201a-x-pack-ore-dust): a block a pack tags as ore is ground like any other, and
     * gives the dust its data map entry names. The test pack gives dried kelp blocks carbon at twice the usual yield.
     */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void aPacksOreGrindsToTheDustItsEntryNames(GameTestHelper helper) {
        withRock(helper, new ItemStack(ModItems.MATTER_HARVESTER.get()), rock -> {
            rock.player().serverLevel().setBlock(rock.pos(), Blocks.DRIED_KELP_BLOCK.defaultBlockState(), 3);
            float before = rock.player().getData(ModAttachments.DUST).get(DustKinds.CARBON);
            helper.assertTrue(rock.breakIt().isCanceled(), "the pack's ore dropped");
            helper.assertTrue(rock.state().isAir(), "the pack's ore is still there");
            float gained = rock.player().getData(ModAttachments.DUST).get(DustKinds.CARBON) - before;
            float meant = 2f * Config.DRILL_DUST_YIELD.get().floatValue();
            helper.assertTrue(Math.abs(gained - meant) < 1e-3, "the pack's ore gave " + gained + " carbon dust, not its entry's " + meant);
            helper.succeed();
        });
    }

    /**
     * Nothing changed in play when the dust kind moved into data (n1201a-x-pack-ore-dust): every asteroid block of ours has a
     * {@code rock_dust} entry of its own kind, at its own yield (1, a crystal cluster's 2: asteroid-crystals).
     */
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void everyAsteroidBlockGrindsToItsOwnKind(GameTestHelper helper) {
        int rocks = 0;
        for (net.minecraft.world.level.block.Block block : net.minecraft.core.registries.BuiltInRegistries.BLOCK) {
            if (block instanceof com.voidreclaimer.asteroid.AsteroidBlock asteroid) {
                rocks++;
                var entry = block.builtInRegistryHolder().getData(com.voidreclaimer.registry.ModDataMaps.ROCK_DUST);
                helper.assertTrue(entry != null && entry.kind().equals(asteroid.dustKind()) && entry.yield() == asteroid.dustYield(),
                        net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block) + " grinds to " + entry + ", not " + asteroid.dustKind() + " at " + asteroid.dustYield());
                // The tag decides that it is ground at all, as the AsteroidBlock class did before the map.
                helper.assertTrue(block.defaultBlockState().is(ModBlocks.ASTEROID_BLOCKS),
                        net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block) + " is not in #void_reclaimer:asteroid_blocks, so no drill grinds it");
            }
        }
        helper.assertTrue(rocks > 30, "only " + rocks + " asteroid blocks were found");
        helper.succeed();
    }

    /**
     * The tags decide whether a block is ground, and the map only what dust it gives (n1201a-x-pack-ore-dust, row
     * n1201d-rock-dust-no-fallback): the GameTest pack's Packed Mud is asteroid rock with no entry, so the drill grinds it for no dust.
     */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void aDrillGrindsAsteroidRockWithNoEntry(GameTestHelper helper) {
        withRock(helper, new ItemStack(ModItems.MECHANICAL_DRILL.get()), rock -> {
            rock.player().serverLevel().setBlock(rock.pos(), Blocks.PACKED_MUD.defaultBlockState(), 3);
            float before = rock.player().getData(ModAttachments.DUST).total();
            helper.assertTrue(rock.breakIt().isCanceled() && rock.state().isAir(), "the drill let asteroid rock with no rock_dust entry drop whole");
            helper.assertTrue(rock.player().getData(ModAttachments.DUST).total() == before, "rock with no rock_dust entry gave dust");
            helper.succeed();
        });
    }

    /** As {@link #aDrillGrindsAsteroidRockWithNoEntry}: the pack's Mud Bricks are rich rock with no entry, so the Harvester grinds them for no dust. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void aHarvesterGrindsRichRockWithNoEntry(GameTestHelper helper) {
        withRock(helper, new ItemStack(ModItems.MATTER_HARVESTER.get()), rock -> {
            rock.player().serverLevel().setBlock(rock.pos(), Blocks.MUD_BRICKS.defaultBlockState(), 3);
            float before = rock.player().getData(ModAttachments.DUST).total();
            helper.assertTrue(rock.breakIt().isCanceled() && rock.state().isAir(), "the Harvester let rich rock with no rock_dust entry drop whole");
            helper.assertTrue(rock.player().getData(ModAttachments.DUST).total() == before, "rich rock with no rock_dust entry gave dust");
            helper.succeed();
        });
    }

    /**
     * A {@code rock_dust} kind no pack registers (the GameTest pack's Honeycomb Block names {@code void_reclaimer_test:no_such_dust}) is
     * never granted, so it can't count toward a {@code dust_kinds_held} milestone: the block is ground for no dust.
     */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void aDustKindNoPackRegistersIsNotGranted(GameTestHelper helper) {
        withRock(helper, new ItemStack(ModItems.MECHANICAL_DRILL.get()), rock -> {
            rock.player().serverLevel().setBlock(rock.pos(), Blocks.HONEYCOMB_BLOCK.defaultBlockState(), 3);
            var before = rock.player().getData(ModAttachments.DUST);
            helper.assertTrue(rock.breakIt().isCanceled() && rock.state().isAir(), "the drill did not grind the pack's rock");
            var after = rock.player().getData(ModAttachments.DUST);
            helper.assertTrue(after.get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "no_such_dust")) == 0f
                    && after.kindsHeld() == before.kindsHeld(), "an unregistered dust kind was granted: " + after);
            helper.succeed();
        });
    }

    private static void oreIsGround(GameTestHelper helper, ItemStack tool) {
        withRock(helper, tool, rock -> {
            ServerPlayer player = rock.player();
            player.serverLevel().setBlock(rock.pos(), ModBlocks.ASTEROID_IRON_ORE.get().defaultBlockState(), 3);
            float dustBefore = player.getData(ModAttachments.DUST).get(DustKinds.METALLIC);
            helper.assertTrue(rock.breakIt().isCanceled(), tool + " let the ore drop");
            helper.assertTrue(rock.state().isAir(), "the ore is still there");
            float gained = player.getData(ModAttachments.DUST).get(DustKinds.METALLIC) - dustBefore;
            helper.assertTrue(gained > 0f, tool + " gave no dust for ore");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void drillIsOfflineInLowPowerMode(GameTestHelper helper) {
        withRock(helper, new ItemStack(ModItems.MECHANICAL_DRILL.get()), rock -> {
            EnergyData energy = rock.player().getData(ModAttachments.ENERGY);
            rock.player().setData(ModAttachments.ENERGY, new EnergyData(0f, energy.capacity(), true));
            helper.assertTrue(rock.speed() == 0f, "powered-down drill still digs");
            helper.assertTrue(rock.breakIt().isCanceled() && !rock.state().isAir(), "powered-down drill broke the rock");
            helper.succeed();
        });
    }

    /**
     * The extension point {@code ToolModuleType.grindsRock} and {@code energyPerBreak} (n1201a-x-addon-drill): an addon's tool that grinds
     * digs asteroid rock, grinds it to its dust as our drill does, and spends its own energy for the block, not the drill's.
     */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void anAddonToolGrindsRockForItsOwnEnergy(GameTestHelper helper) {
        ItemStack tool = new ItemStack(net.minecraft.world.item.Items.STICK);
        tool.set(com.voidreclaimer.registry.ModDataComponents.MODULE.get(), com.voidreclaimer.api.body.ModuleStats.simple(ModuleKind.TOOL, 1, 0f));
        tool.set(com.voidreclaimer.registry.ModDataComponents.TOOL_MODULE.get(), GameTestPack.GRINDER);
        withRock(helper, tool, rock -> {
            ServerPlayer player = rock.player();
            helper.assertTrue(com.voidreclaimer.asteroid.Drilling.canDig(player), "an addon's grinding tool can't dig");
            float dustBefore = player.getData(ModAttachments.DUST).get(DustKinds.METALLIC);
            float energyBefore = player.getData(ModAttachments.ENERGY).energy();
            helper.assertTrue(rock.breakIt().isCanceled(), "the addon's grinder let the rock drop whole");
            helper.assertTrue(rock.state().isAir(), "the rock is still there");
            float gained = player.getData(ModAttachments.DUST).get(DustKinds.METALLIC) - dustBefore;
            helper.assertTrue(Math.abs(gained - Config.DRILL_DUST_YIELD.get()) < 1e-3, "the grinder gave " + gained + " dust, not the drill's");
            float spent = energyBefore - player.getData(ModAttachments.ENERGY).energy();
            helper.assertTrue(Math.abs(spent - GameTestPack.GRINDER_ENERGY) < 0.01, "the grinder spent " + spent + ", not its own " + GameTestPack.GRINDER_ENERGY);
            helper.succeed();
        });
    }

    /** An addon's tool whose energy cost is NaN (n1201a-x-addon-drill, review) still grinds, and the break costs nothing: the body's energy stays a number. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void aNaNEnergyCostSpendsNothing(GameTestHelper helper) {
        ItemStack tool = new ItemStack(net.minecraft.world.item.Items.STICK);
        tool.set(com.voidreclaimer.registry.ModDataComponents.MODULE.get(), com.voidreclaimer.api.body.ModuleStats.simple(ModuleKind.TOOL, 1, 0f));
        tool.set(com.voidreclaimer.registry.ModDataComponents.TOOL_MODULE.get(), GameTestPack.NAN_GRINDER);
        withRock(helper, tool, rock -> {
            float before = rock.player().getData(ModAttachments.ENERGY).energy();
            helper.assertTrue(rock.breakIt().isCanceled() && rock.state().isAir(), "the NaN grinder did not grind the rock");
            float after = rock.player().getData(ModAttachments.ENERGY).energy();
            helper.assertTrue(after == before, "a NaN energy cost left the body's energy at " + after + ", not " + before);
            helper.succeed();
        });
    }
}
