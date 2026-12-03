package com.voidreclaimer.client.screen;

import com.voidreclaimer.ClientConfig;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

/**
 * Kit 3's text box (the UI redo, step 4): a see-through well whose edge lights cyan while typing ({@link ThinLook#TEXT_BOX},
 * {@link ThinLook#TYPING}), in place of vanilla's black box and grey border. Vanilla draws its border picture when {@link #isBordered}
 * says so, but places the text by its own field: answering "not bordered" here leaves the text where a bordered box puts it, 4 px in.
 */
public class KitTextBox extends EditBox {
    public KitTextBox(Font font, int x, int y, int width, int height, Component message) {
        super(font, x, y, width, height, message);
    }

    @Override
    public boolean isBordered() {
        // Vanilla's border picture is not drawn; its padding stays (the field it reads is still on).
        return false;
    }

    @Override
    public int getInnerWidth() {
        // As a bordered box: the text keeps 4 px clear of each edge.
        return width - 8;
    }

    @Override
    public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (isVisible()) {
            ThinLook look = isFocused() ? ThinLook.TYPING : ThinLook.TEXT_BOX;
            Kit.thin(graphics, getX(), getY(), getX() + width, getY() + height, look, ClientConfig.SCREEN_OPACITY.get());
        }
        super.renderWidget(graphics, mouseX, mouseY, partialTick);
    }
}
