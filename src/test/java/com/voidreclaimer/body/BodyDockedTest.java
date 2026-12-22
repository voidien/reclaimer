package com.voidreclaimer.body;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.registry.ModCodecs;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.Map;
import net.minecraft.SharedConstants;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * A body docked in a frame (the Modular Body page, modular body PR 1b) is saved whole inside the frame's body, format 2, and read back,
 * with one of its own; a body saved before reads with nothing docked; a docked body that can't be read, or one more than the frame holds,
 * is kept as saved and written back; the client is sent the docked bodies but not what is kept unread. Vanilla items stand in for parts:
 * the body's data doesn't check them (BodyRules does).
 */
class BodyDockedTest {
    private static BodyData DRONE;
    private static BodyData MECH;
    private static BodyData FRIGATE;

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        DRONE = body(Items.IRON_INGOT, Items.STONE);
        MECH = body(Items.GOLD_INGOT, Items.DIRT).withDocked(DRONE);
        FRIGATE = body(Items.DIAMOND, Items.SAND).withDocked(MECH);
    }

    private static BodyData body(Item core, Item waiting) {
        return new BodyData("core", Map.of("core", new ItemStack(core)),
                Map.of(new BodyData.Mount("core", com.voidreclaimer.api.body.ModuleKind.THRUSTER, 0), new ItemStack(core, 2)), 0,
                Cosmetics.DEFAULT, List.of(new ItemStack(waiting)));
    }

    private static CompoundTag save(BodyData body) {
        return (CompoundTag) BodyData.CODEC.encodeStart(NbtOps.INSTANCE, body).getOrThrow();
    }

    private static BodyData read(Tag saved) {
        return BodyData.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
    }

    @Test
    void aDockedBodyIsSavedWholeInsideItsFrameWithOneOfItsOwn() {
        CompoundTag saved = save(FRIGATE);
        assertEquals(2, saved.getInt("format"), "the format is not 2");
        assertEquals(1, saved.getList("docked", Tag.TAG_COMPOUND).size(), "the Mech is not saved inside the freighter: " + saved);
        assertEquals(1, saved.getList("docked", Tag.TAG_COMPOUND).getCompound(0).getList("docked", Tag.TAG_COMPOUND).size(),
                "the Drone is not saved inside the Mech");
        assertFalse(save(DRONE).contains("docked"), "a body with nothing docked writes a docked list");

        BodyData back = read(saved);
        assertEquals(FRIGATE, back, "the frame read back is another");
        assertEquals(MECH, back.docked(), "the docked Mech read back is another");
        assertEquals(DRONE, back.docked().docked(), "the Drone docked in the Mech read back is another");
        assertNull(DRONE.docked());
        assertEquals(List.of(FRIGATE, MECH, DRONE), back.bodies(), "the bodies, outermost first");
        assertFalse(FRIGATE.equals(FRIGATE.withDocked(DRONE)), "a frame with another body docked is the same");
        assertFalse(FRIGATE.withDocked(null).equals(FRIGATE), "a frame with nothing docked is the same as one with a body docked");
    }

    @Test
    void aBodySavedBeforeDockingReadsWithNothingDocked() {
        BodyData plain = body(Items.DIAMOND, Items.SAND);
        CompoundTag old = save(plain);
        old.putInt("format", 1);
        BodyData back = read(old);
        assertNull(back.docked(), "a format 1 body has a body docked");
        assertEquals(BodyData.Unread.NONE, back.unread());
        assertEquals(plain, back);
    }

    @Test
    void aDockedBodyThatCantBeReadIsKeptAsSavedAndWrittenBack() {
        CompoundTag saved = save(FRIGATE.withDocked(null));
        // A core socket that is not a string can't be read; its emerald is still counted and taken whole.
        CompoundTag later = new CompoundTag();
        later.putInt("core_socket", 5);
        CompoundTag section = new CompoundTag();
        section.putString("socket", "core");
        CompoundTag emerald = new CompoundTag();
        emerald.putString("id", "minecraft:emerald");
        emerald.putInt("count", 2);
        section.put("item", emerald);
        later.put("sections", ModCodecs.listOf(List.of(section)));
        saved.put("docked", ModCodecs.listOf(List.of(later)));

        BodyData back = read(saved);
        assertNull(back.docked(), "a docked body that can't be read was read");
        assertEquals(List.of(later), back.unread().docked(), "it is not kept as saved");
        assertEquals(saved, save(back), "it is not written back as saved");
        assertEquals(List.of(emerald), BodyData.savedItems(later), "its items as saved");
        assertEquals(List.of(), BodyData.savedItems(StringTag.valueOf("not a body")));
        assertEquals(back.unread(), back.withActiveTool(0).withDocked(DRONE).unread(), "a change lost the docked body kept as saved");
    }

    @Test
    void aSecondDockedBodyIsKeptAsSavedNotDropped() {
        CompoundTag saved = save(FRIGATE.withDocked(null));
        CompoundTag mech = save(MECH.withDocked(null));
        CompoundTag drone = save(DRONE);
        saved.put("docked", ModCodecs.listOf(List.of(mech, drone)));
        BodyData back = read(saved);
        assertEquals(MECH.withDocked(null), back.docked(), "the first is not the one docked");
        assertEquals(List.of(drone), back.unread().docked(), "the second is not kept as saved");
        assertEquals(saved, save(back), "they are not written back as saved");
        assertEquals(List.of(save(DRONE).getList("sections", Tag.TAG_COMPOUND).getCompound(0).getCompound("item"),
                        save(DRONE).getList("modules", Tag.TAG_COMPOUND).getCompound(0).getCompound("item"),
                        save(DRONE).getList("pending", Tag.TAG_COMPOUND).getCompound(0)),
                BodyData.savedItems(drone), "a docked body's saved items are not its section, module and waiting item");
        assertEquals(6, BodyData.savedItems(save(MECH)).size(), "a saved body's items leave out the body docked in it");
    }

    @Test
    void aDockedBodySavedAsOneValueNotAListIsReadNotDropped() {
        CompoundTag saved = save(FRIGATE.withDocked(null));
        saved.put("docked", save(MECH));
        BodyData back = read(saved);
        assertEquals(MECH, back.docked(), "a docked body saved on its own, not in a list (a hand edit), was not read");
        assertEquals(save(FRIGATE), save(back), "it is not written back in a list");
        CompoundTag odd = save(FRIGATE.withDocked(null));
        odd.put("docked", StringTag.valueOf("not a body"));
        assertEquals(List.of(StringTag.valueOf("not a body")), read(odd).unread().docked(), "a docked value that is no body was dropped");
    }

    @Test
    void aDockedBodyKeepsTheGoneModsPartsItWears() {
        CompoundTag mech = save(MECH.withDocked(null));
        CompoundTag arm = new CompoundTag();
        arm.putString("socket", "arm");
        CompoundTag part = new CompoundTag();
        part.putString("id", "gone_mod:arm");
        part.putInt("count", 1);
        arm.put("item", part);
        mech.getList("sections", Tag.TAG_COMPOUND).add(arm);
        CompoundTag saved = save(FRIGATE.withDocked(null));
        saved.put("docked", ModCodecs.listOf(List.of(mech)));
        BodyData back = read(saved);
        assertEquals(List.of(arm), back.docked().unread().sections(), "the docked Mech's gone mod's arm is not kept as saved");
        assertEquals(saved, save(back), "the docked Mech's gone mod's arm is not written back");
        assertEquals("Docked in it: core core, 1 section, 1 module, 1 item waiting; Unread parts kept: 1 (1 section, 0 modules, 0 items to hand back); a missing addon?",
                com.voidreclaimer.debug.UnreadReadout.docked(1, back.docked()), "body get's line for the docked Mech");
        assertEquals("Docked 2 deep: core core, 1 section, 1 module, 1 item waiting; Unread parts kept: none",
                com.voidreclaimer.debug.UnreadReadout.docked(2, DRONE), "body get's line for a Drone docked in the Mech");
    }

    @Test
    void theClientIsSentTheDockedBodiesButNotWhatIsKeptUnread() {
        BodyData kept = FRIGATE.withUnread(new BodyData.Unread(List.of(), List.of(), List.of(StringTag.valueOf("gone")), List.of(StringTag.valueOf("x"))));
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY));
        BodyData.STREAM_CODEC.encode(buf, kept);
        BodyData sent = BodyData.STREAM_CODEC.decode(buf);
        assertEquals(FRIGATE, sent, "the client's body is another");
        assertEquals(DRONE, sent.docked().docked(), "the client's innermost body is another");
        assertTrue(sent.unread().equals(BodyData.Unread.NONE), "the client was sent what is kept unread");
        assertEquals(0, buf.readableBytes(), "bytes were left over");
    }
}
