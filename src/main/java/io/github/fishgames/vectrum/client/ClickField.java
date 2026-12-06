package io.github.fishgames.vectrum.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

/**
 * Number field that is changed by clicking: left click adds, right click subtracts.
 * <ul>
 *   <li>Plain click: 1; shift: 10; control: 100; shift and control: 1000.</li>
 *   <li>The field only shows the value it is given; the owner decides what a step does.</li>
 * </ul>
 */
final class ClickField extends AbstractWidget {
    /** Receives a click as direction (+1 or -1) and amount. */
    @FunctionalInterface
    interface Stepper {
        void step(int direction, int amount);
    }

    private final Font font;
    private final Stepper stepper;
    private String text = "";

    ClickField(Font font, int x, int y, int width, int height, Component name, Stepper stepper) {
        super(x, y, width, height, name);
        this.font = font;
        this.stepper = stepper;
    }

    /** Amount of a click with the keys currently held. */
    static int amount() {
        boolean shift = Screen.hasShiftDown();
        boolean control = Screen.hasControlDown();
        return shift && control ? 1000 : control ? 100 : shift ? 10 : 1;
    }

    /** Number as shown in the field: whole up to 99999, then with k or M. */
    static String compact(long value) {
        long abs = Math.abs(value);
        if (abs <= 99_999) {
            return Long.toString(value);
        }
        if (abs < 1_000_000) {
            return trim(value / 1000.0) + "k";
        }
        if (abs < 1_000_000_000L) {
            return trim(value / 1_000_000.0) + "M";
        }
        return trim(value / 1_000_000_000.0) + "G";
    }

    private static String trim(double value) {
        String text = String.format(java.util.Locale.ROOT, "%.1f", value);
        return text.endsWith(".0") ? text.substring(0, text.length() - 2) : text;
    }

    void text(String text) {
        this.text = text;
    }

    String text() {
        return text;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!visible || !active || !clicked(mouseX, mouseY) || button != 0 && button != 1) {
            return false;
        }
        playDownSound(net.minecraft.client.Minecraft.getInstance().getSoundManager());
        stepper.step(button == 0 ? 1 : -1, amount());
        return true;
    }

    @Override
    public void playDownSound(net.minecraft.client.sounds.SoundManager manager) {
        manager.play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        GuiPanels.field(graphics, getX(), getY(), width, height, isHoveredOrFocused());
        int textX = getX() + (width - font.width(text)) / 2;
        graphics.drawString(font, text, textX, getY() + (height - 8) / 2, active ? 0xFF303030 : 0xFF707070, false);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        output.add(net.minecraft.client.gui.narration.NarratedElementType.TITLE, getMessage());
    }
}
