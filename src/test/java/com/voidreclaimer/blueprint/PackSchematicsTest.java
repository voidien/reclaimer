package com.voidreclaimer.blueprint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.StringUtil;
import org.junit.jupiter.api.Test;

/** {@link PackSchematics}: a schematic of a datapack's structure names it back, and a player's own file is never taken for one. */
class PackSchematicsTest {
    @Test
    void aStructureIsNamedBack() {
        for (String id : new String[]{"void_reclaimer:first_ship", "a_pack:ships/small/scout"}) {
            ResourceLocation structure = ResourceLocation.parse(id);
            assertEquals(structure, PackSchematics.structure(PackSchematics.owner(structure), PackSchematics.file(structure)));
        }
    }

    @Test
    void aPlayersOwnFileIsNotAStructure() {
        assertNull(PackSchematics.structure("Dev", "first_ship.nbt"));
        assertNull(PackSchematics.structure("void_reclaimer", "first_ship.nbt"));
        assertNull(PackSchematics.structure(PackSchematics.owner(ResourceLocation.parse("a:b")), "b"));
        assertNull(PackSchematics.structure(null, "first_ship.nbt"));
        assertNull(PackSchematics.structure("Dev", null));
    }

    /** No player can be named as the owner, so none has files under it. */
    @Test
    void noPlayerCanBeTheOwner() {
        assertFalse(StringUtil.isValidPlayerName(PackSchematics.owner(ResourceLocation.parse("a:b"))));
    }
}
