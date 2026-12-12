package com.voidreclaimer.gametest.control;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.control.ControlSettings;
import com.voidreclaimer.control.Controls;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.link.FarScreenPlaces;
import com.voidreclaimer.link.FarScreens;
import com.voidreclaimer.link.RelayList;
import com.voidreclaimer.link.Relays;
import com.voidreclaimer.network.ControlSettingAnswerPayload;
import com.voidreclaimer.network.ControlSettingPayload;
import com.voidreclaimer.network.ControlSettingPayload.Value;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModRegistries;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.space.GravityMode;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.station.ArtificialMassBlockEntity;
import com.voidreclaimer.station.GravityGeneratorBlockEntity;
import com.voidreclaimer.station.GravityGeneratorMenu;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/**
 * A setting written from afar ({@code network/ControlSettingPayload}, control-setting-write, the Control Panel plan's PR 41): a write that
 * reaches a Gravity Generator on the far screens list over a relay sets it through its own setter and is answered with what its row now
 * shows; every refusal says why and changes nothing; a burst in one tick is cut at the budget; a removed ship's lingering plot is refused.
 * The relay rows are noted where each body is, their blocks in a chunk far off, and taken off again at the end and after the batch; the
 * tests stand 12,000 blocks apart along z, past a relay's reach, so one test's relay never reaches another's generator.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ControlSettingWriteGameTests {
    private ControlSettingWriteGameTests() {}

    private static final String BATCH = "control_setting_write";
    private static final BlockPos WRITE_SPOT = new BlockPos(868_000, 80, 0);
    private static final BlockPos BURST_SPOT = new BlockPos(869_008, 80, 12_000);
    private static final BlockPos LINGERING_SPOT = new BlockPos(870_000, 80, 24_000);
    private static final BlockPos SHARED_SPOT = new BlockPos(871_000, 80, 36_000);
    private static final UUID WRITE_RELAY = new UUID(868_000L, 1L);
    private static final UUID BURST_RELAY = new UUID(869_008L, 1L);
    private static final ResourceLocation GENERATOR = BuiltInRegistries.BLOCK.getKey(ModBlocks.GRAVITY_GENERATOR.get());

    @AfterBatch(batch = BATCH)
    public static void afterControlSettingWrite(ServerLevel level) {
        ServerLevel space = level.getServer().getLevel(ModDimensions.DEEP_SPACE);
        if (space != null) {
            space.setData(ModAttachments.RELAYS, Relays.of(space).without(WRITE_RELAY).without(BURST_RELAY));
            HeldDecks.removeShipsNear(space, LINGERING_SPOT, 40);
        }
    }

    private static void relayAt(ServerLevel space, UUID id, ServerPlayer player) {
        Relays.note(space, new RelayList.Entry(id, new BlockPos((int) player.getX(), 80, 900_000), player.position(), true, Optional.empty()));
    }

    private static String key(Component text) {
        return text.getContents() instanceof TranslatableContents translatable ? translatable.getKey() : text.getString();
    }

    /** Everything the generator's settings hold, to see that a refusal changed none of it. */
    private static String state(GravityGeneratorBlockEntity generator) {
        return "on " + generator.isOn() + ", mode " + generator.mode().id() + ", box " + generator.boxShape() + ", radius " + generator.radius()
                + ", strength " + generator.strength();
    }

    private static ControlSettingPayload ask(ServerLevel space, BlockPos pos, ResourceLocation block, ResourceLocation setting, Value value) {
        return new ControlSettingPayload(GlobalPos.of(space.dimension(), pos), block, setting, value);
    }

    /** That a write of {@code value} to {@code setting} was applied, its answer what the setting's row shows now. */
    private static void applied(GameTestHelper helper, ServerPlayer player, ServerLevel space, GravityGeneratorBlockEntity generator, ResourceLocation setting,
            Value value, String what) {
        ControlSettingAnswerPayload answer = ControlSettingPayload.write(player, ask(space, generator.getBlockPos(), GENERATOR, setting, value));
        Component shows = display(ModRegistries.CONTROL_SETTINGS.get(setting), generator);
        helper.assertTrue(answer.applied() && answer.text().equals(shows) && answer.setting().equals(setting)
                        && answer.place().equals(GlobalPos.of(space.dimension(), generator.getBlockPos())),
                what + " was answered " + answer + ", its row shows " + shows);
    }

    @SuppressWarnings("unchecked")
    private static <T extends BlockEntity> Component display(com.voidreclaimer.api.control.ControlSetting<T> setting, BlockEntity blockEntity) {
        return setting.display((T) blockEntity);
    }

    /** That a write of {@code value} was refused saying {@code want} and left the generator as it was. */
    private static void refused(GameTestHelper helper, ServerPlayer player, ServerLevel space, GravityGeneratorBlockEntity generator, ResourceLocation block,
            ResourceLocation setting, Value value, String want, String what) {
        String before = state(generator);
        ControlSettingAnswerPayload answer = ControlSettingPayload.write(player, ask(space, generator.getBlockPos(), block, setting, value));
        helper.assertTrue(!answer.applied() && want.equals(key(answer.text())), what + " was answered " + answer + ", want " + want);
        helper.assertTrue(before.equals(state(generator)), what + " changed the generator from " + before + " to " + state(generator));
    }

    /**
     * A Gravity Generator on the far screens list, in reach over a relay: a step up of its radius sets one block more, a Shift-step the big
     * step more, a number of its strength snaps to the tenths, its switch turns off and a step of its mode moves on to plane mode, each answered
     * with what the row now shows. Refused, the generator unchanged: an unknown setting, another block's setting (a number and a step), the
     * shape in point mode ("does nothing now"); a value of the wrong kind, NaN, an option not offered, a step of 2 and a step of a switch
     * ("does not fit"); with the relay gone, out of reach; a place in a chunk no one loaded, which stays unloaded; and with the generator
     * swapped for an Artificial Mass since the row was read, "gone", the mass untouched.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = BATCH)
    public static void aReachedWriteSetsThroughTheSetterAndEveryRefusalChangesNothing(GameTestHelper helper) {
        BlockPos pos = WRITE_SPOT;
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            space.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            space.setBlock(pos, ModBlocks.GRAVITY_GENERATOR.get().defaultBlockState(), 3);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 2, pos.getZ() + 20.5);
            try {
                GravityGeneratorBlockEntity generator = (GravityGeneratorBlockEntity) space.getBlockEntity(pos);
                Controls.apply(generator, ControlSettings.GRAVITY_GENERATOR_RADIUS.getId(), 5.0, null);
                Controls.apply(generator, ControlSettings.GRAVITY_GENERATOR_MODE.getId(), "point", null);
                Controls.apply(generator, ControlSettings.GRAVITY_GENERATOR_ON.getId(), true, null);
                player.setData(ModAttachments.FAR_SCREENS, FarScreens.NONE);
                FarScreenPlaces.note(player, GlobalPos.of(space.dimension(), pos));
                ResourceLocation radius = ControlSettings.GRAVITY_GENERATOR_RADIUS.getId();
                space.setData(ModAttachments.RELAYS, Relays.of(space).without(WRITE_RELAY));
                refused(helper, player, space, generator, GENERATOR, radius, new Value.Step((byte) 1, false),
                        "message.void_reclaimer.control.out_of_reach", "a write with no relay");
                relayAt(space, WRITE_RELAY, player);
                applied(helper, player, space, generator, radius, new Value.Step((byte) 1, false), "a step up of the radius");
                helper.assertTrue(generator.radius() == 6, "a step up from 5 set the radius " + generator.radius());
                applied(helper, player, space, generator, radius, new Value.Step((byte) 1, true), "a Shift-step up of the radius");
                int big = Math.min(6 + GravityGeneratorMenu.BIG_SIZE, GravityGeneratorBlockEntity.maxRadius());
                helper.assertTrue(generator.radius() == big, "a Shift-step up from 6 set the radius " + generator.radius() + ", want " + big);
                applied(helper, player, space, generator, radius, new Value.Step((byte) -1, false), "a step down of the radius");
                helper.assertTrue(generator.radius() == big - 1, "a step down from " + big + " set the radius " + generator.radius());
                applied(helper, player, space, generator, ControlSettings.GRAVITY_GENERATOR_STRENGTH.getId(), new Value.Number(0.33), "a strength of 0.33");
                helper.assertTrue(generator.strength() == 0.3, "a strength of 0.33 set " + generator.strength() + ", not the tenth 0.3");
                applied(helper, player, space, generator, ControlSettings.GRAVITY_GENERATOR_ON.getId(), new Value.On(false), "the switch off");
                helper.assertFalse(generator.isOn(), "the switch written off is on");
                ResourceLocation shape = ControlSettings.GRAVITY_GENERATOR_SHAPE.getId();
                refused(helper, player, space, generator, GENERATOR, shape, new Value.Option("box"), ControlSettingPayload.INACTIVE, "the shape in point mode");
                applied(helper, player, space, generator, ControlSettings.GRAVITY_GENERATOR_MODE.getId(), new Value.Step((byte) 1, false), "a step of the mode");
                helper.assertTrue(generator.mode() == GravityMode.PLANE, "a step of the mode from point gave " + generator.mode().id());

                refused(helper, player, space, generator, GENERATOR, shape, new Value.Option("cube"), ControlSettingPayload.BAD_VALUE, "a shape not offered");
                refused(helper, player, space, generator, GENERATOR, VoidReclaimer.id("gravity_generator/spin"), new Value.Number(3),
                        ControlSettingPayload.INACTIVE, "an unknown setting");
                refused(helper, player, space, generator, GENERATOR, ControlSettings.ARTIFICIAL_MASS_MASS.getId(), new Value.Number(0.5),
                        ControlSettingPayload.INACTIVE, "the Artificial Mass's mass on a generator");
                refused(helper, player, space, generator, GENERATOR, ControlSettings.ARTIFICIAL_MASS_MASS.getId(), new Value.Step((byte) 1, false),
                        ControlSettingPayload.INACTIVE, "a step of the Artificial Mass's mass on a generator");
                refused(helper, player, space, generator, GENERATOR, radius, new Value.On(true), ControlSettingPayload.BAD_VALUE, "a switch's value for the radius");
                refused(helper, player, space, generator, GENERATOR, radius, new Value.Number(Double.NaN), ControlSettingPayload.BAD_VALUE, "a NaN radius");
                refused(helper, player, space, generator, GENERATOR, radius, new Value.Step((byte) 2, false), ControlSettingPayload.BAD_VALUE, "a step of 2");
                refused(helper, player, space, generator, GENERATOR, ControlSettings.GRAVITY_GENERATOR_ON.getId(), new Value.Step((byte) 1, false),
                        ControlSettingPayload.BAD_VALUE, "a step of the switch");

                BlockPos far = pos.offset(640, 0, 640);
                ChunkPos farChunk = new ChunkPos(far);
                helper.assertFalse(space.getChunkSource().hasChunk(farChunk.x, farChunk.z), "the far chunk was loaded before the write");
                ControlSettingAnswerPayload unloaded = ControlSettingPayload.write(player, ask(space, far, GENERATOR, radius, new Value.Step((byte) 1, false)));
                helper.assertTrue(!unloaded.applied() && "message.void_reclaimer.control.not_loaded".equals(key(unloaded.text())),
                        "a write to a chunk no one loaded was answered " + unloaded);
                helper.assertFalse(space.getChunkSource().hasChunk(farChunk.x, farChunk.z), "the refused write loaded the far chunk");

                space.setBlock(pos, ModBlocks.ARTIFICIAL_MASS.get().defaultBlockState(), 3);
                ArtificialMassBlockEntity mass = (ArtificialMassBlockEntity) space.getBlockEntity(pos);
                double massBefore = mass.mass();
                ControlSettingAnswerPayload swapped = ControlSettingPayload.write(player, ask(space, pos, GENERATOR, radius, new Value.Step((byte) 1, false)));
                helper.assertTrue(!swapped.applied() && ControlSettingPayload.GONE.equals(key(swapped.text())), "a write to a swapped generator was answered " + swapped);
                ControlSettingAnswerPayload massRow = ControlSettingPayload.write(player, ask(space, pos, GENERATOR,
                        ControlSettings.ARTIFICIAL_MASS_MASS.getId(), new Value.Number(massBefore == 0.5 ? 0.25 : 0.5)));
                helper.assertTrue(!massRow.applied() && mass.mass() == massBefore, "a write by the generator's row to the mass now there was answered " + massRow);
                helper.succeed();
            } finally {
                space.setData(ModAttachments.RELAYS, Relays.of(space).without(WRITE_RELAY));
                player.setData(ModAttachments.FAR_SCREENS, FarScreens.NONE);
                TestPlayers.remove(player);
                space.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            }
        });
    }

    /**
     * Writes past {@link ControlSettingPayload#WRITES_PER_TICK} in one tick are dropped unanswered and change nothing, those within it are
     * applied; the next tick the budget is whole again.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = BATCH)
    public static void aBurstOfWritesInOneTickIsCutAtTheBudget(GameTestHelper helper) {
        BlockPos pos = BURST_SPOT;
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            space.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            space.setBlock(pos, ModBlocks.GRAVITY_GENERATOR.get().defaultBlockState(), 3);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 2, pos.getZ() + 20.5);
            GravityGeneratorBlockEntity generator = (GravityGeneratorBlockEntity) space.getBlockEntity(pos);
            Runnable done = () -> {
                space.setData(ModAttachments.RELAYS, Relays.of(space).without(BURST_RELAY));
                player.setData(ModAttachments.FAR_SCREENS, FarScreens.NONE);
                TestPlayers.remove(player);
                space.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            };
            try {
                Controls.apply(generator, ControlSettings.GRAVITY_GENERATOR_RADIUS.getId(), 1.0, null);
                player.setData(ModAttachments.FAR_SCREENS, FarScreens.NONE);
                FarScreenPlaces.note(player, GlobalPos.of(space.dimension(), pos));
                relayAt(space, BURST_RELAY, player);
                ControlSettingPayload up = ask(space, pos, GENERATOR, ControlSettings.GRAVITY_GENERATOR_RADIUS.getId(), new Value.Step((byte) 1, false));
                int answered = 0;
                for (int i = 0; i < ControlSettingPayload.WRITES_PER_TICK + 3; i++) {
                    ControlSettingAnswerPayload answer = ControlSettingPayload.receive(player, up);
                    if (answer != null) {
                        helper.assertTrue(answer.applied(), "write " + i + " of the burst was refused: " + answer);
                        answered++;
                    }
                }
                helper.assertTrue(answered == ControlSettingPayload.WRITES_PER_TICK && generator.radius() == 1 + ControlSettingPayload.WRITES_PER_TICK,
                        "a burst of " + (ControlSettingPayload.WRITES_PER_TICK + 3) + " writes in one tick: " + answered + " answered, the radius "
                                + generator.radius() + ", want " + ControlSettingPayload.WRITES_PER_TICK + " and " + (1 + ControlSettingPayload.WRITES_PER_TICK));
            } catch (RuntimeException e) {
                done.run();
                throw e;
            }
            helper.runAfterDelay(1, () -> {
                try {
                    ControlSettingAnswerPayload next = ControlSettingPayload.receive(player,
                            ask(space, pos, GENERATOR, ControlSettings.GRAVITY_GENERATOR_RADIUS.getId(), new Value.Step((byte) 1, false)));
                    helper.assertTrue(next != null && next.applied() && generator.radius() == 2 + ControlSettingPayload.WRITES_PER_TICK,
                            "the tick after the burst a write was answered " + next + ", the radius " + generator.radius());
                    helper.succeed();
                } finally {
                    done.run();
                }
            });
        });
    }

    /**
     * Renames and pins share the setting writes' budget (control-writes-budget): a burst of renames in one tick is cut at
     * {@link ControlSettingPayload#WRITES_PER_TICK}, a pin and a setting write that tick are then dropped too, and the next tick a pin is
     * taken again. Their targets are nowhere, so every one taken is refused by a gate: what is counted is what reaches the gates at all.
     */
    @GameTest(template = "empty", timeoutTicks = 200, batch = BATCH)
    public static void renamesAndPinsShareTheWriteBudget(GameTestHelper helper) {
        BlockPos pos = SHARED_SPOT;
        TestAreas.inLoadedArea(helper, pos, 1, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, pos.getX() + 0.5, pos.getY() + 2, pos.getZ() + 0.5);
            GlobalPos nowhere = GlobalPos.of(space.dimension(), pos.above(40));
            ResourceLocation chest = BuiltInRegistries.BLOCK.getKey(Blocks.CHEST);
            int taken;
            boolean pinTaken;
            ControlSettingAnswerPayload setting;
            try {
                taken = 0;
                for (int i = 0; i < ControlSettingPayload.WRITES_PER_TICK + 2; i++) {
                    if (com.voidreclaimer.network.RenameBlockPayload.receive(player, new com.voidreclaimer.network.RenameBlockPayload(nowhere, chest, "n" + i))) {
                        taken++;
                    }
                }
                pinTaken = com.voidreclaimer.network.PinBlockPayload.receive(player, new com.voidreclaimer.network.PinBlockPayload(nowhere, chest, true));
                setting = ControlSettingPayload.receive(player, ask(space, pos.above(40), GENERATOR,
                        ControlSettings.GRAVITY_GENERATOR_RADIUS.getId(), new Value.Step((byte) 1, false)));
            } catch (RuntimeException e) {
                TestPlayers.remove(player);
                throw e;
            }
            helper.assertTrue(taken == ControlSettingPayload.WRITES_PER_TICK && !pinTaken && setting == null,
                    "a burst of " + (ControlSettingPayload.WRITES_PER_TICK + 2) + " renames in one tick: " + taken + " taken, want "
                            + ControlSettingPayload.WRITES_PER_TICK + "; then the pin was " + (pinTaken ? "taken" : "dropped")
                            + " and the setting write answered " + setting + ", want both dropped");
            helper.runAfterDelay(1, () -> {
                try {
                    helper.assertTrue(com.voidreclaimer.network.PinBlockPayload.receive(player, new com.voidreclaimer.network.PinBlockPayload(nowhere, chest, true)),
                            "the tick after the burst a pin was still dropped");
                    helper.succeed();
                } finally {
                    TestPlayers.remove(player);
                }
            });
        });
    }

    /**
     * A Gravity Generator on a deck: once the deck's ship is removed its plot lingers with the block entity in place, and a write from afar
     * to it is refused as not loaded, leaving the radius as it was.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = BATCH)
    public static void aWriteToARemovedShipsLingeringPlotIsRefused(GameTestHelper helper) {
        ServerLevel space = TestPlayers.deepSpace(helper);
        TestAreas.inEntityTickingArea(helper, space, LINGERING_SPOT, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, LINGERING_SPOT, 1, new Quaterniond(),
                    (level, top) -> level.setBlock(top, ModBlocks.GRAVITY_GENERATOR.get().defaultBlockState(), 3));
            boolean removed = false;
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, LINGERING_SPOT.getX() + 0.5, LINGERING_SPOT.getY() + 3, LINGERING_SPOT.getZ() + 20.5);
            try {
                GravityGeneratorBlockEntity generator = null;
                for (BlockEntity entity : Ships.entitiesOf(space, deck.ship())) {
                    if (entity instanceof GravityGeneratorBlockEntity found) {
                        generator = found;
                    }
                }
                helper.assertTrue(generator != null, "the deck carries no generator");
                Controls.apply(generator, ControlSettings.GRAVITY_GENERATOR_RADIUS.getId(), 4.0, null);
                GlobalPos place = GlobalPos.of(space.dimension(), generator.getBlockPos());
                player.setData(ModAttachments.FAR_SCREENS, FarScreens.NONE.with(place, Optional.of(GENERATOR), Optional.of(deck.ship().getUniqueId())));
                deck.remove(space);
                removed = true;
                // In the same tick: another test's new ship could take the freed plot a few ticks later.
                helper.assertTrue(Ships.lingering(space, place.pos()), "the removed deck's plot is not lingering at " + place.pos());
                ControlSettingAnswerPayload answer = ControlSettingPayload.write(player,
                        new ControlSettingPayload(place, GENERATOR, ControlSettings.GRAVITY_GENERATOR_RADIUS.getId(), new Value.Step((byte) 1, false)));
                helper.assertTrue(!answer.applied() && "message.void_reclaimer.control.not_loaded".equals(key(answer.text())) && generator.radius() == 4,
                        "a write to a lingering plot was answered " + answer + ", the radius " + generator.radius());
                helper.succeed();
            } finally {
                if (!removed) {
                    deck.remove(space);
                }
                player.setData(ModAttachments.FAR_SCREENS, FarScreens.NONE);
                TestPlayers.remove(player);
            }
        });
    }
}
