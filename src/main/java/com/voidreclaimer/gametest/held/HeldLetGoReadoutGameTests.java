package com.voidreclaimer.gametest.held;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.gametest.HeldDecks;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.hold.Holds;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

/** {@code debug held letgo} ({@link Holds#letGoLines}, {@link Holds#letGo}): it says the lift a let-go then really gives, and moves nothing. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HeldLetGoReadoutGameTests {
    private HeldLetGoReadoutGameTests() {}

    /**
     * A pig standing on a deck turned 30°, whose world-upright box is in the deck: the readout's lift is the one a let-go gives it, to the
     * thousandth, and reading it moved nothing.
     */
    @GameTest(template = "empty", timeoutTicks = 300, batch = "held_letgo_readout")
    public static void theLetGoReadoutSaysTheLiftALetGoGives(GameTestHelper helper) {
        BlockPos pos = new BlockPos(623_000, 230, 3_000);
        ServerLevel space = helper.getLevel().getServer().getLevel(ModDimensions.DEEP_SPACE);
        TestAreas.inEntityTickingArea(helper, space, pos, 2, () -> {
            HeldDecks.Deck deck = HeldDecks.build(space, pos, 4, new Quaterniond().rotateX(Math.toRadians(30)), (level, top) -> {});
            helper.runAfterDelay(5, () -> {
                Entity pig = HeldDecks.heldAt(space, deck, EntityType.PIG.create(space), deck.local(2, 0.5, 0));
                helper.runAfterDelay(20, () -> {
                    Vec3 before = pig.position();
                    Holds.Lift said = Holds.letGo(pig);
                    List<String> lines = Holds.letGoLines(pig);
                    boolean unmoved = pig.position().equals(before);
                    Holds.release(pig);
                    double lifted = pig.position().distanceTo(before);
                    String facts = String.format(Locale.ROOT, "said %s, lifted %.4f, lines %s", said, lifted, lines);
                    VoidReclaimer.LOGGER.info("HOLD let-go readout: {}", facts);
                    pig.discard();
                    deck.remove(space);
                    helper.assertTrue(said != null && said.clear() && said.lift() > 0.0, "the readout did not say the pig needs a lift: " + facts);
                    helper.assertTrue(unmoved, "reading the let-go moved the pig: " + facts);
                    helper.assertTrue(Math.abs(said.lift() + said.gap() - lifted) < 1.0E-3, "the readout's lift is not the let-go's: " + facts);
                    helper.assertTrue(lines.size() == 2 && lines.get(1).contains(String.format(Locale.ROOT, "%.3f along up", said.lift() + said.gap())),
                            "the readout's line does not say that lift: " + facts);
                    helper.succeed();
                });
            });
        });
    }
}
