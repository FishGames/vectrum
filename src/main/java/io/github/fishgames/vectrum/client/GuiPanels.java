package io.github.fishgames.vectrum.client;

import io.github.fishgames.vectrum.Vectrum;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/** Panels, slots and fields drawn from Minecraft's own container texture and a few fills. */
final class GuiPanels {
    static final ResourceLocation VANILLA = Vectrum.vanilla("textures/gui/container/generic_54.png");

    static final int PANEL = 0xFFC6C6C6;
    static final int DARK = 0xFF373737;
    static final int MID = 0xFF8B8B8B;
    static final int WHITE = 0xFFFFFFFF;
    static final int SHADE = 0xFF555555;

    private GuiPanels() {
    }

    /** Draws a vanilla container panel of any size. */
    static void panel(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x + 4, y + 4, x + w - 4, y + h - 4, PANEL);
        g.blit(VANILLA, x, y, 0, 0, 4, 4);
        g.blit(VANILLA, x + w - 4, y, 172, 0, 4, 4);
        g.blit(VANILLA, x, y + h - 4, 0, 218, 4, 4);
        g.blit(VANILLA, x + w - 4, y + h - 4, 172, 218, 4, 4);
        g.blit(VANILLA, x + 4, y, w - 8, 4, 80F, 0F, 1, 4, 256, 256);
        g.blit(VANILLA, x + 4, y + h - 4, w - 8, 4, 80F, 218F, 1, 4, 256, 256);
        g.blit(VANILLA, x, y + 4, 4, h - 8, 0F, 8F, 4, 1, 256, 256);
        g.blit(VANILLA, x + w - 4, y + 4, 4, h - 8, 172F, 8F, 4, 1, 256, 256);
    }

    /** Draws the background of one slot; {@code x} and {@code y} are the item position of the slot. */
    static void slot(GuiGraphics g, int x, int y) {
        g.blit(VANILLA, x - 1, y - 1, 7, 17, 18, 18);
    }

    /** A light sunken field, for text input. */
    static void field(GuiGraphics g, int x, int y, int w, int h, boolean focused) {
        g.fill(x, y, x + w, y + h, focused ? WHITE : 0xFFE4E4E4);
        g.fill(x, y, x + w - 1, y + 1, DARK);
        g.fill(x, y, x + 1, y + h - 1, DARK);
        g.fill(x + 1, y + h - 1, x + w, y + h, WHITE);
        g.fill(x + w - 1, y + 1, x + w, y + h, WHITE);
    }
}
