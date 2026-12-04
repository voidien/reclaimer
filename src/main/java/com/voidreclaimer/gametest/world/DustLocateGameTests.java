package com.voidreclaimer.gametest.world;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.dust.DustField;
import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.gametest.TestPlayers;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * {@code dust locate <kind>} (the owner's "Build it" on {@code n1123q-dust-locate-kind}, 2026-11-24): the nearest cloud of one kind, where
 * {@code dust locate} names the nearest of any. It touches no block, only the field, so any place in deep space will do.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DustLocateGameTests {
    private static final Vec3 FROM = new Vec3(310_000.5, 40.0, 2_000.5);
    private static final int DEFAULT_RANGE = 4096;

    private DustLocateGameTests() {}

    private static CommandSourceStack source(ServerLevel space) {
        return space.getServer().createCommandSourceStack().withLevel(space).withPosition(FROM).withSuppressedOutput();
    }

    private static int distanceOf(DustField field, ResourceLocation kind, int range) {
        return field.sight(FROM, range, false, cloud -> cloud.kind().equals(kind)).map(seen -> Mth.floor(seen.distance())).orElse(0);
    }

    /** Each kind's answer is the field's nearest cloud of that kind, and at least one differs from the nearest of any kind. */
    @GameTest(template = "empty")
    public static void dustLocateWithAKindFindsTheNearestCloudOfThatKind(GameTestHelper helper) throws CommandSyntaxException {
        ServerLevel space = TestPlayers.deepSpace(helper);
        DustField field = DustField.of(space);
        CommandDispatcher<CommandSourceStack> commands = space.getServer().getCommands().getDispatcher();
        int any = commands.execute("void_reclaimer dust locate", source(space));
        helper.assertTrue(any > 0, "no cloud of any kind within " + DEFAULT_RANGE + " blocks of the test place: " + any);
        int differing = 0;
        for (DustKinds.Entry entry : DustKinds.all(space.registryAccess())) {
            int told = commands.execute("void_reclaimer dust locate " + entry.id(), source(space));
            int expected = distanceOf(field, entry.id(), DEFAULT_RANGE);
            helper.assertTrue(told == expected, entry.id() + ": the command said " + told + ", the nearest cloud of that kind is " + expected + " away");
            if (told != any) {
                differing++;
            }
        }
        helper.assertTrue(differing > 0, "every kind answered " + any + ", the nearest of any kind: the kind was ignored");
        helper.succeed();
    }

    /** A bare name is ours, a number after the kind is the range, a name no kind has is refused. */
    @GameTest(template = "empty")
    public static void dustLocateReadsABareKindAndARangeAndRefusesAnUnknownKind(GameTestHelper helper) throws CommandSyntaxException {
        ServerLevel space = TestPlayers.deepSpace(helper);
        DustField field = DustField.of(space);
        CommandDispatcher<CommandSourceStack> commands = space.getServer().getCommands().getDispatcher();
        var kinds = DustKinds.all(space.registryAccess());
        helper.assertTrue(kinds.size() > 1, "the registry holds " + kinds.size() + " dust kinds, too few to tell a kind from any");
        // The kind farthest from the place, so its answer cannot be the nearest of any kind by chance.
        DustKinds.Entry far = kinds.get(0);
        for (DustKinds.Entry entry : kinds) {
            if (distanceOf(field, entry.id(), DEFAULT_RANGE) > distanceOf(field, far.id(), DEFAULT_RANGE)) {
                far = entry;
            }
        }
        int full = commands.execute("void_reclaimer dust locate " + far.id(), source(space));
        helper.assertTrue(full > 0, far.id() + " has no cloud within " + DEFAULT_RANGE + " blocks of the test place");
        int bare = commands.execute("void_reclaimer dust locate " + far.id().getPath(), source(space));
        helper.assertTrue(bare == full, "the bare name " + far.id().getPath() + " said " + bare + ", the full name " + full);
        int ranged = commands.execute("void_reclaimer dust locate " + far.id() + " " + DEFAULT_RANGE, source(space));
        helper.assertTrue(ranged == full, "a range of " + DEFAULT_RANGE + " said " + ranged + ", no range " + full);
        int shortRange = Math.max(1, full / 2);
        int tooShort = commands.execute("void_reclaimer dust locate " + far.id() + " " + shortRange, source(space));
        helper.assertTrue(tooShort == distanceOf(field, far.id(), shortRange), "a range of " + shortRange + " short of the cloud said " + tooShort);
        int number = commands.execute("void_reclaimer dust locate " + DEFAULT_RANGE, source(space));
        helper.assertTrue(number > 0 && number <= full, "a bare number is the range of the nearest cloud of any kind: " + number);
        int unknown = commands.execute("void_reclaimer dust locate nonsense", source(space));
        helper.assertTrue(unknown == 0, "a name no kind has said " + unknown);
        helper.succeed();
    }
}
